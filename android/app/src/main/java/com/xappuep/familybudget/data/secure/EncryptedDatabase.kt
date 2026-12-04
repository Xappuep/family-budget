package com.xappuep.familybudget.data.secure

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Encrypted Room database (SQLCipher). Schema v1: synthetic probe only.
 * Financial tables are intentionally absent until stage 10.2.4.
 */
@Database(
    entities = [StorageProbeEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class EncryptedDatabase : RoomDatabase() {
    abstract fun storageProbeDao(): StorageProbeDao
}
