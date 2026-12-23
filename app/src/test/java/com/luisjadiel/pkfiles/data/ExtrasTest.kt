package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ExtrasTest {
    private lateinit var dir: File
    @Before fun setUp() { dir = Files.createTempDirectory("pk-extra").toFile().canonicalFile }
    @After fun tearDown() { dir.deleteRecursively() }
    private fun entry(name: String, size: Long, modified: Long, folder: Boolean = false) =
        FileEntry(File(dir, name), name, folder, size, modified)

    @Test fun sortsWithFoldersAlwaysFirst() {
        val list = listOf(entry("b.txt", 1, 30), entry("a.zip", 9, 10), entry("z", 0, 1, folder = true))
        fun names(mode: SortMode) = EntrySorter.sort(list, mode).map { it.name }
        assertEquals(listOf("z", "a.zip", "b.txt"), names(SortMode.NAME))
        assertEquals(listOf("z", "b.txt", "a.zip"), names(SortMode.DATE))
        assertEquals(listOf("z", "a.zip", "b.txt"), names(SortMode.SIZE))
        assertEquals(listOf("z", "b.txt", "a.zip"), names(SortMode.TYPE))
    }

    @Test fun savingTextKeepsEncodingAndLineEndings() {
        val latin = File(dir, "l.txt").apply { writeBytes("año\r\nfin".toByteArray(Charsets.ISO_8859_1)) }
        val opened = TextDocument.openForEdit(latin)!!
        assertEquals("año\nfin", opened.text)
        TextDocument.save(latin, opened.copy(text = "año\nfin\nmás"))
        assertArrayEquals("año\r\nfin\r\nmás".toByteArray(Charsets.ISO_8859_1), latin.readBytes())
        assertEquals(listOf("l.txt"), dir.list()!!.toList())
    }

    @Test fun charactersOutsideTheOriginalEncodingSwitchToUtf8() {
        val latin = File(dir, "l.txt").apply { writeBytes("ñ".toByteArray(Charsets.ISO_8859_1)) }
        TextDocument.save(latin, TextDocument.openForEdit(latin)!!.copy(text = "ñ €"))
        assertEquals("ñ €", latin.readText())
    }

    @Test fun binaryAndHugeFilesCannotBeEdited() {
        assertNull(TextDocument.openForEdit(File(dir, "b").apply { writeBytes(byteArrayOf(0, 1)) }))
        assertNull(TextDocument.openForEdit(File(dir, "h.txt").apply { writeText("aaaa") }, maxBytes = 3))
    }

    @Test fun checksum() {
        val file = File(dir, "a").apply { writeText("abc") }
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Checksum.sha256(file))
    }

    @Test fun batchNamesKeepExtensionsAndNumberInOrder() {
        val files = listOf(File(dir, "x.jpg"), File(dir, "y.png"), File(dir, ".oculto"))
        assertEquals(listOf("Viaje (1).jpg", "Viaje (2).png", "Viaje (3)"), BatchRename.names(files, "Viaje"))
    }
}
