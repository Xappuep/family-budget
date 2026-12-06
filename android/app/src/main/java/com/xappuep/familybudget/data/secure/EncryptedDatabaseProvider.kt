package com.xappuep.familybudget.data.secure

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import com.xappuep.familybudget.data.finance.FinanceMigrations
import com.xappuep.familybudget.data.finance.FinanceRepository
import com.xappuep.familybudget.data.license.AlwaysAllowWriteGate
import com.xappuep.familybudget.data.license.FinancialWriteGate
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
/**
 * Thread-safe lifecycle owner for the single encrypted Room database.
 * Never deletes DB/DEK on failure; never enables destructive migrations.
 */
class EncryptedDatabaseProvider(
    context: Context,
    private val paths: SecureStoragePaths = SecureStoragePaths(context),
    private val protector: KeystoreAesGcmProtector = KeystoreAesGcmProtector(),
    private val containerStore: DekContainerStore = DekContainerStore(paths),
    private val keyManager: DatabaseKeyManager =
        DatabaseKeyManager(paths, protector, containerStore),
    private val writeGateProvider: () -> FinancialWriteGate = { AlwaysAllowWriteGate },
) : SecureStorageGateway {
    private val appContext = context.applicationContext
    private val mutex = Mutex()
    private val databaseRef = AtomicReference<EncryptedDatabase?>()
    private val passphraseRef = AtomicReference<ByteArray?>()
    private val failureRef = AtomicReference<StorageFailure?>()
    private val cipherVersionRef = AtomicReference<String?>()

    override fun lastFailure(): StorageFailure? = failureRef.get()

    override fun isAvailable(): Boolean = databaseRef.get() != null

    override fun cipherVersionOrNull(): String? = cipherVersionRef.get()

    override fun probeDaoOrNull(): StorageProbeDao? = databaseRef.get()?.storageProbeDao()

    override suspend fun <T> withDatabase(block: suspend (EncryptedDatabase) -> T): T =
        withContext(Dispatchers.IO) {
            val db = openLocked()
            block(db)
        }

    suspend fun open(): EncryptedDatabase =
        withContext(Dispatchers.IO) {
            openLocked()
        }

    suspend fun close() =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                databaseRef.getAndSet(null)?.close()
                passphraseRef.getAndSet(null)?.fill(0)
            }
        }

    private suspend fun openLocked(): EncryptedDatabase {
        databaseRef.get()?.let { return it }
        return mutex.withLock {
            databaseRef.get()?.let { return it }
            try {
                System.loadLibrary("sqlcipher")
                val passphrase = keyManager.obtainSqlCipherPassphrase()
                passphraseRef.set(passphrase)
                val factory = FailClosedOpenHelperFactory(passphrase)
                val db =
                    Room.databaseBuilder(
                        appContext,
                        EncryptedDatabase::class.java,
                        paths.databaseFile.absolutePath,
                    )
                        .openHelperFactory(factory)
                        .addMigrations(
                            FinanceMigrations.MIGRATION_1_2,
                            FinanceMigrations.MIGRATION_2_3,
                            FinanceMigrations.MIGRATION_3_4,
                        )
                        // Fail-closed: no fallbackToDestructiveMigration / no auto wipe.
                        .build()

                // Force open + verify SQLCipher is active (do not close Room's connection).
                val supportDb = db.openHelper.writableDatabase
                val version = queryCipherVersion(supportDb)
                if (version.isNullOrBlank()) {
                    db.close()
                    throw StorageFailure.DatabaseOpenFailed(
                        IllegalStateException("cipher_version empty"),
                    )
                }
                cipherVersionRef.set(version)

                keyManager.clearInitMarker()
                databaseRef.set(db)
                failureRef.set(null)
                db
            } catch (e: StorageFailure) {
                failureRef.set(e)
                wipePassphraseOnly()
                throw e
            } catch (t: Throwable) {
                val mapped = mapOpenThrowable(t)
                failureRef.set(mapped)
                wipePassphraseOnly()
                throw mapped
            }
        }
    }

    private fun wipePassphraseOnly() {
        passphraseRef.getAndSet(null)?.fill(0)
    }

    private fun queryCipherVersion(db: SupportSQLiteDatabase): String? {
        db.query("PRAGMA cipher_version").use { cursor ->
            return if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }

    private fun mapOpenThrowable(t: Throwable): StorageFailure {
        val message = (t.message ?: "") + (t.cause?.message ?: "")
        return when {
            message.contains("file is not a database", ignoreCase = true) ||
                message.contains("file is encrypted", ignoreCase = true) ||
                message.contains("HMAC", ignoreCase = true) ||
                message.contains("encrypt", ignoreCase = true) &&
                message.contains("key", ignoreCase = true) ->
                StorageFailure.WrongSqlCipherKey(t)
            message.contains("no space", ignoreCase = true) ||
                message.contains("ENOSPC", ignoreCase = true) ->
                StorageFailure.InsufficientStorage(t)
            message.contains("migration", ignoreCase = true) ->
                StorageFailure.SchemaMigrationFailed(t)
            message.contains("corrupt", ignoreCase = true) ->
                StorageFailure.DatabaseCorrupt(t)
            t is StorageFailure -> t
            else -> StorageFailure.DatabaseOpenFailed(t)
        }
    }

    /** Test helper: exposes paths without opening. */
    fun pathsForTests(): SecureStoragePaths = paths

    fun financeRepositoryOrNull(): FinanceRepository? =
        databaseRef.get()?.let { FinanceRepository(it, writeGateProvider()) }
}
