package com.luisjadiel.pkfiles.data

import org.junit.Assert.*
import org.junit.Test

class FakeStore : KeyValueStore {
    private val strings = HashMap<String, String>()
    private val sets = HashMap<String, Set<String>>()
    override fun getStrings(key: String) = sets[key] ?: emptySet()
    override fun putStrings(key: String, value: Set<String>) { sets[key] = value }
    override fun getString(key: String, default: String) = strings[key] ?: default
    override fun putString(key: String, value: String) { strings[key] = value }
}

class StoresTest {
    @Test fun favoritesToggleAddsThenRemoves() {
        val f = FavoritesStore(FakeStore())
        assertTrue(f.toggle("/a/b.txt")); assertTrue(f.isFavorite("/a/b.txt"))
        assertFalse(f.toggle("/a/b.txt")); assertFalse(f.isFavorite("/a/b.txt"))
        assertTrue(f.all().isEmpty())
    }

    @Test fun favoritesSurviveNewStoreInstance() {
        val backing = FakeStore()
        FavoritesStore(backing).toggle("/z"); FavoritesStore(backing).toggle("/a")
        assertEquals(listOf("/a", "/z"), FavoritesStore(backing).all())
    }

    @Test fun settingsDefaultsAndPersistence() {
        val backing = FakeStore()
        val s = SettingsStore(backing)
        assertEquals(ThemeMode.SYSTEM, s.themeMode); assertEquals(ViewMode.LIST, s.viewMode)
        assertFalse(s.showHidden); assertEquals(30, s.trashRetentionDays)
        s.themeMode = ThemeMode.DARK; s.viewMode = ViewMode.GRID; s.showHidden = true; s.trashRetentionDays = 7
        val again = SettingsStore(backing)
        assertEquals(ThemeMode.DARK, again.themeMode); assertEquals(ViewMode.GRID, again.viewMode)
        assertTrue(again.showHidden); assertEquals(7, again.trashRetentionDays)
    }

    @Test fun corruptStoredValuesFallBackToDefaults() {
        val backing = FakeStore(); backing.putString("theme", "???"); backing.putString("trash_days", "abc")
        val s = SettingsStore(backing)
        assertEquals(ThemeMode.SYSTEM, s.themeMode); assertEquals(30, s.trashRetentionDays)
    }
}
