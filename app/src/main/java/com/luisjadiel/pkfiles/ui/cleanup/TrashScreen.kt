package com.luisjadiel.pkfiles.ui.cleanup

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luisjadiel.pkfiles.data.Format
import com.luisjadiel.pkfiles.data.TrashItem
import com.luisjadiel.pkfiles.ui.MainViewModel
import com.luisjadiel.pkfiles.ui.components.ConfirmDialog
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(vm: MainViewModel, retentionDays: Int, onBack: () -> Unit) {
    val items by vm.trashItems.collectAsStateWithLifecycle()
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<TrashItem?>(null) }
    LaunchedEffect(Unit) { vm.refreshTrash() }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Papelera") },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Atrás") } },
            actions = { if (items.isNotEmpty()) TextButton(onClick = { confirmEmpty = true }) { Text("Vaciar") } }
        )
    }) { padding ->
        Column(Modifier.padding(padding)) {
            Text(
                "Los elementos se borran solos después de $retentionDays días.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            if (items.isEmpty()) Text("La papelera está vacía", modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(items, key = { it.id }) { item ->
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "${Format.size(item.sizeBytes)} • ${Format.date(item.trashedAt)} • ${File(item.originalPath).parentFile?.name ?: ""}",
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { vm.restore(item) }) { Icon(Icons.Outlined.Restore, contentDescription = "Restaurar") }
                        IconButton(onClick = { confirmDelete = item }) { Icon(Icons.Outlined.DeleteForever, contentDescription = "Borrar para siempre") }
                    }
                }
            }
        }
    }
    if (confirmEmpty) ConfirmDialog(
        "¿Vaciar la papelera?", "Se borrarán para siempre ${items.size} elemento(s). Esta acción no se puede deshacer.", "Vaciar",
        onConfirm = { vm.emptyTrash(); confirmEmpty = false }, onDismiss = { confirmEmpty = false }
    )
    confirmDelete?.let { item ->
        ConfirmDialog(
            "¿Borrar “${item.name}” para siempre?", "Esta acción no se puede deshacer.", "Borrar",
            onConfirm = { vm.deleteForever(item); confirmDelete = null }, onDismiss = { confirmDelete = null }
        )
    }
}
