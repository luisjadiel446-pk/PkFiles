package com.luisjadiel.pkfiles.data

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ZipToolsTest {
    private lateinit var root: File
    private lateinit var zip: ZipTools

    @Before fun setUp() { root = Files.createTempDirectory("pkfiles-zip").toFile(); zip = ZipTools(root) }
    @After fun tearDown() { root.deleteRecursively() }

    private fun maliciousZip(entryName: String): File {
        val f = File(root, "bad.zip")
        ZipOutputStream(FileOutputStream(f)).use { it.putNextEntry(ZipEntry(entryName)); it.write("x".toByteArray()); it.closeEntry() }
        return f
    }

    @Test fun roundTripKeepsFilesAndFolders() {
        val src = File(root, "Docs").apply { mkdir() }
        File(src, "a.txt").writeText("hola"); File(src, "sub").mkdir(); File(src, "sub/b.txt").writeText("mundo")
        val z = zip.compress(listOf(src), File(root, "out.zip")).getOrThrow()
        val outDir = File(root, "dest").apply { mkdir() }
        val extracted = zip.extract(z, outDir).getOrThrow()
        assertEquals("out", extracted.name)
        assertEquals("hola", File(extracted, "Docs/a.txt").readText())
        assertEquals("mundo", File(extracted, "Docs/sub/b.txt").readText())
    }

    @Test fun extractRejectsParentTraversalEntries() {
        val bad = maliciousZip("../evil.txt")
        val dest = File(root, "dest").apply { mkdir() }
        assertTrue(zip.extract(bad, dest).isFailure)
        assertFalse(File(root, "evil.txt").exists())
        assertFalse(File(dest, "evil.txt").exists())
        assertEquals(emptyList<String>(), dest.list()!!.toList())
    }

    @Test fun extractRejectsAbsolutePathEntries() {
        val bad = maliciousZip("/abs.txt")
        val dest = File(root, "dest").apply { mkdir() }
        assertTrue(zip.extract(bad, dest).isFailure)
        assertEquals(emptyList<String>(), dest.list()!!.toList())
    }

    @Test fun extractRejectsBackslashTraversal() {
        val bad = maliciousZip("..\\evil.txt")
        val dest = File(root, "dest").apply { mkdir() }
        assertTrue(zip.extract(bad, dest).isFailure)
        assertFalse(File(root, "evil.txt").exists())
    }

    @Test fun compressRefusesTargetInsideSources() {
        val src = File(root, "Docs").apply { mkdir() }
        assertTrue(zip.compress(listOf(src), File(src, "out.zip")).isFailure)
    }

    @Test fun compressRefusesExistingTarget() {
        val src = File(root, "a.txt").apply { writeText("x") }
        val t = File(root, "out.zip").apply { writeText("old") }
        assertTrue(zip.compress(listOf(src), t).isFailure)
        assertEquals("old", t.readText())
    }

    @Test fun cancelRemovesPartialZip() {
        val src = File(root, "big.bin").apply { writeBytes(ByteArray(500_000)) }
        val target = File(root, "out.zip")
        val r = zip.compress(listOf(src), target, isCancelled = { true })
        assertTrue(r.exceptionOrNull() is OperationCancelledException)
        assertFalse(target.exists())
        assertTrue(root.list()!!.none { it.endsWith(".pkpart") })
    }

    @Test fun extractIntoNewFolderKeepsBothWhenNameTaken() {
        val src = File(root, "a.txt").apply { writeText("x") }
        val z = zip.compress(listOf(src), File(root, "pack.zip")).getOrThrow()
        val dest = File(root, "d").apply { mkdir() }
        assertEquals("pack", zip.extract(z, dest).getOrThrow().name)
        assertEquals("pack (1)", zip.extract(z, dest).getOrThrow().name)
    }
}
