package com.xappuep.familybudget.data.importdata

import com.xappuep.familybudget.data.finance.AccountEntity
import com.xappuep.familybudget.data.finance.ContributionEntity
import com.xappuep.familybudget.data.finance.FinanceRepository
import com.xappuep.familybudget.data.finance.GoalEntity
import com.xappuep.familybudget.data.finance.TransactionEntity
import com.xappuep.familybudget.data.finance.TransferEntity
import com.xappuep.familybudget.data.voice.VoiceHabitEntity

/** Full readable snapshot of finance + voice habits for integrity compare. */
data class ImportIntegritySnapshot(
    val accounts: List<AccountEntity>,
    val transfers: List<TransferEntity>,
    val transactions: List<TransactionEntity>,
    val goals: List<GoalEntity>,
    val contributions: List<ContributionEntity>,
    val habits: List<VoiceHabitEntity>,
) {
    fun fingerprint(): String =
        buildString {
            append("a=").append(accounts.joinToString("|") { it.toString() })
            append(";tr=").append(transfers.joinToString("|") { it.toString() })
            append(";tx=").append(transactions.joinToString("|") { it.toString() })
            append(";g=").append(goals.joinToString("|") { it.toString() })
            append(";c=").append(contributions.joinToString("|") { it.toString() })
            append(";h=").append(habits.joinToString("|") { it.toString() })
        }
}

data class ImportFieldCompareResult(
    val matched: Boolean,
    val mismatches: List<String>,
)

object ImportIntegrityComparer {
    suspend fun snapshot(finance: FinanceRepository): ImportIntegritySnapshot =
        ImportIntegritySnapshot(
            accounts = finance.getAllAccounts(),
            transfers = finance.getAllTransfers(),
            transactions = finance.getAllTransactions(),
            goals = finance.getAllGoals(),
            contributions = finance.getAllContributions(),
            habits = finance.getAllVoiceHabits(),
        )

    fun same(
        a: ImportIntegritySnapshot,
        b: ImportIntegritySnapshot,
    ): Boolean = a == b

    fun compareValidatedToDb(
        validated: ValidatedPwaFinance,
        snap: ImportIntegritySnapshot,
    ): ImportFieldCompareResult {
        val mismatches = mutableListOf<String>()
        if (snap.accounts != validated.accounts) {
            mismatches += "счета: поля/порядок/ID не совпали"
        }
        if (snap.transfers != validated.transfers) {
            mismatches += "переводы: поля/порядок/ID не совпали"
        }
        if (snap.transactions != validated.transactions) {
            mismatches += "доходы/расходы: поля/порядок/ID не совпали"
        }
        if (snap.goals != validated.goals) {
            mismatches += "вклады/кредиты: поля/порядок/ID не совпали"
        }
        if (snap.contributions != validated.contributions) {
            mismatches += "пополнения/платежи: поля/порядок/ID не совпали"
        }
        val expectedHabits =
            when (val vh = validated.voiceHabits) {
                is VoiceHabitsParseResult.Present -> vh.habits
                else -> emptyList()
            }
        if (snap.habits != expectedHabits) {
            mismatches += "голосовые привычки: поля/порядок/ID не совпали"
        }
        // sourceIndex order explicit
        if (snap.transactions.map { it.sourceIndex } !=
            validated.transactions.map { it.sourceIndex }
        ) {
            mismatches += "порядок финансовых операций (sourceIndex) нарушен"
        }
        if (snap.habits.map { it.sourceIndex } != expectedHabits.map { it.sourceIndex }) {
            mismatches += "порядок голосовых привычек (sourceIndex) нарушен"
        }
        return ImportFieldCompareResult(mismatches.isEmpty(), mismatches)
    }
}

/** Named checkpoints inside [com.xappuep.familybudget.data.finance.FinanceRepository.replaceAllFinanceAndHabits]. */
object ImportWriteCheckpoint {
    const val AFTER_CLEAR = "after_clear"
    const val AFTER_ACCOUNTS = "after_accounts"
    const val AFTER_GOALS = "after_goals"
    const val AFTER_TRANSACTIONS = "after_transactions"
    const val AFTER_TRANSFERS = "after_transfers"
    const val AFTER_CONTRIBUTIONS = "after_contributions"
    const val BEFORE_HABITS = "before_habits"
    const val AFTER_HABITS = "after_habits"
    const val BEFORE_COMMIT = "before_commit"
}
