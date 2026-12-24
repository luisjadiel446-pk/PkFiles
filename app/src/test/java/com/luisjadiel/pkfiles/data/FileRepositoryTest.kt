package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class FileRepositoryTest {
    private lateinit var root: File
    private lateinit var repository: FileRepository

    @Before fun setUp() {
        root = Files.createTempDirectory("pkfiles-test").toFile()
        repository = FileRepository(root)
    }

    @After fun tearDown() { root.deleteRecursively() }

    @Test fun listsFoldersBeforeFilesAndSortsNames() {
        File(root, "z.txt").writeText("z")
        File(root, "Beta").mkdir()
        File(root, "Alpha").mkdir()
        File(root, "a.txt").writeText("a")
        assertEquals(listOf("Alpha", "Beta", "a.txt", "z.txt"), repository.list(root).getOrThrow().map { it.name })
    }

    @Test fun searchIsCaseInsensitiveAndFindsNestedNames() {
        File(root, "Fotos").mkdir()
        File(root, "Fotos/Verano.JPG").writeText("x")
        assertEquals(listOf("Verano.JPG"), repository.search(root, "verano").getOrThrow().map { it.name })
    }

    @Test fun renameCopyMoveAndDeleteOperateOnRealFiles() {
        val original = File(root, "uno.txt").apply { writeText("contenido") }
        val renamed = repository.rename(original, "dos.txt").getOrThrow()
        val copyFolder = File(root, "copias").apply { mkdir() }
        val copied = repository.copy(renamed, copyFolder).getOrThrow()
        assertEquals("contenido", copied.readText())
        val destination = File(root, "destino").apply { mkdir() }
        val moved = repository.move(copied, destination).getOrThrow()
        assertTrue(moved.exists())
        repository.delete(moved).getOrThrow()
        assertFalse(moved.exists())
    }

    @Test fun rejectsMovingDirectoryIntoItself() {
        val folder = File(root, "folder").apply { mkdir() }
        val child = File(folder, "child").apply { mkdir() }
        assertTrue(repository.move(folder, child).isFailure)
    }

    @Test fun rejectsRenameThatEscapesParent() {
        val file = File(root, "safe.txt").apply { writeText("ok") }
        assertTrue(repository.rename(file, "../outside.txt").isFailure)
    }
}
