package com.xappuep.familybudget.data.license

import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import org.json.JSONArray
import org.json.JSONObject

data class Fb2Payload(
    val v: Int,
    val kid: String,
    val licenseId: String,
    val installationId: String,
    val issuedAt: Long,
    val expiresAt: Long?,
    val entitlements: List<String>,
)

data class Fb2VerifySuccess(
    val payload: Fb2Payload,
    val entitlements: List<String>,
)

data class Fb2VerifyFailure(
    val reason: String,
)

/**
 * FB2 verifier matching PWA 8.2 / WebCrypto:
 * ECDSA P-256 + SHA-256 over the exact base64url payload segment; IEEE P1363 signature.
 */
class Fb2LicenseVerifier(
    private val publicKeys: Map<String, LicensePublicKeys.EcP256Jwk> = LicensePublicKeys.PRODUCTION,
    private val revokedLicenseIds: Set<String> = emptySet(),
) {
    fun verify(
        raw: String,
        expectedInstallationId: String?,
        nowMs: Long,
    ): Result<Fb2VerifySuccess> {
        val cleaned = stripNoise(raw)
        if (cleaned.isEmpty()) return fail("malformed")
        if (cleaned.length > LicenseConstants.TOKEN_MAX_LENGTH) return fail("oversized")

        val parts = cleaned.split('.')
        if (parts.size != 3 || parts[0] != "FB2") return fail("malformed")
        val payloadSegment = parts[1]
        val signatureSegment = parts[2]
        if (payloadSegment.isEmpty() || signatureSegment.isEmpty()) return fail("malformed")
        if (!BASE64URL_CHARS.matches(payloadSegment) || !BASE64URL_CHARS.matches(signatureSegment)) {
            return fail("malformed")
        }

        val payloadJson =
            try {
                String(base64UrlDecode(payloadSegment), Charsets.UTF_8)
            } catch (_: Exception) {
                return fail("malformed")
            }

        val payload =
            try {
                parseAndValidatePayload(payloadJson)
            } catch (_: InvalidPayload) {
                return fail("invalid_payload")
            } catch (_: Exception) {
                return fail("malformed")
            }

        val jwk = publicKeys[payload.kid] ?: return fail("unknown_kid")
        val publicKey =
            try {
                jwkToEcPublicKey(jwk)
            } catch (_: Exception) {
                return fail("unknown_kid")
            }

        val signatureBytes =
            try {
                base64UrlDecode(signatureSegment)
            } catch (_: Exception) {
                return fail("bad_signature")
            }

        val ok =
            try {
                verifyP1363(publicKey, payloadSegment.toByteArray(Charsets.UTF_8), signatureBytes)
            } catch (_: Exception) {
                false
            }
        if (!ok) return fail("bad_signature")

        if (payload.licenseId in revokedLicenseIds) return fail("revoked")

        val expiresAt = payload.expiresAt
        if (expiresAt != null && nowMs > expiresAt) return fail("expired")

        val expected =
            expectedInstallationId
                ?.trim()
                ?.lowercase()
                ?.takeIf { it.isNotEmpty() }
        if (expected != null && payload.installationId != expected) {
            return fail("installation_mismatch")
        }

        // Fail-closed: never accept a license without a bound installation id on device.
        if (expected == null) {
            return fail("installation_id_required")
        }

        return Result.success(
            Fb2VerifySuccess(
                payload = payload,
                entitlements = payload.entitlements,
            ),
        )
    }

    private fun fail(reason: String): Result<Fb2VerifySuccess> =
        Result.failure(Fb2VerifyException(reason))

    private class InvalidPayload : Exception()

    private fun parseAndValidatePayload(json: String): Fb2Payload {
        val o = JSONObject(json)
        if (o.optInt("v", -1) != 1) throw InvalidPayload()
        val kid = o.optString("kid", "")
        if (kid.isEmpty()) throw InvalidPayload()
        val licenseId = o.optString("licenseId", "")
        if (!UUID_ISH.matches(licenseId)) throw InvalidPayload()
        val installationId = o.optString("installationId", "").trim().lowercase()
        if (!UUID_ISH.matches(installationId)) throw InvalidPayload()
        if (!o.has("issuedAt") || o.isNull("issuedAt")) throw InvalidPayload()
        val issuedAt = o.getLong("issuedAt")
        if (!issuedAt.isFiniteNumber()) throw InvalidPayload()
        val expiresAt: Long? =
            when {
                !o.has("expiresAt") -> throw InvalidPayload()
                o.isNull("expiresAt") -> null
                else -> {
                    val v = o.getLong("expiresAt")
                    if (!v.isFiniteNumber()) throw InvalidPayload()
                    v
                }
            }
        val entitlementsArr = o.optJSONArray("entitlements") ?: throw InvalidPayload()
        val entitlements = mutableListOf<String>()
        for (i in 0 until entitlementsArr.length()) {
            val e = entitlementsArr.optString(i, "")
            if (e.isEmpty() || !ENTITLEMENT.matches(e)) throw InvalidPayload()
            entitlements.add(e)
        }
        return Fb2Payload(
            v = 1,
            kid = kid,
            licenseId = licenseId,
            installationId = installationId,
            issuedAt = issuedAt,
            expiresAt = expiresAt,
            entitlements = entitlements,
        )
    }

    companion object {
        private val BASE64URL_CHARS = Regex("^[A-Za-z0-9_-]+$")
        private val UUID_ISH =
            Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE)
        private val ENTITLEMENT =
            Regex("^FULL_APP$|^THEME_[A-Z0-9_]+$|^FEATURE_[A-Z0-9_]+$")

        fun stripNoise(raw: String?): String =
            (raw ?: "")
                .trim()
                .replace(Regex("[ \\t\\r\\n]+"), "")

        fun base64UrlDecode(input: String): ByteArray {
            var s = input.replace('-', '+').replace('_', '/')
            val pad = (4 - s.length % 4) % 4
            s += "=".repeat(pad)
            return Base64.getDecoder().decode(s)
        }

        fun base64UrlEncode(bytes: ByteArray): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

        /**
         * Canonical JSON matching `canonicalizeLicensePayload` in license-crypto.js / issue-lib.
         * Built without org.json so JVM unit tests can mint tokens.
         */
        fun canonicalizePayload(
            v: Int,
            kid: String,
            licenseId: String,
            installationId: String,
            issuedAt: Long,
            expiresAt: Long?,
            entitlements: List<String>,
        ): String {
            val ents =
                entitlements.joinToString(prefix = "[", postfix = "]") { e ->
                    "\"${escapeJsonString(e)}\""
                }
            val exp = expiresAt?.toString() ?: "null"
            return "{" +
                "\"v\":$v," +
                "\"kid\":\"${escapeJsonString(kid)}\"," +
                "\"licenseId\":\"${escapeJsonString(licenseId)}\"," +
                "\"installationId\":\"${escapeJsonString(installationId)}\"," +
                "\"issuedAt\":$issuedAt," +
                "\"expiresAt\":$exp," +
                "\"entitlements\":$ents" +
                "}"
        }

        fun escapeJsonString(value: String): String =
            buildString(value.length + 8) {
                for (ch in value) {
                    when (ch) {
                        '\\' -> append("\\\\")
                        '"' -> append("\\\"")
                        '\n' -> append("\\n")
                        '\r' -> append("\\r")
                        '\t' -> append("\\t")
                        else -> append(ch)
                    }
                }
            }

        fun jwkToEcPublicKey(jwk: LicensePublicKeys.EcP256Jwk): ECPublicKey {
            val xBytes = base64UrlDecode(jwk.x)
            val yBytes = base64UrlDecode(jwk.y)
            val params =
                AlgorithmParameters.getInstance("EC").apply {
                    init(ECGenParameterSpec("secp256r1"))
                }
            val ecSpec = params.getParameterSpec(ECParameterSpec::class.java)
            val point = ECPoint(BigInteger(1, xBytes), BigInteger(1, yBytes))
            val keySpec = ECPublicKeySpec(point, ecSpec)
            return KeyFactory.getInstance("EC").generatePublic(keySpec) as ECPublicKey
        }

        fun verifyP1363(
            publicKey: ECPublicKey,
            message: ByteArray,
            signatureP1363: ByteArray,
        ): Boolean {
            // Prefer native P1363 (Android API 23+ / some JDKs). Fallback: P1363→DER for JVM unit tests.
            try {
                val sig = Signature.getInstance("SHA256withECDSAinP1363Format")
                sig.initVerify(publicKey)
                sig.update(message)
                return sig.verify(signatureP1363)
            } catch (_: java.security.NoSuchAlgorithmException) {
                if (signatureP1363.size != 64) return false
                val der = p1363ToDer(signatureP1363)
                val sig = Signature.getInstance("SHA256withECDSA")
                sig.initVerify(publicKey)
                sig.update(message)
                return sig.verify(der)
            }
        }

        /** IEEE P1363 (r‖s, 32+32) → ASN.1 DER SEQUENCE for P-256. */
        fun p1363ToDer(p1363: ByteArray): ByteArray {
            require(p1363.size == 64) { "P-256 P1363 signature must be 64 bytes" }
            val r = p1363.copyOfRange(0, 32)
            val s = p1363.copyOfRange(32, 64)
            val rDer = integerDer(r)
            val sDer = integerDer(s)
            val seqLen = rDer.size + sDer.size
            return byteArrayOf(0x30, seqLen.toByte()) + rDer + sDer
        }

        fun derToP1363(der: ByteArray): ByteArray {
            // Minimal DER ECDSA parse for tests / interoperability checks.
            var i = 0
            require(der[i++] == 0x30.toByte())
            val seqLen = der[i++].toInt() and 0xff
            require(seqLen == der.size - 2)
            fun readInt(): ByteArray {
                require(der[i++] == 0x02.toByte())
                val len = der[i++].toInt() and 0xff
                val bytes = der.copyOfRange(i, i + len)
                i += len
                // Strip leading 0x00 sign padding.
                var start = 0
                while (start < bytes.size - 1 && bytes[start] == 0.toByte()) start++
                return bytes.copyOfRange(start, bytes.size)
            }
            val r = readInt()
            val s = readInt()
            val out = ByteArray(64)
            System.arraycopy(r, 0, out, 32 - r.size, r.size)
            System.arraycopy(s, 0, out, 64 - s.size, s.size)
            return out
        }

        private fun integerDer(raw32: ByteArray): ByteArray {
            var v = raw32
            // Drop leading zeros but keep one if high bit set needs pad.
            var start = 0
            while (start < v.size - 1 && v[start] == 0.toByte()) start++
            v = v.copyOfRange(start, v.size)
            val needsPad = (v[0].toInt() and 0x80) != 0
            val contentLen = v.size + if (needsPad) 1 else 0
            val out = ByteArray(2 + contentLen)
            out[0] = 0x02
            out[1] = contentLen.toByte()
            var o = 2
            if (needsPad) out[o++] = 0x00
            System.arraycopy(v, 0, out, o, v.size)
            return out
        }

        private fun Long.isFiniteNumber(): Boolean = this != Long.MAX_VALUE && this != Long.MIN_VALUE
    }
}

class Fb2VerifyException(
    val reason: String,
) : Exception(reason)
