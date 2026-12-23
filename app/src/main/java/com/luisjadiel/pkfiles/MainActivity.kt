package com.luisjadiel.pkfiles

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.luisjadiel.pkfiles.alerts.AlertsJob
import com.luisjadiel.pkfiles.ui.AppNav
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.luisjadiel.pkfiles.ui.SettingsHolder
import com.luisjadiel.pkfiles.ui.theme.PkFilesTheme
import com.luisjadiel.pkfiles.ui.theme.isDark

class MainActivity : ComponentActivity() {
    private var hasAccess by mutableStateOf(false)
    /** Carpeta pedida por un acceso directo u otra app. */
    private var openRequest by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as PkFilesApp
        val settings = SettingsHolder(app.settings)
        hasAccess = Environment.isExternalStorageManager()
        if (savedInstanceState == null) {
            openRequest = intent?.getStringExtra(EXTRA_OPEN_PATH) ?: intent?.data?.takeIf { it.scheme == "file" }?.path
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        setContent {
            val dark = isDark(settings.themeMode)
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                )
                onDispose {}
            }
            PkFilesTheme(settings.themeMode) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (hasAccess) AppNav(app, settings, openRequest, onOpened = { openRequest = null }) else PermissionScreen(onOpenSettings = ::openAccessSettings)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hasAccess = Environment.isExternalStorageManager()
        // Se lee el almacenamiento por adelantado; otras apps pueden haber cambiado archivos.
        if (hasAccess) (application as PkFilesApp).let {
            it.volumes.refresh()
            it.index.refresh()
            it.appScope.launch(Dispatchers.IO) { runCatching { AlertsJob.check(it) } }
        }
    }

    companion object { const val EXTRA_OPEN_PATH = "open_path" }

    private fun openAccessSettings() {
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    }
}

@androidx.compose.runtime.Composable
private fun PermissionScreen(onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(28.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("PkFiles", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Tus archivos, en orden.", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(24.dp))
        Text(
            "Para explorar carpetas y administrar archivos, Android requiere habilitar “Administrar todos los archivos” para PkFiles. La app no accede a carpetas privadas de otras aplicaciones.",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onOpenSettings) { Text("Abrir ajustes de acceso") }
    }
}
