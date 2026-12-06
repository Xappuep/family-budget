package com.xappuep.familybudget.data.license

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class Fb2LicenseVerifierTest {
    private val key = Fb2TestKeySupport.generate("KT")
    private val installA = UUID.randomUUID().toString().lowercase()
    private val installB = UUID.randomUUID().toString().lowercase()
    private val verifier = Fb2LicenseVerifier(publicKeys = mapOf(key.kid to key.jwk))

    @Test
    fun validToken_onMatchingInstallation_passes() {
        val token = Fb2TestKeySupport.issueToken(key, installA)
        val result = verifier.verify(token, installA, nowMs = 1_000L)
        assertTrue(result.isSuccess)
        assertEquals(installA, result.getOrThrow().payload.installationId)
        assertTrue(LicenseConstants.ENTITLEMENT_FULL_APP in result.getOrThrow().entitlements)
    }

    @Test
    fun sameToken_onOtherInstallation_fails() {
        val token = Fb2TestKeySupport.issueToken(key, installA)
        val result = verifier.verify(token, installB, nowMs = 1_000L)
        assertTrue(result.isFailure)
        assertEquals("installation_mismatch", (result.exceptionOrNull() as Fb2VerifyException).reason)
    }

    @Test
    fun missingExpectedInstallationId_failsClosed() {
        val token = Fb2TestKeySupport.issueToken(key, installA)
        val result = verifier.verify(token, expectedInstallationId = null, nowMs = 1_000L)
        assertTrue(result.isFailure)
        assertEquals("installation_id_required", (result.exceptionOrNull() as Fb2VerifyException).reason)
    }

    @Test
    fun tamperedPayload_failsSignature() {
        val token = Fb2TestKeySupport.issueToken(key, installA)
        val parts = token.split('.')
        val bad = parts[0] + "." + parts[1].dropLast(1) + "A" + "." + parts[2]
        val result = verifier.verify(bad, installA, nowMs = 1_000L)
        assertTrue(result.isFailure)
        val reason = (result.exceptionOrNull() as Fb2VerifyException).reason
        assertTrue(reason == "bad_signature" || reason == "malformed" || reason == "invalid_payload")
    }

    @Test
    fun unknownKid_fails() {
        val token = Fb2TestKeySupport.issueToken(key, installA)
        val other = Fb2LicenseVerifier(publicKeys = emptyMap())
        val result = other.verify(token, installA, nowMs = 1_000L)
        assertEquals("unknown_kid", (result.exceptionOrNull() as Fb2VerifyException).reason)
    }

    @Test
    fun expiredToken_fails() {
        val token =
            Fb2TestKeySupport.issueToken(
                key = key,
                installationId = installA,
                expiresAt = 5_000L,
                issuedAt = 1_000L,
            )
        val result = verifier.verify(token, installA, nowMs = 5_001L)
        assertEquals("expired", (result.exceptionOrNull() as Fb2VerifyException).reason)
    }

    @Test
    fun derSignature_rejectedByP1363Verifier() {
        // Build a valid payload then attach a DER-encoded signature — must not verify as P1363.
        val json =
            Fb2LicenseVerifier.canonicalizePayload(
                v = 1,
                kid = key.kid,
                licenseId = UUID.randomUUID().toString().lowercase(),
                installationId = installA,
                issuedAt = 1_000L,
                expiresAt = null,
                entitlements = listOf(LicenseConstants.ENTITLEMENT_FULL_APP),
            )
        val payloadSegment = Fb2LicenseVerifier.base64UrlEncode(json.toByteArray(Charsets.UTF_8))
        val derSig = java.security.Signature.getInstance("SHA256withECDSA")
        derSig.initSign(key.privateKey)
        derSig.update(payloadSegment.toByteArray(Charsets.UTF_8))
        val derBytes = derSig.sign()
        assertFalse(
            "DER length should typically differ from raw P1363 64 bytes",
            derBytes.size == 64 &&
                Fb2LicenseVerifier.verifyP1363(key.publicKey, payloadSegment.toByteArray(), derBytes),
        )
        val token = "FB2.$payloadSegment.${Fb2LicenseVerifier.base64UrlEncode(derBytes)}"
        val result = verifier.verify(token, installA, nowMs = 1_000L)
        assertEquals("bad_signature", (result.exceptionOrNull() as Fb2VerifyException).reason)
    }

    @Test
    fun ownerGrantEntitlement_accepted() {
        val token =
            Fb2TestKeySupport.issueToken(
                key = key,
                installationId = installA,
                entitlements =
                    listOf(
                        LicenseConstants.ENTITLEMENT_FULL_APP,
                        LicenseConstants.ENTITLEMENT_OWNER_GRANT,
                    ),
            )
        val result = verifier.verify(token, installA, nowMs = 1_000L)
        assertTrue(result.isSuccess)
        assertTrue(LicenseConstants.ENTITLEMENT_OWNER_GRANT in result.getOrThrow().entitlements)
    }
}
