package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class TrashRepositoryTest {
    private lateinit var root: File
    private lateinit var trash: TrashRepository

    @Before fun setUp() { root = Files.createTempDirectory("pkfiles-trash").toFile(); trash = TrashRepository(root) }
    @After fun tearDown() { root.deleteRecursively() }

    @Test fun trashThenRestoreBringsBackSameContent() {
        val f = File(root, "a.txt").apply { writeText("contenido") }
        val item = trash.moveToTrash(f).getOrThrow()
        assertFalse(f.exists())
        assertEquals(1, trash.list().size)
        val back = trash.restore(item.id).getOrThrow()
        assertEquals("contenido", back.readText())
        assertEquals(0, trash.list().size)
    }

    @Test fun restoreCreatesMissingParentFolders() {
        val parent = File(root, "x/y").apply { mkdirs() }
        val f = File(parent, "a.txt").apply { writeText("1") }
        val item = trash.moveToTrash(f).getOrThrow()
        File(root, "x").deleteRecursively()
        val back = trash.restore(item.id).getOrThrow()
        assertEquals("1", back.readText())
        assertEquals(File(root, "x/y").canonicalFile, back.parentFile)
    }

    @Test fun restoreKeepsBothWhenNameTaken() {
        val f = File(root, "a.txt").apply { writeText("old") }
        val item = trash.moveToTrash(f).getOrThrow()
        File(root, "a.txt").writeText("new")
        val back = trash.restore(item.id, ConflictPolicy.KEEP_BOTH).getOrThrow()
        assertEquals("a (1).txt", back.name)
        assertEquals("new", File(root, "a.txt").readText())
    }

    @Test fun listIsNewestFirst() {
        val a = trash.moveToTrash(File(root, "a.txt").apply { writeText("a") }).getOrThrow()
        Thread.sleep(5)
        val b = trash.moveToTrash(File(root, "b.txt").apply { writeText("b") }).getOrThrow()
        assertEquals(listOf(b.id, a.id), trash.list().map { it.id })
    }

    @Test fun emptyRemovesEverything() {
        trash.moveToTrash(File(root, "a.txt").apply { writeText("a") })
        trash.moveToTrash(File(root, "b.txt").apply { writeText("b") })
        trash.empty().getOrThrow()
        assertEquals(0, trash.list().size)
    }

    @Test fun purgeOlderThanRemovesOnlyOldItems() {
        val old = trash.moveToTrash(File(root, "old.txt").apply { writeText("o") }).getOrThrow()
        trash.moveToTrash(File(root, "new.txt").apply { writeText("n") }).getOrThrow()
        val later = old.trashedAt + 31L * 24 * 3600 * 1000
        // El elemento nuevo también es "viejo" en ese instante; compruebo con 1 día de retención y un reloj cercano.
        assertEquals(0, trash.purgeOlderThan(30, now = old.trashedAt + 1000))
        assertEquals(2, trash.purgeOlderThan(30, now = later))
        assertEquals(0, trash.list().size)
    }

    @Test fun trashRefusesRootAndTrashFolderItself() {
        assertTrue(trash.moveToTrash(root).isFailure)
        File(root, "a.txt").writeText("a")
        trash.moveToTrash(File(root, "a.txt")).getOrThrow()
        assertTrue(trash.moveToTrash(File(root, ".PkFiles-trash")).isFailure)
        val inside = trash.list().first()
        assertTrue(trash.moveToTrash(File(root, ".PkFiles-trash/${inside.id}")).isFailure)
    }

    @Test fun trashedFolderKeepsNestedFiles() {
        val d = File(root, "d").apply { mkdir() }
        File(d, "s").mkdir(); File(d, "s/n.txt").writeText("nested")
        val item = trash.moveToTrash(d).getOrThrow()
        assertTrue(item.isDirectory)
        val back = trash.restore(item.id).getOrThrow()
        assertEquals("nested", File(back, "s/n.txt").readText())
    }

    @Test fun invalidIdsAreRejected() {
        assertTrue(trash.restore("../x").isFailure)
        assertTrue(trash.deletePermanently("../..").isFailure)
    }
}
