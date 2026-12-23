package com.luisjadiel.pkfiles.ui.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.browser.BrowserController
import java.io.File

/** Mantiene el controlador del explorador vivo al rotar la pantalla. */
class BrowserViewModel(app: PkFilesApp, start: File, initialQuery: String) : ViewModel() {
    val controller = BrowserController(
        root = app.root, files = app.files, trash = app.trash, undo = app.undo, zip = app.zip,
        ops = app.ops, favorites = app.favorites, settings = app.settings,
        scope = viewModelScope, startPath = start,
        cache = app.listings, onChanged = app.index::refresh
    ).also { if (initialQuery.isNotBlank()) it.search(initialQuery) else it.reload() }
}
