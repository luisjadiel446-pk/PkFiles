package com.luisjadiel.pkfiles

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class FileEntry(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long
)

class FileRepository(private val storageRoot: File) {
    private val rootPath = storageRoot.canonicalFile

    fun list(directory: File): Result<List<FileEntry>> = runCatching {
        val safe = checked(directory)
        require(safe.isDirectory && safe.canRead()) { "No se puede leer esta carpeta" }
        safe.listFiles()?.map {
            FileEntry(it, it.name, it.isDirectory, it.length(), it.lastModified())
        }?.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            ?: throw IllegalStateException("No se pudo cargar la carpeta")
    }

    fun search(directory: File, query: String): Result<List<FileEntry>> = runCatching {
        val safe = checked(directory)
        require(safe.isDirectory && safe.canRead()) { "No se puede buscar en esta carpeta" }
        if (query.isBlank()) return@runCatching emptyList()
        val matches = mutableListOf<FileEntry>()
        safe.walkTopDown().onEnter { it.canRead() }.forEach {
            if (it != safe && it.name.contains(query.trim(), ignoreCase = true)) {
                matches += FileEntry(it, it.name, it.isDirectory, it.length(), it.lastModified())
            }
        }
        matches.sortedWith(compareByDescending<FileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    fun createDirectory(parent: File, name: String): Result<File> = runCatching {
        val safeParent = checked(parent)
        require(safeParent.isDirectory && name.isValidChildName()) { "Nombre de carpeta no válido" }
        val target = checked(File(safeParent, name))
        require(!target.exists()) { "Ya existe un elemento con ese nombre" }
        check(target.mkdir()) { "No se pudo crear la carpeta" }
        target
    }

    fun rename(source: File, newName: String): Result<File> = runCatching {
        val safe = checked(source)
        require(safe != rootPath && safe.exists() && newName.isValidChildName()) { "Nombre no válido" }
        val target = checked(File(safe.parentFile, newName))
        require(!target.exists()) { "Ya existe un elemento con ese nombre" }
        check(safe.renameTo(target)) { "No se pudo cambiar el nombre" }
        target
    }

    fun copy(source: File, destinationDirectory: File): Result<File> = runCatching {
        val safeSource = checked(source)
        val destination = checked(destinationDirectory)
        require(safeSource.exists() && destination.isDirectory && destination.canWrite()) { "Origen o destino no disponible" }
        require(!destination.toPath().startsWith(safeSource.toPath())) { "No se puede copiar dentro del elemento de origen" }
        val target = checked(File(destination, safeSource.name))
        require(!target.exists()) { "Ya existe un elemento con ese nombre" }
        copyTree(safeSource, target)
        target
    }

    fun move(source: File, destinationDirectory: File): Result<File> = runCatching {
        val safeSource = checked(source)
        val destination = checked(destinationDirectory)
        require(safeSource != rootPath && safeSource.exists() && destination.isDirectory && destination.canWrite()) {
            "Origen o destino no disponible"
        }
        require(!destination.toPath().startsWith(safeSource.toPath())) { "No se puede mover dentro del elemento de origen" }
        val target = checked(File(destination, safeSource.name))
        require(!target.exists()) { "Ya existe un elemento con ese nombre" }
        if (!safeSource.renameTo(target)) {
            copyTree(safeSource, target)
            check(safeSource.deleteRecursively()) { "Se copió, pero no se pudo quitar el origen" }
        }
        target
    }

    fun delete(target: File): Result<Unit> = runCatching {
        val safe = checked(target)
        require(safe != rootPath && safe.exists()) { "No se puede borrar este elemento" }
        check(safe.deleteRecursively()) { "No se pudo borrar el elemento" }
    }

    private fun checked(file: File): File {
        val canonical = file.canonicalFile
        require(canonical.toPath().startsWith(rootPath.toPath())) { "Ruta fuera del almacenamiento permitido" }
        return canonical
    }

    private fun copyTree(source: File, target: File) {
        if (source.isDirectory) {
            check(target.mkdir()) { "No se pudo crear ${target.name}" }
            source.listFiles()?.forEach { child ->
                val safeChild = checked(child)
                copyTree(safeChild, File(target, safeChild.name))
            }
                ?: throw IllegalStateException("No se pudo leer ${source.name}")
        } else {
            FileInputStream(source).use { input ->
                FileOutputStream(target).use { output -> input.copyTo(output) }
            }
        }
    }

    private fun String.isValidChildName(): Boolean =
        isNotBlank() && this != "." && this != ".." && !contains('/') && !contains('\\')
}
