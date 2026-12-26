package com.acf.standalone.v9.diagnostics

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NexoraDiagnosticReportExporter {
    private fun fmtTime(ms: Long): String {
        if (ms <= 0L) return "unknown"
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(ms))
    }

    private fun redact(s: String): String = NexoraIssueFingerprint.redactSensitive(s)

    fun toMarkdown(summary: NexoraScanSummary): String = buildString {
        appendLine("# NEXORA Smart Bug Detector Report")
        appendLine("- **Scan ID:** `${summary.scanId}`")
        appendLine("- **Mode:** ${summary.mode.label}")
        appendLine("- **Timestamp:** ${fmtTime(summary.timestampMs)}")
        appendLine("- **App Version:** `${summary.appVersionName}` (code `${summary.appVersionCode}`)")
        appendLine("- **Device:** ${redact(summary.deviceLabel)} (Android SDK ${summary.sdkInt})")
        appendLine("- **Overall Health:** **${summary.overallHealth.label}** (${summary.healthScore}/100)")
        if (summary.cancelled) {
            appendLine("- **Note:** Scan was cancelled before all modules finished.")
        }
        appendLine()
        appendLine("## Summary Counts")
        appendLine("- Total checks: ${summary.totalChecks}")
        appendLine("- Passed: ${summary.passedCount} | Failed: ${summary.failedCount} | Warning: ${summary.warningCount} | Skipped: ${summary.skippedCount} | Not Supported: ${summary.notSupportedCount}")
        appendLine("- Severity: Critical=${summary.criticalCount}, High=${summary.highCount}, Medium=${summary.mediumCount}, Low=${summary.lowCount}")
        appendLine("- Lifecycle: NEW=${summary.newIssues.size}, KNOWN=${summary.knownIssues.size}, RESOLVED=${summary.resolvedIssues.size}, REGRESSED=${summary.regressedIssues.size}, UNVERIFIED=${summary.unverifiedIssues.size}")
        appendLine()

        fun appendIssueGroup(label: String, list: List<NexoraIssueRecord>) {
            if (list.isEmpty()) return
            appendLine("## $label (${list.size})")
            list.forEach { issue ->
                appendLine("- **[${issue.severity}]** `${issue.issueId}` (${issue.module.code}: ${issue.module.displayName}) — ${redact(issue.title)}")
                appendLine("  - Confidence: ${issue.confidence} | Seen: ${issue.occurrences}x (first: ${fmtTime(issue.firstSeenMs)}, last: ${fmtTime(issue.lastSeenMs)})")
                appendLine("  - Summary: ${redact(issue.summary)}")
                if (issue.evidence.isNotBlank()) appendLine("  - Evidence: ${redact(issue.evidence)}")
                if (issue.rootCause.isNotBlank()) appendLine("  - Root Cause (${issue.rootCauseLabel}): ${redact(issue.rootCause)}")
                if (issue.suggestedFix.isNotBlank()) appendLine("  - Suggested Fix: ${redact(issue.suggestedFix)}")
            }
            appendLine()
        }

        appendIssueGroup("Regressed Issues", summary.regressedIssues)
        appendIssueGroup("New Issues", summary.newIssues)
        appendIssueGroup("Known Issues", summary.knownIssues)
        appendIssueGroup("Resolved Issues", summary.resolvedIssues)
        appendIssueGroup("Unverified Issues", summary.unverifiedIssues)

        summary.forensicAudit?.let { fa ->
            val mig = fa.migrationAudit
            appendLine("## Project Files & V1→V2 Migration Forensic Audit")
            appendLine("- Directory: `${fa.directoryRelativePath}` | Total JSON: ${fa.totalJsonFiles} (`proj_*`: ${fa.projFilesCount}, `extras_*`: ${fa.extrasFilesCount})")
            appendLine("- Status: Valid=${fa.validFilesCount}, Warning=${fa.warningFilesCount}, Corrupt=${fa.corruptFilesCount}, RecoverableViaBackup=${fa.recoverableWithBackupCount}")
            appendLine("- V1 Projects: total=${mig.v1Total}, valid=${mig.v1Valid}, corrupt=${mig.v1Corrupt}, safelyMigratable=${mig.v1Migratable} (in-memory sim ok=${mig.simulatedMigrationOkCount}, fail=${mig.simulatedMigrationFailCount})")
            appendLine("- V2 Projects: total=${mig.v2Total}, valid=${mig.v2Valid}, corrupt=${mig.v2Corrupt}")
            appendLine("- Extras Files: total=${mig.extrasTotal}, valid=${mig.extrasValid}, corrupt=${mig.extrasCorrupt}, legacyNoVersion=${mig.extrasLegacyNoVersion}")
            if (mig.tmpOrphanFiles.isNotEmpty()) appendLine("- Orphan `.tmp` files: ${mig.tmpOrphanFiles.joinToString(", ")}")
            appendLine()
            fa.files.forEach { f ->
                appendLine("### `${f.relativePath}` — ${f.status} (${f.kind})")
                appendLine("- Size: ${f.sizeBytes} B | Schema: ${f.schemaVersion ?: "none"} | Migration: ${f.migrationState} | SHA-256: `${f.sha256}`")
                appendLine("- Structure: expected=`${f.expectedStructure}` | actual=`${redact(f.actualStructure)}`")
                f.parseError?.let { pe ->
                    appendLine("- Parse Error: `${pe.exceptionClass}` at line ${pe.line ?: "?"}, col ${pe.column ?: "?"}, offset ${pe.charOffset ?: "?"} (truncated=${pe.likelyTruncated}): ${redact(pe.message)}")
                }
                if (f.missingRequiredFields.isNotEmpty()) appendLine("- Missing fields: ${f.missingRequiredFields.joinToString(", ")}")
                if (f.invalidFieldTypes.isNotEmpty()) appendLine("- Invalid types: ${f.invalidFieldTypes.joinToString(", ")}")
                if (f.emptyCriticalValues.isNotEmpty()) appendLine("- Empty critical: ${f.emptyCriticalValues.joinToString(", ")}")
                if (f.duplicateIds.isNotEmpty()) appendLine("- Duplicate IDs: ${f.duplicateIds.joinToString(", ")}")
                appendLine("- Media refs: ${f.referencedMediaCount} (missing/unreadable: ${f.missingMediaCount})")
                appendLine("- Backup (`${f.backup.backupRelativePath}`): exists=${f.backup.exists}, status=${f.backup.recoveryStatus}, schema=${f.backup.schemaVersion ?: "none"}, valid=${f.backup.jsonValid}")
                if (f.backup.potentialDataLossNote.isNotBlank()) appendLine("  - Data loss note: ${f.backup.potentialDataLossNote}")
                if (f.rootCause.isNotBlank()) appendLine("- Root Cause (${f.rootCauseLabel}): ${redact(f.rootCause)}")
                if (f.recommendation.isNotBlank()) appendLine("- Recommendation: ${redact(f.recommendation)}")
                appendLine()
            }
        }

        val ranked = (summary.regressedIssues + summary.newIssues + summary.knownIssues)
            .sortedBy { it.severity.ordinal }
        if (ranked.isNotEmpty()) {
            appendLine("## Risk Ranking & Recommended Fix Sequence")
            ranked.forEachIndexed { i, iss ->
                appendLine("${i + 1}. **[${iss.severity}]** `${iss.issueId}` (${iss.module.code}) — ${redact(iss.title)} → ${redact(iss.suggestedFix.ifBlank { "Investigate evidence." })}")
            }
            appendLine()
        }

        val skipped = summary.results.filter {
            it.status == DiagnosticStatus.SKIPPED || it.status == DiagnosticStatus.NOT_SUPPORTED
        }
        if (skipped.isNotEmpty()) {
            appendLine("## Skipped / Unsupported Checks (${skipped.size})")
            skipped.forEach { r ->
                appendLine("- [${r.status}] `${r.module.code}` ${r.title}: ${redact(r.summary)}")
            }
            appendLine()
        }

        if (summary.limitations.isNotEmpty()) {
            appendLine("## Scan Limitations")
            summary.limitations.forEach { appendLine("- ${redact(it)}") }
            appendLine()
        }

        appendLine("*Note: All sensitive tokens, credentials, emails, and private media URI paths are automatically redacted.*")
    }

    fun toJson(summary: NexoraScanSummary): String {
        fun issueToJson(rec: NexoraIssueRecord) = JSONObject().apply {
            put("issueId", rec.issueId)
            put("fingerprint", rec.fingerprint)
            put("module", rec.module.name)
            put("severity", rec.severity.name)
            put("confidence", rec.confidence.name)
            put("lifecycle", rec.lifecycle.name)
            put("title", redact(rec.title))
            put("summary", redact(rec.summary))
            put("evidence", redact(rec.evidence))
            put("rootCauseLabel", rec.rootCauseLabel)
            put("rootCause", redact(rec.rootCause))
            put("suggestedFix", redact(rec.suggestedFix))
            put("occurrences", rec.occurrences)
            put("firstSeenMs", rec.firstSeenMs)
            put("lastSeenMs", rec.lastSeenMs)
        }

        val root = JSONObject().apply {
            put("scanId", summary.scanId)
            put("mode", summary.mode.name)
            put("timestampMs", summary.timestampMs)
            put("appVersionName", summary.appVersionName)
            put("appVersionCode", summary.appVersionCode)
            put("deviceLabel", redact(summary.deviceLabel))
            put("sdkInt", summary.sdkInt)
            put("overallHealth", summary.overallHealth.name)
            put("healthScore", summary.healthScore)
            put("cancelled", summary.cancelled)
            put("counts", JSONObject().apply {
                put("total", summary.totalChecks)
                put("passed", summary.passedCount)
                put("failed", summary.failedCount)
                put("warning", summary.warningCount)
                put("skipped", summary.skippedCount)
                put("notSupported", summary.notSupportedCount)
                put("critical", summary.criticalCount)
                put("high", summary.highCount)
                put("medium", summary.mediumCount)
                put("low", summary.lowCount)
            })
            put("issues", JSONObject().apply {
                put("new", JSONArray().apply { summary.newIssues.forEach { put(issueToJson(it)) } })
                put("known", JSONArray().apply { summary.knownIssues.forEach { put(issueToJson(it)) } })
                put("resolved", JSONArray().apply { summary.resolvedIssues.forEach { put(issueToJson(it)) } })
                put("regressed", JSONArray().apply { summary.regressedIssues.forEach { put(issueToJson(it)) } })
                put("unverified", JSONArray().apply { summary.unverifiedIssues.forEach { put(issueToJson(it)) } })
            })
            put("results", JSONArray().apply {
                summary.results.forEach { r ->
                    put(JSONObject().apply {
                        put("checkId", r.checkId)
                        put("module", r.module.name)
                        put("title", redact(r.title))
                        put("status", r.status.name)
                        put("severity", r.severity.name)
                        put("confidence", r.confidence.name)
                        put("summary", redact(r.summary))
                        put("evidence", redact(r.evidence))
                        if (r.relativePath.isNotBlank()) put("relativePath", redact(r.relativePath))
                        if (r.limitation.isNotBlank()) put("limitation", redact(r.limitation))
                        if (r.userImpact.isNotBlank()) put("userImpact", redact(r.userImpact))
                        if (r.details.isNotEmpty()) {
                            put("details", JSONObject().apply {
                                r.details.forEach { (k, v) -> put(k, redact(v)) }
                            })
                        }
                        put("durationMs", r.durationMs)
                    })
                }
            })
            summary.forensicAudit?.let { fa ->
                put("projectForensics", JSONObject().apply {
                    put("directory", fa.directoryRelativePath)
                    put("totalJsonFiles", fa.totalJsonFiles)
                    put("projFilesCount", fa.projFilesCount)
                    put("extrasFilesCount", fa.extrasFilesCount)
                    put("validFilesCount", fa.validFilesCount)
                    put("warningFilesCount", fa.warningFilesCount)
                    put("corruptFilesCount", fa.corruptFilesCount)
                    put("recoverableWithBackupCount", fa.recoverableWithBackupCount)
                    put("migrationAudit", JSONObject().apply {
                        val m = fa.migrationAudit
                        put("v1Total", m.v1Total)
                        put("v1Valid", m.v1Valid)
                        put("v1Corrupt", m.v1Corrupt)
                        put("v1Migratable", m.v1Migratable)
                        put("v2Total", m.v2Total)
                        put("v2Valid", m.v2Valid)
                        put("v2Corrupt", m.v2Corrupt)
                        put("extrasTotal", m.extrasTotal)
                        put("extrasValid", m.extrasValid)
                        put("extrasCorrupt", m.extrasCorrupt)
                        put("extrasLegacyNoVersion", m.extrasLegacyNoVersion)
                        put("simulatedMigrationOk", m.simulatedMigrationOkCount)
                        put("simulatedMigrationFail", m.simulatedMigrationFailCount)
                    })
                    put("files", JSONArray().apply {
                        fa.files.forEach { f ->
                            put(JSONObject().apply {
                                put("fileName", f.fileName)
                                put("relativePath", f.relativePath)
                                put("kind", f.kind.name)
                                put("status", f.status.name)
                                put("sizeBytes", f.sizeBytes)
                                put("sha256", f.sha256)
                                put("jsonValid", f.jsonValid)
                                put("schemaVersion", f.schemaVersion ?: JSONObject.NULL)
                                put("migrationState", f.migrationState.name)
                                put("expectedStructure", f.expectedStructure)
                                put("actualStructure", redact(f.actualStructure))
                                put("referencedMedia", f.referencedMediaCount)
                                put("missingMedia", f.missingMediaCount)
                                put("backupExists", f.backup.exists)
                                put("backupRecoveryStatus", f.backup.recoveryStatus.name)
                                put("backupSha256", f.backup.sha256)
                                put("recommendation", redact(f.recommendation))
                                f.parseError?.let { pe ->
                                    put("parseError", JSONObject().apply {
                                        put("exception", pe.exceptionClass)
                                        put("message", redact(pe.message))
                                        put("line", pe.line ?: JSONObject.NULL)
                                        put("column", pe.column ?: JSONObject.NULL)
                                        put("charOffset", pe.charOffset ?: JSONObject.NULL)
                                        put("likelyTruncated", pe.likelyTruncated)
                                    })
                                }
                            })
                        }
                    })
                })
            }
            put("limitations", JSONArray().apply {
                summary.limitations.forEach { put(redact(it)) }
            })
        }
        return root.toString(2)
    }
}
