package com.luisjadiel.pkfiles.data

import java.io.File

data class RestrictedItem(val name: String, val isDirectory: Boolean, val size: Long, val modified: Long)

/** Android/data y Android/obb: las únicas rutas que se piden a Shizuku, y siempre solo para leer. */
object RestrictedPaths {
    private val allowed = Regex("^/storage/(emulated/\\d+|[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})/Android/(data|obb)(/.*)?$")

    fun isAllowed(path: String): Boolean =
        path.split('/').none { it == ".." } && allowed.matches(File(path).path)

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
