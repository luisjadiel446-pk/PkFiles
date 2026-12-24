package com.luisjadiel.pkfiles.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.RecursiveTask

/** `hidden`: oculto o privado; cuenta para el almacenamiento pero no aparece en las listas. */
data class IndexedFile(val path: String, val size: Long, val modified: Long, val hidden: Boolean = false)

/**
 * Un solo recorrido del almacenamiento que sirve para categorías, recientes y estadísticas.
 * El resultado se guarda en disco para mostrarlo al instante la próxima vez.
 */
object FileIndex {
    private const val MAGIC = 0x504B4931

    fun scan(root: File, isCancelled: () -> Boolean = { false }): List<IndexedFile> {
        val pool = ForkJoinPool(4)
        try {
            return pool.invoke(Walk(root, root, false, isCancelled))
        } finally {
            pool.shutdown()
        }
    }

    private class Walk(
        private val root: File, private val dir: File, private val hidden: Boolean, private val stop: () -> Boolean
    ) : RecursiveTask<List<IndexedFile>>() {
        override fun compute(): List<IndexedFile> {
            if (stop()) return emptyList()
            val children = dir.listFiles() ?: return emptyList()
            val found = ArrayList<IndexedFile>()
            val folders = ArrayList<Walk>()
            val inAndroid = dir.name == "Android" && dir.parentFile == root
            for (child in children) {
                if (stop()) break
                if (child.name == FileRepository.TRASH_DIR_NAME) continue
                // Una sola lectura de atributos por archivo (en vez de tres o cuatro).
                val attrs = try {
                    Files.readAttributes(child.toPath(), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
                } catch (_: Exception) {
                    continue
                }
                val childHidden = hidden || child.name.startsWith(".") || (inAndroid && (child.name == "data" || child.name == "obb"))
                if (attrs.isDirectory) folders += Walk(root, child, childHidden, stop)
                else if (attrs.isRegularFile) found += IndexedFile(child.path, attrs.size(), attrs.lastModifiedTime().toMillis(), childHidden)
            }
            invokeAll(folders).forEach { found.addAll(it.join()) }
            return found
        }
    }

    fun byCategory(index: List<IndexedFile>, limit: Int = 1000): Map<FileCategory, List<IndexedFile>> {
        val result = FileCategory.values().associateWith { ArrayList<IndexedFile>() }
        for (file in index.sortedByDescending { it.modified }) {
            if (file.hidden) continue
            val list = result.getValue(categoryOf(file.path))
            if (list.size < limit) list += file
        }
        return result
    }

    fun recent(index: List<IndexedFile>, limit: Int = 100): List<IndexedFile> =
        index.asSequence().filter { !it.hidden }.sortedByDescending { it.modified }.take(limit).toList()

    fun bytesByCategory(index: List<IndexedFile>): Map<FileCategory, Long> {
        val sums = HashMap<FileCategory, Long>()
        index.forEach { sums.merge(categoryOf(it.path), it.size, Long::plus) }
        return sums
    }

    private fun categoryOf(path: String): FileCategory =
        FileCategory.ofExtension(path.substringAfterLast('/').substringAfterLast('.', ""))

    fun save(cache: File, index: List<IndexedFile>) {
        val temp = File(cache.path + ".tmp")
        DataOutputStream(temp.outputStream().buffered()).use { out ->
            out.writeInt(MAGIC)
            out.writeInt(index.size)
            index.forEach {
                out.writeUTF(it.path); out.writeLong(it.size); out.writeLong(it.modified); out.writeBoolean(it.hidden)
            }
        }
        temp.renameTo(cache)
    }

    /** Devuelve null si no hay caché o está dañada. */
    fun load(cache: File): List<IndexedFile>? = try {
        DataInputStream(cache.inputStream().buffered()).use { input ->
            check(input.readInt() == MAGIC)
            val count = input.readInt()
            check(count in 0..2_000_000)
            List(count) { IndexedFile(input.readUTF(), input.readLong(), input.readLong(), input.readBoolean()) }
        }
    } catch (_: Exception) {
        null
    }
}
