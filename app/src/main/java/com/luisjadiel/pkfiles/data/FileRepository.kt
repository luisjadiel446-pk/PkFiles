package com.luisjadiel.pkfiles.data

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.attribute.BasicFileAttributes

data class FileEntry(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long
)

data class FileProperties(
    val name: String,
    val path: String,
    val sizeBytes: Long,
    val itemCount: Int,
    val modified: Long,
    val isDirectory: Boolean
)

enum class ConflictPolicy { FAIL, REPLACE, KEEP_BOTH, SKIP }

fun interface ProgressListener {
    fun onProgress(doneBytes: Long, totalBytes: Long, currentName: String)
}

class OperationCancelledException : Exception("Operación cancelada")

/** El elemento ya existía en el destino y la política elegida fue omitirlo. */
class ItemSkippedException : Exception("Elemento omitido")

class FileRepository(private val storageRoot: File, private val extraRoots: () -> List<File> = { emptyList() }) {
    private val rootPath = storageRoot.canonicalFile

    /** Memoria interna más las tarjetas SD y unidades USB conectadas en este momento. */
    private fun roots(): List<File> = listOf(rootPath) + extraRoots().map { it.canonicalFile }

    fun list(directory: File, showHidden: Boolean = true): Result<List<FileEntry>> = runCatching {
        val safe = checked(directory)
        require(safe.isDirectory && safe.canRead()) { "No se puede leer esta carpeta" }
        safe.listFiles()
            ?.filter { it.name != TRASH_DIR_NAME && (showHidden || !it.name.startsWith(".")) }
            ?.map { it.toEntry() }
            ?.sortedWith(ENTRY_ORDER)
            ?: throw IllegalStateException("No se pudo cargar la carpeta")
    }

    fun search(
        directory: File,
        query: String,
        isCancelled: () -> Boolean = { false },
        limit: Int = 500
    ): Result<List<FileEntry>> = runCatching {
        val safe = checked(directory)
        require(safe.isDirectory && safe.canRead()) { "No se puede buscar en esta carpeta" }
        val needle = query.trim()
        if (needle.isEmpty()) return@runCatching emptyList()
        val matches = mutableListOf<FileEntry>()
        val pending = ArrayDeque<File>().apply { add(safe) }
        while (pending.isNotEmpty() && !isCancelled() && matches.size < limit) {
            val folder = pending.removeFirst()
            val children = folder.listFiles() ?: continue
            for (child in children) {
                if (isCancelled() || matches.size >= limit) break
                if (child.name == TRASH_DIR_NAME) continue
                if (child.name.contains(needle, ignoreCase = true)) matches += child.toEntry()
                if (child.isDirectory && !isSymlink(child) && child.canRead()) pending.add(child)
            }
        }
        matches.sortedWith(ENTRY_ORDER)
    }

    fun createDirectory(parent: File, name: String): Result<File> = runCatching {
        val safeParent = checked(parent)
        require(safeParent.isDirectory && name.isValidChildName()) { "Nombre de carpeta no válido" }
        val target = checked(File(safeParent, name))
        require(!target.exists()) { "Ya existe un elemento con ese nombre" }
        check(target.mkdir()) { "No se pudo crear la carpeta" }
        target
    }

    fun createTextFile(parent: File, name: String, content: String = ""): Result<File> = runCatching {
        val safeParent = checked(parent)
        require(safeParent.isDirectory && name.isValidChildName()) { "Nombre de archivo no válido" }
        val target = checked(File(safeParent, name))
        require(!target.exists()) { "Ya existe un elemento con ese nombre" }
        target.writeText(content)
        target
    }

    fun rename(source: File, newName: String): Result<File> = runCatching {
        val safe = checked(source)
        require(safe !in roots() && safe.exists() && newName.isValidChildName()) { "Nombre no válido" }
        // Sin `canonicalFile` sobre el destino: en tarjetas FAT devolvería el nombre antiguo.
        val target = File(safe.parentFile, newName)
        if (newName != safe.name && newName.equals(safe.name, ignoreCase = true)) {
            // Solo cambian mayúsculas: se pasa por un nombre temporal.
            val temp = File(safe.parentFile, ".${safe.name}.pkren")
            require(!temp.exists() && safe.renameTo(temp)) { "No se pudo cambiar el nombre" }
            if (!temp.renameTo(target)) { temp.renameTo(safe); throw IllegalStateException("No se pudo cambiar el nombre") }
        } else {
            require(!target.exists()) { "Ya existe un elemento con ese nombre" }
            check(safe.renameTo(target)) { "No se pudo cambiar el nombre" }
        }
        target
    }

    fun copy(
        source: File,
        destinationDirectory: File,
        policy: ConflictPolicy = ConflictPolicy.FAIL,
        progress: ProgressListener? = null,
        isCancelled: () -> Boolean = { false }
    ): Result<File> = runCatching {
        val safeSource = checked(source)
        val destination = checked(destinationDirectory)
        require(safeSource.exists() && destination.isDirectory && destination.canWrite()) { "Origen o destino no disponible" }
        require(!destination.toPath().startsWith(safeSource.toPath())) { "No se puede copiar dentro del elemento de origen" }
        val target = resolveTarget(safeSource, destination, policy)
        transfer(safeSource, target, replace = policy == ConflictPolicy.REPLACE, progress, isCancelled)
        target
    }

    fun move(
        source: File,
        destinationDirectory: File,
        policy: ConflictPolicy = ConflictPolicy.FAIL,
        progress: ProgressListener? = null,
        isCancelled: () -> Boolean = { false }
    ): Result<File> = runCatching {
        val safeSource = checked(source)
        val destination = checked(destinationDirectory)
        require(safeSource !in roots() && safeSource.exists() && destination.isDirectory && destination.canWrite()) {
            "Origen o destino no disponible"
        }
        require(!destination.toPath().startsWith(safeSource.toPath())) { "No se puede mover dentro del elemento de origen" }
        val target = resolveTarget(safeSource, destination, policy)
        if (isCancelled()) throw OperationCancelledException()
        if (policy != ConflictPolicy.REPLACE && safeSource.renameTo(target)) {
            progress?.onProgress(1, 1, safeSource.name)
        } else {
            transfer(safeSource, target, replace = policy == ConflictPolicy.REPLACE, progress, isCancelled)
            check(deleteTree(safeSource)) { "Se copió, pero no se pudo quitar el origen" }
        }
        target
    }

    fun delete(target: File): Result<Unit> = runCatching {
        // Un enlace simbólico se borra a sí mismo, nunca el contenido al que apunta.
        val safe = if (isSymlink(target)) File(checked(target.absoluteFile.parentFile), target.name) else checked(target)
        require(safe !in roots() && Files.exists(safe.toPath(), LinkOption.NOFOLLOW_LINKS)) { "No se puede borrar este elemento" }
        check(deleteTree(safe)) { "No se pudo borrar el elemento" }
    }

    fun properties(file: File): Result<FileProperties> = runCatching {
        val safe = checked(file)
        require(safe.exists()) { "El elemento no existe" }
        var size = 0L
        var count = 0
        if (safe.isDirectory) {
            walkFiles(safe) { size += it.length(); count++ }
        } else size = safe.length()
        FileProperties(safe.name, safe.absolutePath, size, count, safe.lastModified(), safe.isDirectory)
    }

    private fun resolveTarget(source: File, destination: File, policy: ConflictPolicy): File {
        val target = checked(File(destination, source.name))
        if (!target.exists()) return target
        if (target == source) {
            require(policy == ConflictPolicy.KEEP_BOTH) { "El origen y el destino son el mismo elemento" }
        }
        return when (policy) {
            ConflictPolicy.FAIL -> throw IllegalArgumentException("Ya existe un elemento con ese nombre")
            ConflictPolicy.SKIP -> throw ItemSkippedException()
            ConflictPolicy.REPLACE -> target
            ConflictPolicy.KEEP_BOTH -> uniqueSibling(target)
        }
    }

    private fun uniqueSibling(target: File): File {
        val hasExtension = target.isFile && target.extension.isNotEmpty() && target.nameWithoutExtension.isNotEmpty()
        val base = if (hasExtension) target.nameWithoutExtension else target.name
        val suffix = if (hasExtension) "." + target.extension else ""
        var n = 1
        while (true) {
            val candidate = File(target.parentFile, "$base ($n)$suffix")
            if (!candidate.exists()) return candidate
            n++
        }
    }

    /** Copia a un temporal y renombra al final: nunca deja un destino a medias. */
    private fun transfer(source: File, target: File, replace: Boolean, progress: ProgressListener?, isCancelled: () -> Boolean) {
        val temp = File(target.parentFile, ".${target.name}.pkpart")
        val old = File(target.parentFile, ".${target.name}.pkold")
        deleteTree(temp)
        val total = totalBytes(source)
        val done = LongArray(1)
        try {
            copyTree(source, temp, total, done, progress, isCancelled)
            if (isCancelled()) throw OperationCancelledException()
            // El destino anterior se aparta, no se borra, hasta saber que la copia nueva quedó en su sitio.
            var backedUp = false
            if (replace && target.exists()) {
                deleteTree(old)
                check(target.renameTo(old)) { "No se pudo reemplazar el elemento existente" }
                backedUp = true
            }
            if (!temp.renameTo(target)) {
                if (backedUp) old.renameTo(target)
                throw IllegalStateException("No se pudo terminar la copia")
            }
            if (backedUp) deleteTree(old)
        } catch (e: Throwable) {
            deleteTree(temp)
            throw e
        }
    }

    private fun copyTree(source: File, target: File, total: Long, done: LongArray, progress: ProgressListener?, isCancelled: () -> Boolean) {
        if (isCancelled()) throw OperationCancelledException()
        if (source.isDirectory) {
            check(target.mkdir()) { "No se pudo crear ${target.name}" }
            val children = source.listFiles() ?: throw IllegalStateException("No se pudo leer ${source.name}")
            for (child in children) {
                if (isSymlink(child)) continue
                copyTree(child, File(target, child.name), total, done, progress, isCancelled)
            }
        } else {
            FileInputStream(source).use { input ->
                FileOutputStream(target).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        if (isCancelled()) throw OperationCancelledException()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        done[0] += read
                        progress?.onProgress(done[0], total, source.name)
                    }
                }
            }
        }
    }

    private fun totalBytes(file: File): Long {
        if (!file.isDirectory) return file.length()
        var sum = 0L
        walkFiles(file) { sum += it.length() }
        return sum
    }

    private fun walkFiles(directory: File, visit: (File) -> Unit) {
        val children = directory.listFiles() ?: return
        for (child in children) {
            if (isSymlink(child)) continue
            if (child.isDirectory) walkFiles(child, visit) else visit(child)
        }
    }

    private fun checked(file: File): File {
        val canonical = file.canonicalFile
        require(roots().any { canonical.toPath().startsWith(it.toPath()) }) { "Ruta fuera del almacenamiento permitido" }
        return canonical
    }

    private fun File.toEntry(): FileEntry = try {
        val attrs = Files.readAttributes(toPath(), BasicFileAttributes::class.java)
        FileEntry(this, name, attrs.isDirectory, if (attrs.isDirectory) 0 else attrs.size(), attrs.lastModifiedTime().toMillis())
    } catch (_: java.io.IOException) {
        FileEntry(this, name, false, 0, 0)
    }

    private fun String.isValidChildName(): Boolean =
        isNotBlank() && this != "." && this != ".." && !contains('/') && !contains('\\')

    companion object {
        const val TRASH_DIR_NAME = ".PkFiles-trash"

        private val ENTRY_ORDER: Comparator<FileEntry> =
            compareByDescending<FileEntry> { it.isDirectory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }

        internal fun isSymlink(file: File): Boolean = Files.isSymbolicLink(file.toPath())

        /** Borra un árbol sin seguir enlaces simbólicos: un enlace se quita, no su contenido. */
        internal fun deleteTree(file: File): Boolean = try {
            if (!isSymlink(file) && file.isDirectory) file.listFiles()?.forEach { deleteTree(it) }
            Files.deleteIfExists(file.toPath())
            true
        } catch (e: java.io.IOException) {
            false
        }
    }
}
