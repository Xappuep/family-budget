package com.xappuep.familybudget.debug

/**
 * Debug-only self-check result. Never include secrets in [detail].
 */
data class SecureStorageCheckResult(
    val id: String,
    val titleRu: String,
    val status: Status,
    val detail: String = "",
) {
    enum class Status {
        PASS,
        FAIL,
        NOT_TESTED,
    }
}
