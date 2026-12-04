package com.xappuep.familybudget.data.secure

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Synthetic probe rows for stage 10.2.3 only — not a financial entity (those arrive in 10.2.4).
 */
@Entity(tableName = "storage_probe")
data class StorageProbeEntity(
    @PrimaryKey val id: String,
    val marker: String,
    val payload: String,
    val createdAtEpochMs: Long,
)
