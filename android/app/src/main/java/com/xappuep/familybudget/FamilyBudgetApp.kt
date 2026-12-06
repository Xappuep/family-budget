package com.xappuep.familybudget

import android.app.Application
import com.xappuep.familybudget.data.finance.FinanceWorkspace
import com.xappuep.familybudget.data.importdata.ImportWizardService
import com.xappuep.familybudget.data.license.LicenseAccessRepository
import com.xappuep.familybudget.data.preferences.ThemePreferencesRepository
import com.xappuep.familybudget.data.preferences.VoiceInputPreferencesRepository
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.SecureStorageGateway
import com.xappuep.familybudget.data.secure.StorageFailure
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class FamilyBudgetApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var themePreferencesRepository: ThemePreferencesRepository
        private set

    lateinit var voiceInputPreferencesRepository: VoiceInputPreferencesRepository
        private set

    lateinit var licenseAccessRepository: LicenseAccessRepository
        private set

    lateinit var secureStorage: SecureStorageGateway
        private set

    /** Survives wizard ViewModel / screen close until explicit «Сбросить тестовое хранилище». */
    lateinit var importWizardService: ImportWizardService
        private set

    lateinit var financeWorkspace: FinanceWorkspace
        private set

    private val _storageStatus = MutableStateFlow<StorageUiStatus>(StorageUiStatus.Initializing)
    val storageStatus: StateFlow<StorageUiStatus> = _storageStatus.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        themePreferencesRepository = ThemePreferencesRepository(this)
        voiceInputPreferencesRepository = VoiceInputPreferencesRepository(this)
        licenseAccessRepository = LicenseAccessRepository(this)
        val writeGate = { licenseAccessRepository }
        val provider = EncryptedDatabaseProvider(this, writeGateProvider = writeGate)
        secureStorage = provider
        importWizardService = ImportWizardService(this, secureStorage, writeGateProvider = writeGate)
        financeWorkspace = FinanceWorkspace(secureStorage, importWizardService, this)
        appScope.launch {
            runCatching { licenseAccessRepository.refresh() }
            openStorage(provider)
        }
    }

    fun retrySecureStorage() {
        val provider = secureStorage as? EncryptedDatabaseProvider ?: return
        appScope.launch { openStorage(provider) }
    }

    private suspend fun openStorage(provider: EncryptedDatabaseProvider) {
        _storageStatus.value = StorageUiStatus.Initializing
        try {
            provider.open()
            // Debug only: reattach stable synth DB if prefs say DEBUG_SYNTH (no fixture reload).
            runCatching { financeWorkspace.restorePersistedModeIfNeeded() }
            _storageStatus.value =
                StorageUiStatus.Ready(
                    cipherVersion = provider.cipherVersionOrNull().orEmpty(),
                )
        } catch (e: StorageFailure) {
            _storageStatus.value = StorageUiStatus.Unavailable(e.userMessageRu)
        } catch (t: Throwable) {
            _storageStatus.value =
                StorageUiStatus.Unavailable(
                    StorageFailure.Internal(t).userMessageRu,
                )
        }
    }
}

sealed class StorageUiStatus {
    data object Initializing : StorageUiStatus()

    data class Ready(
        val cipherVersion: String,
    ) : StorageUiStatus()

    data class Unavailable(
        val messageRu: String,
    ) : StorageUiStatus()
}
