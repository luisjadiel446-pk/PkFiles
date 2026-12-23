package com.luisjadiel.pkfiles.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
    BackHandler { up() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TextButton(onClick = ::up) { Text("‹ Atrás") }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text("Carpetas protegidas (solo lectura)", style = MaterialTheme.typography.titleLarge)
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
                }
                val listing by produceState<Result<List<RestrictedItem>>?>(null, path) {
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
}
