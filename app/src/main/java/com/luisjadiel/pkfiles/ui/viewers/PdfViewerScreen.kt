package com.luisjadiel.pkfiles.ui.viewers

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** PdfRenderer solo admite una página abierta a la vez y no se puede usar después de cerrarlo. */
private class PdfDocument(file: File) {
    private val renderer = PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY))
    private var closed = false
    val pageCount = renderer.pageCount

    @Synchronized
    fun render(index: Int, width: Int): Bitmap? {
        if (closed) return null
        return renderer.openPage(index).use { page ->
            val height = (width.toLong() * page.height / page.width).toInt().coerceIn(1, 4096)
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                it.eraseColor(android.graphics.Color.WHITE)
                page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            }
        }
    }

    @Synchronized
    fun close() {
        if (!closed) { closed = true; renderer.close() }
    }
}

@Composable
fun PdfViewerScreen(file: File, onBack: () -> Unit) {
    val document = remember(file.path) { runCatching { PdfDocument(file) }.getOrNull() }
    DisposableEffect(document) { onDispose { document?.close() } }
    ViewerScaffold(file, onBack) {
        if (document == null) {
            Text("No se pudo abrir el PDF (dañado o con contraseña)", Modifier.align(Alignment.Center))
        } else BoxWithConstraints(Modifier.fillMaxSize()) {
            val width = constraints.maxWidth.coerceIn(1, 1600)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(document.pageCount) { index ->
                    val bitmap by produceState<Bitmap?>(null, document, index, width) {
                        value = withContext(Dispatchers.IO) { runCatching { document.render(index, width) }.getOrNull() }
                    }
                    val page = bitmap
                    if (page != null) Image(
                        page.asImageBitmap(), contentDescription = "Página ${index + 1}",
                        contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth()
                    ) else Box(Modifier.fillMaxWidth().aspectRatio(0.71f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}
