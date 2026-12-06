package com.xappuep.familybudget.data.finance

import android.content.Context
import com.xappuep.familybudget.BuildConfig
import com.xappuep.familybudget.data.importdata.ImportWizardService
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.SecureStorageGateway
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Active finance DB for product UI: production encrypted storage by default.
 * Debug may switch to isolated synthetic testNamespace (never in Release UI wiring).
 * Mode is persisted via [DebugFinancePrefs] so process death does not drop synth UI.
 */
class FinanceWorkspace(
    private val productionStorage: SecureStorageGateway,
    private val importWizardService: ImportWizardService,
    context: Context,
) {
    enum class Mode {
        PRODUCTION,
        DEBUG_SYNTH,
    }

    private val debugPrefs = DebugFinancePrefs(context)
    private val mutex = Mutex()
    private val _mode = MutableStateFlow(Mode.PRODUCTION)
    val mode: StateFlow<Mode> = _mode.asStateFlow()

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    private val idCounter = AtomicLong(System.currentTimeMillis())

    fun newId(): String = UUID.randomUUID().toString()

    fun bump() {
        _revision.value = idCounter.incrementAndGet()
    }

    /**
     * Debug-only: if prefs say DEBUG_SYNTH, reopen stable synth DB and restore mode.
     * Never auto-loads SYNTH_extended fixture. Release builds no-op.
     */
    suspend fun restorePersistedModeIfNeeded() {
        if (!BuildConfig.DEBUG) return
        if (debugPrefs.readMode() != Mode.DEBUG_SYNTH) return
        val ns = debugPrefs.readSynthNamespace()
        val opened =
            importWizardService.ensureOpenPersistentSynth(
                namespace = ns,
                alias = DebugFinancePrefs.DEFAULT_SYNTH_ALIAS,
            )
        mutex.withLock {
            _mode.value = if (opened) Mode.DEBUG_SYNTH else Mode.PRODUCTION
        }
        if (!opened) {
            debugPrefs.writeMode(Mode.PRODUCTION)
        }
        bump()
    }

    suspend fun repository(): FinanceRepository? =
        mutex.withLock {
            when (_mode.value) {
                Mode.PRODUCTION -> {
                    val provider = productionStorage as? EncryptedDatabaseProvider ?: return@withLock null
                    if (!provider.isAvailable()) return@withLock null
                    provider.financeRepositoryOrNull()
                }
                Mode.DEBUG_SYNTH -> importWizardService.synthFinanceRepositoryOrNull()
            }
        }

    /** Explicit «Перейти на основное хранилище» — keep synth files on disk. */
    suspend fun useProduction() {
        mutex.withLock {
            _mode.value = Mode.PRODUCTION
            if (BuildConfig.DEBUG) {
                debugPrefs.writeMode(Mode.PRODUCTION)
            }
        }
        bump()
    }

    /**
     * Switch UI to isolated synth DB. Opens stable namespace if needed.
     * Persists DEBUG_SYNTH in Debug prefs.
     */
    suspend fun useDebugSynth(): Boolean {
        if (!BuildConfig.DEBUG) return false
        val opened =
            importWizardService.ensureOpenPersistentSynth(
                namespace = debugPrefs.readSynthNamespace(),
                alias = DebugFinancePrefs.DEFAULT_SYNTH_ALIAS,
            )
        val ok =
            mutex.withLock {
                val repo = importWizardService.synthFinanceRepositoryOrNull()
                if (!opened || repo == null) {
                    false
                } else {
                    _mode.value = Mode.DEBUG_SYNTH
                    debugPrefs.writeMode(Mode.DEBUG_SYNTH)
                    true
                }
            }
        if (ok) bump()
        return ok
    }

    /**
     * Explicit «Удалить тестовые данные» — dispose+delete synth namespace files, prefs → PRODUCTION.
     */
    suspend fun wipeDebugSynth(): Boolean {
        if (!BuildConfig.DEBUG) return false
        mutex.withLock {
            importWizardService.resetTestStorage()
            _mode.value = Mode.PRODUCTION
            debugPrefs.clearSynthMode()
        }
        bump()
        return true
    }

    suspend fun snapshot(): FinanceSnapshot? {
        val finance = repository() ?: return null
        return FinanceSnapshot(
            accounts = finance.getAllAccounts(),
            transfers = finance.getAllTransfers(),
            transactions = finance.getAllTransactions(),
            goals = finance.getAllGoals(),
            contributions = finance.getAllContributions(),
            mode = _mode.value,
        )
    }
}

data class FinanceSnapshot(
    val accounts: List<AccountEntity>,
    val transfers: List<TransferEntity>,
    val transactions: List<TransactionEntity>,
    val goals: List<GoalEntity>,
    val contributions: List<ContributionEntity>,
    val mode: FinanceWorkspace.Mode,
) {
    val isEmpty: Boolean
        get() =
            accounts.isEmpty() &&
                transfers.isEmpty() &&
                transactions.isEmpty() &&
                goals.isEmpty() &&
                contributions.isEmpty()
}
