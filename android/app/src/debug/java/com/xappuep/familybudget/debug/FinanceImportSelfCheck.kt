package com.xappuep.familybudget.debug

import android.content.Context
import com.xappuep.familybudget.data.importdata.PwaFinanceImporter
import com.xappuep.familybudget.data.importdata.PwaImportFixtures
import com.xappuep.familybudget.data.importdata.PwaImportResult
import com.xappuep.familybudget.data.importdata.VoiceHabitsImportStatus
import com.xappuep.familybudget.data.secure.DatabaseKeyManager
import com.xappuep.familybudget.data.secure.DekContainerStore
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.KeystoreAesGcmProtector
import com.xappuep.familybudget.data.secure.SecureStorageGateway
import com.xappuep.familybudget.data.secure.SecureStoragePaths
import com.xappuep.familybudget.data.secure.StorageProbeEntity
import java.security.KeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Debug-only JSON import smoke on an **isolated** encrypted DB (not production finance tables).
 */
class FinanceImportSelfCheck(
    private val context: Context,
    private val productionStorage: SecureStorageGateway,
) {
    suspend fun run(): List<SecureStorageCheckResult> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<SecureStorageCheckResult>()
            val ns = "diag_imp_${System.currentTimeMillis()}"
            val alias = "fb_diag_imp_$ns"
            val paths = SecureStoragePaths(context, testNamespace = ns)
            val protector = KeystoreAesGcmProtector(alias = alias)
            val store = DekContainerStore(paths)
            val keys = DatabaseKeyManager(paths, protector, store)
            val provider =
                EncryptedDatabaseProvider(
                    context = context,
                    paths = paths,
                    protector = protector,
                    containerStore = store,
                    keyManager = keys,
                )

            suspend fun case(
                id: String,
                title: String,
                block: suspend () -> String,
            ): SecureStorageCheckResult =
                try {
                    SecureStorageCheckResult(id, title, SecureStorageCheckResult.Status.PASS, block())
                } catch (t: Throwable) {
                    SecureStorageCheckResult(
                        id,
                        title,
                        SecureStorageCheckResult.Status.FAIL,
                        (t.message ?: t::class.java.simpleName).take(400),
                    )
                }

            try {
                provider.open()
                provider.withDatabase {
                    it.storageProbeDao().upsert(
                        StorageProbeEntity("diag-imp-probe", "KEEP", "import-diag", 1L),
                    )
                }
                val finance = provider.financeRepositoryOrNull()!!
                val importer = PwaFinanceImporter(finance)

                results +=
                    case("imp_ok", "Успешный импорт + поля/копейки/порядок") {
                        val r = importer.importText(PwaImportFixtures.VALID_V2)
                        require(r is PwaImportResult.Success) { (r as PwaImportResult.Failure).messageRu }
                        val ok = r as PwaImportResult.Success
                        require(ok.moneySums.incomeMinor == 200_000L)
                        require(ok.moneySums.expenseMinor == 25_050L)
                        val txs = finance.getAllTransactions()
                        require(txs.map { it.id } == listOf("tx-in", "tx-ex"))
                        require(txs.map { it.sourceIndex } == listOf(0, 1))
                        require(txs[0].amountMinor == 200_000L)
                        "counts=${ok.written}; voice=${ok.voiceHabits}"
                    }

                results +=
                    case("imp_global_id", "Отказ при глобальном дубликате ID") {
                        val r = importer.importText(PwaImportFixtures.withCrossTableDuplicateId())
                        require(r is PwaImportResult.Failure)
                        "ok"
                    }

                results +=
                    case("imp_reject_safeint", "Отказ вне SafeInteger") {
                        val r = importer.importText(PwaImportFixtures.withSafeIntegerOverflow())
                        require(r is PwaImportResult.Failure)
                        "ok"
                    }

                results +=
                    case("imp_voice_status", "voiceHabits present → PRESENT_NOT_IMPORTED") {
                        val r = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
                        require(r is PwaImportResult.Success)
                        require(
                            (r as PwaImportResult.Success).voiceHabits ==
                                VoiceHabitsImportStatus.PRESENT_NOT_IMPORTED,
                        )
                        "ok"
                    }

                results +=
                    case("imp_probe", "Контрольный probe изолированной БД сохранён") {
                        val row =
                            provider.withDatabase { it.storageProbeDao().getById("diag-imp-probe") }
                        require(row?.marker == "KEEP")
                        "ok"
                    }

                results +=
                    case("imp_prod_controls", "Контрольные записи production на месте") {
                        // IDs are fixed (ctrl_reboot_v1 / ctrl_upgrade_v1);
                        // reboot-ctrl@… / upgrade-ctrl@… live in payload, not id.
                        // Same contract as SecureStorageSelfCheckRunner.verifyControlMarkers().
                        require(productionStorage.isAvailable()) {
                            "production storage недоступно"
                        }
                        val (reboot, upgrade) =
                            productionStorage.withDatabase { db ->
                                val dao = db.storageProbeDao()
                                dao.getById(SecureStorageSelfCheckRunner.CONTROL_REBOOT_ID) to
                                    dao.getById(SecureStorageSelfCheckRunner.CONTROL_UPGRADE_ID)
                            }
                        require(reboot != null && upgrade != null) {
                            "нет строк id=${SecureStorageSelfCheckRunner.CONTROL_REBOOT_ID}/" +
                                SecureStorageSelfCheckRunner.CONTROL_UPGRADE_ID
                        }
                        require(
                            reboot.marker == SecureStorageSelfCheckRunner.CONTROL_MARKER &&
                                upgrade.marker == SecureStorageSelfCheckRunner.CONTROL_MARKER,
                        ) {
                            "marker контрольных записей повреждён"
                        }
                        require(reboot.payload.startsWith("reboot-ctrl@")) {
                            "неожиданный reboot.payload"
                        }
                        require(upgrade.payload.startsWith("upgrade-ctrl@")) {
                            "неожиданный upgrade.payload"
                        }
                        "id ok; payload reboot=${reboot.payload}; upgrade=${upgrade.payload}"
                    }
            } finally {
                runCatching { provider.close() }
                runCatching { paths.dekContainerFile.parentFile?.deleteRecursively() }
                runCatching {
                    val ks = KeyStore.getInstance(KeystoreAesGcmProtector.ANDROID_KEYSTORE)
                    ks.load(null)
                    if (ks.containsAlias(alias)) ks.deleteEntry(alias)
                }
            }
            results
        }
}
