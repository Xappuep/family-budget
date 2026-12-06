package com.xappuep.familybudget.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.xappuep.familybudget.data.finance.TransferEntity
import com.xappuep.familybudget.ui.finance.AccountPickerRow
import com.xappuep.familybudget.ui.finance.CompactCard
import com.xappuep.familybudget.ui.finance.DatePickerField
import com.xappuep.familybudget.ui.finance.EmptyFinanceState
import com.xappuep.familybudget.ui.finance.FinanceUiFormat
import com.xappuep.familybudget.ui.finance.FinanceUiState
import com.xappuep.familybudget.ui.finance.FinanceViewModel
import com.xappuep.familybudget.ui.finance.FormEditorSheet
import com.xappuep.familybudget.ui.finance.LabeledField
import com.xappuep.familybudget.ui.finance.SectionTitle
import com.xappuep.familybudget.ui.finance.SoftNameText
import com.xappuep.familybudget.ui.finance.SynthDataBanner

@Composable
fun TransfersScreen(
    state: FinanceUiState,
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val balances = state.accountBalances
    val transfers = state.snapshot?.transfers.orEmpty()
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TransferEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<TransferEntity?>(null) }

    fun nameOf(id: String) = balances.find { it.account.id == id }?.account?.name ?: "—"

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
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
            }
            SectionTitle("Переводы")
        }

        Button(
            onClick = {
                editing = null
                showEditor = true
            },
            modifier = Modifier.heightIn(min = 48.dp),
            enabled = balances.size >= 2,
        ) { Text("Новый перевод") }

        if (balances.size < 2) {
            Text(
                "Для перевода нужны минимум два счёта.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (transfers.isEmpty()) {
            EmptyFinanceState(
                title = "Переводов нет",
                body = "Переводы между счетами не смешиваются с доходами и расходами.",
            )
        } else {
            transfers.sortedByDescending { it.date }.forEach { tr ->
                var menu by remember { mutableStateOf(false) }
                CompactCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            SoftNameText(
                                "${nameOf(tr.fromAccountId)} → ${nameOf(tr.toAccountId)}",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 2,
                            )
                            Text(
                                "${FinanceUiFormat.formatDateShort(tr.date)} · ${FinanceUiFormat.money(tr.amountMinor)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (tr.comment.isNotBlank()) {
                                SoftNameText(
                                    tr.comment,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                        }
                        androidx.compose.foundation.layout.Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Меню")
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Изменить") },
                                    onClick = {
                                        menu = false
                                        editing = tr
                                        showEditor = true
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Удалить") },
                                    onClick = {
                                        menu = false
                                        pendingDelete = tr
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        TransferEditorDialog(
            accounts = balances.map { it.account.id to it.account.name },
            initial = editing,
            onDismiss = { showEditor = false },
            onSave = { from, to, amount, date, comment ->
                if (from == to) {
                    // ViewModel also guards; keep sheet open via not calling onDone on error toast path.
                }
                viewModel.saveTransfer(
                    id = editing?.id,
                    amountRaw = amount,
                    date = date,
                    fromAccountId = from,
                    toAccountId = to,
                    comment = comment,
                    onDone = { showEditor = false },
                )
            },
        )
    }

    pendingDelete?.let { tr ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить перевод?") },
            text = { Text(FinanceUiFormat.money(tr.amountMinor)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTransfer(tr.id)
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
internal fun TransferEditorDialog(
    accounts: List<Pair<String, String>>,
    initial: TransferEntity? = null,
    onDismiss: () -> Unit,
    onSave: (from: String, to: String, amount: String, date: String, comment: String) -> Unit,
) {
    var from by remember {
        mutableStateOf(initial?.fromAccountId ?: accounts.getOrNull(0)?.first.orEmpty())
    }
    var to by remember {
        mutableStateOf(
            initial?.toAccountId
                ?: accounts.getOrNull(1)?.first
                ?: accounts.firstOrNull()?.first.orEmpty(),
        )
    }
    var amount by remember {
        mutableStateOf(
            initial?.let {
                val abs = kotlin.math.abs(it.amountMinor)
                "%d,%02d".format(abs / 100L, (abs % 100L).toInt())
            }.orEmpty(),
        )
    }
    var date by remember { mutableStateOf(initial?.date ?: FinanceUiFormat.todayIso()) }
    var comment by remember { mutableStateOf(initial?.comment.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val dirty =
        amount.isNotBlank() || comment.isNotBlank() || initial != null

    FormEditorSheet(
        title = if (initial == null) "Перевод" else "Изменить перевод",
        onDismissRequest = onDismiss,
        isDraftDirty = dirty,
        saveEnabled = accounts.size >= 2,
        onSave = {
            if (from == to) {
                error = "Счета перевода должны различаться."
                return@FormEditorSheet
            }
            onSave(from, to, amount, date, comment)
        },
    ) {
        SectionTitle("Со счёта")
        AccountPickerRow(accounts, from, { from = it })
        SectionTitle("На счёт")
        AccountPickerRow(accounts, to, { to = it })
        LabeledField("Сумма", amount, { amount = it })
        DatePickerField("Дата", date, { date = it })
        LabeledField("Комментарий", comment, { comment = it })
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}
