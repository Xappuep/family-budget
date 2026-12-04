package com.xappuep.familybudget.data.finance

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * PWA `contributions[]` — пополнения вклада / платежи по кредиту.
 * [amountMinor] — копейки.
 * [sourceIndex] — индекс в массиве PWA для stable order.
 */
@Entity(
    tableName = "contributions",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.NO_ACTION,
            onUpdate = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.NO_ACTION,
            onUpdate = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["goalId"]),
        Index(value = ["accountId"]),
        Index(value = ["date"]),
        Index(value = ["sourceIndex"]),
    ],
)
data class ContributionEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val accountId: String,
    val date: String,
    val amountMinor: Long,
    val source: String,
    val comment: String,
    val createdAt: String?,
    val sourceIndex: Int,
)
