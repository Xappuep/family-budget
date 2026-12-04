package com.xappuep.familybudget.data.secure

import java.security.SecureRandom

/**
 * Creates and recovers the SQLCipher DEK. Plaintext DEK is only held in memory briefly
 * for open; never persisted. Does not generate a new DEK when any prior storage artifact exists.
 */
class DatabaseKeyManager(
    private val paths: SecureStoragePaths,
    private val protector: KeystoreAesGcmProtector,
    private val containerStore: DekContainerStore,
    private val secureRandom: SecureRandom = SecureRandom(),
) {
    /**
     * Returns a SQLCipher passphrase byte array for SupportOpenHelperFactory.
     * Uses raw-key hex form `x'<64 hex chars>'` so the 256-bit DEK is not treated as a password string.
     */
    fun obtainSqlCipherPassphrase(): ByteArray {
        val orphaned =
            paths.initMarkerFile.exists() ||
                (paths.anyDatabaseArtifactExists() && !containerStore.exists()) ||
                (containerStore.exists() && !paths.anyDatabaseArtifactExists() && paths.initMarkerFile.exists())

        if (orphaned && !containerStore.exists()) {
            throw StorageFailure.IncompleteInitialization()
        }

        if (containerStore.exists()) {
            if (!protector.hasAlias()) {
                throw StorageFailure.KeystoreAliasMissing()
            }
            val container = containerStore.read()
            val dek = protector.unwrapDek(container)
            return try {
                toSqlCipherRawKeyPassphrase(dek)
            } finally {
                dek.fill(0)
            }
        }

        if (paths.anyDatabaseArtifactExists()) {
            throw StorageFailure.DekContainerMissing()
        }

        return createFreshDekPassphrase()
    }

    private fun createFreshDekPassphrase(): ByteArray {
        paths.initMarkerFile.writeText("init")
        try {
            protector.ensureKeyExists()
            val dek = ByteArray(DEK_BYTES).also { secureRandom.nextBytes(it) }
            try {
                val container = protector.wrapDek(dek)
                containerStore.writeNew(container)
                return toSqlCipherRawKeyPassphrase(dek)
            } finally {
                dek.fill(0)
            }
        } catch (e: StorageFailure) {
            containerStore.deleteTempOnly()
            throw e
        } catch (t: Throwable) {
            containerStore.deleteTempOnly()
            throw StorageFailure.Internal(t)
        } finally {
            // Marker cleared only after successful DB open by EncryptedDatabaseProvider.
        }
    }

    fun clearInitMarker() {
        paths.initMarkerFile.delete()
    }

    companion object {
        const val DEK_BYTES: Int = 32

        fun toSqlCipherRawKeyPassphrase(dek: ByteArray): ByteArray {
            require(dek.size == DEK_BYTES) { "DEK must be 256-bit" }
            val hex = buildString(dek.size * 2) {
                for (b in dek) {
                    append(String.format("%02x", b))
                }
            }
            // SQLCipher raw key form; UTF-8 bytes of the pragma key literal.
            return ("x'$hex'").toByteArray(Charsets.UTF_8)
        }
    }
}
