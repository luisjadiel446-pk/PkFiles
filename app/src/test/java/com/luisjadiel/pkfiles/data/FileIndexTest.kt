package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class FileIndexTest {
    private lateinit var root: File
    @Before fun setUp() { root = Files.createTempDirectory("pkfiles-idx").toFile().canonicalFile }
    @After fun tearDown() { root.deleteRecursively() }
    private fun file(p: String, t: Long = 1000, text: String = "x") = File(root, p).apply { parentFile.mkdirs(); writeText(text); setLastModified(t) }
    private fun names(list: List<IndexedFile>) = list.map { it.path.substringAfterLast('/') }

    @Test fun categoriesAndRecentsAreNewestFirstAndSkipHiddenAndPrivate() {
        file("a.jpg", 1000); file("d/b.png", 2000); file("c.mp3", 3000)
        file("Android/data/x.jpg", 5000); file("Android/obb/o.jpg", 5000); file("Android/media/w/m.jpg", 4000)
        file(".h/y.jpg", 5000); file(".PkFiles-trash/t.jpg", 5000)
        val index = FileIndex.scan(root)
        assertEquals(listOf("m.jpg", "b.png", "a.jpg"), names(FileIndex.byCategory(index)[FileCategory.IMAGES]!!))
        assertEquals(listOf("m.jpg", "c.mp3"), names(FileIndex.recent(index, 2)))
    }

    @Test fun doesNotFollowSymlinks() {
        val outside = Files.createTempDirectory("pkfiles-out").toFile()
        try {
            File(outside, "s.jpg").writeText("x")
            Files.createSymbolicLink(File(root, "link").toPath(), outside.toPath())
            assertTrue(FileIndex.scan(root).isEmpty())
        } finally { outside.deleteRecursively() }
    }

    @Test fun cacheRoundTripAndCorruptCacheIsIgnored() {
        file("a b\ttab.txt", 1234, "hola")
        val cache = File(root, ".cache.bin")
        val index = FileIndex.scan(root)
        FileIndex.save(cache, index)
        assertEquals(index, FileIndex.load(cache))
        cache.writeText("basura")
        assertNull(FileIndex.load(cache))
    }

    @Test fun repositoryPublishesCacheThenRefreshes() = runBlocking {
        file("new.txt", 2000)
        val cache = File(root, ".cache.bin")
        FileIndex.save(cache, listOf(IndexedFile(File(root, "old.txt").path, 1, 1)))
        val repo = IndexRepository(root, cache, this, Dispatchers.Unconfined)
        val seen = mutableListOf<List<String>>()
        repo.onPublish = { seen += names(FileIndex.recent(it)) }
        repo.refresh()
        assertEquals(listOf(listOf("old.txt"), listOf("new.txt")), seen)
        assertEquals(listOf("new.txt"), names(FileIndex.recent(FileIndex.load(cache)!!)))
    }
}
