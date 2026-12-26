package com.acf.standalone.v9.diagnostics

import com.acf.standalone.v9.engine.NexoraAtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class StoredScanMeta(
    val scanId: String,
    val mode: ScanMode,
    val timestampMs: Long,
    val appVersionName: String,
    val healthScore: Int,
    val overallHealth: OverallHealth,
    val totalChecks: Int,
    val failedCount: Int,
    val warningCount: Int,
    val skippedCount: Int,
    val newCount: Int,
    val knownCount: Int,
    val resolvedCount: Int,
    val regressedCount: Int,
    val cancelled: Boolean
)

data class DiagnosticHistoryState(
    val issues: List<NexoraIssueRecord> = emptyList(),
    val scans: List<StoredScanMeta> = emptyList()
)

object NexoraDiagnosticHistory {
    private const val SCHEMA_VERSION = 1
    const val MAX_SCANS = 20
    const val MAX_ISSUES = 150

    fun load(historyFile: File): DiagnosticHistoryState {
        return NexoraAtomicFile.readWithRecovery(historyFile) { raw ->
            if (raw.isBlank()) return@readWithRecovery null
            val root = JSONObject(raw)
            val issuesArr = root.optJSONArray("issues") ?: JSONArray()
            val issues = mutableListOf<NexoraIssueRecord>()
            for (i in 0 until issuesArr.length()) {
                val o = issuesArr.optJSONObject(i) ?: continue
                val mod = runCatching { DiagnosticModule.valueOf(o.optString("module")) }
                    .getOrDefault(DiagnosticModule.R_OTHER_MODULES)
                val sev = runCatching { DiagnosticSeverity.valueOf(o.optString("severity")) }
                    .getOrDefault(DiagnosticSeverity.MEDIUM)
                val conf = runCatching { DiagnosticConfidence.valueOf(o.optString("confidence")) }
                    .getOrDefault(DiagnosticConfidence.MEDIUM)
                val life = runCatching { IssueLifecycle.valueOf(o.optString("lifecycle")) }
                    .getOrDefault(IssueLifecycle.UNVERIFIED)
                issues.add(
                    NexoraIssueRecord(
                        issueId = o.optString("issueId"),
                        fingerprint = o.optString("fingerprint"),
                        checkId = o.optString("checkId"),
                        module = mod,
                        severity = sev,
                        confidence = conf,
                        title = o.optString("title"),
                        summary = o.optString("summary"),
                        evidence = o.optString("evidence"),
                        reproduction = o.optString("reproduction"),
                        rootCauseLabel = o.optString("rootCauseLabel", "N/A"),
                        rootCause = o.optString("rootCause"),
                        suggestedFix = o.optString("suggestedFix"),
                        verificationStatus = o.optString("verificationStatus", "ON_DEVICE_CHECK"),
                        lifecycle = life,
                        firstSeenMs = o.optLong("firstSeenMs", 0L),
                        lastSeenMs = o.optLong("lastSeenMs", 0L),
                        occurrences = o.optInt("occurrences", 1).coerceAtLeast(1),
                        resolvedAtMs = if (o.has("resolvedAtMs") && !o.isNull("resolvedAtMs")) o.optLong("resolvedAtMs") else null
                    )
                )
            }

            val scansArr = root.optJSONArray("scans") ?: JSONArray()
            val scans = mutableListOf<StoredScanMeta>()
            for (i in 0 until scansArr.length()) {
                val o = scansArr.optJSONObject(i) ?: continue
                scans.add(
                    StoredScanMeta(
                        scanId = o.optString("scanId"),
                        mode = runCatching { ScanMode.valueOf(o.optString("mode")) }.getOrDefault(ScanMode.FULL),
                        timestampMs = o.optLong("timestampMs", 0L),
                        appVersionName = o.optString("appVersionName"),
                        healthScore = o.optInt("healthScore", 0),
                        overallHealth = runCatching { OverallHealth.valueOf(o.optString("overallHealth")) }
                            .getOrDefault(OverallHealth.PARTIAL),
                        totalChecks = o.optInt("totalChecks", 0),
                        failedCount = o.optInt("failedCount", 0),
                        warningCount = o.optInt("warningCount", 0),
                        skippedCount = o.optInt("skippedCount", 0),
                        newCount = o.optInt("newCount", 0),
                        knownCount = o.optInt("knownCount", 0),
                        resolvedCount = o.optInt("resolvedCount", 0),
                        regressedCount = o.optInt("regressedCount", 0),
                        cancelled = o.optBoolean("cancelled", false)
                    )
                )
            }
            DiagnosticHistoryState(issues = issues, scans = scans)
        } ?: DiagnosticHistoryState()
    }

    fun save(historyFile: File, state: DiagnosticHistoryState): Boolean {
        return try {
            val boundedIssues = state.issues
                .sortedByDescending { it.lastSeenMs }
                .take(MAX_ISSUES)
            val boundedScans = state.scans
                .sortedByDescending { it.timestampMs }
                .take(MAX_SCANS)

            val root = JSONObject().apply {
                put("version", SCHEMA_VERSION)
                put("updatedAtMs", System.currentTimeMillis())
                put("issues", JSONArray().apply {
                    boundedIssues.forEach { rec ->
                        put(JSONObject().apply {
                            put("issueId", rec.issueId)
                            put("fingerprint", rec.fingerprint)
                            put("checkId", rec.checkId)
                            put("module", rec.module.name)
                            put("severity", rec.severity.name)
                            put("confidence", rec.confidence.name)
                            put("title", rec.title)
                            put("summary", rec.summary)
                            put("evidence", rec.evidence)
                            put("reproduction", rec.reproduction)
                            put("rootCauseLabel", rec.rootCauseLabel)
                            put("rootCause", rec.rootCause)
                            put("suggestedFix", rec.suggestedFix)
                            put("verificationStatus", rec.verificationStatus)
                            put("lifecycle", rec.lifecycle.name)
                            put("firstSeenMs", rec.firstSeenMs)
                            put("lastSeenMs", rec.lastSeenMs)
                            put("occurrences", rec.occurrences)
                            if (rec.resolvedAtMs != null) put("resolvedAtMs", rec.resolvedAtMs)
                        })
                    }
                })
                put("scans", JSONArray().apply {
                    boundedScans.forEach { s ->
                        put(JSONObject().apply {
                            put("scanId", s.scanId)
                            put("mode", s.mode.name)
                            put("timestampMs", s.timestampMs)
                            put("appVersionName", s.appVersionName)
                            put("healthScore", s.healthScore)
                            put("overallHealth", s.overallHealth.name)
                            put("totalChecks", s.totalChecks)
                            put("failedCount", s.failedCount)
                            put("warningCount", s.warningCount)
                            put("skippedCount", s.skippedCount)
                            put("newCount", s.newCount)
                            put("knownCount", s.knownCount)
                            put("resolvedCount", s.resolvedCount)
                            put("regressedCount", s.regressedCount)
                            put("cancelled", s.cancelled)
                        })
                    }
                })
            }
            NexoraAtomicFile.writeUtf8Atomic(historyFile, root.toString())
        } catch (_: Exception) {
            false
        }
    }

    fun recordScan(historyFile: File, summary: NexoraScanSummary, allTrackedIssues: List<NexoraIssueRecord>): Boolean {
        val prev = load(historyFile)
        val meta = StoredScanMeta(
            scanId = summary.scanId,
            mode = summary.mode,
            timestampMs = summary.timestampMs,
            appVersionName = summary.appVersionName,
            healthScore = summary.healthScore,
            overallHealth = summary.overallHealth,
            totalChecks = summary.totalChecks,
            failedCount = summary.failedCount,
            warningCount = summary.warningCount,
            skippedCount = summary.skippedCount + summary.notSupportedCount,
            newCount = summary.newIssues.size,
            knownCount = summary.knownIssues.size,
            resolvedCount = summary.resolvedIssues.size,
            regressedCount = summary.regressedIssues.size,
            cancelled = summary.cancelled
        )
        return save(historyFile, DiagnosticHistoryState(issues = allTrackedIssues, scans = listOf(meta) + prev.scans))
    }

    fun clear(historyFile: File): Boolean = NexoraAtomicFile.deleteAll(historyFile)
}
