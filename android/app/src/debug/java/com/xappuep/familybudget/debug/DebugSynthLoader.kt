package com.xappuep.familybudget.debug

import com.xappuep.familybudget.FamilyBudgetApp
import kotlinx.coroutines.runBlocking

/**
 * Debug-only: import SYNTH_extended into stable isolated testNamespace and switch product UI to it.
 * Absent from Release DEX. Does not auto-run on launch — only on explicit user action.
 */
object DebugSynthLoader {
    data class Result(
        val ok: Boolean,
        val messageRu: String,
        val recordCount: Int,
    )

    /** Reflectable from main (MoreScreen) without Continuation plumbing. */
    @JvmStatic
    fun loadExtendedSync(app: FamilyBudgetApp): Result =
        runBlocking { loadExtendedAndShowOnScreens(app) }

    suspend fun loadExtendedAndShowOnScreens(app: FamilyBudgetApp): Result {
        // Stable namespace is opened inside executeConfirmedImport (preferPersistentNamespace).
        val report =
            app.importWizardService.debugImportBytes(
                FinanceCoreFixtures.EXTENDED_V2_JSON.toByteArray(Charsets.UTF_8),
                "SYNTH_extended_v2_for_1029.json",
                preferPersistentNamespace = true,
            )
        if (!report.overallSuccess) {
            return Result(false, report.messageRu, 0)
        }
        val switched = app.financeWorkspace.useDebugSynth()
        val counts = app.importWizardService.synthFinanceRepositoryOrNull()?.counts()
        val total =
            if (counts == null) {
                0
            } else {
                counts.accounts + counts.transfers + counts.transactions +
                    counts.goals + counts.contributions
            }
        return if (switched) {
            Result(
                true,
                "Synth загружен: $total записей (namespace debug_ui_synth). " +
                    "Режим сохранён — переживёт перезапуск. " +
                    "Контроли основной БД не изменялись.",
                total,
            )
        } else {
            Result(false, "Импорт OK, но не удалось переключить UI на synth.", total)
        }
    }
}
