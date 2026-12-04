package com.xappuep.familybudget.data.secure

import android.content.Context
import java.io.File

/**
 * All sensitive durable files live under [Context.getNoBackupFilesDir] for defense-in-depth
 * (also excluded by allowBackup=false + dataExtractionRules).
 */
class SecureStoragePaths(
    context: Context,
    /** Optional isolated subdirectory for instrumented destructive tests / import wizard synth. */
    testNamespace: String? = null,
) {
    /** Production path when null/blank; synthetic isolated when set. */
    val testNamespace: String? = testNamespace?.takeIf { it.isNotBlank() }

    /** True only for namespaced synth/test storage — required for Replace until 10.12. */
    val isSyntheticIsolated: Boolean = this.testNamespace != null

    private val root: File =
        if (this.testNamespace == null) {
            File(context.applicationContext.noBackupFilesDir, DIR_NAME).also { it.mkdirs() }
        } else {
            File(context.applicationContext.noBackupFilesDir, "$DIR_NAME/${this.testNamespace}").also { it.mkdirs() }
        }
    val dekContainerFile: File = File(root, DEK_FILE)
    val dekContainerTempFile: File = File(root, DEK_TEMP_FILE)
    val databaseFile: File = File(root, DB_FILE)
    val initMarkerFile: File = File(root, INIT_MARKER)

    fun databaseWalFile(): File = File(root, "$DB_FILE-wal")

    fun databaseShmFile(): File = File(root, "$DB_FILE-shm")

    fun databaseJournalFile(): File = File(root, "$DB_FILE-journal")

    fun anyDatabaseArtifactExists(): Boolean =
        databaseFile.exists() ||
            databaseWalFile().exists() ||
            databaseShmFile().exists() ||
            databaseJournalFile().exists()

    fun listExistingArtifacts(): List<File> =
        listOf(
            dekContainerFile,
            databaseFile,
            databaseWalFile(),
            databaseShmFile(),
            databaseJournalFile(),
            initMarkerFile,
        ).filter { it.exists() }

    companion object {
        const val DIR_NAME: String = "secure_storage"
        const val DEK_FILE: String = "dek_v1.bin"
        const val DEK_TEMP_FILE: String = "dek_v1.bin.tmp"
        const val DB_FILE: String = "family_budget_secure.db"
        const val INIT_MARKER: String = "init_in_progress.marker"
    }
}
