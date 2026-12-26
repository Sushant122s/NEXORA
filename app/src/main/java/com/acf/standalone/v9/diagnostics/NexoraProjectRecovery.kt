package com.acf.standalone.v9.diagnostics

import com.acf.standalone.v9.engine.NexoraAtomicFile
import java.io.File

data class SafeRestoreResult(
    val success: Boolean,
    val message: String,
    val preRestoreSnapshotName: String? = null,
    val restoredSha256: String? = null
)

/**
 * Pure-JVM user-confirmed backup restoration helper.
 *
 * Safety invariants:
 * - Never runs automatically during scans.
 * - Verifies `.bak` is valid JSON with a supported schema BEFORE touching primary.
 * - Writes a timestamped `.pre_restore_<ts>.bak` snapshot of the original primary file first.
 * - Uses atomic write (`fsync` + rename) and verifies post-restore SHA-256 matches the backup.
 */
object NexoraProjectRecovery {

    fun restoreFromBackupSafely(
        primaryFile: File,
        nowMs: Long = System.currentTimeMillis()
    ): SafeRestoreResult {
        val dir = primaryFile.parentFile ?: return SafeRestoreResult(false, "Invalid project directory.")
        val backupFile = File(dir, "${primaryFile.name}.bak")
        if (!backupFile.exists() || backupFile.length() == 0L) {
            return SafeRestoreResult(false, "No readable .bak backup found for ${primaryFile.name}.")
        }

        val forensic = NexoraProjectForensics.inspectFile(primaryFile, dir.name)
        if (forensic.backup.recoveryStatus != BackupRecoveryStatus.BACKUP_VALID_RECOVERABLE) {
            return SafeRestoreResult(
                false,
                "Backup is not eligible for recovery (${forensic.backup.recoveryStatus.name}): ${forensic.backup.recommendation}"
            )
        }

        val backupBytes = runCatching { backupFile.readBytes() }.getOrElse {
            return SafeRestoreResult(false, "Failed to read backup file: ${it.message}")
        }
        val expectedSha = NexoraProjectForensics.sha256Hex(backupBytes)
        val backupText = backupBytes.toString(Charsets.UTF_8)

        // Step 1: Create timestamped rollback snapshot of the existing primary file
        var snapshotName: String? = null
        if (primaryFile.exists()) {
            val snapFile = File(dir, "${primaryFile.name}.pre_restore_$nowMs.bak")
            val copied = runCatching { primaryFile.copyTo(snapFile, overwrite = true) }.isSuccess
            if (!copied) {
                return SafeRestoreResult(false, "Could not create pre-restore rollback snapshot; aborting safely.")
            }
            snapshotName = snapFile.name
        }

        // Step 2: Atomic write of verified backup content
        val wrote = NexoraAtomicFile.writeUtf8Atomic(primaryFile, backupText)
        if (!wrote) {
            return SafeRestoreResult(false, "Atomic restore write failed; original snapshot retained ($snapshotName).", snapshotName)
        }

        // Step 3: Post-restore SHA-256 verification
        val actualSha = NexoraProjectForensics.sha256Hex(primaryFile.readBytes())
        if (actualSha != expectedSha) {
            return SafeRestoreResult(
                false,
                "Post-restore SHA-256 mismatch; rollback snapshot preserved ($snapshotName).",
                snapshotName,
                actualSha
            )
        }

        return SafeRestoreResult(
            success = true,
            message = "Restored ${primaryFile.name} from .bak (verified SHA-256). Rollback snapshot: ${snapshotName ?: "none"}.",
            preRestoreSnapshotName = snapshotName,
            restoredSha256 = actualSha
        )
    }
}
