package com.xappuep.familybudget.domain.finance

import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryQueryTest {
    private fun tx(
        id: String,
        date: String,
        type: String,
        amount: Long = 100,
        accountId: String = "a1",
        sourceIndex: Int = 0,
    ) = TransactionEntity(
        id = id,
        date = date,
        type = type,
        amountMinor = amount,
        accountId = accountId,
        category = "Cat",
        member = "",
        comment = "",
        createdAt = null,
        sourceIndex = sourceIndex,
    )

    private fun transfer(
        id: String,
        date: String,
        amount: Long = 50,
        sourceIndex: Int = 0,
    ) = TransferEntity(
        id = id,
        date = date,
        fromAccountId = "a1",
        toAccountId = "a2",
        amountMinor = amount,
        comment = "",
        createdAt = null,
        sourceIndex = sourceIndex,
    )

    private fun goal(
        id: String,
        type: String,
        name: String,
    ) = GoalEntity(
        id = id,
        type = type,
        name = name,
        targetMinor = 1000,
        initialAmountMinor = 100,
        deadline = "2027-01-01",
        comment = "",
        openedAt = "2026-01-01",
        balanceAsOf = "2026-01-01",
        capitalization = "monthly",
        annualRate = 5.0,
        createdAt = null,
        sourceIndex = 0,
    )

    private fun contrib(
        id: String,
        goalId: String,
        date: String,
        amount: Long = 25,
        sourceIndex: Int = 0,
    ) = ContributionEntity(
        id = id,
        goalId = goalId,
        accountId = "a1",
        date = date,
        amountMinor = amount,
        source = "",
        comment = "",
        createdAt = null,
        sourceIndex = sourceIndex,
    )

    @Test
    fun merge_includes_tx_transfer_and_contributions_once() {
        val goals =
            listOf(
                goal("g-dep", "deposit", "Вклад"),
                goal("g-cred", "credit", "Кредит"),
            )
        val merged =
            HistoryQuery.merge(
                transactions =
                    listOf(
                        tx("t1", "2026-12-01", "income", 200),
                        tx("t2", "2026-12-01", "expense", 80),
                    ),
                transfers = listOf(transfer("tr1", "2026-12-02", 40)),
                contributions =
                    listOf(
                        contrib("c1", "g-dep", "2026-12-03", 30),
                        contrib("c2", "g-cred", "2026-12-03", 20),
                    ),
                goals = goals,
            )
        assertEquals(5, merged.size)
        assertEquals(
            listOf(
                HistoryKind.DEPOSIT_CONTRIB,
                HistoryKind.CREDIT_PAYMENT,
                HistoryKind.TRANSFER,
                HistoryKind.INCOME,
                HistoryKind.EXPENSE,
            ).toSet(),
            merged.map { it.kind }.toSet(),
        )
        // No double-count: each id appears once.
        assertEquals(5, merged.map { it.id }.distinct().size)
        // Opening deposit/credit amounts are NOT history entries.
        assertFalse(merged.any { it.id.startsWith("open") })
        assertEquals("Пополнение вклада", merged.first { it.kind == HistoryKind.DEPOSIT_CONTRIB }.typeLabel)
        assertEquals("Платёж по кредиту", merged.first { it.kind == HistoryKind.CREDIT_PAYMENT }.typeLabel)
    }

    @Test
    fun filter_by_kind_and_account() {
        val goals = listOf(goal("g1", "deposit", "Dep"))
        val merged =
            HistoryQuery.merge(
                transactions = listOf(tx("t1", "2026-11-05", "expense", accountId = "a1")),
                transfers = listOf(transfer("tr1", "2026-11-06")),
                contributions = listOf(contrib("c1", "g1", "2026-11-07")),
                goals = goals,
            )
        val onlyTransfers =
            HistoryQuery.filter(merged, HistoryQuery.Filters(kind = HistoryKind.TRANSFER))
        assertEquals(listOf("tr1"), onlyTransfers.map { it.id })

        val byAccount =
            HistoryQuery.filter(merged, HistoryQuery.Filters(accountId = "a2"))
        assertEquals(listOf("tr1"), byAccount.map { it.id })
    }

    @Test
    fun group_newest_first_no_summary_double_count_surface() {
        val groups =
            HistoryQuery.mergeAndFilter(
                transactions = listOf(tx("t1", "2026-10-01", "income")),
                transfers = listOf(transfer("tr1", "2026-12-01")),
                contributions = listOf(contrib("c1", "g1", "2026-11-15")),
                goals = listOf(goal("g1", "deposit", "Dep")),
                filters = HistoryQuery.Filters(),
            )
        assertEquals(listOf("2026-12-01", "2026-11-15", "2026-10-01"), groups.map { it.first })
        // Contributions appear only as HistoryItem.Contribution — not duplicated as tx.
        val all = groups.flatMap { it.second }
        assertEquals(1, all.count { it is HistoryItem.Contribution })
        assertEquals(1, all.count { it is HistoryItem.Tx })
        assertEquals(1, all.count { it is HistoryItem.Transfer })
        assertTrue(all.none { it.kind == HistoryKind.INCOME && it.id == "c1" })
    }
}
