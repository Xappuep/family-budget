package com.xappuep.familybudget.data.license

import android.content.Context
import java.io.File

/**
 * App-private license material under [Context.getNoBackupFilesDir].
 * Kept separate from the SQLCipher finance DB and Auto Backup.
 */
class LicenseStoragePaths(
    context: Context,
    testNamespace: String? = null,
) {
    private val root: File =
        if (testNamespace.isNullOrBlank()) {
            File(context.applicationContext.noBackupFilesDir, DIR_NAME).also { it.mkdirs() }
        } else {
            File(context.applicationContext.noBackupFilesDir, "$DIR_NAME/$testNamespace").also { it.mkdirs() }
        }

    val installationIdFile: File = File(root, "installation_id.txt")
    val accessRecordFile: File = File(root, "access_record.json")

    companion object {
        const val DIR_NAME = "license_storage"
    }
}
