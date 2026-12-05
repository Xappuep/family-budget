package com.xappuep.familybudget.domain.finance

/**
 * PWA `isTransactionInDateRange` — inclusive lexicographic ISO date compare.
 */
object PeriodFilter {
    fun inRange(date: String?, dateRange: DateRange?): Boolean {
        if (dateRange == null) return true
        val txDate = date ?: ""
        if (!dateRange.from.isNullOrEmpty() && txDate < dateRange.from) return false
        if (!dateRange.to.isNullOrEmpty() && txDate > dateRange.to) return false
        return true
    }

    fun transactionInRange(transaction: TransactionRef, dateRange: DateRange?): Boolean =
        inRange(transaction.date, dateRange)
}
