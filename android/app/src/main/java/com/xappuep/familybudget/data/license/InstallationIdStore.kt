package com.xappuep.familybudget.data.license

import java.io.File
import java.util.UUID

/**
 * Persistent Android Installation ID (UUID). Not a hardware identifier.
 * Survives app restart, APK upgrade, and finance-table reset.
 * Missing/corrupt ID never grants license bypass — licenses bind to the current ID only.
 */
class InstallationIdStore(
    private val file: File,
    private val uuidGenerator: () -> String = { UUID.randomUUID().toString().lowercase() },
) {
    @Synchronized
    fun getOrCreate(): String {
        val existing = readValidOrNull()
        if (existing != null) return existing
        val created = normalizeUuid(uuidGenerator())
            ?: error("uuid generator produced invalid installation id")
        atomicWrite(created)
        return created
    }

    @Synchronized
    fun readValidOrNull(): String? {
        if (!file.exists()) return null
        return runCatching {
            normalizeUuid(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    /**
     * If the on-disk value is missing or corrupt, create a fresh ID.
     * Previously issued licenses for the old ID will fail installation binding (fail-closed).
     */
    @Synchronized
    fun repairIfNeeded(): String {
        val valid = readValidOrNull()
        if (valid != null) return valid
        // Corrupt/non-UUID content: replace; never treat as unbound.
        if (file.exists()) {
            runCatching { file.delete() }
        }
        return getOrCreate()
    }

    private fun atomicWrite(value: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(value, Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(value, Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        private val UUID_PATTERN =
            Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE)

        fun normalizeUuid(raw: String?): String? {
            val v = raw?.trim()?.lowercase().orEmpty()
            return if (UUID_PATTERN.matches(v)) v else null
        }
    }
}
