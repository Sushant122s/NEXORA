package com.acf.standalone.v9.diagnostics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class NexoraDiagnosticCoordinator(
    private val checks: List<NexoraDiagnosticCheck>,
    private val historyFile: File? = null,
    private val isEditorBusy: () -> Boolean = { false },
    private val limitations: List<String> = emptyList(),
    private val forensicProvider: (() -> ProjectDirectoryForensicAudit)? = null
) {
    private val running = AtomicBoolean(false)

    val isScanning: Boolean get() = running.get()

    suspend fun runScan(
        mode: ScanMode,
        appVersionName: String,
        appVersionCode: Long,
        deviceLabel: String,
        sdkInt: Int,
        nowMs: Long = System.currentTimeMillis(),
        onProgress: (NexoraDiagnosticProgress) -> Unit = {}
    ): NexoraScanSummary? {
        if (!running.compareAndSet(false, true)) {
            return null // Duplicate concurrent scan rejected safely
        }
        val selected = if (mode == ScanMode.QUICK) {
            checks.filter { it.quickEligible }
        } else {
            checks
        }
        val results = mutableListOf<NexoraDiagnosticResult>()
        var cancelled = false
        var failedCountSoFar = 0

        try {
            val total = selected.size
            for ((index, check) in selected.withIndex()) {
                try {
                    currentCoroutineContext().ensureActive()
                } catch (ce: CancellationException) {
                    cancelled = true
                    break
                }

                onProgress(
                    NexoraDiagnosticProgress(
                        currentModule = check.module,
                        currentCheckTitle = check.title,
                        completedChecks = index,
                        totalChecks = total,
                        failedChecks = failedCountSoFar
                    )
                )

                val startNs = System.nanoTime()
                val res = try {
                    if (isEditorBusy() && !check.quickEligible) {
                        NexoraDiagnosticResult(
                            checkId = check.id,
                            module = check.module,
                            title = check.title,
                            status = DiagnosticStatus.SKIPPED,
                            severity = DiagnosticSeverity.INFO,
                            confidence = DiagnosticConfidence.HIGH,
                            summary = "Skipped while editor/export is active to avoid interruption."
                        )
                    } else {
                        val timed = withTimeoutOrNull(check.timeoutMs.coerceAtLeast(200L)) {
                            check.run()
                        }
                        timed ?: NexoraDiagnosticResult(
                            checkId = check.id,
                            module = check.module,
                            title = check.title,
                            status = DiagnosticStatus.FAIL,
                            severity = DiagnosticSeverity.MEDIUM,
                            confidence = DiagnosticConfidence.MEDIUM,
                            summary = "Check timed out after ${check.timeoutMs} ms.",
                            errorSignature = "TIMEOUT:${check.id}",
                            rootCauseLabel = "SUSPECTED",
                            rootCause = "Device I/O or subsystem query exceeded time budget.",
                            suggestedFix = "Retry scan when device is idle."
                        )
                    }
                } catch (ce: CancellationException) {
                    cancelled = true
                    break
                } catch (t: Throwable) {
                    val safeMsg = NexoraIssueFingerprint.redactSensitive(t.message.orEmpty().ifBlank { t.javaClass.simpleName })
                    NexoraDiagnosticResult(
                        checkId = check.id,
                        module = check.module,
                        title = check.title,
                        status = DiagnosticStatus.FAIL,
                        severity = DiagnosticSeverity.MEDIUM,
                        confidence = DiagnosticConfidence.MEDIUM,
                        summary = "Check threw ${t.javaClass.simpleName}: $safeMsg",
                        evidence = safeMsg,
                        errorSignature = "${t.javaClass.simpleName}:${check.id}",
                        rootCauseLabel = "SUSPECTED",
                        rootCause = "Unexpected exception inside diagnostic check.",
                        suggestedFix = "Inspect diagnostic report and retry."
                    )
                }
                val durMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(0L)
                val normalized = res.copy(
                    durationMs = durMs,
                    fingerprint = res.fingerprint.ifBlank {
                        NexoraIssueFingerprint.computeFingerprint(
                            res.module,
                            res.checkId,
                            res.errorSignature.ifBlank { res.title }
                        )
                    }
                )
                if (normalized.status == DiagnosticStatus.FAIL) failedCountSoFar++
                results.add(normalized)
            }

            val previousIssues = historyFile?.let { NexoraDiagnosticHistory.load(it).issues }.orEmpty()
            val classified = NexoraIssueFingerprint.classifyIssues(previousIssues, results, nowMs)
            val (score, health) = NexoraIssueFingerprint.computeHealth(results, cancelled)
            val activeIssues = classified.newIssues + classified.knownIssues + classified.regressedIssues

            val summary = NexoraScanSummary(
                scanId = "SCN-${UUID.randomUUID().toString().take(8).uppercase()}",
                mode = mode,
                timestampMs = nowMs,
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
                deviceLabel = deviceLabel,
                sdkInt = sdkInt,
                totalChecks = results.size,
                passedCount = results.count { it.status == DiagnosticStatus.PASS },
                failedCount = results.count { it.status == DiagnosticStatus.FAIL },
                warningCount = results.count { it.status == DiagnosticStatus.WARNING },
                skippedCount = results.count { it.status == DiagnosticStatus.SKIPPED },
                notSupportedCount = results.count { it.status == DiagnosticStatus.NOT_SUPPORTED },
                healthScore = score,
                overallHealth = health,
                newIssues = classified.newIssues,
                knownIssues = classified.knownIssues,
                resolvedIssues = classified.resolvedIssues,
                regressedIssues = classified.regressedIssues,
                unverifiedIssues = classified.unverifiedIssues,
                criticalCount = activeIssues.count { it.severity == DiagnosticSeverity.CRITICAL },
                highCount = activeIssues.count { it.severity == DiagnosticSeverity.HIGH },
                mediumCount = activeIssues.count { it.severity == DiagnosticSeverity.MEDIUM },
                lowCount = activeIssues.count { it.severity == DiagnosticSeverity.LOW },
                results = results,
                limitations = limitations,
                cancelled = cancelled,
                forensicAudit = runCatching { forensicProvider?.invoke() }.getOrNull()
            )

            if (historyFile != null && !cancelled) {
                NexoraDiagnosticHistory.recordScan(historyFile, summary, classified.allTracked)
            }
            return summary
        } finally {
            running.set(false)
        }
    }
}
