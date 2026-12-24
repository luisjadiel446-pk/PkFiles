package com.luisjadiel.pkfiles.ops

import com.luisjadiel.pkfiles.data.ItemSkippedException
import com.luisjadiel.pkfiles.data.OperationCancelledException
import com.luisjadiel.pkfiles.data.ProgressListener
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class OperationState(
    val title: String,
    val doneBytes: Long,
    val totalBytes: Long,
    val currentName: String,
    val finished: Boolean,
    val error: String?
)

class OperationsManager(
    private val scope: CoroutineScope,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val _state = MutableStateFlow<OperationState?>(null)
    val state: StateFlow<OperationState?> = _state

    @Volatile private var cancelled = false
    private var job: Job? = null

    /** Devuelve false si ya hay una operación en curso. */
    @Synchronized
    fun run(title: String, block: (ProgressListener, () -> Boolean) -> Result<*>): Boolean {
        if (job?.isActive == true) return false
        cancelled = false
        _state.value = OperationState(title, 0, 0, "", finished = false, error = null)
        job = scope.launch(dispatcher) {
            val result = try {
                block(
                    ProgressListener { done, total, name ->
                        _state.value = OperationState(title, done, total, name, finished = false, error = null)
                    },
                    { cancelled }
                )
            } catch (e: Throwable) {
                Result.failure<Any>(e)
            }
            val failure = result.exceptionOrNull()
            val message = when (failure) {
                null, is ItemSkippedException -> null
                is OperationCancelledException -> "Operación cancelada"
                else -> failure.message ?: "No se pudo completar la acción"
            }
            val last = _state.value
            _state.value = OperationState(title, last?.doneBytes ?: 0, last?.totalBytes ?: 0, last?.currentName ?: "", finished = true, error = message)
        }
        return true
    }

    fun cancel() { cancelled = true }

    fun dismiss() { if (job?.isActive != true) _state.value = null }
}
