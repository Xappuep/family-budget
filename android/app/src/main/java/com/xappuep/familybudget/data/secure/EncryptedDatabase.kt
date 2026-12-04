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
import com.xappuep.familybudget.data.voice.VoiceHabitDao
import com.xappuep.familybudget.data.voice.VoiceHabitEntity

/**
 * Encrypted Room database (SQLCipher).
 * v1: probe (10.2.3).
 * v2: + finance (10.2.4).
 * v3: + sourceIndex (10.2.4).
 * v4: + voice_habits (10.2.6). Dictionary version ≠ financial schemaVersion ≠ Room version.
 */
@Database(
    entities = [
        StorageProbeEntity::class,
        AccountEntity::class,
        TransferEntity::class,
        TransactionEntity::class,
        GoalEntity::class,
        ContributionEntity::class,
        VoiceHabitEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class EncryptedDatabase : RoomDatabase() {
    abstract fun storageProbeDao(): StorageProbeDao

    abstract fun accountDao(): AccountDao

    abstract fun transferDao(): TransferDao

    abstract fun transactionDao(): TransactionDao

    abstract fun goalDao(): GoalDao

    abstract fun contributionDao(): ContributionDao

    abstract fun voiceHabitDao(): VoiceHabitDao
}
