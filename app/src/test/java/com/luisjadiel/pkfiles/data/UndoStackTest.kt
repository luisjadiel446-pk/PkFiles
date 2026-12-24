package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class UndoStackTest {
    private lateinit var root: File
    private lateinit var files: FileRepository
    private lateinit var trash: TrashRepository
    private lateinit var undo: UndoStack

    @Before fun setUp() {
        root = Files.createTempDirectory("pkfiles-undo").toFile()
        files = FileRepository(root); trash = TrashRepository(root); undo = UndoStack(files, trash)
    }
    @After fun tearDown() { root.deleteRecursively() }

    @Test fun undoTrashRestoresFiles() {
        val f = File(root, "a.txt").apply { writeText("a") }
        val item = trash.moveToTrash(f).getOrThrow()
        undo.push(UndoAction.Trashed(listOf(item.id)))
        assertTrue(undo.canUndo())
        assertTrue(undo.undo().isSuccess)
        assertEquals("a", File(root, "a.txt").readText())
    }

    @Test fun undoMoveMovesBack() {
        val f = File(root, "a.txt").apply { writeText("a") }
        val d = File(root, "d").apply { mkdir() }
        val moved = files.move(f, d).getOrThrow()
        undo.push(UndoAction.Moved(listOf(moved to f)))
        undo.undo().getOrThrow()
        assertTrue(File(root, "a.txt").exists()); assertFalse(moved.exists())
    }

    @Test fun undoCopyDeletesCopiesOnly() {
        val f = File(root, "a.txt").apply { writeText("a") }
        val d = File(root, "d").apply { mkdir() }
        val copy = files.copy(f, d).getOrThrow()
        undo.push(UndoAction.Copied(listOf(copy)))
        undo.undo().getOrThrow()
        assertFalse(copy.exists()); assertTrue(f.exists())
    }

    @Test fun stackKeepsOnlyLastTen() {
        repeat(12) { undo.push(UndoAction.Copied(emptyList())) }
        var count = 0
        while (undo.canUndo()) { undo.undo(); count++ }
        assertEquals(10, count)
    }

    @Test fun undoOnEmptyReturnsFailure() {
        assertFalse(undo.canUndo())
        assertTrue(undo.undo().isFailure)
    }
}
