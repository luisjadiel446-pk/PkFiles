package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class RecentFilesTest {
    private lateinit var root: File
    @Before fun setUp() { root = Files.createTempDirectory("pkfiles-recent").toFile() }
    @After fun tearDown() { root.deleteRecursively() }
    private fun file(p: String, t: Long) = File(root, p).apply { parentFile.mkdirs(); writeText("x"); setLastModified(t) }

    @Test fun recentsNewestFirstAndSkipsAndroidDirAndHidden() {
        file("old.txt", 1000); file("new.txt", 3000); file("d/mid.txt", 2000)
        file("Android/data/x.txt", 9000); file(".hidden/h.txt", 9000); file(".PkFiles-trash/t.txt", 9000); file(".dot", 9000)
        assertEquals(listOf("new.txt", "mid.txt", "old.txt"), RecentFiles.scan(root).map { it.name })
    }

    @Test fun recentsRespectLimit() {
        repeat(5) { file("f$it.txt", 1000L + it) }
        assertEquals(listOf("f4.txt", "f3.txt"), RecentFiles.scan(root, limit = 2).map { it.name })
    }

    @Test fun cancelReturnsEmpty() {
        file("a.txt", 1000)
        assertTrue(RecentFiles.scan(root, isCancelled = { true }).isEmpty())
    }
}
