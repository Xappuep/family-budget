package com.xappuep.familybudget.data.secure

import androidx.sqlite.db.SupportSQLiteOpenHelper
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * SQLCipher Room open-helper factory.
 * Passphrase is copied for the factory; caller may clear its own buffer after open wiring.
 * File wipe on failure is forbidden at [EncryptedDatabaseProvider] (no deleteDatabase / no destructive migration).
 */
class FailClosedOpenHelperFactory(
    private val passphrase: ByteArray,
) : SupportSQLiteOpenHelper.Factory {
    override fun create(
        configuration: SupportSQLiteOpenHelper.Configuration,
    ): SupportSQLiteOpenHelper {
        // sqlcipher-android loads via System.loadLibrary (not legacy SQLiteDatabase.loadLibs).
        System.loadLibrary("sqlcipher")
        return SupportOpenHelperFactory(passphrase.copyOf()).create(configuration)
    }
}
