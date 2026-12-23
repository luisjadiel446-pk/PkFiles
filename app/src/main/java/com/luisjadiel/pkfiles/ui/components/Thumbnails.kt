package com.luisjadiel.pkfiles.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luisjadiel.pkfiles.data.FileCategory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Miniaturas en memoria y en disco: cada foto o video se procesa una sola vez. */
object ThumbnailCache {
    private const val DISK_LIMIT = 100L * 1024 * 1024
    private var folder: File? = null

    /** Pocas a la vez: decodificar muchas en paralelo atasca la lista. */
    val permits = Semaphore(4)

    private val memory = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun init(directory: File) {
        directory.mkdirs()
        folder = directory
    }

    fun trimDisk() {
        val files = folder?.listFiles() ?: return
        var total = files.sumOf { it.length() }
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= DISK_LIMIT) break
            total -= file.length()
            file.delete()
        }
    }

    fun key(file: File) = file.path + "|" + file.lastModified()

    fun cached(key: String): Bitmap? = memory.get(key)

    /** Carga bloqueante: llamar desde un hilo de fondo. */
    fun load(file: File, category: FileCategory, key: String): Bitmap? {
        memory.get(key)?.let { return it }
        val saved = folder?.let { File(it, "${key.hashCode()}_${key.length}.webp") }
        var bitmap = saved?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        if (bitmap == null) {
            val created = runCatching {
                val size = Size(192, 192)
                if (category == FileCategory.VIDEOS) ThumbnailUtils.createVideoThumbnail(file, size, null)
                else ThumbnailUtils.createImageThumbnail(file, size, null)
            }.getOrNull() ?: return null
            if (saved != null) runCatching {
                saved.outputStream().use { created.compress(Bitmap.CompressFormat.WEBP_LOSSY, 80, it) }
            }
            bitmap = created
        }
        memory.put(key, bitmap)
        return bitmap
    }
}

/** Muestra la miniatura de imágenes y videos; para el resto dibuja `fallback`. */
@Composable
fun Thumbnail(file: File, category: FileCategory, size: Dp, modifier: Modifier = Modifier, fallback: @Composable () -> Unit) {
    if (category != FileCategory.IMAGES && category != FileCategory.VIDEOS) {
        fallback()
        return
    }
    val key = remember(file.path) { ThumbnailCache.key(file) }
    // Si ya está en memoria se pinta en el primer fotograma, sin parpadeo.
    val bitmap by produceState(initialValue = ThumbnailCache.cached(key), key) {
        if (value == null) value = ThumbnailCache.permits.withPermit {
            withContext(Dispatchers.IO) { ThumbnailCache.load(file, category, key) }
        }
    }
    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = remember(loaded) { loaded.asImageBitmap() },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(RoundedCornerShape(10.dp))
        )
    } else fallback()
}
