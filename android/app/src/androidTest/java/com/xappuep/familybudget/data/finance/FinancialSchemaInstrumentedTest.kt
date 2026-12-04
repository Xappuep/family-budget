package com.xappuep.familybudget.data.finance

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.xappuep.familybudget.data.secure.DatabaseKeyManager
import com.xappuep.familybudget.data.secure.DekContainerStore
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.FailClosedOpenHelperFactory
import com.xappuep.familybudget.data.secure.KeystoreAesGcmProtector
import com.xappuep.familybudget.data.secure.SecureStoragePaths
import com.xappuep.familybudget.data.secure.StorageProbeEntity
import java.security.KeyStore
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Synthetic finance schema tests on encrypted Room (isolated namespace).
 * Does not touch production secure_storage / Keystore alias.
 */
@RunWith(AndroidJUnit4::class)
class FinancialSchemaInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val namespace = "fin_${UUID.randomUUID().toString().replace("-", "").take(12)}"
    private val alias = "fb_fin_test_$namespace"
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
            if (this@FinancialSchemaInstrumentedTest::provider.isInitialized) {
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
    fun createAllEntities_roundTripAllFields_moneyAsLong() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            val createdAt = "2026-12-04T12:00:00.000Z"

            finance.insertAccount(
                AccountEntity("acc-1", "Основной", 1_500_00L, createdAt, 0),
            )
            finance.insertAccount(
                AccountEntity("acc-2", "Накопления", 0L, createdAt, 1),
            )
            finance.insertTransaction(
                TransactionEntity(
                    id = "tx-1",
                    date = "2026-12-01",
                    type = "income",
                    amountMinor = 10_000_00L,
                    accountId = "acc-1",
                    category = "Зарплата",
                    member = "Анна",
                    comment = "ноябрь",
                    createdAt = createdAt,
                    sourceIndex = 0,
                ),
            )
            finance.insertTransaction(
                TransactionEntity(
                    id = "tx-2",
                    date = "2026-12-02",
                    type = "expense",
                    amountMinor = 250_50L,
                    accountId = "acc-1",
                    category = "Продукты",
                    member = "",
                    comment = "",
                    createdAt = null,
                    sourceIndex = 1,
                ),
            )
            finance.insertTransfer(
                TransferEntity(
                    id = "tr-1",
                    date = "2026-12-03",
                    fromAccountId = "acc-1",
                    toAccountId = "acc-2",
                    amountMinor = 1_000_00L,
                    comment = "перевод",
                    createdAt = createdAt,
                    sourceIndex = 0,
                ),
            )
            finance.insertGoal(
                GoalEntity(
                    id = "goal-d1",
                    type = "deposit",
                    name = "Вклад",
                    targetMinor = 100_000_00L,
                    initialAmountMinor = 5_000_00L,
                    deadline = "2027-12-01",
                    comment = "банк",
                    openedAt = "2026-01-01",
                    balanceAsOf = "2026-12-01",
                    capitalization = "monthly",
                    annualRate = 12.5,
                    createdAt = createdAt,
                    sourceIndex = 0,
                ),
            )
            finance.insertGoal(
                GoalEntity(
                    id = "goal-c1",
                    type = "credit",
                    name = "Кредит",
                    targetMinor = 50_000_00L,
                    initialAmountMinor = 0L,
                    deadline = "2028-01-01",
                    comment = "",
                    openedAt = "2026-06-01",
                    balanceAsOf = "2026-06-01",
                    capitalization = "monthly",
                    annualRate = 9.0,
                    createdAt = createdAt,
                    sourceIndex = 1,
                ),
            )
            finance.insertContribution(
                ContributionEntity(
                    id = "c-1",
                    goalId = "goal-d1",
                    accountId = "acc-1",
                    date = "2026-12-04",
                    amountMinor = 500_00L,
                    source = "премия",
                    comment = "пополнение",
                    createdAt = createdAt,
                    sourceIndex = 0,
                ),
            )

            assertEquals(1_500_00L, finance.getAccount("acc-1")!!.openingBalanceMinor)
            assertEquals(0, finance.getAccount("acc-1")!!.sourceIndex)
            assertEquals(10_000_00L, finance.getTransaction("tx-1")!!.amountMinor)
            assertEquals("Анна", finance.getTransaction("tx-1")!!.member)
            assertEquals(1, finance.getTransaction("tx-2")!!.sourceIndex)
            assertEquals(1_000_00L, finance.getTransfer("tr-1")!!.amountMinor)
            assertEquals(12.5, finance.getGoal("goal-d1")!!.annualRate, 0.0)
            assertEquals(500_00L, finance.getContribution("c-1")!!.amountMinor)
            assertEquals(1, finance.contributionsForGoal("goal-d1").size)
            assertEquals(
                FinanceCounts(2, 1, 2, 2, 1),
                finance.counts(),
            )
        }

    @Test
    fun boundaryMoney_andRejectBadFk() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            finance.insertAccount(AccountEntity("a", "A", Long.MAX_VALUE, null, 0))
            assertEquals(Long.MAX_VALUE, finance.getAccount("a")!!.openingBalanceMinor)

            try {
                finance.insertTransaction(
                    TransactionEntity(
                        id = "bad",
                        date = "2026-01-01",
                        type = "expense",
                        amountMinor = 1L,
                        accountId = "missing",
                        category = "x",
                        member = "",
                        comment = "",
                        createdAt = null,
                        sourceIndex = 0,
                    ),
                )
                fail("expected unknown account rejection")
            } catch (_: IllegalArgumentException) {
                // expected
            }

            try {
                finance.insertTransfer(
                    TransferEntity(
                        id = "bad-tr",
                        date = "2026-01-01",
                        fromAccountId = "a",
                        toAccountId = "a",
                        amountMinor = 1L,
                        comment = "",
                        createdAt = null,
                        sourceIndex = 0,
                    ),
                )
                fail("expected same-account rejection")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }

    @Test
    fun uniqueIdAbort_andTransactionRollback() =
        runBlocking {
            val p = newProvider()
            p.open()
            val finance = p.financeRepositoryOrNull()!!
            finance.insertAccount(AccountEntity("u1", "One", 0L, null, 0))
            try {
                finance.insertAccount(AccountEntity("u1", "Dup", 0L, null, 1))
                fail("expected unique abort")
            } catch (_: Exception) {
                // Room ABORT
            }

            try {
                finance.runInTransaction {
                    finance.insertAccount(AccountEntity("u2", "Two", 0L, null, 1))
                    error("intentional rollback")
                }
                fail("expected rollback")
            } catch (_: IllegalStateException) {
                // expected
            }
            assertNull(finance.getAccount("u2"))
        }

    /**
     * Creates a real Room **v1** encrypted DB (probe only), then opens via product
     * provider so [FinanceMigrations.MIGRATION_1_2] and [FinanceMigrations.MIGRATION_2_3]
     * run. Not a fresh v3 create.
     */
    @Test
    fun migrationPreservesProbe_andReopen() =
        runBlocking {
            val paths = SecureStoragePaths(context, testNamespace = namespace)
            val protector = KeystoreAesGcmProtector(alias = alias)
            val store = DekContainerStore(paths)
            val keys = DatabaseKeyManager(paths, protector, store)
            val passphrase = keys.obtainSqlCipherPassphrase()

            System.loadLibrary("sqlcipher")
            val factory = FailClosedOpenHelperFactory(passphrase)
            val helper =
                factory.create(
                    androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                        .name(paths.databaseFile.absolutePath)
                        .callback(
                            object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(1) {
                                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                                    db.execSQL(
                                        """
                                        CREATE TABLE IF NOT EXISTS `storage_probe` (
                                          `id` TEXT NOT NULL,
                                          `marker` TEXT NOT NULL,
                                          `payload` TEXT NOT NULL,
                                          `createdAtEpochMs` INTEGER NOT NULL,
                                          PRIMARY KEY(`id`)
                                        )
                                        """.trimIndent(),
                                    )
                                    db.execSQL(
                                        "CREATE TABLE IF NOT EXISTS room_master_table " +
                                            "(id INTEGER PRIMARY KEY,identity_hash TEXT)",
                                    )
                                    // identityHash from EncryptedDatabase/1.json
                                    db.execSQL(
                                        "INSERT OR REPLACE INTO room_master_table " +
                                            "(id,identity_hash) VALUES(42, " +
                                            "'c15548beced546cccdca1607256d2d7a')",
                                    )
                                }

                                override fun onUpgrade(
                                    db: androidx.sqlite.db.SupportSQLiteDatabase,
                                    oldVersion: Int,
                                    newVersion: Int,
                                ) = Unit
                            },
                        )
                        .build(),
                )
            val v1Db = helper.writableDatabase
            assertEquals(1, v1Db.version)
            v1Db.execSQL(
                "INSERT INTO storage_probe (id, marker, payload, createdAtEpochMs) " +
                    "VALUES ('probe-1', 'FB_CTRL', 'keep', 1)",
            )
            // Prove finance tables do not exist at v1.
            v1Db.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='accounts'",
            ).use { c ->
                assertFalse(c.moveToFirst())
            }
            helper.close()
            passphrase.fill(0)

            val p = EncryptedDatabaseProvider(
                context = context,
                paths = paths,
                protector = protector,
                containerStore = store,
                keyManager = keys,
            ).also { provider = it }
            p.open()

            val probe = p.withDatabase { it.storageProbeDao().getById("probe-1") }
            assertNotNull(probe)
            assertEquals("FB_CTRL", probe!!.marker)

            val finance = p.financeRepositoryOrNull()!!
            finance.insertAccount(AccountEntity("m1", "Mig", 42L, null, 0))
            assertEquals(42L, finance.getAccount("m1")!!.openingBalanceMinor)
            assertEquals(0, finance.getAccount("m1")!!.sourceIndex)
            assertTrue(p.cipherVersionOrNull()!!.isNotBlank())

            p.withDatabase { db ->
                db.openHelper.writableDatabase.query("PRAGMA user_version").use { c ->
                    assertTrue(c.moveToFirst())
                    assertEquals(4, c.getInt(0))
                }
            }
        }
}
