package com.xappuep.familybudget.data.secure

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Destructive / isolation tests use unique Keystore aliases and no_backup namespaces.
 * They must never touch the production alias or production secure_storage path.
 */
@RunWith(AndroidJUnit4::class)
class EncryptedStorageInstrumentedTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val namespace = "t_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    private val alias = "fb_test_dek_$namespace"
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
            if (this@EncryptedStorageInstrumentedTest::provider.isInitialized) {
                provider.close()
            }
        }
        // Leave files for forensic assertions in individual tests when needed; clean namespace dir.
        runCatching {
            SecureStoragePaths(context, testNamespace = namespace).dekContainerFile.parentFile
                ?.deleteRecursively()
        }
    }

    @Test
    fun firstInit_writeRead_reopen_persistsRows() =
        runBlocking {
            val p = newProvider()
            p.open()
            val cipher = p.cipherVersionOrNull()
            assertNotNull(cipher)
            assertTrue(cipher!!.isNotBlank())

            val marker = "SYNTH_MARKER_${namespace}_PLAINTEXT_SHOULD_NOT_LEAK"
            val entity =
                StorageProbeEntity(
                    id = "row-1",
                    marker = marker,
                    payload = "payload-1",
                    createdAtEpochMs = 1L,
                )
            p.withDatabase { db -> db.storageProbeDao().upsert(entity) }
            p.close()

            val p2 = newProvider()
            p2.open()
            val loaded = p2.withDatabase { it.storageProbeDao().getById("row-1") }
            assertEquals(entity, loaded)
            assertFalse(
                "DB file must not contain plaintext marker",
                fileContainsUtf8(p2.pathsForTests().databaseFile, marker),
            )
            val wal = p2.pathsForTests().databaseWalFile()
            if (wal.exists()) {
                assertFalse(fileContainsUtf8(wal, marker))
            }
        }

    @Test
    fun wrongPassphrase_failsClosed_withoutDeletingDb() =
        runBlocking {
            val p = newProvider()
            p.open()
            p.withDatabase {
                it.storageProbeDao().upsert(
                    StorageProbeEntity("w1", "m", "p", 1),
                )
            }
            p.close()

            val paths = p.pathsForTests()
            assertTrue(paths.databaseFile.exists())
            assertTrue(paths.dekContainerFile.exists())
            val sizeBefore = paths.databaseFile.length()

            // Corrupt DEK container ciphertext to force unwrap/open failure path without wiping.
            val bytes = paths.dekContainerFile.readBytes()
            bytes[bytes.lastIndex] = (bytes[bytes.lastIndex].toInt() xor 0x5A).toByte()
            paths.dekContainerFile.writeBytes(bytes)

            val pBad = newProvider()
            try {
                pBad.open()
                fail("expected StorageFailure")
            } catch (_: StorageFailure) {
                // expected fail-closed
            }
            assertTrue(paths.databaseFile.exists())
            assertEquals(sizeBefore, paths.databaseFile.length())
            assertTrue(paths.dekContainerFile.exists())
        }

    @Test
    fun missingContainerWithExistingDb_failsClosed() =
        runBlocking {
            val p = newProvider()
            p.open()
            p.withDatabase {
                it.storageProbeDao().upsert(StorageProbeEntity("x", "m", "p", 1))
            }
            p.close()
            val paths = p.pathsForTests()
            assertTrue(paths.dekContainerFile.delete())
            val p2 = newProvider()
            try {
                p2.open()
                fail("expected missing container failure")
            } catch (e: StorageFailure) {
                assertTrue(
                    e is StorageFailure.DekContainerMissing ||
                        e is StorageFailure.IncompleteInitialization,
                )
            }
            assertTrue(paths.databaseFile.exists())
        }

    @Test
    fun rollback_doesNotPersistIntentionalFailureRow() =
        runBlocking {
            val p = newProvider()
            p.open()
            try {
                p.withDatabase { db ->
                    db.runInTransaction {
                        // Blocking DAO helpers are not generated; use SQL inside transaction.
                        db.openHelper.writableDatabase.execSQL(
                            "INSERT INTO storage_probe(id, marker, payload, createdAtEpochMs) VALUES(?,?,?,?)",
                            arrayOf("rb", "m", "p", 1L),
                        )
                        error("intentional rollback")
                    }
                }
                fail("expected rollback")
            } catch (_: IllegalStateException) {
                // expected
            }
            val count = p.withDatabase { it.storageProbeDao().count() }
            assertEquals(0, count)
        }

    @Test
    fun concurrentReaders_doNotCrash() =
        runBlocking {
            val p = newProvider()
            p.open()
            p.withDatabase {
                it.storageProbeDao().upsert(StorageProbeEntity("c1", "m", "p", 1))
            }
            val latch = CountDownLatch(1)
            val done = CountDownLatch(8)
            val errors = AtomicInteger(0)
            val pool = Executors.newFixedThreadPool(4)
            repeat(8) {
                pool.execute {
                    try {
                        latch.await(5, TimeUnit.SECONDS)
                        runBlocking {
                            p.withDatabase { db -> db.storageProbeDao().getById("c1") }
                        }
                    } catch (_: Throwable) {
                        errors.incrementAndGet()
                    } finally {
                        done.countDown()
                    }
                }
            }
            latch.countDown()
            assertTrue(done.await(30, TimeUnit.SECONDS))
            pool.shutdownNow()
            assertEquals(0, errors.get())
        }

    private fun fileContainsUtf8(
        file: java.io.File,
        needle: String,
    ): Boolean {
        if (!file.exists()) return false
        val hay = file.readBytes()
        val n = needle.toByteArray(Charsets.UTF_8)
        outer@ for (i in 0..hay.size - n.size) {
            for (j in n.indices) {
                if (hay[i + j] != n[j]) continue@outer
            }
            return true
        }
        return false
    }
}
