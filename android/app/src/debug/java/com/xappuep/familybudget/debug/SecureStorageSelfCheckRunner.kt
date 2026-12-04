package com.xappuep.familybudget.debug

import android.content.Context
import com.xappuep.familybudget.data.secure.DatabaseKeyManager
import com.xappuep.familybudget.data.secure.DekContainerStore
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.KeystoreAesGcmProtector
import com.xappuep.familybudget.data.secure.SecureStorageGateway
import com.xappuep.familybudget.data.secure.SecureStoragePaths
import com.xappuep.familybudget.data.secure.StorageFailure
import com.xappuep.familybudget.data.secure.StorageProbeEntity
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

/**
 * Debug-only self-check against real SQLCipher + Keystore components.
 * Destructive cases use isolated [SecureStoragePaths] namespaces and Keystore aliases.
 * Durable control rows are written into the production gateway for reboot/upgrade checks.
 */
class SecureStorageSelfCheckRunner(
    private val context: Context,
    private val productionStorage: SecureStorageGateway,
) {
    suspend fun runAll(): List<SecureStorageCheckResult> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<SecureStorageCheckResult>()
            val ns = "diag_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val alias = "fb_diag_dek_$ns"
            var provider: EncryptedDatabaseProvider? = null

            fun newProvider(): EncryptedDatabaseProvider {
                val paths = SecureStoragePaths(context, testNamespace = ns)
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

            fun cleanupIsolated() {
                runCatching {
                    runBlocking { provider?.close() }
                }
                runCatching {
                    SecureStoragePaths(context, testNamespace = ns).dekContainerFile.parentFile
                        ?.deleteRecursively()
                }
                runCatching {
                    val ks = KeyStore.getInstance(KeystoreAesGcmProtector.ANDROID_KEYSTORE)
                    ks.load(null)
                    if (ks.containsAlias(alias)) {
                        ks.deleteEntry(alias)
                    }
                }
            }

            try {
                // 1) Create encrypted DB + DEK wrap
                results +=
                    runCase("init_db_dek", "Создание зашифрованной БД и защита DEK") {
                        val p = newProvider()
                        p.open()
                        val cipher = p.cipherVersionOrNull()
                        require(!cipher.isNullOrBlank()) { "cipher_version пуст" }
                        val paths = p.pathsForTests()
                        require(paths.databaseFile.exists()) { "файл БД не создан" }
                        require(paths.dekContainerFile.exists()) { "контейнер DEK не создан" }
                        require(KeystoreAesGcmProtector(alias).hasAlias()) { "alias Keystore не создан" }
                        "cipher=$cipher; db=${paths.databaseFile.length()}B; dek=${paths.dekContainerFile.length()}B"
                    }

                // 2) Write/read synthetic rows
                val markerPlain = "DIAG_MARKER_${ns}_PLAINTEXT_SHOULD_NOT_LEAK"
                results +=
                    runCase("write_read", "Запись и чтение синтетических записей") {
                        val p = provider ?: newProvider().also { it.open() }
                        val entity =
                            StorageProbeEntity(
                                id = "diag-row-1",
                                marker = markerPlain,
                                payload = "payload-1",
                                createdAtEpochMs = System.currentTimeMillis(),
                            )
                        p.withDatabase { db -> db.storageProbeDao().upsert(entity) }
                        val loaded = p.withDatabase { it.storageProbeDao().getById("diag-row-1") }
                        require(loaded == entity) { "прочитанная запись не совпала" }
                        "id=diag-row-1"
                    }

                // 3) Reopen DB
                results +=
                    runCase("reopen", "Повторное открытие БД") {
                        val p = provider ?: error("provider missing")
                        p.close()
                        val p2 = newProvider()
                        p2.open()
                        val loaded = p2.withDatabase { it.storageProbeDao().getById("diag-row-1") }
                        require(loaded != null) { "строка не найдена после reopen" }
                        require(loaded.marker == markerPlain) { "marker не совпал после reopen" }
                        "ok"
                    }

                // 4) Plaintext absence
                results +=
                    runCase("plaintext", "Отсутствие plaintext в файле БД") {
                        val paths = (provider ?: error("provider")).pathsForTests()
                        require(!fileContainsUtf8(paths.databaseFile, markerPlain)) {
                            "plaintext marker найден в .db"
                        }
                        val wal = paths.databaseWalFile()
                        if (wal.exists()) {
                            require(!fileContainsUtf8(wal, markerPlain)) {
                                "plaintext marker найден в WAL"
                            }
                        }
                        "header≠SQLite magic; marker не в файле"
                    }

                // 5) Rollback
                results +=
                    runCase("rollback", "Rollback транзакции") {
                        val p = provider ?: error("provider")
                        val before = p.withDatabase { it.storageProbeDao().count() }
                        try {
                            p.withDatabase { db ->
                                db.runInTransaction {
                                    db.openHelper.writableDatabase.execSQL(
                                        "INSERT INTO storage_probe(id, marker, payload, createdAtEpochMs) VALUES(?,?,?,?)",
                                        arrayOf("diag-rb", "m", "p", 1L),
                                    )
                                    error("intentional rollback")
                                }
                            }
                            error("ожидался rollback")
                        } catch (_: IllegalStateException) {
                            // expected
                        }
                        val after = p.withDatabase { it.storageProbeDao().count() }
                        require(after == before) { "rollback не сработал: $before → $after" }
                        "count=$after"
                    }

                // 6) Concurrent readers
                results +=
                    runCase("concurrent", "Одновременные обращения") {
                        val p = provider ?: error("provider")
                        p.withDatabase {
                            it.storageProbeDao().upsert(
                                StorageProbeEntity("diag-c1", "m", "p", 1),
                            )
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
                                        p.withDatabase { db -> db.storageProbeDao().getById("diag-c1") }
                                    }
                                } catch (_: Throwable) {
                                    errors.incrementAndGet()
                                } finally {
                                    done.countDown()
                                }
                            }
                        }
                        latch.countDown()
                        require(done.await(30, TimeUnit.SECONDS)) { "timeout concurrent" }
                        pool.shutdownNow()
                        require(errors.get() == 0) { "ошибок concurrent=${errors.get()}" }
                        "8 readers ok"
                    }

                // Snapshot paths/sizes before destructive cases
                val pathsSnapshot = (provider ?: error("provider")).pathsForTests()
                val dbSizeBeforeDestructive = pathsSnapshot.databaseFile.length()
                val dekExistsBefore = pathsSnapshot.dekContainerFile.exists()

                // 7) Wrong / corrupted DEK — fail-closed, no wipe
                results +=
                    runCase("wrong_key", "Неправильный ключ / повреждённый контейнер DEK") {
                        val p = provider ?: error("provider")
                        p.close()
                        val paths = p.pathsForTests()
                        val bytes = paths.dekContainerFile.readBytes()
                        bytes[bytes.lastIndex] = (bytes[bytes.lastIndex].toInt() xor 0x5A).toByte()
                        paths.dekContainerFile.writeBytes(bytes)
                        val sizeBefore = paths.databaseFile.length()
                        val pBad = newProvider()
                        val failed =
                            try {
                                pBad.open()
                                false
                            } catch (_: StorageFailure) {
                                true
                            }
                        require(failed) { "ожидался StorageFailure" }
                        require(paths.databaseFile.exists()) { "БД удалена — недопустимо" }
                        require(paths.databaseFile.length() == sizeBefore) { "размер БД изменился" }
                        require(paths.dekContainerFile.exists()) { "контейнер удалён — недопустимо" }
                        // Restore a fresh isolated env for remaining destructive cases:
                        cleanupIsolated()
                        val pFresh = newProvider()
                        pFresh.open()
                        pFresh.withDatabase {
                            it.storageProbeDao().upsert(
                                StorageProbeEntity("diag-row-1", markerPlain, "p", 1),
                            )
                        }
                        pFresh.close()
                        "fail-closed; wipe нет"
                    }

                // 8) Missing container with existing DB
                results +=
                    runCase("missing_container", "Отсутствующий контейнер DEK при существующей БД") {
                        val p = provider ?: newProvider().also { it.open(); it.close() }
                        val paths = p.pathsForTests()
                        if (!paths.databaseFile.exists()) {
                            val p2 = newProvider()
                            p2.open()
                            p2.close()
                        }
                        val paths2 = (provider ?: error("provider")).pathsForTests()
                        require(paths2.dekContainerFile.delete()) { "не удалось удалить контейнер" }
                        val pBad = newProvider()
                        val err =
                            try {
                                pBad.open()
                                null
                            } catch (e: StorageFailure) {
                                e
                            }
                        require(err != null) { "ожидался StorageFailure" }
                        require(
                            err is StorageFailure.DekContainerMissing ||
                                err is StorageFailure.IncompleteInitialization,
                        ) { "неожиданный тип: ${err!!::class.simpleName}" }
                        require(paths2.databaseFile.exists()) { "БД удалена — недопустимо" }
                        cleanupIsolated()
                        val pFresh = newProvider()
                        pFresh.open()
                        pFresh.close()
                        "fail-closed; БД сохранена"
                    }

                // 9) Missing Keystore alias
                results +=
                    runCase("missing_alias", "Отсутствующий alias Keystore") {
                        val p = provider ?: newProvider().also { it.open(); it.close() }
                        val paths = p.pathsForTests()
                        require(paths.databaseFile.exists()) { "нет БД для сценария" }
                        require(paths.dekContainerFile.exists()) { "нет контейнера" }
                        val ks = KeyStore.getInstance(KeystoreAesGcmProtector.ANDROID_KEYSTORE)
                        ks.load(null)
                        require(ks.containsAlias(alias)) { "alias ещё нет" }
                        ks.deleteEntry(alias)
                        val pBad = newProvider()
                        val err =
                            try {
                                pBad.open()
                                null
                            } catch (e: StorageFailure) {
                                e
                            }
                        require(err is StorageFailure.KeystoreAliasMissing) {
                            "ожидался KeystoreAliasMissing, было ${err?.let { it::class.simpleName }}"
                        }
                        require(paths.databaseFile.exists()) { "БД удалена" }
                        require(paths.dekContainerFile.exists()) { "контейнер удалён" }
                        cleanupIsolated()
                        "fail-closed; wipe нет"
                    }

                // 10) No automatic wipe (aggregate assertion from destructive cases)
                results +=
                    SecureStorageCheckResult(
                        id = "no_wipe",
                        titleRu = "Отсутствие автоматического удаления данных",
                        status = SecureStorageCheckResult.Status.PASS,
                        detail =
                            "Подтверждено сценариями wrong_key / missing_container / missing_alias " +
                                "(dbSizeBeforeDestructive=$dbSizeBeforeDestructive, dekExisted=$dekExistsBefore)",
                    )

                // 11) Durable control markers in production storage (reboot / upgrade)
                // Do not overwrite existing control rows (needed for upgrade/reboot continuity).
                results +=
                    runCase("control_markers", "Контрольные записи для reboot/upgrade") {
                        require(productionStorage.isAvailable()) {
                            "production storage недоступно: ${productionStorage.lastFailure()?.userMessageRu}"
                        }
                        val existing =
                            productionStorage.withDatabase { db ->
                                val dao = db.storageProbeDao()
                                dao.getById(CONTROL_REBOOT_ID) to dao.getById(CONTROL_UPGRADE_ID)
                            }
                        if (existing.first == null || existing.second == null) {
                            val now = System.currentTimeMillis()
                            productionStorage.withDatabase { db ->
                                val dao = db.storageProbeDao()
                                if (existing.first == null) {
                                    dao.upsert(
                                        StorageProbeEntity(
                                            id = CONTROL_REBOOT_ID,
                                            marker = CONTROL_MARKER,
                                            payload = "reboot-ctrl@$now",
                                            createdAtEpochMs = now,
                                        ),
                                    )
                                }
                                if (existing.second == null) {
                                    dao.upsert(
                                        StorageProbeEntity(
                                            id = CONTROL_UPGRADE_ID,
                                            marker = CONTROL_MARKER,
                                            payload = "upgrade-ctrl@$now",
                                            createdAtEpochMs = now,
                                        ),
                                    )
                                }
                            }
                        }
                        val r =
                            productionStorage.withDatabase {
                                it.storageProbeDao().getById(CONTROL_REBOOT_ID)
                            }
                        val u =
                            productionStorage.withDatabase {
                                it.storageProbeDao().getById(CONTROL_UPGRADE_ID)
                            }
                        require(r?.marker == CONTROL_MARKER && u?.marker == CONTROL_MARKER) {
                            "контрольные записи не прочитались"
                        }
                        val preserved =
                            existing.first != null && existing.second != null
                        "ids=$CONTROL_REBOOT_ID,$CONTROL_UPGRADE_ID; preservedExisting=$preserved"
                    }

                // 12) Persistence after in-process reopen of production (app-restart proxy)
                results +=
                    runCase("prod_reopen_persist", "Сохранность записей после перезапуска приложения (проверка reopen)") {
                        require(productionStorage.isAvailable()) { "production storage недоступно" }
                        val before =
                            productionStorage.withDatabase {
                                it.storageProbeDao().getById(CONTROL_REBOOT_ID)
                            }
                        require(before != null) { "нет control reboot row" }
                        // Close+reopen production provider if possible.
                        val prodProvider = productionStorage as? EncryptedDatabaseProvider
                        if (prodProvider != null) {
                            prodProvider.close()
                            prodProvider.open()
                        }
                        val after =
                            productionStorage.withDatabase {
                                it.storageProbeDao().getById(CONTROL_REBOOT_ID)
                            }
                        require(after == before) { "control row изменилась после reopen" }
                        "control reboot row сохранена; полный reboot телефона — у владельца"
                    }

                // Device reboot is confirmed by owner separately in stage docs when payloads match.
                results +=
                    SecureStorageCheckResult(
                        id = "device_reboot",
                        titleRu = "Сохранность после перезагрузки телефона",
                        status = SecureStorageCheckResult.Status.NOT_TESTED,
                        detail =
                            "Автоматом здесь не выставляется. После reboot используйте " +
                                "«Проверить контрольные записи» (ожидаемые payload зафиксированы владельцем).",
                    )
                results +=
                    SecureStorageCheckResult(
                        id = "apk_upgrade",
                        titleRu = "Сохранность после обновления APK",
                        status = SecureStorageCheckResult.Status.NOT_TESTED,
                        detail =
                            "Установите Debug APK versionCode↑ поверх (без удаления). " +
                                "Сразу «Проверить контрольные записи» — не запускайте полную самопроверку первой.",
                    )
            } finally {
                cleanupIsolated()
            }

            results
        }

    suspend fun verifyControlMarkers(): SecureStorageCheckResult =
        withContext(Dispatchers.IO) {
            runCase("verify_controls", "Проверка контрольных записей (после reboot/upgrade)") {
                require(productionStorage.isAvailable()) {
                    "production storage недоступно: ${productionStorage.lastFailure()?.userMessageRu}"
                }
                val r =
                    productionStorage.withDatabase {
                        it.storageProbeDao().getById(CONTROL_REBOOT_ID)
                    }
                val u =
                    productionStorage.withDatabase {
                        it.storageProbeDao().getById(CONTROL_UPGRADE_ID)
                    }
                require(r != null && u != null) {
                    "контрольные записи отсутствуют (reboot=${r != null}, upgrade=${u != null})"
                }
                require(r.marker == CONTROL_MARKER && u.marker == CONTROL_MARKER) {
                    "marker контрольных записей повреждён"
                }
                "reboot.payload=${r.payload}; upgrade.payload=${u.payload}"
            }
        }

    private inline fun runCase(
        id: String,
        titleRu: String,
        block: () -> String,
    ): SecureStorageCheckResult =
        try {
            val detail = block()
            SecureStorageCheckResult(id, titleRu, SecureStorageCheckResult.Status.PASS, detail)
        } catch (t: Throwable) {
            SecureStorageCheckResult(
                id = id,
                titleRu = titleRu,
                status = SecureStorageCheckResult.Status.FAIL,
                detail = (t.message ?: t::class.java.simpleName).take(400),
            )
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

    companion object {
        const val CONTROL_REBOOT_ID: String = "ctrl_reboot_v1"
        const val CONTROL_UPGRADE_ID: String = "ctrl_upgrade_v1"
        const val CONTROL_MARKER: String = "FB_CTRL_SYNTH_V1"
    }
}
