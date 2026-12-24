package com.luisjadiel.pkfiles.data

import java.io.File
import java.io.InputStream

/**
 * Cambios dentro de Android/data y obb. Todo error es IllegalStateException
 * porque es de los pocos que llegan de un proceso a otro.
 */
class RestrictedOps(
    private val isProtected: (String) -> Boolean,
    private val isShared: (String) -> Boolean,
    private val isBase: (String) -> Boolean,
    private val rootOf: (File) -> File
) {
    fun mkdir(parent: File, name: String) {
        val folder = File(editableParent(parent), valid(name))
        check(!folder.exists()) { "Ya existe “$name”" }
        check(folder.mkdir()) { "No se pudo crear la carpeta" }
    }

    fun rename(file: File, name: String) {
        val source = editable(file)
        val target = File(source.parentFile, valid(name))
        check(!target.exists()) { "Ya existe “$name”" }
        check(source.renameTo(target)) { "No se pudo renombrar" }
    }

    fun delete(file: File, backup: Boolean) {
        val target = editable(file)
        if (backup) backUp(target)
        check(target.deleteRecursively()) { "No se pudo borrar" }
    }

    /** Crea o reemplaza `file`. Se escribe aparte y se cambia al final para no dejarlo a medias. */
    fun write(file: File, data: InputStream, backup: Boolean) {
        val target = editable(file)
        check(!target.isDirectory) { "Es una carpeta" }
        if (backup && target.exists()) backUp(target)
        val partial = File(target.parentFile, "${target.name}.pktmp")
        try {
            partial.outputStream().use { data.copyTo(it) }
            check(partial.renameTo(target)) { "No se pudo guardar" }
        } finally {
            partial.delete()
        }
    }

    /** Copia o mueve sin sobrescribir nada: si el nombre existe se le añade un número. */
    fun transfer(source: File, folder: File, move: Boolean) {
        val from = source.canonicalFile
        val into = folder.canonicalFile
        check(isProtected(from.path) || isProtected(into.path)) { "Ruta no permitida" }
        check(isShared(from.path) && isShared(into.path)) { "Ruta no permitida" }
        check(!move || !isBase(from.path)) { "Esta carpeta no se puede mover" }
        check(from.exists()) { "“${from.name}” ya no existe" }
        check(into.isDirectory) { "El destino no existe" }
        check(!into.toPath().startsWith(from.toPath())) { "No se puede copiar una carpeta dentro de sí misma" }
        val target = freeName(into, from.name, from.isDirectory)
        if (move && from.renameTo(target)) return
        checkSpace(from, into)
        if (!from.copyRecursively(target)) {
            target.deleteRecursively()
            error("No se pudo copiar")
        }
        if (move) check(from.deleteRecursively()) { "Se copió, pero no se pudo borrar el original" }
    }

    private fun editable(file: File): File {
        val result = file.canonicalFile
        check(isProtected(result.path) && !isBase(result.path)) { "Ruta no permitida" }
        return result
    }

    private fun editableParent(folder: File): File {
        val result = folder.canonicalFile
        check(isProtected(result.path)) { "Ruta no permitida" }
        return result
    }

    private fun valid(name: String): String {
        check(name.isNotBlank() && '/' !in name && name != "." && name != "..") { "Nombre no válido" }
        return name
    }

    private fun backUp(file: File) {
        val root = rootOf(file)
        val copies = File(root, "PkFiles-Copias/${System.currentTimeMillis()}")
        val target = File(copies, file.relativeTo(root).path)
        checkSpace(file, root)
        target.parentFile!!.mkdirs()
        check(file.copyRecursively(target)) { "No se pudo guardar la copia" }
    }

    private fun checkSpace(source: File, destination: File) {
        val size = source.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        check(size < destination.usableSpace) { "No hay espacio suficiente" }
    }

    private fun freeName(folder: File, name: String, isDirectory: Boolean): File {
        var candidate = File(folder, name)
        var number = 1
        val dot = name.lastIndexOf('.')
        val (base, extension) = if (dot > 0 && !isDirectory) name.substring(0, dot) to name.substring(dot) else name to ""
        while (candidate.exists()) candidate = File(folder, "$base (${number++})$extension")
        return candidate
    }
}
