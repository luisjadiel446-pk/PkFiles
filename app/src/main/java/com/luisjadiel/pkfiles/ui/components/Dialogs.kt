package com.luisjadiel.pkfiles.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.luisjadiel.pkfiles.data.Checksum
import com.luisjadiel.pkfiles.data.ConflictPolicy
import com.luisjadiel.pkfiles.data.FileProperties
import com.luisjadiel.pkfiles.data.FileRepository
import com.luisjadiel.pkfiles.data.Format
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun TextInputDialog(
    title: String,
    initial: String = "",
    label: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, label = { Text(label) }) },
        confirmButton = { TextButton(onClick = { onConfirm(text.trim()) }) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun ConfirmDialog(title: String, message: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

/** Un nombre ya existe en el destino: la política elegida vale para todos los elementos en conflicto. */
@Composable
fun ConflictDialog(names: List<String>, onChoice: (ConflictPolicy?) -> Unit) {
    val shown = names.take(3).joinToString(", ") + if (names.size > 3) " y ${names.size - 3} más" else ""
    AlertDialog(
        onDismissRequest = { onChoice(null) },
        title = { Text("Ya existen en el destino") },
        text = {
            Column {
                Text(shown, modifier = Modifier.padding(bottom = 12.dp))
                TextButton(onClick = { onChoice(ConflictPolicy.KEEP_BOTH) }) { Text("Conservar ambos") }
                TextButton(onClick = { onChoice(ConflictPolicy.REPLACE) }) { Text("Reemplazar") }
                TextButton(onClick = { onChoice(ConflictPolicy.SKIP) }) { Text("Omitir los existentes") }
                TextButton(onClick = { onChoice(null) }) { Text("Cancelar") }
            }
        },
        confirmButton = {}
    )
}

@Composable
fun PropertiesDialog(properties: FileProperties, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(properties.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Ruta: ${properties.path}")
                Text("Tipo: " + if (properties.isDirectory) "Carpeta" else "Archivo")
                Text("Tamaño: ${Format.size(properties.sizeBytes)}")
                if (properties.isDirectory) Text("Archivos dentro: ${properties.itemCount}")
                Text("Modificado: ${Format.date(properties.modified)}")
                if (!properties.isDirectory) ChecksumRow(File(properties.path))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}

@Composable
private fun ChecksumRow(file: File) {
    var requested by remember { mutableStateOf(false) }
    var hash by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(requested) {
        if (requested) hash = withContext(Dispatchers.IO) { runCatching { Checksum.sha256(file) }.getOrDefault("No se pudo calcular") }
    }
    if (!requested) TextButton(onClick = { requested = true }) { Text("Calcular SHA-256") }
    else SelectionContainer { Text("SHA-256: ${hash ?: "calculando…"}", style = MaterialTheme.typography.bodySmall) }
}

@Composable
fun FolderPickerDialog(
    files: FileRepository,
    root: File,
    start: File,
    title: String,
    confirmLabel: String,
    onPick: (File) -> Unit,
    onDismiss: () -> Unit,
    volumes: List<Pair<String, File>> = emptyList()
) {
    var top by remember { mutableStateOf(volumes.firstOrNull { start.path.startsWith(it.second.path) }?.second ?: root) }
    var dir by remember { mutableStateOf(start) }
    var folders by remember { mutableStateOf<List<File>>(emptyList()) }
    LaunchedEffect(dir) {
        folders = withContext(Dispatchers.IO) {
            files.list(dir, showHidden = false).getOrDefault(emptyList()).filter { it.isDirectory }.map { it.file }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(title)
                Text(
                    dir.absolutePath.removePrefix(top.absolutePath)
                        .ifBlank { volumes.firstOrNull { it.second == top }?.first ?: "Almacenamiento interno" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                if (volumes.size > 1) item {
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        volumes.forEach { (label, volume) -> TextButton(onClick = { top = volume; dir = volume }) { Text(label) } }
                    }
                }
                if (dir.canonicalFile != top) {
                    item {
                        Row(Modifier.fillMaxWidth().clickable { dir.parentFile?.let { dir = it } }.padding(vertical = 12.dp)) { Text("⬆  Subir") }
                    }
                }
                items(folders, key = { it.path }) { folder ->
                    Row(Modifier.fillMaxWidth().clickable { dir = folder }.padding(vertical = 12.dp)) { Text(folder.name) }
                }
                if (folders.isEmpty()) item { Text("Sin subcarpetas", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp)) }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(dir) }) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
