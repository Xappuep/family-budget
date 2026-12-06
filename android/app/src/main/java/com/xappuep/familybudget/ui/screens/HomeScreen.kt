package com.xappuep.familybudget.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.domain.finance.SummaryResult
import com.xappuep.familybudget.ui.finance.CompactCard
import com.xappuep.familybudget.ui.finance.DatePickerField
import com.xappuep.familybudget.ui.finance.FinanceUiFormat
import com.xappuep.familybudget.ui.finance.FinanceUiState
import com.xappuep.familybudget.ui.finance.KeyValueRow
import com.xappuep.familybudget.ui.finance.MoneyText
import com.xappuep.familybudget.ui.finance.PeriodChips
import com.xappuep.familybudget.ui.finance.SectionTitle
import com.xappuep.familybudget.ui.finance.SoftNameText
import com.xappuep.familybudget.ui.finance.SynthDataBanner
import com.xappuep.familybudget.ui.theme.FinanceColors

@Composable
fun HomeScreen(
    state: FinanceUiState,
    onPeriodChange: (String) -> Unit,
    onCustomFrom: (String) -> Unit,
    onCustomTo: (String) -> Unit,
    onOpenAccounts: () -> Unit,
    onCreateAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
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

        state.unavailableRu?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
            return
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionTitle("Период")
            PeriodChips(selected = state.period, onSelect = onPeriodChange, compact = true)
        }
        if (state.period == "custom") {
            DatePickerField("С даты", state.customFrom, onCustomFrom)
            DatePickerField("По дату", state.customTo, onCustomTo)
            state.periodErrorRu?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }

        val summary = state.summary ?: SummaryResult(0, 0, 0, 0, 0, 0)
        val accountsEmpty = state.snapshot?.accounts.isNullOrEmpty()

        CompactCard {
            Text(
                "Баланс периода",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                FinanceUiFormat.money(summary.balance),
                style = MaterialTheme.typography.headlineMedium,
                color =
                    when {
                        summary.balance > 0 -> FinanceColors.Income
                        summary.balance < 0 -> FinanceColors.Expense
                        else -> FinanceColors.moneyHighContrast()
                    },
            )
            Spacer(Modifier.height(8.dp))
            KeyValueRow(
                "Доходы",
                FinanceUiFormat.money(summary.income),
                FinanceColors.Income,
            )
            Spacer(Modifier.height(4.dp))
            KeyValueRow(
                "Расходы",
                FinanceUiFormat.money(summary.expense),
                FinanceColors.Expense,
            )
            Spacer(Modifier.height(4.dp))
            KeyValueRow(
                "Накопления во вкладах",
                FinanceUiFormat.money(summary.savings),
                FinanceColors.Savings,
            )
            Spacer(Modifier.height(8.dp))
            val accountsTotal = state.accountBalances.sumOf { it.balanceMinor }
            KeyValueRow(
                "Текущий остаток по счетам",
                FinanceUiFormat.money(accountsTotal),
                if (accountsTotal < 0) FinanceColors.Expense else androidx.compose.ui.graphics.Color.Unspecified,
            )
        }

        if (accountsEmpty) {
            CompactCard {
                Text("Пока нет счетов", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Создайте счёт, чтобы учитывать операции и остатки.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onCreateAccount) { Text("Создать счёт") }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle("Счета")
                TextButton(onClick = onOpenAccounts) { Text("Все") }
            }
            state.accountBalances.take(4).forEach { row ->
                CompactCard(modifier = Modifier.clickable(onClick = onOpenAccounts)) {
                    KeyValueRow(
                        row.account.name,
                        FinanceUiFormat.money(row.balanceMinor),
                        if (row.balanceMinor < 0) FinanceColors.Expense else androidx.compose.ui.graphics.Color.Unspecified,
                    )
                }
            }
        }

        val credits = state.goals.filter { it.goal.type == "credit" }
        if (credits.isNotEmpty()) {
            SectionTitle("Кредиты")
            credits.take(3).forEach { row ->
                CompactCard {
                    SoftNameText(
                        row.goal.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                    )
                    KeyValueRow(
                        "Остаток долга",
                        FinanceUiFormat.money(
                            // remaining ≈ target − current progress payments; use schedule via target - paid when available
                            (row.targetMinor - row.currentMinor).coerceAtLeast(0L),
                        ),
                        FinanceColors.Expense,
                    )
                }
            }
        }

        SectionTitle("Последние операции")
        if (state.recentTransactions.isEmpty()) {
            Text(
                "Операций пока нет.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            state.recentTransactions.forEach { tx ->
                CompactCard {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        SoftNameText(
                            "${FinanceUiFormat.typeLabelRu(tx.type)} · ${tx.category.ifBlank { "Без категории" }}",
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 2,
                        )
                        MoneyText(tx.amountMinor, income = tx.type == "income")
                    }
                    Text(
                        FinanceUiFormat.formatDateOrToday(tx.date),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
