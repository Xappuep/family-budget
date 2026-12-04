package com.xappuep.familybudget.data.importdata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
// assertFalse used by date + fingerprint tests

class ImportWizardUnitTest {
    private val validV2: String =
        """
        {
          "application": "Семейный бюджет",
          "version": 2,
          "exportedAt": "2026-12-04T18:00:00.000Z",
          "data": {
            "schemaVersion": 2,
            "accounts": [
              {"id": "acc-main", "name": "Основной", "openingBalance": 100000},
              {"id": "acc-save", "name": "Накопления", "openingBalance": 0, "createdAt": "2026-01-01T00:00:00.000Z"}
            ],
            "transfers": [
              {"id": "tr-1", "date": "2026-11-01", "fromAccountId": "acc-main", "toAccountId": "acc-save", "amount": 50000, "comment": "перевод"}
            ],
            "transactions": [
              {"id": "tx-in", "date": "2026-11-01", "type": "income", "amount": 200000, "accountId": "acc-main", "category": "Зарплата", "member": "Анна", "comment": "ноябрь"},
              {"id": "tx-ex", "date": "2026-11-01", "type": "expense", "amount": 25050, "accountId": "acc-main", "category": "Продукты", "member": "", "comment": ""}
            ],
            "goals": [
              {"id": "g-dep", "type": "deposit", "name": "Вклад", "target": 1000000, "initialAmount": 100000, "deadline": "2027-12-01", "comment": "банк", "openedAt": "2026-01-01", "balanceAsOf": "2026-11-01", "capitalization": "monthly", "annualRate": 12.5}
            ],
            "contributions": [
              {"id": "c-1", "goalId": "g-dep", "accountId": "acc-main", "date": "2026-11-01", "amount": 10000, "source": "премия", "comment": "пополнение"}
            ]
          }
        }
        """.trimIndent()

    private val withHabits: String =
        validV2.replace(
            "\n}",
            """,
  "voiceHabits": {
    "version": 1,
    "mappings": [
      {
        "id": "habit-1",
        "phrase": "Лента",
        "normalizedPhrase": "лента",
        "category": "Продукты",
        "createdAt": "2026-01-15T10:00:00.000Z",
        "updatedAt": "2026-01-15T10:00:00.000Z"
      }
    ]
  }
}
""",
        )

    @Test
    fun moneyFormat_longKopecks_noDouble() {
        assertEquals("0,00 ₽", ImportMoneyFormat.formatMinor(0))
        assertEquals("2 000,00 ₽", ImportMoneyFormat.formatMinor(200_000))
        assertEquals("250,50 ₽", ImportMoneyFormat.formatMinor(25_050))
        assertEquals("510,00 ₽", ImportMoneyFormat.formatMinor(51_000))
        assertEquals("-1,01 ₽", ImportMoneyFormat.formatMinor(-101))
    }

    @Test
    fun russian_plural_records() {
        assertEquals("1 запись", ImportDisplayFormat.formatRecordCount(1))
        assertEquals("2 записи", ImportDisplayFormat.formatRecordCount(2))
        assertEquals("5 записей", ImportDisplayFormat.formatRecordCount(5))
        assertEquals("12 записей", ImportDisplayFormat.formatRecordCount(12))
        assertEquals("21 запись", ImportDisplayFormat.formatRecordCount(21))
        assertEquals("22 записи", ImportDisplayFormat.formatRecordCount(22))
    }

    @Test
    fun date_format_device_zone_readable() {
        val s = ImportDisplayFormat.formatInstant("2026-12-04T20:06:00.000Z")
        assertTrue(s.contains("04.12.2026"))
        assertTrue(s.contains(","))
        assertFalse(s.contains("T"))
    }

    @Test
    fun utf8_rejects_invalid() {
        val bad = byteArrayOf(0xC3.toByte(), 0x28)
        assertTrue(ImportFileReader.decodeStrictUtf8(bad) != null)
        assertTrue(ImportFileReader.decodeStrictUtf8("ok".toByteArray()) == null)
    }

    @Test
    fun preview_counts_and_voice_absent() {
        val v = PwaFinanceImporter.validateStatic(validV2.toByteArray(Charsets.UTF_8))
        val p = buildPreview("synth.json", v, "fp")
        assertTrue(p.validationOk)
        assertEquals(2, p.counts.accounts)
        assertEquals(1, p.counts.income)
        assertEquals(1, p.counts.expense)
        assertEquals(1, p.counts.transfers)
        assertEquals(1, p.counts.deposits)
        assertEquals(0, p.counts.credits)
        assertEquals(VoiceHabitsPreviewStatus.ABSENT, p.voiceHabitsStatus)
        assertEquals(200_000L, p.incomeMinor)
        assertEquals(25_050L, p.expenseMinor)
        assertEquals(50_000L, p.transfersMinor)
    }

    @Test
    fun preview_voice_present() {
        val v = PwaFinanceImporter.validateStatic(withHabits.toByteArray(Charsets.UTF_8))
        val p = buildPreview("h.json", v, "fp2")
        assertEquals(VoiceHabitsPreviewStatus.PRESENT, p.voiceHabitsStatus)
        assertEquals(1, p.voiceHabitsCount)
    }

    @Test
    fun schemaVersion1_message_mentions_pwa() {
        val v1 =
            validV2
                .replace("\"version\": 2", "\"version\": 1")
                .replace("\"schemaVersion\": 2", "\"schemaVersion\": 1")
        try {
            PwaFinanceImporter.validateStatic(v1.toByteArray(Charsets.UTF_8))
            assertTrue("expected throw", false)
        } catch (e: PwaImportException) {
            assertTrue(e.messageRu.contains("актуальной"))
        }
    }

    @Test
    fun fingerprint_changes_with_content() {
        val a = ImportWizardService.sha256Hex(validV2.toByteArray())
        val b = ImportWizardService.sha256Hex(withHabits.toByteArray())
        assertFalse(a == b)
        assertEquals(64, a.length)
    }

    @Test
    fun replacePolicy_failure_message() {
        val f = ImportReplacePolicy.failureForbidden()
        assertTrue(f.messageRu.contains("запрещена"))
        assertEquals("policy", f.section)
    }

    @Test
    fun corrupt_voice_rejects_before_preview() {
        val corrupt =
            validV2.replace(
                "\n}",
                ",\n  \"voiceHabits\": { \"version\": 1, \"mappings\": [{\"id\":\"h1\"}] }\n}",
            )
        try {
            PwaFinanceImporter.validateStatic(corrupt.toByteArray(Charsets.UTF_8))
            assertTrue("expected corrupt throw", false)
        } catch (e: PwaImportException) {
            assertEquals("voiceHabits", e.section)
        }
    }
}
