package com.xappuep.familybudget.domain.voice

data class VoiceAccountRef(
    val id: String,
    val name: String,
)

data class VoiceCategories(
    val expense: List<String>,
    val income: List<String>,
)

data class VoiceHabitRef(
    val id: String = "",
    val phrase: String,
    val normalizedPhrase: String = "",
    val category: String,
)

data class VoiceParseContext(
    val accounts: List<VoiceAccountRef>,
    val preferredAccountId: String = "",
    val today: String,
    val categories: VoiceCategories,
    val habits: List<VoiceHabitRef> = emptyList(),
)

data class VoiceRecognizedFlags(
    val type: Boolean,
    val amount: Boolean,
    val category: Boolean,
    val account: Boolean,
    val date: Boolean,
    val comment: Boolean,
    val transferAccounts: Boolean = false,
)

data class VoiceHabitMatchInfo(
    val phrase: String,
    val category: String,
    val id: String,
)

/**
 * Pure parse result — never writes DB.
 * Money is [amountMinor] (Long kopecks); [amount] is rubles convenience = minor/100.0.
 */
data class VoiceParseResult(
    val transcript: String,
    /** "income" | "expense" | "transfer" */
    val type: String,
    val amountMinor: Long?,
    val category: String,
    val accountId: String,
    val fromAccountId: String = "",
    val toAccountId: String = "",
    val date: String,
    val comment: String,
    val categorySource: String,
    val habitMatch: VoiceHabitMatchInfo?,
    val habitCandidate: String,
    val recognized: VoiceRecognizedFlags,
    val warnings: List<String>,
) {
    val amount: Double?
        get() = amountMinor?.let { it / 100.0 }
}
