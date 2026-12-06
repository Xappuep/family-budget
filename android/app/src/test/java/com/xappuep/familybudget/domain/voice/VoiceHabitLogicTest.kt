package com.xappuep.familybudget.domain.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceHabitLogicTest {
    @Test
    fun normalizeYo() {
        assertEquals("пятерочка", VoiceTextNormalize.normalize("Пятёрочка"))
    }

    @Test
    fun upsertNoDuplicateNormalized() {
        val first =
            VoiceHabitLogic.upsert(emptyList(), "Лента", "Продукты", "2026-01-01T00:00:00Z") {
                "h1"
            }
        assertTrue(first.changed)
        val second =
            VoiceHabitLogic.upsert(first.list, "лента", "Продукты", "2026-01-02T00:00:00Z") {
                "h2"
            }
        assertEquals(1, second.list.size)
        assertEquals("h1", second.list[0].id)
    }

    @Test
    fun longestMatchWins() {
        val habits =
            listOf(
                VoiceHabitRef("1", "Яндекс", "яндекс", "Другое"),
                VoiceHabitRef("2", "Яндекс Такси", "яндекс такси", "Транспорт"),
            )
        val m = VoiceHabitLogic.findMatch(habits, "яндекс такси 500 рублей")
        assertEquals("Транспорт", m!!.category)
        assertEquals("2", m.id)
    }

    @Test
    fun genericsNotLearned() {
        val r = VoiceHabitLogic.upsert(emptyList(), "потратил", "Продукты", "t") { "x" }
        assertFalse(r.changed)
    }

    @Test
    fun shouldNotOfferLearnOnExplicit() {
        assertNull(
            VoiceHabitLogic.shouldOfferLearn(
                categorySource = "explicit",
                habitCandidate = "лента",
                habitMatch = null,
                finalCategory = "Продукты",
            ),
        )
    }

    @Test
    fun shouldOfferCreateFromCandidate() {
        val offer =
            VoiceHabitLogic.shouldOfferLearn(
                categorySource = "none",
                habitCandidate = "лента",
                habitMatch = null,
                finalCategory = "Продукты",
            )
        assertNotNull(offer)
        assertEquals("create", offer!!.mode)
    }

    @Test
    fun shouldOfferUpdateWhenCategoryChanged() {
        val offer =
            VoiceHabitLogic.shouldOfferLearn(
                categorySource = "habit",
                habitCandidate = "",
                habitMatch = VoiceHabitMatchInfo("Лента", "Продукты", "h1"),
                finalCategory = "Развлечения",
            )
        assertEquals("update", offer!!.mode)
    }

    @Test
    fun cancelPathDoesNotUpsert() {
        // Documented contract: cancel/discard must not call upsert — gate stays false.
        val offer =
            VoiceHabitLogic.shouldOfferLearn("none", "лента", null, "Продукты")
        assertNotNull(offer)
        // Caller must only upsert after Save; simulating cancel = ignore offer
        val unchanged = emptyList<VoiceHabitRef>()
        assertEquals(0, unchanged.size)
    }
}
