package com.xappuep.familybudget.ui.screens

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xappuep.familybudget.R
import com.xappuep.familybudget.data.importdata.ImportDisplayFormat
import com.xappuep.familybudget.data.importdata.ImportMoneyFormat
import com.xappuep.familybudget.data.importdata.ImportPreview
import com.xappuep.familybudget.data.importdata.ImportPreviewCounts
import com.xappuep.familybudget.data.importdata.ImportTransferReport
import com.xappuep.familybudget.data.importdata.ImportWritePhase
import com.xappuep.familybudget.data.importdata.ImportWizardStep
import com.xappuep.familybudget.data.importdata.VoiceHabitsOutcome
import com.xappuep.familybudget.data.importdata.VoiceHabitsPreviewStatus
import com.xappuep.familybudget.ui.importwizard.ImportWizardViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportWizardScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImportWizardViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val picker =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            if (uri == null) {
                viewModel.onFilePicked(null, null)
                return@rememberLauncherForActivityResult
            }
            var name: String? = null
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) name = c.getString(idx)
                    }
                }
            viewModel.onFilePicked(uri, name)
        }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.import_wizard_title)) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.onLeaveWizard(onBack) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.import_wizard_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (state.step) {
                ImportWizardStep.PICK_FILE -> {
                    TestBanner()
                    if (state.testDbHasData) {
                        Text(
                            "В тестовом хранилище уже есть данные предыдущего импорта.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    Text(
                        stringResource(R.string.import_wizard_pick_hint),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = { picker.launch(arrayOf("application/json", "text/*", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.import_wizard_pick_file))
                    }
                    OutlinedButton(
                        onClick = { viewModel.onResetTestStorage() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.import_wizard_reset_test_db))
                    }
                }
                ImportWizardStep.VALIDATING, ImportWizardStep.IMPORTING -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator()
                        Text(
                            if (state.step == ImportWizardStep.VALIDATING) {
                                stringResource(R.string.import_wizard_validating)
                            } else {
                                stringResource(R.string.import_wizard_importing)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                ImportWizardStep.PREVIEW -> {
                    TestBanner()
                    state.preview?.let { PreviewBlock(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.onPickAnother() }) {
                            Text(stringResource(R.string.import_wizard_another_file))
                        }
                        OutlinedButton(onClick = { viewModel.onCancelImportFlow() }) {
                            Text(stringResource(R.string.import_wizard_cancel))
                        }
                    }
                    Button(
                        onClick = { viewModel.onProceedFromPreview() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.preview?.validationOk == true && !state.busy,
                    ) {
                        Text(stringResource(R.string.import_wizard_continue))
                    }
                }
                ImportWizardStep.CONFIRM_CLEAR_HABITS -> {
                    SectionTitle("Внимание")
                    Text(
                        text = stringResource(R.string.import_wizard_clear_habits_warn),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        "При отмене существующие финансы и голосовые привычки в тестовом хранилище сохраняются.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { viewModel.onBackFromClearHabits() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.import_wizard_cancel))
                    }
                    Button(
                        onClick = { viewModel.onConfirmClearHabits() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.import_wizard_confirm_clear_habits))
                    }
                }
                ImportWizardStep.CONFIRM_IMPORT -> {
                    state.preview?.let { ConfirmBlock(it) }
                    OutlinedButton(
                        onClick = { viewModel.onCancelImportFlow() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.import_wizard_cancel))
                    }
                    Button(
                        onClick = { viewModel.onConfirmImport() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.busy,
                    ) {
                        Text(stringResource(R.string.import_wizard_confirm_import))
                    }
                }
                ImportWizardStep.REPORT -> {
                    state.report?.let { ReportBlock(it) }
                    Button(
                        onClick = { viewModel.onPickAnother() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.import_wizard_another_file))
                    }
                    OutlinedButton(
                        onClick = { viewModel.onLeaveWizard(onBack) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.import_wizard_done))
                    }
                }
                ImportWizardStep.ERROR -> {
                    Text(
                        text = state.errorRu ?: stringResource(R.string.import_wizard_error_generic),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = { viewModel.onPickAnother() },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.import_wizard_another_file))
                    }
                }
            }
        }
    }
}

@Composable
private fun TestBanner() {
    Text(
        text = stringResource(R.string.import_wizard_test_mode),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                .padding(10.dp),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun PreviewBlock(p: ImportPreview) {
    SectionTitle(stringResource(R.string.import_wizard_preview_title))
    SoftKv("Файл", p.fileName ?: "—")
    SoftKv("Дата копии", ImportDisplayFormat.formatInstant(p.exportedAt))
    SoftKv(
        "Версия формата резервной копии",
        "${p.formatVersion} (схема данных ${p.schemaVersion})",
    )
    SoftKv("Результат проверки", if (p.validationOk) "Успешно" else "Ошибка")

    Spacer(Modifier.height(6.dp))
    SectionTitle("Количество записей")
    CountsGrid(p.counts)

    Spacer(Modifier.height(6.dp))
    SectionTitle("Денежные итоги")
    MoneyLine("Доходы", p.incomeMinor)
    MoneyLine("Расходы", p.expenseMinor)
    MoneyLine("Переводы", p.transfersMinor)
    Text(
        "Переводы между своими счетами не входят в доходы и расходы.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    Spacer(Modifier.height(6.dp))
    SoftKv(
        "Голосовые привычки",
        voiceStatusRu(p.voiceHabitsStatus, p.voiceHabitsCount),
    )
    if (p.defaultsApplied.isNotEmpty()) {
        SoftKv("Значения по умолчанию", p.defaultsApplied.joinToString())
    }
}

@Composable
private fun ConfirmBlock(p: ImportPreview) {
    SectionTitle(stringResource(R.string.import_wizard_confirm_title))
    TestBanner()
    if (p.targetHasExistingData) {
        Text(
            "Существующее содержимое тестового хранилища будет заменено данными из файла.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
    SectionTitle("Будет перенесено")
    CountsGrid(p.counts)
    SoftKv(
        "Голосовые привычки",
        voiceStatusRu(p.voiceHabitsStatus, p.voiceHabitsCount),
    )
    SoftKv("Хранилище", "тестовое (основная база не изменяется)")
}

@Composable
private fun ReportBlock(r: ImportTransferReport) {
    SectionTitle(stringResource(R.string.import_wizard_report_title))
    SoftKv(
        "Результат",
        if (r.overallSuccess) "Успешно" else "Отказ или неполный успех",
    )
    SoftKv("Время", ImportDisplayFormat.formatInstant(r.executedAtIso))
    SoftKv(
        "Версия формата резервной копии",
        when {
            r.formatVersion != null && r.schemaVersion != null ->
                "${r.formatVersion} (схема данных ${r.schemaVersion})"
            else -> "—"
        },
    )
    SoftKv("Хранилище", r.storageLabelRu)

    if (r.sourceDetail != null && r.writtenDetail != null) {
        Spacer(Modifier.height(6.dp))
        SectionTitle("Сверка количества")
        CountCompareTable(r.sourceDetail, r.writtenDetail)
    } else if (r.sourceDetail != null) {
        Spacer(Modifier.height(6.dp))
        SectionTitle("В файле")
        CountsGrid(r.sourceDetail)
    }

    if (r.incomeMinor != null) {
        Spacer(Modifier.height(6.dp))
        SectionTitle("Денежные итоги")
        MoneyLine("Доходы", r.incomeMinor)
        MoneyLine("Расходы", r.expenseMinor ?: 0L)
        MoneyLine("Переводы", r.transfersMinor ?: 0L)
    }

    Spacer(Modifier.height(6.dp))
    SectionTitle("Сверка содержимого")
    r.verification?.let { v ->
        SoftKv("Количество записей", if (v.countsMatch) "совпадает" else "не совпадает")
        SoftKv("Содержимое", if (v.contentMatch) "совпадает" else "не совпадает")
        SoftKv(
            "Порядок финансовых операций",
            if (v.financeOrderOk) "сохранён" else "нарушен",
        )
        SoftKv(
            "Порядок голосовых привычек",
            if (v.habitOrderOk) "сохранён" else "нарушен",
        )
        SoftKv("Связи между записями", if (v.linksOk) "сохранены" else "нарушены")
    } ?: SoftKv("Сверка", "не выполнялась (запись не производилась)")

    SoftKv("Подмена счетов", if (r.silentAccountFallbackUsed) "выполнялась (ошибка)" else "не выполнялась")
    SoftKv("Голосовые привычки", outcomeRu(r.voiceHabitsOutcome, r.voiceHabitsImported))
    if (r.defaultsApplied.isNotEmpty()) {
        SoftKv("Значения по умолчанию", r.defaultsApplied.joinToString())
    }

    SoftKv(
        "Состояние записи",
        when (r.writePhase) {
            ImportWritePhase.COMMITTED_OK -> "Данные успешно сохранены"
            ImportWritePhase.COMMITTED_VERIFY_FAILED ->
                "Данные записаны, но сверка не пройдена (откат не выполнялся)"
            ImportWritePhase.ROLLED_BACK -> "Изменения отменены (откат транзакции)"
            ImportWritePhase.REJECTED_BEFORE_WRITE -> "Отказ до записи — данные не изменялись"
        },
    )

    if (!r.overallSuccess || r.writePhase != ImportWritePhase.COMMITTED_OK) {
        Text(
            r.messageRu,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    } else {
        Text(
            r.messageRu,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    r.warnings.forEach {
        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CountsGrid(c: ImportPreviewCounts) {
    SoftKv("Счета", ImportDisplayFormat.formatRecordCount(c.accounts))
    SoftKv("Доходы", ImportDisplayFormat.formatRecordCount(c.income))
    SoftKv("Расходы", ImportDisplayFormat.formatRecordCount(c.expense))
    SoftKv("Переводы", ImportDisplayFormat.formatRecordCount(c.transfers))
    SoftKv("Вклады", ImportDisplayFormat.formatRecordCount(c.deposits))
    SoftKv("Кредиты", ImportDisplayFormat.formatRecordCount(c.credits))
    SoftKv("Пополнения и платежи", ImportDisplayFormat.formatRecordCount(c.contributions))
    SoftKv("Голосовые привычки", ImportDisplayFormat.formatRecordCount(c.voiceHabits))
}

@Composable
private fun CountCompareTable(
    file: ImportPreviewCounts,
    imported: ImportPreviewCounts,
) {
    CompareRow("Вид данных", "В файле", "Импортировано", header = true)
    HorizontalDivider()
    CompareRow("Счета", file.accounts.toString(), imported.accounts.toString())
    CompareRow("Доходы", file.income.toString(), imported.income.toString())
    CompareRow("Расходы", file.expense.toString(), imported.expense.toString())
    CompareRow("Переводы", file.transfers.toString(), imported.transfers.toString())
    CompareRow("Вклады", file.deposits.toString(), imported.deposits.toString())
    CompareRow("Кредиты", file.credits.toString(), imported.credits.toString())
    CompareRow(
        "Пополнения и платежи",
        file.contributions.toString(),
        imported.contributions.toString(),
    )
    CompareRow(
        "Голосовые привычки",
        file.voiceHabits.toString(),
        imported.voiceHabits.toString(),
    )
}

@Composable
private fun CompareRow(
    a: String,
    b: String,
    c: String,
    header: Boolean = false,
) {
    val style =
        if (header) {
            MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        } else {
            MaterialTheme.typography.bodySmall
        }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(a, style = style, modifier = Modifier.weight(1.4f))
        Text(b, style = style, modifier = Modifier.weight(0.8f))
        Text(c, style = style, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun MoneyLine(
    label: String,
    minor: Long,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(
            ImportMoneyFormat.formatMinor(minor),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun SoftKv(
    k: String,
    v: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            k,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            v,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1.2f),
        )
    }
}

private fun voiceStatusRu(
    s: VoiceHabitsPreviewStatus,
    n: Int,
): String =
    when (s) {
        VoiceHabitsPreviewStatus.ABSENT -> "отсутствуют в файле"
        VoiceHabitsPreviewStatus.EMPTY -> "в файле есть словарь, но он пуст"
        VoiceHabitsPreviewStatus.PRESENT ->
            "содержит ${ImportDisplayFormat.formatRecordCount(n)}"
        VoiceHabitsPreviewStatus.CORRUPT -> "повреждены — импорт невозможен"
    }

private fun outcomeRu(
    o: VoiceHabitsOutcome?,
    n: Int?,
): String =
    when (o) {
        null -> "—"
        VoiceHabitsOutcome.ABSENT -> "отсутствовали в файле (словарь не очищался)"
        VoiceHabitsOutcome.EMPTY -> "в файле был пустой словарь"
        VoiceHabitsOutcome.IMPORTED ->
            "импортированы (${ImportDisplayFormat.formatRecordCount(n ?: 0)})"
        VoiceHabitsOutcome.ABSENT_WITH_EXISTING_CLEARED ->
            "отсутствовали в файле; словарь очищен после подтверждения"
        VoiceHabitsOutcome.IMPORT_CANCELLED -> "импорт отменён; словарь сохранён"
        VoiceHabitsOutcome.CORRUPT -> "повреждены — импорт отклонён"
    }
