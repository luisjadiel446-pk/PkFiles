package com.luisjadiel.pkfiles.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.Alignment
import com.luisjadiel.pkfiles.ui.components.FolderPickerDialog
import com.luisjadiel.pkfiles.ui.components.TextInputDialog
import com.luisjadiel.pkfiles.ui.viewers.TextEditorScreen
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.data.FileEntry
import com.luisjadiel.pkfiles.data.Format
import com.luisjadiel.pkfiles.data.RestrictedItem
import com.luisjadiel.pkfiles.data.RestrictedPaths
import com.luisjadiel.pkfiles.data.ViewerKind
import com.luisjadiel.pkfiles.restricted.ShizukuAccess
import com.luisjadiel.pkfiles.ui.components.TypeIcon
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Android/data y Android/obb en solo lectura, a través de Shizuku. */
@Composable
fun RestrictedScreen(app: PkFilesApp, startPath: String, onExit: () -> Unit, onOpenFile: (File) -> Unit) {
    val start = File(startPath.ifBlank { File(app.root, "Android/data").path })
    var path by rememberSaveable { mutableStateOf(start.path) }
    var opening by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by app.shizuku.state.collectAsStateWithLifecycle()
    // Al volver de la app Shizuku el estado puede haber cambiado.
    LaunchedEffect(Unit) {
        while (true) {
            app.shizuku.refresh()
            delay(1500)
        }
    }

    fun up() {
        val parent = File(path).parent
        if (path == start.path || parent == null || !RestrictedPaths.isAllowed(parent)) onExit() else path = parent
    }
    // Archivo que se está editando: se edita una copia y al guardar se escribe en el original.
    var editTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var editCopy by rememberSaveable { mutableStateOf<String?>(null) }
    var version by remember { mutableStateOf(0) }
    var menu by remember { mutableStateOf<RestrictedItem?>(null) }
    var dialog by remember { mutableStateOf<RestrictedDialog?>(null) }
    var clipboard by rememberSaveable { mutableStateOf<String?>(null) }
    var cutting by rememberSaveable { mutableStateOf(false) }

    /** Ejecuta un cambio, avisa del resultado y vuelve a leer la carpeta. */
    fun change(done: String, block: () -> Result<Unit>) {
        opening = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { block() }
            Toast.makeText(context, result.exceptionOrNull()?.message ?: done, Toast.LENGTH_LONG).show()
            opening = false
            version++
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val folder = File(path)
            change("Archivo copiado aquí") {
                runCatching {
                    val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                        ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "archivo"
                    val target = File(folder, name.replace('/', '_'))
                    val source = checkNotNull(context.contentResolver.openFileDescriptor(uri, "r")) { "No se pudo abrir" }
                    // Si ya existe, se reemplaza y queda una copia del anterior.
                    app.shizuku.write(target, source, backup = true).getOrThrow()
                }
            }
        }
    }

    val editing = editTarget
    val copy = editCopy
    if (editing != null && copy != null) {
        TextEditorScreen(
            File(copy),
            afterSave = { saved ->
                app.shizuku.write(
                    File(editing), ParcelFileDescriptor.open(saved, ParcelFileDescriptor.MODE_READ_ONLY), backup = true
                ).isSuccess
            }
        ) { editTarget = null; editCopy = null; version++ }
        return
    }
    BackHandler { up() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TextButton(onClick = ::up) { Text("‹ Atrás") }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Carpetas protegidas", style = MaterialTheme.typography.titleLarge)
            Text(
                path.removePrefix(app.root.path).trimStart('/'),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (opening) LinearProgressIndicator(Modifier.fillMaxWidth())
        when (state) {
            ShizukuAccess.State.READY -> {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Row {
                        listOf("data", "obb").forEach { name ->
                            TextButton(onClick = { path = File(app.root, "Android/$name").path }) { Text("Android/$name") }
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        TextButton(enabled = !opening, onClick = { dialog = RestrictedDialog.NewFolder }) { Text("Nueva carpeta") }
                        TextButton(enabled = !opening, onClick = { picker.launch(arrayOf("*/*")) }) { Text("Traer archivo") }
                        val held = clipboard
                        if (held != null) {
                            TextButton(enabled = !opening, onClick = {
                                val source = File(held)
                                val folder = File(path)
                                val move = cutting
                                clipboard = null
                                change(if (move) "Movido" else "Copiado") { app.shizuku.transfer(source, folder, move) }
                            }) { Text("Pegar aquí") }
                        }
                    }
                }
                val listing by produceState<Result<List<RestrictedItem>>?>(null, path, version) {
                    value = null
                    value = withContext(Dispatchers.IO) { app.shizuku.list(File(path)) }
                }
                val result = listing
                val items = result?.getOrNull()
                when {
                    result == null -> CircularProgressIndicator(Modifier.padding(24.dp))
                    items == null -> Text(result.exceptionOrNull()?.message ?: "No se pudo leer", Modifier.padding(16.dp))
                    items.isEmpty() -> Text("Carpeta vacía", Modifier.padding(16.dp))
                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        items(items, key = { it.name }) { item ->
                            val file = File(path, item.name)
                            ListItem(
                                modifier = Modifier.clickable(enabled = !opening) {
                                    if (item.isDirectory) path = file.path
                                    else {
                                        opening = true
                                        scope.launch {
                                            withContext(Dispatchers.IO) { app.shizuku.copyForViewing(file) }
                                                .onSuccess {
                                                    if (ViewerKind.of(it) == ViewerKind.EXTERNAL) FileActions.open(context, it)
                                                    else onOpenFile(it)
                                                }
                                                .onFailure { Toast.makeText(context, it.message ?: "No se pudo abrir", Toast.LENGTH_SHORT).show() }
                                            opening = false
                                        }
                                    }
                                },
                                leadingContent = { TypeIcon(FileEntry(file, item.name, item.isDirectory, item.size, item.modified)) },
                                headlineContent = { Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = {
                                    Text((if (item.isDirectory) "Carpeta" else Format.size(item.size)) + " • " + Format.date(item.modified))
                                },
                                trailingContent = {
                                    Box {
                                        IconButton(enabled = !opening, onClick = { menu = item }) {
                                            Icon(Icons.Outlined.MoreVert, contentDescription = "Opciones")
                                        }
                                        DropdownMenu(expanded = menu == item, onDismissRequest = { menu = null }) {
                                            if (!item.isDirectory && ViewerKind.of(file) == ViewerKind.TEXT) {
                                                MenuAction("Editar texto") {
                                                    menu = null
                                                    opening = true
                                                    scope.launch {
                                                        withContext(Dispatchers.IO) { app.shizuku.copyForViewing(file) }
                                                            .onSuccess { editCopy = it.path; editTarget = file.path }
                                                            .onFailure { Toast.makeText(context, it.message ?: "No se pudo abrir", Toast.LENGTH_SHORT).show() }
                                                        opening = false
                                                    }
                                                }
                                            }
                                            MenuAction("Copiar a mi almacenamiento") { menu = null; dialog = RestrictedDialog.Export(file, move = false) }
                                            MenuAction("Mover a mi almacenamiento") { menu = null; dialog = RestrictedDialog.Export(file, move = true) }
                                            MenuAction("Copiar") { menu = null; clipboard = file.path; cutting = false }
                                            MenuAction("Cortar") { menu = null; clipboard = file.path; cutting = true }
                                            MenuAction("Renombrar") { menu = null; dialog = RestrictedDialog.Rename(file) }
                                            MenuAction("Borrar") { menu = null; dialog = RestrictedDialog.Delete(file) }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    when (state) {
                        ShizukuAccess.State.NOT_INSTALLED -> "Falta la app Shizuku."
                        ShizukuAccess.State.NOT_RUNNING -> "Shizuku está instalada pero no activada."
                        ShizukuAccess.State.NO_PERMISSION -> "Falta dar permiso a PkFiles en Shizuku."
                        else -> "Conectando…"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "1. Instala Shizuku.\n" +
                        "2. Ajustes del teléfono → Información → toca 7 veces “Número de compilación”.\n" +
                        "3. En Opciones de desarrollador activa “Depuración inalámbrica” (necesitas Wi‑Fi).\n" +
                        "4. En Shizuku: “Emparejar” con el código y después “Iniciar”.\n" +
                        "5. Vuelve aquí y concede el permiso.\n\n" +
                        "Hay que iniciar Shizuku de nuevo cada vez que reinicies el teléfono."
                )
                if (state == ShizukuAccess.State.NO_PERMISSION) Button(onClick = { app.shizuku.requestPermission() }) { Text("Conceder permiso") }
                Button(onClick = {
                    val launch = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                        ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/"))
                    runCatching { context.startActivity(launch) }
                }) { Text(if (state == ShizukuAccess.State.NOT_INSTALLED) "Descargar Shizuku" else "Abrir Shizuku") }
            }
        }
    }

    when (val current = dialog) {
        null -> Unit
        RestrictedDialog.NewFolder -> TextInputDialog(
            "Nueva carpeta", label = "Nombre", confirmLabel = "Crear",
            onConfirm = { name -> dialog = null; val folder = File(path); change("Carpeta creada") { app.shizuku.mkdir(folder, name) } },
            onDismiss = { dialog = null }
        )
        is RestrictedDialog.Rename -> TextInputDialog(
            "Renombrar", initial = current.file.name, label = "Nombre", confirmLabel = "Renombrar",
            onConfirm = { name -> dialog = null; change("Renombrado") { app.shizuku.rename(current.file, name) } },
            onDismiss = { dialog = null }
        )
        is RestrictedDialog.Delete -> {
            var backup by remember(current) { mutableStateOf(true) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text("¿Borrar “${current.file.name}”?") },
                text = {
                    Column {
                        Text("Puede dañar la app o el juego y hacerte perder datos.")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = backup, onCheckedChange = { backup = it })
                            Text("Guardar copia en PkFiles-Copias")
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        dialog = null
                        val keep = backup
                        change("Borrado") { app.shizuku.delete(current.file, keep) }
                    }) { Text("Borrar") }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancelar") } }
            )
        }
        is RestrictedDialog.Export -> FolderPickerDialog(
            files = app.files, root = app.root, start = app.root,
            title = if (current.move) "Mover a (se quita de la app)" else "Copiar a",
            confirmLabel = if (current.move) "Mover aquí" else "Copiar aquí",
            onPick = { folder ->
                dialog = null
                change(if (current.move) "Movido" else "Copiado") { app.shizuku.transfer(current.file, folder, current.move) }
            },
            onDismiss = { dialog = null }
        )
    }
}

@Composable
private fun MenuAction(label: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(label) }, onClick = onClick)
}

private sealed interface RestrictedDialog {
    object NewFolder : RestrictedDialog
    data class Rename(val file: File) : RestrictedDialog
    data class Delete(val file: File) : RestrictedDialog
    data class Export(val file: File, val move: Boolean) : RestrictedDialog
}

