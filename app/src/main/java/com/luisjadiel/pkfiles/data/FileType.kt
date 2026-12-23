package com.luisjadiel.pkfiles.data

/** Tipo concreto de un archivo, para darle su propio icono y color. */
enum class FileType(vararg val extensions: String) {
    IMAGE("jpg", "jpeg", "png", "webp", "heic", "bmp", "svg"),
    GIF("gif"),
    VIDEO("mp4", "mkv", "webm", "3gp", "mov", "avi"),
    AUDIO("mp3", "m4a", "wav", "ogg", "flac", "aac", "opus", "amr"),
    PDF("pdf"),
    WORD("doc", "docx", "odt", "rtf"),
    SHEET("xls", "xlsx", "ods", "csv"),
    SLIDES("ppt", "pptx", "odp"),
    TEXT("txt", "md", "log", "ini", "conf", "cfg", "properties"),
    CODE("kt", "java", "py", "js", "ts", "c", "cpp", "h", "cs", "php", "go", "rs", "swift", "json", "xml", "yml", "yaml", "gradle", "kts", "sql", "css"),
    WEB("html", "htm", "url", "mht"),
    SCRIPT("sh", "bat", "cmd", "ps1"),
    APK("apk", "apks", "xapk", "apkm"),
    ARCHIVE("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "jar"),
    EBOOK("epub", "mobi", "azw3", "fb2"),
    SUBTITLE("srt", "vtt", "ass"),
    FONT("ttf", "otf", "woff", "woff2"),
    DATABASE("db", "sqlite", "sqlite3"),
    DISK("iso", "img", "obb"),
    CONTACT("vcf"),
    CALENDAR("ics"),
    KEY("pem", "crt", "cer", "p12", "pfx", "jks", "keystore"),
    OTHER;

    companion object {
        private val byExtension = values().flatMap { type -> type.extensions.map { it to type } }.toMap()
        fun ofExtension(extension: String): FileType = byExtension[extension.lowercase()] ?: OTHER
    }
}
