package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class CleanupScannerTest {
    private lateinit var root: File
    private lateinit var scanner: CleanupScanner

    @Before fun setUp() { root = Files.createTempDirectory("pkfiles-clean").toFile(); scanner = CleanupScanner(root) }
    @After fun tearDown() { root.deleteRecursively() }

    private fun file(path: String, bytes: ByteArray): File = File(root, path).apply { parentFile.mkdirs(); writeBytes(bytes) }

    @Test fun largeFilesSortedDescendingAndLimited() {
        file("a.bin", ByteArray(300)); file("b.bin", ByteArray(100)); file("c/d.bin", ByteArray(200)); file("tiny", ByteArray(1))
        assertEquals(listOf("a.bin", "d.bin"), scanner.largeFiles(minBytes = 150, limit = 2).map { it.name })
        assertEquals(listOf("a.bin"), scanner.largeFiles(minBytes = 150, limit = 1).map { it.name })
    }

    @Test fun duplicatesGroupedByContentNotName() {
        file("a.txt", "igual".toByteArray()); file("x/otro.txt", "igual".toByteArray()); file("u.txt", "unico".toByteArray())
        val groups = scanner.duplicates()
        assertEquals(1, groups.size)
        assertEquals(setOf("a.txt", "otro.txt"), groups[0].map { it.name }.toSet())
    }

    @Test fun sameSizeDifferentContentIsNotDuplicate() {
        file("a", "abcd".toByteArray()); file("b", "abce".toByteArray())
        assertTrue(scanner.duplicates().isEmpty())
    }

    @Test fun zeroByteFilesAreNotDuplicates() {
        file("a", ByteArray(0)); file("b", ByteArray(0))
        assertTrue(scanner.duplicates().isEmpty())
    }

    @Test fun emptyFoldersReturnsOutermostOfEmptyChains() {
        File(root, "a/b/c").mkdirs(); File(root, "full").mkdirs(); File(root, "full/f.txt").writeText("x"); File(root, "mixed/empty").mkdirs(); File(root, "mixed/f.txt").writeText("x")
        val names = scanner.emptyFolders().map { it.relativeTo(root).path }.sorted()
        assertEquals(listOf("a", "mixed/empty"), names)
    }

    @Test fun scannerSkipsTrashAndAndroidFolders() {
        file(".PkFiles-trash/x/big.bin", ByteArray(500)); File(root, "Android/data/app").mkdirs()
        assertTrue(scanner.largeFiles(minBytes = 1).isEmpty())
        assertTrue(scanner.emptyFolders().isEmpty())
    }

    @Test(timeout = 5000) fun symlinkLoopsDoNotHang() {
        File(root, "a").mkdir(); Files.createSymbolicLink(File(root, "a/loop").toPath(), root.toPath())
        file("a/f.bin", ByteArray(10))
        assertEquals(1, scanner.largeFiles(minBytes = 1).size)
    }

    @Test fun cancelReturnsPartialWithoutError() {
        file("a.bin", ByteArray(10))
        assertTrue(scanner.largeFiles(minBytes = 1, isCancelled = { true }).isEmpty())
        assertTrue(scanner.duplicates(isCancelled = { true }).isEmpty())
        assertTrue(scanner.emptyFolders(isCancelled = { true }).isEmpty())
    }

    @Test fun apksAreListedOldestFirst() {
        val a = file("new.apk", ByteArray(1)).apply { setLastModified(2000) }
        val b = file("d/old.apk", ByteArray(1)).apply { setLastModified(1000) }
        file("x.txt", ByteArray(1))
        assertEquals(listOf(b, a).map { it.name }, scanner.oldApks().map { it.name })
    }
}
