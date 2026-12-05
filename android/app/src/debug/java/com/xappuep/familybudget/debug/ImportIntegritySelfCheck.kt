package com.xappuep.familybudget.debug

import android.content.Context
import com.xappuep.familybudget.data.finance.FinanceRepository
import com.xappuep.familybudget.data.importdata.ImportIntegrityComparer
import com.xappuep.familybudget.data.importdata.ImportIntegritySnapshot
import com.xappuep.familybudget.data.importdata.ImportReplacePolicy
import com.xappuep.familybudget.data.importdata.ImportWriteCheckpoint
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
 * Debug-only integrity matrix for stage 10.2.8.
 * Isolated SQLCipher DB; each case resets synth state; production only read for controls.
 */
class ImportIntegritySelfCheck(
    private val context: Context,
    private val productionStorage: SecureStorageGateway,
) {
    suspend fun run(): List<SecureStorageCheckResult> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<SecureStorageCheckResult>()
            val ns = "diag_int_${System.currentTimeMillis()}"
            val alias = "fb_diag_int_$ns"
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
                cond: Boolean,
                expected: String,
                actual: Any?,
            ) {
                if (!cond) error("ожидалось: $expected; фактически: $actual")
            }

            suspend fun clear(finance: FinanceRepository) {
                finance.replaceAllFinanceAndHabits(
                    emptyList(),
                    emptyList(),
                    emptyList(),
                    emptyList(),
                    emptyList(),
                    emptyList(),
                    clearHabits = true,
                )
            }

            try {
                provider.open()
                provider.withDatabase {
                    it.storageProbeDao().upsert(StorageProbeEntity("int-probe", "KEEP", "int", 1L))
                }
                val finance = provider.financeRepositoryOrNull()!!
                val importer = PwaFinanceImporter(finance, syntheticPaths = paths)

                results +=
                    case("int_field_match", "Поэлементная сверка всех полей после импорта") {
                        clear(finance)
                        val r = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
                        expect(r is PwaImportResult.Success, "Success", r)
                        val validated =
                            PwaFinanceValidator.validate(
                                PwaStrictJson.parseText(PwaImportFixtures.VALID_WITH_VOICE_HABITS),
                            )
                        val snap = ImportIntegrityComparer.snapshot(finance)
                        val cmp = ImportIntegrityComparer.compareValidatedToDb(validated, snap)
                        expect(cmp.matched, "полное совпадение полей", cmp.mismatches)
                        "fields OK; habits=${snap.habits.size}"
                    }

                // Negative matrix — reject without mutating seeded DB
                val negatives =
                    listOf(
                        "bad_json" to PwaImportFixtures.withNotJson(),
                        "dup_keys" to PwaImportFixtures.withDuplicateJsonKey(),
                        "ver1" to PwaImportFixtures.withVersion(1),
                        "ver_mismatch" to PwaImportFixtures.withVersionSchemaMismatch(),
                        "fractional" to PwaImportFixtures.withFractionalAmount(),
                        "safe_int" to PwaImportFixtures.withSafeIntegerOverflow(),
                        "dup_id" to PwaImportFixtures.withDuplicateIdInSection(),
                        "cross_id" to PwaImportFixtures.withCrossTableDuplicateId(),
                        "unk_acc" to PwaImportFixtures.withUnknownAccount(),
                        "unk_goal" to PwaImportFixtures.withUnknownGoal(),
                        "same_acc" to PwaImportFixtures.withSameAccountTransfer(),
                        "bad_date" to PwaImportFixtures.withBadDate(),
                        "mid_corrupt" to PwaImportFixtures.withCorruptMiddleTransaction(),
                        "vh_corrupt" to PwaImportFixtures.withCorruptVoiceHabits(),
                        "vh_null" to PwaImportFixtures.withVoiceHabitsNull(),
                        "vh_dup_id" to PwaImportFixtures.withDuplicateHabitId(),
                        "vh_dup_norm" to PwaImportFixtures.withDuplicateHabitNormalized(),
                        "vh_ver" to PwaImportFixtures.withUnknownVoiceDictionaryVersion(),
                    )
                results +=
                    case("int_negatives", "Матрица отказов (${negatives.size}) — БД без изменений") {
                        clear(finance)
                        val seed = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
                        expect(seed is PwaImportResult.Success, "seed Success", seed)
                        val before = ImportIntegrityComparer.snapshot(finance)
                        for ((name, json) in negatives) {
                            val r = importer.importText(json)
                            expect(
                                r is PwaImportResult.Failure,
                                "Failure для $name",
                                r,
                            )
                            val after = ImportIntegrityComparer.snapshot(finance)
                            expect(
                                ImportIntegrityComparer.same(before, after),
                                "состояние без изменений после $name",
                                "changed",
                            )
                        }
                        // UTF-8 / size — parser level
                        val badUtf = byteArrayOf(0xC3.toByte(), 0x28)
                        expect(
                            com.xappuep.familybudget.data.importdata.ImportFileReader
                                .decodeStrictUtf8(badUtf) != null,
                            "UTF-8 reject",
                            "accepted",
                        )
                        "negatives=${negatives.size} + utf8 OK"
                    }

                results +=
                    case("int_rollback_points", "Реальный rollback на checkpoints записи") {
                        val points =
                            listOf(
                                ImportWriteCheckpoint.AFTER_CLEAR,
                                ImportWriteCheckpoint.AFTER_ACCOUNTS,
                                ImportWriteCheckpoint.AFTER_GOALS,
                                ImportWriteCheckpoint.AFTER_TRANSACTIONS,
                                ImportWriteCheckpoint.AFTER_TRANSFERS,
                                ImportWriteCheckpoint.AFTER_CONTRIBUTIONS,
                                ImportWriteCheckpoint.BEFORE_HABITS,
                                ImportWriteCheckpoint.BEFORE_COMMIT,
                            )
                        for (point in points) {
                            clear(finance)
                            // seed marker habit so we can detect wipe+partial
                            finance.replaceAllFinanceAndHabits(
                                emptyList(),
                                emptyList(),
                                emptyList(),
                                emptyList(),
                                emptyList(),
                                listOf(
                                    VoiceHabitEntity(
                                        "seed",
                                        "S",
                                        "s",
                                        "C",
                                        "2026-01-01T00:00:00.000Z",
                                        "2026-01-01T00:00:00.000Z",
                                        0,
                                    ),
                                ),
                                clearHabits = true,
                            )
                            val before = ImportIntegrityComparer.snapshot(finance)
                            val validated =
                                PwaFinanceValidator.validate(
                                    PwaStrictJson.parseText(PwaImportFixtures.VALID_WITH_VOICE_HABITS),
                                )
                            var threw = false
                            try {
                                finance.replaceAllFinanceAndHabits(
                                    accountsIn = validated.accounts,
                                    transfersIn = validated.transfers,
                                    transactionsIn = validated.transactions,
                                    goalsIn = validated.goals,
                                    contributionsIn = validated.contributions,
                                    habitsIn =
                                        (validated.voiceHabits as VoiceHabitsParseResult.Present)
                                            .habits,
                                    clearHabits = true,
                                    onCheckpoint = { p ->
                                        if (p == point) error("fault@$point")
                                    },
                                )
                            } catch (_: Throwable) {
                                threw = true
                            }
                            expect(threw, "исключение на $point", "no throw")
                            val after = ImportIntegrityComparer.snapshot(finance)
                            expect(
                                ImportIntegrityComparer.same(before, after),
                                "полный rollback после $point",
                                after.fingerprint().take(80),
                            )
                        }
                        "rollback points=${points.size}"
                    }

                results +=
                    case("int_reimport", "Повторный импорт A→A→B→A без дублей/смешивания") {
                        clear(finance)
                        val a = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
                        expect(a is PwaImportResult.Success, "A1 Success", a)
                        val snapA1 = ImportIntegrityComparer.snapshot(finance)
                        val a2 = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
                        expect(a2 is PwaImportResult.Success, "A2 Success", a2)
                        val snapA2 = ImportIntegrityComparer.snapshot(finance)
                        expect(
                            ImportIntegrityComparer.same(snapA1, snapA2),
                            "повтор A идентичен",
                            "diff",
                        )
                        val b = importer.importText(PwaImportFixtures.VALID_V2_ALT_B)
                        expect(b is PwaImportResult.Success, "B Success", b)
                        val snapB = ImportIntegrityComparer.snapshot(finance)
                        expect(snapB.accounts.map { it.id } == listOf("acc-b1"), "только B", snapB.accounts.map { it.id })
                        expect(snapB.habits.map { it.id } == listOf("habit-b"), "habit B", snapB.habits.map { it.id })
                        val a3 = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
                        expect(a3 is PwaImportResult.Success, "A3 Success", a3)
                        val snapA3 = ImportIntegrityComparer.snapshot(finance)
                        expect(ImportIntegrityComparer.same(snapA1, snapA3), "возврат к A", "diff")
                        // corrupt after success — unchanged
                        val before = ImportIntegrityComparer.snapshot(finance)
                        val bad = importer.importText(PwaImportFixtures.withCorruptVoiceHabits())
                        expect(bad is PwaImportResult.Failure, "corrupt Failure", bad)
                        expect(
                            ImportIntegrityComparer.same(before, ImportIntegrityComparer.snapshot(finance)),
                            "после corrupt без изменений",
                            "changed",
                        )
                        "reimport matrix OK"
                    }

                results +=
                    case("int_vh_policy", "Матрица ABSENT/EMPTY/PRESENT/CORRUPT + confirm/cancel") {
                        clear(finance)
                        // ABSENT empty
                        var r = importer.importText(PwaImportFixtures.VALID_V2)
                        expect(
                            r is PwaImportResult.Success &&
                                (r as PwaImportResult.Success).voiceHabitsOutcome ==
                                VoiceHabitsOutcome.ABSENT,
                            "ABSENT empty",
                            r,
                        )
                        // EMPTY
                        r = importer.importText(PwaImportFixtures.VALID_WITH_EMPTY_VOICE_HABITS)
                        expect(
                            r is PwaImportResult.Success &&
                                (r as PwaImportResult.Success).voiceHabitsOutcome ==
                                VoiceHabitsOutcome.EMPTY,
                            "EMPTY",
                            r,
                        )
                        // PRESENT
                        r = importer.importText(PwaImportFixtures.VALID_WITH_VOICE_HABITS)
                        expect(
                            r is PwaImportResult.Success &&
                                (r as PwaImportResult.Success).voiceHabitsOutcome ==
                                VoiceHabitsOutcome.IMPORTED,
                            "PRESENT",
                            r,
                        )
                        expect(finance.voiceHabitCount() == 2, "habits=2", finance.voiceHabitCount())
                        // ABSENT without confirm → cancel, keep habits
                        val before = ImportIntegrityComparer.snapshot(finance)
                        r = importer.importText(PwaImportFixtures.VALID_V2)
                        expect(
                            r is PwaImportResult.Failure &&
                                (r as PwaImportResult.Failure).voiceHabitsOutcome ==
                                VoiceHabitsOutcome.IMPORT_CANCELLED,
                            "IMPORT_CANCELLED",
                            r,
                        )
                        expect(
                            ImportIntegrityComparer.same(before, ImportIntegrityComparer.snapshot(finance)),
                            "без confirm данные сохранены",
                            "changed",
                        )
                        // clearHabitsConfirmed alone must not write until importValidated
                        // (policy flag only applied inside importValidated transaction)
                        r =
                            importer.importText(
                                PwaImportFixtures.VALID_V2,
                                PwaImportOptions(confirmClearHabitsWhenAbsent = true),
                            )
                        expect(
                            r is PwaImportResult.Success &&
                                (r as PwaImportResult.Success).voiceHabitsOutcome ==
                                VoiceHabitsOutcome.ABSENT_WITH_EXISTING_CLEARED,
                            "ABSENT_WITH_EXISTING_CLEARED",
                            r,
                        )
                        expect(finance.voiceHabitCount() == 0, "habits cleared", finance.voiceHabitCount())
                        // CORRUPT
                        val beforeC = ImportIntegrityComparer.snapshot(finance)
                        r = importer.importText(PwaImportFixtures.withCorruptVoiceHabits())
                        expect(r is PwaImportResult.Failure, "CORRUPT fail", r)
                        expect(
                            ImportIntegrityComparer.same(beforeC, ImportIntegrityComparer.snapshot(finance)),
                            "CORRUPT без изменений",
                            "changed",
                        )
                        "vh matrix OK"
                    }

                results +=
                    case("int_prod_replace_forbidden", "Replace production запрещён на сервисе") {
                        expect(
                            !SecureStoragePaths(context).isSyntheticIsolated,
                            "production paths не synthetic",
                            true,
                        )
                        val fail = ImportReplacePolicy.failureForbidden()
                        expect(fail.messageRu.contains("запрещена"), "policy message", fail.messageRu)
                        "policy OK"
                    }

                results +=
                    case("int_probe", "Probe изолированной БД сохранён") {
                        val row = provider.withDatabase { it.storageProbeDao().getById("int-probe") }
                        expect(row?.marker == "KEEP", "marker=KEEP", row?.marker)
                        "ok"
                    }

                results +=
                    case("int_prod_controls", "Production controls сохранены (read-only)") {
                        expect(productionStorage.isAvailable(), "storage available", false)
                        val (reboot, upgrade) =
                            productionStorage.withDatabase { db ->
                                db.storageProbeDao().getById(
                                    SecureStorageSelfCheckRunner.CONTROL_REBOOT_ID,
                                ) to
                                    db.storageProbeDao().getById(
                                        SecureStorageSelfCheckRunner.CONTROL_UPGRADE_ID,
                                    )
                            }
                        expect(reboot != null && upgrade != null, "controls exist", null)
                        expect(
                            reboot!!.payload.startsWith("reboot-ctrl@"),
                            "reboot payload",
                            reboot.payload,
                        )
                        expect(
                            upgrade!!.payload.startsWith("upgrade-ctrl@"),
                            "upgrade payload",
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
}
