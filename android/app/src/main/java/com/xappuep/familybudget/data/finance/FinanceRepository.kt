package com.xappuep.familybudget.data.finance

import androidx.room.withTransaction
import com.xappuep.familybudget.data.importdata.ImportWriteCheckpoint
import com.xappuep.familybudget.data.license.AlwaysAllowWriteGate
import com.xappuep.familybudget.data.license.FinancialWriteGate
import com.xappuep.familybudget.data.secure.EncryptedDatabase
import com.xappuep.familybudget.data.voice.VoiceHabitEntity

/**
 * Data-layer access to financial (+ voice habit) tables inside the encrypted Room DB.
 * Mutating finance/habit/import paths require [writeGate] (trial/licensed/owner).
 * [clearFinanceTablesOnly] stays allowed after trial expiry (view/export/delete).
 */
class FinanceRepository(
    private val db: EncryptedDatabase,
    private val writeGate: FinancialWriteGate = AlwaysAllowWriteGate,
) {
    private val accounts get() = db.accountDao()
    private val transfers get() = db.transferDao()
    private val transactions get() = db.transactionDao()
    private val goals get() = db.goalDao()
    private val contributions get() = db.contributionDao()
    private val voiceHabits get() = db.voiceHabitDao()

    private suspend fun requireWrite() = writeGate.requireWriteAccess()

    suspend fun insertAccount(entity: AccountEntity) {
        requireWrite()
        accounts.insert(entity)
    }

    suspend fun updateAccount(entity: AccountEntity) {
        requireWrite()
        require(accounts.getById(entity.id) != null) { "unknown account id=${entity.id}" }
        accounts.update(entity)
    }

    /**
     * @return null on success, Russian error message on guard failure.
     */
    suspend fun deleteAccountById(id: String): String? {
        requireWrite()
        val block =
            AccountDeletePolicy.blockReason(
                accountId = id,
                accountCount = accounts.count(),
                transactionAccountIds =
                    transactions.getAll().map { it.accountId },
                transferFromIds = transfers.getAll().map { it.fromAccountId },
                transferToIds = transfers.getAll().map { it.toAccountId },
                contributionAccountIds = contributions.getAll().map { it.accountId },
            )
        if (block != null) return AccountDeletePolicy.messageRu(block)
        if (accounts.getById(id) == null) return "Счёт не найден."
        accounts.deleteById(id)
        return null
    }

    suspend fun insertTransfer(entity: TransferEntity) {
        requireWrite()
        require(entity.fromAccountId != entity.toAccountId) {
            "transfer from/to must differ"
        }
        require(accounts.getById(entity.fromAccountId) != null) {
            "unknown fromAccountId=${entity.fromAccountId}"
        }
        require(accounts.getById(entity.toAccountId) != null) {
            "unknown toAccountId=${entity.toAccountId}"
        }
        transfers.insert(entity)
    }

    suspend fun updateTransfer(entity: TransferEntity) {
        requireWrite()
        require(entity.fromAccountId != entity.toAccountId) {
            "transfer from/to must differ"
        }
        require(accounts.getById(entity.fromAccountId) != null) {
            "unknown fromAccountId=${entity.fromAccountId}"
        }
        require(accounts.getById(entity.toAccountId) != null) {
            "unknown toAccountId=${entity.toAccountId}"
        }
        require(transfers.getById(entity.id) != null) { "unknown transfer id=${entity.id}" }
        transfers.update(entity)
    }

    suspend fun deleteTransferById(id: String): Boolean {
        requireWrite()
        if (transfers.getById(id) == null) return false
        transfers.deleteById(id)
        return true
    }

    suspend fun insertTransaction(entity: TransactionEntity) {
        requireWrite()
        require(entity.type == "income" || entity.type == "expense") {
            "invalid transaction type=${entity.type}"
        }
        require(accounts.getById(entity.accountId) != null) {
            "unknown accountId=${entity.accountId}"
        }
        transactions.insert(entity)
    }

    suspend fun updateTransaction(entity: TransactionEntity) {
        requireWrite()
        require(entity.type == "income" || entity.type == "expense") {
            "invalid transaction type=${entity.type}"
        }
        require(accounts.getById(entity.accountId) != null) {
            "unknown accountId=${entity.accountId}"
        }
        require(transactions.getById(entity.id) != null) {
            "unknown transaction id=${entity.id}"
        }
        transactions.update(entity)
    }

    suspend fun deleteTransactionById(id: String): Boolean {
        requireWrite()
        if (transactions.getById(id) == null) return false
        transactions.deleteById(id)
        return true
    }

    suspend fun insertGoal(entity: GoalEntity) {
        requireWrite()
        require(entity.type == "deposit" || entity.type == "credit") {
            "invalid goal type=${entity.type}"
        }
        goals.insert(entity)
    }

    suspend fun updateGoal(entity: GoalEntity) {
        requireWrite()
        require(entity.type == "deposit" || entity.type == "credit") {
            "invalid goal type=${entity.type}"
        }
        require(goals.getById(entity.id) != null) { "unknown goal id=${entity.id}" }
        goals.update(entity)
    }

    suspend fun deleteGoalById(id: String): String? {
        requireWrite()
        if (contributions.countForGoal(id) > 0) {
            return "Сначала удалите взносы по цели."
        }
        if (goals.getById(id) == null) return "Цель не найдена."
        goals.deleteById(id)
        return null
    }

    suspend fun insertContribution(entity: ContributionEntity) {
        requireWrite()
        require(goals.getById(entity.goalId) != null) {
            "unknown goalId=${entity.goalId}"
        }
        require(accounts.getById(entity.accountId) != null) {
            "unknown accountId=${entity.accountId}"
        }
        contributions.insert(entity)
    }

    suspend fun updateContribution(entity: ContributionEntity) {
        requireWrite()
        require(goals.getById(entity.goalId) != null) {
            "unknown goalId=${entity.goalId}"
        }
        require(accounts.getById(entity.accountId) != null) {
            "unknown accountId=${entity.accountId}"
        }
        require(contributions.getById(entity.id) != null) {
            "unknown contribution id=${entity.id}"
        }
        contributions.update(entity)
    }

    suspend fun deleteContributionById(id: String): Boolean {
        requireWrite()
        if (contributions.getById(id) == null) return false
        contributions.deleteById(id)
        return true
    }

    suspend fun insertVoiceHabit(entity: VoiceHabitEntity) {
        requireWrite()
        voiceHabits.insert(entity)
    }

    suspend fun updateVoiceHabit(entity: VoiceHabitEntity) {
        requireWrite()
        voiceHabits.update(entity)
    }

    suspend fun deleteVoiceHabitById(id: String): Boolean {
        requireWrite()
        if (voiceHabits.getById(id) == null) return false
        voiceHabits.deleteById(id)
        return true
    }

    /** Clears only the voice dictionary — never finance tables. */
    suspend fun clearVoiceHabitsOnly(): Int {
        requireWrite()
        return voiceHabits.deleteAll()
    }

    /**
     * Upsert by normalizedPhrase. Does not write finance operations.
     * @return upserted entity or null if rejected (generic / empty).
     */
    suspend fun upsertVoiceHabit(
        phrase: String,
        category: String,
        nowIso: String,
    ): VoiceHabitEntity? {
        requireWrite()
        val cleanPhrase = phrase.trim()
        val cleanCategory = category.trim()
        val normalized =
            com.xappuep.familybudget.data.voice.VoiceHabitPhraseNormalizer.normalize(cleanPhrase)
        if (cleanPhrase.isEmpty() || cleanCategory.isEmpty() || normalized.isEmpty()) return null
        if (com.xappuep.familybudget.domain.voice.VoiceHabitLogic.isGenericPhrase(normalized)) {
            return null
        }
        val existing = voiceHabits.getByNormalizedPhrase(normalized)
        return if (existing == null) {
            val created =
                VoiceHabitEntity(
                    id = "habit-${java.util.UUID.randomUUID()}",
                    phrase = cleanPhrase,
                    normalizedPhrase = normalized,
                    category = cleanCategory,
                    createdAt = nowIso,
                    updatedAt = nowIso,
                    sourceIndex = voiceHabits.count(),
                )
            voiceHabits.insert(created)
            created
        } else {
            val updated =
                existing.copy(
                    phrase = cleanPhrase,
                    category = cleanCategory,
                    updatedAt = nowIso,
                )
            voiceHabits.update(updated)
            updated
        }
    }

    suspend fun <T> runInTransaction(block: suspend () -> T): T = db.withTransaction(block)

    suspend fun getAccount(id: String) = accounts.getById(id)

    suspend fun getTransfer(id: String) = transfers.getById(id)

    suspend fun getTransaction(id: String) = transactions.getById(id)

    suspend fun getGoal(id: String) = goals.getById(id)

    suspend fun getContribution(id: String) = contributions.getById(id)

    suspend fun contributionsForGoal(goalId: String) = contributions.getByGoalId(goalId)

    suspend fun voiceHabitCount() = voiceHabits.count()

    suspend fun getAllVoiceHabits() = voiceHabits.getAll()

    suspend fun counts(): FinanceCounts =
        FinanceCounts(
            accounts = accounts.count(),
            transfers = transfers.count(),
            transactions = transactions.count(),
            goals = goals.count(),
            contributions = contributions.count(),
            voiceHabits = voiceHabits.count(),
        )

    suspend fun getAllAccounts() = accounts.getAll()

    suspend fun getAllTransfers() = transfers.getAll()

    suspend fun getAllTransactions() = transactions.getAll()

    suspend fun getAllGoals() = goals.getAll()

    suspend fun getAllContributions() = contributions.getAll()

    /**
     * Wipe finance tables only. Keeps voice_habits, storage_probe controls, DEK, theme,
     * Installation ID, trial clocks, and license proofs.
     * Allowed after trial expiry (delete/export path).
     */
    suspend fun clearFinanceTablesOnly() {
        db.withTransaction {
            contributions.deleteAll()
            transfers.deleteAll()
            transactions.deleteAll()
            goals.deleteAll()
            accounts.deleteAll()
        }
    }

    /**
     * Atomic replace of finance + voice habits for **isolated synthetic** import only.
     * User Replace of non-empty production DB is forbidden until 10.12.
     *
     * [onCheckpoint] is optional (debug/instrumented integrity tests). Production/Release
     * import paths never pass a fault injector. Checkpoints run inside the Room transaction.
     */
    suspend fun replaceAllFinanceAndHabits(
        accountsIn: List<AccountEntity>,
        transfersIn: List<TransferEntity>,
        transactionsIn: List<TransactionEntity>,
        goalsIn: List<GoalEntity>,
        contributionsIn: List<ContributionEntity>,
        habitsIn: List<VoiceHabitEntity>,
        clearHabits: Boolean,
        onCheckpoint: ((String) -> Unit)? = null,
    ) {
        requireWrite()
        db.withTransaction {
            contributions.deleteAll()
            transfers.deleteAll()
            transactions.deleteAll()
            goals.deleteAll()
            accounts.deleteAll()
            if (clearHabits) {
                voiceHabits.deleteAll()
            }
            onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_CLEAR)
            accountsIn.forEach { accounts.insert(it) }
            onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_ACCOUNTS)
            goalsIn.forEach {
                require(it.type == "deposit" || it.type == "credit") {
                    "invalid goal type=${it.type}"
                }
                goals.insert(it)
            }
            onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_GOALS)
            transactionsIn.forEach {
                require(it.type == "income" || it.type == "expense") {
                    "invalid transaction type=${it.type}"
                }
                transactions.insert(it)
            }
            onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_TRANSACTIONS)
            transfersIn.forEach { transfers.insert(it) }
            onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_TRANSFERS)
            contributionsIn.forEach { contributions.insert(it) }
            onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_CONTRIBUTIONS)
            if (clearHabits) {
                onCheckpoint?.invoke(ImportWriteCheckpoint.BEFORE_HABITS)
                habitsIn.forEach { voiceHabits.insert(it) }
                onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_HABITS)
            }
            onCheckpoint?.invoke(ImportWriteCheckpoint.BEFORE_COMMIT)
        }
    }
}

data class FinanceCounts(
    val accounts: Int,
    val transfers: Int,
    val transactions: Int,
    val goals: Int,
    val contributions: Int,
    val voiceHabits: Int = 0,
)
