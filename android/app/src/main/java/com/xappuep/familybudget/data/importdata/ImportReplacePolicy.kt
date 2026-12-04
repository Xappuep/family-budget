package com.xappuep.familybudget.data.importdata

import com.xappuep.familybudget.data.secure.SecureStoragePaths

/**
 * Until stage 10.12, Replace of user (production) DB is forbidden.
 * Enforced in the import service — not only by hiding UI buttons.
 */
object ImportReplacePolicy {
    const val USER_REPLACE_FORBIDDEN_RU: String =
        "Замена пользовательских данных пока запрещена. " +
            "Тестовый импорт выполняется только в изолированное синтетическое хранилище. " +
            "Полный перенос в основную базу станет доступен после защищённого резервного копирования (этап 10.12)."

    fun requireSyntheticIsolated(paths: SecureStoragePaths) {
        if (!paths.isSyntheticIsolated) {
            throw ImportPolicyException(USER_REPLACE_FORBIDDEN_RU)
        }
    }

    fun failureForbidden(): PwaImportResult.Failure =
        PwaImportResult.Failure(
            messageRu = USER_REPLACE_FORBIDDEN_RU,
            section = "policy",
            field = null,
            voiceHabitsOutcome = null,
            rollbackOccurred = false,
        )
}

class ImportPolicyException(
    val messageRu: String,
) : Exception(messageRu)
