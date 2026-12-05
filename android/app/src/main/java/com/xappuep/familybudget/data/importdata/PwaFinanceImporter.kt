package com.xappuep.familybudget.data.importdata

import com.xappuep.familybudget.data.finance.FinanceRepository
import com.xappuep.familybudget.data.secure.SecureStoragePaths
import com.xappuep.familybudget.data.voice.VoiceHabitEntity

/**
 * Parse → validate finance + voiceHabits → one Room transaction write (isolated synth DB).
 *
 * [syntheticPaths] must be synthetic-isolated until stage 10.12. Production Replace is refused
 * at this service layer even if UI is bypassed (including Debug).
 */
class PwaFinanceImporter(
    private val finance: FinanceRepository,
    private val syntheticPaths: SecureStoragePaths? = null,
) {
    fun validateOnly(utf8Bytes: ByteArray): ValidatedPwaFinance {
        val root = PwaStrictJson.parseUtf8(utf8Bytes)
        return PwaFinanceValidator.validate(root)
    }

    fun validateOnly(jsonText: String): ValidatedPwaFinance {
        val root = PwaStrictJson.parseText(jsonText)
        return PwaFinanceValidator.validate(root)
    }

    suspend fun importValidated(
        validated: ValidatedPwaFinance,
        options: PwaImportOptions = PwaImportOptions(),
        onCheckpoint: ((String) -> Unit)? = null,
    ): PwaImportResult {
        if (syntheticPaths == null || !syntheticPaths.isSyntheticIsolated) {
            return ImportReplacePolicy.failureForbidden()
        }
        ImportReplacePolicy.requireSyntheticIsolated(syntheticPaths)

        val existingHabits = finance.voiceHabitCount()
        val (habitsToWrite, clearHabits, outcome, importedCount) =
            when (val vh = validated.voiceHabits) {
                is VoiceHabitsParseResult.Absent -> {
                    if (existingHabits > 0 && !options.confirmClearHabitsWhenAbsent) {
                        return PwaImportResult.Failure(
                            messageRu =
                                "voiceHabits отсутствует, а в БД уже есть словарь. " +
                                    "Требуется явное подтверждение очистки или отмена.",
                            section = "voiceHabits",
                            field = null,
                            voiceHabitsOutcome = VoiceHabitsOutcome.IMPORT_CANCELLED,
                            rollbackOccurred = false,
                            formatVersion = validated.formatVersion,
                            schemaVersion = validated.schemaVersion,
                        )
                    }
                    val outcome =
                        if (existingHabits > 0) {
                            VoiceHabitsOutcome.ABSENT_WITH_EXISTING_CLEARED
                        } else {
                            VoiceHabitsOutcome.ABSENT
                        }
                    HabitWritePlan(emptyList(), clearHabits = true, outcome, 0)
                }
                is VoiceHabitsParseResult.Empty ->
                    HabitWritePlan(
                        emptyList(),
                        clearHabits = true,
                        VoiceHabitsOutcome.EMPTY,
                        0,
                    )
                is VoiceHabitsParseResult.Present ->
                    HabitWritePlan(
                        vh.habits,
                        clearHabits = true,
                        VoiceHabitsOutcome.IMPORTED,
                        vh.habits.size,
                    )
            }

        return try {
            finance.replaceAllFinanceAndHabits(
                accountsIn = validated.accounts,
                transfersIn = validated.transfers,
                transactionsIn = validated.transactions,
                goalsIn = validated.goals,
                contributionsIn = validated.contributions,
                habitsIn = habitsToWrite,
                clearHabits = clearHabits,
                onCheckpoint = onCheckpoint,
            )
            val written =
                PwaImportCounts(
                    accounts = validated.accounts.size,
                    transfers = validated.transfers.size,
                    transactions = validated.transactions.size,
                    goals = validated.goals.size,
                    contributions = validated.contributions.size,
                    voiceHabits = importedCount,
                )
            PwaImportResult.Success(
                formatVersion = validated.formatVersion,
                schemaVersion = validated.schemaVersion,
                application = validated.application,
                exportedAt = validated.exportedAt,
                validated = written,
                written = written,
                moneySums = validated.moneySums,
                voiceHabitsOutcome = outcome,
                voiceHabitsImported = importedCount,
                defaultsApplied = validated.defaultsApplied,
                referentialIntegrityOk = true,
                rollbackOccurred = false,
            )
        } catch (t: Throwable) {
            PwaImportResult.Failure(
                messageRu = "Ошибка записи в защищённую БД. Выполнен откат транзакции.",
                section = "database",
                field = null,
                voiceHabitsOutcome = null,
                rollbackOccurred = true,
                formatVersion = validated.formatVersion,
                schemaVersion = validated.schemaVersion,
            )
        }
    }

    suspend fun importUtf8(
        utf8Bytes: ByteArray,
        options: PwaImportOptions = PwaImportOptions(),
    ): PwaImportResult =
        try {
            importValidated(validateOnly(utf8Bytes), options)
        } catch (e: PwaImportException) {
            PwaImportResult.Failure(
                messageRu = e.messageRu,
                section = e.section,
                field = e.field,
                voiceHabitsOutcome =
                    if (e.section == "voiceHabits") VoiceHabitsOutcome.CORRUPT else null,
                rollbackOccurred = false,
            )
        }

    suspend fun importText(
        jsonText: String,
        options: PwaImportOptions = PwaImportOptions(),
    ): PwaImportResult =
        try {
            importValidated(validateOnly(jsonText), options)
        } catch (e: PwaImportException) {
            PwaImportResult.Failure(
                messageRu = e.messageRu,
                section = e.section,
                field = e.field,
                voiceHabitsOutcome =
                    if (e.section == "voiceHabits") VoiceHabitsOutcome.CORRUPT else null,
                rollbackOccurred = false,
            )
        }

    private data class HabitWritePlan(
        val habits: List<VoiceHabitEntity>,
        val clearHabits: Boolean,
        val outcome: VoiceHabitsOutcome,
        val importedCount: Int,
    )

    companion object {
        fun validateStatic(utf8Bytes: ByteArray): ValidatedPwaFinance {
            val root = PwaStrictJson.parseUtf8(utf8Bytes)
            return PwaFinanceValidator.validate(root)
        }
    }
}
