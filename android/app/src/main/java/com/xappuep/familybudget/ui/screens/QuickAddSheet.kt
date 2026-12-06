package com.xappuep.familybudget.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.ui.finance.AccountPickerRow
import com.xappuep.familybudget.ui.finance.AmountHeroField
import com.xappuep.familybudget.ui.finance.CategoryChips
import com.xappuep.familybudget.ui.finance.DatePickerField
import com.xappuep.familybudget.ui.finance.FinanceUiFormat
import com.xappuep.familybudget.ui.finance.FinanceUiState
import com.xappuep.familybudget.ui.finance.FinanceViewModel
import com.xappuep.familybudget.ui.finance.FormEditorSheet
import com.xappuep.familybudget.ui.finance.LabeledField
import com.xappuep.familybudget.ui.finance.SectionTitle
import com.xappuep.familybudget.ui.finance.SynthDataBanner

@Composable
fun QuickAddSheet(
    state: FinanceUiState,
    viewModel: FinanceViewModel,
    editing: TransactionEntity?,
    initialType: String = "expense",
    onDismiss: () -> Unit,
    onCreateAccount: () -> Unit = {},
) {
    val accounts = state.snapshot?.accounts.orEmpty()
    var kind by remember {
        mutableStateOf(
            when {
                editing != null -> editing.type
                else -> initialType
            },
        )
    }
    var amount by remember {
        mutableStateOf(editing?.let { formatMinorEditable(it.amountMinor) }.orEmpty())
    }
    var date by remember { mutableStateOf(editing?.date ?: FinanceUiFormat.todayIso()) }
    var accountId by remember {
        mutableStateOf(
            editing?.accountId
                ?: accounts.maxByOrNull { it.createdAt.orEmpty() }?.id
                ?: accounts.firstOrNull()?.id.orEmpty(),
        )
    }
    var category by remember { mutableStateOf(editing?.category.orEmpty()) }
    var categoriesExpanded by remember { mutableStateOf(true) }
    var member by remember { mutableStateOf(editing?.member.orEmpty()) }
    var comment by remember { mutableStateOf(editing?.comment.orEmpty()) }
    var fromId by remember { mutableStateOf(accounts.getOrNull(0)?.id.orEmpty()) }
    var toId by remember {
        mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id.orEmpty())
    }
    var localError by remember { mutableStateOf<String?>(null) }
    var showCreateAccount by remember { mutableStateOf(false) }

    val newestAccountId = accounts.maxByOrNull { it.createdAt.orEmpty() }?.id
    androidx.compose.runtime.LaunchedEffect(newestAccountId, accounts.size) {
        if (accountId.isBlank() && newestAccountId != null) {
            accountId = newestAccountId
        }
        if (fromId.isBlank() && accounts.isNotEmpty()) {
            fromId = accounts[0].id
        }
        if ((toId.isBlank() || toId == fromId) && accounts.size >= 2) {
            toId = accounts.firstOrNull { it.id != fromId }?.id ?: accounts[1].id
        }
    }

    val draftDirty =
        amount.isNotBlank() ||
            category.isNotBlank() ||
            member.isNotBlank() ||
            comment.isNotBlank() ||
            editing != null

    FormEditorSheet(
        title = if (editing == null) "Быстрое добавление" else "Редактирование",
        onDismissRequest = onDismiss,
        isDraftDirty = draftDirty,
        saveLabel =
            when {
                kind == "transfer" -> "Сохранить перевод"
                editing == null -> "Сохранить"
                else -> "Обновить"
            },
        onSave = {
            localError = null
            if (kind == "transfer") {
                if (fromId.isBlank() || toId.isBlank()) {
                    localError = "Выберите оба счёта перевода."
                    return@FormEditorSheet
                }
                if (fromId == toId) {
                    localError = "Счета перевода должны различаться."
                    return@FormEditorSheet
                }
                viewModel.saveTransfer(
                    id = null,
                    amountRaw = amount,
                    date = date,
                    fromAccountId = fromId,
                    toAccountId = toId,
                    comment = comment,
                    onDone = onDismiss,
                )
            } else {
                if (accounts.isEmpty() || accountId.isBlank()) {
                    localError = "Сначала создайте и выберите счёт."
                    return@FormEditorSheet
                }
                viewModel.saveTransaction(
                    id = editing?.id,
                    type = kind,
                    amountRaw = amount,
                    date = date,
                    accountId = accountId,
                    category = category,
                    member = member,
                    comment = comment,
                    onDone = onDismiss,
                )
            }
        },
    ) {
        SynthDataBanner(state.mode)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("expense" to "Расход", "income" to "Доход", "transfer" to "Перевод").forEach { (id, label) ->
                if (editing != null && id == "transfer") return@forEach
                FilterChip(
                    selected = kind == id,
                    onClick = {
                        kind = id
                        localError = null
                    },
                    label = { Text(label) },
                )
            }
        }

        AmountHeroField(value = amount, onValueChange = { amount = it })
        DatePickerField("Дата", date, { date = it })

        if (kind == "transfer") {
            SectionTitle("Со счёта")
            AccountPickerRow(
                accounts = accounts.map { it.id to it.name },
                selectedId = fromId,
                onSelect = { fromId = it },
            )
            SectionTitle("На счёт")
            AccountPickerRow(
                accounts = accounts.map { it.id to it.name },
                selectedId = toId,
                onSelect = { toId = it },
            )
            LabeledField("Комментарий", comment, { comment = it })
            if (accounts.size < 2) {
                Text(
                    "Для перевода нужны минимум два счёта.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = { showCreateAccount = true }) { Text("Создать счёт") }
            }
        } else {
            SectionTitle("Счёт")
            if (accounts.isEmpty()) {
                Text(
                    "Нет счетов. Создайте счёт — введённые данные формы сохранятся.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = { showCreateAccount = true }) { Text("Создать счёт") }
            } else {
                AccountPickerRow(
                    accounts = accounts.map { it.id to it.name },
                    selectedId = accountId,
                    onSelect = { accountId = it },
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionTitle("Категория")
                TextButton(onClick = { categoriesExpanded = !categoriesExpanded }) {
                    Text(if (categoriesExpanded) "Свернуть" else "Список")
                }
            }
            CategoryChips(
                type = kind,
                selected = category,
                onSelect = { category = it },
                expanded = categoriesExpanded,
            )
            LabeledField("Категория (своя)", category, { category = it })
            LabeledField("Участник", member, { member = it })
            LabeledField("Комментарий", comment, { comment = it })
        }

        localError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }

    if (showCreateAccount) {
        AccountEditorSheet(
            initial = null,
            onDismiss = { showCreateAccount = false },
            onSave = { name, opening ->
                viewModel.saveAccount(
                    id = null,
                    name = name,
                    openingRaw = opening,
                    onDone = { showCreateAccount = false },
                )
            },
        )
    }
}

private fun formatMinorEditable(minor: Long): String {
    val abs = kotlin.math.abs(minor)
    val rub = abs / 100L
    val kop = (abs % 100L).toInt()
    return "%d,%02d".format(rub, kop)
}
