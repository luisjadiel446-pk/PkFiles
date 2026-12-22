package com.luisjadiel.pkfiles.ui

import android.os.StatFs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.browser.UiMessage
import com.luisjadiel.pkfiles.data.CategoryScanner
import com.luisjadiel.pkfiles.data.CleanupScanner
import com.luisjadiel.pkfiles.data.FileCategory
import com.luisjadiel.pkfiles.data.FileEntry
import com.luisjadiel.pkfiles.data.RecentFiles
import com.luisjadiel.pkfiles.data.StorageBreakdown
import com.luisjadiel.pkfiles.data.StorageStats
import com.luisjadiel.pkfiles.data.TrashItem
import com.luisjadiel.pkfiles.data.UndoAction
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FolderInfo(val file: File, val label: String, val itemCount: Int, val modified: Long)

data class CleanupState(
    val scanning: Boolean = false,
    val scanned: Boolean = false,
    val large: List<File> = emptyList(),
    val duplicates: List<List<File>> = emptyList(),
    val emptyFolders: List<File> = emptyList(),
    val apks: List<File> = emptyList()
)

/** Estado compartido por Inicio, Categorías, Limpieza, Recientes y Papelera. */
class MainViewModel(private val app: PkFilesApp) : ViewModel() {
    private val _stats = MutableStateFlow<StorageBreakdown?>(null)
    val stats: StateFlow<StorageBreakdown?> = _stats
    private val _folders = MutableStateFlow<List<FolderInfo>>(emptyList())
    val folders: StateFlow<List<FolderInfo>> = _folders
    private val _recents = MutableStateFlow<List<FileEntry>>(emptyList())
    val recents: StateFlow<List<FileEntry>> = _recents
    private val _category = MutableStateFlow<List<FileEntry>>(emptyList())
    val category: StateFlow<List<FileEntry>> = _category
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading
    private val _cleanup = MutableStateFlow(CleanupState())
    val cleanup: StateFlow<CleanupState> = _cleanup
    private val _trash = MutableStateFlow<List<TrashItem>>(emptyList())
    val trashItems: StateFlow<List<TrashItem>> = _trash
    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message

    private var statsJob: Job? = null
    private var listJob: Job? = null
    private var cleanupJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) { app.trash.purgeOlderThan(app.settings.trashRetentionDays) }
    }

    fun consumeMessage() = _message.update { null }

    fun refreshHome() {
        statsJob?.cancel()
        statsJob = viewModelScope.launch(Dispatchers.IO) {
            val stat = StatFs(app.root.path)
            val job = coroutineContext[Job]
            val breakdown = StorageStats.compute(
                app.root, stat.blockCountLong * stat.blockSizeLong, stat.availableBytes, isCancelled = { job?.isActive == false }
            )
            ensureActive() // un cálculo cancelado está incompleto: no se publica
            _stats.value = breakdown
        }
        viewModelScope.launch(Dispatchers.IO) {
            val names = mapOf(
                "Download" to "Descargas", "DCIM" to "DCIM / Cámara", "Documents" to "Documentos", "Pictures" to "Imágenes",
                "Movies" to "Videos", "Music" to "Música", "WhatsApp" to "WhatsApp", "Android" to "Android"
            )
            _folders.value = names.mapNotNull { (folder, label) ->
                // En Android 11 o superior WhatsApp suele guardar en Android/media.
                val modern = File(app.root, "Android/media/com.whatsapp/WhatsApp")
                val file = if (folder == "WhatsApp" && modern.isDirectory) modern else File(app.root, folder)
                if (file.isDirectory) FolderInfo(file, label, file.list()?.size ?: 0, file.lastModified()) else null
            }
        }
    }

    private fun toEntries(files: List<File>) = files.map { FileEntry(it, it.name, it.isDirectory, it.length(), it.lastModified()) }

    fun loadCategory(category: FileCategory) {
        listJob?.cancel()
        _category.value = emptyList()
        _loading.value = true
        listJob = viewModelScope.launch(Dispatchers.IO) {
            val job = coroutineContext[Job]
            val found = toEntries(CategoryScanner.scan(app.root, category, isCancelled = { job?.isActive == false }))
            ensureActive()
            _category.value = found
            _loading.value = false
        }
    }

    fun loadFavorites() {
        listJob?.cancel()
        _loading.value = false
        listJob = viewModelScope.launch(Dispatchers.IO) {
            val found = toEntries(app.favorites.all().map { File(it) }.filter { it.exists() })
            ensureActive()
            _category.value = found
        }
    }

    fun loadRecents() {
        listJob?.cancel()
        _loading.value = true
        listJob = viewModelScope.launch(Dispatchers.IO) {
            val job = coroutineContext[Job]
            val found = toEntries(RecentFiles.scan(app.root, isCancelled = { job?.isActive == false }))
            ensureActive()
            _recents.value = found
            _loading.value = false
        }
    }

    fun scanCleanup() {
        cleanupJob?.cancel()
        cleanupJob = viewModelScope.launch(Dispatchers.IO) {
            val job = coroutineContext[Job]
            val cancelled = { job?.isActive == false }
            val scanner = CleanupScanner(app.root)
            fun publish(change: (CleanupState) -> CleanupState) { ensureActive(); _cleanup.update(change) }
            publish { CleanupState(scanning = true) }
            val large = scanner.largeFiles(isCancelled = cancelled)
            publish { it.copy(large = large) }
            val apks = scanner.oldApks()
            publish { it.copy(apks = apks) }
            val empty = scanner.emptyFolders(cancelled)
            publish { it.copy(emptyFolders = empty) }
            val duplicates = scanner.duplicates(cancelled)
            publish { it.copy(duplicates = duplicates, scanning = false, scanned = true) }
        }
    }

    fun createFolder(name: String) = quick { app.files.createDirectory(app.root, name) }
    fun createTextFile(name: String) = quick { app.files.createTextFile(app.root, name) }

    private fun quick(action: () -> Result<*>) {
        viewModelScope.launch(Dispatchers.IO) {
            action().onFailure { e -> _message.value = UiMessage(e.message ?: "No se pudo completar la acción") }
            refreshHome()
        }
    }

    /** Envía archivos a la papelera (con opción de deshacer) y los quita de las listas de limpieza. */
    fun trashFiles(files: List<File>) {
        viewModelScope.launch(Dispatchers.IO) {
            val ids = mutableListOf<String>()
            val done = mutableSetOf<File>()
            files.forEach { f -> app.trash.moveToTrash(f).onSuccess { ids += it.id; done += f } }
            if (ids.isNotEmpty()) app.undo.push(UndoAction.Trashed(ids))
            _cleanup.update { s ->
                s.copy(
                    large = s.large - done, apks = s.apks - done, emptyFolders = s.emptyFolders - done,
                    duplicates = s.duplicates.map { it - done }.filter { it.size > 1 }
                )
            }
            _message.value = UiMessage(
                if (ids.isEmpty()) "No se pudo enviar a la papelera" else "${ids.size} elemento(s) enviados a la papelera",
                canUndo = ids.isNotEmpty()
            )
        }
    }

    fun undo() {
        viewModelScope.launch(Dispatchers.IO) {
            app.undo.undo().fold(
                { _message.value = UiMessage(it) },
                { _message.value = UiMessage(it.message ?: "No se pudo deshacer") }
            )
            refreshTrash()
        }
    }

    fun refreshTrash() {
        viewModelScope.launch(Dispatchers.IO) { _trash.value = app.trash.list() }
    }

    fun restore(item: TrashItem) {
        viewModelScope.launch(Dispatchers.IO) {
            app.trash.restore(item.id).fold(
                { _message.value = UiMessage("Restaurado en ${it.parentFile?.name ?: "su carpeta"}") },
                { _message.value = UiMessage(it.message ?: "No se pudo restaurar") }
            )
            _trash.value = app.trash.list()
        }
    }

    fun deleteForever(item: TrashItem) {
        viewModelScope.launch(Dispatchers.IO) {
            app.trash.deletePermanently(item.id)
            _trash.value = app.trash.list()
        }
    }

    fun emptyTrash() {
        viewModelScope.launch(Dispatchers.IO) {
            app.trash.empty()
            _trash.value = app.trash.list()
            _message.value = UiMessage("Papelera vaciada")
        }
    }
}
