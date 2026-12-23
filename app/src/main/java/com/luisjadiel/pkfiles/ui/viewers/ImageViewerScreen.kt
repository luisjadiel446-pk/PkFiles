package com.luisjadiel.pkfiles.ui.viewers

import android.graphics.ImageDecoder
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import com.luisjadiel.pkfiles.data.ViewerKind
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_SIDE = 2560

private fun decode(file: File): ImageBitmap? = runCatching {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
        val biggest = maxOf(info.size.width, info.size.height)
        if (biggest > MAX_SIDE) {
            val scale = MAX_SIDE.toFloat() / biggest
            decoder.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1)
            )
        }
    }.asImageBitmap()
}.getOrNull()

/** Visor de imágenes: deslizar entre las de la misma carpeta, pellizcar o tocar dos veces para ampliar. */
@Composable
fun ImageViewerScreen(file: File, onBack: () -> Unit) {
    val images by produceState<List<File>?>(null, file) {
        value = withContext(Dispatchers.IO) {
            val siblings = file.parentFile?.listFiles()
                ?.filter { it.isFile && !it.name.startsWith(".") && ViewerKind.of(it) == ViewerKind.IMAGE }
                ?.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .orEmpty()
            if (file in siblings) siblings else listOf(file)
        }
    }
    val list = images
    if (list == null) {
        ViewerScaffold(file, onBack) { CircularProgressIndicator(Modifier.align(Alignment.Center)) }
        return
    }
    val pager = rememberPagerState(initialPage = list.indexOf(file).coerceAtLeast(0)) { list.size }
    var zoomed by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { zoomed = false }
    ViewerScaffold(list[pager.currentPage.coerceIn(0, list.lastIndex)], onBack) {
        HorizontalPager(
            state = pager,
            // Las imágenes vecinas se cargan antes de llegar a ellas.
            beyondViewportPageCount = 1,
            userScrollEnabled = !zoomed,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            ZoomableImage(list[page], active = page == pager.currentPage) { zoomed = it }
        }
    }
}

@Composable
private fun ZoomableImage(file: File, active: Boolean, onZoomed: (Boolean) -> Unit) {
    val state by produceState<Pair<Boolean, ImageBitmap?>>(false to null, file) {
        value = true to withContext(Dispatchers.IO) { decode(file) }
    }
    var scale by remember(file) { mutableFloatStateOf(1f) }
    var offset by remember(file) { mutableStateOf(Offset.Zero) }
    LaunchedEffect(active) { if (!active) { scale = 1f; offset = Offset.Zero } }

    Box(
        Modifier.fillMaxSize()
            .pointerInput(file) {
                detectTapGestures(onDoubleTap = {
                    scale = if (scale > 1f) 1f else 2.5f
                    offset = Offset.Zero
                    onZoomed(scale > 1f)
                })
            }
            .pointerInput(file) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        // Con un dedo y sin ampliar, el gesto pasa al paginador para cambiar de foto.
                        if (event.changes.size > 1 || scale > 1f) {
                            scale = (scale * event.calculateZoom()).coerceIn(1f, 6f)
                            val maxX = size.width * (scale - 1f) / 2f
                            val maxY = size.height * (scale - 1f) / 2f
                            val moved = offset + event.calculatePan()
                            offset = Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY))
                            onZoomed(scale > 1f)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val bitmap = state.second
        when {
            bitmap != null -> Image(
                bitmap = bitmap,
                contentDescription = file.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y
                }
            )
            state.first -> Text("No se pudo mostrar esta imagen")
            else -> CircularProgressIndicator()
        }
    }
}
