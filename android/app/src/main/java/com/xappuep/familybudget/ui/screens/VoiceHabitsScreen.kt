package com.xappuep.familybudget.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.data.voice.VoiceHabitEntity
import com.xappuep.familybudget.ui.finance.CompactCard
import com.xappuep.familybudget.ui.finance.FinanceViewModel
import com.xappuep.familybudget.ui.finance.FormEditorSheet
import com.xappuep.familybudget.ui.finance.LabeledField
import com.xappuep.familybudget.ui.finance.SectionTitle
import com.xappuep.familybudget.ui.finance.SynthDataBanner
import com.xappuep.familybudget.ui.finance.FinanceUiState

@Composable
fun VoiceHabitsScreen(
    state: FinanceUiState,
    viewModel: FinanceViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var habits by remember { mutableStateOf<List<VoiceHabitEntity>>(emptyList()) }
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<VoiceHabitEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<VoiceHabitEntity?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var reloadTick by remember { mutableStateOf(0) }

    LaunchedEffect(state.mode, reloadTick) {
        habits = viewModel.loadVoiceHabits()
    }

    val filtered =
        remember(habits, query) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) {
                habits
            } else {
                habits.filter {
                    it.phrase.lowercase().contains(q) ||
                        it.category.lowercase().contains(q) ||
                        it.normalizedPhrase.contains(q)
                }
            }
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
            }
            SectionTitle("Голосовые привычки")
        }
        SynthDataBanner(state.mode)
        Text(
            "Сохранено: ${habits.size}",
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            "Словарь влияет только на подсказку категории. Финансовые операции не удаляются.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Text(if (expanded) "Свернуть список" else "Показать список")
        }
        if (expanded) {
            LabeledField("Поиск", query, { query = it })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showCreate = true }) { Text("Добавить") }
                TextButton(onClick = { confirmClear = true }, enabled = habits.isNotEmpty()) {
                    Text("Очистить словарь")
                }
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(filtered, key = { it.id }) { habit ->
                    CompactCard {
                        Text(habit.phrase, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "→ ${habit.category}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row {
                            TextButton(onClick = { editing = habit }) { Text("Изменить") }
                            TextButton(onClick = { pendingDelete = habit }) { Text("Удалить") }
                        }
                    }
                }
            }
        }
    }

    if (showCreate || editing != null) {
        val initial = editing
        var phrase by remember(initial?.id) { mutableStateOf(initial?.phrase.orEmpty()) }
        var category by remember(initial?.id) { mutableStateOf(initial?.category.orEmpty()) }
        FormEditorSheet(
            title = if (initial == null) "Новая привычка" else "Привычка",
            onDismissRequest = {
                showCreate = false
                editing = null
            },
            isDraftDirty = phrase.isNotBlank() || category.isNotBlank(),
            onSave = {
                viewModel.upsertVoiceHabit(phrase, category) {
                    showCreate = false
                    editing = null
                    reloadTick++
                }
            },
        ) {
            LabeledField("Фраза", phrase, { phrase = it })
            LabeledField("Категория", category, { category = it })
        }
    }

    pendingDelete?.let { habit ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Удалить привычку?") },
            text = { Text("«${habit.phrase}» → ${habit.category}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteVoiceHabit(habit.id) {
                            pendingDelete = null
                            reloadTick++
                        }
                    },
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Отмена") }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистить словарь?") },
            text = {
                Text(
                    "Будут удалены все голосовые привычки. Финансовые операции и счета не изменятся.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearVoiceHabits {
                            confirmClear = false
                            reloadTick++
                        }
                    },
                ) { Text("Очистить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Отмена") }
            },
        )
    }
}
