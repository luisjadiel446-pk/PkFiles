package com.luisjadiel.pkfiles.ui.viewers

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luisjadiel.pkfiles.data.SyntaxHighlighter
import com.luisjadiel.pkfiles.data.TextContent
import com.luisjadiel.pkfiles.data.TextDocument
import com.luisjadiel.pkfiles.data.TokenKind
import com.luisjadiel.pkfiles.data.TokenSpan
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class Loaded(val content: TextContent, val spans: List<List<TokenSpan>>)

private fun colorOf(kind: TokenKind): Color = when (kind) {
    TokenKind.KEYWORD -> Color(0xFF7C8CFF)
    TokenKind.STRING -> Color(0xFF4CAF7D)
    TokenKind.NUMBER -> Color(0xFFE0964A)
    TokenKind.COMMENT -> Color(0xFF8A8F98)
}

/** Lector de texto y código: números de línea, colores, ajuste de línea, tamaño de letra y búsqueda. */
@Composable
fun TextViewerScreen(file: File, onBack: () -> Unit, editable: Boolean = false) {
    var editing by rememberSaveable(file.path) { mutableStateOf(false) }
    if (editing) TextEditorScreen(file) { editing = false }
    else TextReader(file, onBack, if (editable) ({ editing = true }) else null)
}

@Composable
private fun TextReader(file: File, onBack: () -> Unit, onEdit: (() -> Unit)?) {
    val result by produceState<Result<Loaded>?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val content = TextDocument.read(file)
                Loaded(content, SyntaxHighlighter.highlight(content.lines, file.name.substringAfterLast('.', "")))
            }
        }
    }
    var wrap by rememberSaveable { mutableStateOf(true) }
    var fontSize by rememberSaveable { mutableIntStateOf(13) }
    var query by rememberSaveable { mutableStateOf("") }
    var match by remember { mutableIntStateOf(-1) }
    val list = rememberLazyListState()
    val horizontal = rememberScrollState()
    val scope = rememberCoroutineScope()

    ViewerScaffold(file, onBack, actions = {
        if (onEdit != null) IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Editar") }
        IconButton(onClick = { wrap = !wrap }) { Icon(Icons.AutoMirrored.Outlined.WrapText, contentDescription = "Ajustar líneas") }
        IconButton(onClick = { fontSize = (fontSize - 1).coerceAtLeast(9) }) { Icon(Icons.Outlined.TextDecrease, contentDescription = "Letra más pequeña") }
        IconButton(onClick = { fontSize = (fontSize + 1).coerceAtMost(26) }) { Icon(Icons.Outlined.TextIncrease, contentDescription = "Letra más grande") }
    }) {
        val loaded = result?.getOrNull()
        when {
            result == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            loaded == null -> Text("No se pudo leer el archivo", Modifier.align(Alignment.Center))
            loaded.content.binary -> Text("Este archivo no es de texto", Modifier.align(Alignment.Center))
            else -> Column(Modifier.fillMaxSize()) {
                val lines = loaded.content.lines
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it; match = -1 }, singleLine = true,
                        placeholder = { Text("Buscar en el texto") }, modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (query.isEmpty()) return@IconButton
                        val next = (1..lines.size).map { (match + it) % lines.size }.firstOrNull { lines[it].contains(query, ignoreCase = true) }
                        if (next != null) { match = next; scope.launch { list.scrollToItem(next) } }
                    }) { Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Siguiente coincidencia") }
                }
                if (loaded.content.truncated) {
                    Text("Archivo grande: se muestra solo el primer MB", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelSmall)
                }
                val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = fontSize.sp, color = MaterialTheme.colorScheme.onSurface)
                val measurer = rememberTextMeasurer()
                val charWidth = remember(fontSize) { measurer.measure("0000000000", style).size.width / 10f }
                val density = LocalDensity.current
                val numberWidth = with(density) { (charWidth * lines.size.toString().length).toDp() } + 16.dp
                val longest = remember(lines) { lines.maxOfOrNull { line -> line.length + line.count { it == '\t' } * 7 } ?: 0 }
                val lineWidth = with(density) { (charWidth * (longest + 2)).toDp() } + numberWidth
                val highlight = MaterialTheme.colorScheme.primaryContainer
                SelectionContainer(Modifier.weight(1f)) {
                    Box(if (wrap) Modifier.fillMaxSize() else Modifier.fillMaxSize().horizontalScroll(horizontal)) {
                        LazyColumn(
                            state = list,
                            modifier = if (wrap) Modifier.fillMaxSize() else Modifier.fillMaxHeight().width(lineWidth),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            items(lines.size) { index ->
                                Row(Modifier.fillMaxWidth()) {
                                    Text("${index + 1}", style = style.copy(color = colorOf(TokenKind.COMMENT)), modifier = Modifier.width(numberWidth).padding(start = 8.dp))
                                    val text = buildAnnotatedString {
                                        append(lines[index])
                                        loaded.spans[index].forEach { addStyle(SpanStyle(color = colorOf(it.kind)), it.start, it.end) }
                                        if (index == match) addStyle(SpanStyle(background = highlight), 0, lines[index].length)
                                    }
                                    Text(text, style = style, softWrap = wrap, modifier = Modifier.weight(1f).padding(end = 8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
