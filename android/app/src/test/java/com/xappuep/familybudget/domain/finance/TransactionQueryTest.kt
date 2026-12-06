package com.xappuep.familybudget.domain.finance

import com.xappuep.familybudget.data.finance.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class TransactionQueryTest {
    private fun tx(
        id: String,
        date: String,
        type: String,
        accountId: String = "a1",
        category: String = "Продукты",
        member: String = "",
        sourceIndex: Int = 0,
        createdAt: String? = null,
    ) = TransactionEntity(
        id = id,
        date = date,
        type = type,
        amountMinor = 100,
        accountId = accountId,
        category = category,
        member = member,
        comment = "",
        createdAt = createdAt,
        sourceIndex = sourceIndex,
    )

    @Test
    fun filters_by_period_type_account_category_member() {
        val all =
            listOf(
                tx("1", "2026-11-01", "expense", category = "Продукты", member = "Анна"),
                tx("2", "2026-11-02", "income", category = "Зарплата", member = "Анна"),
                tx("3", "2026-10-01", "expense", accountId = "a2", category = "Транспорт"),
            )
        val filtered =
            TransactionQuery.filter(
                all,
                TransactionQuery.Filters(
                    dateRange = DateRange("2026-11-01", "2026-11-30"),
                    type = "expense",
                    accountId = "a1",
                    category = "продукты",
                    member = "анна",
                ),
            )
        assertEquals(listOf("1"), filtered.map { it.id })
    }

    @Test
    fun groups_and_sorts_newest_first() {
        val groups =
            TransactionQuery.groupByDate(
                listOf(
                    tx("old", "2026-10-01", "expense", sourceIndex = 0),
                    tx("new", "2026-11-02", "income", sourceIndex = 1),
                    tx("mid", "2026-11-01", "expense", sourceIndex = 2),
                    tx("same", "2026-11-02", "expense", sourceIndex = 0, createdAt = "2026-11-02T01:00:00Z"),
                ),
            )
        assertEquals(listOf("2026-11-02", "2026-11-01", "2026-10-01"), groups.map { it.first })
        assertEquals("same", groups.first().second.first().id)
    }

    @Test
    fun period_range_month_year_all() {
        assertEquals(
            DateRange("2026-12-01", "2026-12-31"),
            TransactionQuery.periodRange("month", "2026-12-05"),
        )
        assertEquals(
            DateRange("2026-01-01", "2026-12-31"),
            TransactionQuery.periodRange("year", "2026-12-05"),
        )
        assertEquals(null, TransactionQuery.periodRange("all", "2026-12-05"))
    }
}
