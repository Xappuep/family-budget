package com.xappuep.familybudget.data.importdata

/**
 * Outcome of voiceHabits handling for a completed or cancelled import attempt.
 * Dictionary version (1) ≠ financial schemaVersion ≠ Room version.
 */
enum class VoiceHabitsOutcome {
    /** Key absent; DB had no habits (or first fill). */
    ABSENT,

    /** Key present, version 1, mappings empty. */
    EMPTY,

    /** Non-empty mappings imported. */
    IMPORTED,

    /** Key absent; existing habits cleared after explicit confirm (synth Replace policy). */
    ABSENT_WITH_EXISTING_CLEARED,

    /** Key absent; existing habits present; no confirm → cancelled before write. */
    IMPORT_CANCELLED,

    /** Key present but invalid (reported via Failure; kept for typing). */
    CORRUPT,
}

data class PwaImportMoneySums(
    val openingBalancesMinor: Long,
    val incomeMinor: Long,
    val expenseMinor: Long,
    val transfersMinor: Long,
    val goalTargetsMinor: Long,
    val goalInitialMinor: Long,
    val contributionsMinor: Long,
)

data class PwaImportCounts(
    val accounts: Int,
    val transfers: Int,
    val transactions: Int,
    val goals: Int,
    val contributions: Int,
    val voiceHabits: Int = 0,
)

sealed class PwaImportResult {
    data class Success(
        val formatVersion: Int,
        val schemaVersion: Int,
        val application: String?,
        val exportedAt: String?,
        val validated: PwaImportCounts,
        val written: PwaImportCounts,
        val moneySums: PwaImportMoneySums,
        val voiceHabitsOutcome: VoiceHabitsOutcome,
        val voiceHabitsImported: Int,
        val defaultsApplied: List<String>,
        val referentialIntegrityOk: Boolean,
        val rollbackOccurred: Boolean = false,
    ) : PwaImportResult()

    data class Failure(
        val messageRu: String,
        val section: String?,
        val field: String?,
        val voiceHabitsOutcome: VoiceHabitsOutcome?,
        val rollbackOccurred: Boolean,
        val formatVersion: Int? = null,
        val schemaVersion: Int? = null,
    ) : PwaImportResult()
}

/** Options for isolated synth import / future wizard (10.2.7). */
data class PwaImportOptions(
    /**
     * When voiceHabits key is ABSENT and DB already has habits:
     * true → clear habits in the same transaction (report ABSENT_WITH_EXISTING_CLEARED);
     * false → cancel before write (IMPORT_CANCELLED).
     */
    val confirmClearHabitsWhenAbsent: Boolean = false,
)
