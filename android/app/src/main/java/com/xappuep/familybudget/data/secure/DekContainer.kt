package com.xappuep.familybudget.data.secure

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Versioned on-disk format for Keystore-wrapped DEK (no plaintext key material).
 *
 * Layout (big-endian):
 * - magic ASCII "FBDEK1" (6)
 * - version uint16 (2) = 1
 * - ivLength uint16 (2)
 * - ciphertextLength uint32 (4)  // ciphertext || GCM tag from Cipher.doFinal
 * - iv
 * - ciphertextWithTag
 */
data class DekContainer(
    val version: Int,
    val iv: ByteArray,
    val ciphertextWithTag: ByteArray,
) {
    fun toByteArray(): ByteArray {
        val size = HEADER_SIZE + iv.size + ciphertextWithTag.size
        val buffer =
            ByteBuffer.allocate(size).order(ByteOrder.BIG_ENDIAN)
        buffer.put(MAGIC)
        buffer.putShort(version.toShort())
        buffer.putShort(iv.size.toShort())
        buffer.putInt(ciphertextWithTag.size)
        buffer.put(iv)
        buffer.put(ciphertextWithTag)
        return buffer.array()
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DekContainer) return false
        return version == other.version &&
            iv.contentEquals(other.iv) &&
            ciphertextWithTag.contentEquals(other.ciphertextWithTag)
    }

    override fun hashCode(): Int {
        var result = version
        result = 31 * result + iv.contentHashCode()
        result = 31 * result + ciphertextWithTag.contentHashCode()
        return result
    }

    companion object {
        val MAGIC: ByteArray = byteArrayOf('F'.code.toByte(), 'B'.code.toByte(), 'D'.code.toByte(), 'E'.code.toByte(), 'K'.code.toByte(), '1'.code.toByte())
        const val CURRENT_VERSION: Int = 1
        private const val HEADER_SIZE: Int = 6 + 2 + 2 + 4

        fun parse(bytes: ByteArray): DekContainer {
            if (bytes.size < HEADER_SIZE) {
                throw StorageFailure.DekContainerCorrupt()
            }
            val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN)
            val magic = ByteArray(MAGIC.size)
            buffer.get(magic)
            if (!magic.contentEquals(MAGIC)) {
                throw StorageFailure.DekContainerCorrupt()
            }
            val version = buffer.short.toInt() and 0xFFFF
            if (version != CURRENT_VERSION) {
                throw StorageFailure.DekContainerCorrupt()
            }
            val ivLen = buffer.short.toInt() and 0xFFFF
            val cipherLen = buffer.int
            if (ivLen <= 0 || cipherLen <= 0 || buffer.remaining() != ivLen + cipherLen) {
                throw StorageFailure.DekContainerCorrupt()
            }
            val iv = ByteArray(ivLen)
            buffer.get(iv)
            val ciphertext = ByteArray(cipherLen)
            buffer.get(ciphertext)
            return DekContainer(version = version, iv = iv, ciphertextWithTag = ciphertext)
        }
    }
}
