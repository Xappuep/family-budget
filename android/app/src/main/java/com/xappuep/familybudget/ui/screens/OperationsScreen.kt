package com.xappuep.familybudget.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity
import com.xappuep.familybudget.domain.finance.HistoryItem
import com.xappuep.familybudget.domain.finance.HistoryKind
import com.xappuep.familybudget.ui.finance.AccountPickerRow
import com.xappuep.familybudget.ui.finance.CompactCard
import com.xappuep.familybudget.ui.finance.DatePickerField
import com.xappuep.familybudget.ui.finance.EmptyFinanceState
import com.xappuep.familybudget.ui.finance.FilterActiveChip
import com.xappuep.familybudget.ui.finance.FinanceUiFormat
import com.xappuep.familybudget.ui.finance.FinanceUiState
import com.xappuep.familybudget.ui.finance.FinanceViewModel
import com.xappuep.familybudget.ui.finance.FormEditorSheet
import com.xappuep.familybudget.ui.finance.LabeledField
import com.xappuep.familybudget.ui.finance.MoneyText
import com.xappuep.familybudget.ui.finance.PeriodChips
import com.xappuep.familybudget.ui.finance.SectionTitle
import com.xappuep.familybudget.ui.finance.SoftNameText
import com.xappuep.familybudget.ui.finance.SynthDataBanner
import com.xappuep.familybudget.ui.theme.FinanceColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OperationsScreen(
    state: FinanceUiState,
    viewModel: FinanceViewModel,
    onEdit: (TransactionEntity) -> Unit,
    onOpenTransfers: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var filtersExpanded by remember { mutableStateOf(false) }
    var kindFilter by remember { mutableStateOf<HistoryKind?>(null) }
    var accountFilter by remember { mutableStateOf<String?>(null) }
    var categoryFilter by remember { mutableStateOf("") }
    var memberFilter by remember { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<HistoryItem?>(null) }
    var editingTransfer by remember { mutableStateOf<TransferEntity?>(null) }
    var editingContrib by remember { mutableStateOf<ContributionEntity?>(null) }

    val groups =
        remember(
            state.snapshot,
            state.period,
            state.customFrom,
            state.customTo,
            state.periodErrorRu,
            kindFilter,
            accountFilter,
            categoryFilter,
            memberFilter,
        ) {
            if (state.periodErrorRu != null) {
                emptyList()
            } else {
                viewModel.filteredGroupedHistory(
                    kind = kindFilter,
                    accountId = accountFilter,
                    category = categoryFilter.ifBlank { null },
                    member = memberFilter.ifBlank { null },
                )
            }
        }

    val accounts = state.snapshot?.accounts.orEmpty()
    val accountName = { id: String -> accounts.find { it.id == id }?.name ?: "—" }

    val activeChips =
        buildList {
            if (state.period != "month") {
                add(
                    FinanceUiFormat.periodLabelRu(state.period) to {
                        viewModel.setPeriod("month")
                        viewModel.setCustomFrom("")
                        viewModel.setCustomTo("")
                    },
                )
            }
            kindFilter?.let { k ->
                add(historyKindLabel(k) to { kindFilter = null })
            }
            accountFilter?.let { id ->
                add(accountName(id) to { accountFilter = null })
            }
            if (categoryFilter.isNotBlank()) {
                add(categoryFilter to { categoryFilter = "" })
            }
            if (memberFilter.isNotBlank()) {
                add(memberFilter to { memberFilter = "" })
            }
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        SynthDataBanner(state.mode, modifier = Modifier.padding(bottom = 6.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionTitle("История")
            TextButton(onClick = onOpenTransfers) { Text("Переводы") }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { filtersExpanded = !filtersExpanded }) {
                Text(if (filtersExpanded) "Скрыть фильтры" else "Фильтры")
            }
            if (!filtersExpanded) {
                Text(
                    "Период: ${FinanceUiFormat.periodLabelRu(state.period)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (activeChips.isNotEmpty()) {
                TextButton(
                    onClick = {
                        kindFilter = null
                        accountFilter = null
                        categoryFilter = ""
                        memberFilter = ""
                        viewModel.setPeriod("month")
                        viewModel.setCustomFrom("")
                        viewModel.setCustomTo("")
                    },
                ) { Text("Сбросить") }
            }
        }

        if (activeChips.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                activeChips.forEach { (label, clear) ->
                    FilterActiveChip(label = label, onClear = clear)
                }
            }
            Spacer(Modifier.height(4.dp))
        }

        if (filtersExpanded) {
            CompactCard {
                Text("Период", style = MaterialTheme.typography.labelMedium)
                PeriodChips(selected = state.period, onSelect = viewModel::setPeriod)
                if (state.period == "custom") {
                    DatePickerField("С даты", state.customFrom, viewModel::setCustomFrom)
                    DatePickerField("По дату", state.customTo, viewModel::setCustomTo)
                    state.periodErrorRu?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Тип", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = kindFilter == null,
                        onClick = { kindFilter = null },
                        label = { Text("Все") },
                    )
                    listOf(
                        HistoryKind.INCOME to "Доходы",
                        HistoryKind.EXPENSE to "Расходы",
                        HistoryKind.TRANSFER to "Переводы",
                        HistoryKind.DEPOSIT_CONTRIB to "Пополнения",
                        HistoryKind.CREDIT_PAYMENT to "Платежи",
                    ).forEach { (kind, label) ->
                        FilterChip(
                            selected = kindFilter == kind,
                            onClick = {
                                kindFilter = if (kindFilter == kind) null else kind
                            },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Счёт", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = accountFilter == acc.id,
                            onClick = {
                                accountFilter = if (accountFilter == acc.id) null else acc.id
                            },
                            label = {
                                SoftNameText(acc.name, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                            },
                        )
                    }
                }
                LabeledField("Категория", categoryFilter, { categoryFilter = it })
                LabeledField("Участник", memberFilter, { memberFilter = it })
            }
            Spacer(Modifier.height(8.dp))
        }

        if (groups.isEmpty()) {
            EmptyFinanceState(
                title = "Операций нет",
                body =
                    if (state.periodErrorRu != null) {
                        state.periodErrorRu
                    } else {
                        "Измените фильтры или добавьте доход/расход, перевод или взнос."
                    },
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 12.dp),
            ) {
                groups.forEach { (date, items) ->
                    item(key = "h-$date") {
                        Text(
                            FinanceUiFormat.formatDateOrToday(date),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                        )
                    }
                    items(items, key = { "${it.kind}-${it.id}" }) { item ->
                        var menuOpen by remember { mutableStateOf(false) }
                        CompactCard(
                            modifier =
                                Modifier.clickable {
                                    when (item) {
                                        is HistoryItem.Tx -> onEdit(item.entity)
                                        is HistoryItem.Transfer -> editingTransfer = item.entity
                                        is HistoryItem.Contribution -> editingContrib = item.entity
                                    }
                                },
                        ) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    SoftNameText(
                                        historyTitle(item),
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                    )
                                    SoftNameText(
                                        historySubtitle(item, accountName),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                    )
                                    if (item.member.isNotBlank() && item is HistoryItem.Tx) {
                                        SoftNameText(
                                            item.member,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    if (item.comment.isNotBlank()) {
                                        SoftNameText(
                                            item.comment,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    when (item.kind) {
                                        HistoryKind.INCOME -> MoneyText(item.amountMinor, income = true)
                                        HistoryKind.EXPENSE,
                                        HistoryKind.DEPOSIT_CONTRIB,
                                        HistoryKind.CREDIT_PAYMENT,
                                        -> MoneyText(item.amountMinor, income = false)
                                        HistoryKind.TRANSFER ->
                                            Text(
                                                FinanceUiFormat.money(item.amountMinor),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = FinanceColors.Transfer,
                                            )
                                    }
                                    BoxWithMenu(
                                        expanded = menuOpen,
                                        onExpand = { menuOpen = true },
                                        onDismiss = { menuOpen = false },
                                        onEdit = {
                                            menuOpen = false
                                            when (item) {
                                                is HistoryItem.Tx -> onEdit(item.entity)
                                                is HistoryItem.Transfer -> editingTransfer = item.entity
                                                is HistoryItem.Contribution -> editingContrib = item.entity
                                            }
                                        },
                                        onDelete = {
                                            menuOpen = false
                                            pendingDelete = item
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить запись?") },
            text = {
                Text("${item.typeLabel} ${FinanceUiFormat.money(item.amountMinor)}")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (item) {
                            is HistoryItem.Tx -> viewModel.deleteTransaction(item.id)
                            is HistoryItem.Transfer -> viewModel.deleteTransfer(item.id)
                            is HistoryItem.Contribution -> viewModel.deleteContribution(item.id)
                        }
                        pendingDelete = null
                    },
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Отмена") }
            },
        )
    }

    editingTransfer?.let { tr ->
        TransferEditDialog(
            initial = tr,
            accounts = accounts.map { it.id to it.name },
            onDismiss = { editingTransfer = null },
            onSave = { amount, date, fromId, toId, comment ->
                viewModel.saveTransfer(
                    id = tr.id,
                    amountRaw = amount,
                    date = date,
                    fromAccountId = fromId,
                    toAccountId = toId,
                    comment = comment,
                    onDone = { editingTransfer = null },
                )
            },
        )
    }

    editingContrib?.let { c ->
        val goal = state.snapshot?.goals?.find { it.id == c.goalId }
        ContributionDialog(
            accounts = accounts.map { it.id to it.name },
            initial = c,
            title =
                if (goal?.type == "credit") {
                    "Изменить платёж"
                } else {
                    "Изменить взнос"
                },
            onDismiss = { editingContrib = null },
            onSave = { accountId, amount, date, source, comment ->
                viewModel.saveContribution(
                    id = c.id,
                    goalId = c.goalId,
                    accountId = accountId,
                    amountRaw = amount,
                    date = date,
                    source = source,
                    comment = comment,
                    onDone = { editingContrib = null },
                )
            },
        )
    }
}

private fun historyKindLabel(kind: HistoryKind): String =
    when (kind) {
        HistoryKind.INCOME -> "Доходы"
        HistoryKind.EXPENSE -> "Расходы"
        HistoryKind.TRANSFER -> "Переводы"
        HistoryKind.DEPOSIT_CONTRIB -> "Пополнения"
        HistoryKind.CREDIT_PAYMENT -> "Платежи"
    }

private fun historyTitle(item: HistoryItem): String =
    when (item) {
        is HistoryItem.Tx ->
            "${item.entity.category.ifBlank { "Без категории" }} · ${item.typeLabel}"
        is HistoryItem.Transfer -> item.typeLabel
        is HistoryItem.Contribution ->
            "${item.typeLabel}${item.goalName?.let { " · $it" }.orEmpty()}"
    }

private fun historySubtitle(
    item: HistoryItem,
    accountName: (String) -> String,
): String =
    when (item) {
        is HistoryItem.Tx -> accountName(item.entity.accountId)
        is HistoryItem.Transfer ->
            "${accountName(item.entity.fromAccountId)} → ${accountName(item.entity.toAccountId)}"
        is HistoryItem.Contribution -> accountName(item.entity.accountId)
    }

@Composable
private fun TransferEditDialog(
    initial: TransferEntity,
    accounts: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSave: (amount: String, date: String, fromId: String, toId: String, comment: String) -> Unit,
) {
    var amount by remember {
        mutableStateOf(formatMinorEditable(initial.amountMinor))
    }
    var date by remember { mutableStateOf(initial.date) }
    var fromId by remember { mutableStateOf(initial.fromAccountId) }
    var toId by remember { mutableStateOf(initial.toAccountId) }
    var comment by remember { mutableStateOf(initial.comment) }
    FormEditorSheet(
        title = "Изменить перевод",
        onDismissRequest = onDismiss,
        isDraftDirty = true,
        onSave = { onSave(amount, date, fromId, toId, comment) },
    ) {
        LabeledField("Сумма", amount, { amount = it })
        DatePickerField("Дата", date, { date = it })
        Text("Со счёта", style = MaterialTheme.typography.labelMedium)
        AccountPickerRow(accounts, fromId, { fromId = it })
        Text("На счёт", style = MaterialTheme.typography.labelMedium)
        AccountPickerRow(accounts, toId, { toId = it })
        LabeledField("Комментарий", comment, { comment = it })
    }
}

@Composable
private fun BoxWithMenu(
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

private fun formatMinorEditable(minor: Long): String {
    val abs = kotlin.math.abs(minor)
    val rub = abs / 100L
    val kop = (abs % 100L).toInt()
    return "%d,%02d".format(rub, kop)
}
