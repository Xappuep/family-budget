package com.xappuep.familybudget.data.voice

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * PWA `voiceHabits.mappings[]` (dictionary version 1).
 * Stored in the same SQLCipher DB as finance. Not part of financial schemaVersion.
 */
@Entity(
    tableName = "voice_habits",
    indices = [
        Index(value = ["normalizedPhrase"], unique = true),
        Index(value = ["sourceIndex"]),
    ],
)
data class VoiceHabitEntity(
    @PrimaryKey val id: String,
    val phrase: String,
    val normalizedPhrase: String,
    val category: String,
    val createdAt: String,
    val updatedAt: String,
    /** Index in PWA `mappings` array (stable order / equal-length match tie-break). */
    val sourceIndex: Int,
)
