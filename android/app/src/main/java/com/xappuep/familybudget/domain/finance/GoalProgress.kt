package com.xappuep.familybudget.domain.finance

/**
 * PWA `getGoalCurrentAmount` with explicit [asOf] (no live today).
 */
object GoalProgress {
    fun currentAmount(
        goal: GoalCalcInput,
        contributions: List<ContributionRef>,
        asOf: String,
    ): Long {
        return if (GoalType.of(goal.type) == GoalType.DEPOSIT) {
            DepositCalculator.calculate(goal, contributions, asOf).total
        } else {
            Money.coerceNonNegative(goal.initialAmount) +
                ContributionTotals.totalForGoal(goal.id, contributions)
        }
    }
}
