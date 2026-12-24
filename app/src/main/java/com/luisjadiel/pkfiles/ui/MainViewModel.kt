package com.luisjadiel.pkfiles.ui

import android.os.StatFs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.browser.UiMessage
import com.luisjadiel.pkfiles.data.CleanupScanner
import com.luisjadiel.pkfiles.data.FileCategory
import com.luisjadiel.pkfiles.data.FileEntry
import com.luisjadiel.pkfiles.data.FileIndex
import com.luisjadiel.pkfiles.data.IndexedFile
import com.luisjadiel.pkfiles.data.StorageBreakdown
import com.luisjadiel.pkfiles.data.StorageStats
import com.luisjadiel.pkfiles.data.TrashItem
import com.luisjadiel.pkfiles.data.UndoAction
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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
    private val index = app.index.files.filterNotNull()

    // Todo sale del mismo índice y queda preparado antes de abrir cada pantalla.
    val stats: StateFlow<StorageBreakdown?> = index.map {
        val stat = StatFs(app.root.path)
        // La tarjeta de almacenamiento solo cuenta la memoria interna.
        val internal = it.filter { file -> file.path.startsWith(app.root.path + "/") }
        StorageStats.from(internal, stat.blockCountLong * stat.blockSizeLong, stat.availableBytes)
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** null mientras no haya ningún índice. */
    val categories: StateFlow<Map<FileCategory, List<FileEntry>>?> = index.map { files ->
        FileIndex.byCategory(files).mapValues { entry -> entry.value.map(::toEntry) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val recents: StateFlow<List<FileEntry>?> = index.map { FileIndex.recent(it).map(::toEntry) }
        .flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _folders = MutableStateFlow<List<FolderInfo>>(emptyList())
    val folders: StateFlow<List<FolderInfo>> = _folders
    private val _favorites = MutableStateFlow<List<FileEntry>>(emptyList())
    val favorites: StateFlow<List<FileEntry>> = _favorites
    private val _cleanup = MutableStateFlow(CleanupState())
    val cleanup: StateFlow<CleanupState> = _cleanup
    private val _trash = MutableStateFlow<List<TrashItem>>(emptyList())
    val trashItems: StateFlow<List<TrashItem>> = _trash
    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message

    private var favoritesJob: Job? = null
    private var cleanupJob: Job? = null

    init {
        refreshHome()
        loadFavorites()
        refreshTrash()
        viewModelScope.launch(Dispatchers.IO) { app.trash.purgeOlderThan(app.settings.trashRetentionDays) }
        // La limpieza se analiza por adelantado, cuando ya ha cargado lo principal.
        viewModelScope.launch {
            index.first()
            delay(3000)
            if (cleanupJob == null) scanCleanup()
        }
    }

    fun consumeMessage() = _message.update { null }

    fun refreshIndex() = app.index.refresh()

    fun refreshHome() {
        app.index.refresh()
        viewModelScope.launch(Dispatchers.IO) {
            val names = mapOf(
                "Download" to "Descargas", "DCIM" to "DCIM / Cámara", "Documents" to "Documentos", "Pictures" to "Imágenes",
                "Movies" to "Videos", "Music" to "Música", "WhatsApp" to "WhatsApp", "Android" to "Android"
            )
            val found = names.mapNotNull { (folder, label) ->
                // En Android 11 o superior WhatsApp suele guardar en Android/media.
                val modern = File(app.root, "Android/media/com.whatsapp/WhatsApp")
                val file = if (folder == "WhatsApp" && modern.isDirectory) modern else File(app.root, folder)
                if (file.isDirectory) FolderInfo(file, label, file.list()?.size ?: 0, file.lastModified()) else null
            }
            _folders.value = found
            // Las carpetas principales se leen antes de que se toquen.
            val showHidden = app.settings.showHidden
            (listOf(app.root) + found.map { it.file }).forEach { folder ->
                app.files.list(folder, showHidden).onSuccess { app.listings.put(folder, showHidden, it) }
            }
        }
    }

    private fun toEntry(file: IndexedFile): FileEntry =
        FileEntry(File(file.path), file.path.substringAfterLast('/'), false, file.size, file.modified)

    fun loadFavorites() {
        favoritesJob?.cancel()
        favoritesJob = viewModelScope.launch(Dispatchers.IO) {
            val found = app.favorites.all().map { File(it) }.filter { it.exists() }
                .map { FileEntry(it, it.name, it.isDirectory, it.length(), it.lastModified()) }
            ensureActive()
            _favorites.value = found
        }
    }

    fun scanCleanup() {
        cleanupJob?.cancel()
        cleanupJob = viewModelScope.launch(Dispatchers.IO) {
            val job = coroutineContext[Job]
            val cancelled = { job?.isActive == false }
            val scanners = (listOf(app.root) + app.volumes.roots()).map { CleanupScanner(it) }
            fun publish(change: (CleanupState) -> CleanupState) { ensureActive(); _cleanup.update(change) }
            publish { it.copy(scanning = true) }
            val large = scanners.flatMap { it.largeFiles(isCancelled = cancelled) }.sortedByDescending { it.length() }.take(100)
            publish { it.copy(large = large) }
            val apks = scanners.flatMap { it.oldApks() }
            publish { it.copy(apks = apks) }
            val empty = scanners.flatMap { it.emptyFolders(cancelled) }
            publish { it.copy(emptyFolders = empty) }
            val duplicates = scanners.flatMap { it.duplicates(cancelled) }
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
            app.index.refresh()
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
            app.index.refresh()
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
            app.index.refresh()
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
