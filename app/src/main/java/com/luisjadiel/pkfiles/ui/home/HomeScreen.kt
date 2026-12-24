package com.luisjadiel.pkfiles.ui.home

import android.content.ActivityNotFoundException
import android.os.StatFs
import com.luisjadiel.pkfiles.Volumes
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SdCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedCard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisjadiel.pkfiles.data.Format
import com.luisjadiel.pkfiles.data.ViewMode
import com.luisjadiel.pkfiles.ui.FileActions
import com.luisjadiel.pkfiles.ui.MainViewModel
import com.luisjadiel.pkfiles.ui.SettingsHolder
import com.luisjadiel.pkfiles.ui.categories.categoryTiles
import com.luisjadiel.pkfiles.ui.components.CategoryTile
import com.luisjadiel.pkfiles.ui.components.StorageCard
import com.luisjadiel.pkfiles.ui.components.TextInputDialog
import com.luisjadiel.pkfiles.ui.theme.PkColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    vm: MainViewModel,
    settings: SettingsHolder,
    root: File,
    onOpenFolder: (File) -> Unit,
    onOpenCategory: (String) -> Unit,
    onSearch: (String) -> Unit,
    onOpenSettings: () -> Unit,
    volumes: Volumes,
    onOpenRestricted: () -> Unit
) {
    val cards by volumes.list.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val folders by vm.folders.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshHome() }
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var fabOpen by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(0) } // 1 = carpeta, 2 = archivo de texto
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) onSearch(text.trim())
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
            item {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Buscar archivos, carpetas…") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = {
                                try {
                                    voice.launch(FileActions.voiceIntent())
                                } catch (_: ActivityNotFoundException) {
                                    Toast.makeText(context, "La búsqueda por voz no está disponible", Toast.LENGTH_SHORT).show()
                                }
                            }) { Icon(Icons.Outlined.Mic, contentDescription = "Buscar por voz") }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) onSearch(query.trim()) })
                    )
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, contentDescription = "Ajustes") }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                        Text("Explorador de archivos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        val s = stats
                        Text(
                            if (s == null) "Almacenamiento interno" else "Almacenamiento interno: ${Format.size(s.totalBytes - s.freeBytes)} de ${Format.size(s.totalBytes)}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
            }
            item { StorageCard(stats) }
            items(cards, key = { "volume:" + it.root.path }) { volume ->
                val space = remember(volume) {
                    runCatching { StatFs(volume.root.path).let { "${Format.size(it.availableBytes)} libres de ${Format.size(it.totalBytes)}" } }
                        .getOrDefault("Conectado")
                }
                OutlinedCard(onClick = { onOpenFolder(volume.root) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    ListItem(
                        leadingContent = { Icon(Icons.Outlined.SdCard, contentDescription = null, tint = PkColors.Folder) },
                        headlineContent = { Text(volume.label) },
                        supportingContent = { Text(space) }
                    )
                }
            }
            item {
                OutlinedCard(onClick = onOpenRestricted, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    ListItem(
                        leadingContent = { Icon(Icons.Outlined.Folder, contentDescription = null, tint = PkColors.Folder) },
                        headlineContent = { Text("Android/data y obb") },
                        supportingContent = { Text("Ver y modificar con Shizuku") }
                    )
                }
                Spacer(Modifier.height(16.dp))
                categoryTiles.chunked(4).forEach { line ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        line.forEach { tile ->
                            CategoryTile(tile.label, tile.icon, tile.color, onClick = { onOpenCategory(tile.key) }, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Carpetas principales", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onOpenFolder(root) }) { Text("Ver todo") }
                }
            }
            items(folders, key = { it.file.path }) { folder ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenFolder(folder.file) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Folder, contentDescription = null, tint = PkColors.Folder, modifier = Modifier.width(40.dp))
                    androidx.compose.foundation.layout.Column(Modifier.padding(start = 12.dp)) {
                        Text(folder.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${folder.itemCount} elementos • ${Format.date(folder.modified)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(16.dp)) {
            FloatingActionButton(onClick = { fabOpen = true }) { Icon(Icons.Outlined.Add, contentDescription = "Crear") }
            DropdownMenu(expanded = fabOpen, onDismissRequest = { fabOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Nueva carpeta") }, leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null) },
                    onClick = { fabOpen = false; dialog = 1 }
                )
                DropdownMenuItem(
                    text = { Text("Nuevo archivo de texto") }, leadingIcon = { Icon(Icons.Outlined.NoteAdd, null) },
                    onClick = { fabOpen = false; dialog = 2 }
                )
            }
        }
    }

    if (dialog == 1) TextInputDialog("Nueva carpeta", label = "Nombre", confirmLabel = "Crear", onConfirm = { vm.createFolder(it); dialog = 0 }, onDismiss = { dialog = 0 })
    if (dialog == 2) TextInputDialog("Nuevo archivo de texto", initial = "nota.txt", label = "Nombre", confirmLabel = "Crear", onConfirm = { vm.createTextFile(it); dialog = 0 }, onDismiss = { dialog = 0 })
}
