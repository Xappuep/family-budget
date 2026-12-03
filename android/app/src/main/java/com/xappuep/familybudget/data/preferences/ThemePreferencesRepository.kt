package com.xappuep.familybudget.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ui_theme_prefs",
)

class ThemePreferencesRepository(
    context: Context,
) {
    private val dataStore = context.applicationContext.themeDataStore

    val themeMode: Flow<ThemeMode> =
        dataStore.data.map { prefs ->
            ThemeMode.fromStorage(prefs[Keys.THEME_MODE])
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }
}
