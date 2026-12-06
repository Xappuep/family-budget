package com.xappuep.familybudget.data.license

/**
 * Soft licensing: trial + verified FB2 proofs. Stored entitlements are never trusted alone.
 * Clock rollback: effectiveNow = max(wallClock, maxSeenAt).
 */
class AccessController(
    private val installationIdStore: InstallationIdStore,
    private val accessRecordStore: AccessRecordStore,
    private val verifier: Fb2LicenseVerifier = Fb2LicenseVerifier(),
    private val clock: () -> Long = { System.currentTimeMillis() },
) : FinancialWriteGate {
    fun installationId(): String = installationIdStore.repairIfNeeded()

    fun evaluate(): AccessSnapshot {
        val installationId = installationId()
        val wall = clock()
        var record = accessRecordStore.readOrNull()
        if (record == null) {
            record =
                AccessRecord(
                    firstStartedAt = wall,
                    maxSeenAt = wall,
                )
            accessRecordStore.write(record)
        }

        val effectiveNow = maxOf(wall, record.maxSeenAt)
        if (effectiveNow > record.maxSeenAt) {
            record = record.copy(maxSeenAt = effectiveNow)
            accessRecordStore.write(record)
        }

        val verified = verifyStoredProofs(record, installationId, effectiveNow)
        if (verified != null) {
            val kind =
                if (LicenseConstants.ENTITLEMENT_OWNER_GRANT in verified.entitlements) {
                    AccessRecord.KIND_OWNER
                } else {
                    AccessRecord.KIND_LICENSE
                }
            // Persist mirrored metadata only; never trust without re-verify next launch.
            if (record.activationKind != kind ||
                record.entitlements != verified.entitlements ||
                record.activatedAt == null
            ) {
                record =
                    record.copy(
                        entitlements = verified.entitlements,
                        activationKind = kind,
                        activatedAt = record.activatedAt ?: effectiveNow,
                        maxSeenAt = effectiveNow,
                    )
                accessRecordStore.write(record)
            }
            val status =
                if (kind == AccessRecord.KIND_OWNER) AccessStatus.OWNER else AccessStatus.LICENSED
            return snapshot(
                status = status,
                installationId = installationId,
                record = record,
                trialRemainingMs = 0L,
                licenseExpiresAt = verified.payload.expiresAt,
                verifiedEntitlements = verified.entitlements,
            )
        }

        // Forged / stale stored kind without valid proof → ignore (fail-closed).
        val trialEndsAt = record.firstStartedAt + LicenseConstants.TRIAL_DURATION_MS
        val remaining = (trialEndsAt - effectiveNow).coerceAtLeast(0L)
        val status = if (remaining > 0L) AccessStatus.TRIAL else AccessStatus.EXPIRED
        return snapshot(
            status = status,
            installationId = installationId,
            record = record,
            trialRemainingMs = remaining,
            licenseExpiresAt = null,
            verifiedEntitlements = emptyList(),
        )
    }

    fun activate(rawToken: String): LicenseActivationResult {
        val installationId = installationId()
        val wall = clock()
        var record =
            accessRecordStore.readOrNull()
                ?: AccessRecord(firstStartedAt = wall, maxSeenAt = wall)
        val effectiveNow = maxOf(wall, record.maxSeenAt)

        val cleaned = Fb2LicenseVerifier.stripNoise(rawToken)
        val verified =
            verifier.verify(
                raw = cleaned,
                expectedInstallationId = installationId,
                nowMs = effectiveNow,
            )
        val success =
            verified.getOrElse { err ->
                val reason = (err as? Fb2VerifyException)?.reason ?: "malformed"
                return LicenseActivationResult.Failure(
                    reason = reason,
                    messageRu = activationMessageRu(reason),
                )
            }

        val proofs = (record.licenseProofs + cleaned).distinct()
        val kind =
            if (LicenseConstants.ENTITLEMENT_OWNER_GRANT in success.entitlements) {
                AccessRecord.KIND_OWNER
            } else {
                AccessRecord.KIND_LICENSE
            }
        record =
            record.copy(
                maxSeenAt = effectiveNow,
                entitlements = success.entitlements,
                activatedAt = effectiveNow,
                activationKind = kind,
                licenseProofs = proofs,
            )
        accessRecordStore.write(record)
        return LicenseActivationResult.Success(evaluate())
    }

    override suspend fun requireWriteAccess() {
        val snap = evaluate()
        if (!snap.canWriteFinance) {
            throw FinancialWriteDeniedException()
        }
    }

    private fun verifyStoredProofs(
        record: AccessRecord,
        installationId: String,
        nowMs: Long,
    ): Fb2VerifySuccess? {
        // Newest first — prefer latest issued grant.
        for (proof in record.licenseProofs.asReversed()) {
            val result =
                verifier.verify(
                    raw = proof,
                    expectedInstallationId = installationId,
                    nowMs = nowMs,
                )
            val ok = result.getOrNull() ?: continue
            if (LicenseConstants.ENTITLEMENT_FULL_APP in ok.entitlements ||
                LicenseConstants.ENTITLEMENT_OWNER_GRANT in ok.entitlements
            ) {
                return ok
            }
        }
        return null
    }

    private fun snapshot(
        status: AccessStatus,
        installationId: String,
        record: AccessRecord,
        trialRemainingMs: Long,
        licenseExpiresAt: Long?,
        verifiedEntitlements: List<String>,
    ): AccessSnapshot {
        val canWrite =
            status == AccessStatus.TRIAL ||
                status == AccessStatus.LICENSED ||
                status == AccessStatus.OWNER
        return AccessSnapshot(
            status = status,
            installationId = installationId,
            firstStartedAt = record.firstStartedAt,
            maxSeenAt = record.maxSeenAt,
            trialEndsAt = record.firstStartedAt + LicenseConstants.TRIAL_DURATION_MS,
            trialRemainingMs = trialRemainingMs,
            licenseExpiresAt = licenseExpiresAt,
            activationKind = record.activationKind,
            verifiedEntitlements = verifiedEntitlements,
            canWriteFinance = canWrite,
        )
    }

    companion object {
        fun activationMessageRu(reason: String): String =
            when (reason) {
                "malformed" -> "Некорректный формат лицензии."
                "oversized" -> "Код лицензии слишком длинный."
                "invalid_payload" -> "Структура лицензии повреждена."
                "unknown_kid" -> "Неизвестный ключ подписи (kid)."
                "bad_signature" -> "Подпись лицензии недействительна."
                "revoked" -> "Лицензия отозвана."
                "expired" -> "Срок действия лицензии истёк."
                "installation_mismatch" -> "Лицензия выдана для другой установки."
                "installation_id_required" -> "Идентификатор установки недоступен."
                else -> "Не удалось активировать лицензию ($reason)."
            }

        fun formatRemainingRu(remainingMs: Long): String {
            if (remainingMs <= 0L) return "0 дн."
            val days = remainingMs / (24L * 60L * 60L * 1000L)
            val hours = (remainingMs % (24L * 60L * 60L * 1000L)) / (60L * 60L * 1000L)
            return when {
                days > 0L -> "$days дн. $hours ч."
                else -> {
                    val mins = (remainingMs % (60L * 60L * 1000L)) / (60L * 1000L)
                    "$hours ч. $mins мин."
                }
            }
        }

        fun statusLabelRu(status: AccessStatus): String =
            when (status) {
                AccessStatus.TRIAL -> "Пробный период"
                AccessStatus.LICENSED -> "Лицензия активна"
                AccessStatus.OWNER -> "Доступ владельца"
                AccessStatus.EXPIRED -> "Пробный период истёк"
            }
    }
}
