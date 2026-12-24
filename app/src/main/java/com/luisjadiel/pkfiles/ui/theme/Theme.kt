package com.luisjadiel.pkfiles.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.luisjadiel.pkfiles.data.FileCategory
import com.luisjadiel.pkfiles.data.ThemeMode

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5B8CFF),
    onPrimary = Color(0xFF0B1020),
    primaryContainer = Color(0xFF1E2C52),
    onPrimaryContainer = Color(0xFFD8E2FF),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE8EAF0),
    surface = Color(0xFF14171D),
    onSurface = Color(0xFFE8EAF0),
    surfaceVariant = Color(0xFF1B1F27),
    onSurfaceVariant = Color(0xFF9AA3B2),
    outline = Color(0xFF3A404C),
    outlineVariant = Color(0xFF2A2F3A),
    error = Color(0xFFFF6B6B)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F5BFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE5FF),
    onPrimaryContainer = Color(0xFF0B1B52),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF14171D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14171D),
    surfaceVariant = Color(0xFFECEEF4),
    onSurfaceVariant = Color(0xFF5B6372),
    outline = Color(0xFFB9BECA),
    outlineVariant = Color(0xFFDADDE6),
    error = Color(0xFFD93636)
)

@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun PkFilesTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isDark(mode)) DarkColors else LightColors, content = content)
}

/** Colores por categoría, tomados de la captura de referencia. */
object PkColors {
    val Images = Color(0xFF2EC4F1)
    val Videos = Color(0xFFA855F7)
    val Audio = Color(0xFFF59E0B)
    val Documents = Color(0xFF34C759)
    val System = Color(0xFF3B6FE0)
    val Free = Color(0xFF8E8E93)
    val Apk = Color(0xFF2DD4BF)
    val Archives = Color(0xFFFACC15)
    val Favorites = Color(0xFFFF5A5F)
    val Downloads = Color(0xFF5B8CFF)
    val Folder = Color(0xFF8FA1C4)

    fun of(category: FileCategory): Color = when (category) {
        FileCategory.IMAGES -> Images
        FileCategory.VIDEOS -> Videos
        FileCategory.AUDIO -> Audio
        FileCategory.DOCUMENTS -> Documents
        FileCategory.APK -> Apk
        FileCategory.ARCHIVES -> Archives
        FileCategory.OTHER -> Free
    }
}
