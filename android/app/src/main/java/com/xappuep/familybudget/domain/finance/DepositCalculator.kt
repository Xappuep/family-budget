package com.xappuep.familybudget.domain.finance

import java.time.LocalDate

/**
 * PWA `calculateDeposit` — exact UTC day loop, JS Math.round capitalization.
 */
object DepositCalculator {
    fun calculate(
        goal: GoalCalcInput,
        contributions: List<ContributionRef>,
        asOfDate: String,
    ): DepositResult {
        val openedAt = if (!goal.openedAt.isNullOrEmpty()) goal.openedAt else asOfDate
        val balanceAsOf = if (!goal.balanceAsOf.isNullOrEmpty()) goal.balanceAsOf else openedAt
        val accrualStart = if (balanceAsOf > openedAt) balanceAsOf else openedAt
        val calculationDate =
            if (!goal.deadline.isNullOrEmpty() && goal.deadline < asOfDate) {
                goal.deadline
            } else {
                asOfDate
            }

        val start = FinanceDates.parseUtcDate(accrualStart)
        val end = FinanceDates.parseUtcDate(calculationDate)
        if (start == null || end == null || end.isBefore(start)) {
            return DepositResult(principal = 0L, interest = 0L, total = 0L)
        }

        val contributionsByDate = linkedMapOf<String, Long>()
        for (contribution in contributions) {
            if (contribution.goalId != goal.id) continue
            val contribDate = contribution.date
            if (!contribDate.isNullOrEmpty() && contribDate < accrualStart) continue

            val effectiveDate =
                if (!contribDate.isNullOrEmpty() && contribDate > accrualStart) {
                    contribDate
                } else {
                    accrualStart
                }
            if (effectiveDate <= calculationDate) {
                contributionsByDate[effectiveDate] =
                    (contributionsByDate[effectiveDate] ?: 0L) +
                        Money.coerceNonNegative(contribution.amount)
            }
        }

        var principal = Money.coerceNonNegative(goal.initialAmount)
        var balance = principal
        var accrued = 0.0
        var current: LocalDate = start
        val annualRate = Money.coerceNonNegative(goal.annualRate) / 100.0
        val capitalization = if (goal.capitalization == "none") "none" else "monthly"

        while (!current.isAfter(end)) {
            val dateString = FinanceDates.toIsoDate(current)
            val contribution = contributionsByDate[dateString] ?: 0L
            principal += contribution
            balance += contribution

            if (current.isBefore(end) && annualRate > 0.0) {
                val year = current.year
                val daysInYear = FinanceDates.daysInUtcYear(year).toDouble()
                accrued += balance.toDouble() * annualRate / daysInYear

                val tomorrow = current.plusDays(1)
                val isMonthEnd = tomorrow.month != current.month
                if (capitalization == "monthly" && isMonthEnd) {
                    val capitalized = Money.jsRound(accrued)
                    balance += capitalized
                    accrued -= capitalized.toDouble()
                }
            }
            current = current.plusDays(1)
        }

        val interest = Money.jsRound((balance - principal).toDouble() + accrued)
        return DepositResult(
            principal = principal,
            interest = interest,
            total = principal + interest,
        )
    }
}
