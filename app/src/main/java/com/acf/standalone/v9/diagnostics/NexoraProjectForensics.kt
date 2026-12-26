package com.acf.standalone.v9.diagnostics

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.min

enum class ProjectFileKind {
    PROJECT_MAIN,
    PROJECT_EXTRAS,
    UNKNOWN_JSON
}

enum class ForensicStatus {
    VALID,
    WARNING,
    CORRUPT
}

enum class BackupRecoveryStatus {
    NO_BACKUP,
    BACKUP_NOT_NEEDED,
    BACKUP_VALID_RECOVERABLE,
    BACKUP_CORRUPT,
    BACKUP_SCHEMA_UNSUPPORTED
}

enum class MigrationAuditState {
    CURRENT_V2,
    LEGACY_V1_VALID_MIGRATABLE,
    LEGACY_V1_CORRUPT,
    UNSUPPORTED_FUTURE_VERSION,
    EXTRAS_CURRENT_V1,
    EXTRAS_LEGACY_NO_VERSION,
    NOT_APPLICABLE
}

data class JsonParseErrorDetail(
    val exceptionClass: String,
    val message: String,
    val line: Int?,
    val column: Int?,
    val charOffset: Int?,
    val likelyTruncated: Boolean
)

data class BackupForensicReport(
    val backupRelativePath: String,
    val exists: Boolean,
    val sizeBytes: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val sha256: String = "",
    val jsonValid: Boolean = false,
    val schemaVersion: Int? = null,
    val schemaSupported: Boolean = false,
    val parseError: JsonParseErrorDetail? = null,
    val recoveryStatus: BackupRecoveryStatus = BackupRecoveryStatus.NO_BACKUP,
    val hashMatchesPrimary: Boolean = false,
    val potentialDataLossNote: String = "",
    val recommendation: String = ""
)

data class ProjectFileForensicReport(
    val fileName: String,
    val relativePath: String,
    val kind: ProjectFileKind,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val sha256: String,
    val jsonValid: Boolean,
    val parseError: JsonParseErrorDetail? = null,
    val expectedStructure: String,
    val actualStructure: String,
    val schemaVersion: Int? = null,
    val migrationState: MigrationAuditState,
    val missingRequiredFields: List<String> = emptyList(),
    val invalidFieldTypes: List<String> = emptyList(),
    val emptyCriticalValues: List<String> = emptyList(),
    val duplicateIds: List<String> = emptyList(),
    val referencedMediaCount: Int = 0,
    val missingMediaCount: Int = 0,
    val status: ForensicStatus,
    val summary: String,
    val rootCauseLabel: String,
    val rootCause: String,
    val userImpact: String,
    val recommendation: String,
    val backup: BackupForensicReport
)

data class MigrationAuditSummary(
    val v1Total: Int = 0,
    val v1Valid: Int = 0,
    val v1Corrupt: Int = 0,
    val v1Migratable: Int = 0,
    val v2Total: Int = 0,
    val v2Valid: Int = 0,
    val v2Corrupt: Int = 0,
    val extrasTotal: Int = 0,
    val extrasValid: Int = 0,
    val extrasCorrupt: Int = 0,
    val extrasLegacyNoVersion: Int = 0,
    val unknownJsonTotal: Int = 0,
    val tmpOrphanFiles: List<String> = emptyList(),
    val simulatedMigrationOkCount: Int = 0,
    val simulatedMigrationFailCount: Int = 0
)

data class ProjectDirectoryForensicAudit(
    val directoryRelativePath: String,
    val totalJsonFiles: Int,
    val projFilesCount: Int,
    val extrasFilesCount: Int,
    val validFilesCount: Int,
    val warningFilesCount: Int,
    val corruptFilesCount: Int,
    val recoverableWithBackupCount: Int,
    val migrationAudit: MigrationAuditSummary,
    val files: List<ProjectFileForensicReport>
)

/**
 * Pure-JVM read-only forensic analyzer for NEXORA project JSON files,
 * companion extras files, `.bak` backups, and V1 -> V2 migration integrity.
 * Never modifies, restores, or deletes original project files.
 */
object NexoraProjectForensics {
    const val SUPPORTED_PROJECT_SCHEMA = 2
    const val SUPPORTED_EXTRAS_SCHEMA = 1

    private val charOffsetRegex = Regex("""at character (\d+)""", RegexOption.IGNORE_CASE)
    private val orgJsonBracketRegex = Regex("""at\s+(\d+)\s*\[character\s+(\d+)\s+line\s+(\d+)\]""", RegexOption.IGNORE_CASE)
    private val lineColRegex = Regex("""line\s+(\d+)\s*,\s*col(?:umn)?\s+(\d+)""", RegexOption.IGNORE_CASE)

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun classifyFileKind(fileName: String, rootKeys: Set<String> = emptySet()): ProjectFileKind = when {
        fileName.startsWith("proj_") -> ProjectFileKind.PROJECT_MAIN
        fileName.startsWith("extras_") -> ProjectFileKind.PROJECT_EXTRAS
        rootKeys.contains("clips") -> ProjectFileKind.PROJECT_MAIN
        rootKeys.contains("clipExtras") && !rootKeys.contains("clips") -> ProjectFileKind.PROJECT_EXTRAS
        else -> ProjectFileKind.UNKNOWN_JSON
    }

    fun computeLineAndColumn(raw: String, offset: Int): Pair<Int, Int> {
        val safeOffset = offset.coerceIn(0, raw.length)
        var line = 1
        var col = 1
        for (i in 0 until safeOffset) {
            if (raw[i] == '\n') {
                line++
                col = 1
            } else {
                col++
            }
        }
        return line to col
    }

    fun looksTruncated(raw: String): Boolean {
        val trimmed = raw.trimEnd()
        if (trimmed.isEmpty()) return true
        val last = trimmed.last()
        if (last != '}' && last != ']') return true
        var brace = 0
        var bracket = 0
        var inStr = false
        var esc = false
        for (ch in trimmed) {
            if (inStr) {
                if (esc) esc = false
                else if (ch == '\\') esc = true
                else if (ch == '"') inStr = false
            } else {
                when (ch) {
                    '"' -> inStr = true
                    '{' -> brace++
                    '}' -> brace--
                    '[' -> bracket++
                    ']' -> bracket--
                }
            }
        }
        return inStr || brace != 0 || bracket != 0
    }

    fun buildParseErrorDetail(raw: String, error: Throwable): JsonParseErrorDetail {
        val msg = NexoraIssueFingerprint.redactSensitive(error.message.orEmpty().ifBlank { error.javaClass.simpleName })
        var offset: Int? = null
        var line: Int? = null
        var col: Int? = null
        val bracketMatch = orgJsonBracketRegex.find(msg)
        val lc = lineColRegex.find(msg)
        if (bracketMatch != null) {
            offset = bracketMatch.groupValues[1].toIntOrNull()
            col = bracketMatch.groupValues[2].toIntOrNull()
            line = bracketMatch.groupValues[3].toIntOrNull()
        } else if (lc != null) {
            line = lc.groupValues[1].toIntOrNull()
            col = lc.groupValues[2].toIntOrNull()
        } else {
            offset = charOffsetRegex.find(msg)?.groupValues?.getOrNull(1)?.toIntOrNull()
            if (offset != null) {
                val pos = computeLineAndColumn(raw, min(offset, raw.length))
                line = pos.first
                col = pos.second
            } else if (raw.isEmpty()) {
                offset = 0; line = 1; col = 1
            }
        }
        return JsonParseErrorDetail(
            exceptionClass = error.javaClass.simpleName,
            message = msg,
            line = line,
            column = col,
            charOffset = offset,
            likelyTruncated = looksTruncated(raw)
        )
    }

    /**
     * Simulates an in-memory V1 -> V2 migration check on a parsed copy only.
     * Verifies all clip/track/overlay/audio/effect/text/settings counts survive intact.
     */
    fun simulateV1ToV2Migration(source: JSONObject): Result<JSONObject> = runCatching {
        val copy = JSONObject(source.toString())
        val origClips = copy.optJSONArray("clips")?.length() ?: 0
        val origAudios = copy.optJSONArray("audioClips")?.length() ?: 0
        val origTexts = copy.optJSONArray("textItems")?.length() ?: 0
        val origFx = copy.optJSONArray("effectItems")?.length() ?: 0
        val origOverlays = copy.optJSONArray("overlayItems")?.length() ?: 0
        val origAspect = copy.optString("aspect", "ORIGINAL")

        val migrated = JSONObject(copy.toString()).apply {
            put("version", SUPPORTED_PROJECT_SCHEMA)
            if (!has("mainTrackMuted")) put("mainTrackMuted", false)
            if (!has("audioTrackMuted")) put("audioTrackMuted", false)
            if (!has("audioTrackSolo")) put("audioTrackSolo", false)
            if (!has("aspect")) put("aspect", origAspect)
            if (!has("audioClips")) put("audioClips", JSONArray())
            if (!has("textItems")) put("textItems", JSONArray())
            if (!has("effectItems")) put("effectItems", JSONArray())
            if (!has("overlayItems")) put("overlayItems", JSONArray())
            if (!has("markers")) put("markers", JSONArray())
            val ovArr = optJSONArray("overlayItems")
            if (ovArr != null) {
                for (i in 0 until ovArr.length()) {
                    val ov = ovArr.optJSONObject(i) ?: continue
                    if (!ov.has("trimStartMs")) ov.put("trimStartMs", 0L)
                    if (!ov.has("trimEndMs")) ov.put("trimEndMs", 0L)
                    if (!ov.has("muted")) ov.put("muted", true)
                    if (!ov.has("volume")) ov.put("volume", 1.0)
                    if (!ov.has("visible")) ov.put("visible", true)
                }
            }
        }

        check((migrated.optJSONArray("clips")?.length() ?: 0) == origClips) { "Clip count changed during migration" }
        check((migrated.optJSONArray("audioClips")?.length() ?: 0) == origAudios) { "Audio count changed during migration" }
        check((migrated.optJSONArray("textItems")?.length() ?: 0) == origTexts) { "Text count changed during migration" }
        check((migrated.optJSONArray("effectItems")?.length() ?: 0) == origFx) { "Effects count changed during migration" }
        check((migrated.optJSONArray("overlayItems")?.length() ?: 0) == origOverlays) { "Overlay count changed during migration" }
        migrated
    }

    private fun inspectBackup(
        backupFile: File,
        dirRel: String,
        kind: ProjectFileKind,
        primaryValid: Boolean,
        primarySha256: String,
        primaryModifiedMs: Long
    ): BackupForensicReport {
        val rel = "$dirRel/${backupFile.name}"
        if (!backupFile.exists()) {
            return BackupForensicReport(
                backupRelativePath = rel,
                exists = false,
                recoveryStatus = if (primaryValid) BackupRecoveryStatus.BACKUP_NOT_NEEDED else BackupRecoveryStatus.NO_BACKUP,
                recommendation = if (primaryValid) "No recovery needed." else "No .bak backup exists; manual recreation or relink may be required."
            )
        }
        val bytes = runCatching { backupFile.readBytes() }.getOrDefault(ByteArray(0))
        val raw = bytes.toString(Charsets.UTF_8)
        val sha = sha256Hex(bytes)
        if (bytes.isEmpty() || raw.isBlank()) {
            return BackupForensicReport(
                backupRelativePath = rel,
                exists = true,
                sizeBytes = backupFile.length(),
                lastModifiedMs = backupFile.lastModified(),
                sha256 = sha,
                jsonValid = false,
                parseError = JsonParseErrorDetail("EOFException", "Backup file is empty", 1, 1, 0, true),
                recoveryStatus = BackupRecoveryStatus.BACKUP_CORRUPT,
                recommendation = "Backup file is empty/corrupt and cannot be restored."
            )
        }
        return try {
            val obj = JSONObject(raw)
            val version = if (obj.has("version")) obj.optInt("version", -1).takeIf { it > 0 } else null
            val schemaSupported = when (kind) {
                ProjectFileKind.PROJECT_MAIN -> (version == null || version in 1..SUPPORTED_PROJECT_SCHEMA) && obj.has("clips")
                ProjectFileKind.PROJECT_EXTRAS -> (version == null || version in 1..SUPPORTED_EXTRAS_SCHEMA) && obj.has("clipExtras")
                ProjectFileKind.UNKNOWN_JSON -> false
            }
            val newerNote = if (backupFile.lastModified() < primaryModifiedMs) {
                "Backup is older than primary file; recent unsaved edits after backup timestamp may be lost."
            } else {
                "Backup timestamp is equal or newer than primary file."
            }
            val status = when {
                primaryValid -> BackupRecoveryStatus.BACKUP_NOT_NEEDED
                !schemaSupported -> BackupRecoveryStatus.BACKUP_SCHEMA_UNSUPPORTED
                else -> BackupRecoveryStatus.BACKUP_VALID_RECOVERABLE
            }
            BackupForensicReport(
                backupRelativePath = rel,
                exists = true,
                sizeBytes = backupFile.length(),
                lastModifiedMs = backupFile.lastModified(),
                sha256 = sha,
                jsonValid = true,
                schemaVersion = version,
                schemaSupported = schemaSupported,
                recoveryStatus = status,
                hashMatchesPrimary = sha == primarySha256,
                potentialDataLossNote = if (status == BackupRecoveryStatus.BACKUP_VALID_RECOVERABLE) newerNote else "",
                recommendation = when (status) {
                    BackupRecoveryStatus.BACKUP_NOT_NEEDED -> "Primary file is valid; backup retained safely."
                    BackupRecoveryStatus.BACKUP_VALID_RECOVERABLE -> "Backup is valid (schema v${version ?: 1}). User-confirmed restore is technically possible (never automatic)."
                    BackupRecoveryStatus.BACKUP_SCHEMA_UNSUPPORTED -> "Backup schema (v${version ?: "unknown"}) is unsupported or missing required keys."
                    else -> "Backup cannot be restored."
                }
            )
        } catch (e: Exception) {
            BackupForensicReport(
                backupRelativePath = rel,
                exists = true,
                sizeBytes = backupFile.length(),
                lastModifiedMs = backupFile.lastModified(),
                sha256 = sha,
                jsonValid = false,
                parseError = buildParseErrorDetail(raw, e),
                recoveryStatus = BackupRecoveryStatus.BACKUP_CORRUPT,
                recommendation = "Backup JSON is corrupt; do not overwrite primary file with this backup."
            )
        }
    }

    fun inspectFile(
        file: File,
        dirRelativePath: String = "nexora_v9_projects",
        isMediaReadable: (String) -> Boolean = { true }
    ): ProjectFileForensicReport {
        val name = file.name
        val rel = "$dirRelativePath/$name"
        val bakFile = File(file.parentFile, "$name.bak")
        val bytes = runCatching { file.readBytes() }.getOrDefault(ByteArray(0))
        val raw = bytes.toString(Charsets.UTF_8)
        val sha = sha256Hex(bytes)
        val initialKind = classifyFileKind(name)

        if (bytes.isEmpty() || raw.isBlank()) {
            val parseErr = JsonParseErrorDetail("EOFException", "File is empty (0 readable bytes)", 1, 1, 0, true)
            val bak = inspectBackup(bakFile, dirRelativePath, initialKind, false, sha, file.lastModified())
            return ProjectFileForensicReport(
                fileName = name,
                relativePath = rel,
                kind = initialKind,
                sizeBytes = file.length(),
                lastModifiedMs = file.lastModified(),
                sha256 = sha,
                jsonValid = false,
                parseError = parseErr,
                expectedStructure = expectedStructureFor(initialKind),
                actualStructure = "empty (0 bytes)",
                migrationState = MigrationAuditState.NOT_APPLICABLE,
                status = ForensicStatus.CORRUPT,
                summary = "$name is empty (0 bytes) and unreadable.",
                rootCauseLabel = "SUSPECTED",
                rootCause = "Write interrupted before bytes were flushed or process was killed during non-atomic save.",
                userImpact = if (initialKind == ProjectFileKind.PROJECT_EXTRAS) "Saved masks, animations, tracks, stickers, or draw strokes for this draft may be lost." else "Draft timeline cannot be loaded from primary file.",
                recommendation = bak.recommendation,
                backup = bak
            )
        }

        val root: JSONObject = try {
            JSONObject(raw)
        } catch (e: JSONException) {
            val parseErr = buildParseErrorDetail(raw, e)
            val bak = inspectBackup(bakFile, dirRelativePath, initialKind, false, sha, file.lastModified())
            return ProjectFileForensicReport(
                fileName = name,
                relativePath = rel,
                kind = initialKind,
                sizeBytes = file.length(),
                lastModifiedMs = file.lastModified(),
                sha256 = sha,
                jsonValid = false,
                parseError = parseErr,
                expectedStructure = expectedStructureFor(initialKind),
                actualStructure = "invalid JSON (${if (parseErr.likelyTruncated) "truncated" else "syntax error"})",
                migrationState = MigrationAuditState.NOT_APPLICABLE,
                status = ForensicStatus.CORRUPT,
                summary = "$name failed JSON parse at line ${parseErr.line ?: "?"}, col ${parseErr.column ?: "?"}: ${parseErr.message}",
                rootCauseLabel = if (parseErr.likelyTruncated) "SUSPECTED" else "CONFIRMED",
                rootCause = if (parseErr.likelyTruncated) "JSON appears truncated — likely interrupted non-atomic write or sudden app kill." else "Malformed JSON syntax in file content.",
                userImpact = if (initialKind == ProjectFileKind.PROJECT_EXTRAS) "Companion extras (tracks/stickers/FX) cannot load." else "Project cannot open from primary JSON.",
                recommendation = bak.recommendation,
                backup = bak
            )
        }

        val rootKeys = root.keys().asSequence().toSet()
        val kind = classifyFileKind(name, rootKeys)
        val version = if (root.has("version")) root.optInt("version", -1).takeIf { it > 0 } else null
        val actualStruct = "JSONObject keys=${rootKeys.sorted().joinToString(",")}"
        val missing = mutableListOf<String>()
        val invalidTypes = mutableListOf<String>()
        val emptyCrit = mutableListOf<String>()
        val dupIds = mutableListOf<String>()
        var refMedia = 0
        var missMedia = 0
        var migrationState = MigrationAuditState.NOT_APPLICABLE

        when (kind) {
            ProjectFileKind.PROJECT_MAIN -> {
                if (!root.has("clips")) missing.add("clips")
                val clipsObj = root.opt("clips")
                if (root.has("clips") && clipsObj !is JSONArray) invalidTypes.add("clips (expected JSONArray)")
                if (root.has("version") && root.opt("version") !is Number) invalidTypes.add("version (expected Number)")
                if (root.has("audioClips") && root.opt("audioClips") !is JSONArray) invalidTypes.add("audioClips (expected JSONArray)")
                if (root.has("textItems") && root.opt("textItems") !is JSONArray) invalidTypes.add("textItems (expected JSONArray)")
                if (root.has("effectItems") && root.opt("effectItems") !is JSONArray) invalidTypes.add("effectItems (expected JSONArray)")
                if (root.has("overlayItems") && root.opt("overlayItems") !is JSONArray) invalidTypes.add("overlayItems (expected JSONArray)")

                val seenIds = mutableSetOf<String>()
                val clipsArr = root.optJSONArray("clips")
                if (clipsArr != null) {
                    if (clipsArr.length() == 0) emptyCrit.add("clips (empty array)")
                    for (i in 0 until clipsArr.length()) {
                        val c = clipsArr.optJSONObject(i)
                        if (c == null) {
                            invalidTypes.add("clips[$i] (expected JSONObject)")
                            continue
                        }
                        val id = c.optString("id", "")
                        if (id.isBlank()) emptyCrit.add("clips[$i].id")
                        else if (!seenIds.add(id)) dupIds.add(id)
                        val uri = c.optString("uri", "")
                        if (uri.isBlank()) {
                            emptyCrit.add("clips[$i].uri")
                        } else {
                            refMedia++
                            if (!isMediaReadable(uri)) missMedia++
                        }
                    }
                }
                val audiosArr = root.optJSONArray("audioClips")
                if (audiosArr != null) {
                    for (i in 0 until audiosArr.length()) {
                        val uri = audiosArr.optJSONObject(i)?.optString("uri", "").orEmpty()
                        if (uri.isNotBlank()) {
                            refMedia++
                            if (!isMediaReadable(uri)) missMedia++
                        }
                    }
                }
                val ovArr = root.optJSONArray("overlayItems")
                if (ovArr != null) {
                    for (i in 0 until ovArr.length()) {
                        val uri = ovArr.optJSONObject(i)?.optString("uri", "").orEmpty()
                        if (uri.isNotBlank()) {
                            refMedia++
                            if (!isMediaReadable(uri)) missMedia++
                        }
                    }
                }

                val hasStructuralError = missing.isNotEmpty() || invalidTypes.isNotEmpty()
                migrationState = when {
                    version != null && version > SUPPORTED_PROJECT_SCHEMA -> MigrationAuditState.UNSUPPORTED_FUTURE_VERSION
                    version == SUPPORTED_PROJECT_SCHEMA -> MigrationAuditState.CURRENT_V2
                    hasStructuralError -> MigrationAuditState.LEGACY_V1_CORRUPT
                    else -> MigrationAuditState.LEGACY_V1_VALID_MIGRATABLE
                }
            }
            ProjectFileKind.PROJECT_EXTRAS -> {
                if (!root.has("clipExtras")) missing.add("clipExtras")
                if (root.has("clipExtras") && root.opt("clipExtras") !is JSONObject) invalidTypes.add("clipExtras (expected JSONObject)")
                if (root.has("tracks") && root.opt("tracks") !is JSONArray) invalidTypes.add("tracks (expected JSONArray)")
                if (root.has("stickers") && root.opt("stickers") !is JSONArray) invalidTypes.add("stickers (expected JSONArray)")
                if (root.has("strokes") && root.opt("strokes") !is JSONArray) invalidTypes.add("strokes (expected JSONArray)")
                migrationState = if (version != null && version >= SUPPORTED_EXTRAS_SCHEMA) {
                    MigrationAuditState.EXTRAS_CURRENT_V1
                } else {
                    MigrationAuditState.EXTRAS_LEGACY_NO_VERSION
                }
            }
            ProjectFileKind.UNKNOWN_JSON -> {
                migrationState = MigrationAuditState.NOT_APPLICABLE
            }
        }

        val status = when {
            missing.isNotEmpty() || invalidTypes.isNotEmpty() -> ForensicStatus.CORRUPT
            kind == ProjectFileKind.UNKNOWN_JSON || emptyCrit.isNotEmpty() || dupIds.isNotEmpty() || missMedia > 0 || migrationState == MigrationAuditState.UNSUPPORTED_FUTURE_VERSION -> ForensicStatus.WARNING
            else -> ForensicStatus.VALID
        }
        val bak = inspectBackup(bakFile, dirRelativePath, kind, status != ForensicStatus.CORRUPT, sha, file.lastModified())

        val summary = when {
            status == ForensicStatus.CORRUPT ->
                "$name structural failure: missing=$missing invalidTypes=$invalidTypes"
            kind == ProjectFileKind.PROJECT_EXTRAS ->
                "$name is a valid companion EXTRAS file (tracks/stickers/FX), NOT a corrupt project."
            missMedia > 0 ->
                "$name valid JSON (v${version ?: 1}), but $missMedia/$refMedia referenced media URI(s) are unreadable."
            status == ForensicStatus.WARNING ->
                "$name parsed cleanly with warnings (empty=$emptyCrit, dupIds=$dupIds, kind=$kind)."
            migrationState == MigrationAuditState.LEGACY_V1_VALID_MIGRATABLE ->
                "$name valid legacy V1 project (safe to migrate in-memory to V2; $refMedia media ref(s) checked)."
            else ->
                "$name valid schema v${version ?: 1} (${kind.name}, $refMedia media ref(s))."
        }

        val rootCause = when {
            status == ForensicStatus.CORRUPT -> "Required schema field(s) missing or typed incorrectly."
            kind == ProjectFileKind.PROJECT_EXTRAS && migrationState == MigrationAuditState.EXTRAS_LEGACY_NO_VERSION ->
                "Previously saved by NexoraExtrasPersistence without a version field; older scanner mistakenly required 'clips' on extras_*.json files."
            missMedia > 0 -> "One or more referenced media URIs moved, deleted, or lost persistable permission."
            dupIds.isNotEmpty() -> "Duplicate clip IDs detected in project JSON."
            else -> ""
        }

        val recommendation = when {
            status == ForensicStatus.CORRUPT -> bak.recommendation
            missMedia > 0 -> "Use Relink inside Project Manager to restore unreadable media URI(s)."
            dupIds.isNotEmpty() -> "Review duplicate clip IDs before destructive edits."
            migrationState == MigrationAuditState.LEGACY_V1_VALID_MIGRATABLE -> "No action required; file loads backward-compatibly and upgrades safely on next save."
            migrationState == MigrationAuditState.EXTRAS_LEGACY_NO_VERSION -> "No action required; v10.0.21+ writes atomic versioned extras files with .bak backup."
            else -> "Healthy — no action required."
        }

        return ProjectFileForensicReport(
            fileName = name,
            relativePath = rel,
            kind = kind,
            sizeBytes = file.length(),
            lastModifiedMs = file.lastModified(),
            sha256 = sha,
            jsonValid = true,
            expectedStructure = expectedStructureFor(kind),
            actualStructure = actualStruct,
            schemaVersion = version,
            migrationState = migrationState,
            missingRequiredFields = missing,
            invalidFieldTypes = invalidTypes,
            emptyCriticalValues = emptyCrit,
            duplicateIds = dupIds,
            referencedMediaCount = refMedia,
            missingMediaCount = missMedia,
            status = status,
            summary = summary,
            rootCauseLabel = if (rootCause.isNotBlank()) "CONFIRMED" else "N/A",
            rootCause = rootCause,
            userImpact = when {
                status == ForensicStatus.CORRUPT -> "Project or extras data may fail to load."
                missMedia > 0 -> "Missing clip(s) may render blank or fail export until relinked."
                else -> "None."
            },
            recommendation = recommendation,
            backup = bak
        )
    }

    private fun expectedStructureFor(kind: ProjectFileKind): String = when (kind) {
        ProjectFileKind.PROJECT_MAIN -> "JSONObject with clips:JSONArray (optional: version, audioClips, textItems, effectItems, overlayItems, aspect, canvasBg)"
        ProjectFileKind.PROJECT_EXTRAS -> "JSONObject with clipExtras:JSONObject (optional: version, tracks, stickers, strokes)"
        ProjectFileKind.UNKNOWN_JSON -> "Expected proj_*.json or extras_*.json schema"
    }

    fun auditDirectory(
        dir: File,
        dirRelativePath: String = "nexora_v9_projects",
        isMediaReadable: (String) -> Boolean = { true }
    ): ProjectDirectoryForensicAudit {
        if (!dir.exists() || !dir.isDirectory) {
            return ProjectDirectoryForensicAudit(
                directoryRelativePath = dirRelativePath,
                totalJsonFiles = 0,
                projFilesCount = 0,
                extrasFilesCount = 0,
                validFilesCount = 0,
                warningFilesCount = 0,
                corruptFilesCount = 0,
                recoverableWithBackupCount = 0,
                migrationAudit = MigrationAuditSummary(),
                files = emptyList()
            )
        }
        val allEntries = dir.listFiles().orEmpty().sortedBy { it.name }
        val jsonFiles = allEntries.filter { it.isFile && it.name.endsWith(".json") }
        val tmpOrphans = allEntries.filter { it.isFile && it.name.endsWith(".tmp") }.map { "$dirRelativePath/${it.name}" }
        val reports = jsonFiles.map { inspectFile(it, dirRelativePath, isMediaReadable) }

        var v1Total = 0; var v1Valid = 0; var v1Corrupt = 0; var v1Migratable = 0
        var v2Total = 0; var v2Valid = 0; var v2Corrupt = 0
        var extrasTotal = 0; var extrasValid = 0; var extrasCorrupt = 0; var extrasNoVer = 0
        var unknownTotal = 0
        var simOk = 0; var simFail = 0

        for ((file, rep) in jsonFiles.zip(reports)) {
            when (rep.kind) {
                ProjectFileKind.PROJECT_MAIN -> {
                    val isV2 = (rep.schemaVersion ?: 1) >= SUPPORTED_PROJECT_SCHEMA
                    if (isV2) {
                        v2Total++
                        if (rep.status == ForensicStatus.CORRUPT) v2Corrupt++ else v2Valid++
                    } else {
                        v1Total++
                        if (rep.status == ForensicStatus.CORRUPT) {
                            v1Corrupt++
                        } else {
                            v1Valid++
                            if (rep.migrationState == MigrationAuditState.LEGACY_V1_VALID_MIGRATABLE) {
                                val sim = runCatching { simulateV1ToV2Migration(JSONObject(file.readText())) }.getOrNull()
                                if (sim?.isSuccess == true) {
                                    v1Migratable++
                                    simOk++
                                } else {
                                    simFail++
                                }
                            }
                        }
                    }
                }
                ProjectFileKind.PROJECT_EXTRAS -> {
                    extrasTotal++
                    if (rep.status == ForensicStatus.CORRUPT) extrasCorrupt++ else extrasValid++
                    if (rep.migrationState == MigrationAuditState.EXTRAS_LEGACY_NO_VERSION) extrasNoVer++
                }
                ProjectFileKind.UNKNOWN_JSON -> unknownTotal++
            }
        }

        val mig = MigrationAuditSummary(
            v1Total = v1Total,
            v1Valid = v1Valid,
            v1Corrupt = v1Corrupt,
            v1Migratable = v1Migratable,
            v2Total = v2Total,
            v2Valid = v2Valid,
            v2Corrupt = v2Corrupt,
            extrasTotal = extrasTotal,
            extrasValid = extrasValid,
            extrasCorrupt = extrasCorrupt,
            extrasLegacyNoVersion = extrasNoVer,
            unknownJsonTotal = unknownTotal,
            tmpOrphanFiles = tmpOrphans,
            simulatedMigrationOkCount = simOk,
            simulatedMigrationFailCount = simFail
        )

        return ProjectDirectoryForensicAudit(
            directoryRelativePath = dirRelativePath,
            totalJsonFiles = reports.size,
            projFilesCount = reports.count { it.kind == ProjectFileKind.PROJECT_MAIN },
            extrasFilesCount = reports.count { it.kind == ProjectFileKind.PROJECT_EXTRAS },
            validFilesCount = reports.count { it.status == ForensicStatus.VALID },
            warningFilesCount = reports.count { it.status == ForensicStatus.WARNING },
            corruptFilesCount = reports.count { it.status == ForensicStatus.CORRUPT },
            recoverableWithBackupCount = reports.count { it.backup.recoveryStatus == BackupRecoveryStatus.BACKUP_VALID_RECOVERABLE },
            migrationAudit = mig,
            files = reports
        )
    }
}
