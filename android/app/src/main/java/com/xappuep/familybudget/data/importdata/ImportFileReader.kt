package com.xappuep.familybudget.data.importdata

import android.content.ContentResolver
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Reads a user-selected document via SAF / ContentResolver.
 * No broad storage permission; no permanent plaintext copy on disk.
 */
object ImportFileReader {
    sealed class ReadResult {
        data class Ok(
            val bytes: ByteArray,
            val displayName: String?,
        ) : ReadResult()

        data class Err(
            val messageRu: String,
        ) : ReadResult()
    }

    fun readUtf8Limited(
        resolver: ContentResolver,
        uri: Uri,
        displayName: String? = null,
        maxBytes: Int = PwaImportLimits.MAX_BYTES,
    ): ReadResult {
        return try {
            val cr = resolver.openAssetFileDescriptor(uri, "r")
            if (cr != null) {
                cr.use { afd ->
                    val declared = afd.length
                    if (declared >= 0 && declared > maxBytes) {
                        return ReadResult.Err(
                            "Превышен размер файла (${declared} байт). Максимум ${maxBytes / (1024 * 1024)} МБ.",
                        )
                    }
                }
            }
            val stream =
                resolver.openInputStream(uri)
                    ?: return ReadResult.Err("Файл недоступен для чтения.")
            stream.use { input ->
                val out = ByteArrayOutputStream(minOf(64 * 1024, maxBytes))
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) {
                        return ReadResult.Err(
                            "Превышен размер файла. Максимум ${maxBytes / (1024 * 1024)} МБ.",
                        )
                    }
                    out.write(buf, 0, n)
                }
                val bytes = out.toByteArray()
                decodeStrictUtf8(bytes)?.let { return ReadResult.Err(it) }
                ReadResult.Ok(bytes, displayName)
            }
        } catch (_: SecurityException) {
            ReadResult.Err("Файл недоступен (нет разрешения на чтение).")
        } catch (_: Exception) {
            ReadResult.Err("Ошибка чтения файла.")
        }
    }

    /** Returns error message if not strict UTF-8; null if OK. */
    fun decodeStrictUtf8(bytes: ByteArray): String? {
        return try {
            val decoder =
                StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
            decoder.decode(java.nio.ByteBuffer.wrap(bytes))
            null
        } catch (_: CharacterCodingException) {
            "Файл не является корректным UTF-8."
        }
    }
}
