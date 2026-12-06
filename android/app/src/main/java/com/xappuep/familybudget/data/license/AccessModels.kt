package com.xappuep.familybudget.data.license

enum class AccessStatus {
    TRIAL,
    LICENSED,
    OWNER,
    EXPIRED,
}

data class AccessRecord(
    val version: Int = ACCESS_RECORD_VERSION,
    val firstStartedAt: Long,
    val maxSeenAt: Long,
    /** Stored entitlements are never trusted alone — proofs are re-verified. */
    val entitlements: List<String> = emptyList(),
    val activatedAt: Long? = null,
    val activationKind: String? = null,
    val licenseProofs: List<String> = emptyList(),
) {
    companion object {
        const val ACCESS_RECORD_VERSION = 2
        const val KIND_LICENSE = "license"
        const val KIND_OWNER = "owner"
    }
}

data class AccessSnapshot(
    val status: AccessStatus,
    val installationId: String,
    val firstStartedAt: Long,
    val maxSeenAt: Long,
    val trialEndsAt: Long,
    val trialRemainingMs: Long,
    val licenseExpiresAt: Long?,
    val activationKind: String?,
    val verifiedEntitlements: List<String>,
    val canWriteFinance: Boolean,
    val canViewFinance: Boolean = true,
    val canExport: Boolean = true,
    val canDeleteFinanceData: Boolean = true,
)

sealed class LicenseActivationResult {
    data class Success(
        val snapshot: AccessSnapshot,
    ) : LicenseActivationResult()

    data class Failure(
        val reason: String,
        val messageRu: String,
    ) : LicenseActivationResult()
}

object LicenseConstants {
    const val TOKEN_PREFIX = "FB2."
    const val TOKEN_MAX_LENGTH = 4096
    const val TRIAL_DURATION_MS = 7L * 24L * 60L * 60L * 1000L
    const val ENTITLEMENT_FULL_APP = "FULL_APP"
    const val ENTITLEMENT_OWNER_GRANT = "FEATURE_OWNER_GRANT"
    const val PRODUCTION_KID = "K1"
}

class FinancialWriteDeniedException(
    message: String = "Финансовая запись недоступна: пробный период истёк. Активируйте лицензию.",
) : IllegalStateException(message)

fun interface FinancialWriteGate {
    /** Throws [FinancialWriteDeniedException] when writes are not allowed. */
    suspend fun requireWriteAccess()
}

object AlwaysAllowWriteGate : FinancialWriteGate {
    override suspend fun requireWriteAccess() = Unit
}
