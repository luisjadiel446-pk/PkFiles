package com.luisjadiel.pkfiles.ui.viewers

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luisjadiel.pkfiles.data.FileType
import com.luisjadiel.pkfiles.ui.components.typeColor
import com.luisjadiel.pkfiles.ui.components.typeIcon
import com.luisjadiel.pkfiles.ui.theme.PkColors
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.data.ConflictPolicy
import com.luisjadiel.pkfiles.data.Format
import com.luisjadiel.pkfiles.data.UndoAction
import com.luisjadiel.pkfiles.data.ZipBrowser
import com.luisjadiel.pkfiles.data.ZipItem
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Muestra el contenido de un ZIP sin extraerlo; al tocar un archivo se abre una copia temporal. */
@Composable
fun ZipViewerScreen(app: PkFilesApp, file: File, onBack: () -> Unit, onOpenFile: (File) -> Unit) {
    val result by produceState<Result<List<ZipItem>>?>(null, file) {
        value = withContext(Dispatchers.IO) { runCatching { ZipBrowser.entries(file) } }
    }
    var folder by rememberSaveable(file.path) { mutableStateOf("") }
    var opening by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

    BackHandler(enabled = folder.isNotEmpty()) {
        folder = folder.dropLast(1).substringBeforeLast('/', "").let { if (it.isEmpty()) "" else "$it/" }
    }

    ViewerScaffold(file, onBack, actions = {
        IconButton(onClick = {
            // De un ZIP abierto desde otra app (copia temporal) se extrae a Descargas.
            val temporary = file.path.startsWith(app.cacheDir.path)
            val destination = (if (temporary) File(app.root, "Download") else file.parentFile) ?: return@IconButton
            val started = app.ops.run("Extrayendo") { progress, cancelled ->
                app.zip.extract(file, destination, ConflictPolicy.KEEP_BOTH, progress, cancelled).also { done ->
                    done.onSuccess { app.undo.push(UndoAction.Copied(listOf(it))) }
                }
            }
            toast(if (started) "Extrayendo en ${destination.name}" else "Ya hay una operación en curso")
        }) { Icon(Icons.Outlined.Unarchive, contentDescription = "Extraer todo") }
    }) {
        val all = result?.getOrNull()
        when {
            result == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            all == null -> Text("No se pudo leer el ZIP (dañado o no compatible)", Modifier.align(Alignment.Center).padding(24.dp))
            else -> Column(Modifier.fillMaxSize()) {
                val rows = remember(all, folder) { ZipBrowser.children(all, folder) }
                if (opening) LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("/$folder", Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                if (rows.isEmpty()) Text("Carpeta vacía", Modifier.padding(16.dp))
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(rows) { item ->
                        ListItem(
                            headlineContent = { Text(item.name) },
                            supportingContent = { Text(if (item.isDirectory) "Carpeta" else Format.size(item.size)) },
                            leadingContent = {
                                val type = FileType.ofExtension(item.name.substringAfterLast('.', ""))
                                Icon(
                                    if (item.isDirectory) Icons.Outlined.Folder else typeIcon(type), contentDescription = null,
                                    tint = if (item.isDirectory) PkColors.Folder else typeColor(type)
                                )
                            },
                            modifier = Modifier.clickable(enabled = !opening) {
                                if (item.isDirectory) folder = item.path
                                else scope.launch {
                                    opening = true
                                    val target = File(app.cacheDir, "zip/${(file.path + file.lastModified()).hashCode()}/${item.path.hashCode()}")
                                    withContext(Dispatchers.IO) { runCatching { ZipBrowser.extractEntry(file, item.path, target) } }
                                        .fold({ onOpenFile(it) }, { toast("No se pudo abrir (¿protegido con contraseña?)") })
                                    opening = false
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
