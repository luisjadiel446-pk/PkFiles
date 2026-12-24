package com.luisjadiel.pkfiles.data

interface KeyValueStore {
    fun getStrings(key: String): Set<String>
    fun putStrings(key: String, value: Set<String>)
    fun getString(key: String, default: String): String
    fun putString(key: String, value: String)
}

class FavoritesStore(private val store: KeyValueStore) {
    fun all(): List<String> = store.getStrings(KEY).sorted()
    fun isFavorite(path: String) = path in store.getStrings(KEY)

    /** Devuelve true si tras el cambio el elemento es favorito. */
    fun toggle(path: String): Boolean {
        val current = store.getStrings(KEY)
        val added = path !in current
        store.putStrings(KEY, if (added) current + path else current - path)
        return added
    }

    private companion object { const val KEY = "favorites" }
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class ViewMode { LIST, GRID }

class SettingsStore(private val store: KeyValueStore) {
    var themeMode: ThemeMode
        get() = enumOrDefault(store.getString("theme", ""), ThemeMode.SYSTEM)
        set(value) = store.putString("theme", value.name)

    var viewMode: ViewMode
        get() = enumOrDefault(store.getString("view", ""), ViewMode.LIST)
        set(value) = store.putString("view", value.name)

    var sortMode: SortMode
        get() = enumOrDefault(store.getString("sort", ""), SortMode.NAME)
        set(value) = store.putString("sort", value.name)

    var showHidden: Boolean
        get() = store.getString("show_hidden", "false") == "true"
        set(value) = store.putString("show_hidden", value.toString())

    var alertLowSpace: Boolean
        get() = store.getString("alert_space", "true") == "true"
        set(value) = store.putString("alert_space", value.toString())

    var alertDownloads: Boolean
        get() = store.getString("alert_downloads", "true") == "true"
        set(value) = store.putString("alert_downloads", value.toString())

    var trashRetentionDays: Int
        get() = store.getString("trash_days", "30").toIntOrNull()?.takeIf { it > 0 } ?: 30
        set(value) = store.putString("trash_days", value.coerceAtLeast(1).toString())

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == name } ?: default
}
