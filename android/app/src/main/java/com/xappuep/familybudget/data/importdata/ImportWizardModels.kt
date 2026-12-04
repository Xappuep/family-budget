package com.xappuep.familybudget.data.importdata

/**
 * UI/domain models for the 10.2.7 import wizard.
 * Money stays Long kopecks; display via [ImportMoneyFormat].
 */

enum class ImportWizardStep {
    PICK_FILE,
    VALIDATING,
    PREVIEW,
    CONFIRM_CLEAR_HABITS,
    CONFIRM_IMPORT,
    IMPORTING,
    REPORT,
    ERROR,
}

enum class VoiceHabitsPreviewStatus {
    ABSENT,
    EMPTY,
    PRESENT,
    CORRUPT,
}

/** Distinguishes reject-before-write / rollback / post-commit verify failure / success. */
enum class ImportWritePhase {
    REJECTED_BEFORE_WRITE,
    ROLLED_BACK,
    COMMITTED_VERIFY_FAILED,
    COMMITTED_OK,
}

data class ImportPreviewCounts(
    val accounts: Int,
    val income: Int,
    val expense: Int,
    val transfers: Int,
    val deposits: Int,
    val credits: Int,
    val contributions: Int,
    val voiceHabits: Int,
)

data class ImportPreview(
    val fileName: String?,
    val exportedAt: String?,
    val formatVersion: Int,
    val schemaVersion: Int,
    val application: String?,
    val validationOk: Boolean,
    val counts: ImportPreviewCounts,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val transfersMinor: Long,
    val voiceHabitsStatus: VoiceHabitsPreviewStatus,
    val voiceHabitsCount: Int,
    val defaultsApplied: List<String>,
    val contentFingerprint: String,
    val warnings: List<String>,
    /** True when current synth test DB already has finance or habits (Replace of test data). */
    val targetHasExistingData: Boolean = false,
    val targetExistingHabits: Int = 0,
)

data class ImportVerification(
    val matched: Boolean,
    val countsMatch: Boolean,
    val contentMatch: Boolean,
    val financeOrderOk: Boolean,
    val habitOrderOk: Boolean,
    val linksOk: Boolean,
    val detailsRu: String,
    val readBackCounts: ImportPreviewCounts,
)

data class ImportTransferReport(
    val overallSuccess: Boolean,
    val executedAtIso: String,
    val formatVersion: Int?,
    val schemaVersion: Int?,
    val sourceDetail: ImportPreviewCounts?,
    val writtenDetail: ImportPreviewCounts?,
    val verification: ImportVerification?,
    val incomeMinor: Long?,
    val expenseMinor: Long?,
    val transfersMinor: Long?,
    val voiceHabitsOutcome: VoiceHabitsOutcome?,
    val voiceHabitsImported: Int?,
    val defaultsApplied: List<String>,
    val referentialIntegrityOk: Boolean?,
    val silentAccountFallbackUsed: Boolean,
    val writePhase: ImportWritePhase,
    val storageLabelRu: String,
    val messageRu: String,
    val warnings: List<String>,
)

fun detailCountsFromValidated(validated: ValidatedPwaFinance): ImportPreviewCounts {
    val income = validated.transactions.count { it.type == "income" }
    val expense = validated.transactions.count { it.type == "expense" }
    val deposits = validated.goals.count { it.type == "deposit" }
    val credits = validated.goals.count { it.type == "credit" }
    val vh =
        when (val v = validated.voiceHabits) {
            is VoiceHabitsParseResult.Present -> v.habits.size
            else -> 0
        }
    return ImportPreviewCounts(
        accounts = validated.accounts.size,
        income = income,
        expense = expense,
        transfers = validated.transfers.size,
        deposits = deposits,
        credits = credits,
        contributions = validated.contributions.size,
        voiceHabits = vh,
    )
}

fun buildPreview(
    fileName: String?,
    validated: ValidatedPwaFinance,
    contentFingerprint: String,
    targetHasExistingData: Boolean = false,
    targetExistingHabits: Int = 0,
): ImportPreview {
    val counts = detailCountsFromValidated(validated)
    val (vhStatus, vhCount) =
        when (val vh = validated.voiceHabits) {
            is VoiceHabitsParseResult.Absent -> VoiceHabitsPreviewStatus.ABSENT to 0
            is VoiceHabitsParseResult.Empty -> VoiceHabitsPreviewStatus.EMPTY to 0
            is VoiceHabitsParseResult.Present -> VoiceHabitsPreviewStatus.PRESENT to vh.habits.size
        }
    val warnings = mutableListOf<String>()
    if (validated.defaultsApplied.isNotEmpty()) {
        warnings +=
            "Применены допустимые значения по умолчанию: " +
                validated.defaultsApplied.joinToString()
    }
    return ImportPreview(
        fileName = fileName,
        exportedAt = validated.exportedAt,
        formatVersion = validated.formatVersion,
        schemaVersion = validated.schemaVersion,
        application = validated.application,
        validationOk = true,
        counts = counts,
        incomeMinor = validated.moneySums.incomeMinor,
        expenseMinor = validated.moneySums.expenseMinor,
        transfersMinor = validated.moneySums.transfersMinor,
        voiceHabitsStatus = vhStatus,
        voiceHabitsCount = vhCount,
        defaultsApplied = validated.defaultsApplied,
        contentFingerprint = contentFingerprint,
        warnings = warnings,
        targetHasExistingData = targetHasExistingData,
        targetExistingHabits = targetExistingHabits,
    )
}
