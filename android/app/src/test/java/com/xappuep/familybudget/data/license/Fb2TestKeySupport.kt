package com.xappuep.familybudget.data.license

import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.UUID

/** Ephemeral EC P-256 helpers for unit tests — never production K1. */
object Fb2TestKeySupport {
    data class TestKey(
        val kid: String,
        val privateKey: ECPrivateKey,
        val publicKey: ECPublicKey,
        val jwk: LicensePublicKeys.EcP256Jwk,
    )

    fun generate(kid: String = "KT"): TestKey {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"))
        val pair = kpg.generateKeyPair()
        val pub = pair.public as ECPublicKey
        val priv = pair.private as ECPrivateKey
        val w = pub.w
        val x = Fb2LicenseVerifier.base64UrlEncode(toFixed(w.affineX, 32))
        val y = Fb2LicenseVerifier.base64UrlEncode(toFixed(w.affineY, 32))
        return TestKey(
            kid = kid,
            privateKey = priv,
            publicKey = pub,
            jwk = LicensePublicKeys.EcP256Jwk(kid = kid, x = x, y = y),
        )
    }

    fun issueToken(
        key: TestKey,
        installationId: String,
        entitlements: List<String> = listOf(LicenseConstants.ENTITLEMENT_FULL_APP),
        expiresAt: Long? = null,
        issuedAt: Long = System.currentTimeMillis(),
        licenseId: String = UUID.randomUUID().toString().lowercase(),
    ): String {
        val json =
            Fb2LicenseVerifier.canonicalizePayload(
                v = 1,
                kid = key.kid,
                licenseId = licenseId,
                installationId = installationId.lowercase(),
                issuedAt = issuedAt,
                expiresAt = expiresAt,
                entitlements = entitlements,
            )
        val payloadSegment = Fb2LicenseVerifier.base64UrlEncode(json.toByteArray(Charsets.UTF_8))
        val message = payloadSegment.toByteArray(Charsets.UTF_8)
        val p1363 =
            try {
                val sig = Signature.getInstance("SHA256withECDSAinP1363Format")
                sig.initSign(key.privateKey)
                sig.update(message)
                sig.sign()
            } catch (_: java.security.NoSuchAlgorithmException) {
                val sig = Signature.getInstance("SHA256withECDSA")
                sig.initSign(key.privateKey)
                sig.update(message)
                Fb2LicenseVerifier.derToP1363(sig.sign())
            }
        val signatureSegment = Fb2LicenseVerifier.base64UrlEncode(p1363)
        return "FB2.$payloadSegment.$signatureSegment"
    }

    private fun toFixed(value: BigInteger, size: Int): ByteArray {
        var bytes = value.toByteArray()
        if (bytes.size == size) return bytes
        if (bytes.size == size + 1 && bytes[0] == 0.toByte()) {
            return bytes.copyOfRange(1, bytes.size)
        }
        if (bytes.size > size) {
            return bytes.copyOfRange(bytes.size - size, bytes.size)
        }
        val out = ByteArray(size)
        System.arraycopy(bytes, 0, out, size - bytes.size, bytes.size)
        return out
    }
}
