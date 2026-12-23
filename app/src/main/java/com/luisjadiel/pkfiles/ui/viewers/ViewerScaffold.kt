@file:OptIn(ExperimentalMaterial3Api::class)

package com.luisjadiel.pkfiles.ui.viewers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.luisjadiel.pkfiles.ui.FileActions
import java.io.File

/** Barra común de los visores: atrás, compartir y abrir con otra app. */
@Composable
fun ViewerScaffold(
    file: File,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable BoxScope.() -> Unit
) {
    val context = LocalContext.current
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Atrás") } },
            actions = {
                actions()
                if (file.isAbsolute) {
                    IconButton(onClick = { FileActions.share(context, listOf(file)) }) { Icon(Icons.Outlined.Share, contentDescription = "Compartir") }
                    IconButton(onClick = { FileActions.open(context, file) }) { Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = "Abrir con otra app") }
                }
            }
        )
    }) { padding -> Box(Modifier.padding(padding).fillMaxSize(), content = content) }
}
