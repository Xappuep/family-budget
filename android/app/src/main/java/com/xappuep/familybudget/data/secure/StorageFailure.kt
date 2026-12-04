package com.xappuep.familybudget.data.secure

/**
 * Fail-closed storage errors. Opening failures never wipe DB/DEK.
 */
sealed class StorageFailure(
    val userMessageRu: String,
    cause: Throwable? = null,
) : Exception(userMessageRu, cause) {
    class KeystoreUnavailable(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: ошибка Android Keystore. Данные не удалены.",
            cause,
        )

    class DekContainerMissing(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: отсутствует контейнер ключа. Данные не удалены.",
            cause,
        )

    class DekContainerCorrupt(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: повреждён контейнер ключа. Данные не удалены.",
            cause,
        )

    class DekUnwrapFailed(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: не удалось расшифровать ключ базы. Данные не удалены.",
            cause,
        )

    class KeystoreAliasMissing(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: отсутствует ключ Keystore при существующей базе. Данные не удалены.",
            cause,
        )

    class DatabaseOpenFailed(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: не удалось открыть зашифрованную базу. Данные не удалены.",
            cause,
        )

    class WrongSqlCipherKey(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: ключ не подходит к базе. Данные не удалены.",
            cause,
        )

    class DatabaseCorrupt(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: база повреждена. Данные не удалены автоматически.",
            cause,
        )

    class IncompleteInitialization(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: обнаружена незавершённая инициализация. Новый ключ не создан.",
            cause,
        )

    class SchemaMigrationFailed(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: ошибка миграции схемы. Данные не удалены.",
            cause,
        )

    class InsufficientStorage(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: недостаточно места на устройстве. Данные не удалены.",
            cause,
        )

    class InterruptedWrite(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище недоступно: запись была прервана. Данные не удалены.",
            cause,
        )

    class Internal(cause: Throwable? = null) :
        StorageFailure(
            "Защищённое хранилище временно недоступно. Данные не удалены. Повторите попытку позже.",
            cause,
        )
}
