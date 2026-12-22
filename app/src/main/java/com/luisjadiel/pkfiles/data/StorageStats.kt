package com.luisjadiel.pkfiles.data

import java.io.File

data class StorageBreakdown(
    val bytesByCategory: Map<FileCategory, Long>,
    val systemBytes: Long,
    val freeBytes: Long,
    val totalBytes: Long
)

object StorageStats {
    fun compute(root: File, totalBytes: Long, freeBytes: Long, isCancelled: () -> Boolean = { false }): StorageBreakdown {
        val sums = HashMap<FileCategory, Long>()
        fun walk(dir: File) {
            val children = dir.listFiles() ?: return
            for (child in children) {
                if (isCancelled()) return
                if (child.name == FileRepository.TRASH_DIR_NAME || FileRepository.isSymlink(child)) continue
                if (child.isDirectory) walk(child)
                else sums.merge(FileCategory.of(child), child.length(), Long::plus)
            }
        }
        walk(root)
        val used = (totalBytes - freeBytes).coerceAtLeast(0)
        val system = (used - sums.values.sum()).coerceAtLeast(0)
        return StorageBreakdown(sums, system, freeBytes, totalBytes)
    }
}

enum class StorageSegment(val label: String) {
    PHOTOS("Fotos"), VIDEOS("Videos"), AUDIO("Audio"), DOCS("Docs"), SYSTEM("Sistema"), FREE("Libre")
}

val StorageBreakdown.usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0)

val StorageBreakdown.usedPercent: Int
    get() = if (totalBytes <= 0) 0 else ((usedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)

/** Agrupa el desglose en los seis tramos de la tarjeta de almacenamiento. */
fun StorageBreakdown.segments(): Map<StorageSegment, Long> {
    fun of(c: FileCategory) = bytesByCategory[c] ?: 0L
    val photos = of(FileCategory.IMAGES)
    val videos = of(FileCategory.VIDEOS)
    val audio = of(FileCategory.AUDIO)
    val docs = of(FileCategory.DOCUMENTS)
    val system = (usedBytes - photos - videos - audio - docs).coerceAtLeast(0)
    return linkedMapOf(
        StorageSegment.PHOTOS to photos, StorageSegment.VIDEOS to videos, StorageSegment.AUDIO to audio,
        StorageSegment.DOCS to docs, StorageSegment.SYSTEM to system, StorageSegment.FREE to freeBytes
    )
}
