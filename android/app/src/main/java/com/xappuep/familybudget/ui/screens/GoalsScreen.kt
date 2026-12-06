package com.xappuep.familybudget.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.ui.finance.AccountPickerRow
import com.xappuep.familybudget.ui.finance.CompactCard
import com.xappuep.familybudget.ui.finance.DatePickerField
import com.xappuep.familybudget.ui.finance.EmptyFinanceState
import com.xappuep.familybudget.ui.finance.FinanceUiFormat
import com.xappuep.familybudget.ui.finance.FinanceUiState
import com.xappuep.familybudget.ui.finance.FinanceViewModel
import com.xappuep.familybudget.ui.finance.FormEditorSheet
import com.xappuep.familybudget.ui.finance.GoalProgressRow
import com.xappuep.familybudget.ui.finance.KeyValueRow
import com.xappuep.familybudget.ui.finance.LabeledField
import com.xappuep.familybudget.ui.finance.SectionTitle
import com.xappuep.familybudget.ui.finance.SoftNameText
import com.xappuep.familybudget.ui.finance.SynthDataBanner
import com.xappuep.familybudget.ui.theme.FinanceColors

@Composable
fun GoalsScreen(
    state: FinanceUiState,
    viewModel: FinanceViewModel,
    modifier: Modifier = Modifier,
) {
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<GoalEntity?>(null) }
    var detail by remember { mutableStateOf<GoalProgressRow?>(null) }
    var contribGoalId by remember { mutableStateOf<String?>(null) }
    var editingContrib by remember { mutableStateOf<ContributionEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<GoalEntity?>(null) }

    val deposits = state.goals.filter { it.goal.type == "deposit" }
    val credits = state.goals.filter { it.goal.type == "credit" }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SynthDataBanner(state.mode)

        Button(
            onClick = {
                editing = null
                showEditor = true
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Добавить цель") }

        if (state.goals.isEmpty()) {
            EmptyFinanceState(
                title = "Целей пока нет",
                body = "Создайте вклад или кредит. Показатели считаются финансовым ядром.",
            )
        }

        if (deposits.isNotEmpty()) {
            SectionTitle("Вклады")
            deposits.forEach { row ->
                key(row.goal.id) {
                    DepositCard(
                        row = row,
                        deposit = viewModel.depositPreview(row.goal),
                        onOpen = { detail = row },
                        onTopUp = { contribGoalId = row.goal.id },
                        onEdit = {
                            editing = row.goal
                            showEditor = true
                        },
                        onDelete = { pendingDelete = row.goal },
                    )
                }
            }
        }

        if (credits.isNotEmpty()) {
            SectionTitle("Кредиты")
            credits.forEach { row ->
                key(row.goal.id) {
                    CreditCard(
                        row = row,
                        schedule = viewModel.creditSchedulePreview(row.goal),
                        onOpen = { detail = row },
                        onPay = { contribGoalId = row.goal.id },
                        onEdit = {
                            editing = row.goal
                            showEditor = true
                        },
                        onDelete = { pendingDelete = row.goal },
                    )
                }
            }
        }
    }

    detail?.let { row ->
        GoalDetailDialog(
            row = row,
            viewModel = viewModel,
            contributions =
                state.snapshot?.contributions?.filter { it.goalId == row.goal.id }.orEmpty(),
            onDismiss = { detail = null },
            onTopUpOrPay = {
                contribGoalId = row.goal.id
            },
            onEditGoal = {
                editing = row.goal
                showEditor = true
                detail = null
            },
            onDeleteGoal = {
                pendingDelete = row.goal
                detail = null
            },
            onEditContribution = { c ->
                editingContrib = c
                contribGoalId = row.goal.id
            },
            onDeleteContribution = { viewModel.deleteContribution(it) },
        )
    }

    if (showEditor) {
        GoalEditorDialog(
            initial = editing,
            onDismiss = { showEditor = false },
            onSave = { type, name, target, initial, rate, opened, balanceAsOf, cap, deadline, comment ->
                viewModel.saveGoal(
                    id = editing?.id,
                    type = type,
                    name = name,
                    targetRaw = target,
                    initialRaw = initial,
                    annualRateRaw = rate,
                    openedAt = opened,
                    balanceAsOf = balanceAsOf,
                    capitalization = cap,
                    deadline = deadline,
                    comment = comment,
                    onDone = { showEditor = false },
                )
            },
        )
    }

    contribGoalId?.let { goalId ->
        val goal = state.goals.find { it.goal.id == goalId }?.goal
        ContributionDialog(
            accounts = state.snapshot?.accounts?.map { it.id to it.name }.orEmpty(),
            initial = editingContrib,
            title =
                if (goal?.type == "credit") {
                    if (editingContrib == null) "Внести платёж" else "Изменить платёж"
                } else {
                    if (editingContrib == null) "Пополнить" else "Изменить взнос"
                },
            onDismiss = {
                contribGoalId = null
                editingContrib = null
            },
            onSave = { accountId, amount, date, source, comment ->
                viewModel.saveContribution(
                    id = editingContrib?.id,
                    goalId = goalId,
                    accountId = accountId,
                    amountRaw = amount,
                    date = date,
                    source = source,
                    comment = comment,
                    onDone = {
                        contribGoalId = null
                        editingContrib = null
                    },
                )
            },
        )
    }

    pendingDelete?.let { goal ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить цель?") },
            text = { Text(goal.name) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteGoal(goal.id)
                        pendingDelete = null
                    },
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun DepositCard(
    row: GoalProgressRow,
    deposit: com.xappuep.familybudget.domain.finance.DepositResult,
    onOpen: () -> Unit,
    onTopUp: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    CompactCard(modifier = Modifier.clickable(onClick = onOpen)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            SoftNameText(
                row.goal.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
            )
            GoalOverflowMenu(
                expanded = menu,
                onExpand = { menu = true },
                onDismiss = { menu = false },
                onEdit = {
                    menu = false
                    onEdit()
                },
                onDelete = {
                    menu = false
                    onDelete()
                },
            )
        }
        KeyValueRow("Текущая сумма", FinanceUiFormat.money(deposit.total), FinanceColors.Savings)
        if (row.goal.targetMinor > 0) {
            KeyValueRow("Целевая сумма", FinanceUiFormat.money(row.goal.targetMinor))
        }
        KeyValueRow("Начальная сумма", FinanceUiFormat.money(row.goal.initialAmountMinor))
        Button(
            onClick = onTopUp,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .heightIn(min = 48.dp),
        ) { Text("Пополнить") }
    }
}

@Composable
private fun CreditCard(
    row: GoalProgressRow,
    schedule: com.xappuep.familybudget.domain.finance.CreditScheduleResult,
    onOpen: () -> Unit,
    onPay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    CompactCard(modifier = Modifier.clickable(onClick = onOpen)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            SoftNameText(
                row.goal.name,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
            )
            GoalOverflowMenu(
                expanded = menu,
                onExpand = { menu = true },
                onDismiss = { menu = false },
                onEdit = {
                    menu = false
                    onEdit()
                },
                onDelete = {
                    menu = false
                    onDelete()
                },
            )
        }
        KeyValueRow("Сумма кредита", FinanceUiFormat.money(row.goal.targetMinor))
        KeyValueRow("Остаток долга", FinanceUiFormat.money(schedule.initialBalance), FinanceColors.Expense)
        if (row.goal.deadline.isNotBlank()) {
            KeyValueRow("Срок", FinanceUiFormat.formatDateShort(row.goal.deadline))
        }
        Button(
            onClick = onPay,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .heightIn(min = 48.dp),
        ) { Text("Внести платёж") }
    }
}

@Composable
private fun GoalOverflowMenu(
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    androidx.compose.foundation.layout.Box {
        IconButton(onClick = onExpand) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Меню")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            DropdownMenuItem(text = { Text("Изменить") }, onClick = onEdit)
            DropdownMenuItem(text = { Text("Удалить") }, onClick = onDelete)
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun GoalDetailDialog(
    row: GoalProgressRow,
    viewModel: FinanceViewModel,
    contributions: List<ContributionEntity>,
    onDismiss: () -> Unit,
    onTopUpOrPay: () -> Unit,
    onEditGoal: () -> Unit,
    onDeleteGoal: () -> Unit,
    onEditContribution: (ContributionEntity) -> Unit,
    onDeleteContribution: (String) -> Unit,
) {
    var showHistory by remember { mutableStateOf(false) }
    val goal = row.goal
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FinanceColors.cardBg(),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 72.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SoftNameText(
                "${row.typeLabel}: ${goal.name}",
                style = MaterialTheme.typography.titleMedium,
                maxLines = 3,
            )
            if (goal.type == "deposit") {
                val dep = viewModel.depositPreview(goal)
                KeyValueRow("Текущая сумма", FinanceUiFormat.money(dep.total), FinanceColors.Savings)
                KeyValueRow("Начальная сумма", FinanceUiFormat.money(goal.initialAmountMinor))
                if (goal.targetMinor > 0) {
                    KeyValueRow("Целевая сумма", FinanceUiFormat.money(goal.targetMinor))
                }
                KeyValueRow("Ставка", "${goal.annualRate.toString().replace('.', ',')} % годовых")
                KeyValueRow("Начисленные проценты", FinanceUiFormat.money(dep.interest), FinanceColors.Savings)
                KeyValueRow("Открыт", FinanceUiFormat.formatDateShort(goal.openedAt))
                if (goal.balanceAsOf.isNotBlank()) {
                    KeyValueRow("Остаток на дату", FinanceUiFormat.formatDateShort(goal.balanceAsOf))
                }
                if (goal.deadline.isNotBlank()) {
                    KeyValueRow("Срок", FinanceUiFormat.formatDateShort(goal.deadline))
                }
                KeyValueRow("Капитализация", FinanceUiFormat.capitalizationRu(goal.capitalization))
            } else {
                val schedule = viewModel.creditSchedulePreview(goal)
                KeyValueRow("Сумма кредита", FinanceUiFormat.money(goal.targetMinor))
                KeyValueRow("Остаток долга", FinanceUiFormat.money(schedule.initialBalance), FinanceColors.Expense)
                KeyValueRow("Ставка", "${goal.annualRate.toString().replace('.', ',')} % годовых")
                if (goal.deadline.isNotBlank()) {
                    KeyValueRow("Срок", FinanceUiFormat.formatDateShort(goal.deadline))
                }
                KeyValueRow("Платёж в месяц", FinanceUiFormat.money(schedule.monthlyPayment))
                KeyValueRow("Всего процентов (график)", FinanceUiFormat.money(schedule.totalInterest))
                if (schedule.rows.isNotEmpty()) {
                    Text("График платежей", style = MaterialTheme.typography.labelLarge)
                    schedule.rows.forEach { r ->
                        Text(
                            "${r.number}. ${FinanceUiFormat.formatDateShort(r.date)} — ${FinanceUiFormat.money(r.payment)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onTopUpOrPay,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(if (goal.type == "credit") "Внести платёж" else "Пополнить")
            }
            TextButton(onClick = { showHistory = !showHistory }) {
                Text(
                    if (showHistory) {
                        "Скрыть историю взносов"
                    } else {
                        "История взносов / платежей (${contributions.size})"
                    },
                )
            }
            if (showHistory) {
                if (contributions.isEmpty()) {
                    Text("Записей нет.", style = MaterialTheme.typography.bodySmall)
                } else {
                    contributions.sortedByDescending { it.date }.forEach { c ->
                        CompactCard {
                            Text(
                                "${FinanceUiFormat.formatDateShort(c.date)} · ${FinanceUiFormat.money(c.amountMinor)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Row {
                                TextButton(onClick = { onEditContribution(c) }) { Text("Изменить") }
                                TextButton(onClick = { onDeleteContribution(c.id) }) { Text("Удалить") }
                            }
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onDeleteGoal) { Text("Удалить") }
                TextButton(onClick = onEditGoal) { Text("Изменить") }
                TextButton(onClick = onDismiss) { Text("Закрыть") }
            }
        }
    }
}

@Composable
private fun GoalEditorDialog(
    initial: GoalEntity?,
    onDismiss: () -> Unit,
    onSave: (
        type: String,
        name: String,
        target: String,
        initialAmount: String,
        rate: String,
        opened: String,
        balanceAsOf: String,
        capitalization: String,
        deadline: String,
        comment: String,
    ) -> Unit,
) {
    var type by remember { mutableStateOf(initial?.type ?: "deposit") }
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var target by remember { mutableStateOf(initial?.let { formatMinor(it.targetMinor) }.orEmpty()) }
    var initialAmount by remember {
        mutableStateOf(initial?.let { formatMinor(it.initialAmountMinor) }.orEmpty())
    }
    var rate by remember {
        mutableStateOf(initial?.annualRate?.toString()?.replace('.', ',') ?: "0")
    }
    var opened by remember {
        mutableStateOf(initial?.openedAt ?: FinanceUiFormat.todayIso())
    }
    var balanceAsOf by remember {
        mutableStateOf(initial?.balanceAsOf ?: FinanceUiFormat.todayIso())
    }
    var cap by remember { mutableStateOf(initial?.capitalization ?: "monthly") }
    var deadline by remember { mutableStateOf(initial?.deadline.orEmpty()) }
    var comment by remember { mutableStateOf(initial?.comment.orEmpty()) }
    val dirty =
        name.isNotBlank() ||
            target.isNotBlank() ||
            initialAmount.isNotBlank() ||
            comment.isNotBlank() ||
            initial != null

    FormEditorSheet(
        title = if (initial == null) "Новая цель" else "Цель",
        onDismissRequest = onDismiss,
        isDraftDirty = dirty,
        onSave = {
            onSave(
                type,
                name,
                target,
                initialAmount,
                rate,
                opened,
                balanceAsOf,
                cap,
                deadline,
                comment,
            )
        },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = type == "deposit",
                onClick = { type = "deposit" },
                label = { Text("Вклад") },
            )
            FilterChip(
                selected = type == "credit",
                onClick = { type = "credit" },
                label = { Text("Кредит") },
            )
        }
        LabeledField("Название", name, { name = it })
        LabeledField(
            if (type == "credit") "Сумма кредита" else "Целевая сумма",
            target,
            { target = it },
        )
        LabeledField(
            if (type == "credit") "Уже выплачено (тело)" else "Начальная сумма",
            initialAmount,
            { initialAmount = it },
        )
        LabeledField("Ставка % годовых", rate, { rate = it })
        DatePickerField("Открыт", opened, { opened = it })
        if (type == "deposit") {
            DatePickerField("Остаток на дату", balanceAsOf, { balanceAsOf = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = cap == "monthly",
                    onClick = { cap = "monthly" },
                    label = { Text("Капит. ежемес.") },
                )
                FilterChip(
                    selected = cap == "none",
                    onClick = { cap = "none" },
                    label = { Text("Без капит.") },
                )
            }
        }
        DatePickerField("Срок", deadline.ifBlank { FinanceUiFormat.todayIso() }, {
            deadline = it
        })
        LabeledField("Комментарий", comment, { comment = it })
    }
}

@Composable
internal fun ContributionDialog(
    accounts: List<Pair<String, String>>,
    initial: ContributionEntity?,
    title: String,
    onDismiss: () -> Unit,
    onSave: (accountId: String, amount: String, date: String, source: String, comment: String) -> Unit,
) {
    var accountId by remember {
        mutableStateOf(initial?.accountId ?: accounts.firstOrNull()?.first.orEmpty())
    }
    var amount by remember {
        mutableStateOf(initial?.let { formatMinor(it.amountMinor) }.orEmpty())
    }
    var date by remember { mutableStateOf(initial?.date ?: FinanceUiFormat.todayIso()) }
    var source by remember { mutableStateOf(initial?.source.orEmpty()) }
    var comment by remember { mutableStateOf(initial?.comment.orEmpty()) }
    val dirty =
        amount.isNotBlank() || source.isNotBlank() || comment.isNotBlank() || initial != null

    FormEditorSheet(
        title = title,
        onDismissRequest = onDismiss,
        isDraftDirty = dirty,
        saveEnabled = accountId.isNotBlank(),
        onSave = { onSave(accountId, amount, date, source, comment) },
    ) {
        AccountPickerRow(accounts, accountId, { accountId = it })
        LabeledField("Сумма", amount, { amount = it })
        DatePickerField("Дата", date, { date = it })
        LabeledField("Источник", source, { source = it })
        LabeledField("Комментарий", comment, { comment = it })
    }
}

private fun formatMinor(minor: Long): String {
    val abs = kotlin.math.abs(minor)
    return "%d,%02d".format(abs / 100L, (abs % 100L).toInt())
}
