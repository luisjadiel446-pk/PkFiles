package com.luisjadiel.pkfiles.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luisjadiel.pkfiles.data.FileCategory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ThumbnailCache {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    /** Carga bloqueante: llamar desde un hilo de fondo. */
    fun load(file: File, category: FileCategory, targetPx: Int): Bitmap? {
        val key = file.path + "|" + file.lastModified() + "|" + targetPx
        cache.get(key)?.let { return it }
        val bitmap = runCatching {
            when (category) {
                FileCategory.IMAGES -> decodeImage(file, targetPx)
                FileCategory.VIDEOS -> decodeVideo(file, targetPx)
                else -> null
            }
        }.getOrNull()
        if (bitmap != null) cache.put(key, bitmap)
        return bitmap
    }

    private fun decodeImage(file: File, targetPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= targetPx) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun decodeVideo(file: File, targetPx: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.path)
            val frame = retriever.getFrameAtTime(0) ?: return null
            val scale = targetPx.toFloat() / minOf(frame.width, frame.height)
            return if (scale < 1f) Bitmap.createScaledBitmap(frame, (frame.width * scale).toInt().coerceAtLeast(1), (frame.height * scale).toInt().coerceAtLeast(1), true) else frame
        } finally {
            retriever.release()
        }
    }
}

/** Muestra la miniatura de imágenes y videos; para el resto devuelve false y no dibuja nada. */
@Composable
fun Thumbnail(file: File, category: FileCategory, size: Dp, modifier: Modifier = Modifier, fallback: @Composable () -> Unit) {
    if (category != FileCategory.IMAGES && category != FileCategory.VIDEOS) {
        fallback()
        return
    }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, file.path) {
        value = withContext(Dispatchers.IO) { ThumbnailCache.load(file, category, 192)?.asImageBitmap() }
    }
    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
        )
    } else fallback()
}
