package com.luisjadiel.pkfiles.data

import java.io.File

object RecentFiles {
    fun scan(root: File, limit: Int = 100, isCancelled: () -> Boolean = { false }): List<File> {
        val found = ArrayList<File>()
        fun walk(dir: File, inAndroid: Boolean) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (isCancelled()) return
                if (child.name.startsWith(".") || FileRepository.isSymlink(child)) continue
                if (child.isDirectory) {
                    // Android/data y Android/obb son privadas; Android/media guarda fotos y videos (p. ej. WhatsApp).
                    if (!(inAndroid && (child.name == "data" || child.name == "obb"))) walk(child, dir == root && child.name == "Android")
                } else found += child
            }
        }
        walk(root, false)
        if (isCancelled()) return emptyList()
        return found.sortedByDescending { it.lastModified() }.take(limit)
    }
}
