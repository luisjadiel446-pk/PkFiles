package com.luisjadiel.pkfiles.data

import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/** Texto completo para editar, con lo necesario para guardarlo como estaba. */
data class EditableText(val text: String, val utf8: Boolean, val crlf: Boolean, val bom: Boolean)

data class TextContent(val lines: List<String>, val truncated: Boolean, val binary: Boolean)

/** Lee archivos de texto para mostrarlos, con límite de tamaño para que abran rápido. */
object TextDocument {
    private const val MAX_LINE = 2000

    fun read(file: File, maxBytes: Int = 1_000_000): TextContent {
        val buffer = ByteArray(minOf(file.length(), maxBytes.toLong()).toInt())
        var size = 0
        file.inputStream().use { input ->
            while (size < buffer.size) {
                val read = input.read(buffer, size, buffer.size - size)
                if (read < 0) break
                size += read
            }
        }
        for (i in 0 until minOf(size, 8192)) if (buffer[i] == 0.toByte()) return TextContent(emptyList(), false, true)
        val truncated = file.length() > size
        val text = decode(buffer, size, truncated).removePrefix("\uFEFF")
        val lines = text.removeSuffix("\n").split('\n').flatMap { raw ->
            val line = raw.removeSuffix("\r")
            if (line.length <= MAX_LINE) listOf(line) else line.chunked(MAX_LINE)
        }
        return TextContent(lines, truncated, false)
    }

    /** null si es binario o demasiado grande para editarlo con fluidez. */
    fun openForEdit(file: File, maxBytes: Int = 200_000): EditableText? {
        if (file.length() > maxBytes) return null
        val bytes = file.readBytes()
        if (bytes.any { it == 0.toByte() }) return null
        val utf8 = runCatching {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes))
        }.isSuccess
        val raw = String(bytes, if (utf8) Charsets.UTF_8 else Charsets.ISO_8859_1)
        return EditableText(raw.removePrefix("\uFEFF").replace("\r\n", "\n"), utf8, "\r\n" in raw, raw.startsWith("\uFEFF"))
    }

    /** Escribe en un temporal y renombra al final, para no dejar el archivo a medias. */
    fun save(file: File, content: EditableText) {
        var text = if (content.crlf) content.text.replace("\n", "\r\n") else content.text
        if (content.bom) text = "\uFEFF" + text
        val utf8 = content.utf8 || !Charsets.ISO_8859_1.newEncoder().canEncode(text)
        val temp = File(file.parentFile, ".${file.name}.pkpart")
        try {
            temp.writeBytes(text.toByteArray(if (utf8) Charsets.UTF_8 else Charsets.ISO_8859_1))
            check(temp.renameTo(file)) { "No se pudo guardar" }
        } finally {
            temp.delete()
        }
    }

    private fun decode(bytes: ByteArray, size: Int, truncated: Boolean): String {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        val output = java.nio.CharBuffer.allocate(size + 1)
        // Con `endOfInput = false` un carácter cortado al final no cuenta como error.
        val result = decoder.decode(ByteBuffer.wrap(bytes, 0, size), output, !truncated)
        if (result.isError) return String(bytes, 0, size, Charsets.ISO_8859_1)
        output.flip()
        return output.toString()
    }
}

enum class ViewerKind {
    IMAGE, MEDIA, TEXT, ZIP, PDF, EXTERNAL;

    companion object {
        private val text = setOf(
            "txt", "md", "log", "csv", "json", "xml", "html", "htm", "css", "js", "mjs", "ts", "tsx", "jsx", "kt", "kts", "java",
            "py", "c", "h", "cpp", "hpp", "cs", "go", "rs", "swift", "dart", "php", "rb", "sh", "bat", "ps1", "sql", "yaml",
            "yml", "toml", "ini", "cfg", "conf", "properties", "gradle", "pro", "gitignore", "lua", "srt", "vue"
        )

        fun of(file: File): ViewerKind {
            val extension = file.name.substringAfterLast('.', "").lowercase()
            return when {
                extension == "zip" -> ZIP
                extension == "pdf" -> PDF
                extension in text -> TEXT
                else -> when (FileCategory.ofExtension(extension)) {
                    FileCategory.IMAGES -> IMAGE
                    FileCategory.VIDEOS, FileCategory.AUDIO -> MEDIA
                    else -> EXTERNAL
                }
            }
        }
    }
}
