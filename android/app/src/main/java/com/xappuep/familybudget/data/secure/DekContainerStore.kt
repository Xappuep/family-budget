package com.xappuep.familybudget.data.secure

import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Atomic persistence for the wrapped-DEK container. Never overwrites an existing
 * valid container on read failure.
 */
class DekContainerStore(
    private val paths: SecureStoragePaths,
) {
    fun exists(): Boolean = paths.dekContainerFile.exists()

    fun read(): DekContainer {
        val file = paths.dekContainerFile
        if (!file.exists()) {
            throw StorageFailure.DekContainerMissing()
        }
        return try {
            DekContainer.parse(file.readBytes())
        } catch (e: StorageFailure) {
            throw e
        } catch (t: Throwable) {
            throw StorageFailure.DekContainerCorrupt(t)
        }
    }

    /**
     * Writes container via temp file + rename. Refuses to replace an existing container.
     */
    fun writeNew(container: DekContainer) {
        if (paths.dekContainerFile.exists()) {
            throw StorageFailure.IncompleteInitialization(
                IllegalStateException("Refusing to overwrite existing DEK container"),
            )
        }
        val bytes = container.toByteArray()
        val temp = paths.dekContainerTempFile
        try {
            FileOutputStream(temp).use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            if (!temp.renameTo(paths.dekContainerFile)) {
                // Fallback for platforms where renameTo fails across edge cases.
                paths.dekContainerFile.outputStream().use { out ->
                    out.write(bytes)
                    out.fd.sync()
                }
                temp.delete()
            }
            if (!paths.dekContainerFile.exists()) {
                throw StorageFailure.InterruptedWrite()
            }
        } catch (e: StorageFailure) {
            runCatching { temp.delete() }
            throw e
        } catch (e: IOException) {
            runCatching { temp.delete() }
            if (e.message?.contains("No space", ignoreCase = true) == true ||
                e.message?.contains("ENOSPC", ignoreCase = true) == true
            ) {
                throw StorageFailure.InsufficientStorage(e)
            }
            throw StorageFailure.InterruptedWrite(e)
        }
    }

    fun deleteTempOnly() {
        paths.dekContainerTempFile.delete()
    }
}
