@file:OptIn(ExperimentalMaterial3Api::class)

package com.luisjadiel.pkfiles.ui.viewers

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.luisjadiel.pkfiles.data.EditableText
import com.luisjadiel.pkfiles.data.TextDocument
import com.luisjadiel.pkfiles.ui.components.ConfirmDialog
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** El texto vive aquí para no perderlo al girar la pantalla. */
class EditorViewModel(private val file: File, private val afterSave: (File) -> Boolean) : ViewModel() {
    var original by mutableStateOf<EditableText?>(null)
        private set
    var text by mutableStateOf("")
    var failed by mutableStateOf(false)
        private set

    val changed get() = original?.let { it.text != text } == true

    init { reload() }

    fun reload() {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { runCatching { TextDocument.openForEdit(file) }.getOrNull() }
            original = loaded
            text = loaded?.text.orEmpty()
            failed = loaded == null
        }
    }

    fun save(onResult: (Boolean) -> Unit) {
        val content = original?.copy(text = text) ?: return
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { runCatching { TextDocument.save(file, content); afterSave(file) }.getOrDefault(false) }
            if (saved) original = content
            onResult(saved)
        }
    }
}

@Composable
fun TextEditorScreen(file: File, afterSave: (File) -> Boolean = { true }, onClose: () -> Unit) {
    val vm: EditorViewModel = viewModel(key = "edit:${file.path}", factory = viewModelFactory { initializer { EditorViewModel(file, afterSave) } })
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    // Al volver a entrar se lee otra vez, salvo que haya cambios sin guardar.
    LaunchedEffect(Unit) { if (!vm.changed) vm.reload() }
    fun close() { if (vm.changed) confirm = true else onClose() }
    BackHandler { close() }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            navigationIcon = { IconButton(onClick = ::close) { Icon(Icons.Outlined.Close, contentDescription = "Cerrar editor") } },
            actions = {
                IconButton(
                    enabled = vm.changed,
                    onClick = {
                        vm.save { ok -> Toast.makeText(context, if (ok) "Guardado" else "No se pudo guardar", Toast.LENGTH_SHORT).show() }
                    }
                ) { Icon(Icons.Outlined.Save, contentDescription = "Guardar") }
            }
        )
    }) { padding ->
        when {
            vm.failed -> Text("Este archivo es demasiado grande para editarlo (máximo 200 KB)", Modifier.padding(padding).padding(24.dp))
            vm.original == null -> CircularProgressIndicator(Modifier.padding(padding).padding(24.dp))
            else -> BasicTextField(
                value = vm.text,
                onValueChange = { vm.text = it },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.padding(padding).imePadding().fillMaxSize().padding(12.dp)
            )
        }
    }

    if (confirm) ConfirmDialog(
        "¿Salir sin guardar?", "Se perderán los cambios.", "Salir",
        onConfirm = { confirm = false; vm.text = vm.original?.text.orEmpty(); onClose() },
        onDismiss = { confirm = false }
    )
}
