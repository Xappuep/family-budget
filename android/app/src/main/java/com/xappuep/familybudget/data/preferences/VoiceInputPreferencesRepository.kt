package com.xappuep.familybudget.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.voiceInputDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "voice_input_prefs",
)

class VoiceInputPreferencesRepository(
    context: Context,
) {
    private val dataStore = context.applicationContext.voiceInputDataStore

    val soundMode: Flow<VoiceInputSoundMode> =
        dataStore.data.map { prefs ->
            VoiceInputSoundMode.fromStorage(prefs[Keys.SOUND_MODE])
        }

    suspend fun setSoundMode(mode: VoiceInputSoundMode) {
        dataStore.edit { prefs ->
            prefs[Keys.SOUND_MODE] = mode.name
        }
    }

    private object Keys {
        val SOUND_MODE = stringPreferencesKey("voice_sound_mode")
    }
}
