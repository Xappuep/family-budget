package com.xappuep.familybudget.domain.finance

/** PWA `calculateDeposit` result — Long kopecks. */
data class DepositResult(
    val principal: Long,
    val interest: Long,
    val total: Long,
)

/** One row of PWA `calculateCreditSchedule`. */
data class CreditRow(
    val number: Int,
    val date: String,
    val payment: Long,
    val principal: Long,
    val interest: Long,
    val balance: Long,
)

/** PWA `calculateCreditSchedule` result — Long kopecks. */
data class CreditScheduleResult(
    val initialBalance: Long,
    val monthlyPayment: Long,
    val totalInterest: Long,
    val totalPayment: Long,
    val rows: List<CreditRow>,
)

/** PWA `calculateSummary` result — Long kopecks. */
data class SummaryResult(
    val income: Long,
    val expense: Long,
    val balance: Long,
    val savings: Long,
    val incomeCount: Int,
    val expenseCount: Int,
)

/** PWA `calculateCategoryTotals` entry. */
data class CategoryTotal(
    val name: String,
    val amount: Long,
)

/** Inclusive ISO date range; null bounds mean open. */
data class DateRange(
    val from: String? = null,
    val to: String? = null,
)

/** Minimal contribution fields for calc (no Room). */
data class ContributionRef(
    val goalId: String = "",
    val amount: Long = 0L,
    val date: String? = null,
    val accountId: String? = null,
    val id: String? = null,
)

/** Goal fields needed by normalize / deposit / credit / progress. */
data class GoalCalcInput(
    val id: String,
    val type: String? = null,
    val initialAmount: Long = 0L,
    val target: Long = 0L,
    val annualRate: Double = 0.0,
    val openedAt: String? = null,
    val balanceAsOf: String? = null,
    val capitalization: String? = null,
    val deadline: String? = null,
    val createdAt: String? = null,
)

/** Account fields for balance calc. */
data class AccountCalcInput(
    val id: String,
    val openingBalance: Long = 0L,
)

/** Transaction fields for balance / summary / categories. */
data class TransactionRef(
    val accountId: String? = null,
    val type: String,
    val amount: Long = 0L,
    val date: String? = null,
    val category: String? = null,
)

/** Transfer fields for account balance. */
data class TransferRef(
    val fromAccountId: String,
    val toAccountId: String,
    val amount: Long = 0L,
)
