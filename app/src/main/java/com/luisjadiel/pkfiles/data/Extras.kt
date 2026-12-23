package com.luisjadiel.pkfiles.data

import java.io.File
import java.security.MessageDigest

enum class SortMode(val label: String) { NAME("Nombre"), DATE("Más recientes"), SIZE("Más grandes"), TYPE("Tipo") }

object EntrySorter {
    fun sort(entries: List<FileEntry>, mode: SortMode): List<FileEntry> {
        val byName = compareBy<FileEntry, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
        val order = when (mode) {
            SortMode.NAME -> byName
            SortMode.DATE -> compareByDescending<FileEntry> { it.modified }.then(byName)
            SortMode.SIZE -> compareByDescending<FileEntry> { it.size }.then(byName)
            SortMode.TYPE -> compareBy<FileEntry> { it.file.extension.lowercase() }.then(byName)
        }
        return entries.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.then(order))
    }
}

object Checksum {
    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

object BatchRename {
    /** "base (1).jpg", "base (2).png"… conservando la extensión de cada uno. */
    fun names(files: List<File>, base: String): List<String> = files.mapIndexed { index, file ->
        val dot = file.name.lastIndexOf('.')
        val extension = if (dot > 0 && !file.isDirectory) file.name.substring(dot) else ""
        "$base (${index + 1})$extension"
    }
}
