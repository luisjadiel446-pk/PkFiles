package com.luisjadiel.pkfiles.restricted

import android.os.ParcelFileDescriptor
import com.luisjadiel.pkfiles.data.RestrictedItem
import com.luisjadiel.pkfiles.data.RestrictedOps
import com.luisjadiel.pkfiles.data.RestrictedPaths
import java.io.File
import kotlin.system.exitProcess

/**
 * Se ejecuta en un proceso aparte que arranca Shizuku con permisos de ADB.
 * Lee y modifica Android/data y Android/obb; cada ruta se comprueba aquí.
 */
class RestrictedFilesService : IRestrictedFiles.Stub() {
    private val ops = RestrictedOps(RestrictedPaths::isAllowed, RestrictedPaths::isShared, RestrictedPaths::isBase, RestrictedPaths::rootOf)
    private var lastPath: String? = null
    private var lastItems: List<String> = emptyList()

    /** Tras un cambio, la lista guardada ya no sirve. */
    @Synchronized
    private fun change(block: () -> Unit) {
        try {
            block()
        } catch (e: java.io.IOException) {
            throw IllegalStateException(e.message ?: "No se pudo completar la acción")
        } finally {
            lastPath = null
        }
    }

    override fun mkdir(parent: String, name: String) = change { ops.mkdir(File(parent), name) }
    override fun rename(path: String, name: String) = change { ops.rename(File(path), name) }
    override fun remove(path: String, backup: Boolean) = change { ops.delete(File(path), backup) }
    override fun transfer(source: String, folder: String, move: Boolean) =
        change { ops.transfer(File(source), File(folder), move) }

    override fun write(path: String, data: ParcelFileDescriptor, backup: Boolean) = change {
        ParcelFileDescriptor.AutoCloseInputStream(data).use { ops.write(File(path), it, backup) }
    }

    override fun destroy() {
        exitProcess(0)
    }

    private fun checked(path: String): File {
        val file = File(path).canonicalFile
        require(RestrictedPaths.isAllowed(file.path)) { "Ruta no permitida" }
        return file
    }

    @Synchronized
    override fun count(path: String): Int {
        val folder = checked(path)
        val children = folder.listFiles() ?: throw IllegalStateException("No se pudo leer la carpeta")
        lastItems = children
            .sortedWith(compareByDescending<File> { it.isDirectory }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
            .map { RestrictedPaths.encode(RestrictedItem(it.name, it.isDirectory, it.length(), it.lastModified())) }
        lastPath = folder.path
        return lastItems.size
    }

    /** Por partes: una llamada entre procesos no admite más de 1 MB. */
    @Synchronized
    override fun list(path: String, offset: Int, limit: Int): Array<String> {
        if (checked(path).path != lastPath) count(path)
        return lastItems.drop(offset).take(limit).toTypedArray()
    }

    override fun open(path: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(checked(path), ParcelFileDescriptor.MODE_READ_ONLY)
}
