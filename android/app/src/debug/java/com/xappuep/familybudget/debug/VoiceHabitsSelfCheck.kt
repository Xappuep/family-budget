package com.xappuep.familybudget.debug

import android.content.Context
import com.xappuep.familybudget.data.finance.FinanceCounts
import com.xappuep.familybudget.data.finance.FinanceRepository
import com.xappuep.familybudget.data.importdata.PwaFinanceImporter
import com.xappuep.familybudget.data.importdata.PwaFinanceValidator
import com.xappuep.familybudget.data.importdata.PwaImportFixtures
import com.xappuep.familybudget.data.importdata.PwaImportOptions
import com.xappuep.familybudget.data.importdata.PwaImportResult
import com.xappuep.familybudget.data.importdata.PwaStrictJson
import com.xappuep.familybudget.data.importdata.VoiceHabitsOutcome
import com.xappuep.familybudget.data.importdata.VoiceHabitsParseResult
import com.xappuep.familybudget.data.secure.DatabaseKeyManager
import com.xappuep.familybudget.data.secure.DekContainerStore
import com.xappuep.familybudget.data.secure.EncryptedDatabaseProvider
import com.xappuep.familybudget.data.secure.KeystoreAesGcmProtector
import com.xappuep.familybudget.data.secure.SecureStorageGateway
import com.xappuep.familybudget.data.secure.SecureStoragePaths
import com.xappuep.familybudget.data.secure.StorageProbeEntity
import com.xappuep.familybudget.data.voice.VoiceHabitEntity
import java.security.KeyStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Debug-only voice habits + atomic import smoke on isolated SQLCipher DB.
 *
 * Each scenario resets (or snapshots) isolated state so order/re-runs do not leak.
 * Failures report expected vs actual — not bare "Failed requirement".
 */
class VoiceHabitsSelfCheck(
    private val context: Context,
    private val productionStorage: SecureStorageGateway,
) {
    suspend fun run(): List<SecureStorageCheckResult> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<SecureStorageCheckResult>()
            val ns = "diag_vh_${System.currentTimeMillis()}"
            val alias = "fb_diag_vh_$ns"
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
                        (t.message ?: t::class.java.simpleName).take(500),
                    )
                }

            fun expect(
                condition: Boolean,
                expected: String,
                actual: Any?,
            ) {
                if (!condition) {
                    error("ожидалось: $expected; фактически: $actual")
                }
            }

            suspend fun clearIsolated(finance: FinanceRepository) {
                finance.replaceAllFinanceAndHabits(
                    accountsIn = emptyList(),
                    transfersIn = emptyList(),
                    transactionsIn = emptyList(),
                    goalsIn = emptyList(),
                    contributionsIn = emptyList(),
                    habitsIn = emptyList(),
                    clearHabits = true,
                )
            }

            suspend fun snapshot(finance: FinanceRepository): Pair<FinanceCounts, List<VoiceHabitEntity>> =
                finance.counts() to finance.getAllVoiceHabits()

            fun sameState(
                a: Pair<FinanceCounts, List<VoiceHabitEntity>>,
                b: Pair<FinanceCounts, List<VoiceHabitEntity>>,
            ): Boolean = a.first == b.first && a.second == b.second

            try {
                provider.open()
                provider.withDatabase {
                    it.storageProbeDao().upsert(StorageProbeEntity("vh-probe", "KEEP", "vh", 1L))
                }
                val finance = provider.financeRepositoryOrNull()!!
                val importer = PwaFinanceImporter(finance, syntheticPaths = paths)

                results +=
                    case("vh_import", "Импорт финансов + словаря, поля и порядок") {
                        clearIsolated(finance)
                        val r = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
                        expect(
                            r is PwaImportResult.Success,
                            "Success",
                            describeResult(r),
                        )
                        val ok = r as PwaImportResult.Success
                        expect(
                            ok.voiceHabitsOutcome == VoiceHabitsOutcome.IMPORTED,
                            "outcome=IMPORTED",
                            ok.voiceHabitsOutcome,
                        )
                        val habits = finance.getAllVoiceHabits()
                        expect(
                            habits.map { it.id } == listOf("habit-1", "habit-2"),
                            "ids=[habit-1, habit-2]",
                            habits.map { it.id },
                        )
                        expect(habits[0].phrase == "Лента", "phrase=Лента", habits[0].phrase)
                        expect(
                            habits[0].normalizedPhrase == "лента",
                            "normalized=лента",
                            habits[0].normalizedPhrase,
                        )
                        expect(habits[1].sourceIndex == 1, "habit-2 sourceIndex=1", habits[1].sourceIndex)
                        "imported=${ok.voiceHabitsImported}; accounts=${finance.counts().accounts}"
                    }

                results +=
                    case("vh_absent", "ABSENT на пустом словаре") {
                        // Product policy: ABSENT + empty DB → finance import OK, dictionary stays empty.
                        // Must start empty — leftover habits from prior cases would cancel import.
                        clearIsolated(finance)
                        expect(
                            finance.voiceHabitCount() == 0 && finance.counts().accounts == 0,
                            "пустая изолированная БД",
                            finance.counts(),
                        )
                        val r = importer.importText(PwaImportFixtures.VALID_V2)
                        expect(
                            r is PwaImportResult.Success,
                            "Success + ABSENT",
                            describeResult(r),
                        )
                        val ok = r as PwaImportResult.Success
                        expect(
                            ok.voiceHabitsOutcome == VoiceHabitsOutcome.ABSENT,
                            "outcome=ABSENT",
                            ok.voiceHabitsOutcome,
                        )
                        expect(
                            finance.voiceHabitCount() == 0,
                            "habits=0 после ABSENT",
                            finance.voiceHabitCount(),
                        )
                        expect(
                            finance.counts().accounts == 2,
                            "accounts=2 (финансы импортированы)",
                            finance.counts().accounts,
                        )
                        "accounts=${finance.counts().accounts}; habits=0; outcome=ABSENT"
                    }

                results +=
                    case("vh_empty", "EMPTY mappings") {
                        clearIsolated(finance)
                        val r = importer.importText(PwaImportFixtures.VALID_WITH_EMPTY_VOICE_HABITS)
                        expect(
                            r is PwaImportResult.Success,
                            "Success + EMPTY",
                            describeResult(r),
                        )
                        expect(
                            (r as PwaImportResult.Success).voiceHabitsOutcome ==
                                VoiceHabitsOutcome.EMPTY,
                            "outcome=EMPTY",
                            r.voiceHabitsOutcome,
                        )
                        expect(
                            finance.voiceHabitCount() == 0,
                            "habits=0",
                            finance.voiceHabitCount(),
                        )
                        "ok"
                    }

                results +=
                    case("vh_corrupt_unchanged", "CORRUPT — состояние до/после без изменений") {
                        // Seed non-empty finance+habits, then attempt CORRUPT.
                        // Must compare full before/after — do NOT require empty DB.
                        clearIsolated(finance)
                        val seed = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
                        expect(
                            seed is PwaImportResult.Success,
                            "seed Success",
                            describeResult(seed),
                        )
                        val before = snapshot(finance)
                        expect(
                            before.first.accounts > 0 && before.first.voiceHabits > 0,
                            "seed: accounts>0 и habits>0",
                            before.first,
                        )

                        val r = importer.importText(PwaImportFixtures.withCorruptVoiceHabits())
                        expect(
                            r is PwaImportResult.Failure,
                            "Failure + CORRUPT",
                            describeResult(r),
                        )
                        val fail = r as PwaImportResult.Failure
                        expect(
                            fail.voiceHabitsOutcome == VoiceHabitsOutcome.CORRUPT,
                            "outcome=CORRUPT",
                            fail.voiceHabitsOutcome,
                        )
                        expect(
                            !fail.rollbackOccurred,
                            "reject до записи (rollbackOccurred=false)",
                            fail.rollbackOccurred,
                        )

                        val after = snapshot(finance)
                        expect(
                            sameState(before, after),
                            "состояние финансов+словаря без изменений: $before",
                            after,
                        )
                        "before=$before; after unchanged; reject до записи"
                    }

                results +=
                    case("vh_tx_rollback", "Rollback общей транзакции при ошибке записи привычки") {
                        clearIsolated(finance)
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
                        val before = snapshot(finance)
                        var threw = false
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
                            threw = true
                        }
                        expect(threw, "исключение unique/abort при записи привычки", "no throw")
                        val after = snapshot(finance)
                        expect(
                            sameState(before, after),
                            "полный rollback: $before",
                            after,
                        )
                        expect(
                            after.first.accounts == 0 && after.first.voiceHabits == 0,
                            "accounts=0 habits=0 после rollback",
                            after.first,
                        )
                        "transaction rolled back; state unchanged"
                    }

                results +=
                    case("vh_cancel_absent_existing", "ABSENT+existing без confirm → cancel") {
                        clearIsolated(finance)
                        finance.replaceAllFinanceAndHabits(
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            listOf(
                                VoiceHabitEntity(
                                    "keep-me",
                                    "X",
                                    "x",
                                    "Y",
                                    "2026-01-01T00:00:00.000Z",
                                    "2026-01-01T00:00:00.000Z",
                                    0,
                                ),
                            ),
                            clearHabits = true,
                        )
                        expect(finance.voiceHabitCount() == 1, "habits=1 до импорта", finance.voiceHabitCount())
                        val r = importer.importText(PwaImportFixtures.VALID_V2)
                        expect(
                            r is PwaImportResult.Failure,
                            "Failure + IMPORT_CANCELLED",
                            describeResult(r),
                        )
                        expect(
                            (r as PwaImportResult.Failure).voiceHabitsOutcome ==
                                VoiceHabitsOutcome.IMPORT_CANCELLED,
                            "outcome=IMPORT_CANCELLED",
                            r.voiceHabitsOutcome,
                        )
                        expect(
                            finance.voiceHabitCount() == 1,
                            "словарь сохранён (habits=1)",
                            finance.voiceHabitCount(),
                        )
                        expect(
                            finance.counts().accounts == 0,
                            "финансы не записаны",
                            finance.counts().accounts,
                        )
                        "cancelled; habits kept"
                    }

                results +=
                    case("vh_confirm_absent_clear", "ABSENT+existing с confirm → clear") {
                        clearIsolated(finance)
                        finance.replaceAllFinanceAndHabits(
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            emptyList(),
                            listOf(
                                VoiceHabitEntity(
                                    "old-habit",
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
                        val cleared =
                            importer.importText(
                                PwaImportFixtures.VALID_V2,
                                PwaImportOptions(confirmClearHabitsWhenAbsent = true),
                            )
                        expect(
                            cleared is PwaImportResult.Success,
                            "Success + ABSENT_WITH_EXISTING_CLEARED",
                            describeResult(cleared),
                        )
                        expect(
                            (cleared as PwaImportResult.Success).voiceHabitsOutcome ==
                                VoiceHabitsOutcome.ABSENT_WITH_EXISTING_CLEARED,
                            "outcome=ABSENT_WITH_EXISTING_CLEARED",
                            cleared.voiceHabitsOutcome,
                        )
                        expect(
                            finance.voiceHabitCount() == 0,
                            "habits=0 после confirm clear",
                            finance.voiceHabitCount(),
                        )
                        expect(
                            finance.counts().accounts == 2,
                            "accounts=2",
                            finance.counts().accounts,
                        )
                        "cleared; accounts=${finance.counts().accounts}"
                    }

                results +=
                    case("vh_probe", "Probe изолированной БД сохранён") {
                        val row =
                            provider.withDatabase { it.storageProbeDao().getById("vh-probe") }
                        expect(row?.marker == "KEEP", "marker=KEEP", row?.marker)
                        "ok"
                    }

                results +=
                    case("vh_prod_controls", "Production controls id/payload (fix 10.2.5)") {
                        expect(
                            productionStorage.isAvailable(),
                            "production storage доступно",
                            false,
                        )
                        val (reboot, upgrade) =
                            productionStorage.withDatabase { db ->
                                db.storageProbeDao().getById(
                                    SecureStorageSelfCheckRunner.CONTROL_REBOOT_ID,
                                ) to
                                    db.storageProbeDao().getById(
                                        SecureStorageSelfCheckRunner.CONTROL_UPGRADE_ID,
                                    )
                            }
                        expect(
                            reboot != null && upgrade != null,
                            "обе control-строки существуют",
                            "reboot=${reboot?.id}; upgrade=${upgrade?.id}",
                        )
                        expect(
                            reboot!!.payload.startsWith("reboot-ctrl@"),
                            "payload startsWith reboot-ctrl@",
                            reboot.payload,
                        )
                        expect(
                            upgrade!!.payload.startsWith("upgrade-ctrl@"),
                            "payload startsWith upgrade-ctrl@",
                            upgrade.payload,
                        )
                        "reboot=${reboot.payload}; upgrade=${upgrade.payload}"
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

    private fun describeResult(r: PwaImportResult): String =
        when (r) {
            is PwaImportResult.Success ->
                "Success(outcome=${r.voiceHabitsOutcome}, habits=${r.voiceHabitsImported})"
            is PwaImportResult.Failure ->
                "Failure(outcome=${r.voiceHabitsOutcome}, section=${r.section}, " +
                    "rollback=${r.rollbackOccurred}, msg=${r.messageRu.take(120)})"
        }
}
