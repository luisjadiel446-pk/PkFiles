package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ZipBrowserTest {
    private lateinit var dir: File
    @Before fun setUp() { dir = Files.createTempDirectory("pkfiles-zipb").toFile().canonicalFile }
    @After fun tearDown() { dir.deleteRecursively() }

    private fun zip(vararg entries: Pair<String, String>) = File(dir, "a.zip").apply {
        ZipOutputStream(outputStream()).use { z ->
            entries.forEach { (name, text) -> z.putNextEntry(ZipEntry(name)); z.write(text.toByteArray()); z.closeEntry() }
        }
    }

    @Test fun listsFoldersFirstPerLevelEvenWithoutFolderEntries() {
        val all = ZipBrowser.entries(zip("b.txt" to "bb", "docs/x/y.md" to "y", "docs/a.txt" to "a"))
        assertEquals(listOf("docs" to true, "b.txt" to false), ZipBrowser.children(all, "").map { it.name to it.isDirectory })
        assertEquals(listOf("x" to true, "a.txt" to false), ZipBrowser.children(all, "docs/").map { it.name to it.isDirectory })
        assertEquals(2L, ZipBrowser.children(all, "")[1].size)
    }

    @Test fun extractsOneEntryInsideDestination() {
        val out = ZipBrowser.extractEntry(zip("docs/a.txt" to "hola"), "docs/a.txt", File(dir, "cache"))
        assertEquals("hola", out.readText())
        assertTrue(out.path.startsWith(File(dir, "cache").path))
    }

    @Test fun rejectsEscapingAndOversizedEntries() {
        assertThrows(IllegalArgumentException::class.java) { ZipBrowser.extractEntry(zip("../evil.txt" to "x"), "../evil.txt", File(dir, "cache")) }
        assertThrows(IllegalArgumentException::class.java) { ZipBrowser.extractEntry(zip("big.txt" to "12345"), "big.txt", File(dir, "cache"), maxBytes = 3) }
        assertFalse(File(dir, "evil.txt").exists())
    }
}
