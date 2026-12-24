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

class ReviewFixesTest {
    private lateinit var root: File
    private lateinit var repo: FileRepository

    @Before fun setUp() { root = Files.createTempDirectory("pkfiles-rev").toFile().canonicalFile; repo = FileRepository(root) }
    @After fun tearDown() { root.deleteRecursively() }

    private fun dir(p: String) = File(root, p).apply { mkdirs() }
    private fun link(from: File, to: File) { Files.createSymbolicLink(from.toPath(), to.toPath()) }

    @Test fun zipNamedDotDotWithReplaceDoesNotDeleteParentFolders() {
        val dest = dir("a/dest"); File(dest, "keep.txt").writeText("k"); File(root, "a/sib.txt").writeText("s")
        val zip = File(dest, "...zip")
        ZipOutputStream(FileOutputStream(zip)).use { it.putNextEntry(ZipEntry("x.txt")); it.write("x".toByteArray()); it.closeEntry() }
        ZipTools(root).extract(zip, dest, ConflictPolicy.REPLACE)
        assertTrue(File(dest, "keep.txt").exists()); assertTrue(File(root, "a/sib.txt").exists()); assertTrue(dest.exists())
    }

    @Test fun deleteDoesNotFollowSymlinksInsideFolders() {
        val victim = dir("victim"); val other = dir("other"); File(other, "precious.txt").writeText("p")
        link(File(victim, "lnk"), other)
        repo.delete(victim).getOrThrow()
        assertFalse(victim.exists()); assertTrue(File(other, "precious.txt").exists())
    }

    @Test fun deleteOfASymlinkRemovesOnlyTheLink() {
        val other = dir("other"); File(other, "precious.txt").writeText("p")
        val lnk = File(root, "lnk"); link(lnk, other)
        repo.delete(lnk).getOrThrow()
        assertFalse(Files.exists(lnk.toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS)); assertTrue(File(other, "precious.txt").exists())
    }

    @Test fun emptyingTrashDoesNotFollowSymlinks() {
        val trash = TrashRepository(root)
        val folder = dir("f"); val other = dir("other"); File(other, "precious.txt").writeText("p")
        link(File(folder, "lnk"), other)
        trash.moveToTrash(folder).getOrThrow(); trash.empty().getOrThrow()
        assertTrue(File(other, "precious.txt").exists())
    }

    @Test fun replaceLeavesNoBackupOrTempFiles() {
        val src = File(root, "a.txt").apply { writeText("new") }; val d = dir("d"); File(d, "a.txt").writeText("old")
        repo.copy(src, d, ConflictPolicy.REPLACE).getOrThrow()
        assertEquals("new", File(d, "a.txt").readText()); assertEquals(listOf("a.txt"), d.list()!!.toList())
    }

    @Test fun undoMoveRestoresOriginalNameAfterKeepBoth() {
        val trash = TrashRepository(root); val undo = UndoStack(repo, trash)
        val f = File(root, "a.txt").apply { writeText("a") }; val d = dir("d"); File(d, "a.txt").writeText("other")
        val moved = repo.move(f, d, ConflictPolicy.KEEP_BOTH).getOrThrow()
        undo.push(UndoAction.Moved(listOf(moved to f)))
        undo.undo().getOrThrow()
        assertEquals("a", File(root, "a.txt").readText()); assertEquals("other", File(d, "a.txt").readText())
    }

    @Test fun failedUndoKeepsRemainingActionAvailable() {
        val trash = TrashRepository(root); val undo = UndoStack(repo, trash)
        undo.push(UndoAction.Trashed(listOf("no-existe")))
        assertTrue(undo.undo().isFailure)
        assertTrue(undo.canUndo())
    }
}
