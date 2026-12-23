package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class VolumesTest {
    private lateinit var internal: File
    private lateinit var card: File
    private lateinit var outside: File
    @Before fun setUp() {
        internal = Files.createTempDirectory("pk-int").toFile().canonicalFile
        card = Files.createTempDirectory("pk-sd").toFile().canonicalFile
        outside = Files.createTempDirectory("pk-out").toFile().canonicalFile
    }
    @After fun tearDown() { internal.deleteRecursively(); card.deleteRecursively(); outside.deleteRecursively() }

    private fun repo() = FileRepository(internal) { listOf(card) }

    @Test fun worksOnExtraVolumesButNotOutside() {
        val a = File(internal, "a.txt").apply { writeText("1") }
        val moved = repo().move(a, card).getOrThrow()
        assertEquals(File(card, "a.txt"), moved)
        assertTrue(repo().list(card).isSuccess)
        assertTrue(repo().list(outside).isFailure)
        assertTrue(repo().delete(card).isFailure)
        assertTrue(repo().move(card, internal).isFailure)
    }

    @Test fun trashStaysOnTheSameVolumeAndRestores() {
        val trash = TrashRepository(internal, extraRoots = { listOf(card) })
        val file = File(card, "foto.jpg").apply { writeText("x") }
        val item = trash.moveToTrash(file).getOrThrow()
        assertTrue(File(card, ".PkFiles-trash/${item.id}/data/foto.jpg").exists())
        assertEquals(listOf(item.id), trash.list().map { it.id })
        assertEquals(file, trash.restore(item.id).getOrThrow())
        trash.moveToTrash(file).getOrThrow()
        trash.empty().getOrThrow()
        assertTrue(trash.list().isEmpty())
        assertTrue(trash.moveToTrash(card).isFailure)
    }

    @Test fun zipWorksOnExtraVolume() {
        val file = File(card, "a.txt").apply { writeText("x") }
        assertTrue(ZipTools(internal) { listOf(card) }.compress(listOf(file), File(card, "a.zip")).isSuccess)
    }

    @Test fun renameCanChangeOnlyTheCase() {
        val file = File(internal, "foto.JPG").apply { writeText("x") }
        assertEquals("foto.jpg", repo().rename(file, "foto.jpg").getOrThrow().name)
    }
}
