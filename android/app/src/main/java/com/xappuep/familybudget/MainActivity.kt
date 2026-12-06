package com.xappuep.familybudget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.xappuep.familybudget.data.preferences.ThemeMode
import com.xappuep.familybudget.data.preferences.VoiceInputSoundMode
import com.xappuep.familybudget.ui.FamilyBudgetAppShell
import com.xappuep.familybudget.ui.theme.FamilyBudgetTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as FamilyBudgetApp
        setContent {
            val themeMode by app.themePreferencesRepository.themeMode
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val voiceSoundMode by app.voiceInputPreferencesRepository.soundMode
                .collectAsStateWithLifecycle(initialValue = VoiceInputSoundMode.MUTE)
            val storageStatus by app.storageStatus
                .collectAsStateWithLifecycle(initialValue = StorageUiStatus.Initializing)
            FamilyBudgetTheme(themeMode = themeMode) {
                FamilyBudgetAppShell(
                    themeMode = themeMode,
                    onThemeModeChange = { mode ->
                        lifecycleScope.launch {
                            app.themePreferencesRepository.setThemeMode(mode)
                        }
                    },
                    voiceSoundMode = voiceSoundMode,
                    onVoiceSoundModeChange = { mode ->
                        lifecycleScope.launch {
                            app.voiceInputPreferencesRepository.setSoundMode(mode)
                        }
                    },
                    storageStatus = storageStatus,
                    onRetryStorage = { app.retrySecureStorage() },
                )
            }
        }
    }
}
