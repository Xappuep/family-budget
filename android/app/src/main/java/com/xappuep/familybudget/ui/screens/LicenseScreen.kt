package com.xappuep.familybudget.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xappuep.familybudget.FamilyBudgetApp
import com.xappuep.familybudget.data.license.AccessController
import com.xappuep.familybudget.data.license.AccessSnapshot
import com.xappuep.familybudget.data.license.AccessStatus
import com.xappuep.familybudget.data.license.LicenseActivationResult
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenseScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as FamilyBudgetApp
    val repo = app.licenseAccessRepository
    val snapshotState by repo.snapshot.collectAsStateWithLifecycle()
    var tokenInput by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var messageIsError by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        repo.refresh()
    }

    val snap = snapshotState

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Лицензия") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (snap == null) {
                Text("Загрузка…", style = MaterialTheme.typography.bodyMedium)
            } else {
                StatusBlock(snap)

                Text(
                    text = "Идентификатор установки",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = snap.installationId,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = {
                        val cm =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("installationId", snap.installationId))
                        message = "Идентификатор скопирован."
                        messageIsError = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Копировать идентификатор")
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Активация лицензии",
                    style = MaterialTheme.typography.titleSmall,
                )
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Код лицензии FB2") },
                    minLines = 3,
                    enabled = !busy,
                )
                Button(
                    onClick = {
                        scope.launch {
                            busy = true
                            message = null
                            when (val result = repo.activate(tokenInput)) {
                                is LicenseActivationResult.Success -> {
                                    message =
                                        when (result.snapshot.status) {
                                            AccessStatus.OWNER -> "Доступ владельца активирован."
                                            else -> "Лицензия активирована."
                                        }
                                    messageIsError = false
                                    tokenInput = ""
                                }
                                is LicenseActivationResult.Failure -> {
                                    message = result.messageRu
                                    messageIsError = true
                                }
                            }
                            busy = false
                        }
                    },
                    enabled = !busy && tokenInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (busy) "Проверка…" else "Активировать")
                }
            }

            message?.let { msg ->
                Text(
                    text = msg,
                    color =
                        if (messageIsError) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            Text(
                text =
                    "После окончания пробного периода сохраняются просмотр, экспорт и удаление данных. " +
                        "Запись новых операций требует лицензии. Полная очистка данных приложения " +
                        "сбрасывает идентификатор и пробный период (ограничение автономной защиты).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusBlock(snap: AccessSnapshot) {
    Text(
        text = AccessController.statusLabelRu(snap.status),
        style = MaterialTheme.typography.titleMedium,
    )
    when (snap.status) {
        AccessStatus.TRIAL ->
            Text(
                text = "Осталось: ${AccessController.formatRemainingRu(snap.trialRemainingMs)}",
                style = MaterialTheme.typography.bodyMedium,
            )
        AccessStatus.LICENSED, AccessStatus.OWNER -> {
            val exp = snap.licenseExpiresAt
            Text(
                text =
                    if (exp == null) {
                        "Срок действия: бессрочно"
                    } else {
                        "Срок действия до: ${formatInstant(exp)}"
                    },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        AccessStatus.EXPIRED ->
            Text(
                text =
                    "Запись операций недоступна. Можно просматривать, экспортировать и удалять данные.",
                style = MaterialTheme.typography.bodyMedium,
            )
    }
}

private fun formatInstant(epochMs: Long): String {
    val fmt = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault())
    return fmt.format(Instant.ofEpochMilli(epochMs))
}
