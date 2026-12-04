package com.xappuep.familybudget.data.finance

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * PWA `goals[]` — вклады (`deposit`) и кредиты (`credit`) в одной таблице (как в PWA).
 * Денежные поля — копейки; [annualRate] — неденежный Double (как JS Number), не ×100.
 * [sourceIndex] — индекс в массиве PWA.
 */
@Entity(
    tableName = "goals",
    indices = [
        Index(value = ["type"]),
        Index(value = ["openedAt"]),
        Index(value = ["sourceIndex"]),
    ],
)
data class GoalEntity(
    @PrimaryKey val id: String,
    /** `deposit` | `credit` */
    val type: String,
    val name: String,
    val targetMinor: Long,
    val initialAmountMinor: Long,
    val deadline: String,
    val comment: String,
    val openedAt: String,
    val balanceAsOf: String,
    val capitalization: String,
    val annualRate: Double,
    val createdAt: String?,
    val sourceIndex: Int,
)
