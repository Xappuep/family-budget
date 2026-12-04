package com.xappuep.familybudget.data.voice

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface VoiceHabitDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: VoiceHabitEntity): Long

    @Query("SELECT * FROM voice_habits WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): VoiceHabitEntity?

    @Query("SELECT * FROM voice_habits ORDER BY sourceIndex ASC, id ASC")
    suspend fun getAll(): List<VoiceHabitEntity>

    @Query("SELECT COUNT(*) FROM voice_habits")
    suspend fun count(): Int

    @Query("DELETE FROM voice_habits")
    suspend fun deleteAll(): Int
}
