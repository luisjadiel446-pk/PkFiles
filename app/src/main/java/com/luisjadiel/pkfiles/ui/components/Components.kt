@file:OptIn(ExperimentalFoundationApi::class)

package com.luisjadiel.pkfiles.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Gif
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.FontDownload
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.ContactPage
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Key
import com.luisjadiel.pkfiles.data.FileType
import com.luisjadiel.pkfiles.data.FileCategory
import com.luisjadiel.pkfiles.data.FileEntry
import com.luisjadiel.pkfiles.data.Format
import com.luisjadiel.pkfiles.data.StorageBreakdown
import com.luisjadiel.pkfiles.data.StorageSegment
import com.luisjadiel.pkfiles.data.segments
import com.luisjadiel.pkfiles.data.usedPercent
import com.luisjadiel.pkfiles.ops.OperationState
import com.luisjadiel.pkfiles.ui.theme.PkColors
import java.io.File

fun iconFor(entry: FileEntry): ImageVector =
    if (entry.isDirectory) folderIcon(entry.name) else typeIcon(FileType.ofExtension(entry.file.extension))

private fun folderIcon(name: String): ImageVector = when (name.lowercase()) {
    "download", "downloads" -> Icons.Outlined.Download
    "dcim", "camera" -> Icons.Outlined.PhotoCamera
    "pictures", "screenshots" -> Icons.Outlined.Image
    "movies", "videos" -> Icons.Outlined.Movie
    "music", "ringtones", "audiobooks", "podcasts" -> Icons.Outlined.LibraryMusic
    "documents" -> Icons.Outlined.Description
    "android" -> Icons.Outlined.Android
    "whatsapp", "telegram" -> Icons.Outlined.Chat
    else -> Icons.Outlined.Folder
}

fun typeIcon(type: FileType): ImageVector = when (type) {
    FileType.IMAGE -> Icons.Outlined.Image
    FileType.GIF -> Icons.Outlined.Gif
    FileType.VIDEO -> Icons.Outlined.Movie
    FileType.AUDIO -> Icons.Outlined.MusicNote
    FileType.PDF -> Icons.Outlined.PictureAsPdf
    FileType.WORD -> Icons.Outlined.Description
    FileType.SHEET -> Icons.Outlined.TableChart
    FileType.SLIDES -> Icons.Outlined.Slideshow
    FileType.TEXT -> Icons.Outlined.TextSnippet
    FileType.CODE -> Icons.Outlined.Code
    FileType.WEB -> Icons.Outlined.Language
    FileType.SCRIPT -> Icons.Outlined.Terminal
    FileType.APK -> Icons.Outlined.Android
    FileType.ARCHIVE -> Icons.Outlined.FolderZip
    FileType.EBOOK -> Icons.Outlined.MenuBook
    FileType.SUBTITLE -> Icons.Outlined.Subtitles
    FileType.FONT -> Icons.Outlined.FontDownload
    FileType.DATABASE -> Icons.Outlined.Storage
    FileType.DISK -> Icons.Outlined.Album
    FileType.CONTACT -> Icons.Outlined.ContactPage
    FileType.CALENDAR -> Icons.Outlined.Event
    FileType.KEY -> Icons.Outlined.Key
    FileType.OTHER -> Icons.Outlined.InsertDriveFile
}

fun typeColor(type: FileType): Color = when (type) {
    FileType.IMAGE, FileType.GIF -> PkColors.Images
    FileType.VIDEO, FileType.SUBTITLE -> PkColors.Videos
    FileType.AUDIO -> PkColors.Audio
    FileType.PDF -> Color(0xFFE53935)
    FileType.WORD -> Color(0xFF2B7CD3)
    FileType.SHEET -> Color(0xFF2E9E5B)
    FileType.SLIDES -> Color(0xFFE8710A)
    FileType.CODE, FileType.SCRIPT -> Color(0xFF00ACC1)
    FileType.WEB -> Color(0xFF5C6BC0)
    FileType.APK -> PkColors.of(FileCategory.APK)
    FileType.ARCHIVE -> PkColors.of(FileCategory.ARCHIVES)
    FileType.EBOOK -> Color(0xFF8D6E63)
    FileType.KEY, FileType.DATABASE -> Color(0xFFC0A000)
    FileType.TEXT -> PkColors.Documents
    else -> PkColors.of(FileCategory.OTHER)
}

fun colorFor(entry: FileEntry): Color =
    if (entry.isDirectory) PkColors.Folder else typeColor(FileType.ofExtension(entry.file.extension))

fun segmentColor(segment: StorageSegment): Color = when (segment) {
    StorageSegment.PHOTOS -> PkColors.Images
    StorageSegment.VIDEOS -> PkColors.Videos
    StorageSegment.AUDIO -> PkColors.Audio
    StorageSegment.DOCS -> PkColors.Documents
    StorageSegment.SYSTEM -> PkColors.System
    StorageSegment.FREE -> PkColors.Free
}

@Composable
fun TypeIcon(entry: FileEntry, size: Dp = 44.dp) {
    val color = colorFor(entry)
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(iconFor(entry), contentDescription = null, tint = color)
    }
}

private fun subtitle(entry: FileEntry): String =
    (if (entry.isDirectory) "Carpeta" else Format.size(entry.size)) + " • " + Format.date(entry.modified)

@Composable
fun FileRow(
    entry: FileEntry,
    selected: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenu: () -> Unit
) {
    val background = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    Row(
        modifier = Modifier.fillMaxWidth().background(background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            Thumbnail(entry.file, FileCategory.of(entry.file), 44.dp) { TypeIcon(entry) }
            if (selected) {
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Check, contentDescription = "Seleccionado", tint = MaterialTheme.colorScheme.onPrimary) }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle(entry), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        if (favorite) Icon(Icons.Outlined.Favorite, contentDescription = "Favorito", tint = PkColors.Favorites, modifier = Modifier.size(18.dp))
        IconButton(onClick = onMenu) { Icon(Icons.Outlined.MoreVert, contentDescription = "Más opciones") }
    }
}

@Composable
fun FileGridCard(
    entry: FileEntry,
    selected: Boolean,
    favorite: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    OutlinedCard(
        modifier = Modifier.padding(4.dp).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, border),
        colors = CardDefaults.outlinedCardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Thumbnail(entry.file, FileCategory.of(entry.file), 72.dp) { TypeIcon(entry, 72.dp) }
            Spacer(Modifier.height(8.dp))
            Text(
                (if (favorite) "♥ " else "") + entry.name,
                style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
            Text(
                if (entry.isDirectory) "Carpeta" else Format.size(entry.size),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Ruta tocable: Inicio › DCIM › Camera. */
@Composable
fun Breadcrumb(root: File, path: File, onNavigate: (File) -> Unit, rootLabel: String = "Inicio") {
    val segments = buildList {
        add(rootLabel to root)
        var current = root
        path.relativeTo(root).path.split(File.separatorChar).filter { it.isNotEmpty() }.forEach {
            current = File(current, it)
            add(it to current)
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(path) { listState.scrollToItem(segments.lastIndex) }
    LazyRow(state = listState, verticalAlignment = Alignment.CenterVertically) {
        itemsIndexed(segments) { index, (label, file) ->
            if (index > 0) Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { onNavigate(file) }) {
                Text(
                    label, maxLines = 1,
                    color = if (index == segments.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun StorageCard(breakdown: StorageBreakdown?) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            val parts = breakdown?.segments().orEmpty()
            val total = parts.values.sum().coerceAtLeast(1L).toFloat()
            val track = MaterialTheme.colorScheme.surfaceVariant
            Canvas(Modifier.size(72.dp)) {
                val stroke = 10.dp.toPx()
                val inset = stroke / 2
                val arcSize = Size(size.width - stroke, size.height - stroke)
                drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                var start = -90f
                parts.forEach { (segment, bytes) ->
                    val sweep = bytes / total * 360f
                    if (bytes > 0) drawArc(segmentColor(segment), start, sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    start += sweep
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (breakdown == null) "Calculando almacenamiento…" else "Almacenamiento principal - ${breakdown.usedPercent}% usado",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    parts.forEach { (segment, bytes) ->
                        if (bytes > 0) Box(Modifier.weight(bytes.toFloat()).fillMaxHeight().background(segmentColor(segment)))
                    }
                }
                Spacer(Modifier.height(10.dp))
                StorageSegment.values().toList().chunked(3).forEach { line ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        line.forEach { segment ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(segmentColor(segment)))
                                Spacer(Modifier.width(4.dp))
                                Text(segment.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CategoryTile(label: String, icon: ImageVector, color: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().height(86.dp).padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, fontSize = 12.sp, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
        }
    }
}

@Composable
fun ProgressBanner(state: OperationState, onCancel: () -> Unit, onDismiss: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(12.dp)) {
            if (!state.finished) {
                Text("${state.title}…  ${state.currentName}", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                if (state.totalBytes > 0) {
                    LinearProgressIndicator(progress = { (state.doneBytes.toFloat() / state.totalBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                } else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text("Cancelar") }
                }
            } else {
                Text(state.error ?: "${state.title}: listo", style = MaterialTheme.typography.bodyMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cerrar") }
                }
            }
        }
    }
}
