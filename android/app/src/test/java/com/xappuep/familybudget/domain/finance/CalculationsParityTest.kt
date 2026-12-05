package com.xappuep.familybudget.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Golden parity vs `tests/calculations.test.js` — fixed asOf strings, Long kopecks.
 */
class CalculationsParityTest {
    private fun deposit(overrides: GoalCalcInput.() -> GoalCalcInput = { this }): GoalCalcInput {
        val openedAt = "2025-01-01"
        val base =
            GoalCalcInput(
                id = "deposit-1",
                type = "deposit",
                initialAmount = 10_000_000L,
                annualRate = 10.0,
                openedAt = openedAt,
                balanceAsOf = openedAt,
                capitalization = "none",
            )
        return GoalNormalizer.normalize(base.overrides(), today = "2099-01-01")
    }

    private fun credit(overrides: GoalCalcInput.() -> GoalCalcInput = { this }): GoalCalcInput {
        val base =
            GoalCalcInput(
                id = "credit-1",
                type = "credit",
                target = 100_000_000L,
                initialAmount = 0L,
                annualRate = 12.0,
                openedAt = "2025-01-01",
                deadline = "2026-01-01",
            )
        return GoalNormalizer.normalize(base.overrides(), today = "2099-01-01")
    }

    @Test
    fun deposit_oneFullOrdinaryYear_yieldsAnnualRate() {
        val result = DepositCalculator.calculate(deposit(), emptyList(), "2026-01-01")
        assertEquals(DepositResult(10_000_000L, 1_000_000L, 11_000_000L), result)
    }

    @Test
    fun deposit_leapYear_uses366Days() {
        val result =
            DepositCalculator.calculate(
                deposit {
                    copy(openedAt = "2024-01-01", balanceAsOf = "2024-01-01")
                },
                emptyList(),
                "2025-01-01",
            )
        assertEquals(1_000_000L, result.interest)
    }

    @Test
    fun deposit_midYearContribution_earnsFromEffectiveDate() {
        val contributions =
            listOf(
                ContributionRef(
                    goalId = "deposit-1",
                    amount = 10_000_000L,
                    date = "2025-07-02",
                ),
            )
        val result = DepositCalculator.calculate(deposit(), contributions, "2026-01-01")
        assertEquals(20_000_000L, result.principal)
        assertEquals(1_501_370L, result.interest)
        assertEquals(21_501_370L, result.total)
    }

    @Test
    fun deposit_preSnapshotContribution_notDoubleCounted() {
        val contributions =
            listOf(
                ContributionRef(
                    goalId = "deposit-1",
                    amount = 10_000_000L,
                    date = "2024-12-01",
                ),
            )
        val result = DepositCalculator.calculate(deposit(), contributions, "2026-01-01")
        assertEquals(10_000_000L, result.principal)
        assertEquals(1_000_000L, result.interest)
    }

    @Test
    fun deposit_monthlyCapitalization_increasesYield() {
        val simple = DepositCalculator.calculate(deposit(), emptyList(), "2026-01-01")
        val capitalized =
            DepositCalculator.calculate(
                deposit { copy(capitalization = "monthly") },
                emptyList(),
                "2026-01-01",
            )
        assertEquals(1_000_000L, simple.interest)
        assertEquals(1_047_127L, capitalized.interest)
        assertTrue(capitalized.interest > simple.interest)
    }

    @Test
    fun deposit_zeroRate_and_beforeOpening_safe() {
        assertEquals(
            DepositResult(10_000_000L, 0L, 10_000_000L),
            DepositCalculator.calculate(
                deposit { copy(annualRate = 0.0) },
                emptyList(),
                "2026-01-01",
            ),
        )
        assertEquals(
            DepositResult(0L, 0L, 0L),
            DepositCalculator.calculate(deposit(), emptyList(), "2024-12-31"),
        )
    }

    @Test
    fun deposit_annualRate_notAppliedAsFullMonthly() {
        val result =
            DepositCalculator.calculate(
                deposit { copy(annualRate = 12.0, capitalization = "none") },
                emptyList(),
                "2025-02-01",
            )
        assertEquals(101_918L, result.interest)
        assertTrue(result.interest < 120_000L)
    }

    @Test
    fun deposit_interestStopsAtDeadline() {
        val goal = deposit { copy(deadline = "2026-01-01", capitalization = "none") }
        assertEquals(
            DepositResult(10_000_000L, 1_000_000L, 11_000_000L),
            DepositCalculator.calculate(goal, emptyList(), "2030-01-01"),
        )
    }

    @Test
    fun deposit_balanceAsOf_noRetroactiveInterest() {
        val contributions =
            listOf(
                ContributionRef(
                    goalId = "deposit-1",
                    amount = 50_000_000L,
                    date = "2025-01-01",
                ),
            )
        val goal =
            deposit {
                copy(
                    initialAmount = 180_796_598L,
                    annualRate = 12.45,
                    openedAt = "2023-11-03",
                    balanceAsOf = "2026-07-19",
                    deadline = "2026-11-03",
                    capitalization = "monthly",
                )
            }
        assertEquals(
            DepositResult(180_796_598L, 0L, 180_796_598L),
            DepositCalculator.calculate(goal, contributions, "2026-07-19"),
        )
        assertEquals(
            DepositResult(180_796_598L, 6_688_024L, 187_484_622L),
            DepositCalculator.calculate(goal, contributions, "2026-11-03"),
        )
    }

    @Test
    fun credit_annuitySchedule_repaysPrincipalExactly() {
        val schedule = CreditSchedule.calculate(credit(), emptyList(), "2025-01-15")
        assertEquals(12, schedule.rows.size)
        assertEquals("2025-02-01", schedule.rows[0].date)
        assertEquals("2026-01-01", schedule.rows.last().date)
        assertEquals(1_000_000L, schedule.rows[0].interest)
        assertEquals(100_000_000L, schedule.rows.sumOf { it.principal })
        assertEquals(0L, schedule.rows.last().balance)
        assertEquals(schedule.initialBalance + schedule.totalInterest, schedule.totalPayment)
    }

    @Test
    fun credit_paymentDates_preserveIssueDayAtMonthEnds() {
        val schedule =
            CreditSchedule.calculate(
                credit {
                    copy(openedAt = "2025-01-31", deadline = "2025-05-31")
                },
                emptyList(),
                "2025-02-01",
            )
        assertEquals(
            listOf("2025-02-28", "2025-03-31", "2025-04-30", "2025-05-31"),
            schedule.rows.map { it.date },
        )
    }

    @Test
    fun credit_zeroRate_noInterest() {
        val schedule =
            CreditSchedule.calculate(
                credit { copy(annualRate = 0.0) },
                emptyList(),
                "2025-01-15",
            )
        assertEquals(0L, schedule.totalInterest)
        assertEquals(100_000_000L, schedule.rows.sumOf { it.payment })
        assertEquals(0L, schedule.rows.last().balance)
    }

    @Test
    fun credit_repayments_reduceScheduledPrincipal() {
        val contributions =
            listOf(
                ContributionRef(
                    goalId = "credit-1",
                    amount = 25_000_000L,
                    date = "2025-01-10",
                ),
            )
        val schedule =
            CreditSchedule.calculate(
                credit { copy(initialAmount = 10_000_000L) },
                contributions,
                "2025-01-15",
            )
        assertEquals(65_000_000L, schedule.initialBalance)
        assertEquals(65_000_000L, schedule.rows.sumOf { it.principal })
        assertEquals(0L, schedule.rows.last().balance)
    }

    @Test
    fun credit_overpayment_emptyForecast() {
        val contributions =
            listOf(
                ContributionRef(
                    goalId = "credit-1",
                    amount = 150_000_000L,
                    date = "2025-01-10",
                ),
            )
        val schedule = CreditSchedule.calculate(credit(), contributions, "2025-01-15")
        assertEquals(0L, schedule.initialBalance)
        assertEquals(0L, schedule.totalInterest)
        assertEquals(emptyList<CreditRow>(), schedule.rows)
    }

    @Test
    fun credit_expiredDeadline_noForecast() {
        val schedule =
            CreditSchedule.calculate(
                credit { copy(deadline = "2025-01-01") },
                emptyList(),
                "2025-01-15",
            )
        assertEquals(emptyList<CreditRow>(), schedule.rows)
        assertEquals(0L, schedule.monthlyPayment)
    }

    @Test
    fun accountBalance_combinesOperationsTransfersAndGoalPayments() {
        val account = AccountCalcInput(id = "account-1", openingBalance = 100_000L)
        val transactions =
            listOf(
                TransactionRef(accountId = "account-1", type = "income", amount = 50_000L),
                TransactionRef(accountId = "account-1", type = "expense", amount = 20_000L),
            )
        val transfers =
            listOf(
                TransferRef(fromAccountId = "account-1", toAccountId = "account-2", amount = 10_000L),
                TransferRef(fromAccountId = "account-2", toAccountId = "account-1", amount = 5_000L),
            )
        val contributions =
            listOf(ContributionRef(accountId = "account-1", amount = 15_000L))
        assertEquals(
            110_000L,
            AccountBalance.balance(account, transactions, transfers, contributions),
        )
    }

    @Test
    fun summary_periodIncludesOnlyTransactionsInsideBoundaries() {
        val transactions =
            listOf(
                TransactionRef(date = "2025-01-01", type = "income", amount = 100_000L),
                TransactionRef(date = "2025-01-31", type = "expense", amount = 30_000L),
                TransactionRef(date = "2025-02-01", type = "income", amount = 999_000L),
            )
        val summary =
            SummaryCalculator.calculate(
                transactions = transactions,
                goals = emptyList(),
                contributions = emptyList(),
                dateRange = DateRange(from = "2025-01-01", to = "2025-01-31"),
                asOf = "2025-01-31",
            )
        assertEquals(100_000L, summary.income)
        assertEquals(30_000L, summary.expense)
        assertEquals(70_000L, summary.balance)
        assertEquals(1, summary.incomeCount)
        assertEquals(1, summary.expenseCount)
    }

    @Test
    fun goalPayment_isAccountMovement_andEditRefunds() {
        val account = AccountCalcInput(id = "account-1", openingBalance = 100_000L)
        val contributions =
            mutableListOf(
                ContributionRef(
                    id = "payment-1",
                    goalId = "deposit-1",
                    accountId = "account-1",
                    amount = 40_000L,
                    date = "2025-01-01",
                ),
            )
        assertEquals(
            60_000L,
            AccountBalance.balance(account, emptyList(), emptyList(), contributions),
        )
        assertEquals(
            100_000L,
            AccountBalance.availableForContribution(
                account,
                emptyList(),
                emptyList(),
                contributions,
                contributionId = "payment-1",
            ),
        )

        contributions[0] = contributions[0].copy(amount = 70_000L)
        assertEquals(
            30_000L,
            AccountBalance.balance(account, emptyList(), emptyList(), contributions),
        )
        assertEquals(
            100_000L,
            AccountBalance.balance(account, emptyList(), emptyList(), emptyList()),
        )
    }

    @Test
    fun money_jsRound_matchesMathRoundHalfUp() {
        assertEquals(2L, Money.jsRound(1.5))
        assertEquals(1L, Money.jsRound(1.4))
        assertEquals(-1L, Money.jsRound(-1.5))
        assertEquals(0L, Money.coerceNonNegative(-5L))
        assertEquals(0.0, Money.coerceNonNegative(Double.NaN), 0.0)
    }

    @Test
    fun financeDates_parseAndAddMonths() {
        val d = FinanceDates.parseUtcDate("2026-07-19")
        assertEquals("2026-07-19", FinanceDates.toIsoDate(d!!))
        val feb = FinanceDates.addUtcMonths(FinanceDates.parseUtcDate("2025-01-31")!!, 1, 31)
        assertEquals("2025-02-28", FinanceDates.toIsoDate(feb))
    }
}
