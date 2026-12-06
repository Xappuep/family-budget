package com.xappuep.familybudget.ui.finance

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xappuep.familybudget.FamilyBudgetApp
import com.xappuep.familybudget.data.finance.AccountEntity
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.FinanceSnapshot
import com.xappuep.familybudget.data.finance.FinanceWorkspace
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity
import com.xappuep.familybudget.data.finance.toCalcInput
import com.xappuep.familybudget.data.finance.toRef
import com.xappuep.familybudget.data.license.FinancialWriteDeniedException
import com.xappuep.familybudget.domain.finance.AccountBalance
import com.xappuep.familybudget.domain.finance.CreditSchedule
import com.xappuep.familybudget.domain.finance.DateRange
import com.xappuep.familybudget.domain.finance.DepositCalculator
import com.xappuep.familybudget.domain.finance.DepositResult
import com.xappuep.familybudget.domain.finance.GoalProgress
import com.xappuep.familybudget.domain.finance.HistoryItem
import com.xappuep.familybudget.domain.finance.HistoryKind
import com.xappuep.familybudget.domain.finance.HistoryQuery
import com.xappuep.familybudget.domain.finance.MoneyAmountParse
import com.xappuep.familybudget.domain.finance.SummaryCalculator
import com.xappuep.familybudget.domain.finance.SummaryResult
import com.xappuep.familybudget.domain.finance.TransactionQuery
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountBalanceRow(
    val account: AccountEntity,
    val balanceMinor: Long,
)

data class GoalProgressRow(
    val goal: GoalEntity,
    val currentMinor: Long,
    val targetMinor: Long,
    val typeLabel: String,
)

data class FinanceUiState(
    val loading: Boolean = true,
    val unavailableRu: String? = null,
    val snapshot: FinanceSnapshot? = null,
    val period: String = "month",
    val customFrom: String = "",
    val customTo: String = "",
    val periodErrorRu: String? = null,
    val summary: SummaryResult? = null,
    val accountBalances: List<AccountBalanceRow> = emptyList(),
    val goals: List<GoalProgressRow> = emptyList(),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val toastRu: String? = null,
    val mode: FinanceWorkspace.Mode = FinanceWorkspace.Mode.PRODUCTION,
)

class FinanceViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val app = application as FamilyBudgetApp
    private val workspace = app.financeWorkspace

    private var periodValue = "month"
    private var customFromValue = ""
    private var customToValue = ""
    private var snapshotCache: FinanceSnapshot? = null

    private var savingGuard = false

    private val _state = MutableStateFlow(FinanceUiState())
    val state: StateFlow<FinanceUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            workspace.revision.collect { refresh() }
        }
        refresh()
    }

    fun clearToast() {
        _state.update { it.copy(toastRu = null) }
    }

    fun setPeriod(value: String) {
        periodValue = value
        emitFromCache()
    }

    fun setCustomFrom(value: String) {
        customFromValue = value
        emitFromCache()
    }

    fun setCustomTo(value: String) {
        customToValue = value
        emitFromCache()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            try {
                val snap = workspace.snapshot()
                snapshotCache = snap
                if (snap == null) {
                    _state.value =
                        FinanceUiState(
                            loading = false,
                            unavailableRu = "Защищённое хранилище недоступно.",
                            period = periodValue,
                            customFrom = customFromValue,
                            customTo = customToValue,
                            mode = workspace.mode.value,
                        )
                } else {
                    emitFromCache(loading = false)
                }
            } catch (t: Throwable) {
                _state.value =
                    FinanceUiState(
                        loading = false,
                        unavailableRu = t.message ?: "Ошибка загрузки данных.",
                        period = periodValue,
                        customFrom = customFromValue,
                        customTo = customToValue,
                        mode = workspace.mode.value,
                    )
            }
        }
    }

    private fun emitFromCache(loading: Boolean = false) {
        val snap = snapshotCache
        _state.value =
            buildUi(
                snap = snap,
                periodValue = periodValue,
                from = customFromValue,
                to = customToValue,
                toastValue = _state.value.toastRu,
                loadingValue = loading,
                unavailableValue = if (snap == null) "Защищённое хранилище недоступно." else null,
                modeValue = workspace.mode.value,
            )
    }

    private fun showToast(message: String) {
        _state.update { it.copy(toastRu = message) }
    }

    fun withSaveGuard(block: suspend () -> Unit) {
        if (savingGuard) {
            showToast("Подождите, сохранение уже выполняется.")
            return
        }
        viewModelScope.launch {
            savingGuard = true
            try {
                block()
            } catch (e: FinancialWriteDeniedException) {
                showToast(e.message ?: "Финансовая запись недоступна. Активируйте лицензию.")
            } finally {
                savingGuard = false
            }
        }
    }

    fun saveTransaction(
        id: String?,
        type: String,
        amountRaw: String,
        date: String,
        accountId: String,
        category: String,
        member: String,
        comment: String,
        onDone: () -> Unit,
    ) {
        withSaveGuard {
            val finance = workspace.repository() ?: run {
                showToast("Хранилище недоступно.")
                return@withSaveGuard
            }
            val amount =
                when (val parsed = MoneyAmountParse.parseToMinor(amountRaw)) {
                    is MoneyAmountParse.Result.Ok -> parsed.minor
                    is MoneyAmountParse.Result.Err -> {
                        showToast(parsed.messageRu)
                        return@withSaveGuard
                    }
                }
            if (date.isBlank()) {
                showToast("Укажите дату.")
                return@withSaveGuard
            }
            if (accountId.isBlank()) {
                showToast("Выберите счёт.")
                return@withSaveGuard
            }
            val now = Instant.now().toString()
            if (id == null) {
                val sourceIndex = finance.getAllTransactions().size
                finance.insertTransaction(
                    TransactionEntity(
                        id = workspace.newId(),
                        date = date,
                        type = type,
                        amountMinor = amount,
                        accountId = accountId,
                        category = category.trim(),
                        member = member.trim(),
                        comment = comment.trim(),
                        createdAt = now,
                        sourceIndex = sourceIndex,
                    ),
                )
                showToast(if (type == "income") "Доход добавлен." else "Расход добавлен.")
            } else {
                val existing = finance.getTransaction(id) ?: run {
                    showToast("Операция не найдена.")
                    return@withSaveGuard
                }
                finance.updateTransaction(
                    existing.copy(
                        date = date,
                        type = type,
                        amountMinor = amount,
                        accountId = accountId,
                        category = category.trim(),
                        member = member.trim(),
                        comment = comment.trim(),
                    ),
                )
                showToast("Операция обновлена.")
            }
            workspace.bump()
            onDone()
        }
    }

    fun deleteTransaction(id: String) {
        withSaveGuard {
            val finance = workspace.repository() ?: return@withSaveGuard
            if (finance.deleteTransactionById(id)) {
                showToast("Операция удалена.")
                workspace.bump()
            }
        }
    }

    fun saveTransfer(
        id: String?,
        amountRaw: String,
        date: String,
        fromAccountId: String,
        toAccountId: String,
        comment: String,
        onDone: () -> Unit,
    ) {
        withSaveGuard {
            val finance = workspace.repository() ?: run {
                showToast("Хранилище недоступно.")
                return@withSaveGuard
            }
            if (fromAccountId == toAccountId) {
                showToast("Счета перевода должны различаться.")
                return@withSaveGuard
            }
            val amount =
                when (val parsed = MoneyAmountParse.parseToMinor(amountRaw)) {
                    is MoneyAmountParse.Result.Ok -> parsed.minor
                    is MoneyAmountParse.Result.Err -> {
                        showToast(parsed.messageRu)
                        return@withSaveGuard
                    }
                }
            val now = Instant.now().toString()
            if (id == null) {
                finance.insertTransfer(
                    TransferEntity(
                        id = workspace.newId(),
                        date = date,
                        fromAccountId = fromAccountId,
                        toAccountId = toAccountId,
                        amountMinor = amount,
                        comment = comment.trim(),
                        createdAt = now,
                        sourceIndex = finance.getAllTransfers().size,
                    ),
                )
                showToast("Перевод выполнен.")
            } else {
                val existing = finance.getTransfer(id) ?: run {
                    showToast("Перевод не найден.")
                    return@withSaveGuard
                }
                finance.updateTransfer(
                    existing.copy(
                        date = date,
                        fromAccountId = fromAccountId,
                        toAccountId = toAccountId,
                        amountMinor = amount,
                        comment = comment.trim(),
                    ),
                )
                showToast("Перевод обновлён.")
            }
            workspace.bump()
            onDone()
        }
    }

    fun deleteTransfer(id: String) {
        withSaveGuard {
            val finance = workspace.repository() ?: return@withSaveGuard
            if (finance.deleteTransferById(id)) {
                showToast("Перевод удалён.")
                workspace.bump()
            }
        }
    }

    fun saveAccount(
        id: String?,
        name: String,
        openingRaw: String,
        onDone: () -> Unit,
    ) {
        withSaveGuard {
            val finance = workspace.repository() ?: run {
                showToast("Хранилище недоступно.")
                return@withSaveGuard
            }
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                showToast("Введите название счёта.")
                return@withSaveGuard
            }
            val opening =
                if (openingRaw.trim().isEmpty()) {
                    0L
                } else {
                    when (val parsed = MoneyAmountParse.parseToMinor(openingRaw)) {
                        is MoneyAmountParse.Result.Ok -> parsed.minor
                        is MoneyAmountParse.Result.Err -> {
                            // Allow zero / signed opening via integer kopecks path: treat "0" ok
                            if (openingRaw.trim() == "0" || openingRaw.trim() == "0,00") {
                                0L
                            } else {
                                // opening can be negative in PWA — parse signed manually
                                val signed = parseSignedMinor(openingRaw)
                                if (signed == null) {
                                    showToast(parsed.messageRu)
                                    return@withSaveGuard
                                }
                                signed
                            }
                        }
                    }
                }
            val now = Instant.now().toString()
            if (id == null) {
                finance.insertAccount(
                    AccountEntity(
                        id = workspace.newId(),
                        name = trimmed,
                        openingBalanceMinor = opening,
                        createdAt = now,
                        sourceIndex = finance.getAllAccounts().size,
                    ),
                )
                showToast("Счёт создан.")
            } else {
                val existing = finance.getAccount(id) ?: run {
                    showToast("Счёт не найден.")
                    return@withSaveGuard
                }
                finance.updateAccount(
                    existing.copy(name = trimmed, openingBalanceMinor = opening),
                )
                showToast("Счёт обновлён.")
            }
            workspace.bump()
            onDone()
        }
    }

    fun deleteAccount(id: String) {
        withSaveGuard {
            val finance = workspace.repository() ?: return@withSaveGuard
            val err = finance.deleteAccountById(id)
            showToast(err ?: "Счёт удалён.")
            if (err == null) workspace.bump()
        }
    }

    fun saveGoal(
        id: String?,
        type: String,
        name: String,
        targetRaw: String,
        initialRaw: String,
        annualRateRaw: String,
        openedAt: String,
        balanceAsOf: String,
        capitalization: String,
        deadline: String,
        comment: String,
        onDone: () -> Unit,
    ) {
        withSaveGuard {
            val finance = workspace.repository() ?: run {
                showToast("Хранилище недоступно.")
                return@withSaveGuard
            }
            val trimmed = name.trim()
            if (trimmed.isEmpty()) {
                showToast("Введите название цели.")
                return@withSaveGuard
            }
            if (type != "deposit" && type != "credit") {
                showToast("Некорректный тип цели.")
                return@withSaveGuard
            }
            val target =
                when (val p = MoneyAmountParse.parseToMinor(targetRaw.ifBlank { "0,01" })) {
                    is MoneyAmountParse.Result.Ok -> p.minor
                    is MoneyAmountParse.Result.Err -> {
                        if (targetRaw.trim() == "0" || targetRaw.trim().isEmpty()) {
                            0L
                        } else {
                            showToast(p.messageRu)
                            return@withSaveGuard
                        }
                    }
                }
            val initial =
                when (val p = MoneyAmountParse.parseToMinor(initialRaw.ifBlank { "0,01" })) {
                    is MoneyAmountParse.Result.Ok ->
                        if (initialRaw.trim().isEmpty() || initialRaw.trim() == "0") 0L else p.minor
                    is MoneyAmountParse.Result.Err -> {
                        if (initialRaw.trim().isEmpty() || initialRaw.trim() == "0") {
                            0L
                        } else {
                            showToast(p.messageRu)
                            return@withSaveGuard
                        }
                    }
                }
            val rate = annualRateRaw.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
            val now = Instant.now().toString()
            val opened = openedAt.ifBlank { FinanceUiFormat.todayIso() }
            val balanceOf = balanceAsOf.ifBlank { opened }
            if (id == null) {
                finance.insertGoal(
                    GoalEntity(
                        id = workspace.newId(),
                        type = type,
                        name = trimmed,
                        targetMinor = target,
                        initialAmountMinor = initial,
                        deadline = deadline.trim(),
                        comment = comment.trim(),
                        openedAt = opened,
                        balanceAsOf = balanceOf,
                        capitalization = if (type == "deposit") capitalization else "none",
                        annualRate = rate.coerceAtLeast(0.0),
                        createdAt = now,
                        sourceIndex = finance.getAllGoals().size,
                    ),
                )
                showToast("Цель создана.")
            } else {
                val existing = finance.getGoal(id) ?: run {
                    showToast("Цель не найдена.")
                    return@withSaveGuard
                }
                finance.updateGoal(
                    existing.copy(
                        type = type,
                        name = trimmed,
                        targetMinor = target,
                        initialAmountMinor = initial,
                        deadline = deadline.trim(),
                        comment = comment.trim(),
                        openedAt = opened,
                        balanceAsOf = balanceOf,
                        capitalization = if (type == "deposit") capitalization else "none",
                        annualRate = rate.coerceAtLeast(0.0),
                    ),
                )
                showToast("Цель обновлена.")
            }
            workspace.bump()
            onDone()
        }
    }

    fun deleteGoal(id: String) {
        withSaveGuard {
            val finance = workspace.repository() ?: return@withSaveGuard
            val err = finance.deleteGoalById(id)
            showToast(err ?: "Цель удалена.")
            if (err == null) workspace.bump()
        }
    }

    fun saveContribution(
        id: String?,
        goalId: String,
        accountId: String,
        amountRaw: String,
        date: String,
        source: String,
        comment: String,
        onDone: () -> Unit,
    ) {
        withSaveGuard {
            val finance = workspace.repository() ?: run {
                showToast("Хранилище недоступно.")
                return@withSaveGuard
            }
            val amount =
                when (val parsed = MoneyAmountParse.parseToMinor(amountRaw)) {
                    is MoneyAmountParse.Result.Ok -> parsed.minor
                    is MoneyAmountParse.Result.Err -> {
                        showToast(parsed.messageRu)
                        return@withSaveGuard
                    }
                }
            val now = Instant.now().toString()
            if (id == null) {
                finance.insertContribution(
                    ContributionEntity(
                        id = workspace.newId(),
                        goalId = goalId,
                        accountId = accountId,
                        date = date.ifBlank { FinanceUiFormat.todayIso() },
                        amountMinor = amount,
                        source = source.trim(),
                        comment = comment.trim(),
                        createdAt = now,
                        sourceIndex = finance.getAllContributions().size,
                    ),
                )
                showToast("Взнос сохранён.")
            } else {
                val existing = finance.getContribution(id) ?: run {
                    showToast("Взнос не найден.")
                    return@withSaveGuard
                }
                finance.updateContribution(
                    existing.copy(
                        goalId = goalId,
                        accountId = accountId,
                        date = date.ifBlank { FinanceUiFormat.todayIso() },
                        amountMinor = amount,
                        source = source.trim(),
                        comment = comment.trim(),
                    ),
                )
                showToast("Взнос обновлён.")
            }
            workspace.bump()
            onDone()
        }
    }

    fun deleteContribution(id: String) {
        withSaveGuard {
            val finance = workspace.repository() ?: return@withSaveGuard
            if (finance.deleteContributionById(id)) {
                showToast("Взнос удалён.")
                workspace.bump()
            }
        }
    }

    fun clearFinanceTables() {
        withSaveGuard {
            val finance = workspace.repository() ?: run {
                showToast("Хранилище недоступно.")
                return@withSaveGuard
            }
            finance.clearFinanceTablesOnly()
            showToast("Финансовые данные очищены. Лицензия и тема сохранены.")
            workspace.bump()
        }
    }

    fun filteredGroupedTransactions(
        type: String?,
        accountId: String?,
        category: String?,
        member: String?,
    ): List<Pair<String, List<TransactionEntity>>> {
        val snap = snapshotCache ?: return emptyList()
        val range =
            TransactionQuery.periodRange(
                periodValue,
                FinanceUiFormat.todayIso(),
                customFromValue,
                customToValue,
            )
        val filtered =
            TransactionQuery.filter(
                snap.transactions,
                TransactionQuery.Filters(
                    dateRange = range,
                    type = type,
                    accountId = accountId,
                    category = category,
                    member = member,
                ),
            )
        return TransactionQuery.groupByDate(filtered)
    }

    fun filteredGroupedHistory(
        kind: HistoryKind?,
        accountId: String?,
        category: String?,
        member: String?,
    ): List<Pair<String, List<HistoryItem>>> {
        val snap = snapshotCache ?: return emptyList()
        val range =
            TransactionQuery.periodRange(
                periodValue,
                FinanceUiFormat.todayIso(),
                customFromValue,
                customToValue,
            )
        return HistoryQuery.mergeAndFilter(
            transactions = snap.transactions,
            transfers = snap.transfers,
            contributions = snap.contributions,
            goals = snap.goals,
            filters =
                HistoryQuery.Filters(
                    dateRange = range,
                    kind = kind,
                    accountId = accountId,
                    category = category,
                    member = member,
                ),
        )
    }

    fun creditSchedulePreview(goal: GoalEntity) =
        CreditSchedule.calculate(
            goal.toCalcInput(),
            snapshotCache?.contributions?.map { it.toRef() }.orEmpty(),
            FinanceUiFormat.todayIso(),
        )

    fun depositPreview(goal: GoalEntity): DepositResult =
        DepositCalculator.calculate(
            goal.toCalcInput(),
            snapshotCache?.contributions?.map { it.toRef() }.orEmpty(),
            FinanceUiFormat.todayIso(),
        )

    private fun buildUi(
        snap: FinanceSnapshot?,
        periodValue: String,
        from: String,
        to: String,
        toastValue: String?,
        loadingValue: Boolean,
        unavailableValue: String?,
        modeValue: FinanceWorkspace.Mode,
    ): FinanceUiState {
        val periodError =
            if (periodValue == "custom") {
                FinanceUiFormat.validateCustomPeriod(from, to)
            } else {
                null
            }
        if (snap == null) {
            return FinanceUiState(
                loading = loadingValue,
                unavailableRu = unavailableValue,
                toastRu = toastValue,
                mode = modeValue,
                period = periodValue,
                customFrom = from,
                customTo = to,
                periodErrorRu = periodError,
            )
        }
        val today = FinanceUiFormat.todayIso()
        val range: DateRange? =
            if (periodError != null) {
                // Invalid custom range → no period txs (zeros), savings still via asOf.
                DateRange(from = "9999-12-31", to = "0001-01-01")
            } else {
                TransactionQuery.periodRange(periodValue, today, from, to)
            }
        val txRefs = snap.transactions.map { it.toRef() }
        val transferRefs = snap.transfers.map { it.toRef() }
        val contribRefs = snap.contributions.map { it.toRef() }
        val goalInputs = snap.goals.map { it.toCalcInput() }
        val summary =
            SummaryCalculator.calculate(
                transactions = txRefs,
                goals = goalInputs,
                contributions = contribRefs,
                dateRange = range,
                asOf = today,
            )
        val balances =
            snap.accounts.map { acc ->
                AccountBalanceRow(
                    account = acc,
                    balanceMinor =
                        AccountBalance.balance(
                            acc.toCalcInput(),
                            txRefs,
                            transferRefs,
                            contribRefs,
                        ),
                )
            }
        val goalRows =
            snap.goals.map { goal ->
                GoalProgressRow(
                    goal = goal,
                    currentMinor =
                        GoalProgress.currentAmount(goal.toCalcInput(), contribRefs, today),
                    targetMinor = goal.targetMinor,
                    typeLabel = FinanceUiFormat.goalTypeLabelRu(goal.type),
                )
            }
        val recent = TransactionQuery.sortNewestFirst(snap.transactions).take(5)
        return FinanceUiState(
            loading = loadingValue,
            unavailableRu = unavailableValue,
            snapshot = snap,
            period = periodValue,
            customFrom = from,
            customTo = to,
            periodErrorRu = periodError,
            summary = summary,
            accountBalances = balances,
            goals = goalRows,
            recentTransactions = recent,
            toastRu = toastValue,
            mode = modeValue,
        )
    }

    private fun parseSignedMinor(raw: String): Long? {
        val t = raw.trim().replace('\u00A0', ' ').replace(" ", "")
        val neg = t.startsWith("-")
        val body = if (neg) t.drop(1) else t
        return when (val p = MoneyAmountParse.parseToMinor(body.ifEmpty { "0" })) {
            is MoneyAmountParse.Result.Ok -> if (neg) -p.minor else p.minor
            is MoneyAmountParse.Result.Err -> {
                if (body == "0" || body == "0,00" || body == "0.00") {
                    0L
                } else {
                    null
                }
            }
        }
    }

    suspend fun loadVoiceHabits(): List<com.xappuep.familybudget.data.voice.VoiceHabitEntity> =
        workspace.repository()?.getAllVoiceHabits().orEmpty()

    fun upsertVoiceHabit(
        phrase: String,
        category: String,
        onDone: () -> Unit = {},
    ) {
        withSaveGuard {
            val repo = workspace.repository() ?: return@withSaveGuard
            val now = Instant.now().toString()
            val saved = repo.upsertVoiceHabit(phrase, category, now)
            if (saved == null) {
                showToast("Привычка не сохранена (пустая или служебная фраза).")
            } else {
                showToast("Голосовая привычка сохранена.")
                workspace.bump()
            }
            onDone()
        }
    }

    fun deleteVoiceHabit(
        id: String,
        onDone: () -> Unit = {},
    ) {
        withSaveGuard {
            val repo = workspace.repository() ?: return@withSaveGuard
            if (!repo.deleteVoiceHabitById(id)) {
                showToast("Привычка не найдена.")
            } else {
                showToast("Привычка удалена.")
                workspace.bump()
            }
            onDone()
        }
    }

    fun clearVoiceHabits(onDone: () -> Unit = {}) {
        withSaveGuard {
            val repo = workspace.repository() ?: return@withSaveGuard
            repo.clearVoiceHabitsOnly()
            showToast("Словарь голосовых привычек очищен.")
            workspace.bump()
            onDone()
        }
    }
}
