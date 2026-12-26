package com.acf.standalone.v9.diagnostics

import java.security.MessageDigest
import java.util.Locale

data class ClassifiedIssues(
    val allTracked: List<NexoraIssueRecord>,
    val newIssues: List<NexoraIssueRecord>,
    val knownIssues: List<NexoraIssueRecord>,
    val resolvedIssues: List<NexoraIssueRecord>,
    val regressedIssues: List<NexoraIssueRecord>,
    val unverifiedIssues: List<NexoraIssueRecord>
)

object NexoraIssueFingerprint {
    private val secretPatterns = listOf(
        Regex("""AIza[0-9A-Za-z_\-]{20,}"""),
        Regex("""sk-[0-9A-Za-z_\-]{16,}"""),
        Regex("""gh[pousr]_[0-9A-Za-z]{20,}"""),
        Regex("""eyJ[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}"""),
        Regex("""Bearer\s+[0-9A-Za-z._\-]+""", RegexOption.IGNORE_CASE)
    )
    private val querySecretRegex = Regex(
        """([?&](?:key|api_key|apikey|token|access_token|secret|password)=)[^&\s]+""",
        RegexOption.IGNORE_CASE
    )
    private val contentUriRegex = Regex("""content://[^\s"',)]+""")
    private val fileUriRegex = Regex("""file:///[^\s"',)]+""")
    private val absPathRegex = Regex("""(?:/storage|/sdcard|/data/user/\d+|/data/data)/[^\s"',)]+""")
    private val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")

    // Volatile tokens stripped when generating stable fingerprints
    private val uuidRegex = Regex("""[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}""", RegexOption.IGNORE_CASE)
    private val timestampRegex = Regex("""\b\d{8}_\d{6}(?:_\d{3})?\b|\b\d{2}:\d{2}:\d{2}\.\d{3}\b""")
    private val hexAddrRegex = Regex("""@[0-9a-f]{6,10}\b""", RegexOption.IGNORE_CASE)
    private val lineNumRegex = Regex(""":(\d+)\b""")

    /**
     * Redacts credentials, tokens, emails, and private media paths before persisting or sharing reports.
     */
    fun redactSensitive(raw: String): String {
        if (raw.isEmpty()) return raw
        var out = raw
        secretPatterns.forEach { rx -> out = rx.replace(out, "[REDACTED]") }
        out = querySecretRegex.replace(out) { m -> "${m.groupValues[1]}[REDACTED]" }
        out = contentUriRegex.replace(out, "content://[REDACTED_MEDIA]")
        out = fileUriRegex.replace(out, "file://[REDACTED_PATH]")
        out = absPathRegex.replace(out, "[REDACTED_LOCAL_PATH]")
        out = emailRegex.replace(out, "[REDACTED_EMAIL]")
        return out
    }

    fun normalizeForFingerprint(raw: String): String {
        return raw.lowercase(Locale.US)
            .let { uuidRegex.replace(it, "<uuid>") }
            .let { timestampRegex.replace(it, "<ts>") }
            .let { hexAddrRegex.replace(it, "@<addr>") }
            .let { lineNumRegex.replace(it, ":<line>") }
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * Produces a deterministic 16-hex SHA-256 fingerprint scoped by module, check ID,
     * error signature, and normalized stack location.
     */
    fun computeFingerprint(
        module: DiagnosticModule,
        checkId: String,
        errorSignature: String,
        normalizedStack: String = ""
    ): String {
        val sig = normalizeForFingerprint(errorSignature)
        val stack = normalizeForFingerprint(normalizedStack)
        val material = "${module.name}|${checkId.lowercase(Locale.US)}|$sig|$stack"
        val digest = MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }

    fun issueIdFromFingerprint(fingerprint: String): String =
        "NX-${fingerprint.take(8).uppercase(Locale.US)}"

    /**
     * Compares current scan results against historical tracked issues.
     * - Unseen FAIL/WARNING -> NEW
     * - Active issue still failing -> KNOWN
     * - Resolved issue failing again -> REGRESSED
     * - Active issue whose check ran as PASS -> RESOLVED
     * - Active issue whose check was SKIPPED / NOT_SUPPORTED / not in this scan mode -> UNVERIFIED
     */
    fun classifyIssues(
        previous: List<NexoraIssueRecord>,
        currentResults: List<NexoraDiagnosticResult>,
        nowMs: Long
    ): ClassifiedIssues {
        val prevByFp = previous.associateBy { it.fingerprint }.toMutableMap()
        val statusByCheck = currentResults.associateBy { it.checkId }
        val activeFingerprints = mutableSetOf<String>()

        val newIssues = mutableListOf<NexoraIssueRecord>()
        val knownIssues = mutableListOf<NexoraIssueRecord>()
        val regressedIssues = mutableListOf<NexoraIssueRecord>()
        val resolvedIssues = mutableListOf<NexoraIssueRecord>()
        val unverifiedIssues = mutableListOf<NexoraIssueRecord>()

        val nextAll = linkedMapOf<String, NexoraIssueRecord>()

        for (res in currentResults) {
            if (res.status != DiagnosticStatus.FAIL && res.status != DiagnosticStatus.WARNING) continue
            val sig = res.errorSignature.ifBlank { res.title }
            val fp = res.fingerprint.ifBlank {
                computeFingerprint(res.module, res.checkId, sig)
            }
            if (!activeFingerprints.add(fp)) continue // Deduplicate identical fingerprint within same scan

            val prev = prevByFp[fp]
            val cleanSummary = redactSensitive(res.summary)
            val cleanEvidence = redactSensitive(res.evidence)
            val cleanRoot = redactSensitive(res.rootCause)
            val cleanFix = redactSensitive(res.suggestedFix)

            if (prev == null) {
                val rec = NexoraIssueRecord(
                    issueId = issueIdFromFingerprint(fp),
                    fingerprint = fp,
                    checkId = res.checkId,
                    module = res.module,
                    severity = res.severity,
                    confidence = res.confidence,
                    title = redactSensitive(res.title),
                    summary = cleanSummary,
                    evidence = cleanEvidence,
                    reproduction = redactSensitive(res.reproduction),
                    rootCauseLabel = res.rootCauseLabel,
                    rootCause = cleanRoot,
                    suggestedFix = cleanFix,
                    verificationStatus = res.verificationStatus,
                    lifecycle = IssueLifecycle.NEW,
                    firstSeenMs = nowMs,
                    lastSeenMs = nowMs,
                    occurrences = 1,
                    resolvedAtMs = null
                )
                newIssues.add(rec)
                nextAll[fp] = rec
            } else if (prev.lifecycle == IssueLifecycle.RESOLVED) {
                val rec = prev.copy(
                    severity = res.severity,
                    confidence = res.confidence,
                    summary = cleanSummary,
                    evidence = cleanEvidence,
                    rootCauseLabel = res.rootCauseLabel,
                    rootCause = cleanRoot,
                    suggestedFix = cleanFix,
                    lifecycle = IssueLifecycle.REGRESSED,
                    lastSeenMs = nowMs,
                    occurrences = prev.occurrences + 1,
                    resolvedAtMs = null
                )
                regressedIssues.add(rec)
                nextAll[fp] = rec
            } else {
                val rec = prev.copy(
                    severity = res.severity,
                    confidence = res.confidence,
                    summary = cleanSummary,
                    evidence = cleanEvidence,
                    rootCauseLabel = res.rootCauseLabel,
                    rootCause = cleanRoot,
                    suggestedFix = cleanFix,
                    lifecycle = IssueLifecycle.KNOWN,
                    lastSeenMs = nowMs,
                    occurrences = prev.occurrences + 1,
                    resolvedAtMs = null
                )
                knownIssues.add(rec)
                nextAll[fp] = rec
            }
        }

        for (prev in previous) {
            if (prev.fingerprint in activeFingerprints) continue
            val checkOutcome = statusByCheck[prev.checkId]?.status
            when {
                prev.lifecycle == IssueLifecycle.FALSE_POSITIVE -> {
                    // Preserve explicit historical false-positive disposition for auditability
                    nextAll[prev.fingerprint] = prev
                }
                prev.lifecycle == IssueLifecycle.RESOLVED -> {
                    resolvedIssues.add(prev)
                    nextAll[prev.fingerprint] = prev
                }
                checkOutcome == DiagnosticStatus.PASS -> {
                    val resolved = prev.copy(
                        lifecycle = IssueLifecycle.RESOLVED,
                        resolvedAtMs = nowMs
                    )
                    resolvedIssues.add(resolved)
                    nextAll[prev.fingerprint] = resolved
                }
                else -> {
                    // Check was skipped, unsupported, or excluded from Quick Scan — do NOT falsely mark RESOLVED
                    val unv = prev.copy(lifecycle = IssueLifecycle.UNVERIFIED)
                    unverifiedIssues.add(unv)
                    nextAll[prev.fingerprint] = unv
                }
            }
        }

        return ClassifiedIssues(
            allTracked = nextAll.values.toList(),
            newIssues = newIssues,
            knownIssues = knownIssues,
            resolvedIssues = resolvedIssues,
            regressedIssues = regressedIssues,
            unverifiedIssues = unverifiedIssues
        )
    }

    /**
     * Honest health scoring:
     * Never reports 100 when any check failed, warned, was skipped, or is unsupported.
     */
    fun computeHealth(results: List<NexoraDiagnosticResult>, cancelled: Boolean): Pair<Int, OverallHealth> {
        if (results.isEmpty()) return 0 to OverallHealth.PARTIAL
        var score = 100
        var hasCriticalOrHighFail = false
        var hasFail = false
        var hasWarning = false
        var hasSkippedOrUnsupported = false

        for (r in results) {
            when (r.status) {
                DiagnosticStatus.FAIL -> {
                    hasFail = true
                    score -= when (r.severity) {
                        DiagnosticSeverity.CRITICAL -> {
                            hasCriticalOrHighFail = true; 30
                        }
                        DiagnosticSeverity.HIGH -> {
                            hasCriticalOrHighFail = true; 18
                        }
                        DiagnosticSeverity.MEDIUM -> 10
                        DiagnosticSeverity.LOW -> 5
                        DiagnosticSeverity.INFO -> 2
                    }
                }
                DiagnosticStatus.WARNING -> {
                    hasWarning = true
                    score -= when (r.severity) {
                        DiagnosticSeverity.CRITICAL -> 15
                        DiagnosticSeverity.HIGH -> 10
                        DiagnosticSeverity.MEDIUM -> 5
                        DiagnosticSeverity.LOW -> 2
                        DiagnosticSeverity.INFO -> 1
                    }
                }
                DiagnosticStatus.SKIPPED, DiagnosticStatus.NOT_SUPPORTED -> {
                    hasSkippedOrUnsupported = true
                    score -= 1
                }
                DiagnosticStatus.PASS -> {}
            }
        }
        val bounded = score.coerceIn(0, 100)
        val health = when {
            cancelled -> OverallHealth.PARTIAL
            hasCriticalOrHighFail -> OverallHealth.CRITICAL
            hasFail || hasWarning -> OverallHealth.DEGRADED
            hasSkippedOrUnsupported -> OverallHealth.PARTIAL
            else -> OverallHealth.HEALTHY
        }
        val finalScore = if ((hasFail || hasWarning || hasSkippedOrUnsupported || cancelled) && bounded >= 100) 99 else bounded
        return finalScore to health
    }
}
