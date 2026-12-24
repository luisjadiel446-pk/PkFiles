package com.luisjadiel.pkfiles.data

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Comprime y extrae ZIP dentro de la raíz permitida, sin escribir nunca fuera de ella. */
class ZipTools(root: File, private val extraRoots: () -> List<File> = { emptyList() }) {
    private val rootPath = root.canonicalFile.toPath()

    private fun inRoot(file: File): File {
        val canonical = file.canonicalFile
        require(canonical.toPath().startsWith(rootPath) || extraRoots().any { canonical.toPath().startsWith(it.canonicalFile.toPath()) }) { "Ruta fuera del almacenamiento permitido" }
        return canonical
    }

    fun compress(
        sources: List<File>,
        target: File,
        progress: ProgressListener? = null,
        isCancelled: () -> Boolean = { false }
    ): Result<File> = runCatching {
        require(sources.isNotEmpty()) { "No hay nada que comprimir" }
        val safeSources = sources.map { inRoot(it) }
        val out = inRoot(target)
        require(!out.exists()) { "Ya existe un elemento con ese nombre" }
        require(safeSources.none { out.toPath().startsWith(it.toPath()) }) {
            "El ZIP no puede crearse dentro de lo que se comprime"
        }
        val temp = File(out.parentFile, ".${out.name}.pkpart")
        temp.delete()
        val total = safeSources.sumOf { sizeOf(it) }
        val done = LongArray(1)
        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(temp))).use { zip ->
                safeSources.forEach { addEntry(zip, it, it.name, total, done, progress, isCancelled) }
            }
            if (isCancelled()) throw OperationCancelledException()
            check(temp.renameTo(out)) { "No se pudo terminar el ZIP" }
        } catch (e: Throwable) {
            temp.delete()
            throw e
        }
        out
    }

    fun extract(
        zip: File,
        destinationDirectory: File,
        policy: ConflictPolicy = ConflictPolicy.KEEP_BOTH,
        progress: ProgressListener? = null,
        isCancelled: () -> Boolean = { false }
    ): Result<File> = runCatching {
        val source = inRoot(zip)
        val destination = inRoot(destinationDirectory)
        require(source.isFile && destination.isDirectory && destination.canWrite()) { "Origen o destino no disponible" }
        val rawName = source.nameWithoutExtension
        val baseName = if (rawName.isBlank() || rawName == "." || rawName == ".." || rawName.contains('/') || rawName.contains('\\')) "extraido" else rawName
        var target = File(destination, baseName)
        if (target.exists()) {
            target = when (policy) {
                ConflictPolicy.FAIL -> throw IllegalArgumentException("Ya existe un elemento con ese nombre")
                ConflictPolicy.SKIP -> throw ItemSkippedException()
                ConflictPolicy.REPLACE -> target
                ConflictPolicy.KEEP_BOTH -> generateSequence(1) { it + 1 }
                    .map { File(destination, "$baseName ($it)") }.first { !it.exists() }
            }
        }
        val temp = File(destination, ".${target.name}.pkpart")
        val old = File(destination, ".${target.name}.pkold")
        FileRepository.deleteTree(temp)
        try {
            check(temp.mkdir()) { "No se pudo crear la carpeta temporal" }
            val tempRoot = temp.canonicalFile.toPath()
            ZipFile(source).use { archive ->
                val entries = archive.entries().toList()
                // Validar todos los nombres antes de escribir nada.
                val resolved = entries.map { entry ->
                    val name = entry.name.replace('\\', '/')
                    require(!name.startsWith("/") && !Regex("^[A-Za-z]:").containsMatchIn(name) &&
                        name.split('/').none { it == ".." }) { "El ZIP contiene rutas no permitidas" }
                    val out = File(temp, name).canonicalFile
                    require(out.toPath().startsWith(tempRoot)) { "El ZIP contiene rutas no permitidas" }
                    entry to out
                }
                val total = entries.sumOf { maxOf(0L, it.size) }
                val done = LongArray(1)
                for ((entry, out) in resolved) {
                    if (isCancelled()) throw OperationCancelledException()
                    if (entry.isDirectory) { out.mkdirs(); continue }
                    out.parentFile.mkdirs()
                    archive.getInputStream(entry).use { input ->
                        FileOutputStream(out).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                if (isCancelled()) throw OperationCancelledException()
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                done[0] += read
                                progress?.onProgress(done[0], total, entry.name)
                            }
                        }
                    }
                }
            }
            var backedUp = false
            if (target.exists()) {
                FileRepository.deleteTree(old)
                check(target.renameTo(old)) { "No se pudo reemplazar el elemento existente" }
                backedUp = true
            }
            if (!temp.renameTo(target)) {
                if (backedUp) old.renameTo(target)
                throw IllegalStateException("No se pudo terminar la extracción")
            }
            if (backedUp) FileRepository.deleteTree(old)
        } catch (e: Throwable) {
            FileRepository.deleteTree(temp)
            throw e
        }
        target
    }

    private fun addEntry(
        zip: ZipOutputStream, file: File, entryName: String, total: Long, done: LongArray,
        progress: ProgressListener?, isCancelled: () -> Boolean
    ) {
        if (isCancelled()) throw OperationCancelledException()
        if (FileRepository.isSymlink(file)) return
        if (file.isDirectory) {
            zip.putNextEntry(ZipEntry("$entryName/"))
            zip.closeEntry()
            file.listFiles()?.forEach { addEntry(zip, it, "$entryName/${it.name}", total, done, progress, isCancelled) }
        } else {
            zip.putNextEntry(ZipEntry(entryName))
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    if (isCancelled()) throw OperationCancelledException()
                    val read = input.read(buffer)
                    if (read < 0) break
                    zip.write(buffer, 0, read)
                    done[0] += read
                    progress?.onProgress(done[0], total, file.name)
                }
            }
            zip.closeEntry()
        }
    }

    private fun sizeOf(file: File): Long = when {
        FileRepository.isSymlink(file) -> 0L
        file.isDirectory -> file.listFiles()?.sumOf { sizeOf(it) } ?: 0L
        else -> file.length()
    }
}
