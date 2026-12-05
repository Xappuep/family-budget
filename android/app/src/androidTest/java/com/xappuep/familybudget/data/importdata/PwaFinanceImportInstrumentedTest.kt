package com.xappuep.familybudget.data.importdata

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xappuep.familybudget.data.secure.DatabaseKeyManager
import com.xappuep.familybudget.data.secure.DekContainerStore
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.KeystoreAesGcmProtector
import com.xappuep.familybudget.data.secure.SecureStoragePaths
import com.xappuep.familybudget.data.secure.StorageProbeEntity
import com.xappuep.familybudget.data.voice.VoiceHabitEntity
import java.security.KeyStore
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PwaFinanceImportInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val namespace = "imp_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    private val alias = "fb_imp_test_$namespace"
    private lateinit var provider: EncryptedDatabaseProvider

    private fun newProvider(): EncryptedDatabaseProvider {
        val paths = SecureStoragePaths(context, testNamespace = namespace)
        val protector = KeystoreAesGcmProtector(alias = alias)
        val store = DekContainerStore(paths)
        val keys = DatabaseKeyManager(paths, protector, store)
        return EncryptedDatabaseProvider(
            context = context,
            paths = paths,
            protector = protector,
            containerStore = store,
            keyManager = keys,
        ).also { provider = it }
    }

    @After
    fun tearDown() {
        runBlocking {
            if (this@PwaFinanceImportInstrumentedTest::provider.isInitialized) {
                provider.close()
            }
        }
        runCatching {
            SecureStoragePaths(context, testNamespace = namespace).dekContainerFile.parentFile
                ?.deleteRecursively()
        }
        runCatching {
            val ks = KeyStore.getInstance(KeystoreAesGcmProtector.ANDROID_KEYSTORE)
            ks.load(null)
            if (ks.containsAlias(alias)) ks.deleteEntry(alias)
        }
    }

    @Test
    fun importValid_fieldByField_andOrderBySourceIndex() =
        runBlocking {
            val p = newProvider()
            p.open()
            p.withDatabase {
                it.storageProbeDao().upsert(StorageProbeEntity("probe-keep", "CTRL", "x", 1L))
            }
            val finance = p.financeRepositoryOrNull()!!
            val importer = PwaFinanceImporter(finance, syntheticPaths = p.pathsForTests())
            val result = importer.importText(PwaImportFixtures.VALID_V2)
            assertTrue(result is PwaImportResult.Success)
            val ok = result as PwaImportResult.Success
            assertEquals(2, ok.written.accounts)
            assertEquals(200_000L, ok.moneySums.incomeMinor)
            assertEquals(VoiceHabitsOutcome.ABSENT, ok.voiceHabitsOutcome)

            val txs = finance.getAllTransactions()
            assertEquals(listOf("tx-in", "tx-ex"), txs.map { it.id })
            assertEquals(listOf(0, 1), txs.map { it.sourceIndex })
            assertEquals(200_000L, txs[0].amountMinor)
            assertEquals(25_050L, txs[1].amountMinor)

            val probe = p.withDatabase { it.storageProbeDao().getById("probe-keep") }
            assertNotNull(probe)
            assertEquals("CTRL", probe!!.marker)
        }

    @Test
    fun importFinanceAndHabits_atomic_andOrder() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            val importer = PwaFinanceImporter(finance, syntheticPaths = p.pathsForTests())
            val result = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
            assertTrue(result is PwaImportResult.Success)
            val ok = result as PwaImportResult.Success
            assertEquals(VoiceHabitsOutcome.IMPORTED, ok.voiceHabitsOutcome)
            assertEquals(2, ok.voiceHabitsImported)
            val habits = finance.getAllVoiceHabits()
            assertEquals(listOf("habit-1", "habit-2"), habits.map { it.id })
            assertEquals(listOf(0, 1), habits.map { it.sourceIndex })
            assertEquals("Продукты", habits[0].category)
            assertEquals("2026-02-01T12:00:00.000Z", habits[1].createdAt)
        }

    @Test
    fun corruptHabits_rejectsWithoutWritingFinance() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            val importer = PwaFinanceImporter(finance, syntheticPaths = p.pathsForTests())
            val result = importer.importText(PwaImportFixtures.withCorruptVoiceHabits())
            assertTrue(result is PwaImportResult.Failure)
            assertEquals(0, finance.counts().accounts)
            assertEquals(0, finance.voiceHabitCount())
        }

    @Test
    fun absentWithExistingHabits_requiresConfirm_thenClears() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            finance.replaceAllFinanceAndHabits(
                accountsIn = emptyList(),
                transfersIn = emptyList(),
                transactionsIn = emptyList(),
                goalsIn = emptyList(),
                contributionsIn = emptyList(),
                habitsIn =
                    listOf(
                        VoiceHabitEntity(
                            "old",
                            "Old",
                            "old",
                            "Cat",
                            "2026-01-01T00:00:00.000Z",
                            "2026-01-01T00:00:00.000Z",
                            0,
                        ),
                    ),
                clearHabits = true,
            )
            assertEquals(1, finance.voiceHabitCount())
            val importer = PwaFinanceImporter(finance, syntheticPaths = p.pathsForTests())
            val cancelled = importer.importText(PwaImportFixtures.VALID_V2)
            assertTrue(cancelled is PwaImportResult.Failure)
            assertEquals(
                VoiceHabitsOutcome.IMPORT_CANCELLED,
                (cancelled as PwaImportResult.Failure).voiceHabitsOutcome,
            )
            assertEquals(1, finance.voiceHabitCount())

            val cleared =
                importer.importText(
                    PwaImportFixtures.VALID_V2,
                    PwaImportOptions(confirmClearHabitsWhenAbsent = true),
                )
            assertTrue(cleared is PwaImportResult.Success)
            assertEquals(
                VoiceHabitsOutcome.ABSENT_WITH_EXISTING_CLEARED,
                (cleared as PwaImportResult.Success).voiceHabitsOutcome,
            )
            assertEquals(0, finance.voiceHabitCount())
            assertEquals(2, finance.counts().accounts)
        }

    @Test
    fun rollbackOnHabitWriteFailure_afterFinanceStarted() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            val validated =
                PwaFinanceValidator.validate(
                    PwaStrictJson.parseText(PwaImportFixtures.VALID_WITH_VOICE_HABITS),
                )
            val present = validated.voiceHabits as VoiceHabitsParseResult.Present
            val dupNorm =
                present.habits[1].copy(
                    id = "habit-x",
                    normalizedPhrase = present.habits[0].normalizedPhrase,
                    phrase = present.habits[0].phrase,
                )
            try {
                finance.replaceAllFinanceAndHabits(
                    accountsIn = validated.accounts,
                    transfersIn = validated.transfers,
                    transactionsIn = validated.transactions,
                    goalsIn = validated.goals,
                    contributionsIn = validated.contributions,
                    habitsIn = listOf(present.habits[0], dupNorm),
                    clearHabits = true,
                )
            } catch (_: Exception) {
                // unique index / abort expected
            }
            // After failed transaction, finance must not be partially committed
            assertEquals(0, finance.counts().accounts)
            assertEquals(0, finance.voiceHabitCount())
        }

    @Test
    fun rollbackAtWriteCheckpoints_restoresFullSnapshot() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            val importer = PwaFinanceImporter(finance, syntheticPaths = p.pathsForTests())
            assertTrue(importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS) is PwaImportResult.Success)
            val before = ImportIntegrityComparer.snapshot(finance)
            val validated =
                PwaFinanceValidator.validate(
                    PwaStrictJson.parseText(PwaImportFixtures.VALID_V2_ALT_B),
                )
            val present = validated.voiceHabits as VoiceHabitsParseResult.Present
            for (point in
                listOf(
                    ImportWriteCheckpoint.AFTER_CLEAR,
                    ImportWriteCheckpoint.AFTER_ACCOUNTS,
                    ImportWriteCheckpoint.AFTER_TRANSACTIONS,
                    ImportWriteCheckpoint.BEFORE_HABITS,
                    ImportWriteCheckpoint.BEFORE_COMMIT,
                )) {
                var threw = false
                try {
                    finance.replaceAllFinanceAndHabits(
                        accountsIn = validated.accounts,
                        transfersIn = validated.transfers,
                        transactionsIn = validated.transactions,
                        goalsIn = validated.goals,
                        contributionsIn = validated.contributions,
                        habitsIn = present.habits,
                        clearHabits = true,
                        onCheckpoint = { if (it == point) error("fault@$point") },
                    )
                } catch (_: Exception) {
                    threw = true
                }
                assertTrue("expected throw at $point", threw)
                assertTrue(
                    "rollback at $point",
                    ImportIntegrityComparer.same(before, ImportIntegrityComparer.snapshot(finance)),
                )
            }
        }

    @Test
    fun fieldByField_compareValidatedToDb() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            val importer = PwaFinanceImporter(finance, syntheticPaths = p.pathsForTests())
            assertTrue(
                importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS) is PwaImportResult.Success,
            )
            val validated =
                PwaFinanceValidator.validate(
                    PwaStrictJson.parseText(PwaImportFixtures.VALID_WITH_VOICE_HABITS),
                )
            val cmp =
                ImportIntegrityComparer.compareValidatedToDb(
                    validated,
                    ImportIntegrityComparer.snapshot(finance),
                )
            assertTrue(cmp.mismatches.toString(), cmp.matched)
        }

    @Test
    fun rejectBadJson_doesNotWrite_probeIntact() =
        runBlocking {
            val p = newProvider()
            p.open()
            p.withDatabase {
                it.storageProbeDao().upsert(StorageProbeEntity("probe-2", "CTRL2", "y", 2L))
            }
            val finance = p.financeRepositoryOrNull()!!
            val importer = PwaFinanceImporter(finance, syntheticPaths = p.pathsForTests())
            val result = importer.importText(PwaImportFixtures.withUnknownAccount())
            assertTrue(result is PwaImportResult.Failure)
            assertEquals(0, finance.counts().accounts)
            val probe = p.withDatabase { it.storageProbeDao().getById("probe-2") }
            assertEquals("CTRL2", probe!!.marker)
        }

    @Test
    fun globalIdAndSafeIntegerRejected() =
        runBlocking {
            val p = newProvider()
            p.open()
            val importer = PwaFinanceImporter(p.financeRepositoryOrNull()!!, syntheticPaths = p.pathsForTests())
            assertTrue(
                importer.importText(PwaImportFixtures.withCrossTableDuplicateId()) is
                    PwaImportResult.Failure,
            )
            assertTrue(
                importer.importText(PwaImportFixtures.withSafeIntegerOverflow()) is
                    PwaImportResult.Failure,
            )
            assertEquals(0, p.financeRepositoryOrNull()!!.counts().transactions)
        }
}
