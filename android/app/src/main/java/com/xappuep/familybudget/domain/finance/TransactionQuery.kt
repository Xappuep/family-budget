package com.xappuep.familybudget.domain.finance

import com.xappuep.familybudget.data.finance.TransactionEntity

/**
 * PWA sort / group / filter helpers for operations list (no new money formulas).
 */
object TransactionQuery {
    data class Filters(
        val dateRange: DateRange? = null,
        val type: String? = null, // income | expense | null=all
        val accountId: String? = null,
        val category: String? = null,
        val member: String? = null,
    )

    fun sortNewestFirst(transactions: List<TransactionEntity>): List<TransactionEntity> =
        transactions.sortedWith(
            compareByDescending<TransactionEntity> { it.date }
                .thenByDescending { it.createdAt ?: "" }
                .thenByDescending { it.sourceIndex },
        )

    fun filter(
        transactions: List<TransactionEntity>,
        filters: Filters,
    ): List<TransactionEntity> =
        transactions.filter { tx ->
            PeriodFilter.inRange(tx.date, filters.dateRange) &&
                (filters.type.isNullOrEmpty() || tx.type == filters.type) &&
                (filters.accountId.isNullOrEmpty() || tx.accountId == filters.accountId) &&
                (filters.category.isNullOrEmpty() ||
                    tx.category.equals(filters.category, ignoreCase = true)) &&
                (filters.member.isNullOrEmpty() ||
                    tx.member.equals(filters.member, ignoreCase = true))
        }

    fun groupByDate(transactions: List<TransactionEntity>): List<Pair<String, List<TransactionEntity>>> {
        val sorted = sortNewestFirst(transactions)
        val groups = linkedMapOf<String, MutableList<TransactionEntity>>()
        for (tx in sorted) {
            groups.getOrPut(tx.date) { mutableListOf() }.add(tx)
        }
        return groups.entries.map { it.key to it.value.toList() }
    }

    fun periodRange(
        period: String,
        todayIso: String,
        customFrom: String? = null,
        customTo: String? = null,
    ): DateRange? {
        val year = todayIso.take(4)
        val month = todayIso.take(7)
        return when (period) {
            "month" -> DateRange(from = "$month-01", to = "$month-31")
            "year" -> DateRange(from = "$year-01-01", to = "$year-12-31")
            "custom" ->
                DateRange(
                    from = customFrom?.takeIf { it.isNotBlank() },
                    to = customTo?.takeIf { it.isNotBlank() },
                )
            "all" -> null
            else -> DateRange(from = "$month-01", to = "$month-31")
        }
    }
}
