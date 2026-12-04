package com.xappuep.familybudget.data.secure

/**
 * Stable entry for future financial repositories (10.2.4+).
 * Callers must use this instead of opening Room/SQLCipher directly.
 */
interface SecureStorageGateway {
    suspend fun <T> withDatabase(block: suspend (EncryptedDatabase) -> T): T

    fun probeDaoOrNull(): StorageProbeDao?

    fun lastFailure(): StorageFailure?

    fun isAvailable(): Boolean

    fun cipherVersionOrNull(): String?
}
