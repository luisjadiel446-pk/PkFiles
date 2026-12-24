package com.luisjadiel.pkfiles.browser

import com.luisjadiel.pkfiles.data.BatchRename
import com.luisjadiel.pkfiles.data.ConflictPolicy
import com.luisjadiel.pkfiles.data.FavoritesStore
import com.luisjadiel.pkfiles.data.FileEntry
import com.luisjadiel.pkfiles.data.FileRepository
import com.luisjadiel.pkfiles.data.ItemSkippedException
import com.luisjadiel.pkfiles.data.ListingCache
import com.luisjadiel.pkfiles.data.OperationCancelledException
import com.luisjadiel.pkfiles.data.SettingsStore
import com.luisjadiel.pkfiles.data.TrashRepository
import com.luisjadiel.pkfiles.data.UndoAction
import com.luisjadiel.pkfiles.data.UndoStack
import com.luisjadiel.pkfiles.data.ZipTools
import com.luisjadiel.pkfiles.ops.OperationsManager
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class UiMessage(val text: String, val canUndo: Boolean = false)

data class PendingTransfer(val sources: List<File>, val destination: File, val moving: Boolean, val conflicts: List<String>)

data class BrowserUiState(
    val path: File,
    val atRoot: Boolean = true,
    val entries: List<FileEntry> = emptyList(),
    val selection: Set<File> = emptySet(),
    val query: String = "",
    val loading: Boolean = false,
    val favorites: Set<String> = emptySet(),
    val message: UiMessage? = null,
    val pendingTransfer: PendingTransfer? = null
)

/** Lógica del explorador de carpetas, sin dependencias de Android para poder probarla en JVM. */
class BrowserController(
    root: File,
    private val files: FileRepository,
    private val trash: TrashRepository,
    private val undo: UndoStack,
    private val zip: ZipTools,
    private val ops: OperationsManager,
    private val favorites: FavoritesStore,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val debounceMillis: Long = 300,
    startPath: File = root,
    private val cache: ListingCache = ListingCache(),
    private val onChanged: () -> Unit = {}
) {
    private val rootDir = root.canonicalFile
    private val _state = MutableStateFlow(BrowserUiState(path = startPath.canonicalFile, atRoot = startPath.canonicalFile == rootDir))
    val state: StateFlow<BrowserUiState> = _state

    private var loadJob: Job? = null
    private var searchJob: Job? = null
    private var prefetchJob: Job? = null

    fun reload() {
        // Con una búsqueda activa, recargar significa repetir la búsqueda, no volver a la lista de la carpeta.
        val activeQuery = _state.value.query
        if (activeQuery.isNotBlank()) { search(activeQuery); return }
        searchJob?.cancel()
        loadJob?.cancel()
        loadJob = scope.launch(io) { loadNow() }
    }

    private fun refreshView() {
        onChanged()
        if (_state.value.query.isNotBlank()) reload() else loadNow()
    }

    private fun loadNow() {
        val path = _state.value.path
        _state.update { it.copy(loading = true) }
        val showHidden = settings.showHidden
        cache.get(path, showHidden)?.let { cached ->
            _state.update { s -> if (s.path != path || s.query.isNotEmpty()) s else s.copy(entries = cached, favorites = favorites.all().toSet()) }
        }
        val result = files.list(path, showHidden)
        result.onSuccess { cache.put(path, showHidden, it) }
        _state.update { s ->
            // Si mientras tanto se cambió de carpeta o se empezó una búsqueda, este resultado ya no vale.
            if (s.path != path || s.query.isNotEmpty()) return@update s.copy(loading = false)
            result.fold(
                { s.copy(entries = it, loading = false, favorites = favorites.all().toSet()) },
                { s.copy(entries = emptyList(), loading = false, message = UiMessage(it.message ?: "No se pudo leer esta carpeta")) }
            )
        }
        result.onSuccess { prefetch(it, showHidden) }
    }

    /** Deja leídas las primeras subcarpetas para que abran al instante. */
    private fun prefetch(entries: List<FileEntry>, showHidden: Boolean) {
        prefetchJob?.cancel()
        prefetchJob = scope.launch(io) {
            for (entry in entries.asSequence().filter { it.isDirectory }.take(12)) {
                if (!isActive) break
                if (cache.get(entry.file, showHidden) != null) continue
                files.list(entry.file, showHidden).onSuccess { cache.put(entry.file, showHidden, it) }
            }
        }
    }

    fun open(folder: File) {
        val target = folder.canonicalFile
        if (!target.toPath().startsWith(rootDir.toPath())) {
            _state.update { it.copy(message = UiMessage("Esa carpeta está fuera del almacenamiento permitido")) }
            return
        }
        val cached = cache.get(target, settings.showHidden).orEmpty()
        _state.update { it.copy(path = target, atRoot = target == rootDir, selection = emptySet(), query = "", entries = cached) }
        reload()
    }

    /** Devuelve true si el gesto "atrás" fue consumido dentro de la pantalla. */
    fun up(): Boolean {
        val s = _state.value
        if (s.query.isNotEmpty()) { search(""); return true }
        if (s.selection.isNotEmpty()) { clearSelection(); return true }
        val parent = s.path.parentFile
        if (s.atRoot || parent == null || !parent.canonicalFile.toPath().startsWith(rootDir.toPath())) return false
        open(parent)
        return true
    }

    fun toggleSelect(file: File) = _state.update { s ->
        s.copy(selection = if (file in s.selection) s.selection - file else s.selection + file)
    }

    fun selectAll() = _state.update { s -> s.copy(selection = s.entries.map { it.file }.toSet()) }
    fun clearSelection() = _state.update { it.copy(selection = emptySet()) }
    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun search(query: String) {
        searchJob?.cancel()
        _state.update { it.copy(query = query) }
        if (query.isBlank()) { reload(); return }
        searchJob = scope.launch(io) {
            delay(debounceMillis)
            val job = coroutineContext[Job]
            _state.update { it.copy(loading = true) }
            val result = files.search(_state.value.path, query, isCancelled = { job?.isActive == false })
            if (isActive) _state.update { it.copy(entries = result.getOrDefault(emptyList()), loading = false) }
        }
    }

    fun trashSelected(targets: List<File> = _state.value.selection.toList()) {
        scope.launch(io) {
            val ids = mutableListOf<String>()
            var failed = 0
            targets.forEach { f -> trash.moveToTrash(f).fold({ ids += it.id }, { failed++ }) }
            if (ids.isNotEmpty()) undo.push(UndoAction.Trashed(ids))
            val text = when {
                ids.isEmpty() -> "No se pudo enviar a la papelera"
                failed > 0 -> "${ids.size} a la papelera, $failed con error"
                else -> "${ids.size} elemento(s) enviados a la papelera"
            }
            _state.update { it.copy(selection = emptySet(), message = UiMessage(text, canUndo = ids.isNotEmpty())) }
            refreshView()
        }
    }

    fun transferSelectedTo(
        destination: File,
        moving: Boolean,
        policy: ConflictPolicy? = null,
        targets: List<File> = _state.value.selection.toList()
    ) {
        val conflicts = targets.map { it.name }.filter { File(destination, it).exists() }
        if (policy == null && conflicts.isNotEmpty()) {
            _state.update { it.copy(pendingTransfer = PendingTransfer(targets, destination, moving, conflicts)) }
            return
        }
        _state.update { it.copy(pendingTransfer = null) }
        startTransfer(targets, destination, moving, policy ?: ConflictPolicy.FAIL)
    }

    /** `null` cancela la transferencia pendiente. */
    fun resolvePending(policy: ConflictPolicy?) {
        val pending = _state.value.pendingTransfer ?: return
        if (policy == null) { _state.update { it.copy(pendingTransfer = null) }; return }
        transferSelectedTo(pending.destination, pending.moving, policy, pending.sources)
    }

    private fun startTransfer(targets: List<File>, destination: File, moving: Boolean, policy: ConflictPolicy) {
        val started = ops.run(if (moving) "Moviendo" else "Copiando") { progress, cancelled ->
            val moved = mutableListOf<Pair<File, File>>()
            val created = mutableListOf<File>()
            var failure: Throwable? = null
            for (source in targets) {
                if (cancelled()) break
                val result = if (moving) files.move(source, destination, policy, progress, cancelled)
                else files.copy(source, destination, policy, progress, cancelled)
                result.fold(
                    { if (moving) moved += it to source else created += it },
                    { e ->
                        if (e is OperationCancelledException || (e !is ItemSkippedException && failure == null)) failure = e
                    }
                )
            }
            // Con REPLACE el original reemplazado no se puede recuperar, así que no se ofrece deshacer.
            val undoable = policy != ConflictPolicy.REPLACE
            if (undoable && moved.isNotEmpty()) undo.push(UndoAction.Moved(moved))
            if (undoable && created.isNotEmpty()) undo.push(UndoAction.Copied(created))
            val count = moved.size + created.size
            _state.update {
                it.copy(
                    selection = emptySet(),
                    message = if (count > 0) UiMessage((if (moving) "Movidos " else "Copiados ") + "$count elemento(s)", canUndo = undoable) else it.message
                )
            }
            refreshView()
            failure?.let { Result.failure<Unit>(it) } ?: Result.success(Unit)
        }
        if (!started) _state.update { it.copy(message = UiMessage("Ya hay una operación en curso")) }
    }

    fun compress(targets: List<File> = _state.value.selection.toList()) {
        if (targets.isEmpty()) return
        val folder = _state.value.path
        val base = if (targets.size == 1) targets[0].nameWithoutExtension.ifBlank { targets[0].name } else "Archivo"
        val target = uniqueFile(folder, base, ".zip")
        val started = ops.run("Comprimiendo") { progress, cancelled ->
            zip.compress(targets, target, progress, cancelled).also { result ->
                result.onSuccess { undo.push(UndoAction.Copied(listOf(it))) }
                _state.update { it.copy(selection = emptySet()) }
                refreshView()
            }
        }
        if (!started) _state.update { it.copy(message = UiMessage("Ya hay una operación en curso")) }
    }

    fun extract(archive: File) {
        val folder = _state.value.path
        val started = ops.run("Extrayendo") { progress, cancelled ->
            zip.extract(archive, folder, ConflictPolicy.KEEP_BOTH, progress, cancelled).also { result ->
                result.onSuccess { undo.push(UndoAction.Copied(listOf(it))) }
                refreshView()
            }
        }
        if (!started) _state.update { it.copy(message = UiMessage("Ya hay una operación en curso")) }
    }

    fun createFolder(name: String) = quick { files.createDirectory(_state.value.path, name) }
    fun createTextFile(name: String) = quick { files.createTextFile(_state.value.path, name) }
    fun rename(file: File, newName: String) = quick { files.rename(file, newName) }

    /** Renombra varios a "base (n).ext"; los que no se puedan se cuentan y no se tocan. */
    fun renameSelected(base: String, targets: List<File> = _state.value.selection.toList()) {
        scope.launch(io) {
            val moved = mutableListOf<Pair<File, File>>()
            var failed = 0
            val ordered = targets.sortedBy { it.name.lowercase() }
            ordered.zip(BatchRename.names(ordered, base)).forEach { (file, name) ->
                files.rename(file, name).fold({ moved += it to file }, { failed++ })
            }
            val text = if (failed == 0) "${moved.size} elemento(s) renombrados" else "${moved.size} renombrados, $failed con error"
            _state.update { it.copy(selection = emptySet(), message = UiMessage(text)) }
            refreshView()
        }
    }

    fun toggleFavorite(file: File) {
        val nowFavorite = favorites.toggle(file.absolutePath)
        _state.update { it.copy(favorites = favorites.all().toSet(), message = UiMessage(if (nowFavorite) "Añadido a favoritos" else "Quitado de favoritos")) }
    }

    fun undo() {
        scope.launch(io) {
            undo.undo().fold(
                { text -> _state.update { it.copy(message = UiMessage(text)) } },
                { e -> _state.update { it.copy(message = UiMessage(e.message ?: "No se pudo deshacer")) } }
            )
            refreshView()
        }
    }

    private fun quick(action: () -> Result<*>) {
        scope.launch(io) {
            action().onFailure { e -> _state.update { it.copy(message = UiMessage(e.message ?: "No se pudo completar la acción")) } }
            refreshView()
        }
    }

    private fun uniqueFile(folder: File, base: String, extension: String): File {
        var candidate = File(folder, base + extension)
        var n = 1
        while (candidate.exists()) { candidate = File(folder, "$base ($n)$extension"); n++ }
        return candidate
    }
}
