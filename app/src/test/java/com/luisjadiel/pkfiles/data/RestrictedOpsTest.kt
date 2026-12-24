package com.luisjadiel.pkfiles.data

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RestrictedOpsTest {
    @get:Rule val tmp = TemporaryFolder()

    private val root by lazy { tmp.root.canonicalFile }
    private val data by lazy { File(root, "Android/data").apply { mkdirs() } }
    private val shared by lazy { File(root, "Download").apply { mkdirs() } }
    private val ops by lazy {
        RestrictedOps(
            isProtected = { it.startsWith(data.path) },
            isShared = { it.startsWith(root.path) },
            isBase = { it == data.path },
            rootOf = { root }
        )
    }

    private fun file(folder: File, name: String, text: String) =
        File(folder, name).apply { parentFile!!.mkdirs(); writeText(text) }

    private fun backups() = File(root, "PkFiles-Copias").walkTopDown().filter { it.isFile }.map { it.readText() }.toList()

    @Test fun writeReplacesAndKeepsBackup() {
        val target = file(data, "app/conf.txt", "viejo")
        ops.write(target, "nuevo".byteInputStream(), backup = true)
        assertEquals("nuevo", target.readText())
        assertEquals(listOf("viejo"), backups())
        assertEquals(listOf("conf.txt"), target.parentFile!!.list()!!.toList())
    }

    @Test fun deleteKeepsBackupOnlyWhenAsked() {
        ops.delete(file(data, "app/a", "uno"), backup = true)
        ops.delete(file(data, "app/b", "dos"), backup = false)
        assertEquals(listOf("uno"), backups())
        assertEquals(0, File(data, "app").list()!!.size)
    }

    @Test fun refusesBaseFolderAndOutsidePaths() {
        assertThrows(IllegalStateException::class.java) { ops.delete(data, backup = false) }
        assertThrows(IllegalStateException::class.java) { ops.delete(file(shared, "x", "x"), backup = false) }
        assertThrows(IllegalStateException::class.java) { ops.mkdir(data, "../fuera") }
        assertThrows(IllegalStateException::class.java) { ops.rename(file(data, "app/c", "c"), "a/b") }
    }

    @Test fun copyOutNeverOverwrites() {
        val source = file(data, "app/save.dat", "partida")
        file(shared, "save.dat", "otra")
        ops.transfer(source, shared, move = false)
        assertEquals("otra", File(shared, "save.dat").readText())
        assertEquals("partida", File(shared, "save (1).dat").readText())
        assertTrue(source.exists())
    }

    @Test fun moveInAndIntoItselfRejected() {
        val source = file(shared, "mod/m.txt", "mod").parentFile!!
        ops.transfer(source, data, move = true)
        assertFalse(source.exists())
        assertEquals("mod", File(data, "mod/m.txt").readText())
        assertThrows(IllegalStateException::class.java) { ops.transfer(File(data, "mod"), File(data, "mod"), move = false) }
    }
}
