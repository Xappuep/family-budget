package com.xappuep.familybudget.ui.screens

import androidx.compose.foundation.clickable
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
import com.xappuep.familybudget.data.finance.AccountEntity
import com.xappuep.familybudget.ui.finance.AccountBalanceRow
import com.xappuep.familybudget.ui.finance.CompactCard
import com.xappuep.familybudget.ui.finance.EmptyFinanceState
import com.xappuep.familybudget.ui.finance.FinanceUiFormat
import com.xappuep.familybudget.ui.finance.FinanceUiState
import com.xappuep.familybudget.ui.finance.FinanceViewModel
import com.xappuep.familybudget.ui.finance.FormEditorSheet
import com.xappuep.familybudget.ui.finance.KeyValueRow
import com.xappuep.familybudget.ui.finance.LabeledField
import com.xappuep.familybudget.ui.finance.SectionTitle
import com.xappuep.familybudget.ui.finance.SoftNameText
import com.xappuep.familybudget.ui.finance.SynthDataBanner

@Composable
fun AccountsScreen(
    state: FinanceUiState,
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AccountEntity?>(null) }
    var detail by remember { mutableStateOf<AccountBalanceRow?>(null) }
    var pendingDelete by remember { mutableStateOf<AccountEntity?>(null) }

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
            SectionTitle("Счета")
        }

        Button(
            onClick = {
                editing = null
                showEditor = true
            },
            modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Добавить счёт") }

        if (state.accountBalances.isEmpty()) {
            EmptyFinanceState(
                title = "Счетов нет",
                body = "Создайте счёт для учёта операций и остатков.",
                actionLabel = "Создать счёт",
                onAction = {
                    editing = null
                    showEditor = true
                },
            )
        }

        state.accountBalances.forEach { row ->
            var menu by remember { mutableStateOf(false) }
            CompactCard(modifier = Modifier.clickable { detail = row }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        SoftNameText(
                            row.account.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                        )
                        KeyValueRow(
                            "Текущий остаток",
                            FinanceUiFormat.money(row.balanceMinor),
                            if (row.balanceMinor < 0) {
                                com.xappuep.familybudget.ui.theme.FinanceColors.Expense
                            } else {
                                androidx.compose.ui.graphics.Color.Unspecified
                            },
                        )
                        if (row.account.openingBalanceMinor != 0L) {
                            KeyValueRow(
                                "Начальный остаток",
                                FinanceUiFormat.money(row.account.openingBalanceMinor),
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
                                    editing = row.account
                                    showEditor = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Удалить") },
                                onClick = {
                                    menu = false
                                    pendingDelete = row.account
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    detail?.let { row ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = {
                SoftNameText(row.account.name, style = MaterialTheme.typography.titleMedium, maxLines = 3)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyValueRow(
                        "Текущий остаток",
                        FinanceUiFormat.money(row.balanceMinor),
                        if (row.balanceMinor < 0) {
                            com.xappuep.familybudget.ui.theme.FinanceColors.Expense
                        } else {
                            androidx.compose.ui.graphics.Color.Unspecified
                        },
                    )
                    KeyValueRow(
                        "Начальный остаток",
                        FinanceUiFormat.money(row.account.openingBalanceMinor),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editing = row.account
                        showEditor = true
                        detail = null
                    },
                ) { Text("Изменить") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            pendingDelete = row.account
                            detail = null
                        },
                    ) { Text("Удалить") }
                    TextButton(onClick = { detail = null }) { Text("Закрыть") }
                }
            },
        )
    }

    if (showEditor) {
        AccountEditorSheet(
            initial = editing,
            onDismiss = { showEditor = false },
            onSave = { name, opening ->
                viewModel.saveAccount(
                    id = editing?.id,
                    name = name,
                    openingRaw = opening,
                    onDone = { showEditor = false },
                )
            },
        )
    }

    pendingDelete?.let { acc ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить счёт?") },
            text = {
                Text(
                    "Нельзя удалить единственный счёт или счёт со связанными операциями/переводами/взносами.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteAccount(acc.id)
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
internal fun AccountEditorSheet(
    initial: AccountEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, opening: String) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var opening by remember {
        mutableStateOf(
            initial?.let {
                val m = it.openingBalanceMinor
                val sign = if (m < 0) "-" else ""
                val abs = kotlin.math.abs(m)
                "$sign%d,%02d".format(abs / 100L, (abs % 100L).toInt())
            }.orEmpty(),
        )
    }
    val dirty = name.isNotBlank() || opening.isNotBlank() || initial != null
    FormEditorSheet(
        title = if (initial == null) "Новый счёт" else "Счёт",
        onDismissRequest = onDismiss,
        isDraftDirty = dirty,
        onSave = { onSave(name, opening) },
    ) {
        LabeledField("Название", name, { name = it })
        LabeledField("Начальный остаток", opening, { opening = it })
    }
}
