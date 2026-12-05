package com.xappuep.familybudget.domain.finance

/**
 * PWA `calculateSummary` — explicit [asOf] for deposit savings totals.
 */
object SummaryCalculator {
    fun calculate(
        transactions: List<TransactionRef>,
        goals: List<GoalCalcInput>,
        contributions: List<ContributionRef>,
        dateRange: DateRange? = null,
        asOf: String,
    ): SummaryResult {
        val incomeTransactions =
            transactions.filter {
                it.type == "income" && PeriodFilter.transactionInRange(it, dateRange)
            }
        val expenseTransactions =
            transactions.filter {
                it.type == "expense" && PeriodFilter.transactionInRange(it, dateRange)
            }

        val income =
            incomeTransactions.fold(0L) { sum, tx ->
                sum + Money.coerceNonNegative(tx.amount)
            }
        val expense =
            expenseTransactions.fold(0L) { sum, tx ->
                sum + Money.coerceNonNegative(tx.amount)
            }

        val savings =
            goals
                .filter { GoalType.of(it.type) == GoalType.DEPOSIT }
                .fold(0L) { sum, goal ->
                    sum + GoalProgress.currentAmount(goal, contributions, asOf)
                }

        return SummaryResult(
            income = income,
            expense = expense,
            balance = income - expense,
            savings = savings,
            incomeCount = incomeTransactions.size,
            expenseCount = expenseTransactions.size,
        )
    }
}
