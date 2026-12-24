package com.luisjadiel.pkfiles.data

import java.io.File

enum class FileCategory(val label: String) {
    IMAGES("Imágenes"),
    VIDEOS("Videos"),
    AUDIO("Música"),
    DOCUMENTS("Documentos"),
    APK("Instaladores / APK"),
    ARCHIVES("Comprimidos / ZIP"),
    OTHER("Otros");

    companion object {
        private val byExtension: Map<String, FileCategory> = buildMap {
            listOf("jpg", "jpeg", "png", "gif", "webp", "heic", "bmp").forEach { put(it, IMAGES) }
            listOf("mp4", "mkv", "webm", "3gp", "mov").forEach { put(it, VIDEOS) }
            listOf("mp3", "m4a", "wav", "ogg", "flac", "aac").forEach { put(it, AUDIO) }
            listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "odt").forEach { put(it, DOCUMENTS) }
            put("apk", APK)
            listOf("zip", "rar", "7z", "tar", "gz").forEach { put(it, ARCHIVES) }
        }

        fun ofExtension(extension: String): FileCategory = byExtension[extension.lowercase()] ?: OTHER

        fun of(file: File): FileCategory =
            if (file.isDirectory) OTHER else ofExtension(file.extension)
    }
}
