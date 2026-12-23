package com.luisjadiel.pkfiles

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.luisjadiel.pkfiles.data.ViewerKind
import com.luisjadiel.pkfiles.ui.SettingsHolder
import com.luisjadiel.pkfiles.ui.theme.PkFilesTheme
import com.luisjadiel.pkfiles.ui.viewers.ViewerHost
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class Incoming(val file: File, val kind: ViewerKind, val uri: Uri)

/** Abre un archivo que llega desde otra app ("Abrir con PkFiles"). */
class ViewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as PkFilesApp
        val settings = SettingsHolder(app.settings)
        val data = intent?.data
        val mime = intent?.type
        setContent {
            PkFilesTheme(settings.themeMode) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Content(app, data, mime)
                }
            }
        }
    }

    @Composable
    private fun Content(app: PkFilesApp, data: Uri?, mime: String?) {
        val result = produceState<Result<Incoming>?>(null, data) {
            value = withContext(Dispatchers.IO) { runCatching { resolve(requireNotNull(data), mime) } }
        }.value
        // Archivos abiertos desde dentro de este (por ejemplo, los de un ZIP).
        val opened = remember { mutableStateListOf<File>() }
        BackHandler(enabled = opened.isNotEmpty()) { opened.removeLastOrNull() }
        val incoming = result?.getOrNull()
        val top = opened.lastOrNull()
        val back: () -> Unit = { if (opened.isEmpty()) finish() else opened.removeAt(opened.lastIndex) }
        val open: (File) -> Unit = { file ->
            if (ViewerKind.of(file) == ViewerKind.EXTERNAL) com.luisjadiel.pkfiles.ui.FileActions.open(this, file)
            else opened.add(file)
        }
        when {
            top != null -> ViewerHost(app, ViewerKind.of(top), top, back, open)
            incoming != null -> ViewerHost(app, incoming.kind, incoming.file, back, open, incoming.uri)
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (result == null) CircularProgressIndicator() else Text("No se pudo abrir este archivo")
            }
        }
    }

    private fun resolve(uri: Uri, mime: String?): Incoming {
        if (uri.scheme == "file") {
            val file = File(requireNotNull(uri.path)).canonicalFile
            // Otra app no debe poder pedirnos que mostremos archivos privados de PkFiles.
            require(!file.path.startsWith(File(applicationInfo.dataDir).canonicalPath) && file.canRead())
            return Incoming(file, kindOf(file.name, mime), uri)
        }
        require(uri.scheme == "content")
        realFile(uri)?.let { return Incoming(it, kindOf(it.name, mime), uri) }

        var name = query(uri, OpenableColumns.DISPLAY_NAME)?.substringAfterLast('/')?.takeLast(120).orEmpty()
        if (name.isBlank() || name == "." || name == "..") name = "archivo"
        if ('.' !in name) MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)?.let { name = "$name.$it" }
        val kind = kindOf(name, mime)
        // Video y audio se reproducen directamente, sin copiarlos.
        if (kind == ViewerKind.MEDIA) return Incoming(File(name), kind, uri)

        val folder = File(cacheDir, "incoming/${UUID.randomUUID()}").apply { mkdirs() }
        val copy = File(folder, name)
        requireNotNull(contentResolver.openInputStream(uri)).use { input ->
            copy.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    require(total <= 1_000_000_000L && folder.usableSpace > 100_000_000L) { "Archivo demasiado grande" }
                    output.write(buffer, 0, read)
                }
            }
        }
        return Incoming(copy, kind, uri)
    }

    /** Si el contenido es un archivo del teléfono, se usa directamente (así se puede pasar de foto en foto). */
    private fun realFile(uri: Uri): File? = query(uri, "_data")
        ?.let { File(it) }
        ?.takeIf { it.isFile && it.canRead() && !it.canonicalPath.startsWith(File(applicationInfo.dataDir).canonicalPath) }

    private fun query(uri: Uri, column: String): String? = runCatching {
        contentResolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun kindOf(name: String, mime: String?): ViewerKind {
        val byName = ViewerKind.of(File(name))
        if (byName != ViewerKind.EXTERNAL) return byName
        val type = mime.orEmpty()
        return when {
            type.startsWith("image/") -> ViewerKind.IMAGE
            type.startsWith("video/") || type.startsWith("audio/") -> ViewerKind.MEDIA
            type.startsWith("text/") || type == "application/json" || type == "application/xml" -> ViewerKind.TEXT
            type == "application/zip" || type == "application/x-zip-compressed" -> ViewerKind.ZIP
            type == "application/pdf" -> ViewerKind.PDF
            else -> throw IllegalArgumentException("Tipo no compatible")
        }
    }
}
