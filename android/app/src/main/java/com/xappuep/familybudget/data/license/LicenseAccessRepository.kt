package com.xappuep.familybudget.data.license

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Application-scoped license / trial access. Survives finance reset.
 * Re-verifies stored FB2 proofs on each [refresh].
 */
class LicenseAccessRepository(
    context: Context,
    testNamespace: String? = null,
    clock: () -> Long = { System.currentTimeMillis() },
    verifier: Fb2LicenseVerifier = Fb2LicenseVerifier(),
) : FinancialWriteGate {
    private val paths = LicenseStoragePaths(context, testNamespace)
    private val controller =
        AccessController(
            installationIdStore = InstallationIdStore(paths.installationIdFile),
            accessRecordStore = AccessRecordStore(paths.accessRecordFile),
            verifier = verifier,
            clock = clock,
        )

    private val mutex = Mutex()
    private val _snapshot = MutableStateFlow<AccessSnapshot?>(null)
    val snapshot: StateFlow<AccessSnapshot?> = _snapshot.asStateFlow()

    suspend fun refresh(): AccessSnapshot =
        mutex.withLock {
            val snap = controller.evaluate()
            _snapshot.value = snap
            snap
        }

    suspend fun installationId(): String =
        mutex.withLock {
            controller.installationId()
        }

    suspend fun activate(rawToken: String): LicenseActivationResult =
        mutex.withLock {
            val result = controller.activate(rawToken)
            if (result is LicenseActivationResult.Success) {
                _snapshot.value = result.snapshot
            } else {
                _snapshot.value = controller.evaluate()
            }
            result
        }

    override suspend fun requireWriteAccess() {
        mutex.withLock {
            controller.requireWriteAccess()
        }
    }

    /** Current cached snapshot or a fresh evaluate (for sync-ish UI reads). */
    fun peekOrEvaluate(): AccessSnapshot {
        return _snapshot.value ?: controller.evaluate().also { _snapshot.value = it }
    }
}
