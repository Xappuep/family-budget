package com.xappuep.familybudget.domain.finance

import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity

/**
 * Merged chronological operations feed from existing entities (no duplicate DB rows).
 * Transfers and contributions are listed here for UX only — they are NOT fed into
 * [SummaryCalculator] income/expense.
 */
enum class HistoryKind {
    INCOME,
    EXPENSE,
    TRANSFER,
    DEPOSIT_CONTRIB,
    CREDIT_PAYMENT,
}

sealed class HistoryItem {
    abstract val id: String
    abstract val kind: HistoryKind
    abstract val date: String
    abstract val amountMinor: Long
    abstract val createdAt: String?
    abstract val sourceIndex: Int
    abstract val typeLabel: String
    abstract val comment: String
    abstract val member: String
    abstract val accountId: String?
    abstract val secondaryAccountId: String?
    abstract val goalId: String?
    abstract val goalName: String?

    data class Tx(
        val entity: TransactionEntity,
        override val typeLabel: String,
    ) : HistoryItem() {
        override val id: String = entity.id
        override val kind: HistoryKind =
            if (entity.type == "income") HistoryKind.INCOME else HistoryKind.EXPENSE
        override val date: String = entity.date
        override val amountMinor: Long = entity.amountMinor
        override val createdAt: String? = entity.createdAt
        override val sourceIndex: Int = entity.sourceIndex
        override val comment: String = entity.comment
        override val member: String = entity.member
        override val accountId: String? = entity.accountId
        override val secondaryAccountId: String? = null
        override val goalId: String? = null
        override val goalName: String? = null
    }

    data class Transfer(
        val entity: TransferEntity,
        override val typeLabel: String = "Перевод",
    ) : HistoryItem() {
        override val id: String = entity.id
        override val kind: HistoryKind = HistoryKind.TRANSFER
        override val date: String = entity.date
        override val amountMinor: Long = entity.amountMinor
        override val createdAt: String? = entity.createdAt
        override val sourceIndex: Int = entity.sourceIndex
        override val comment: String = entity.comment
        override val member: String = ""
        override val accountId: String? = entity.fromAccountId
        override val secondaryAccountId: String? = entity.toAccountId
        override val goalId: String? = null
        override val goalName: String? = null
    }

    data class Contribution(
        val entity: ContributionEntity,
        override val kind: HistoryKind,
        override val typeLabel: String,
        override val goalName: String?,
    ) : HistoryItem() {
        override val id: String = entity.id
        override val date: String = entity.date
        override val amountMinor: Long = entity.amountMinor
        override val createdAt: String? = entity.createdAt
        override val sourceIndex: Int = entity.sourceIndex
        override val comment: String = entity.comment
        override val member: String = entity.source
        override val accountId: String? = entity.accountId
        override val secondaryAccountId: String? = null
        override val goalId: String? = entity.goalId
    }
}

object HistoryQuery {
    data class Filters(
        val dateRange: DateRange? = null,
        val kind: HistoryKind? = null,
        val accountId: String? = null,
        val category: String? = null,
        val member: String? = null,
    )

    fun merge(
        transactions: List<TransactionEntity>,
        transfers: List<TransferEntity>,
        contributions: List<ContributionEntity>,
        goals: List<GoalEntity>,
    ): List<HistoryItem> {
        val goalById = goals.associateBy { it.id }
        val items = ArrayList<HistoryItem>(transactions.size + transfers.size + contributions.size)
        for (tx in transactions) {
            if (tx.type != "income" && tx.type != "expense") continue
            items.add(
                HistoryItem.Tx(
                    entity = tx,
                    typeLabel = if (tx.type == "income") "Доход" else "Расход",
                ),
            )
        }
        for (tr in transfers) {
            items.add(HistoryItem.Transfer(entity = tr))
        }
        for (c in contributions) {
            val goal = goalById[c.goalId]
            val isCredit = goal?.type == "credit"
            items.add(
                HistoryItem.Contribution(
                    entity = c,
                    kind = if (isCredit) HistoryKind.CREDIT_PAYMENT else HistoryKind.DEPOSIT_CONTRIB,
                    typeLabel = if (isCredit) "Платёж по кредиту" else "Пополнение вклада",
                    goalName = goal?.name,
                ),
            )
        }
        return sortNewestFirst(items)
    }

    fun sortNewestFirst(items: List<HistoryItem>): List<HistoryItem> =
        items.sortedWith(
            compareByDescending<HistoryItem> { it.date }
                .thenByDescending { it.createdAt ?: "" }
                .thenByDescending { it.sourceIndex }
                .thenByDescending { it.id },
        )

    fun filter(
        items: List<HistoryItem>,
        filters: Filters,
    ): List<HistoryItem> =
        items.filter { item ->
            PeriodFilter.inRange(item.date, filters.dateRange) &&
                (filters.kind == null || item.kind == filters.kind) &&
                accountMatches(item, filters.accountId) &&
                categoryMatches(item, filters.category) &&
                memberMatches(item, filters.member)
        }

    fun groupByDate(items: List<HistoryItem>): List<Pair<String, List<HistoryItem>>> {
        val sorted = sortNewestFirst(items)
        val groups = linkedMapOf<String, MutableList<HistoryItem>>()
        for (item in sorted) {
            groups.getOrPut(item.date) { mutableListOf() }.add(item)
        }
        return groups.entries.map { it.key to it.value.toList() }
    }

    fun mergeAndFilter(
        transactions: List<TransactionEntity>,
        transfers: List<TransferEntity>,
        contributions: List<ContributionEntity>,
        goals: List<GoalEntity>,
        filters: Filters,
    ): List<Pair<String, List<HistoryItem>>> =
        groupByDate(filter(merge(transactions, transfers, contributions, goals), filters))

    private fun accountMatches(
        item: HistoryItem,
        accountId: String?,
    ): Boolean {
        if (accountId.isNullOrEmpty()) return true
        return item.accountId == accountId || item.secondaryAccountId == accountId
    }

    private fun categoryMatches(
        item: HistoryItem,
        category: String?,
    ): Boolean {
        if (category.isNullOrEmpty()) return true
        val tx = item as? HistoryItem.Tx ?: return false
        return tx.entity.category.equals(category, ignoreCase = true)
    }

    private fun memberMatches(
        item: HistoryItem,
        member: String?,
    ): Boolean {
        if (member.isNullOrEmpty()) return true
        return item.member.equals(member, ignoreCase = true)
    }
}
