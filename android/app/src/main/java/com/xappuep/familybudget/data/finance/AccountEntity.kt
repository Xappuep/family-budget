package com.xappuep.familybudget.data.finance

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * PWA `accounts[]` (schemaVersion 2).
 * [openingBalanceMinor] — целые копейки (PWA `openingBalance`).
 * [sourceIndex] — индекс в массиве PWA (порядок экспорта / tie-break без createdAt).
 */
@Entity(
    tableName = "accounts",
    indices = [
        Index(value = ["name"]),
        Index(value = ["sourceIndex"]),
    ],
)
data class AccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val openingBalanceMinor: Long,
    val createdAt: String?,
    val sourceIndex: Int,
)
