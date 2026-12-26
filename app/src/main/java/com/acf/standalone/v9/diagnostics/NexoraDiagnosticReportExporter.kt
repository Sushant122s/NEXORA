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
                        put("durationMs", r.durationMs)
                    })
                }
            })
            put("limitations", JSONArray().apply {
                summary.limitations.forEach { put(redact(it)) }
            })
        }
        return root.toString(2)
    }
}
