package com.luisjadiel.pkfiles.ui.cleanup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisjadiel.pkfiles.data.Format
import com.luisjadiel.pkfiles.ui.MainViewModel
import com.luisjadiel.pkfiles.ui.components.ScreenTitle
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun sizeOf(file: File): Long = when {
    Files.isSymbolicLink(file.toPath()) -> 0L
    file.isDirectory -> file.listFiles()?.sumOf { sizeOf(it) } ?: 0L
    else -> file.length()
}

@Composable
fun CleanupScreen(vm: MainViewModel, root: File, onOpenTrash: () -> Unit) {
    val state by vm.cleanup.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(setOf<File>()) }
    LaunchedEffect(Unit) { if (!state.scanned && !state.scanning) vm.scanCleanup() }

    fun toggle(file: File) { selected = if (file in selected) selected - file else selected + file }

    Column {
        ScreenTitle("Limpieza", "Libera espacio; todo va primero a la papelera") {
            TextButton(onClick = { selected = emptySet(); vm.scanCleanup() }) { Text("Analizar") }
        }
        if (state.scanning) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                TextButton(onClick = onOpenTrash, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Abrir la papelera") }
            }
            section("Archivos grandes (más de 50 MB)", state.large, root, selected, ::toggle, state.scanned)
            section("Instaladores APK", state.apks, root, selected, ::toggle, state.scanned)
            section("Carpetas vacías", state.emptyFolders, root, selected, ::toggle, state.scanned)
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Archivos duplicados", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (state.duplicates.isNotEmpty()) {
                        TextButton(onClick = { selected = selected + state.duplicates.flatMap { it.drop(1) } }) { Text("Seleccionar copias") }
                    }
                }
                if (state.duplicates.isEmpty() && state.scanned) {
                    Text("No se encontraron duplicados", modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            state.duplicates.forEachIndexed { index, group ->
                item(key = "dup-header-$index") {
                    Text(
                        "Grupo ${index + 1}: ${group.size} copias de ${Format.size(group.first().length())}",
                        style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
                items(group, key = { "dup-" + it.path }) { file -> CleanRow(file, root, selected, ::toggle) }
            }
        }
        if (selected.isNotEmpty()) {
            // El tamaño se calcula fuera del hilo principal para no congelar la pantalla.
            val total by produceState(0L, selected) { value = withContext(Dispatchers.IO) { selected.sumOf { sizeOf(it) } } }
            Button(
                onClick = { vm.trashFiles(selected.toList()); selected = emptySet() },
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) { Text("Enviar ${selected.size} a la papelera (${Format.size(total)})") }
        }
    }
}

private fun LazyListScope.section(
    title: String,
    files: List<File>,
    root: File,
    selected: Set<File>,
    toggle: (File) -> Unit,
    scanned: Boolean
) {
    item(key = "header-$title") {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (files.isEmpty() && scanned) Text("Nada que limpiar aquí", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    items(files, key = { "$title-" + it.path }) { file -> CleanRow(file, root, selected, toggle) }
}

@Composable
private fun CleanRow(file: File, root: File, selected: Set<File>, toggle: (File) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { toggle(file) }.padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Checkbox(checked = file in selected, onCheckedChange = { toggle(file) })
        Column(Modifier.weight(1f)) {
            Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            Text(
                (file.parentFile?.absolutePath ?: "").removePrefix(root.absolutePath).ifBlank { "/" } +
                    if (file.isFile) " • " + Format.size(file.length()) else "",
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
