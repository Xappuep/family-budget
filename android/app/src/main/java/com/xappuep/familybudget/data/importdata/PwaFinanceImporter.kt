package com.xappuep.familybudget.data.importdata

import com.xappuep.familybudget.data.finance.FinanceRepository

/**
 * Parse → validate → atomic write into an **isolated** encrypted finance repository.
 * Does not import voiceHabits (10.2.6). Does not Replace production user DB.
 */
class PwaFinanceImporter(
    private val finance: FinanceRepository,
) {
    fun validateOnly(utf8Bytes: ByteArray): ValidatedPwaFinance {
        val root = PwaStrictJson.parseUtf8(utf8Bytes)
        return PwaFinanceValidator.validate(root)
    }

    fun validateOnly(jsonText: String): ValidatedPwaFinance {
        val root = PwaStrictJson.parseText(jsonText)
        return PwaFinanceValidator.validate(root)
    }

    suspend fun importValidated(validated: ValidatedPwaFinance): PwaImportResult {
        // voiceHabits present → finance write still allowed only in isolated synth tests;
        // report status PRESENT_NOT_IMPORTED (full archive not complete).
        return try {
            finance.replaceAllFinance(
                accountsIn = validated.accounts,
                transfersIn = validated.transfers,
                transactionsIn = validated.transactions,
                goalsIn = validated.goals,
                contributionsIn = validated.contributions,
            )
            val written =
                PwaImportCounts(
                    accounts = validated.accounts.size,
                    transfers = validated.transfers.size,
                    transactions = validated.transactions.size,
                    goals = validated.goals.size,
                    contributions = validated.contributions.size,
                )
            PwaImportResult.Success(
                formatVersion = validated.formatVersion,
                schemaVersion = validated.schemaVersion,
                application = validated.application,
                exportedAt = validated.exportedAt,
                validated = written,
                written = written,
                moneySums = validated.moneySums,
                voiceHabits = validated.voiceHabits,
                defaultsApplied = validated.defaultsApplied,
                referentialIntegrityOk = true,
                rollbackOccurred = false,
            )
        } catch (t: Throwable) {
            PwaImportResult.Failure(
                messageRu = "Ошибка записи в защищённую БД. Выполнен откат транзакции.",
                section = "database",
                field = null,
                voiceHabits = validated.voiceHabits,
                rollbackOccurred = true,
                formatVersion = validated.formatVersion,
                schemaVersion = validated.schemaVersion,
            )
        }
    }

    suspend fun importUtf8(utf8Bytes: ByteArray): PwaImportResult =
        try {
            val validated = validateOnly(utf8Bytes)
            importValidated(validated)
        } catch (e: PwaImportException) {
            PwaImportResult.Failure(
                messageRu = e.messageRu,
                section = e.section,
                field = e.field,
                voiceHabits = null,
                rollbackOccurred = false,
            )
        }

    suspend fun importText(jsonText: String): PwaImportResult =
        try {
            val validated = validateOnly(jsonText)
            importValidated(validated)
        } catch (e: PwaImportException) {
            PwaImportResult.Failure(
                messageRu = e.messageRu,
                section = e.section,
                field = e.field,
                voiceHabits = null,
                rollbackOccurred = false,
            )
        }
}
