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

    private fun expectFail(json: String) {
        try {
            PwaFinanceValidator.validate(PwaStrictJson.parseText(json))
            fail("expected PwaImportException for: ${json.take(120)}")
        } catch (e: PwaImportException) {
            assertTrue(e.messageRu.isNotBlank())
        }
    }
}
