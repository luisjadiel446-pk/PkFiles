package com.luisjadiel.pkfiles

import android.content.Context
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Tarjeta SD o unidad USB montada. */
data class Volume(val root: File, val label: String)

/** Detecta las tarjetas SD y unidades USB y avisa cuando se conectan o se quitan. */
class Volumes(private val context: Context, private val onChanged: () -> Unit) {
    private val manager = context.getSystemService(StorageManager::class.java)
    private val _list = MutableStateFlow(read())
    val list: StateFlow<List<Volume>> = _list

    init {
        manager.registerStorageVolumeCallback(context.mainExecutor, object : StorageManager.StorageVolumeCallback() {
            override fun onStateChanged(volume: StorageVolume) = refresh()
        })
    }

    fun roots(): List<File> = _list.value.map { it.root }

    fun refresh() {
        val found = read()
        if (found != _list.value) {
            _list.value = found
            onChanged()
        }
    }

    private fun read(): List<Volume> = manager.storageVolumes.mapNotNull { volume ->
        val mounted = volume.state == Environment.MEDIA_MOUNTED || volume.state == Environment.MEDIA_MOUNTED_READ_ONLY
        val directory = volume.directory
        if (volume.isPrimary || !mounted || directory == null) null
        else Volume(directory.canonicalFile, volume.getDescription(context))
    }
}
