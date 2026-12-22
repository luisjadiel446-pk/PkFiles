package com.luisjadiel.pkfiles.ui.recents

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisjadiel.pkfiles.ui.FileActions
import com.luisjadiel.pkfiles.ui.MainViewModel
import com.luisjadiel.pkfiles.ui.components.FileRow
import com.luisjadiel.pkfiles.ui.components.ScreenTitle
import java.io.File

@Composable
fun RecentsScreen(vm: MainViewModel, onOpenFolder: (File) -> Unit) {
    val entries by vm.recents.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(Unit) { vm.loadRecents() }
    Column {
        ScreenTitle("Recientes", "Lo último que se guardó o cambió")
        if (entries.isEmpty()) {
            Text(
                if (loading) "Buscando…" else "Todavía no hay archivos recientes",
                modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(entries, key = { it.file.path }) { entry ->
                FileRow(
                    entry = entry, selected = false, favorite = false,
                    onClick = { FileActions.open(context, entry.file) },
                    onLongClick = { entry.file.parentFile?.let(onOpenFolder) },
                    onMenu = { entry.file.parentFile?.let(onOpenFolder) }
                )
            }
        }
    }
}
