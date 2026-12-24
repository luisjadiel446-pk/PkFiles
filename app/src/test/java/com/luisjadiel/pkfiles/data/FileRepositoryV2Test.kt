package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class FileRepositoryV2Test {
    private lateinit var root: File
    private lateinit var repo: FileRepository

    @Before fun setUp() {
        root = Files.createTempDirectory("pkfiles-v2").toFile()
        repo = FileRepository(root)
    }

    @After fun tearDown() { root.deleteRecursively() }

    private fun dir(name: String) = File(root, name).apply { mkdirs() }

    @Test fun keepBothAddsNumberedSuffix() {
        val src = File(root, "a.txt").apply { writeText("new") }
        val dest = dir("d")
        File(dest, "a.txt").writeText("old")
        val copied = repo.copy(src, dest, ConflictPolicy.KEEP_BOTH).getOrThrow()
        assertEquals("a (1).txt", copied.name)
        assertEquals("old", File(dest, "a.txt").readText())
        val folder = dir("Fotos"); dir("d/Fotos")
        assertEquals("Fotos (1)", repo.copy(folder, dest, ConflictPolicy.KEEP_BOTH).getOrThrow().name)
    }

    @Test fun replaceOverwritesExistingFile() {
        val src = File(root, "a.txt").apply { writeText("new") }
        val dest = dir("d")
        File(dest, "a.txt").writeText("old")
        repo.copy(src, dest, ConflictPolicy.REPLACE).getOrThrow()
        assertEquals("new", File(dest, "a.txt").readText())
    }

    @Test fun skipFailsWithSkippedExceptionAndLeavesTarget() {
        val src = File(root, "a.txt").apply { writeText("new") }
        val dest = dir("d")
        File(dest, "a.txt").writeText("old")
        val result = repo.copy(src, dest, ConflictPolicy.SKIP)
        assertTrue(result.exceptionOrNull() is ItemSkippedException)
        assertEquals("old", File(dest, "a.txt").readText())
    }

    @Test fun failIsDefaultAndKeepsOldMessage() {
        val src = File(root, "a.txt").apply { writeText("new") }
        val dest = dir("d")
        File(dest, "a.txt").writeText("old")
        assertEquals("Ya existe un elemento con ese nombre", repo.copy(src, dest).exceptionOrNull()?.message)
    }

    @Test fun replaceWithSameItemIsRefusedAndKeepsData() {
        val src = File(root, "a.txt").apply { writeText("keep") }
        assertTrue(repo.copy(src, root, ConflictPolicy.REPLACE).isFailure)
        assertTrue(repo.move(src, root, ConflictPolicy.REPLACE).isFailure)
        assertEquals("keep", src.readText())
    }

    @Test fun cancelDuringCopyRemovesPartialTargetAndKeepsSource() {
        val src = dir("big")
        repeat(3) { File(src, "f$it.bin").writeBytes(ByteArray(200_000)) }
        val dest = dir("d")
        var cancel = false
        val result = repo.copy(src, dest, progress = { _, _, _ -> cancel = true }, isCancelled = { cancel })
        assertTrue(result.exceptionOrNull() is OperationCancelledException)
        assertFalse(File(dest, "big").exists())
        assertEquals(emptyList<String>(), dest.list()!!.toList())
        assertEquals(3, src.listFiles()!!.size)
    }

    @Test fun cancelDuringMoveByCopyKeepsSource() {
        val src = dir("big")
        File(src, "f.bin").writeBytes(ByteArray(200_000))
        val dest = dir("d")
        val result = repo.move(src, dest, ConflictPolicy.REPLACE, isCancelled = { true })
        assertTrue(result.isFailure)
        assertTrue(File(src, "f.bin").exists())
    }

    @Test fun copyIntoOwnSubfolderFails() {
        val folder = dir("p"); val child = dir("p/c")
        assertTrue(repo.copy(folder, child).isFailure)
        assertTrue(repo.move(folder, child).isFailure)
    }

    @Test fun progressReportsTotalBytes() {
        val src = File(root, "a.bin").apply { writeBytes(ByteArray(1000)) }
        val dest = dir("d")
        var lastDone = -1L; var lastTotal = -1L
        repo.copy(src, dest, progress = { done, total, _ -> lastDone = done; lastTotal = total }).getOrThrow()
        assertEquals(1000L, lastTotal)
        assertEquals(1000L, lastDone)
    }

    @Test fun hiddenFilesAreFilteredWhenShowHiddenFalse() {
        File(root, ".secret").writeText("x"); File(root, "vis.txt").writeText("x")
        assertEquals(listOf("vis.txt"), repo.list(root, showHidden = false).getOrThrow().map { it.name })
        assertEquals(2, repo.list(root).getOrThrow().size)
    }

    @Test fun trashFolderIsNeverListedOrSearched() {
        dir(".PkFiles-trash"); File(root, ".PkFiles-trash/found.txt").writeText("x")
        assertTrue(repo.list(root).getOrThrow().none { it.name == ".PkFiles-trash" })
        assertTrue(repo.search(root, "found").getOrThrow().isEmpty())
    }

    @Test fun searchStopsWhenCancelledAndRespectsLimit() {
        repeat(10) { File(root, "m$it.txt").writeText("x") }
        assertEquals(3, repo.search(root, "m", limit = 3).getOrThrow().size)
        assertTrue(repo.search(root, "m", isCancelled = { true }).getOrThrow().isEmpty())
    }

    @Test(timeout = 5000) fun searchSkipsSymlinkLoops() {
        val a = dir("a")
        Files.createSymbolicLink(File(a, "loop").toPath(), root.toPath())
        File(a, "target.txt").writeText("x")
        assertEquals(listOf("target.txt"), repo.search(root, "target").getOrThrow().map { it.name })
        assertTrue(repo.copy(a, dir("d")).isSuccess)
    }

    @Test fun createTextFileRejectsExistingAndInvalidNames() {
        val f = repo.createTextFile(root, "n.txt", "hola").getOrThrow()
        assertEquals("hola", f.readText())
        assertTrue(repo.createTextFile(root, "n.txt").isFailure)
        assertTrue(repo.createTextFile(root, "../x.txt").isFailure)
        assertTrue(repo.createTextFile(root, "..").isFailure)
    }

    @Test fun weirdNamesStayInsideParent() {
        val f = repo.createTextFile(root, "año ñ 😀 .. x.txt").getOrThrow()
        assertEquals(root.canonicalFile, f.parentFile)
        assertTrue(repo.createDirectory(root, "a/b").isFailure)
    }

    @Test fun propertiesCountsFilesRecursively() {
        val d = dir("d"); dir("d/s")
        File(d, "a.txt").writeText("12345"); File(d, "s/b.txt").writeText("123")
        val p = repo.properties(d).getOrThrow()
        assertEquals(8L, p.sizeBytes); assertEquals(2, p.itemCount); assertTrue(p.isDirectory)
    }
}
