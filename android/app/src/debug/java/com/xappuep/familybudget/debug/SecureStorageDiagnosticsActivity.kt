package com.xappuep.familybudget.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xappuep.familybudget.FamilyBudgetApp
import com.xappuep.familybudget.ui.theme.FamilyBudgetTheme
import com.xappuep.familybudget.data.preferences.ThemeMode
import kotlinx.coroutines.launch

/**
 * Debug-only owner diagnostics. Absent from Release source set / APK.
 */
class SecureStorageDiagnosticsActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FamilyBudgetApp
        setContent {
            FamilyBudgetTheme(themeMode = ThemeMode.SYSTEM) {
                DiagnosticsScreen(
                    onBack = { finish() },
                    onRunAll = {
                        SecureStorageSelfCheckRunner(this, app.secureStorage).runAll()
                    },
                    onVerifyControls = {
                        SecureStorageSelfCheckRunner(this, app.secureStorage).verifyControlMarkers()
                    },
                    onFinanceCheck = {
                        FinanceSchemaSelfCheck(app.secureStorage).run()
                    },
                    onImportCheck = {
                        FinanceImportSelfCheck(this, app.secureStorage).run()
                    },
                    onVoiceHabitsCheck = {
                        VoiceHabitsSelfCheck(this, app.secureStorage).run()
                    },
                    onIntegrityCheck = {
                        ImportIntegritySelfCheck(this, app.secureStorage).run()
                    },
                    onFinanceCoreCheck = {
                        FinanceCoreSelfCheck(this, app.secureStorage).run()
                    },
                    onRefreshProduction = { app.retrySecureStorage() },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiagnosticsScreen(
    onBack: () -> Unit,
    onRunAll: suspend () -> List<SecureStorageCheckResult>,
    onVerifyControls: suspend () -> SecureStorageCheckResult,
    onFinanceCheck: suspend () -> List<SecureStorageCheckResult>,
    onImportCheck: suspend () -> List<SecureStorageCheckResult>,
    onVoiceHabitsCheck: suspend () -> List<SecureStorageCheckResult>,
    onIntegrityCheck: suspend () -> List<SecureStorageCheckResult>,
    onFinanceCoreCheck: suspend () -> List<SecureStorageCheckResult>,
    onRefreshProduction: () -> Unit,
) {
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SecureStorageCheckResult>>(emptyList()) }
    var statusLine by remember { mutableStateOf("Готово к запуску самопроверки.") }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Проверка защищённого хранилища") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Назад") }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text =
                    "Debug-only. Используются реальные SQLCipher/Keystore. " +
                        "Разрушающие сценарии — только изолированные БД/alias. Ключи не выводятся.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = {
                    if (running) return@Button
                    running = true
                    statusLine = "Выполняется комплексная самопроверка…"
                    scope.launch {
                        try {
                            results = onRunAll()
                            val pass = results.count { it.status == SecureStorageCheckResult.Status.PASS }
                            val fail = results.count { it.status == SecureStorageCheckResult.Status.FAIL }
                            val nt = results.count { it.status == SecureStorageCheckResult.Status.NOT_TESTED }
                            statusLine = "Готово: PASS=$pass FAIL=$fail NOT_TESTED=$nt"
                        } catch (t: Throwable) {
                            statusLine = "Сбой запуска: ${t.message ?: t::class.java.simpleName}"
                        } finally {
                            onRefreshProduction()
                            running = false
                        }
                    }
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (running) "Выполняется…" else "Запустить комплексную самопроверку")
            }
            Button(
                onClick = {
                    if (running) return@Button
                    running = true
                    statusLine = "Проверка контрольных записей…"
                    scope.launch {
                        try {
                            val one = onVerifyControls()
                            results = listOf(one)
                            statusLine = "Контрольные записи: ${one.status}"
                        } catch (t: Throwable) {
                            statusLine = "Сбой: ${t.message ?: t::class.java.simpleName}"
                        } finally {
                            onRefreshProduction()
                            running = false
                        }
                    }
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Проверить контрольные записи")
            }
            Button(
                onClick = {
                    if (running) return@Button
                    running = true
                    statusLine = "Проверка финансовых таблиц…"
                    scope.launch {
                        try {
                            results = onFinanceCheck()
                            val pass = results.count { it.status == SecureStorageCheckResult.Status.PASS }
                            val fail = results.count { it.status == SecureStorageCheckResult.Status.FAIL }
                            statusLine = "Финансы: PASS=$pass FAIL=$fail"
                        } catch (t: Throwable) {
                            statusLine = "Сбой: ${t.message ?: t::class.java.simpleName}"
                        } finally {
                            onRefreshProduction()
                            running = false
                        }
                    }
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Проверить финансовые таблицы")
            }
            Button(
                onClick = {
                    if (running) return@Button
                    running = true
                    statusLine = "Проверка импорта JSON…"
                    scope.launch {
                        try {
                            results = onImportCheck()
                            val pass = results.count { it.status == SecureStorageCheckResult.Status.PASS }
                            val fail = results.count { it.status == SecureStorageCheckResult.Status.FAIL }
                            val nt =
                                results.count {
                                    it.status == SecureStorageCheckResult.Status.NOT_TESTED
                                }
                            statusLine = "Импорт: PASS=$pass FAIL=$fail NOT_TESTED=$nt"
                        } catch (t: Throwable) {
                            statusLine = "Сбой: ${t.message ?: t::class.java.simpleName}"
                        } finally {
                            onRefreshProduction()
                            running = false
                        }
                    }
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Проверить импорт JSON")
            }
            Button(
                onClick = {
                    if (running) return@Button
                    running = true
                    statusLine = "Проверка переноса голосовых привычек…"
                    scope.launch {
                        try {
                            results = onVoiceHabitsCheck()
                            val pass = results.count { it.status == SecureStorageCheckResult.Status.PASS }
                            val fail = results.count { it.status == SecureStorageCheckResult.Status.FAIL }
                            val nt =
                                results.count {
                                    it.status == SecureStorageCheckResult.Status.NOT_TESTED
                                }
                            statusLine = "Привычки: PASS=$pass FAIL=$fail NOT_TESTED=$nt"
                        } catch (t: Throwable) {
                            statusLine = "Сбой: ${t.message ?: t::class.java.simpleName}"
                        } finally {
                            onRefreshProduction()
                            running = false
                        }
                    }
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Проверить перенос голосовых привычек")
            }
            Button(
                onClick = {
                    if (running) return@Button
                    running = true
                    statusLine = "Проверка целостности импорта…"
                    scope.launch {
                        try {
                            results = onIntegrityCheck()
                            val pass = results.count { it.status == SecureStorageCheckResult.Status.PASS }
                            val fail = results.count { it.status == SecureStorageCheckResult.Status.FAIL }
                            val nt =
                                results.count {
                                    it.status == SecureStorageCheckResult.Status.NOT_TESTED
                                }
                            statusLine = "Целостность: PASS=$pass FAIL=$fail NOT_TESTED=$nt"
                        } catch (t: Throwable) {
                            statusLine = "Сбой: ${t.message ?: t::class.java.simpleName}"
                        } finally {
                            onRefreshProduction()
                            running = false
                        }
                    }
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Проверить целостность импорта")
            }
            Button(
                onClick = {
                    if (running) return@Button
                    running = true
                    statusLine = "Проверка финансового ядра…"
                    scope.launch {
                        try {
                            results = onFinanceCoreCheck()
                            val pass = results.count { it.status == SecureStorageCheckResult.Status.PASS }
                            val fail = results.count { it.status == SecureStorageCheckResult.Status.FAIL }
                            val nt =
                                results.count {
                                    it.status == SecureStorageCheckResult.Status.NOT_TESTED
                                }
                            statusLine = "Финансовое ядро: PASS=$pass FAIL=$fail NOT_TESTED=$nt"
                        } catch (t: Throwable) {
                            statusLine = "Сбой: ${t.message ?: t::class.java.simpleName}"
                        } finally {
                            onRefreshProduction()
                            running = false
                        }
                    }
                },
                enabled = !running,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Проверить финансовое ядро")
            }
            Text(text = statusLine, style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(results, key = { it.id }) { item ->
                    ResultRow(item)
                }
            }
        }
    }
}

@Composable
private fun ResultRow(item: SecureStorageCheckResult) {
    val color =
        when (item.status) {
            SecureStorageCheckResult.Status.PASS -> MaterialTheme.colorScheme.primary
            SecureStorageCheckResult.Status.FAIL -> MaterialTheme.colorScheme.error
            SecureStorageCheckResult.Status.NOT_TESTED -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "${item.status} — ${item.titleRu}",
            style = MaterialTheme.typography.titleSmall,
            color = color,
        )
        if (item.detail.isNotBlank()) {
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
