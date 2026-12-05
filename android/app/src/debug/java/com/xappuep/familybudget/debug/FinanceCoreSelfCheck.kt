package com.xappuep.familybudget.debug

import android.content.Context
import com.xappuep.familybudget.data.finance.AccountEntity
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.FinanceRepository
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity
import com.xappuep.familybudget.data.importdata.PwaFinanceImporter
import com.xappuep.familybudget.data.importdata.PwaFinanceValidator
import com.xappuep.familybudget.data.importdata.PwaImportResult
import com.xappuep.familybudget.data.importdata.PwaStrictJson
import com.xappuep.familybudget.data.secure.DatabaseKeyManager
import com.xappuep.familybudget.data.secure.DekContainerStore
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.KeystoreAesGcmProtector
import com.xappuep.familybudget.data.secure.SecureStorageGateway
import com.xappuep.familybudget.data.secure.SecureStoragePaths
import com.xappuep.familybudget.data.secure.StorageProbeEntity
import com.xappuep.familybudget.domain.finance.AccountBalance
import com.xappuep.familybudget.domain.finance.AccountCalcInput
import com.xappuep.familybudget.domain.finance.CategoryTotals
import com.xappuep.familybudget.domain.finance.ContributionRef
import com.xappuep.familybudget.domain.finance.CreditSchedule
import com.xappuep.familybudget.domain.finance.DateRange
import com.xappuep.familybudget.domain.finance.DepositCalculator
import com.xappuep.familybudget.domain.finance.DepositResult
import com.xappuep.familybudget.domain.finance.FinanceDates
import com.xappuep.familybudget.domain.finance.GoalCalcInput
import com.xappuep.familybudget.domain.finance.GoalNormalizer
import com.xappuep.familybudget.domain.finance.GoalProgress
import com.xappuep.familybudget.domain.finance.GoalType
import com.xappuep.familybudget.domain.finance.Money
import com.xappuep.familybudget.domain.finance.SummaryCalculator
import com.xappuep.familybudget.domain.finance.TransactionRef
import com.xappuep.familybudget.domain.finance.TransferRef
import java.security.KeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Debug-only financial core matrix for stage 10.3.
 * Calc uses in-memory / synth DB only — never writes production finance for calc scenarios.
 */
class FinanceCoreSelfCheck(
    private val context: Context,
    private val productionStorage: SecureStorageGateway,
) {
    suspend fun run(): List<SecureStorageCheckResult> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<SecureStorageCheckResult>()

            suspend fun case(
                id: String,
                title: String,
                block: suspend () -> String,
            ): SecureStorageCheckResult =
                try {
                    SecureStorageCheckResult(id, title, SecureStorageCheckResult.Status.PASS, block())
                } catch (t: Throwable) {
                    SecureStorageCheckResult(
                        id,
                        title,
                        SecureStorageCheckResult.Status.FAIL,
                        (t.message ?: t::class.java.simpleName).take(500),
                    )
                }

            fun expectEq(
                expected: Long,
                actual: Long,
                label: String,
            ) {
                if (expected != actual) {
                    error("$label: expected=$expected actual=$actual delta=${actual - expected}")
                }
            }

            // --- in-memory PWA vectors ---
            results +=
                case("fc_deposit_vectors", "Вклады: векторы PWA calculations.test.js") {
                    val base =
                        GoalNormalizer.normalize(
                            GoalCalcInput(
                                id = "deposit-1",
                                type = "deposit",
                                initialAmount = 10_000_000L,
                                annualRate = 10.0,
                                openedAt = "2025-01-01",
                                balanceAsOf = "2025-01-01",
                                capitalization = "none",
                            ),
                            today = "2099-01-01",
                        )
                    val full = DepositCalculator.calculate(base, emptyList(), "2026-01-01")
                    expectEq(FinanceCoreFixtures.PwaVectors.DEPOSIT_FULL_YEAR.first, full.principal, "full.principal")
                    expectEq(FinanceCoreFixtures.PwaVectors.DEPOSIT_FULL_YEAR.second, full.interest, "full.interest")
                    expectEq(FinanceCoreFixtures.PwaVectors.DEPOSIT_FULL_YEAR.third, full.total, "full.total")

                    val leap =
                        DepositCalculator.calculate(
                            base.copy(openedAt = "2024-01-01", balanceAsOf = "2024-01-01"),
                            emptyList(),
                            "2025-01-01",
                        )
                    expectEq(FinanceCoreFixtures.PwaVectors.DEPOSIT_LEAP_INTEREST, leap.interest, "leap.interest")

                    val mid =
                        DepositCalculator.calculate(
                            base,
                            listOf(ContributionRef(goalId = "deposit-1", amount = 10_000_000L, date = "2025-07-02")),
                            "2026-01-01",
                        )
                    expectEq(FinanceCoreFixtures.PwaVectors.DEPOSIT_MID_CONTRIB_INTEREST, mid.interest, "mid.interest")

                    val monthly =
                        DepositCalculator.calculate(
                            base.copy(capitalization = "monthly"),
                            emptyList(),
                            "2026-01-01",
                        )
                    expectEq(
                        FinanceCoreFixtures.PwaVectors.DEPOSIT_MONTHLY_CAP_INTEREST,
                        monthly.interest,
                        "monthly.interest",
                    )

                    val rateMonth =
                        DepositCalculator.calculate(
                            base.copy(annualRate = 12.0, capitalization = "none"),
                            emptyList(),
                            "2025-02-01",
                        )
                    expectEq(
                        FinanceCoreFixtures.PwaVectors.DEPOSIT_MONTH_RATE_INTEREST,
                        rateMonth.interest,
                        "rateMonth.interest",
                    )
                    "5 deposit vectors OK"
                }

            results +=
                case("fc_credit_vectors", "Кредиты: график и дни конца месяца") {
                    val credit =
                        GoalNormalizer.normalize(
                            GoalCalcInput(
                                id = "credit-1",
                                type = "credit",
                                target = 100_000_000L,
                                initialAmount = 0L,
                                annualRate = 12.0,
                                openedAt = "2025-01-01",
                                deadline = "2026-01-01",
                            ),
                            today = "2099-01-01",
                        )
                    val schedule = CreditSchedule.calculate(credit, emptyList(), "2025-01-15")
                    expectEq(12L, schedule.rows.size.toLong(), "rows")
                    expectEq(FinanceCoreFixtures.PwaVectors.CREDIT_FIRST_INTEREST, schedule.rows[0].interest, "first.interest")
                    expectEq(100_000_000L, schedule.rows.sumOf { it.principal }, "sum.principal")

                    val ends =
                        CreditSchedule.calculate(
                            credit.copy(openedAt = "2025-01-31", deadline = "2025-05-31"),
                            emptyList(),
                            "2025-02-01",
                        )
                    if (ends.rows.map { it.date } != FinanceCoreFixtures.PwaVectors.CREDIT_MONTH_ENDS) {
                        error("month-ends: ${ends.rows.map { it.date }}")
                    }
                    "credit schedule + month-ends OK"
                }

            results +=
                case("fc_balances_summary", "Остатки и summary (fixture A in-memory)") {
                    val validated =
                        PwaFinanceValidator.validate(PwaStrictJson.parseText(FinanceCoreFixtures.BASIC_V2_JSON))
                    val asOf = FinanceCoreFixtures.ASOF_PRIMARY
                    val accounts = validated.accounts.map { it.toCalc() }
                    val txs = validated.transactions.map { it.toRef() }
                    val trs = validated.transfers.map { it.toRef() }
                    val contribs = validated.contributions.map { it.toRef() }
                    val goals = validated.goals.map { GoalNormalizer.normalize(it.toCalc(), asOf) }
                    for ((id, exp) in FinanceCoreFixtures.BasicExpected.balances) {
                        val acc = accounts.first { it.id == id }
                        expectEq(exp, AccountBalance.balance(acc, txs, trs, contribs), "balance($id)")
                    }
                    val summary = SummaryCalculator.calculate(txs, goals, contribs, null, asOf)
                    expectEq(FinanceCoreFixtures.BasicExpected.income, summary.income, "income")
                    expectEq(FinanceCoreFixtures.BasicExpected.expense, summary.expense, "expense")
                    "A balances+summary OK"
                }

            results +=
                case("fc_categories_dates_rounding", "Категории, даты, округление Math.round") {
                    expectEq(FinanceCoreFixtures.PwaVectors.JS_ROUND_HALF, Money.jsRound(1.5), "round(1.5)")
                    expectEq(FinanceCoreFixtures.PwaVectors.JS_ROUND_DOWN, Money.jsRound(1.4), "round(1.4)")
                    expectEq(FinanceCoreFixtures.PwaVectors.JS_ROUND_NEG, Money.jsRound(-1.5), "round(-1.5)")
                    val d = FinanceDates.parseUtcDate("2026-07-19")
                    if (FinanceDates.toIsoDate(d!!) != "2026-07-19") error("parse/toIso")
                    val feb = FinanceDates.addUtcMonths(FinanceDates.parseUtcDate("2025-01-31")!!, 1, 31)
                    if (FinanceDates.toIsoDate(feb) != "2025-02-28") error("addUtcMonths Feb")
                    val cats =
                        CategoryTotals.calculate(
                            "expense",
                            listOf(
                                TransactionRef(type = "expense", amount = 100L, date = "2026-12-01", category = "A"),
                                TransactionRef(type = "expense", amount = 50L, date = "2026-12-02", category = null),
                                TransactionRef(type = "expense", amount = 25L, date = "2026-11-01", category = "A"),
                            ),
                            DateRange(from = "2026-12-01", to = "2026-12-31"),
                        )
                    if (cats.map { it.name to it.amount } != listOf("A" to 100L, "Без категории" to 50L)) {
                        error("categories=$cats")
                    }
                    "rounding+dates+categories OK"
                }

            results +=
                case("fc_js_etalon_extended_memory", "JS-etalon fixture B in-memory @ 2026-12-05") {
                    val validated =
                        PwaFinanceValidator.validate(PwaStrictJson.parseText(FinanceCoreFixtures.EXTENDED_V2_JSON))
                    assertExtendedCalc(validated.accounts, validated.transactions, validated.transfers, validated.goals, validated.contributions)
                    "extended in-memory calc match"
                }

            results +=
                case("fc_capitalization", "Капитализация monthly vs none") {
                    val none =
                        GoalNormalizer.normalize(
                            GoalCalcInput(
                                id = "d1",
                                type = "deposit",
                                initialAmount = 10_000_000L,
                                annualRate = 10.0,
                                openedAt = "2025-01-01",
                                balanceAsOf = "2025-01-01",
                                capitalization = "none",
                            ),
                            today = "2099-01-01",
                        )
                    val simple = DepositCalculator.calculate(none, emptyList(), "2026-01-01")
                    val monthly =
                        DepositCalculator.calculate(none.copy(capitalization = "monthly"), emptyList(), "2026-01-01")
                    if (monthly.interest <= simple.interest) error("monthly should exceed none")
                    expectEq(1_000_000L, simple.interest, "none")
                    expectEq(1_047_127L, monthly.interest, "monthly")
                    "capitalization OK"
                }

            // --- production controls (read-only) ---
            results +=
                case("fc_prod_controls", "Контрольные маркеры production (read-only)") {
                    val pair =
                        productionStorage.withDatabase { db ->
                            db.storageProbeDao().getById(SecureStorageSelfCheckRunner.CONTROL_REBOOT_ID) to
                                db.storageProbeDao().getById(SecureStorageSelfCheckRunner.CONTROL_UPGRADE_ID)
                        }
                    val reboot = pair.first
                    val upgrade = pair.second
                    require(reboot != null && upgrade != null) {
                        "нет ctrl_reboot_v1 / ctrl_upgrade_v1"
                    }
                    require(reboot.marker == SecureStorageSelfCheckRunner.CONTROL_MARKER) { "reboot marker" }
                    require(upgrade.marker == SecureStorageSelfCheckRunner.CONTROL_MARKER) { "upgrade marker" }
                    require(reboot.payload.startsWith("reboot-ctrl@")) { "reboot payload" }
                    require(upgrade.payload.startsWith("upgrade-ctrl@")) { "upgrade payload" }
                    "preserved ${reboot.payload} / ${upgrade.payload}"
                }

            // --- import + calc on isolated synth DB ---
            val ns = "diag_fc_${System.currentTimeMillis()}"
            val alias = "fb_diag_fc_$ns"
            val paths = SecureStoragePaths(context, testNamespace = ns)
            val protector = KeystoreAesGcmProtector(alias = alias)
            val store = DekContainerStore(paths)
            val keys = DatabaseKeyManager(paths, protector, store)
            val provider =
                EncryptedDatabaseProvider(
                    context = context,
                    paths = paths,
                    protector = protector,
                    containerStore = store,
                    keyManager = keys,
                )

            try {
                provider.open()
                provider.withDatabase {
                    it.storageProbeDao().upsert(StorageProbeEntity("fc-probe", "KEEP", "fc", 1L))
                }
                val finance = provider.financeRepositoryOrNull()!!
                val importer = PwaFinanceImporter(finance, syntheticPaths = paths)

                results +=
                    case("fc_import_validate_extended", "Validate+import extended → synth + calc JS-etalon") {
                        finance.replaceAllFinanceAndHabits(
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            clearHabits = true,
                        )
                        val validated =
                            PwaFinanceValidator.validate(PwaStrictJson.parseText(FinanceCoreFixtures.EXTENDED_V2_JSON))
                        val importResult = importer.importText(FinanceCoreFixtures.EXTENDED_V2_JSON)
                        require(importResult is PwaImportResult.Success) {
                            (importResult as? PwaImportResult.Failure)?.messageRu ?: importResult.toString()
                        }
                        val accounts = finance.getAllAccounts()
                        val txs = finance.getAllTransactions()
                        val transfers = finance.getAllTransfers()
                        val goals = finance.getAllGoals()
                        val contribs = finance.getAllContributions()
                        require(accounts.size == validated.accounts.size) { "accounts ${accounts.size}" }
                        require(txs.size == validated.transactions.size) { "txs" }
                        require(goals.size == validated.goals.size) { "goals" }
                        assertExtendedCalc(accounts, txs, transfers, goals, contribs)
                        "import+calc extended PASS asOf=${FinanceCoreFixtures.ASOF_PRIMARY}"
                    }
            } catch (t: Throwable) {
                results +=
                    SecureStorageCheckResult(
                        "fc_import_validate_extended",
                        "Validate+import extended → synth + calc JS-etalon",
                        SecureStorageCheckResult.Status.FAIL,
                        (t.message ?: t::class.java.simpleName).take(500),
                    )
            } finally {
                runCatching { provider.close() }
                runCatching { paths.dekContainerFile.parentFile?.deleteRecursively() }
                runCatching {
                    val ks = KeyStore.getInstance(KeystoreAesGcmProtector.ANDROID_KEYSTORE)
                    ks.load(null)
                    if (ks.containsAlias(alias)) ks.deleteEntry(alias)
                }
            }

            results
        }

    private fun assertExtendedCalc(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        transfers: List<TransferEntity>,
        goals: List<GoalEntity>,
        contributions: List<ContributionEntity>,
    ) {
        val asOf = FinanceCoreFixtures.ASOF_PRIMARY
        val acc = accounts.map { it.toCalc() }
        val txs = transactions.map { it.toRef() }
        val trs = transfers.map { it.toRef() }
        val contribs = contributions.map { it.toRef() }
        val norms = goals.map { GoalNormalizer.normalize(it.toCalc(), asOf) }
        val exp = FinanceCoreFixtures.ExtendedExpected

        for ((id, expected) in exp.balances) {
            val a = acc.first { it.id == id }
            val actual = AccountBalance.balance(a, txs, trs, contribs)
            if (actual != expected) error("balance($id) expected=$expected actual=$actual")
        }

        val summary = SummaryCalculator.calculate(txs, norms, contribs, null, asOf)
        if (summary.income != exp.income) error("income ${summary.income}")
        if (summary.expense != exp.expense) error("expense ${summary.expense}")
        if (summary.balance != exp.balance) error("balance ${summary.balance}")
        if (summary.savings != exp.savings) error("savings ${summary.savings}")

        fun dep(id: String): DepositResult {
            val g = norms.first { it.id == id }
            return DepositCalculator.calculate(g, contribs, asOf)
        }
        val d1 = dep("g-ext-dep-1")
        if (d1 != DepositResult(exp.dep1.first, exp.dep1.second, exp.dep1.third)) {
            error("dep1 $d1")
        }
        val d2 = dep("g-ext-dep-2")
        if (d2 != DepositResult(exp.dep2.first, exp.dep2.second, exp.dep2.third)) {
            error("dep2 $d2")
        }

        val c1 = norms.first { it.id == "g-ext-cred-1" }
        val c2 = norms.first { it.id == "g-ext-cred-2" }
        if (GoalProgress.currentAmount(c1, contribs, asOf) != exp.cred1Current) error("cred1 current")
        if (GoalProgress.currentAmount(c2, contribs, asOf) != exp.cred2Current) error("cred2 current")
        val s1 = CreditSchedule.calculate(c1, contribs, asOf)
        val s2 = CreditSchedule.calculate(c2, contribs, asOf)
        if (s1.initialBalance != exp.cred1Initial) error("cred1 initial")
        if (s1.monthlyPayment != exp.cred1Monthly) error("cred1 monthly")
        if (s1.rows.size != exp.cred1Rows) error("cred1 rows ${s1.rows.size}")
        if (s2.initialBalance != exp.cred2Initial) error("cred2 initial")
        if (s2.rows.size != exp.cred2Rows) error("cred2 rows")
        if (GoalType.of(c1.type) != GoalType.CREDIT) error("type")
    }

    private fun AccountEntity.toCalc() = AccountCalcInput(id = id, openingBalance = openingBalanceMinor)

    private fun TransactionEntity.toRef() =
        TransactionRef(accountId = accountId, type = type, amount = amountMinor, date = date, category = category)

    private fun TransferEntity.toRef() =
        TransferRef(fromAccountId = fromAccountId, toAccountId = toAccountId, amount = amountMinor)

    private fun ContributionEntity.toRef() =
        ContributionRef(goalId = goalId, amount = amountMinor, date = date, accountId = accountId, id = id)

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
}
