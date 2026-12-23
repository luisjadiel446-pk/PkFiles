package com.luisjadiel.pkfiles.restricted

import android.os.ParcelFileDescriptor
import com.luisjadiel.pkfiles.data.RestrictedItem
import com.luisjadiel.pkfiles.data.RestrictedPaths
import java.io.File
import kotlin.system.exitProcess

/**
 * Se ejecuta en un proceso aparte que arranca Shizuku con permisos de ADB.
 * Solo lee, y solo dentro de Android/data y Android/obb.
 */
class RestrictedFilesService : IRestrictedFiles.Stub() {
    private var lastPath: String? = null
    private var lastItems: List<String> = emptyList()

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
