package com.xappuep.familybudget.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.BuildConfig
import com.xappuep.familybudget.FamilyBudgetApp
import com.xappuep.familybudget.R
import com.xappuep.familybudget.StorageUiStatus
import com.xappuep.familybudget.data.finance.FinanceWorkspace
import com.xappuep.familybudget.data.preferences.ThemeMode
import com.xappuep.familybudget.ui.finance.FinanceUiState
import com.xappuep.familybudget.ui.finance.FinanceViewModel
import com.xappuep.familybudget.ui.finance.SectionTitle
import com.xappuep.familybudget.ui.finance.SynthDataBanner
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    voiceSoundMode: com.xappuep.familybudget.data.preferences.VoiceInputSoundMode =
        com.xappuep.familybudget.data.preferences.VoiceInputSoundMode.MUTE,
    onVoiceSoundModeChange: (com.xappuep.familybudget.data.preferences.VoiceInputSoundMode) -> Unit =
        {},
    onOpenLicenses: () -> Unit,
    onOpenLicense: () -> Unit = {},
    onOpenImport: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenTransfers: () -> Unit,
    onOpenVoiceHabits: () -> Unit,
    storageStatus: StorageUiStatus,
    onRetryStorage: () -> Unit,
    financeState: FinanceUiState,
    financeViewModel: FinanceViewModel,
    modifier: Modifier = Modifier,
) {
    var confirmReset by remember { mutableStateOf(false) }
    var printStub by remember { mutableStateOf(false) }
    var showTheme by remember { mutableStateOf(false) }
    var showVoiceInput by remember { mutableStateOf(false) }
    var showDataMgmt by remember { mutableStateOf(false) }
    var confirmLoadSynth by remember { mutableStateOf(false) }
    var confirmWipeSynth by remember { mutableStateOf(false) }
    var synthStatus by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val app = context.applicationContext as FamilyBudgetApp

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SynthDataBanner(financeState.mode)

        SectionTitle("Финансы")
        MoreNavRow("Счета", onOpenAccounts)
        MoreNavRow("Переводы", onOpenTransfers)
        MoreNavRow("Голосовые привычки", onOpenVoiceHabits)

        HorizontalDivider()
        SectionTitle("Настройки")
        MoreNavRow("Оформление") { showTheme = true }
        MoreNavRow("Голосовой ввод") { showVoiceInput = true }
        MoreNavRow("Лицензия", onOpenLicense)
        MoreNavRow(stringResource(R.string.more_import), onOpenImport)
        MoreNavRow("Управление данными") { showDataMgmt = true }

        HorizontalDivider()
        SectionTitle("Информация")
        Text(
            text = stringResource(R.string.storage_section),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 4.dp),
        )
        when (storageStatus) {
            StorageUiStatus.Initializing ->
                Text(
                    text = stringResource(R.string.storage_initializing),
                    style = MaterialTheme.typography.bodyMedium,
                )
            is StorageUiStatus.Ready ->
                Text(
                    text =
                        stringResource(
                            R.string.storage_ready,
                            storageStatus.cipherVersion.ifBlank { "—" },
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            is StorageUiStatus.Unavailable -> {
                Text(
                    text = storageStatus.messageRu,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onRetryStorage) {
                    Text(stringResource(R.string.storage_retry))
                }
            }
        }
        if (financeState.mode == FinanceWorkspace.Mode.DEBUG_SYNTH) {
            TextButton(
                onClick = {
                    scope.launch {
                        app.financeWorkspace.useProduction()
                        synthStatus = "Переключено на основное хранилище (тестовые файлы сохранены)."
                    }
                },
            ) { Text("Перейти на основное хранилище") }
        }
        MoreNavRow(stringResource(R.string.more_licenses), onOpenLicenses)
        Text(
            text = stringResource(R.string.more_about),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text =
                stringResource(
                    R.string.about_version,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE,
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        MoreNavRow("Печать") { printStub = true }

        if (BuildConfig.DEBUG) {
            HorizontalDivider()
            SectionTitle("Отладка")
            Text(
                text = "Раздел доступен только в Debug-сборке.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    val intent =
                        Intent().setClassName(
                            context.packageName,
                            "com.xappuep.familybudget.debug.SecureStorageDiagnosticsActivity",
                        )
                    context.startActivity(intent)
                },
            ) {
                Text("Проверка защищённого хранилища")
            }
            TextButton(onClick = { confirmLoadSynth = true }) {
                Text("Загрузить тестовые данные (SYNTH_extended)")
            }
            if (financeState.mode == FinanceWorkspace.Mode.DEBUG_SYNTH) {
                TextButton(
                    onClick = {
                        scope.launch {
                            app.financeWorkspace.useProduction()
                            synthStatus = "Переключено на основное хранилище (тестовые файлы сохранены)."
                        }
                    },
                ) {
                    Text("Перейти на основное хранилище")
                }
                TextButton(onClick = { confirmWipeSynth = true }) {
                    Text("Удалить тестовые данные")
                }
            } else {
                TextButton(
                    onClick = {
                        scope.launch {
                            val ok = app.financeWorkspace.useDebugSynth()
                            synthStatus =
                                if (ok) {
                                    "UI переключён на сохранённое тестовое хранилище."
                                } else {
                                    "Тестовое хранилище пусто или недоступно. Сначала загрузите SYNTH_extended."
                                }
                        }
                    },
                ) {
                    Text("Показать тестовое хранилище")
                }
            }
            synthStatus?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (confirmLoadSynth) {
        AlertDialog(
            onDismissRequest = { confirmLoadSynth = false },
            title = { Text("Загрузить SYNTH_extended?") },
            text = {
                Text(
                    "Данные в стабильном тестовом namespace (debug_ui_synth) будут " +
                        "заменены фикстурой. Основная БД и контрольные записи не изменяются. " +
                        "После загрузки экраны покажут тестовые данные (режим сохраняется при перезапуске).",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLoadSynth = false
                        scope.launch {
                            synthStatus = "Загрузка SYNTH_extended…"
                            try {
                                val loader =
                                    Class.forName(
                                        "com.xappuep.familybudget.debug.DebugSynthLoader",
                                    )
                                val method =
                                    loader.getMethod(
                                        "loadExtendedSync",
                                        FamilyBudgetApp::class.java,
                                    )
                                val result = method.invoke(null, app) as Any
                                val message =
                                    result.javaClass.getMethod("getMessageRu").invoke(result) as String
                                synthStatus = message
                            } catch (t: Throwable) {
                                synthStatus = t.message ?: t::class.java.simpleName
                            }
                        }
                    },
                ) { Text("Загрузить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLoadSynth = false }) { Text("Отмена") }
            },
        )
    }

    if (confirmWipeSynth) {
        AlertDialog(
            onDismissRequest = { confirmWipeSynth = false },
            title = { Text("Удалить тестовые данные?") },
            text = {
                Text(
                    "Будут удалены файлы изолированного тестового хранилища и сброшен " +
                        "режим DEBUG_SYNTH. Основная БД не затрагивается.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmWipeSynth = false
                        scope.launch {
                            app.financeWorkspace.wipeDebugSynth()
                            synthStatus = "Тестовые данные удалены. UI на основном хранилище."
                        }
                    },
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipeSynth = false }) { Text("Отмена") }
            },
        )
    }

    if (showTheme) {
        AlertDialog(
            onDismissRequest = { showTheme = false },
            title = { Text(stringResource(R.string.more_theme)) },
            text = {
                Column(modifier = Modifier.selectableGroup()) {
                    ThemeOption(
                        label = stringResource(R.string.theme_system),
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { onThemeModeChange(ThemeMode.SYSTEM) },
                    )
                    ThemeOption(
                        label = stringResource(R.string.theme_light),
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { onThemeModeChange(ThemeMode.LIGHT) },
                    )
                    ThemeOption(
                        label = stringResource(R.string.theme_dark),
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { onThemeModeChange(ThemeMode.DARK) },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTheme = false }) { Text("Готово") }
            },
        )
    }

    if (showVoiceInput) {
        AlertDialog(
            onDismissRequest = { showVoiceInput = false },
            title = { Text("Голосовой ввод") },
            text = {
                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        "Звуки голосового ввода (только сигналы приложения).",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    com.xappuep.familybudget.data.preferences.VoiceInputSoundMode.entries.forEach { mode ->
                        ThemeOption(
                            label = mode.labelRu(),
                            selected = voiceSoundMode == mode,
                            onClick = { onVoiceSoundModeChange(mode) },
                        )
                    }
                    Text(
                        "Системные/MIUI сигналы службы распознавания этим параметром не управляются: " +
                            "публичный Android API не даёт их отключить без изменения общей громкости телефона. " +
                            "Индикация микрофона на экране сохраняется.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showVoiceInput = false }) { Text("Готово") }
            },
        )
    }

    if (showDataMgmt) {
        AlertDialog(
            onDismissRequest = { showDataMgmt = false },
            title = { Text("Управление данными") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Очищает счета, операции, переводы, цели и взносы. " +
                            "Не трогает голосовые привычки, контрольные записи хранилища, DEK и тему.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(
                        onClick = {
                            showDataMgmt = false
                            confirmReset = true
                        },
                    ) { Text("Очистить финансовые данные…") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDataMgmt = false }) { Text("Закрыть") }
            },
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Очистить финансовые данные?") },
            text = {
                Text(
                    "Будут удалены счета, операции, переводы, цели и взносы. " +
                        "Лицензия, Installation ID, DEK, тема и голосовые привычки сохраняются.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        financeViewModel.clearFinanceTables()
                        confirmReset = false
                    },
                ) { Text("Очистить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Отмена") }
            },
        )
    }

    if (printStub) {
        AlertDialog(
            onDismissRequest = { printStub = false },
            title = { Text("Печать") },
            text = {
                Text(
                    "Точка входа для печати финансовых отчётов зарезервирована. " +
                        "Полноценная реализация — на следующих этапах.",
                )
            },
            confirmButton = {
                TextButton(onClick = { printStub = false }) { Text("Понятно") }
            },
        )
    }
}

@Composable
private fun MoreNavRow(
    title: String,
    onClick: () -> Unit,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
    )
}

@Composable
private fun ThemeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(
                    selected = selected,
                    onClick = onClick,
                    role = Role.RadioButton,
                )
                .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}
