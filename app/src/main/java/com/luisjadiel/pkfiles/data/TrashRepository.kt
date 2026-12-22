package com.luisjadiel.pkfiles.data

import java.io.File
import java.util.Properties
import java.util.UUID

data class TrashItem(
    val id: String,
    val name: String,
    val originalPath: String,
    val trashedAt: Long,
    val sizeBytes: Long,
    val isDirectory: Boolean
)

/** Papelera propia: cada elemento vive en `<trashDir>/<id>/data/<nombre>` con su `meta.properties`. */
class TrashRepository(
    root: File,
    trashDir: File = File(root, FileRepository.TRASH_DIR_NAME)
) {
    private val rootCanonical = root.canonicalFile
    private val trash = trashDir.canonicalFile
    private val files = FileRepository(root)

    fun moveToTrash(file: File): Result<TrashItem> = runCatching {
        val safe = file.canonicalFile
        require(safe.toPath().startsWith(rootCanonical.toPath()) && safe != rootCanonical) {
            "No se puede enviar este elemento a la papelera"
        }
        require(!safe.toPath().startsWith(trash.toPath())) { "Este elemento ya está en la papelera" }
        require(safe.exists()) { "El elemento no existe" }
        val properties = files.properties(safe).getOrThrow()
        val id = UUID.randomUUID().toString()
        val itemDir = File(trash, id)
        val dataDir = File(itemDir, "data")
        val item = TrashItem(id, safe.name, safe.absolutePath, System.currentTimeMillis(), properties.sizeBytes, safe.isDirectory)
        try {
            check(dataDir.mkdirs()) { "No se pudo preparar la papelera" }
            files.move(safe, dataDir).getOrThrow()
            writeMeta(itemDir, item)
            item
        } catch (e: Throwable) {
            val payload = File(dataDir, safe.name)
            if (payload.exists()) {
                // La copia en la papelera existe aunque el origen no se pudo quitar del todo: se conserva, nunca se borra.
                runCatching { writeMeta(itemDir, item) }
            } else {
                FileRepository.deleteTree(itemDir)
            }
            throw e
        }
    }

    fun list(): List<TrashItem> =
        trash.listFiles()?.mapNotNull { readMeta(it) }?.sortedByDescending { it.trashedAt }.orEmpty()

    fun restore(id: String, policy: ConflictPolicy = ConflictPolicy.KEEP_BOTH): Result<File> = runCatching {
        val itemDir = itemDirOf(id)
        val item = readMeta(itemDir) ?: throw IllegalArgumentException("El elemento ya no está en la papelera")
        val parent = File(item.originalPath).parentFile
        require(parent.canonicalFile.toPath().startsWith(rootCanonical.toPath())) { "Ruta fuera del almacenamiento permitido" }
        check(parent.isDirectory || parent.mkdirs()) { "No se pudo recrear la carpeta original" }
        val restored = files.move(File(itemDir, "data/${item.name}"), parent, policy).getOrThrow()
        FileRepository.deleteTree(itemDir)
        restored
    }

    fun deletePermanently(id: String): Result<Unit> = runCatching {
        check(itemDirOf(id).let { FileRepository.deleteTree(it) }) { "No se pudo borrar el elemento" }
    }

    fun empty(): Result<Unit> = runCatching {
        trash.listFiles()?.forEach { check(it.let { FileRepository.deleteTree(it) }) { "No se pudo vaciar la papelera" } }
    }

    fun purgeOlderThan(days: Int, now: Long = System.currentTimeMillis()): Int {
        val limit = days.toLong() * 24 * 3600 * 1000
        return list().filter { now - it.trashedAt > limit }.count { File(trash, it.id).let { FileRepository.deleteTree(it) } }
    }

    private fun itemDirOf(id: String): File {
        require(id.matches(Regex("[A-Za-z0-9-]+"))) { "Identificador no válido" }
        return File(trash, id)
    }

    private fun writeMeta(itemDir: File, item: TrashItem) {
        val props = Properties().apply {
            setProperty("name", item.name)
            setProperty("originalPath", item.originalPath)
            setProperty("trashedAt", item.trashedAt.toString())
            setProperty("size", item.sizeBytes.toString())
            setProperty("isDirectory", item.isDirectory.toString())
        }
        File(itemDir, "meta.properties").writer(Charsets.UTF_8).use { props.store(it, null) }
    }

    private fun readMeta(itemDir: File): TrashItem? = runCatching {
        val meta = File(itemDir, "meta.properties")
        if (!meta.isFile) return null
        val p = Properties().apply { meta.reader(Charsets.UTF_8).use { load(it) } }
        TrashItem(
            itemDir.name, p.getProperty("name"), p.getProperty("originalPath"),
            p.getProperty("trashedAt").toLong(), p.getProperty("size").toLong(), p.getProperty("isDirectory").toBoolean()
        )
    }.getOrNull()
}
