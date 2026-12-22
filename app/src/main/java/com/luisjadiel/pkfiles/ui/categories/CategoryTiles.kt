package com.luisjadiel.pkfiles.ui.categories

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.luisjadiel.pkfiles.ui.theme.PkColors

data class CategoryTileInfo(val key: String, val label: String, val icon: ImageVector, val color: Color)

/** Las ocho categorías rápidas. `DOWNLOADS` abre la carpeta Download; `FAVORITES` los favoritos. */
val categoryTiles = listOf(
    CategoryTileInfo("IMAGES", "Imágenes", Icons.Outlined.Image, PkColors.Images),
    CategoryTileInfo("VIDEOS", "Videos", Icons.Outlined.Movie, PkColors.Videos),
    CategoryTileInfo("AUDIO", "Música", Icons.Outlined.MusicNote, PkColors.Audio),
    CategoryTileInfo("DOCUMENTS", "Documentos", Icons.Outlined.Description, PkColors.Documents),
    CategoryTileInfo("DOWNLOADS", "Descargas", Icons.Outlined.Download, PkColors.Downloads),
    CategoryTileInfo("APK", "Instaladores / APK", Icons.Outlined.Android, PkColors.Apk),
    CategoryTileInfo("ARCHIVES", "Comprimidos / ZIP", Icons.Outlined.FolderZip, PkColors.Archives),
    CategoryTileInfo("FAVORITES", "Favoritos", Icons.Outlined.Favorite, PkColors.Favorites)
)
