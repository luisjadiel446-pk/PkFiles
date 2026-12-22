package com.luisjadiel.pkfiles.data

import java.io.File

sealed interface UndoAction {
    data class Trashed(val ids: List<String>) : UndoAction
    /** Pares (ubicación actual, ubicación original). */
    data class Moved(val pairs: List<Pair<File, File>>) : UndoAction
    data class Copied(val created: List<File>) : UndoAction
}

class UndoStack(private val files: FileRepository, private val trash: TrashRepository) {
    private val actions = ArrayDeque<UndoAction>()

    @Synchronized fun push(action: UndoAction) {
        actions.addLast(action)
        while (actions.size > MAX) actions.removeFirst()
    }

    @Synchronized fun canUndo() = actions.isNotEmpty()

    fun undo(): Result<String> = runCatching {
        val action = synchronized(this) { actions.removeLastOrNull() } ?: throw IllegalStateException("No hay nada que deshacer")
        when (action) {
            is UndoAction.Trashed -> {
                action.ids.forEachIndexed { index, id ->
                    trash.restore(id).onFailure { e ->
                        push(UndoAction.Trashed(action.ids.drop(index)))
                        throw e
                    }
                }
                "Se restauraron ${action.ids.size} elemento(s)"
            }
            is UndoAction.Moved -> {
                action.pairs.forEachIndexed { index, (current, original) ->
                    val back = files.move(current, original.parentFile, ConflictPolicy.KEEP_BOTH)
                    back.onFailure { e ->
                        push(UndoAction.Moved(action.pairs.drop(index)))
                        throw e
                    }
                    val moved = back.getOrThrow()
                    if (moved.name != original.name && !File(original.parentFile, original.name).exists()) {
                        files.rename(moved, original.name)
                    }
                }
                "Se devolvieron ${action.pairs.size} elemento(s) a su carpeta"
            }
            is UndoAction.Copied -> {
                action.created.forEach { files.delete(it).getOrThrow() }
                "Se quitaron ${action.created.size} copia(s)"
            }
        }
    }

    private companion object { const val MAX = 10 }
}
