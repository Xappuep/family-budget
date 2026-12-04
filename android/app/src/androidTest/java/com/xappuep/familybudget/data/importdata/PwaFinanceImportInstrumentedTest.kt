package com.xappuep.familybudget.data.importdata

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xappuep.familybudget.data.secure.DatabaseKeyManager
import com.xappuep.familybudget.data.secure.DekContainerStore
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.KeystoreAesGcmProtector
import com.xappuep.familybudget.data.secure.SecureStoragePaths
import com.xappuep.familybudget.data.secure.StorageProbeEntity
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
            val importer = PwaFinanceImporter(finance)
            val result = importer.importText(PwaImportFixtures.VALID_V2)
            assertTrue(result is PwaImportResult.Success)
            val ok = result as PwaImportResult.Success
            assertEquals(2, ok.written.accounts)
            assertEquals(200_000L, ok.moneySums.incomeMinor)
            assertEquals(VoiceHabitsImportStatus.ABSENT, ok.voiceHabits)

            val txs = finance.getAllTransactions()
            assertEquals(listOf("tx-in", "tx-ex"), txs.map { it.id })
            assertEquals(listOf(0, 1), txs.map { it.sourceIndex })
            assertEquals(200_000L, txs[0].amountMinor)
            assertEquals(25_050L, txs[1].amountMinor)
            assertEquals("Анна", txs[0].member)
            assertEquals("Зарплата", txs[0].category)

            val transfers = finance.getAllTransfers()
            assertEquals(listOf("tr-1", "tr-2"), transfers.map { it.id })
            assertEquals(50_000L, transfers[0].amountMinor)

            val goals = finance.getAllGoals()
            assertEquals("deposit", goals[0].type)
            assertEquals(12.5, goals[0].annualRate, 0.0)

            val probe = p.withDatabase { it.storageProbeDao().getById("probe-keep") }
            assertNotNull(probe)
            assertEquals("CTRL", probe!!.marker)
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
            val importer = PwaFinanceImporter(finance)
            val result = importer.importText(PwaImportFixtures.withUnknownAccount())
            assertTrue(result is PwaImportResult.Failure)
            assertEquals(0, finance.counts().accounts)
            val probe = p.withDatabase { it.storageProbeDao().getById("probe-2") }
            assertEquals("CTRL2", probe!!.marker)
        }

    @Test
    fun rollbackOnWriteFailure_leavesEmptyFinance() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            val validated = PwaFinanceValidator.validate(PwaStrictJson.parseText(PwaImportFixtures.VALID_V2))
            // Force write failure: corrupt goal FK by emptying accounts list after validate — use incomplete replace
            try {
                finance.runInTransaction {
                    finance.insertAccount(validated.accounts[0])
                    error("intentional rollback")
                }
            } catch (_: IllegalStateException) {
                // expected
            }
            assertEquals(0, finance.counts().accounts)

            val importer = PwaFinanceImporter(finance)
            val ok = importer.importValidated(validated)
            assertTrue(ok is PwaImportResult.Success)
            assertEquals(2, finance.counts().accounts)
        }

    @Test
    fun globalIdAndSafeIntegerRejected() =
        runBlocking {
            val p = newProvider()
            p.open()
            val importer = PwaFinanceImporter(p.financeRepositoryOrNull()!!)
            assertTrue(importer.importText(PwaImportFixtures.withCrossTableDuplicateId()) is PwaImportResult.Failure)
            assertTrue(importer.importText(PwaImportFixtures.withSafeIntegerOverflow()) is PwaImportResult.Failure)
            assertEquals(0, p.financeRepositoryOrNull()!!.counts().transactions)
        }
}
