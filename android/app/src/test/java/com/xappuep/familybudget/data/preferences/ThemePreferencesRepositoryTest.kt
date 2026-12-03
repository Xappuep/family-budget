package com.xappuep.familybudget.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * JVM unit coverage for theme persistence mapping without a device.
 * Uses PreferenceDataStoreFactory with a temp file (same API as production DataStore).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ThemePreferencesRepositoryTest {
    private val themeKey = stringPreferencesKey("theme_mode")

    @Test
    fun setAndRead_persistsThemeModeAcrossReads() =
        runTest {
            val tempDir = createTempDirectory("theme-prefs-test").toFile()
            try {
                val dispatcher = UnconfinedTestDispatcher(testScheduler)
                val scope = TestScope(dispatcher + Job())
                val dataStore =
                    PreferenceDataStoreFactory.create(
                        scope = scope,
                        produceFile = { File(tempDir, "ui_theme_prefs.preferences_pb") },
                    )

                dataStore.edit { it[themeKey] = ThemeMode.DARK.name }
                assertEquals(
                    ThemeMode.DARK,
                    ThemeMode.fromStorage(dataStore.data.first()[themeKey]),
                )

                dataStore.edit { it[themeKey] = ThemeMode.LIGHT.name }
                assertEquals(
                    ThemeMode.LIGHT,
                    ThemeMode.fromStorage(dataStore.data.first()[themeKey]),
                )

                dataStore.edit { it[themeKey] = ThemeMode.SYSTEM.name }
                assertEquals(
                    ThemeMode.SYSTEM,
                    ThemeMode.fromStorage(dataStore.data.first()[themeKey]),
                )
            } finally {
                tempDir.deleteRecursively()
            }
        }
}
