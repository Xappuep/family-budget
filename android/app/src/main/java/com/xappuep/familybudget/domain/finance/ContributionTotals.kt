package com.xappuep.familybudget.domain.finance

/**
 * PWA `getGoalContributionsTotal`.
 */
object ContributionTotals {
    fun totalForGoal(goalId: String, contributions: List<ContributionRef>): Long {
        var sum = 0L
        for (contribution in contributions) {
            if (contribution.goalId == goalId) {
                sum += Money.coerceNonNegative(contribution.amount)
            }
        }
        return sum
    }
}
