package com.xappuep.familybudget.data.finance

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface AccountDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AccountEntity): Long

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AccountEntity?

    @Query("SELECT * FROM accounts ORDER BY sourceIndex ASC, id ASC")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun count(): Int

    @Query("DELETE FROM accounts")
    suspend fun deleteAll(): Int
}

@Dao
interface TransferDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: TransferEntity): Long

    @Query("SELECT * FROM transfers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransferEntity?

    @Query("SELECT * FROM transfers ORDER BY sourceIndex ASC, id ASC")
    suspend fun getAll(): List<TransferEntity>

    @Query("SELECT COUNT(*) FROM transfers")
    suspend fun count(): Int

    @Query("DELETE FROM transfers")
    suspend fun deleteAll(): Int
}

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: TransactionEntity): Long

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions ORDER BY sourceIndex ASC, id ASC")
    suspend fun getAll(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int

    @Query("DELETE FROM transactions")
    suspend fun deleteAll(): Int
}

@Dao
interface GoalDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: GoalEntity): Long

    @Query("SELECT * FROM goals WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): GoalEntity?

    @Query("SELECT * FROM goals ORDER BY sourceIndex ASC, id ASC")
    suspend fun getAll(): List<GoalEntity>

    @Query("SELECT COUNT(*) FROM goals")
    suspend fun count(): Int

    @Query("DELETE FROM goals")
    suspend fun deleteAll(): Int
}

@Dao
interface ContributionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: ContributionEntity): Long

    @Query("SELECT * FROM contributions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ContributionEntity?

    @Query(
        "SELECT * FROM contributions WHERE goalId = :goalId ORDER BY sourceIndex ASC, id ASC",
    )
    suspend fun getByGoalId(goalId: String): List<ContributionEntity>

    @Query("SELECT * FROM contributions ORDER BY sourceIndex ASC, id ASC")
    suspend fun getAll(): List<ContributionEntity>

    @Query("SELECT COUNT(*) FROM contributions")
    suspend fun count(): Int

    @Query("DELETE FROM contributions")
    suspend fun deleteAll(): Int
}
