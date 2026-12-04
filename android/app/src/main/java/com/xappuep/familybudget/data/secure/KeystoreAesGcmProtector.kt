package com.xappuep.familybudget.data.secure

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Wraps/unwraps the DB DEK with an AES-256-GCM key held in Android Keystore.
 * Does not claim strongbox/hardware-backed storage without device proof.
 */
class KeystoreAesGcmProtector(
    private val alias: String = DEFAULT_ALIAS,
) {
    fun ensureKeyExists() {
        try {
            if (getSecretKeyOrNull() != null) return
            val keyGenerator =
                KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec =
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        } catch (t: Throwable) {
            throw StorageFailure.KeystoreUnavailable(t)
        }
    }

    fun hasAlias(): Boolean = getSecretKeyOrNull() != null

    fun wrapDek(plaintextDek: ByteArray): DekContainer {
        try {
            ensureKeyExists()
            val key = getSecretKeyOrNull() ?: throw StorageFailure.KeystoreUnavailable()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val ciphertextWithTag = cipher.doFinal(plaintextDek)
            return DekContainer(
                version = DekContainer.CURRENT_VERSION,
                iv = iv,
                ciphertextWithTag = ciphertextWithTag,
            )
        } catch (e: StorageFailure) {
            throw e
        } catch (t: Throwable) {
            throw StorageFailure.KeystoreUnavailable(t)
        }
    }

    fun unwrapDek(container: DekContainer): ByteArray {
        if (!hasAlias()) {
            throw StorageFailure.KeystoreAliasMissing()
        }
        try {
            val key = getSecretKeyOrNull() ?: throw StorageFailure.KeystoreAliasMissing()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_BITS, container.iv)
            cipher.init(Cipher.DECRYPT_MODE, key, spec)
            return cipher.doFinal(container.ciphertextWithTag)
        } catch (e: StorageFailure) {
            throw e
        } catch (t: Throwable) {
            throw StorageFailure.DekUnwrapFailed(t)
        }
    }

    private fun getSecretKeyOrNull(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val entry = keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry
            entry?.secretKey
        } catch (t: Throwable) {
            throw StorageFailure.KeystoreUnavailable(t)
        }
    }

    companion object {
        const val DEFAULT_ALIAS: String = "fb_sqlcipher_dek_wrap_v1"
        const val ANDROID_KEYSTORE: String = "AndroidKeyStore"
        const val TRANSFORMATION: String = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS: Int = 128
    }
}
