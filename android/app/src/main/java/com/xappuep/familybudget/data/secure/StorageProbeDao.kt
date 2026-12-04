package com.xappuep.familybudget.data.secure

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface StorageProbeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StorageProbeEntity): Long

    @Query("SELECT * FROM storage_probe WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): StorageProbeEntity?

    @Query("SELECT * FROM storage_probe ORDER BY createdAtEpochMs ASC")
    suspend fun getAll(): List<StorageProbeEntity>

    @Query("DELETE FROM storage_probe")
    suspend fun deleteAll(): Int

    @Query("SELECT COUNT(*) FROM storage_probe")
    suspend fun count(): Int
}
