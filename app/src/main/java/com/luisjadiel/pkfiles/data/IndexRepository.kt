package com.luisjadiel.pkfiles.data

import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Mantiene el índice en memoria: primero el guardado, después el recién leído. */
class IndexRepository(
    private val root: File,
    private val cache: File,
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val extraRoots: () -> List<File> = { emptyList() }
) {
    private val _files = MutableStateFlow<List<IndexedFile>?>(null)
    val files: StateFlow<List<IndexedFile>?> = _files
    var onPublish: (List<IndexedFile>) -> Unit = {}

    private var running = false
    private var again = false

    /** Si ya se está leyendo, se vuelve a leer al terminar (no se pierden cambios). */
    fun refresh() {
        synchronized(this) {
            if (running) { again = true; return }
            running = true
        }
        scope.launch(dispatcher) {
            try {
                if (_files.value == null) FileIndex.load(cache)?.let(::publish)
                while (true) {
                    val fresh = FileIndex.scan(root) + extraRoots().flatMap { FileIndex.scan(it) }
                    publish(fresh)
                    runCatching { FileIndex.save(cache, fresh) }
                    synchronized(this@IndexRepository) {
                        if (!again) { running = false; return@launch }
                        again = false
                    }
                }
            } finally {
                synchronized(this@IndexRepository) { running = false }
            }
        }
    }

    private fun publish(index: List<IndexedFile>) {
        _files.value = index
        onPublish(index)
    }
}
