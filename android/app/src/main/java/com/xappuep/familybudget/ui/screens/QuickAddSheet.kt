package com.xappuep.familybudget.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.domain.voice.VoiceAccountRef
import com.xappuep.familybudget.domain.voice.VoiceCategories
import com.xappuep.familybudget.domain.voice.VoiceHabitLogic
import com.xappuep.familybudget.domain.voice.VoiceHabitRef
import com.xappuep.familybudget.domain.voice.VoiceParseContext
import com.xappuep.familybudget.domain.voice.VoiceTransactionParse
import com.xappuep.familybudget.ui.finance.AccountPickerRow
import com.xappuep.familybudget.ui.finance.AmountHeroField
import com.xappuep.familybudget.ui.finance.CategoryChips
import com.xappuep.familybudget.ui.finance.DatePickerField
import com.xappuep.familybudget.ui.finance.FinanceUiFormat
import com.xappuep.familybudget.ui.finance.FinanceUiState
import com.xappuep.familybudget.ui.finance.FinanceViewModel
import com.xappuep.familybudget.ui.finance.FormEditorSheet
import com.xappuep.familybudget.ui.finance.LabeledField
import com.xappuep.familybudget.ui.finance.QuickAddCategories
import com.xappuep.familybudget.ui.finance.SectionTitle
import com.xappuep.familybudget.ui.finance.SynthDataBanner
import com.xappuep.familybudget.ui.theme.TealPrimary
import com.xappuep.familybudget.ui.voice.SpeechCaptureController
import kotlinx.coroutines.launch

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

    var voiceTranscript by remember { mutableStateOf("") }
    var voicePartial by remember { mutableStateOf("") }
    var voiceStatus by remember { mutableStateOf<String?>(null) }
    var voiceListening by remember { mutableStateOf(false) }
    var voiceWarnings by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingLearn by remember { mutableStateOf<VoiceHabitLogic.LearnOffer?>(null) }
    var lastCategorySource by remember { mutableStateOf("none") }
    var lastHabitCandidate by remember { mutableStateOf("") }
    var lastHabitMatch by remember {
        mutableStateOf<com.xappuep.familybudget.domain.voice.VoiceHabitMatchInfo?>(null)
    }
    var networkConsent by remember { mutableStateOf(false) }
    var showNetworkConsent by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accountsRef = remember { mutableStateOf(accounts) }
    accountsRef.value = accounts
    val speech =
        remember(viewModel) {
            SpeechCaptureController(
                context = context,
                callbacks =
                    object : SpeechCaptureController.Callbacks {
                        override fun onState(state: SpeechCaptureController.SpeechUiState) {
                            voiceListening =
                                state == SpeechCaptureController.SpeechUiState.Listening ||
                                    state == SpeechCaptureController.SpeechUiState.Processing
                            voiceStatus =
                                when (state) {
                                    SpeechCaptureController.SpeechUiState.Listening -> "Слушаю…"
                                    SpeechCaptureController.SpeechUiState.Processing -> "Распознаю…"
                                    SpeechCaptureController.SpeechUiState.Idle -> null
                                }
                        }

                        override fun onPartial(text: String) {
                            voicePartial = text
                        }

                        override fun onFinal(text: String) {
                            voiceTranscript = text
                            voicePartial = ""
                            scope.launch {
                                val accs = accountsRef.value
                                val habits =
                                    viewModel.loadVoiceHabits().map {
                                        VoiceHabitRef(
                                            id = it.id,
                                            phrase = it.phrase,
                                            normalizedPhrase = it.normalizedPhrase,
                                            category = it.category,
                                        )
                                    }
                                val preferred =
                                    accs.maxByOrNull { it.createdAt.orEmpty() }?.id
                                        ?: accs.firstOrNull()?.id.orEmpty()
                                val parsed =
                                    VoiceTransactionParse.parse(
                                        text,
                                        VoiceParseContext(
                                            accounts = accs.map { VoiceAccountRef(it.id, it.name) },
                                            preferredAccountId = preferred,
                                            today = FinanceUiFormat.todayIso(),
                                            categories =
                                                VoiceCategories(
                                                    expense = QuickAddCategories.expense,
                                                    income = QuickAddCategories.income,
                                                ),
                                            habits = habits,
                                        ),
                                    )
                                kind = parsed.type
                                amount =
                                    VoiceTransactionParse.amountToFormString(parsed.amountMinor)
                                date = parsed.date
                                if (parsed.type == "transfer") {
                                    if (parsed.fromAccountId.isNotBlank()) {
                                        fromId = parsed.fromAccountId
                                    }
                                    if (parsed.toAccountId.isNotBlank()) {
                                        toId = parsed.toAccountId
                                    }
                                } else if (parsed.accountId.isNotBlank()) {
                                    accountId = parsed.accountId
                                }
                                category = parsed.category
                                comment = parsed.comment
                                voiceWarnings = parsed.warnings
                                lastCategorySource = parsed.categorySource
                                lastHabitCandidate = parsed.habitCandidate
                                lastHabitMatch = parsed.habitMatch
                                localError = null
                            }
                        }

                        override fun onError(messageRu: String) {
                            voiceStatus = messageRu
                            voiceListening = false
                        }
                    },
            )
        }
    DisposableEffect(Unit) {
        onDispose { speech.release() }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startVoice(speech, networkConsent) { showNetworkConsent = true }
            } else {
                voiceStatus = "Нет разрешения на микрофон."
            }
        }

    fun requestVoice() {
        if (editing != null) {
            voiceStatus = "Голосовой ввод доступен при создании записи."
            return
        }
        val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        startVoice(speech, networkConsent) { showNetworkConsent = true }
    }

    val newestAccountId = accounts.maxByOrNull { it.createdAt.orEmpty() }?.id
    LaunchedEffect(newestAccountId, accounts.size) {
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
            voiceTranscript.isNotBlank() ||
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
                val offer =
                    VoiceHabitLogic.shouldOfferLearn(
                        categorySource = lastCategorySource,
                        habitCandidate = lastHabitCandidate,
                        habitMatch = lastHabitMatch,
                        finalCategory = category,
                    )
                viewModel.saveTransaction(
                    id = editing?.id,
                    type = kind,
                    amountRaw = amount,
                    date = date,
                    accountId = accountId,
                    category = category,
                    member = member,
                    comment = comment,
                    onDone = {
                        if (offer != null) {
                            pendingLearn = offer
                        } else {
                            onDismiss()
                        }
                    },
                )
            }
        },
    ) {
        SynthDataBanner(state.mode)

        if (editing == null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    voiceStatus ?: if (voiceListening) "Слушаю…" else "Голосовой ввод",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (voiceListening) TealPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row {
                    if (voiceListening) {
                        IconButton(onClick = { speech.cancel() }) {
                            Icon(Icons.Filled.Stop, contentDescription = "Стоп")
                        }
                    } else {
                        IconButton(onClick = { requestVoice() }) {
                            Icon(Icons.Filled.Mic, contentDescription = "Микрофон", tint = TealPrimary)
                        }
                    }
                }
            }
            val shown = voicePartial.ifBlank { voiceTranscript }
            if (shown.isNotBlank()) {
                Text(
                    "«$shown»",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            voiceWarnings.forEach { w ->
                Text(w, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }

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

    if (showNetworkConsent) {
        AlertDialog(
            onDismissRequest = { showNetworkConsent = false },
            title = { Text("Распознавание речи") },
            text = {
                Text(
                    "Локальное распознавание может быть недоступно. " +
                        "Системная служба может передать аудио по сети. Продолжить?",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        networkConsent = true
                        showNetworkConsent = false
                        speech.start(preferOffline = false)
                    },
                ) { Text("Разрешить") }
            },
            dismissButton = {
                TextButton(onClick = { showNetworkConsent = false }) { Text("Отмена") }
            },
        )
    }

    pendingLearn?.let { offer ->
        AlertDialog(
            onDismissRequest = {
                pendingLearn = null
                onDismiss()
            },
            title = { Text(if (offer.mode == "update") "Обновить привычку?" else "Сохранить привычку?") },
            text = { Text("«${offer.phrase}» → ${offer.category}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.upsertVoiceHabit(offer.phrase, offer.category) {
                            pendingLearn = null
                            onDismiss()
                        }
                    },
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingLearn = null
                        onDismiss()
                    },
                ) { Text("Не сейчас") }
            },
        )
    }
}

private fun startVoice(
    speech: SpeechCaptureController,
    networkConsent: Boolean,
    askConsent: () -> Unit,
) {
    if (!speech.isRecognitionAvailable()) {
        askConsent()
        return
    }
    // Prefer offline first; if user already consented to network, allow online.
    speech.start(preferOffline = !networkConsent)
    if (networkConsent) {
        // already online-capable
    }
}

private fun formatMinorEditable(minor: Long): String {
    val abs = kotlin.math.abs(minor)
    val rub = abs / 100L
    val kop = (abs % 100L).toInt()
    return "%d,%02d".format(rub, kop)
}
