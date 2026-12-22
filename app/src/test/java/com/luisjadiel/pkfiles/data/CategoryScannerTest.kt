package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class CategoryScannerTest {
    private lateinit var root: File
    @Before fun setUp() { root = Files.createTempDirectory("pkfiles-cat").toFile() }
    @After fun tearDown() { root.deleteRecursively() }
    private fun file(p: String, t: Long) = File(root, p).apply { parentFile.mkdirs(); writeText("x"); setLastModified(t) }

    @Test fun listsOnlyRequestedCategoryNewestFirstSkippingHiddenAndAndroid() {
        file("a.jpg", 1000); file("d/b.png", 2000); file("c.mp3", 3000); file("Android/data/x.jpg", 5000); file(".h/y.jpg", 5000); file(".PkFiles-trash/t.jpg", 5000)
        assertEquals(listOf("b.png", "a.jpg"), CategoryScanner.scan(root, FileCategory.IMAGES).map { it.name })
    }

    @Test fun respectsLimitAndCancel() {
        repeat(4) { file("f$it.jpg", 1000L + it) }
        assertEquals(2, CategoryScanner.scan(root, FileCategory.IMAGES, limit = 2).size)
        assertTrue(CategoryScanner.scan(root, FileCategory.IMAGES, isCancelled = { true }).isEmpty())
    }
}
