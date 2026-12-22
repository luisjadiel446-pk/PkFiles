package com.luisjadiel.pkfiles.ui.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisjadiel.pkfiles.data.FileCategory
import com.luisjadiel.pkfiles.ui.FileActions
import com.luisjadiel.pkfiles.ui.MainViewModel
import com.luisjadiel.pkfiles.ui.components.CategoryTile
import com.luisjadiel.pkfiles.ui.components.FileRow
import com.luisjadiel.pkfiles.ui.components.ScreenTitle
import java.io.File

@Composable
fun CategoriesScreen(onOpenCategory: (String) -> Unit, onOpenTrash: () -> Unit) {
    Column {
        ScreenTitle("Categorías", "Encuentra tus archivos por tipo")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            categoryTiles.chunked(2).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    line.forEach { tile ->
                        CategoryTile(tile.label, tile.icon, tile.color, onClick = { onOpenCategory(tile.key) }, modifier = Modifier.weight(1f))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryTile("Papelera", Icons.Outlined.Delete, MaterialTheme.colorScheme.onSurfaceVariant, onClick = onOpenTrash, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Lista todos los archivos de una categoría (o los favoritos). Tocar el icono de carpeta abre la carpeta que lo contiene. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryFilesScreen(key: String, vm: MainViewModel, onBack: () -> Unit, onOpenFolder: (File) -> Unit) {
    val entries by vm.category.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val title = categoryTiles.firstOrNull { it.key == key }?.label ?: "Archivos"
    LaunchedEffect(key) {
        if (key == "FAVORITES") vm.loadFavorites() else vm.loadCategory(FileCategory.valueOf(key))
    }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Atrás") } }
        )
    }) { padding ->
        Column(Modifier.padding(padding)) {
            if (entries.isEmpty()) {
                Text(
                    if (loading) "Buscando…" else "No hay archivos en esta categoría",
                    modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(entries, key = { it.file.path }) { entry ->
                    FileRow(
                        entry = entry, selected = false, favorite = false,
                        onClick = { if (entry.isDirectory) onOpenFolder(entry.file) else FileActions.open(context, entry.file) },
                        onLongClick = { entry.file.parentFile?.let(onOpenFolder) },
                        onMenu = { entry.file.parentFile?.let(onOpenFolder) }
                    )
                }
            }
        }
    }
}
