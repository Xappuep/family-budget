package com.xappuep.familybudget.data.importdata

/**
 * Fail-closed import error. [messageRu] is safe for UI (no raw financial payloads).
 */
class PwaImportException(
    val messageRu: String,
    val section: String? = null,
    val field: String? = null,
    cause: Throwable? = null,
) : Exception(messageRu, cause)
