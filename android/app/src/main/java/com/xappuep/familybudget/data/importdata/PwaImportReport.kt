package com.xappuep.familybudget.data.importdata

enum class VoiceHabitsImportStatus {
    /** Key absent from root JSON. */
    ABSENT,

    /** Key present; full habits import deferred to 10.2.6. */
    PRESENT_NOT_IMPORTED,

    /** Key present but not a usable object/array shape for later stage. */
    PRESENT_INVALID_SHAPE,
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
        val voiceHabits: VoiceHabitsImportStatus,
        val defaultsApplied: List<String>,
        val referentialIntegrityOk: Boolean,
        val rollbackOccurred: Boolean = false,
    ) : PwaImportResult()

    data class Failure(
        val messageRu: String,
        val section: String?,
        val field: String?,
        val voiceHabits: VoiceHabitsImportStatus?,
        val rollbackOccurred: Boolean,
        val formatVersion: Int? = null,
        val schemaVersion: Int? = null,
    ) : PwaImportResult()
}
