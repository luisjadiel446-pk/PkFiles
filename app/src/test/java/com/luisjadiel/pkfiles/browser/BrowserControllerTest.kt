package com.luisjadiel.pkfiles.browser

import com.luisjadiel.pkfiles.data.*
import com.luisjadiel.pkfiles.ops.OperationsManager
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class BrowserControllerTest {
    private lateinit var root: File
    private lateinit var c: BrowserController
    private lateinit var ops: OperationsManager
    private lateinit var undo: UndoStack
    private lateinit var trash: TrashRepository
    private lateinit var settings: SettingsStore

    private class Mem : KeyValueStore {
        val s = HashMap<String, String>(); val m = HashMap<String, Set<String>>()
        override fun getStrings(key: String) = m[key] ?: emptySet()
        override fun putStrings(key: String, value: Set<String>) { m[key] = value }
        override fun getString(key: String, default: String) = s[key] ?: default
        override fun putString(key: String, value: String) { s[key] = value }
    }

    @Before fun setUp() {
        root = Files.createTempDirectory("pkfiles-ctl").toFile().canonicalFile
        val files = FileRepository(root); trash = TrashRepository(root); undo = UndoStack(files, trash)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        ops = OperationsManager(scope, Dispatchers.Default)
        val store = Mem(); settings = SettingsStore(store)
        c = BrowserController(root, files, trash, undo, ZipTools(root), ops, FavoritesStore(store), settings, scope, Dispatchers.Unconfined, debounceMillis = 0)
    }
    @After fun tearDown() { root.deleteRecursively() }

    private fun file(p: String, text: String = "x") = File(root, p).apply { parentFile.mkdirs(); writeText(text) }
    private fun waitOpsDone() {
        val end = System.currentTimeMillis() + 3000
        while (System.currentTimeMillis() < end) { if (ops.state.value?.finished == true) return; Thread.sleep(5) }
        fail("operación no terminó")
    }

    @Test fun renamesTheSelectionInOrder() {
        val b = file("b.txt"); val a = file("a.txt"); c.reload()
        c.renameSelected("doc", listOf(b, a))
        assertEquals(listOf("doc (1).txt", "doc (2).txt"), c.state.value.entries.map { it.name })
    }

    @Test fun openingFolderLoadsEntries() {
        file("a/b.txt"); file("c.txt")
        c.reload(); assertEquals(listOf("a", "c.txt"), c.state.value.entries.map { it.name })
        c.open(File(root, "a")); assertEquals(listOf("b.txt"), c.state.value.entries.map { it.name })
        assertFalse(c.state.value.atRoot)
    }

    @Test fun backAtRootDoesNothingAndBackFromFolderGoesUp() {
        file("a/b.txt"); c.reload()
        assertFalse(c.up())
        c.open(File(root, "a")); assertTrue(c.up()); assertEquals(root, c.state.value.path)
    }

    @Test fun selectionToggleAndClear() {
        val f = file("a.txt"); c.reload()
        c.toggleSelect(f); assertEquals(setOf(f), c.state.value.selection)
        c.toggleSelect(f); assertTrue(c.state.value.selection.isEmpty())
        c.toggleSelect(f); c.clearSelection(); assertTrue(c.state.value.selection.isEmpty())
    }

    @Test fun backClearsSelectionBeforeLeavingFolder() {
        val f = file("a/x.txt"); c.open(File(root, "a")); c.toggleSelect(f)
        assertTrue(c.up()); assertEquals(File(root, "a"), c.state.value.path); assertTrue(c.state.value.selection.isEmpty())
    }

    @Test fun trashSelectedMovesToTrashAndPushesUndo() {
        val f = file("a.txt"); c.reload(); c.toggleSelect(f); c.trashSelected()
        assertFalse(f.exists()); assertEquals(1, trash.list().size); assertTrue(undo.canUndo())
        assertTrue(c.state.value.message!!.canUndo)
        c.undo(); assertTrue(File(root, "a.txt").exists())
    }

    @Test fun searchFindsNestedAndBlankQueryReloads() {
        file("d/needle.txt"); file("hay.txt"); c.reload()
        c.search("needle"); assertEquals(listOf("needle.txt"), c.state.value.entries.map { it.name })
        c.search(""); assertEquals(2, c.state.value.entries.size)
    }

    @Test fun searchKeepsOnlyLatestQuery() {
        file("a1.txt"); file("b1.txt"); c.reload()
        c.search("a"); c.search("b")
        assertEquals("b", c.state.value.query); assertEquals(listOf("b1.txt"), c.state.value.entries.map { it.name })
    }

    @Test fun hiddenFilesFollowSettings() {
        file(".h.txt"); file("v.txt"); settings.showHidden = false; c.reload()
        assertEquals(listOf("v.txt"), c.state.value.entries.map { it.name })
        settings.showHidden = true; c.reload(); assertEquals(2, c.state.value.entries.size)
    }

    @Test fun copyWithConflictAsksThenResolves() {
        val src = file("a.txt", "new"); File(root, "d").mkdir(); file("d/a.txt", "old"); c.reload()
        c.toggleSelect(src); c.transferSelectedTo(File(root, "d"), moving = false)
        assertEquals(listOf("a.txt"), c.state.value.pendingTransfer!!.conflicts)
        assertEquals("old", File(root, "d/a.txt").readText())
        c.resolvePending(ConflictPolicy.KEEP_BOTH); waitOpsDone()
        assertEquals("new", File(root, "d/a (1).txt").readText()); assertNull(c.state.value.pendingTransfer)
    }

    @Test fun cancelingPendingConflictChangesNothing() {
        val src = file("a.txt", "new"); File(root, "d").mkdir(); file("d/a.txt", "old"); c.reload()
        c.toggleSelect(src); c.transferSelectedTo(File(root, "d"), moving = true)
        c.resolvePending(null)
        assertNull(c.state.value.pendingTransfer); assertTrue(src.exists()); assertEquals("old", File(root, "d/a.txt").readText())
    }

    @Test fun moveThenUndoReturnsFile() {
        val src = file("a.txt"); File(root, "d").mkdir(); c.reload()
        c.toggleSelect(src); c.transferSelectedTo(File(root, "d"), moving = true); waitOpsDone()
        assertTrue(File(root, "d/a.txt").exists()); c.undo(); assertTrue(File(root, "a.txt").exists())
    }

    @Test fun compressAndExtractRoundTrip() {
        val f = file("docs/a.txt", "hola"); c.open(File(root, "docs")); c.toggleSelect(f); c.compress(); waitOpsDone()
        val zip = File(root, "docs/a.zip"); assertTrue(zip.exists())
        ops.dismiss(); c.extract(zip); waitOpsDone()
        assertEquals("hola", File(root, "docs/a/a.txt").readText())
    }

    @Test fun createRenameAndFavorite() {
        c.createFolder("Nueva"); assertTrue(File(root, "Nueva").isDirectory)
        c.createTextFile("n.txt"); assertTrue(File(root, "n.txt").exists())
        c.rename(File(root, "n.txt"), "m.txt"); assertTrue(File(root, "m.txt").exists())
        c.createFolder("Nueva"); assertNotNull(c.state.value.message)
        c.toggleFavorite(File(root, "m.txt")); assertTrue(File(root, "m.txt").absolutePath in c.state.value.favorites)
    }

    @Test fun replaceTransferDoesNotRegisterUndo() {
        val src = file("a.txt", "new"); File(root, "d").mkdir(); file("d/a.txt", "old"); c.reload()
        c.toggleSelect(src); c.transferSelectedTo(File(root, "d"), moving = false, policy = ConflictPolicy.REPLACE); waitOpsDone()
        assertEquals("new", File(root, "d/a.txt").readText()); assertFalse(undo.canUndo())
    }

    @Test fun reloadKeepsActiveSearchResults() {
        file("d/needle.txt"); file("hay.txt"); c.reload()
        c.search("needle"); c.reload()
        assertEquals(listOf("needle.txt"), c.state.value.entries.map { it.name })
    }

    @Test fun openRejectsPathsOutsideRoot() {
        file("a.txt"); c.reload()
        c.open(File("/tmp"))
        assertEquals(root, c.state.value.path); assertNotNull(c.state.value.message)
    }

    @Test fun trashingFromSearchResultsRefreshesThem() {
        val f = file("d/needle.txt"); file("d/needle2.txt"); c.reload()
        c.search("needle"); c.toggleSelect(f); c.trashSelected()
        assertEquals(listOf("needle2.txt"), c.state.value.entries.map { it.name })
    }
}
