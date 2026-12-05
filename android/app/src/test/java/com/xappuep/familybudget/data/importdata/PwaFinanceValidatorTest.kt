package com.xappuep.familybudget.data.importdata

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class PwaFinanceValidatorTest {
    @Test
    fun validV2_parsesAllFields_sourceIndex_andMoney() {
        val v = PwaFinanceValidator.validate(PwaStrictJson.parseText(PwaImportFixtures.VALID_V2))
        assertEquals(2, v.accounts.size)
        assertEquals(2, v.transfers.size)
        assertEquals(2, v.transactions.size)
        assertEquals(2, v.goals.size)
        assertEquals(2, v.contributions.size)
        assertEquals(100_000L, v.accounts[0].openingBalanceMinor)
        assertEquals(200_000L, v.transactions[0].amountMinor)
        assertEquals(25_050L, v.transactions[1].amountMinor)
        assertEquals(0, v.transfers[0].sourceIndex)
        assertEquals(1, v.transfers[1].sourceIndex)
        assertEquals(null, v.transfers[1].createdAt)
        assertEquals(12.5, v.goals[0].annualRate, 0.0)
        assertTrue(v.voiceHabits is VoiceHabitsParseResult.Absent)
        assertEquals(200_000L, v.moneySums.incomeMinor)
        assertEquals(25_050L, v.moneySums.expenseMinor)
        assertEquals(51_000L, v.moneySums.transfersMinor)
    }

    @Test
    fun voiceHabitsPresent_parsesMappings() {
        val v =
            PwaFinanceValidator.validate(
                PwaStrictJson.parseText(PwaImportFixtures.VALID_WITH_VOICE_HABITS),
            )
        val present = v.voiceHabits as VoiceHabitsParseResult.Present
        assertEquals(2, present.habits.size)
        assertEquals("лента", present.habits[0].normalizedPhrase)
        assertEquals(0, present.habits[0].sourceIndex)
        assertEquals(1, present.habits[1].sourceIndex)
    }

    @Test
    fun voiceHabitsEmpty() {
        val v =
            PwaFinanceValidator.validate(
                PwaStrictJson.parseText(PwaImportFixtures.VALID_WITH_EMPTY_VOICE_HABITS),
            )
        assertTrue(v.voiceHabits is VoiceHabitsParseResult.Empty)
    }

    @Test
    fun rejectCorruptVoiceHabits() {
        expectFail(PwaImportFixtures.withCorruptVoiceHabits())
    }

    @Test
    fun rejectVoiceHabitsNull() {
        expectFail(PwaImportFixtures.withVoiceHabitsNull())
    }

    @Test
    fun rejectDuplicateNormalizedPhrase() {
        expectFail(PwaImportFixtures.withDuplicateHabitNormalized())
    }

    @Test
    fun rejectSchemaV1() {
        expectFail(PwaImportFixtures.withVersion(1))
    }

    @Test
    fun rejectVersionSchemaMismatch() {
        expectFail(PwaImportFixtures.withVersionSchemaMismatch())
    }

    @Test
    fun rejectFractionalMoney() {
        expectFail(PwaImportFixtures.withFractionalAmount())
    }

    @Test
    fun rejectSafeIntegerOverflow() {
        expectFail(PwaImportFixtures.withSafeIntegerOverflow())
    }

    @Test
    fun rejectDuplicateIdInSection() {
        expectFail(PwaImportFixtures.withDuplicateIdInSection())
    }

    @Test
    fun rejectCrossTableDuplicateId() {
        expectFail(PwaImportFixtures.withCrossTableDuplicateId())
    }

    @Test
    fun rejectUnknownAccount_noFallback() {
        expectFail(PwaImportFixtures.withUnknownAccount())
    }

    @Test
    fun rejectUnknownGoal() {
        expectFail(PwaImportFixtures.withUnknownGoal())
    }

    @Test
    fun rejectSameAccountTransfer() {
        expectFail(PwaImportFixtures.withSameAccountTransfer())
    }

    @Test
    fun rejectBadDate() {
        expectFail(PwaImportFixtures.withBadDate())
    }

    @Test
    fun rejectCorruptMiddle() {
        expectFail(PwaImportFixtures.withCorruptMiddleTransaction())
    }

    @Test
    fun rejectDuplicateJsonKeys() {
        expectFail(PwaImportFixtures.withDuplicateJsonKey())
    }

    @Test
    fun rejectNotJson() {
        expectFail(PwaImportFixtures.withNotJson())
    }

    @Test
    fun rejectEmptyAccounts() {
        expectFail(PwaImportFixtures.withEmptyAccounts())
    }

    @Test
    fun rejectDuplicateHabitId() {
        expectFail(PwaImportFixtures.withDuplicateHabitId())
    }

    @Test
    fun rejectUnknownVoiceDictionaryVersion() {
        expectFail(PwaImportFixtures.withUnknownVoiceDictionaryVersion())
    }

    @Test
    fun altB_parsesOneHabit() {
        val v = PwaFinanceValidator.validate(PwaStrictJson.parseText(PwaImportFixtures.VALID_V2_ALT_B))
        assertEquals(1, v.accounts.size)
        assertEquals("acc-b1", v.accounts[0].id)
        val present = v.voiceHabits as VoiceHabitsParseResult.Present
        assertEquals(1, present.habits.size)
        assertEquals("habit-b", present.habits[0].id)
    }

    @Test
    fun rejectOversizedPayload() {
        val huge = ByteArray(PwaImportLimits.MAX_BYTES + 1) { '{'.code.toByte() }
        try {
            PwaStrictJson.parseUtf8(huge)
            fail("expected size reject")
        } catch (_: PwaImportException) {
            // ok
        }
    }

    /** Stage 10.2.9 owner fixture — must pass the same validator as APK 0.1.11 (12). */
    @Test
    fun extendedSynth1029_docsFixture_validatesFullPayload() {
        val text = readExtendedSynth1029()
        val v = PwaFinanceValidator.validate(PwaStrictJson.parseText(text))
        assertEquals(4, v.accounts.size)
        assertEquals(4, v.transfers.size)
        assertEquals(6, v.transactions.size)
        assertEquals(4, v.goals.size)
        assertEquals(5, v.contributions.size)
        assertEquals("", v.transfers[3].comment)
        assertEquals("2026-11-20T09:15:00.000Z", v.transfers[3].createdAt)
        assertEquals(12_350_000L, v.moneySums.incomeMinor)
        assertEquals(3_061_689L, v.moneySums.expenseMinor)
        assertEquals(6_125_000L, v.moneySums.transfersMinor)
        assertEquals(25_145_000L, v.moneySums.openingBalancesMinor)
        assertEquals(144_000_000L, v.moneySums.goalTargetsMinor)
        assertEquals(15_000_000L, v.moneySums.goalInitialMinor)
        assertEquals(8_050_000L, v.moneySums.contributionsMinor)
        val habits = v.voiceHabits as VoiceHabitsParseResult.Present
        assertEquals(4, habits.habits.size)
        assertEquals("пятерочка", habits.habits[0].normalizedPhrase)
        assertEquals("аптека 36 6", habits.habits[2].normalizedPhrase)
    }

    private fun readExtendedSynth1029(): String {
        val name = "SYNTH_extended_v2_for_1029.json"
        val relative =
            listOf(
                "docs/android/synth-fixtures/$name",
                "../docs/android/synth-fixtures/$name",
                "../../docs/android/synth-fixtures/$name",
                "android/../docs/android/synth-fixtures/$name",
            )
        val fromCwd = relative.map { java.io.File(it) }.firstOrNull { it.isFile }
        if (fromCwd != null) return fromCwd.readText(Charsets.UTF_8)
        var dir: java.io.File? = java.io.File(".").absoluteFile
        repeat(8) {
            val candidate = java.io.File(dir, "docs/android/synth-fixtures/$name")
            if (candidate.isFile) return candidate.readText(Charsets.UTF_8)
            dir = dir?.parentFile
        }
        error("SYNTH_extended_v2_for_1029.json not found; cwd=${java.io.File(".").absolutePath}")
    }

    private fun expectFail(json: String) {
        try {
            PwaFinanceValidator.validate(PwaStrictJson.parseText(json))
            fail("expected PwaImportException for: ${json.take(120)}")
        } catch (e: PwaImportException) {
            assertTrue(e.messageRu.isNotBlank())
        }
    }
}
