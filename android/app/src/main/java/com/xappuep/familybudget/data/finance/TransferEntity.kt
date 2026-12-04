package com.xappuep.familybudget.data.finance

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * PWA `transfers[]`. [amountMinor] — копейки.
 * [sourceIndex] — индекс в массиве PWA для stable order (date + отсутствующий createdAt).
 * FK без cascade: удаление счетов с ссылками — на более позднем этапе.
 */
@Entity(
    tableName = "transfers",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromAccountId"],
            onDelete = ForeignKey.NO_ACTION,
            onUpdate = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["toAccountId"],
            onDelete = ForeignKey.NO_ACTION,
            onUpdate = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["fromAccountId"]),
        Index(value = ["toAccountId"]),
        Index(value = ["date"]),
        Index(value = ["sourceIndex"]),
    ],
)
data class TransferEntity(
    @PrimaryKey val id: String,
    val date: String,
    val fromAccountId: String,
    val toAccountId: String,
    val amountMinor: Long,
    val comment: String,
    val createdAt: String?,
    val sourceIndex: Int,
)
