package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AndroidMediaTest {
    private lateinit var root: File
    @Before fun setUp() { root = Files.createTempDirectory("pkfiles-media").toFile() }
    @After fun tearDown() { root.deleteRecursively() }
    private fun file(p: String) = File(root, p).apply { parentFile.mkdirs(); writeText("x") }

    @Test fun recentsAndCategoriesIncludeAndroidMediaButNotDataOrObb() {
        file("Android/media/com.whatsapp/WhatsApp/Media/foto.jpg"); file("Android/data/app/c.jpg"); file("Android/obb/app/o.jpg")
        assertEquals(listOf("foto.jpg"), RecentFiles.scan(root).map { it.name })
        assertEquals(listOf("foto.jpg"), CategoryScanner.scan(root, FileCategory.IMAGES).map { it.name })
    }
}
