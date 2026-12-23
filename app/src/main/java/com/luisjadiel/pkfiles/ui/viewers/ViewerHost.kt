package com.luisjadiel.pkfiles.ui.viewers

import android.net.Uri
import androidx.compose.runtime.Composable
import com.luisjadiel.pkfiles.PkFilesApp
import com.luisjadiel.pkfiles.data.ViewerKind
import java.io.File

/** Elige el visor adecuado; lo usan la app y la apertura desde otras apps. */
@Composable
fun ViewerHost(
    app: PkFilesApp,
    kind: ViewerKind,
    file: File,
    onBack: () -> Unit,
    onOpenFile: (File) -> Unit,
    uri: Uri = Uri.fromFile(file)
) {
    when (kind) {
        ViewerKind.IMAGE -> ImageViewerScreen(file, onBack)
        ViewerKind.MEDIA -> MediaScreen(file, onBack, uri)
        ViewerKind.ZIP -> ZipViewerScreen(app, file, onBack, onOpenFile)
        ViewerKind.PDF -> PdfViewerScreen(file, onBack)
        else -> {
            // Las copias temporales no se editan: los cambios se perderían.
            val editable = file.canWrite() && !file.path.startsWith(app.cacheDir.path)
            TextViewerScreen(file, onBack, editable)
        }
    }
}
