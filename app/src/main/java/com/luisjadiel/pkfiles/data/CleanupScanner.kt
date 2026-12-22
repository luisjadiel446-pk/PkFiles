package com.luisjadiel.pkfiles.data

import java.io.File
import java.security.MessageDigest

/** Busca candidatos a limpiar. Nunca borra nada: solo devuelve listas para que el usuario decida. */
class CleanupScanner(private val root: File) {

    fun largeFiles(
        minBytes: Long = 50L * 1024 * 1024,
        limit: Int = 100,
        isCancelled: () -> Boolean = { false }
    ): List<File> {
        val found = mutableListOf<File>()
        walkFiles(root, isCancelled) { if (it.length() >= minBytes) found += it }
        return found.sortedByDescending { it.length() }.take(limit)
    }

    fun duplicates(isCancelled: () -> Boolean = { false }): List<List<File>> {
        val bySize = HashMap<Long, MutableList<File>>()
        walkFiles(root, isCancelled) { if (it.length() > 0) bySize.getOrPut(it.length()) { mutableListOf() } += it }
        val groups = mutableListOf<List<File>>()
        for (candidates in bySize.values.filter { it.size > 1 }) {
            if (isCancelled()) break
            val byHash = HashMap<String, MutableList<File>>()
            for (file in candidates) {
                if (isCancelled()) return groups
                val hash = runCatching { sha256(file, isCancelled) }.getOrNull() ?: continue
                byHash.getOrPut(hash) { mutableListOf() } += file
            }
            byHash.values.filter { it.size > 1 }.forEach { groups += it }
        }
        return groups
    }

    /** Devuelve las carpetas vacías más externas (al borrarlas también se van sus subcarpetas vacías). */
    fun emptyFolders(isCancelled: () -> Boolean = { false }): List<File> {
        val result = mutableListOf<File>()
        fun scan(dir: File, topLevel: Boolean): Boolean {
            val children = dir.listFiles() ?: return false
            var empty = true
            val emptyChildren = mutableListOf<File>()
            for (child in children) {
                if (isCancelled()) return false
                when {
                    FileRepository.isSymlink(child) || !child.isDirectory -> empty = false
                    child.name == FileRepository.TRASH_DIR_NAME || (topLevel && child.name == "Android") -> empty = false
                    scan(child, false) -> emptyChildren += child
                    else -> empty = false
                }
            }
            if (!empty) result += emptyChildren
            return empty
        }
        scan(root, true)
        return result
    }

    fun oldApks(olderThanDays: Int = 0, now: Long = System.currentTimeMillis()): List<File> {
        val limit = now - olderThanDays.toLong() * 24 * 3600 * 1000
        val found = mutableListOf<File>()
        walkFiles(root, { false }) {
            if (it.extension.equals("apk", ignoreCase = true) && (olderThanDays == 0 || it.lastModified() < limit)) found += it
        }
        return found.sortedBy { it.lastModified() }
    }

    private fun walkFiles(dir: File, isCancelled: () -> Boolean, visit: (File) -> Unit) {
        val children = dir.listFiles() ?: return
        for (child in children) {
            if (isCancelled()) return
            if (child.name == FileRepository.TRASH_DIR_NAME || FileRepository.isSymlink(child)) continue
            if (child.isDirectory) walkFiles(child, isCancelled, visit) else visit(child)
        }
    }

    private fun sha256(file: File, isCancelled: () -> Boolean): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                if (isCancelled()) throw IllegalStateException("cancelado")
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
