package com.luisjadiel.pkfiles.data

import java.io.File

/** Últimas carpetas leídas, para mostrarlas al instante mientras se vuelven a leer. */
class ListingCache(private val capacity: Int = 60) {
    private val map = object : LinkedHashMap<String, List<FileEntry>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<FileEntry>>) = size > capacity
    }

    private fun key(folder: File, showHidden: Boolean) = "$showHidden:${folder.path}"

    @Synchronized fun get(folder: File, showHidden: Boolean): List<FileEntry>? = map[key(folder, showHidden)]
    @Synchronized fun put(folder: File, showHidden: Boolean, entries: List<FileEntry>) { map[key(folder, showHidden)] = entries }
}
