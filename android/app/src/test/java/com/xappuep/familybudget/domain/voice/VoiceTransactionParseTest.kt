package com.xappuep.familybudget.domain.voice

import com.xappuep.familybudget.ui.finance.QuickAddCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTransactionParseTest {
    private val accounts =
        listOf(
            VoiceAccountRef("a1", "Основной счёт"),
            VoiceAccountRef("a2", "Карта"),
            VoiceAccountRef("a3", "Наличные"),
            VoiceAccountRef("a4", "Тестовая карта"),
        )
    private val cats =
        VoiceCategories(
            expense = QuickAddCategories.expense,
            income = QuickAddCategories.income,
        )

    private fun ctx(
        preferred: String = "a1",
        habits: List<VoiceHabitRef> = emptyList(),
        today: String = "2026-12-06",
        accs: List<VoiceAccountRef> = accounts,
    ) = VoiceParseContext(
        accounts = accs,
        preferredAccountId = preferred,
        today = today,
        categories = cats,
        habits = habits,
    )

    @Test
    fun speechRecognizer_rubKop_abbreviated() {
        // Actual Redmi ASR transcript
        val r = VoiceTransactionParse.parse("потратил 350 руб 50 коп на продукты", ctx())
        assertEquals(35050L, r.amountMinor)
        assertEquals("350,50", VoiceTransactionParse.amountToFormString(r.amountMinor))
        assertEquals("expense", r.type)
        assertEquals("Продукты", r.category)
    }

    @Test
    fun amount_rubKop_fullWords() {
        val r = VoiceTransactionParse.parse("потратил 350 рублей 50 копеек на продукты", ctx())
        assertEquals(35050L, r.amountMinor)
    }

    @Test
    fun amount_rubKop_5_kopecks() {
        assertEquals(
            35005L,
            VoiceTransactionParse.parse("350 рублей 5 копеек", ctx()).amountMinor,
        )
        assertEquals(
            35005L,
            VoiceTransactionParse.parse("350 рублей 05 коп", ctx()).amountMinor,
        )
    }

    @Test
    fun amount_decimal_comma_and_dot() {
        assertEquals(
            35050L,
            VoiceTransactionParse.parse("350,50 рублей", ctx()).amountMinor,
        )
        assertEquals(
            35050L,
            VoiceTransactionParse.parse("350.50 руб", ctx()).amountMinor,
        )
    }

    @Test
    fun amount_whole_rubles() {
        assertEquals(
            35000L,
            VoiceTransactionParse.parse("350 рублей", ctx()).amountMinor,
        )
    }

    @Test
    fun amount_kop_only() {
        assertEquals(
            50L,
            VoiceTransactionParse.parse("50 копеек", ctx()).amountMinor,
        )
        assertEquals("0,50", VoiceTransactionParse.amountToFormString(50L))
    }

    @Test
    fun amount_words_rub_kop() {
        val r =
            VoiceTransactionParse.parse(
                "триста пятьдесят рублей пятьдесят копеек",
                ctx(),
            )
        assertEquals(35050L, r.amountMinor)
    }

    @Test
    fun amount_50_thousand() {
        val r = VoiceTransactionParse.parse("50 тысяч рублей", ctx())
        assertEquals(5_000_000L, r.amountMinor)
        assertEquals("50000,00", VoiceTransactionParse.amountToFormString(r.amountMinor))
    }

    @Test
    fun salary_category_wordform() {
        val r = VoiceTransactionParse.parse("Получил зарплату 50 тысяч рублей", ctx())
        assertEquals("income", r.type)
        assertEquals(5_000_000L, r.amountMinor)
        assertEquals("Зарплата", r.category)
        assertEquals("explicit", r.categorySource)
    }

    @Test
    fun products_prepositional() {
        val r = VoiceTransactionParse.parse("потратил 700 рублей на продукты", ctx())
        assertEquals("Продукты", r.category)
    }

    @Test
    fun taxi_alias() {
        val r = VoiceTransactionParse.parse("Вчера потратил 700 рублей на такси", ctx())
        assertEquals("Транспорт", r.category)
        assertEquals("2026-12-05", r.date)
    }

    @Test
    fun transfer_card_to_cash() {
        val r =
            VoiceTransactionParse.parse(
                "перевёл 500 руб с карты на наличные",
                ctx(),
            )
        assertEquals("transfer", r.type)
        assertEquals(50000L, r.amountMinor)
        assertEquals("a2", r.fromAccountId)
        assertEquals("a3", r.toAccountId)
        assertTrue(r.recognized.transferAccounts)
        assertNotEquals("expense", r.type)
    }

    @Test
    fun transfer_markers_variants() {
        for (phrase in listOf(
            "перевел 100 рублей с карты на наличные",
            "перевод 100 руб с карты на наличные",
            "перевести 100 рублей с карты на наличные",
        )) {
            val r = VoiceTransactionParse.parse(phrase, ctx())
            assertEquals(phrase, "transfer", r.type)
        }
    }

    @Test
    fun transfer_ambiguous_asks_manual() {
        val r =
            VoiceTransactionParse.parse(
                "перевёл 500 рублей",
                ctx(),
            )
        assertEquals("transfer", r.type)
        assertFalse(r.recognized.transferAccounts)
        assertTrue(r.warnings.any { it.contains("вручную") || it.contains("неясн") })
    }

    @Test
    fun lenta_unknown_without_habit() {
        val r = VoiceTransactionParse.parse("Лента 1800 рублей", ctx())
        assertEquals(180000L, r.amountMinor)
        assertEquals("", r.category)
    }

    @Test
    fun missingAmount() {
        val r = VoiceTransactionParse.parse("Потратил на продукты", ctx())
        assertNull(r.amountMinor)
    }

    @Test
    fun habit_still_used() {
        val habits = listOf(VoiceHabitRef("h1", "Лента", "лента", "Продукты"))
        val r = VoiceTransactionParse.parse("Лента 1800 рублей", ctx(habits = habits))
        assertEquals("Продукты", r.category)
        assertEquals("habit", r.categorySource)
    }
}
