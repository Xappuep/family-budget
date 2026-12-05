package com.xappuep.familybudget.domain.finance

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * PWA `getCreditPaymentDates` + `calculateCreditSchedule`.
 */
object CreditSchedule {
    fun paymentDates(goal: GoalCalcInput, asOfDate: String): List<String> {
        val asOf = FinanceDates.parseUtcDate(asOfDate) ?: return emptyList()
        val deadline = FinanceDates.parseUtcDate(goal.deadline) ?: return emptyList()
        val openedAt = FinanceDates.parseUtcDate(goal.openedAt) ?: return emptyList()
        if (!deadline.isAfter(asOf)) return emptyList()

        val paymentDay = openedAt.dayOfMonth
        var candidate = LocalDate.of(asOf.year, asOf.month, 1)
        val lastDayOfCandidateMonth = candidate.lengthOfMonth()
        candidate = candidate.withDayOfMonth(min(paymentDay, lastDayOfCandidateMonth))
        if (!candidate.isAfter(asOf)) {
            candidate = FinanceDates.addUtcMonths(candidate, 1, paymentDay)
        }

        val dates = mutableListOf<String>()
        while (!candidate.isAfter(deadline)) {
            dates.add(FinanceDates.toIsoDate(candidate))
            candidate = FinanceDates.addUtcMonths(candidate, 1, paymentDay)
        }
        val deadlineStr = goal.deadline ?: return dates
        if (dates.isEmpty() || dates.last() != deadlineStr) {
            dates.add(deadlineStr)
        }
        return dates.distinct()
    }

    fun calculate(
        goal: GoalCalcInput,
        contributions: List<ContributionRef>,
        asOfDate: String,
    ): CreditScheduleResult {
        val target = Money.coerceNonNegative(goal.target)
        val paidPrincipal =
            min(
                target,
                Money.coerceNonNegative(goal.initialAmount) +
                    ContributionTotals.totalForGoal(goal.id, contributions),
            )
        val initialBalance = max(target - paidPrincipal, 0L)
        val paymentDates = paymentDates(goal, asOfDate)
        val monthlyRate = Money.coerceNonNegative(goal.annualRate) / 1200.0

        if (initialBalance == 0L || paymentDates.isEmpty()) {
            return CreditScheduleResult(
                initialBalance = initialBalance,
                monthlyPayment = 0L,
                totalInterest = 0L,
                totalPayment = 0L,
                rows = emptyList(),
            )
        }

        val periods = paymentDates.size
        val exactPayment =
            if (monthlyRate > 0.0) {
                initialBalance.toDouble() * monthlyRate /
                    (1.0 - (1.0 + monthlyRate).pow(-periods.toDouble()))
            } else {
                initialBalance.toDouble() / periods.toDouble()
            }
        val monthlyPayment = Money.jsRound(exactPayment)
        var balance = initialBalance
        var totalInterest = 0L

        val rows =
            paymentDates.mapIndexed { index, date ->
                val interest = Money.jsRound(balance.toDouble() * monthlyRate)
                val principal =
                    if (index == periods - 1) {
                        balance
                    } else {
                        min(balance, max(monthlyPayment - interest, 0L))
                    }
                val payment = principal + interest
                balance -= principal
                totalInterest += interest
                CreditRow(
                    number = index + 1,
                    date = date,
                    payment = payment,
                    principal = principal,
                    interest = interest,
                    balance = balance,
                )
            }

        return CreditScheduleResult(
            initialBalance = initialBalance,
            monthlyPayment = rows.firstOrNull()?.payment ?: 0L,
            totalInterest = totalInterest,
            totalPayment = initialBalance + totalInterest,
            rows = rows,
        )
    }
}
