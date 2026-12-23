package com.luisjadiel.pkfiles.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.luisjadiel.pkfiles.data.ThemeMode
import com.luisjadiel.pkfiles.data.ViewMode
import com.luisjadiel.pkfiles.ui.SettingsHolder
import com.luisjadiel.pkfiles.ui.components.ScreenTitle

@Composable
fun SettingsScreen(settings: SettingsHolder, version: String) {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        ScreenTitle("Ajustes")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Group("Tema") {
                listOf(ThemeMode.SYSTEM to "Sistema", ThemeMode.LIGHT to "Claro", ThemeMode.DARK to "Oscuro").forEach { (mode, label) ->
                    FilterChip(selected = settings.themeMode == mode, onClick = { settings.updateTheme(mode) }, label = { Text(label) })
                }
            }
            Group("Vista de archivos") {
                listOf(ViewMode.LIST to "Lista", ViewMode.GRID to "Cuadrícula").forEach { (mode, label) ->
                    FilterChip(selected = settings.viewMode == mode, onClick = { settings.updateViewMode(mode) }, label = { Text(label) })
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Mostrar archivos ocultos", style = MaterialTheme.typography.bodyLarge)
                    Text("Los que empiezan por un punto", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = settings.showHidden, onCheckedChange = { settings.updateShowHidden(it) })
            }
            Group("Días en la papelera") {
                listOf(7, 15, 30, 60).forEach { days ->
                    FilterChip(selected = settings.trashRetentionDays == days, onClick = { settings.updateTrashDays(days) }, label = { Text("$days") })
                }
            }
            Toggle("Avisar si queda poco espacio", "Menos del 10 % libre", settings.alertLowSpace, settings::updateAlertLowSpace)
            Toggle("Avisar de descargas nuevas", "Se revisa cada 15 minutos o más", settings.alertDownloads, settings::updateAlertDownloads)
            val context = LocalContext.current
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Abrir archivos con PkFiles", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Toca una foto, video, ZIP o documento en cualquier app, elige PkFiles y marca “Siempre”. " +
                        "Android no permite sustituir del todo al explorador del sistema.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        )
                    }
                }) { Text("Ajustes de la app (predeterminados)") }
            }
            Text("PkFiles $version", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Toggle(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}
