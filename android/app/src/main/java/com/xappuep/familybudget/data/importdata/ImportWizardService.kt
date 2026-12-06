package com.xappuep.familybudget.data.importdata

import android.content.Context
import android.net.Uri
import com.xappuep.familybudget.data.finance.DebugFinancePrefs
import com.xappuep.familybudget.data.finance.FinanceRepository
import com.xappuep.familybudget.data.license.AlwaysAllowWriteGate
import com.xappuep.familybudget.data.license.FinancialWriteGate
import com.xappuep.familybudget.data.secure.DatabaseKeyManager
import com.xappuep.familybudget.data.secure.DekContainerStore
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.KeystoreAesGcmProtector
import com.xappuep.familybudget.data.secure.SecureStorageGateway
import com.xappuep.familybudget.data.secure.SecureStoragePaths
import com.xappuep.familybudget.data.secure.StorageProbeEntity
import java.security.KeyStore
import java.security.MessageDigest
import java.time.Instant
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * App-scoped wizard service: synth test DB survives ViewModel / screen close until explicit reset.
 * Production DB is never written.
 */
class ImportWizardService(
    private val context: Context,
    private val productionStorage: SecureStorageGateway,
    private val writeGateProvider: () -> FinancialWriteGate = { AlwaysAllowWriteGate },
) {
    private val mutex = Mutex()
    private val importing = AtomicBoolean(false)

    @Volatile
    private var session: Session? = null

    @Volatile
    private var synthProvider: EncryptedDatabaseProvider? = null

    @Volatile
    private var synthPaths: SecureStoragePaths? = null

    @Volatile
    private var synthAlias: String? = null

    @Volatile
    private var synthNamespace: String? = null

    data class Session(
        val id: String,
        val fileName: String?,
        val bytes: ByteArray,
        val fingerprint: String,
        val validated: ValidatedPwaFinance,
        val preview: ImportPreview,
        val confirmedFingerprint: String? = null,
        val confirmedTargetFingerprint: String? = null,
        val clearHabitsConfirmed: Boolean = false,
    )

    fun currentSession(): Session? = session

    fun isImportInProgress(): Boolean = importing.get()

    /** Drop only the selected-file session; keep synth test DB (habits/finance). */
    suspend fun clearFileSession() =
        mutex.withLock {
            session = null
        }

    /** Explicit wipe of isolated test storage (user action). */
    suspend fun resetTestStorage() =
        mutex.withLock {
            session = null
            disposeSynthLockedSuspend()
        }

    suspend fun loadAndValidate(
        resolver: android.content.ContentResolver,
        uri: Uri,
        displayName: String?,
    ): Result<ImportPreview> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                session = null
                when (val read = ImportFileReader.readUtf8Limited(resolver, uri, displayName)) {
                    is ImportFileReader.ReadResult.Err ->
                        return@withLock Result.failure(ImportPolicyException(read.messageRu))
                    is ImportFileReader.ReadResult.Ok ->
                        bindValidated(read.bytes, read.displayName)
                }
            }
        }

    suspend fun loadAndValidateBytes(
        bytes: ByteArray,
        displayName: String?,
    ): Result<ImportPreview> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                session = null
                ImportFileReader.decodeStrictUtf8(bytes)?.let {
                    return@withLock Result.failure(ImportPolicyException(it))
                }
                if (bytes.size > PwaImportLimits.MAX_BYTES) {
                    return@withLock Result.failure(
                        ImportPolicyException(
                            "Превышен размер файла. Максимум ${PwaImportLimits.MAX_BYTES / (1024 * 1024)} МБ.",
                        ),
                    )
                }
                bindValidated(bytes, displayName)
            }
        }

    private suspend fun bindValidated(
        bytes: ByteArray,
        displayName: String?,
    ): Result<ImportPreview> =
        try {
            val fp = sha256Hex(bytes)
            val validated = PwaFinanceImporter.validateStatic(bytes)
            val existing = synthSnapshotLocked()
            val preview =
                buildPreview(
                    fileName = displayName,
                    validated = validated,
                    contentFingerprint = fp,
                    targetHasExistingData = existing.hasAny,
                    targetExistingHabits = existing.habits,
                )
            session =
                Session(
                    id = UUID.randomUUID().toString(),
                    fileName = displayName,
                    bytes = bytes,
                    fingerprint = fp,
                    validated = validated,
                    preview = preview,
                )
            Result.success(preview)
        } catch (e: PwaImportException) {
            Result.failure(ImportPolicyException(mapImportError(e)))
        } catch (t: Throwable) {
            Result.failure(
                ImportPolicyException(
                    t.message?.takeIf { it.isNotBlank() }
                        ?: "Некорректный JSON или ошибка проверки.",
                ),
            )
        }

    suspend fun markImportConfirmed(fingerprint: String): Boolean =
        mutex.withLock {
            val s = session ?: return@withLock false
            if (s.fingerprint != fingerprint) return@withLock false
            val targetFp =
                synthSnapshotLocked().let { "${it.habits}:${it.accounts}:${it.hasAny}" }
            session =
                s.copy(
                    confirmedFingerprint = fingerprint,
                    confirmedTargetFingerprint = targetFp,
                )
            true
        }

    fun markClearHabitsConfirmed(fingerprint: String): Boolean {
        val s = session ?: return false
        if (s.fingerprint != fingerprint) return false
        session = s.copy(clearHabitsConfirmed = true)
        return true
    }

    suspend fun needsClearHabitsConfirmation(): Boolean {
        val s = session ?: return false
        if (s.validated.voiceHabits !is VoiceHabitsParseResult.Absent) return false
        return synthHabitCount() > 0
    }

    suspend fun synthHabitCount(): Int =
        mutex.withLock {
            synthSnapshotLocked().habits
        }

    suspend fun hasExistingTestData(): Boolean =
        mutex.withLock {
            synthSnapshotLocked().hasAny
        }

    /** Product UI / Debug synth mode: active isolated finance repository, if any. */
    suspend fun synthFinanceRepositoryOrNull(): FinanceRepository? =
        mutex.withLock {
            synthProvider?.financeRepositoryOrNull()
        }

    /** Currently open synth namespace, if any (in-memory handle). */
    fun currentSynthNamespace(): String? = synthNamespace

    /**
     * Open or create EncryptedDatabaseProvider with a FIXED namespace/alias so product-UI
     * synth survives process death. Reuses existing disk files; never wipes on open.
     */
    suspend fun ensureOpenPersistentSynth(
        namespace: String = DebugFinancePrefs.DEFAULT_SYNTH_NAMESPACE,
        alias: String = DebugFinancePrefs.DEFAULT_SYNTH_ALIAS,
    ): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                ensureOpenPersistentSynthLocked(namespace, alias)
            }
        }

    private suspend fun ensureOpenPersistentSynthLocked(
        namespace: String,
        alias: String,
    ): Boolean {
        if (synthProvider != null &&
            synthPaths != null &&
            synthNamespace == namespace
        ) {
            return try {
                if (synthProvider?.isAvailable() != true) {
                    synthProvider?.open()
                }
                synthProvider?.isAvailable() == true
            } catch (_: Throwable) {
                false
            }
        }
        if (synthProvider != null && synthNamespace != namespace) {
            // Switch handle without deleting previous disk files (orphans stay until wipe).
            runCatching { synthProvider?.close() }
            synthProvider = null
            synthPaths = null
            synthAlias = null
            synthNamespace = null
        }
        return try {
            val paths = SecureStoragePaths(context, testNamespace = namespace)
            ImportReplacePolicy.requireSyntheticIsolated(paths)
            val protector = KeystoreAesGcmProtector(alias = alias)
            val store = DekContainerStore(paths)
            val keys = DatabaseKeyManager(paths, protector, store)
            val provider =
                EncryptedDatabaseProvider(
                    context = context,
                    paths = paths,
                    protector = protector,
                    containerStore = store,
                    keyManager = keys,
                    writeGateProvider = writeGateProvider,
                )
            // Reuses existing DEK/DB files for this namespace when present (no wipe).
            provider.open()
            provider.withDatabase {
                it.storageProbeDao().upsert(
                    StorageProbeEntity(
                        "wiz-probe",
                        "WIZ",
                        "synth",
                        System.currentTimeMillis(),
                    ),
                )
            }
            synthProvider = provider
            synthPaths = paths
            synthAlias = alias
            synthNamespace = namespace
            provider.isAvailable()
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Debug helper: validate + confirm + write [bytes] into isolated synth DB in one call.
     * Production DB is never written. Returns write report.
     * Uses the stable [DebugFinancePrefs.DEFAULT_SYNTH_NAMESPACE] when opening a new DB.
     */
    suspend fun debugImportBytes(
        bytes: ByteArray,
        displayName: String,
        preferPersistentNamespace: Boolean = true,
    ): ImportTransferReport {
        // Do not call ensureOpenPersistentSynth() here — executeConfirmedImport already
        // opens the stable namespace under the same mutex (non-reentrant).
        val preview =
            loadAndValidateBytes(bytes, displayName).getOrElse {
                return rejectedReport(
                    (it as? ImportPolicyException)?.messageRu
                        ?: it.message
                        ?: "Ошибка проверки файла.",
                )
            }
        if (!markImportConfirmed(preview.contentFingerprint)) {
            return rejectedReport("Не удалось подтвердить импорт.")
        }
        if (needsClearHabitsConfirmation()) {
            markClearHabitsConfirmed(preview.contentFingerprint)
        }
        return executeConfirmedImport(preferPersistentNamespace = preferPersistentNamespace)
    }

    private suspend fun synthSnapshotLocked(): SynthSnap {
        val provider = synthProvider ?: return SynthSnap(0, 0, false)
        val finance = provider.financeRepositoryOrNull() ?: return SynthSnap(0, 0, false)
        val c = finance.counts()
        val hasAny =
            c.accounts + c.transfers + c.transactions + c.goals + c.contributions + c.voiceHabits > 0
        return SynthSnap(c.voiceHabits, c.accounts, hasAny)
    }

    private data class SynthSnap(
        val habits: Int,
        val accounts: Int,
        val hasAny: Boolean,
    )

    suspend fun executeConfirmedImport(
        preferPersistentNamespace: Boolean = true,
    ): ImportTransferReport =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!importing.compareAndSet(false, true)) {
                    return@withLock rejectedReport("Импорт уже выполняется.")
                }
                try {
                    val s =
                        session
                            ?: return@withLock rejectedReport(
                                "Нет проверенного файла. Выберите файл снова.",
                            )
                    if (s.confirmedFingerprint != s.fingerprint) {
                        return@withLock rejectedReport(
                            "Подтверждение устарело или отсутствует. Подтвердите импорт снова.",
                        )
                    }
                    val targetNow =
                        synthSnapshotLocked().let { "${it.habits}:${it.accounts}:${it.hasAny}" }
                    if (s.confirmedTargetFingerprint != null &&
                        s.confirmedTargetFingerprint != targetNow
                    ) {
                        return@withLock rejectedReport(
                            "Состояние тестового хранилища изменилось после подтверждения. " +
                                "Подтвердите импорт снова.",
                        )
                    }
                    val revalidated =
                        try {
                            PwaFinanceImporter.validateStatic(s.bytes)
                        } catch (e: PwaImportException) {
                            return@withLock rejectedReport(mapImportError(e))
                        }
                    if (sha256Hex(s.bytes) != s.fingerprint) {
                        return@withLock rejectedReport(
                            "Содержимое файла изменилось. Выберите файл снова.",
                        )
                    }

                    val productionSnapshot = snapshotProductionControls()
                    val paths: SecureStoragePaths
                    val provider: EncryptedDatabaseProvider
                    if (synthProvider != null && synthPaths != null) {
                        paths = synthPaths!!
                        provider = synthProvider!!
                        ImportReplacePolicy.requireSyntheticIsolated(paths)
                    } else if (preferPersistentNamespace) {
                        if (!ensureOpenPersistentSynthLocked(
                                DebugFinancePrefs.DEFAULT_SYNTH_NAMESPACE,
                                DebugFinancePrefs.DEFAULT_SYNTH_ALIAS,
                            )
                        ) {
                            return@withLock rejectedReport(
                                "Защищённое тестовое хранилище недоступно.",
                            )
                        }
                        paths = synthPaths!!
                        provider = synthProvider!!
                    } else {
                        val ns = "wiz_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                        val alias = "fb_wiz_$ns"
                        paths = SecureStoragePaths(context, testNamespace = ns)
                        ImportReplacePolicy.requireSyntheticIsolated(paths)
                        val protector = KeystoreAesGcmProtector(alias = alias)
                        val store = DekContainerStore(paths)
                        val keys = DatabaseKeyManager(paths, protector, store)
                        provider =
                            EncryptedDatabaseProvider(
                                context = context,
                                paths = paths,
                                protector = protector,
                                containerStore = store,
                                keyManager = keys,
                                writeGateProvider = writeGateProvider,
                            )
                        provider.open()
                        provider.withDatabase {
                            it.storageProbeDao().upsert(
                                StorageProbeEntity(
                                    "wiz-probe",
                                    "WIZ",
                                    "synth",
                                    System.currentTimeMillis(),
                                ),
                            )
                        }
                        synthProvider = provider
                        synthPaths = paths
                        synthAlias = alias
                        synthNamespace = ns
                    }

                    val finance =
                        provider.financeRepositoryOrNull()
                            ?: return@withLock rejectedReport(
                                "Защищённое тестовое хранилище недоступно.",
                            )

                    val existingHabitsBefore = finance.voiceHabitCount()
                    if (revalidated.voiceHabits is VoiceHabitsParseResult.Absent &&
                        existingHabitsBefore > 0 &&
                        !s.clearHabitsConfirmed
                    ) {
                        return@withLock rejectedReport(
                            "Резервная копия не содержит голосовых привычек. " +
                                "Требуется явное подтверждение очистки словаря или отмена. " +
                                "Существующий словарь и данные тестового хранилища сохранены.",
                            voiceOutcome = VoiceHabitsOutcome.IMPORT_CANCELLED,
                        )
                    }

                    val options =
                        PwaImportOptions(
                            confirmClearHabitsWhenAbsent = s.clearHabitsConfirmed,
                        )
                    val importer = PwaFinanceImporter(finance, syntheticPaths = paths)
                    val result = importer.importValidated(revalidated, options)
                    val executedAt = Instant.now().toString()
                    val sourceDetail = detailCountsFromValidated(revalidated)

                    assertProductionUnchanged(productionSnapshot)?.let { msg ->
                        return@withLock rejectedReport(msg)
                    }

                    when (result) {
                        is PwaImportResult.Failure -> {
                            val phase =
                                if (result.rollbackOccurred) {
                                    ImportWritePhase.ROLLED_BACK
                                } else {
                                    ImportWritePhase.REJECTED_BEFORE_WRITE
                                }
                            ImportTransferReport(
                                overallSuccess = false,
                                executedAtIso = executedAt,
                                formatVersion = result.formatVersion,
                                schemaVersion = result.schemaVersion,
                                sourceDetail = sourceDetail,
                                writtenDetail = null,
                                verification = null,
                                incomeMinor = null,
                                expenseMinor = null,
                                transfersMinor = null,
                                voiceHabitsOutcome = result.voiceHabitsOutcome,
                                voiceHabitsImported = null,
                                defaultsApplied = emptyList(),
                                referentialIntegrityOk = null,
                                silentAccountFallbackUsed = false,
                                writePhase = phase,
                                storageLabelRu = STORAGE_LABEL,
                                messageRu = result.messageRu,
                                warnings = emptyList(),
                            )
                        }
                        is PwaImportResult.Success -> {
                            val verification = verifyAgainstDb(finance, revalidated)
                            val success = verification.matched
                            ImportTransferReport(
                                overallSuccess = success,
                                executedAtIso = executedAt,
                                formatVersion = result.formatVersion,
                                schemaVersion = result.schemaVersion,
                                sourceDetail = sourceDetail,
                                writtenDetail = verification.readBackCounts,
                                verification = verification,
                                incomeMinor = result.moneySums.incomeMinor,
                                expenseMinor = result.moneySums.expenseMinor,
                                transfersMinor = result.moneySums.transfersMinor,
                                voiceHabitsOutcome = result.voiceHabitsOutcome,
                                voiceHabitsImported = result.voiceHabitsImported,
                                defaultsApplied = result.defaultsApplied,
                                referentialIntegrityOk = result.referentialIntegrityOk,
                                silentAccountFallbackUsed = false,
                                writePhase =
                                    if (success) {
                                        ImportWritePhase.COMMITTED_OK
                                    } else {
                                        ImportWritePhase.COMMITTED_VERIFY_FAILED
                                    },
                                storageLabelRu = STORAGE_LABEL,
                                messageRu =
                                    if (success) {
                                        "Данные успешно сохранены."
                                    } else {
                                        "Данные записаны в тестовое хранилище, но сверка выявила расхождения. " +
                                            "Перенос не считается полностью успешным. " +
                                            "Откат уже завершённой записи не выполнялся."
                                    },
                                warnings =
                                    if (success) emptyList() else listOf(verification.detailsRu),
                            )
                        }
                    }
                } catch (e: ImportPolicyException) {
                    rejectedReport(e.messageRu)
                } catch (_: Throwable) {
                    ImportTransferReport(
                        overallSuccess = false,
                        executedAtIso = Instant.now().toString(),
                        formatVersion = session?.validated?.formatVersion,
                        schemaVersion = session?.validated?.schemaVersion,
                        sourceDetail = null,
                        writtenDetail = null,
                        verification = null,
                        incomeMinor = null,
                        expenseMinor = null,
                        transfersMinor = null,
                        voiceHabitsOutcome = null,
                        voiceHabitsImported = null,
                        defaultsApplied = emptyList(),
                        referentialIntegrityOk = null,
                        silentAccountFallbackUsed = false,
                        writePhase = ImportWritePhase.ROLLED_BACK,
                        storageLabelRu = STORAGE_LABEL,
                        messageRu = "Ошибка импорта. Изменения тестового хранилища отменены.",
                        warnings = emptyList(),
                    )
                } finally {
                    importing.set(false)
                }
            }
        }

    private suspend fun disposeSynthLockedSuspend() {
        val provider = synthProvider
        val paths = synthPaths
        val alias = synthAlias
        synthProvider = null
        synthPaths = null
        synthAlias = null
        synthNamespace = null
        runCatching { provider?.close() }
        runCatching { paths?.dekContainerFile?.parentFile?.deleteRecursively() }
        if (alias != null) {
            runCatching {
                val ks = KeyStore.getInstance(KeystoreAesGcmProtector.ANDROID_KEYSTORE)
                ks.load(null)
                if (ks.containsAlias(alias)) ks.deleteEntry(alias)
            }
        }
    }

    private data class ProdSnap(
        val available: Boolean,
        val rebootPayload: String?,
        val upgradePayload: String?,
    )

    private suspend fun snapshotProductionControls(): ProdSnap {
        if (!productionStorage.isAvailable()) {
            return ProdSnap(false, null, null)
        }
        return try {
            productionStorage.withDatabase { db ->
                val reboot = db.storageProbeDao().getById("ctrl_reboot_v1")
                val upgrade = db.storageProbeDao().getById("ctrl_upgrade_v1")
                ProdSnap(true, reboot?.payload, upgrade?.payload)
            }
        } catch (_: Throwable) {
            ProdSnap(false, null, null)
        }
    }

    private suspend fun assertProductionUnchanged(before: ProdSnap): String? {
        if (!before.available) return null
        return try {
            productionStorage.withDatabase { db ->
                val reboot = db.storageProbeDao().getById("ctrl_reboot_v1")
                val upgrade = db.storageProbeDao().getById("ctrl_upgrade_v1")
                if (reboot?.payload != before.rebootPayload ||
                    upgrade?.payload != before.upgradePayload
                ) {
                    "Обнаружено изменение основной БД — недопустимо для тестового импорта."
                } else {
                    null
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun verifyAgainstDb(
        finance: FinanceRepository,
        validated: ValidatedPwaFinance,
    ): ImportVerification {
        val expected = detailCountsFromValidated(validated)
        val accounts = finance.getAllAccounts()
        val txs = finance.getAllTransactions()
        val transfers = finance.getAllTransfers()
        val goals = finance.getAllGoals()
        val contribs = finance.getAllContributions()
        val habits = finance.getAllVoiceHabits()

        val income = txs.count { it.type == "income" }
        val expense = txs.count { it.type == "expense" }
        val deposits = goals.count { it.type == "deposit" }
        val credits = goals.count { it.type == "credit" }
        val readBack =
            ImportPreviewCounts(
                accounts = accounts.size,
                income = income,
                expense = expense,
                transfers = transfers.size,
                deposits = deposits,
                credits = credits,
                contributions = contribs.size,
                voiceHabits = habits.size,
            )

        val countsMatch = readBack == expected

        val contentMatch =
            accounts.map { it.id } == validated.accounts.map { it.id } &&
                txs.map { it.id to it.amountMinor } ==
                validated.transactions.map { it.id to it.amountMinor } &&
                transfers.map { it.id to it.amountMinor } ==
                validated.transfers.map { it.id to it.amountMinor } &&
                goals.map { it.id } == validated.goals.map { it.id } &&
                contribs.map { it.id to it.amountMinor } ==
                validated.contributions.map { it.id to it.amountMinor }

        val financeOrderOk =
            txs.map { it.id } == validated.transactions.map { it.id } &&
                txs.map { it.sourceIndex } == validated.transactions.map { it.sourceIndex } &&
                transfers.map { it.sourceIndex } == validated.transfers.map { it.sourceIndex }

        val habitOrderOk =
            when (val vh = validated.voiceHabits) {
                is VoiceHabitsParseResult.Present ->
                    habits.map { it.id } == vh.habits.map { it.id } &&
                        habits.map { it.sourceIndex } == vh.habits.map { it.sourceIndex }
                else -> habits.isEmpty()
            }

        val linksOk =
            txs.all { t -> accounts.any { it.id == t.accountId } } &&
                transfers.all { tr ->
                    accounts.any { it.id == tr.fromAccountId } &&
                        accounts.any { it.id == tr.toAccountId }
                } &&
                contribs.all { c ->
                    goals.any { it.id == c.goalId } && accounts.any { it.id == c.accountId }
                }

        val matched = countsMatch && contentMatch && financeOrderOk && habitOrderOk && linksOk
        val details =
            buildString {
                append("количество=${if (countsMatch) "OK" else "нет"}; ")
                append("содержимое=${if (contentMatch) "OK" else "нет"}; ")
                append("порядок операций=${if (financeOrderOk) "OK" else "нет"}; ")
                append("порядок привычек=${if (habitOrderOk) "OK" else "нет"}; ")
                append("связи=${if (linksOk) "OK" else "нет"}")
            }

        return ImportVerification(
            matched = matched,
            countsMatch = countsMatch,
            contentMatch = contentMatch,
            financeOrderOk = financeOrderOk,
            habitOrderOk = habitOrderOk,
            linksOk = linksOk,
            detailsRu = details,
            readBackCounts = readBack,
        )
    }

    private fun rejectedReport(
        msg: String,
        voiceOutcome: VoiceHabitsOutcome? = null,
    ) = ImportTransferReport(
        overallSuccess = false,
        executedAtIso = Instant.now().toString(),
        formatVersion = session?.validated?.formatVersion,
        schemaVersion = session?.validated?.schemaVersion,
        sourceDetail = session?.validated?.let { detailCountsFromValidated(it) },
        writtenDetail = null,
        verification = null,
        incomeMinor = null,
        expenseMinor = null,
        transfersMinor = null,
        voiceHabitsOutcome = voiceOutcome,
        voiceHabitsImported = null,
        defaultsApplied = emptyList(),
        referentialIntegrityOk = null,
        silentAccountFallbackUsed = false,
        writePhase = ImportWritePhase.REJECTED_BEFORE_WRITE,
        storageLabelRu = STORAGE_LABEL,
        messageRu = msg,
        warnings = emptyList(),
    )

    companion object {
        const val STORAGE_LABEL: String =
            "Изолированное синтетическое тестовое хранилище"

        fun sha256Hex(bytes: ByteArray): String {
            val dig = MessageDigest.getInstance("SHA-256").digest(bytes)
            return dig.joinToString("") { "%02x".format(it) }
        }

        fun mapImportError(e: PwaImportException): String {
            val base = e.messageRu
            return when {
                e.section == "voiceHabits" ->
                    "Импорт отклонён: повреждён словарь голосовых привычек. $base"
                e.field == "accountId" ||
                    base.contains("accountId") ||
                    (base.contains("неизвестн") && base.contains("счёт")) ->
                    "Импорт отклонён: нарушена ссылка на счёт. $base"
                e.field == "schemaVersion" || e.section == "version" ->
                    "Импорт отклонён: неподдерживаемая версия формата резервной копии. $base"
                else -> "Импорт отклонён. $base"
            }
        }
    }
}
