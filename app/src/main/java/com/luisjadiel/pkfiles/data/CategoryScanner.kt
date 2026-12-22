package com.luisjadiel.pkfiles.data

import java.io.File

object CategoryScanner {
    fun scan(root: File, category: FileCategory, limit: Int = 1000, isCancelled: () -> Boolean = { false }): List<File> {
        val found = ArrayList<File>()
        fun walk(dir: File, inAndroid: Boolean) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (isCancelled()) return
                if (child.name.startsWith(".") || FileRepository.isSymlink(child)) continue
                if (child.isDirectory) {
                    // Android/data y Android/obb son privadas; Android/media guarda fotos y videos (p. ej. WhatsApp).
                    if (!(inAndroid && (child.name == "data" || child.name == "obb"))) walk(child, dir == root && child.name == "Android")
                } else if (FileCategory.of(child) == category) found += child
            }
        }
        walk(root, false)
        if (isCancelled()) return emptyList()
        return found.sortedByDescending { it.lastModified() }.take(limit)
    }
}
