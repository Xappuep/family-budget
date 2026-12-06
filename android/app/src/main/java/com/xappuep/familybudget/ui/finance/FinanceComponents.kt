package com.xappuep.familybudget.ui.finance

import android.app.DatePickerDialog
import android.view.ContextThemeWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.R
import com.xappuep.familybudget.data.finance.FinanceWorkspace
import com.xappuep.familybudget.ui.theme.FinanceColors
import java.time.LocalDate

@Composable
fun CompactCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = FinanceColors.cardBg(),
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            content()
        }
    }
}

@Composable
fun SynthDataBanner(
    mode: FinanceWorkspace.Mode,
    modifier: Modifier = Modifier,
) {
    if (mode != FinanceWorkspace.Mode.DEBUG_SYNTH) return
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(FinanceColors.SynthBg)
                .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = "Тестовые данные",
            style = MaterialTheme.typography.labelLarge,
            color = FinanceColors.SynthFg,
        )
    }
}

@Composable
fun SoftNameText(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    maxLines: Int = 2,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
        softWrap = true,
        overflow = TextOverflow.Ellipsis,
        maxLines = maxLines,
    )
}

@Composable
fun MoneyText(
    minor: Long,
    income: Boolean? = null,
    modifier: Modifier = Modifier,
) {
    val color =
        when (income) {
            true -> FinanceColors.Income
            false -> FinanceColors.Expense
            null -> FinanceColors.moneyHighContrast()
        }
    val text =
        when (income) {
            true -> FinanceUiFormat.moneySigned(minor, income = true)
            false -> FinanceUiFormat.moneySigned(minor, income = false)
            null -> FinanceUiFormat.money(minor)
        }
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = color,
        modifier = modifier,
    )
}

@Composable
fun PeriodChips(
    selected: String,
    onSelect: (String) -> Unit,
    compact: Boolean = false,
) {
    val options =
        listOf(
            "month" to "Месяц",
            "year" to "Год",
            "all" to "Всё",
            "custom" to "Период",
        )
    if (compact) {
        var expanded by remember { mutableStateOf(false) }
        Box {
            TextButton(
                onClick = { expanded = true },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(FinanceUiFormat.periodLabelRu(selected))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (id, label) ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            onSelect(id)
                            expanded = false
                        },
                    )
                }
            }
        }
    } else {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(options) { (id, label) ->
                FilterChip(
                    selected = selected == id,
                    onClick = { onSelect(id) },
                    label = { Text(label) },
                )
            }
        }
    }
}

@Composable
fun DatePickerField(
    label: String,
    isoDate: String,
    onIsoDate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val display =
        if (isoDate.isBlank()) {
            "Выберите дату"
        } else {
            FinanceUiFormat.formatDateShort(isoDate)
        }
    val appDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pickerTheme =
        if (appDark) {
            R.style.Theme_FamilyBudget_DatePicker_Dark
        } else {
            R.style.Theme_FamilyBudget_DatePicker_Light
        }
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable {
                    val base =
                        try {
                            if (isoDate.isNotBlank()) LocalDate.parse(isoDate) else LocalDate.now()
                        } catch (_: Exception) {
                            LocalDate.now()
                        }
                    DatePickerDialog(
                        ContextThemeWrapper(context, pickerTheme),
                        { _, y, m, d ->
                            onIsoDate(LocalDate.of(y, m + 1, d).toString())
                        },
                        base.year,
                        base.monthValue - 1,
                        base.dayOfMonth,
                    ).show()
                },
    ) {
        OutlinedTextField(
            value = display,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth(),
            enabled = false,
            colors =
                androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    disabledTextColor = MaterialTheme.colorScheme.onSurface,
                    disabledBorderColor = MaterialTheme.colorScheme.outline,
                    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
        )
    }
}

@Composable
fun EmptyFinanceState(
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    CompactCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
    )
}

@Composable
fun AmountHeroField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text("Сумма") },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = MaterialTheme.typography.headlineMedium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

@Composable
fun CategoryChips(
    type: String,
    selected: String,
    onSelect: (String) -> Unit,
    expanded: Boolean = true,
) {
    if (!expanded) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(QuickAddCategories.forType(type)) { cat ->
            AssistChip(
                onClick = { onSelect(cat) },
                label = { SoftNameText(cat, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
            )
        }
    }
}

@Composable
fun AccountPickerRow(
    accounts: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(accounts) { (id, name) ->
            FilterChip(
                selected = selectedId == id,
                onClick = { onSelect(id) },
                label = {
                    SoftNameText(
                        name,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelMedium,
                    )
                },
            )
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
    )
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    valueColor: Color = Color.Unspecified,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        SoftNameText(
            label,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
        )
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            color =
                if (valueColor == Color.Unspecified) {
                    FinanceColors.moneyHighContrast()
                } else {
                    valueColor
                },
        )
    }
}

@Composable
fun FilterActiveChip(
    label: String,
    onClear: () -> Unit,
) {
    AssistChip(
        onClick = onClear,
        label = { Text("$label ×") },
    )
}
