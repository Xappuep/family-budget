package com.xappuep.familybudget.domain.finance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyAmountParseTest {
    @Test
    fun parses_russian_comma_once_to_kopecks() {
        assertEquals(
            MoneyAmountParse.Result.Ok(12345L),
            MoneyAmountParse.parseToMinor("123,45"),
        )
        assertEquals(
            MoneyAmountParse.Result.Ok(200_000L),
            MoneyAmountParse.parseToMinor("2 000"),
        )
        assertEquals(
            MoneyAmountParse.Result.Ok(25050L),
            MoneyAmountParse.parseToMinor("250,50"),
        )
        assertEquals(
            MoneyAmountParse.Result.Ok(100L),
            MoneyAmountParse.parseToMinor("1"),
        )
    }

    @Test
    fun rejects_zero_negative_and_bad() {
        assertTrue(MoneyAmountParse.parseToMinor("0") is MoneyAmountParse.Result.Err)
        assertTrue(MoneyAmountParse.parseToMinor("-10") is MoneyAmountParse.Result.Err)
        assertTrue(MoneyAmountParse.parseToMinor("") is MoneyAmountParse.Result.Err)
        assertTrue(MoneyAmountParse.parseToMinor("1,234") is MoneyAmountParse.Result.Err)
        assertTrue(MoneyAmountParse.parseToMinor("1.2.3") is MoneyAmountParse.Result.Err)
    }
}
