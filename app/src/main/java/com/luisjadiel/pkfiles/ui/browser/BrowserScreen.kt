@file:OptIn(ExperimentalMaterial3Api::class)

package com.luisjadiel.pkfiles.ui.browser

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luisjadiel.pkfiles.data.RestrictedPaths
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.data.EntrySorter
import com.luisjadiel.pkfiles.data.FileEntry
import com.luisjadiel.pkfiles.data.SortMode
import com.luisjadiel.pkfiles.data.FileProperties
import com.luisjadiel.pkfiles.data.ViewMode
import com.luisjadiel.pkfiles.ui.FileActions
import com.luisjadiel.pkfiles.ui.SettingsHolder
import com.luisjadiel.pkfiles.ui.components.Breadcrumb
import com.luisjadiel.pkfiles.ui.components.ConflictDialog
import com.luisjadiel.pkfiles.ui.components.FileGridCard
import com.luisjadiel.pkfiles.ui.components.FileRow
import com.luisjadiel.pkfiles.ui.components.FolderPickerDialog
import com.luisjadiel.pkfiles.ui.components.PropertiesDialog
import com.luisjadiel.pkfiles.ui.components.TextInputDialog
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private sealed interface BrowserDialog {
    object NewFolder : BrowserDialog
    object NewText : BrowserDialog
    data class Rename(val file: File) : BrowserDialog
    data class Actions(val entry: FileEntry) : BrowserDialog
    data class Properties(val properties: FileProperties) : BrowserDialog
    data class Destination(val targets: List<File>, val moving: Boolean) : BrowserDialog
    data class BatchRename(val targets: List<File>) : BrowserDialog
}

@Composable
fun BrowserScreen(
    app: PkFilesApp,
    startPath: String,
    initialQuery: String,
    settings: SettingsHolder,
    onExit: () -> Unit,
    onOpenFile: (File) -> Unit,
    onOpenRestricted: (String) -> Unit
) {
    val start = remember(startPath) { if (startPath.isBlank()) app.root else File(startPath) }
    val vm: BrowserViewModel = viewModel(
        key = "browser:$startPath",
        factory = viewModelFactory { initializer { BrowserViewModel(app, start, initialQuery) } }
    )
    val c = vm.controller
    val s by c.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<BrowserDialog?>(null) }
    var fabOpen by remember { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }
    val cards by app.volumes.list.collectAsStateWithLifecycle()
    val volumeList = listOf("Interno" to app.root) + cards.map { it.label to it.root }
    val entries = remember(s.entries, settings.sortMode) { EntrySorter.sort(s.entries, settings.sortMode) }

    BackHandler { if (!c.up()) onExit() }
    LaunchedEffect(settings.showHidden) { c.reload() }
    LaunchedEffect(s.message) {
        val message = s.message ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            message.text,
            actionLabel = if (message.canUndo) "Deshacer" else null,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) c.undo()
        c.consumeMessage()
    }

    val selecting = s.selection.isNotEmpty()

    Scaffold(
        topBar = {
            Column {
                if (selecting) {
                    TopAppBar(
                        title = { Text("${s.selection.size} seleccionados") },
                        navigationIcon = { IconButton(onClick = c::clearSelection) { Icon(Icons.Outlined.Close, contentDescription = "Cancelar selección") } },
                        actions = {
                            IconButton(onClick = { dialog = BrowserDialog.BatchRename(s.selection.toList()) }) { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = "Renombrar varios") }
                            IconButton(onClick = c::selectAll) { Icon(Icons.Outlined.SelectAll, contentDescription = "Seleccionar todo") }
                            IconButton(onClick = { FileActions.share(context, s.selection.toList()) }) { Icon(Icons.Outlined.Share, contentDescription = "Compartir") }
                            IconButton(onClick = { dialog = BrowserDialog.Destination(s.selection.toList(), moving = false) }) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copiar a") }
                            IconButton(onClick = { dialog = BrowserDialog.Destination(s.selection.toList(), moving = true) }) { Icon(Icons.Outlined.ContentCut, contentDescription = "Mover a") }
                            IconButton(onClick = { c.trashSelected() }) { Icon(Icons.Outlined.Delete, contentDescription = "Enviar a la papelera") }
                        }
                    )
                } else {
                    TopAppBar(
                        title = {
                            Breadcrumb(
                                vm.volumeRoot, s.path, onNavigate = { c.open(it) },
                                rootLabel = cards.firstOrNull { it.root == vm.volumeRoot }?.label ?: "Inicio"
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { if (!c.up()) onExit() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Atrás") }
                        },
                        actions = {
                            Box {
                                IconButton(onClick = { sortOpen = true }) { Icon(Icons.AutoMirrored.Outlined.Sort, contentDescription = "Ordenar") }
                                DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                                    SortMode.values().forEach { mode ->
                                        DropdownMenuItem(
                                            text = { Text((if (settings.sortMode == mode) "✓ " else "") + mode.label) },
                                            onClick = { sortOpen = false; settings.updateSortMode(mode) }
                                        )
                                    }
                                }
                            }
                            IconButton(onClick = {
                                settings.updateViewMode(if (settings.viewMode == ViewMode.GRID) ViewMode.LIST else ViewMode.GRID)
                            }) {
                                Icon(
                                    if (settings.viewMode == ViewMode.GRID) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                                    contentDescription = "Cambiar vista"
                                )
                            }
                        }
                    )
                    OutlinedTextField(
                        value = s.query,
                        onValueChange = c::search,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        singleLine = true,
                        placeholder = { Text("Buscar en esta carpeta y subcarpetas") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (s.query.isNotEmpty()) IconButton(onClick = { c.search("") }) { Icon(Icons.Outlined.Close, contentDescription = "Borrar búsqueda") }
                        }
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (!selecting) {
                Box {
                    FloatingActionButton(onClick = { fabOpen = true }) { Icon(Icons.Outlined.Add, contentDescription = "Crear") }
                    DropdownMenu(expanded = fabOpen, onDismissRequest = { fabOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Nueva carpeta") }, leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null) },
                            onClick = { fabOpen = false; dialog = BrowserDialog.NewFolder }
                        )
                        DropdownMenuItem(
                            text = { Text("Nuevo archivo de texto") }, leadingIcon = { Icon(Icons.Outlined.NoteAdd, null) },
                            onClick = { fabOpen = false; dialog = BrowserDialog.NewText }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            val onClickEntry: (FileEntry) -> Unit = { entry ->
                when {
                    selecting -> c.toggleSelect(entry.file)
                    entry.isDirectory && RestrictedPaths.isAllowed(entry.file.path) -> onOpenRestricted(entry.file.path)
                    entry.isDirectory -> c.open(entry.file)
                    else -> onOpenFile(entry.file)
                }
            }
            if (entries.isEmpty()) {
                if (s.loading) CircularProgressIndicator(Modifier.align(Alignment.Center))
                else Text(
                    if (s.query.isBlank()) "Esta carpeta está vacía" else "Sin resultados",
                    modifier = Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (settings.viewMode == ViewMode.GRID) {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(110.dp),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 96.dp)
                ) {
                    gridItems(entries, key = { it.file.path }) { entry ->
                        FileGridCard(
                            entry = entry, selected = entry.file in s.selection, favorite = entry.file.absolutePath in s.favorites,
                            onClick = { onClickEntry(entry) }, onLongClick = { c.toggleSelect(entry.file) }
                        )
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                    items(entries, key = { it.file.path }) { entry ->
                        FileRow(
                            entry = entry, selected = entry.file in s.selection, favorite = entry.file.absolutePath in s.favorites,
                            onClick = { onClickEntry(entry) }, onLongClick = { c.toggleSelect(entry.file) },
                            onMenu = { dialog = BrowserDialog.Actions(entry) }
                        )
                    }
                }
            }
        }
    }

    when (val d = dialog) {
        null -> Unit
        is BrowserDialog.NewFolder -> TextInputDialog(
            "Nueva carpeta", label = "Nombre", confirmLabel = "Crear",
            onConfirm = { c.createFolder(it); dialog = null }, onDismiss = { dialog = null }
        )
        is BrowserDialog.NewText -> TextInputDialog(
            "Nuevo archivo de texto", initial = "nota.txt", label = "Nombre", confirmLabel = "Crear",
            onConfirm = { c.createTextFile(it); dialog = null }, onDismiss = { dialog = null }
        )
        is BrowserDialog.Rename -> TextInputDialog(
            "Renombrar", initial = d.file.name, label = "Nombre", confirmLabel = "Guardar",
            onConfirm = { c.rename(d.file, it); dialog = null }, onDismiss = { dialog = null }
        )
        is BrowserDialog.Properties -> PropertiesDialog(d.properties) { dialog = null }
        is BrowserDialog.Destination -> FolderPickerDialog(
            files = app.files, root = app.root, start = s.path,
            title = if (d.moving) "Mover a" else "Copiar a", confirmLabel = "Elegir esta carpeta",
            onPick = { destination -> dialog = null; c.transferSelectedTo(destination, d.moving, targets = d.targets) },
            onDismiss = { dialog = null },
            volumes = volumeList
        )
        is BrowserDialog.BatchRename -> TextInputDialog(
            "Renombrar ${d.targets.size} elementos", label = "Nombre base", confirmLabel = "Renombrar",
            onConfirm = { if (it.isNotBlank()) c.renameSelected(it, d.targets); dialog = null }, onDismiss = { dialog = null }
        )
        is BrowserDialog.Actions -> ActionsDialog(
            entry = d.entry,
            isFavorite = d.entry.file.absolutePath in s.favorites,
            onDismiss = { dialog = null },
            onAction = { action ->
                dialog = null
                val file = d.entry.file
                when (action) {
                    Action.OPEN -> if (d.entry.isDirectory) c.open(file) else onOpenFile(file)
                    Action.OPEN_WITH -> FileActions.open(context, file)
                    Action.SHARE -> FileActions.share(context, listOf(file))
                    Action.COPY -> dialog = BrowserDialog.Destination(listOf(file), moving = false)
                    Action.MOVE -> dialog = BrowserDialog.Destination(listOf(file), moving = true)
                    Action.RENAME -> dialog = BrowserDialog.Rename(file)
                    Action.FAVORITE -> c.toggleFavorite(file)
                    Action.SHORTCUT -> FileActions.pinFolder(context, file)
                    Action.PROPERTIES -> scope.launch(Dispatchers.IO) {
                        app.files.properties(file).onSuccess { dialog = BrowserDialog.Properties(it) }
                    }
                    Action.COMPRESS -> c.compress(listOf(file))
                    Action.EXTRACT -> c.extract(file)
                    Action.TRASH -> c.trashSelected(listOf(file))
                }
            }
        )
    }

    s.pendingTransfer?.let { pending -> ConflictDialog(pending.conflicts, onChoice = c::resolvePending) }
}

private enum class Action(val label: String) {
    OPEN("Abrir"), OPEN_WITH("Abrir con otra app"), SHARE("Compartir"), COPY("Copiar a…"), MOVE("Mover a…"), RENAME("Renombrar"),
    FAVORITE("Favorito"), SHORTCUT("Acceso directo en inicio"), PROPERTIES("Propiedades"), COMPRESS("Comprimir en ZIP"), EXTRACT("Extraer aquí"), TRASH("Enviar a la papelera")
}

@Composable
private fun ActionsDialog(entry: FileEntry, isFavorite: Boolean, onDismiss: () -> Unit, onAction: (Action) -> Unit) {
    val isZip = !entry.isDirectory && entry.file.extension.equals("zip", ignoreCase = true)
    val actions = Action.values().filter { ((it != Action.SHARE && it != Action.OPEN_WITH) || !entry.isDirectory) && (it != Action.EXTRACT || isZip) && (it != Action.SHORTCUT || entry.isDirectory) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.name, maxLines = 1) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                actions.forEach { action ->
                    TextButton(onClick = { onAction(action) }, modifier = Modifier.fillMaxWidth()) {
                        val label = if (action == Action.FAVORITE) (if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos") else action.label
                        Text(label, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}
