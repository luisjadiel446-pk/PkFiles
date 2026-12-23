package com.luisjadiel.pkfiles.data

import java.io.File
import java.util.zip.ZipFile

data class ZipItem(val path: String, val name: String, val isDirectory: Boolean, val size: Long)

/** Lee un ZIP sin extraerlo entero. */
object ZipBrowser {
    private fun <T> open(zip: File, block: (ZipFile) -> T): T {
        val archive = try {
            ZipFile(zip).also { z -> z.entries().asSequence().forEach { it.name } }
        } catch (_: IllegalArgumentException) {
            // ZIP antiguos con nombres que no son UTF-8.
            ZipFile(zip, Charsets.ISO_8859_1)
        }
        return archive.use(block)
    }

    fun entries(zip: File): List<ZipItem> = open(zip) { archive ->
        archive.entries().asSequence().map {
            val path = it.name.replace('\\', '/')
            ZipItem(it.name, path.trimEnd('/').substringAfterLast('/'), it.isDirectory, maxOf(0L, it.size))
        }.toList()
    }

    /** Contenido directo de `folder` ("" o "carpeta/sub/"); las carpetas primero. */
    fun children(all: List<ZipItem>, folder: String): List<ZipItem> {
        val folders = sortedMapOf<String, ZipItem>(String.CASE_INSENSITIVE_ORDER)
        val files = ArrayList<ZipItem>()
        for (item in all) {
            val path = item.path.replace('\\', '/')
            if (!path.startsWith(folder) || path == folder) continue
            val rest = path.substring(folder.length)
            val slash = rest.indexOf('/')
            if (slash < 0) files += item
            else if (slash > 0) {
                val name = rest.substring(0, slash)
                folders.getOrPut(name) { ZipItem("$folder$name/", name, true, 0) }
            }
        }
        return folders.values + files.sortedBy { it.name.lowercase() }
    }

    fun extractEntry(zip: File, entryPath: String, destination: File, maxBytes: Long = 500_000_000): File = open(zip) { archive ->
        val entry = requireNotNull(archive.getEntry(entryPath)) { "El archivo no está en el ZIP" }
        val name = entry.name.replace('\\', '/')
        require(!name.startsWith("/") && name.split('/').none { it == ".." }) { "El ZIP contiene rutas no permitidas" }
        destination.mkdirs()
        val out = File(destination, name.substringAfterLast('/'))
        require(out.canonicalFile.parentFile == destination.canonicalFile) { "El ZIP contiene rutas no permitidas" }
        var total = 0L
        try {
            archive.getInputStream(entry).use { input ->
                out.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= maxBytes) { "El archivo es demasiado grande para la vista previa" }
                        output.write(buffer, 0, read)
                    }
                }
            }
        } catch (e: Throwable) {
            out.delete()
            throw e
        }
        out
    }
}
