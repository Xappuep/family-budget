package com.xappuep.familybudget.domain.finance

/**
 * PWA `calculateCategoryTotals` — sort by amount descending.
 */
object CategoryTotals {
    private const val DEFAULT_CATEGORY = "Без категории"

    fun calculate(
        type: String,
        transactions: List<TransactionRef>,
        dateRange: DateRange? = null,
    ): List<CategoryTotal> {
        val totals = linkedMapOf<String, Long>()
        for (transaction in transactions) {
            if (transaction.type != type) continue
            if (!PeriodFilter.transactionInRange(transaction, dateRange)) continue
            val category =
                if (transaction.category.isNullOrEmpty()) DEFAULT_CATEGORY else transaction.category
            totals[category] =
                (totals[category] ?: 0L) + Money.coerceNonNegative(transaction.amount)
        }
        return totals.entries
            .map { CategoryTotal(name = it.key, amount = it.value) }
            .sortedByDescending { it.amount }
    }
}
