package com.xappuep.familybudget.data.secure

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DekContainerTest {
    @Test
    fun roundTrip_preservesIvAndCiphertext() {
        val original =
            DekContainer(
                version = DekContainer.CURRENT_VERSION,
                iv = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
                ciphertextWithTag = byteArrayOf(9, 8, 7, 6, 5, 4, 3, 2, 1, 0, 11, 12, 13, 14, 15, 16),
            )
        val parsed = DekContainer.parse(original.toByteArray())
        assertEquals(original.version, parsed.version)
        assertArrayEquals(original.iv, parsed.iv)
        assertArrayEquals(original.ciphertextWithTag, parsed.ciphertextWithTag)
    }

    @Test
    fun parse_rejectsBadMagic() {
        assertThrows(StorageFailure.DekContainerCorrupt::class.java) {
            DekContainer.parse(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10))
        }
    }

    @Test
    fun rawKeyPassphrase_hasExpectedForm() {
        val dek = ByteArray(32) { it.toByte() }
        val phrase = String(DatabaseKeyManager.toSqlCipherRawKeyPassphrase(dek), Charsets.UTF_8)
        assertEquals(true, phrase.startsWith("x'"))
        assertEquals(true, phrase.endsWith("'"))
        assertEquals(2 + 64 + 1, phrase.length)
    }
}
