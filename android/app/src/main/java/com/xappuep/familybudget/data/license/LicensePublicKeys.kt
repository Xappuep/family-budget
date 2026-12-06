package com.xappuep.familybudget.data.license

/**
 * Production public JWKs for FB2 verification only.
 * Private K1 material must never ship in the APK.
 */
object LicensePublicKeys {
    data class EcP256Jwk(
        val kid: String,
        val kty: String = "EC",
        val crv: String = "P-256",
        val x: String,
        val y: String,
    )

    /** Same coordinates as `license-public-keys.js` K1. */
    val K1 =
        EcP256Jwk(
            kid = LicenseConstants.PRODUCTION_KID,
            x = "zFIjqKcFRZugf2VCVXHll4_2xZJiHXHZO9TTEqzBIzk",
            y = "d5YeFHkxShFYtN0obVxbc2GQgbaP7vNxVmZ7dT_ogVk",
        )

    val PRODUCTION: Map<String, EcP256Jwk> = mapOf(K1.kid to K1)
}
