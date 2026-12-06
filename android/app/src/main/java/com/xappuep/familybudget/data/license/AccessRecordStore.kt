package com.xappuep.familybudget.data.license

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class AccessRecordStore(
    private val file: File,
) {
    @Synchronized
    fun readOrNull(): AccessRecord? {
        if (!file.exists()) return null
        return runCatching {
            parse(file.readText(Charsets.UTF_8))
        }.getOrNull()
    }

    @Synchronized
    fun write(record: AccessRecord) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(serialize(record), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(serialize(record), Charsets.UTF_8)
            tmp.delete()
        }
    }

    companion object {
        fun serialize(record: AccessRecord): String {
            val o = JSONObject()
            o.put("version", record.version)
            o.put("firstStartedAt", record.firstStartedAt)
            o.put("maxSeenAt", record.maxSeenAt)
            o.put("entitlements", JSONArray(record.entitlements))
            if (record.activatedAt != null) {
                o.put("activatedAt", record.activatedAt)
            } else {
                o.put("activatedAt", JSONObject.NULL)
            }
            if (record.activationKind != null) {
                o.put("activationKind", record.activationKind)
            } else {
                o.put("activationKind", JSONObject.NULL)
            }
            o.put("licenseProofs", JSONArray(record.licenseProofs))
            return o.toString()
        }

        fun parse(raw: String): AccessRecord? {
            val o = JSONObject(raw)
            val first = o.optLong("firstStartedAt", -1L)
            if (first <= 0L) return null
            val maxSeen = o.optLong("maxSeenAt", first).let { if (it > 0L) it else first }
            val entitlements = mutableListOf<String>()
            val entArr = o.optJSONArray("entitlements")
            if (entArr != null) {
                for (i in 0 until entArr.length()) {
                    val s = entArr.optString(i, "")
                    if (s.isNotEmpty()) entitlements.add(s)
                }
            }
            val proofs = mutableListOf<String>()
            val proofArr = o.optJSONArray("licenseProofs")
            if (proofArr != null) {
                for (i in 0 until proofArr.length()) {
                    val s = proofArr.optString(i, "").trim().replace(Regex("[ \\t\\r\\n]+"), "")
                    if (s.startsWith(LicenseConstants.TOKEN_PREFIX) &&
                        s.length <= LicenseConstants.TOKEN_MAX_LENGTH &&
                        s !in proofs
                    ) {
                        proofs.add(s)
                    }
                }
            }
            val activatedAt =
                if (o.isNull("activatedAt")) {
                    null
                } else {
                    o.optLong("activatedAt").takeIf { it > 0L }
                }
            val kind =
                if (o.isNull("activationKind")) {
                    null
                } else {
                    o.optString("activationKind", "").ifBlank { null }
                }
            return AccessRecord(
                version = o.optInt("version", AccessRecord.ACCESS_RECORD_VERSION),
                firstStartedAt = first,
                maxSeenAt = maxSeen,
                entitlements = entitlements,
                activatedAt = activatedAt,
                activationKind = kind,
                licenseProofs = proofs,
            )
        }
    }
}
