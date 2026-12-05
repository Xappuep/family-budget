package com.xappuep.familybudget.data.finance

import androidx.room.withTransaction
import com.xappuep.familybudget.data.importdata.ImportWriteCheckpoint
import com.xappuep.familybudget.data.secure.EncryptedDatabase
import com.xappuep.familybudget.data.voice.VoiceHabitEntity

/**
 * Data-layer access to financial (+ voice habit) tables inside the encrypted Room DB.
 */
class FinanceRepository(
    private val db: EncryptedDatabase,
) {
    private val accounts get() = db.accountDao()
    private val transfers get() = db.transferDao()
    private val transactions get() = db.transactionDao()
    private val goals get() = db.goalDao()
    private val contributions get() = db.contributionDao()
    private val voiceHabits get() = db.voiceHabitDao()

    suspend fun insertAccount(entity: AccountEntity) = accounts.insert(entity)

    suspend fun insertTransfer(entity: TransferEntity) {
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

    suspend fun insertTransaction(entity: TransactionEntity) {
        require(entity.type == "income" || entity.type == "expense") {
            "invalid transaction type=${entity.type}"
        }
        require(accounts.getById(entity.accountId) != null) {
            "unknown accountId=${entity.accountId}"
        }
        transactions.insert(entity)
    }

    suspend fun insertGoal(entity: GoalEntity) {
        require(entity.type == "deposit" || entity.type == "credit") {
            "invalid goal type=${entity.type}"
        }
        goals.insert(entity)
    }

    suspend fun insertContribution(entity: ContributionEntity) {
        require(goals.getById(entity.goalId) != null) {
            "unknown goalId=${entity.goalId}"
        }
        require(accounts.getById(entity.accountId) != null) {
            "unknown accountId=${entity.accountId}"
        }
        contributions.insert(entity)
    }

    suspend fun insertVoiceHabit(entity: VoiceHabitEntity) = voiceHabits.insert(entity)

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
            goalsIn.forEach { insertGoal(it) }
            onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_GOALS)
            transactionsIn.forEach { insertTransaction(it) }
            onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_TRANSACTIONS)
            transfersIn.forEach { insertTransfer(it) }
            onCheckpoint?.invoke(ImportWriteCheckpoint.AFTER_TRANSFERS)
            contributionsIn.forEach { insertContribution(it) }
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
