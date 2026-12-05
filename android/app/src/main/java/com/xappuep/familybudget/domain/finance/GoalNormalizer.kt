package com.xappuep.familybudget.domain.finance

/**
 * PWA `normalizeGoal` — pass explicit [today] (`YYYY-MM-DD`) for tests / golden asOf.
 */
object GoalNormalizer {
    fun normalize(goal: GoalCalcInput, today: String): GoalCalcInput {
        val type = GoalType.of(goal.type)
        val createdDate =
            if (goal.createdAt != null) goal.createdAt.take(10) else ""

        val openedAt =
            when {
                !goal.openedAt.isNullOrEmpty() -> goal.openedAt
                createdDate.isNotEmpty() -> createdDate
                else -> today
            }

        val defaultBalanceDate =
            if (!goal.deadline.isNullOrEmpty() && goal.deadline < today) {
                goal.deadline
            } else {
                today
            }

        val balanceAsOf =
            if (type == GoalType.DEPOSIT) {
                if (!goal.balanceAsOf.isNullOrEmpty()) goal.balanceAsOf else defaultBalanceDate
            } else {
                openedAt
            }

        val capitalization =
            if (type == GoalType.DEPOSIT && goal.capitalization == "none") {
                "none"
            } else {
                "monthly"
            }

        return goal.copy(
            type = type.value,
            annualRate = Money.coerceNonNegative(goal.annualRate),
            openedAt = openedAt,
            balanceAsOf = balanceAsOf,
            capitalization = capitalization,
        )
    }
}
