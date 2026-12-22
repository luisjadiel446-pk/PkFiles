package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class StorageStatsTest {
    private lateinit var root: File
    @Before fun setUp() { root = Files.createTempDirectory("pkfiles-stats").toFile() }
    @After fun tearDown() { root.deleteRecursively() }
    private fun file(p: String, n: Int) = File(root, p).apply { parentFile.mkdirs(); writeBytes(ByteArray(n)) }

    @Test fun breakdownSumsBytesPerCategory() {
        file("a.jpg", 100); file("d/b.png", 50); file("v.mp4", 200); file("x.dat", 10)
        val b = StorageStats.compute(root, totalBytes = 1000, freeBytes = 500)
        assertEquals(150L, b.bytesByCategory[FileCategory.IMAGES])
        assertEquals(200L, b.bytesByCategory[FileCategory.VIDEOS])
        assertEquals(10L, b.bytesByCategory[FileCategory.OTHER])
        assertEquals(500L - 360L, b.systemBytes)
        assertEquals(500L, b.freeBytes); assertEquals(1000L, b.totalBytes)
    }

    @Test fun systemIsNeverNegative() {
        file("a.jpg", 900)
        assertEquals(0L, StorageStats.compute(root, totalBytes = 1000, freeBytes = 900).systemBytes)
    }

    @Test fun statsSkipTrash() {
        file(".PkFiles-trash/i/big.jpg", 999)
        assertEquals(0L, StorageStats.compute(root, 1000, 500).bytesByCategory[FileCategory.IMAGES] ?: 0L)
    }

    @Test fun statsSkipUnreadableFolders() {
        org.junit.Assume.assumeFalse("root puede leer todo", System.getProperty("user.name") == "root")
        val locked = File(root, "locked").apply { mkdir() }; file("locked/s.jpg", 5)
        locked.setReadable(false)
        try {
            assertEquals(0L, StorageStats.compute(root, 1000, 500).bytesByCategory[FileCategory.IMAGES] ?: 0L)
        } finally { locked.setReadable(true) }
    }

    @Test fun cancelStopsScanning() {
        file("a.jpg", 100)
        assertEquals(0L, StorageStats.compute(root, 1000, 500, isCancelled = { true }).bytesByCategory[FileCategory.IMAGES] ?: 0L)
    }

    @Test fun segmentsGroupCategoriesAndSumToTotal() {
        file("a.jpg", 100); file("v.mp4", 200); file("s.mp3", 50); file("d.pdf", 25); file("x.apk", 10); file("z.dat", 5)
        val b = StorageStats.compute(root, totalBytes = 1000, freeBytes = 500)
        val seg = b.segments()
        assertEquals(100L, seg[StorageSegment.PHOTOS]); assertEquals(200L, seg[StorageSegment.VIDEOS])
        assertEquals(50L, seg[StorageSegment.AUDIO]); assertEquals(25L, seg[StorageSegment.DOCS])
        assertEquals(500L - 375L, seg[StorageSegment.SYSTEM]); assertEquals(500L, seg[StorageSegment.FREE])
        assertEquals(1000L, seg.values.sum()); assertEquals(50, b.usedPercent)
    }

    @Test fun percentIsZeroWhenTotalUnknown() {
        assertEquals(0, StorageStats.compute(root, 0, 0).usedPercent)
    }
}
