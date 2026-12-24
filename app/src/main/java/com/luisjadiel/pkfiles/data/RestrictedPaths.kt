package com.luisjadiel.pkfiles.data

import java.io.File

data class RestrictedItem(val name: String, val isDirectory: Boolean, val size: Long, val modified: Long)

/** Android/data y Android/obb: las únicas rutas protegidas que se tocan con Shizuku. */
object RestrictedPaths {
    private val allowed = Regex("^/storage/(emulated/\\d+|[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})/Android/(data|obb)(/.*)?$")

    fun isAllowed(path: String): Boolean =
        path.split('/').none { it == ".." } && allowed.matches(File(path).path)

    private val shared = Regex("^(/storage/(?:emulated/\\d+|[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}))(/.*)?$")
    private val base = Regex(".*/Android/(data|obb)$")

    fun isShared(path: String): Boolean = path.split('/').none { it == ".." } && shared.matches(File(path).path)

    /** Las propias carpetas data y obb: no se borran, renombran ni mueven. */
    fun isBase(path: String): Boolean = base.matches(File(path).path)

    /** Raíz del almacenamiento donde está el archivo; ahí se guardan las copias. */
    fun rootOf(file: File): File = File(checkNotNull(shared.matchEntire(file.path)) { "Ruta no permitida" }.groupValues[1])

    fun encode(item: RestrictedItem): String =
        "${if (item.isDirectory) "d" else "f"}\t${item.size}\t${item.modified}\t${item.name}"

    fun decode(line: String): RestrictedItem? {
        val parts = line.split('\t', limit = 4)
        if (parts.size != 4) return null
        val size = parts[1].toLongOrNull() ?: return null
        val modified = parts[2].toLongOrNull() ?: return null
        return RestrictedItem(parts[3], parts[0] == "d", size, modified)
    }
}
