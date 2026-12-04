package com.xappuep.familybudget.data.secure

import androidx.room.Database
import androidx.room.RoomDatabase
import com.xappuep.familybudget.data.finance.AccountDao
import com.xappuep.familybudget.data.finance.AccountEntity
import com.xappuep.familybudget.data.finance.ContributionDao
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.GoalDao
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionDao
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferDao
import com.xappuep.familybudget.data.finance.TransferEntity

/**
 * Encrypted Room database (SQLCipher).
 * v1: synthetic probe (10.2.3).
 * v2: + financial tables mapped from PWA schemaVersion 2 (10.2.4).
 * v3: + sourceIndex for PWA array order / stable tie-break (10.2.4).
 * Room version ≠ PWA backup schemaVersion.
 */
@Database(
    entities = [
        StorageProbeEntity::class,
        AccountEntity::class,
        TransferEntity::class,
        TransactionEntity::class,
        GoalEntity::class,
        ContributionEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class EncryptedDatabase : RoomDatabase() {
    abstract fun storageProbeDao(): StorageProbeDao

    abstract fun accountDao(): AccountDao

    abstract fun transferDao(): TransferDao

    abstract fun transactionDao(): TransactionDao

    abstract fun goalDao(): GoalDao

    abstract fun contributionDao(): ContributionDao
}
