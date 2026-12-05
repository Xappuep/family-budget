package com.xappuep.familybudget.domain.finance

import com.xappuep.familybudget.data.finance.AccountEntity
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity
import com.xappuep.familybudget.data.importdata.JsonNode
import com.xappuep.familybudget.data.importdata.PwaFinanceValidator
import com.xappuep.familybudget.data.importdata.PwaStrictJson
import com.xappuep.familybudget.data.importdata.ValidatedPwaFinance
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Stage 10.3 — zero-diff Kotlin vs docs/android/golden/js-expected-103.json.
 */
class GoldenJsParityTest {
    private data class FixtureSpec(
        val key: String,
        val fileName: String,
    )

    private val fixtures =
        listOf(
            FixtureSpec("A", "SYNTH_budget_basic_v2_for_103.json"),
            FixtureSpec("B", "SYNTH_extended_v2_for_1029.json"),
            FixtureSpec("C", "SYNTH_calc_edge_v2_for_103.json"),
        )

    private val asOfDates = listOf("2026-11-01", "2026-12-05", "2027-01-01")

    @Test
    fun allFixtures_matchJsGolden_zeroDiff() {
        val expectedRoot = PwaStrictJson.parseText(readRepoFile("docs/android/golden/js-expected-103.json"))
        val resultsObj = (expectedRoot as JsonNode.Obj).map["results"] as JsonNode.Obj

        var comparisons = 0
        for (spec in fixtures) {
            val validated =
                PwaFinanceValidator.validate(
                    PwaStrictJson.parseText(readRepoFile("docs/android/synth-fixtures/${spec.fileName}")),
                )
            val fixtureResults = resultsObj.map[spec.key] as JsonNode.Obj
            for (asOf in asOfDates) {
                val slice = fixtureResults.map[asOf] as? JsonNode.Obj
                    ?: failMsg(spec.key, asOf, "slice", "present", "missing", 0)
                comparisons += assertSlice(spec.key, asOf, validated, slice)
            }
        }
        assertEquals("expected 3 fixtures × 3 asOf slices of comparisons > 0", true, comparisons > 0)
    }

    private fun assertSlice(
        fixture: String,
        asOf: String,
        validated: ValidatedPwaFinance,
        expected: JsonNode.Obj,
    ): Int {
        var n = 0
        val accounts = validated.accounts.map { it.toCalc() }
        val transactions = validated.transactions.map { it.toRef() }
        val transfers = validated.transfers.map { it.toRef() }
        val contributions = validated.contributions.map { it.toRef() }
        val goals =
            validated.goals.map {
                GoalNormalizer.normalize(it.toCalc(), today = asOf)
            }

        // Account balances
        val balExp = expected.map["accountBalances"] as JsonNode.Obj
        for (account in accounts) {
            val actual =
                AccountBalance.balance(account, transactions, transfers, contributions)
            val exp = balExp.requireLong(account.id)
            assertLong(fixture, asOf, "getAccountBalance(${account.id})", exp, actual)
            n++
        }

        val month =
            DateRange(
                from = (expected.map["monthRange"] as JsonNode.Obj).requireString("from"),
                to = (expected.map["monthRange"] as JsonNode.Obj).requireString("to"),
            )

        val summaryAll =
            SummaryCalculator.calculate(transactions, goals, contributions, null, asOf)
        assertSummary(fixture, asOf, "calculateSummary(null)", expected.map["summaryAll"] as JsonNode.Obj, summaryAll)
        n += 6

        val summaryMonth =
            SummaryCalculator.calculate(transactions, goals, contributions, month, asOf)
        assertSummary(
            fixture,
            asOf,
            "calculateSummary(month)",
            expected.map["summaryMonth"] as JsonNode.Obj,
            summaryMonth,
        )
        n += 6

        assertCategories(
            fixture,
            asOf,
            "calculateCategoryTotals(expense)",
            expected.map["categoryExpense"] as JsonNode.Arr,
            CategoryTotals.calculate("expense", transactions, null),
        )
        n++
        assertCategories(
            fixture,
            asOf,
            "calculateCategoryTotals(income)",
            expected.map["categoryIncome"] as JsonNode.Arr,
            CategoryTotals.calculate("income", transactions, null),
        )
        n++
        assertCategories(
            fixture,
            asOf,
            "calculateCategoryTotals(expense,month)",
            expected.map["categoryExpenseMonth"] as JsonNode.Arr,
            CategoryTotals.calculate("expense", transactions, month),
        )
        n++
        assertCategories(
            fixture,
            asOf,
            "calculateCategoryTotals(income,month)",
            expected.map["categoryIncomeMonth"] as JsonNode.Arr,
            CategoryTotals.calculate("income", transactions, month),
        )
        n++

        val depositsExp = expected.map["deposits"] as JsonNode.Obj
        val creditsExp = expected.map["credits"] as JsonNode.Obj
        val schedulesExp = expected.map["creditSchedules"] as JsonNode.Obj
        val currentExp = expected.map["goalCurrentAmounts"] as JsonNode.Obj

        for (goal in goals) {
            val current = GoalProgress.currentAmount(goal, contributions, asOf)
            assertLong(fixture, asOf, "getGoalCurrentAmount(${goal.id})", currentExp.requireLong(goal.id), current)
            n++

            if (GoalType.of(goal.type) == GoalType.DEPOSIT) {
                val dep = DepositCalculator.calculate(goal, contributions, asOf)
                val exp = depositsExp.map[goal.id] as JsonNode.Obj
                assertLong(fixture, asOf, "calculateDeposit(${goal.id}).principal", exp.requireLong("principal"), dep.principal)
                assertLong(fixture, asOf, "calculateDeposit(${goal.id}).interest", exp.requireLong("interest"), dep.interest)
                assertLong(fixture, asOf, "calculateDeposit(${goal.id}).total", exp.requireLong("total"), dep.total)
                n += 3
            } else {
                val creditNode = creditsExp.map[goal.id] as JsonNode.Obj
                assertLong(
                    fixture,
                    asOf,
                    "credit.currentAmount(${goal.id})",
                    creditNode.requireLong("currentAmount"),
                    current,
                )
                n++
                val schedule = CreditSchedule.calculate(goal, contributions, asOf)
                val exp = schedulesExp.map[goal.id] as JsonNode.Obj
                assertLong(
                    fixture,
                    asOf,
                    "calculateCreditSchedule(${goal.id}).initialBalance",
                    exp.requireLong("initialBalance"),
                    schedule.initialBalance,
                )
                assertLong(
                    fixture,
                    asOf,
                    "calculateCreditSchedule(${goal.id}).monthlyPayment",
                    exp.requireLong("monthlyPayment"),
                    schedule.monthlyPayment,
                )
                assertLong(
                    fixture,
                    asOf,
                    "calculateCreditSchedule(${goal.id}).totalInterest",
                    exp.requireLong("totalInterest"),
                    schedule.totalInterest,
                )
                assertLong(
                    fixture,
                    asOf,
                    "calculateCreditSchedule(${goal.id}).totalPayment",
                    exp.requireLong("totalPayment"),
                    schedule.totalPayment,
                )
                n += 4
                val rowsExp = exp.map["rows"] as JsonNode.Arr
                if (rowsExp.items.size != schedule.rows.size) {
                    failMsg(
                        fixture,
                        asOf,
                        "calculateCreditSchedule(${goal.id}).rows.size",
                        rowsExp.items.size.toString(),
                        schedule.rows.size.toString(),
                        (schedule.rows.size - rowsExp.items.size).toLong(),
                    )
                }
                rowsExp.items.forEachIndexed { i, rowNode ->
                    val rowObj = rowNode as JsonNode.Obj
                    val row = schedule.rows[i]
                    assertEquals(
                        mismatch(
                            fixture,
                            asOf,
                            "creditRow(${goal.id})[$i].date",
                            rowObj.requireString("date"),
                            row.date,
                            0,
                        ),
                        rowObj.requireString("date"),
                        row.date,
                    )
                    assertLong(fixture, asOf, "creditRow(${goal.id})[$i].payment", rowObj.requireLong("payment"), row.payment)
                    assertLong(fixture, asOf, "creditRow(${goal.id})[$i].principal", rowObj.requireLong("principal"), row.principal)
                    assertLong(fixture, asOf, "creditRow(${goal.id})[$i].interest", rowObj.requireLong("interest"), row.interest)
                    assertLong(fixture, asOf, "creditRow(${goal.id})[$i].balance", rowObj.requireLong("balance"), row.balance)
                    n += 5
                }
            }
        }
        return n
    }

    private fun assertSummary(
        fixture: String,
        asOf: String,
        fn: String,
        exp: JsonNode.Obj,
        actual: SummaryResult,
    ) {
        assertLong(fixture, asOf, "$fn.income", exp.requireLong("income"), actual.income)
        assertLong(fixture, asOf, "$fn.expense", exp.requireLong("expense"), actual.expense)
        assertLong(fixture, asOf, "$fn.balance", exp.requireLong("balance"), actual.balance)
        assertLong(fixture, asOf, "$fn.savings", exp.requireLong("savings"), actual.savings)
        assertLong(fixture, asOf, "$fn.incomeCount", exp.requireLong("incomeCount"), actual.incomeCount.toLong())
        assertLong(fixture, asOf, "$fn.expenseCount", exp.requireLong("expenseCount"), actual.expenseCount.toLong())
    }

    private fun assertCategories(
        fixture: String,
        asOf: String,
        fn: String,
        exp: JsonNode.Arr,
        actual: List<CategoryTotal>,
    ) {
        if (exp.items.size != actual.size) {
            failMsg(fixture, asOf, "$fn.size", exp.items.size.toString(), actual.size.toString(), 0)
        }
        exp.items.forEachIndexed { i, node ->
            val obj = node as JsonNode.Obj
            val name = obj.requireString("name")
            val amount = obj.requireLong("amount")
            assertEquals(
                mismatch(fixture, asOf, "$fn[$i].name", name, actual[i].name, 0),
                name,
                actual[i].name,
            )
            assertLong(fixture, asOf, "$fn[$i].amount($name)", amount, actual[i].amount)
        }
    }

    private fun assertLong(
        fixture: String,
        asOf: String,
        fn: String,
        expected: Long,
        actual: Long,
    ) {
        if (expected != actual) {
            failMsg(fixture, asOf, fn, expected.toString(), actual.toString(), actual - expected)
        }
    }

    private fun failMsg(
        fixture: String,
        asOf: String,
        fn: String,
        expected: String,
        actual: String,
        delta: Long,
    ): Nothing {
        throw AssertionError(mismatch(fixture, asOf, fn, expected, actual, delta))
    }

    private fun mismatch(
        fixture: String,
        asOf: String,
        fn: String,
        expected: Any,
        actual: Any,
        delta: Long,
    ): String =
        "GOLDEN MISMATCH fixture=$fixture asOf=$asOf function=$fn expected=$expected actual=$actual delta=$delta"

    private fun JsonNode.Obj.requireLong(key: String): Long {
        val n =
            map[key] as? JsonNode.Num
                ?: error("missing number key=$key")
        return n.literal.toLong()
    }

    private fun JsonNode.Obj.requireString(key: String): String {
        val n =
            map[key] as? JsonNode.Str
                ?: error("missing string key=$key")
        return n.value
    }

    private fun AccountEntity.toCalc() = AccountCalcInput(id = id, openingBalance = openingBalanceMinor)

    private fun TransactionEntity.toRef() =
        TransactionRef(
            accountId = accountId,
            type = type,
            amount = amountMinor,
            date = date,
            category = category,
        )

    private fun TransferEntity.toRef() =
        TransferRef(
            fromAccountId = fromAccountId,
            toAccountId = toAccountId,
            amount = amountMinor,
        )

    private fun ContributionEntity.toRef() =
        ContributionRef(
            goalId = goalId,
            amount = amountMinor,
            date = date,
            accountId = accountId,
            id = id,
        )

    private fun GoalEntity.toCalc() =
        GoalCalcInput(
            id = id,
            type = type,
            initialAmount = initialAmountMinor,
            target = targetMinor,
            annualRate = annualRate,
            openedAt = openedAt.ifEmpty { null },
            balanceAsOf = balanceAsOf.ifEmpty { null },
            capitalization = capitalization,
            deadline = deadline.ifEmpty { null },
            createdAt = createdAt,
        )

    private fun readRepoFile(relative: String): String {
        val slash = relative.replace('\\', '/')
        val candidates =
            listOf(
                File(slash),
                File("../$slash"),
                File("../../$slash"),
                File("android/../$slash"),
            )
        candidates.firstOrNull { it.isFile }?.let { return it.readText(Charsets.UTF_8) }
        var dir: File? = File(".").absoluteFile
        repeat(10) {
            val candidate = File(dir, slash)
            if (candidate.isFile) return candidate.readText(Charsets.UTF_8)
            dir = dir?.parentFile
        }
        error("$slash not found; cwd=${File(".").absolutePath}")
    }
}
