package com.xappuep.familybudget.data.voice

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update

@Dao
interface VoiceHabitDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: VoiceHabitEntity): Long

    @Update
    suspend fun update(entity: VoiceHabitEntity): Int

    @Query("SELECT * FROM voice_habits WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): VoiceHabitEntity?

    @Query("SELECT * FROM voice_habits WHERE normalizedPhrase = :normalized LIMIT 1")
    suspend fun getByNormalizedPhrase(normalized: String): VoiceHabitEntity?

    @Query("SELECT * FROM voice_habits ORDER BY sourceIndex ASC, id ASC")
    suspend fun getAll(): List<VoiceHabitEntity>

    @Query("SELECT COUNT(*) FROM voice_habits")
    suspend fun count(): Int

    @Query("DELETE FROM voice_habits WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("DELETE FROM voice_habits")
    suspend fun deleteAll(): Int
}
