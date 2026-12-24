package com.luisjadiel.pkfiles.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.luisjadiel.pkfiles.data.SettingsStore
import com.luisjadiel.pkfiles.data.SortMode
import com.luisjadiel.pkfiles.data.ThemeMode
import com.luisjadiel.pkfiles.data.ViewMode

/** Envuelve SettingsStore con estado de Compose para que la interfaz se actualice al cambiar un ajuste. */
class SettingsHolder(private val store: SettingsStore) {
    var themeMode by mutableStateOf(store.themeMode)
        private set
    var viewMode by mutableStateOf(store.viewMode)
        private set
    var sortMode by mutableStateOf(store.sortMode)
        private set
    var showHidden by mutableStateOf(store.showHidden)
        private set
    var alertLowSpace by mutableStateOf(store.alertLowSpace)
        private set
    var alertDownloads by mutableStateOf(store.alertDownloads)
        private set
    var trashRetentionDays by mutableStateOf(store.trashRetentionDays)
        private set

    fun updateTheme(value: ThemeMode) { store.themeMode = value; themeMode = value }
    fun updateViewMode(value: ViewMode) { store.viewMode = value; viewMode = value }
    fun updateSortMode(value: SortMode) { store.sortMode = value; sortMode = value }
    fun updateShowHidden(value: Boolean) { store.showHidden = value; showHidden = value }
    fun updateAlertLowSpace(value: Boolean) { store.alertLowSpace = value; alertLowSpace = value }
    fun updateAlertDownloads(value: Boolean) { store.alertDownloads = value; alertDownloads = value }
    fun updateTrashDays(value: Int) { store.trashRetentionDays = value; trashRetentionDays = store.trashRetentionDays }
}
