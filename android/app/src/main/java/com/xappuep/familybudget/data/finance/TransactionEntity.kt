package com.xappuep.familybudget.data.finance

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * PWA `transactions[]` (income/expense).
 * [category] и [member] — свободные строки PWA (не отдельные таблицы).
 * [amountMinor] — копейки.
 * [sourceIndex] — индекс в массиве PWA (tie-break: date ↓, createdAt ↓, index ↓).
 */
@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.NO_ACTION,
            onUpdate = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["date"]),
        Index(value = ["type"]),
        Index(value = ["sourceIndex"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val date: String,
    /** `income` | `expense` */
    val type: String,
    val amountMinor: Long,
    val accountId: String,
    val category: String,
    val member: String,
    val comment: String,
    val createdAt: String?,
    val sourceIndex: Int,
)
