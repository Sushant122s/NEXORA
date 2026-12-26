package com.acf.standalone.v9.diagnostics

enum class DiagnosticStatus {
    PASS,
    FAIL,
    WARNING,
    SKIPPED,
    NOT_SUPPORTED
}

enum class DiagnosticSeverity {
    CRITICAL,
    HIGH,
    MEDIUM,
    LOW,
    INFO
}

enum class DiagnosticConfidence {
    HIGH,
    MEDIUM,
    LOW
}

enum class IssueLifecycle {
    NEW,
    KNOWN,
    RESOLVED,
    REGRESSED,
    UNVERIFIED,
    FALSE_POSITIVE
}

enum class ScanMode(val label: String) {
    QUICK("Quick Scan"),
    FULL("Full System Scan")
}

enum class OverallHealth(val label: String) {
    HEALTHY("Healthy"),
    PARTIAL("Partial (Checks Skipped)"),
    DEGRADED("Needs Attention"),
    CRITICAL("Critical Issues Found")
}

enum class DiagnosticModule(val code: String, val displayName: String) {
    A_STARTUP("A", "App & Startup"),
    B_MEDIA_IMPORT("B", "Media Import"),
    C_PLAYER_PREVIEW("C", "Player & Preview"),
    D_TIMELINE_EDITING("D", "Timeline & Editing"),
    E_EXPORT_RENDERING("E", "Export & Rendering"),
    F_AUDIO("F", "Audio Engine"),
    G_EFFECTS_VISUAL("G", "Effects & Visuals"),
    H_PROJECT_MANAGEMENT("H", "Project Management"),
    I_AI_LAB("I", "AI Lab"),
    J_TEMPLATES_ASSETS("J", "Templates & Assets"),
    K_STORAGE_MEMORY("K", "Storage & Memory"),
    L_NETWORK_BACKEND("L", "Network & Backend"),
    M_OTA_UPDATES("M", "OTA & Updates"),
    N_PERMISSIONS_COMPAT("N", "Permissions & Compat"),
    O_SETTINGS_CONFIG("O", "Settings & Config"),
    P_SECURITY_PRIVACY("P", "Security & Privacy"),
    Q_PERFORMANCE_STABILITY("Q", "Performance & Stability"),
    R_OTHER_MODULES("R", "Other Modules")
}

data class NexoraDiagnosticResult(
    val checkId: String,
    val module: DiagnosticModule,
    val title: String,
    val status: DiagnosticStatus,
    val severity: DiagnosticSeverity = DiagnosticSeverity.INFO,
    val confidence: DiagnosticConfidence = DiagnosticConfidence.HIGH,
    val summary: String,
    val evidence: String = "",
    val reproduction: String = "",
    val rootCauseLabel: String = "N/A",
    val rootCause: String = "",
    val suggestedFix: String = "",
    val verificationStatus: String = "ON_DEVICE_CHECK",
    val fingerprint: String = "",
    val durationMs: Long = 0L,
    val errorSignature: String = "",
    val relativePath: String = "",
    val limitation: String = "",
    val userImpact: String = "",
    val details: Map<String, String> = emptyMap()
)

data class NexoraIssueRecord(
    val issueId: String,
    val fingerprint: String,
    val checkId: String,
    val module: DiagnosticModule,
    val severity: DiagnosticSeverity,
    val confidence: DiagnosticConfidence,
    val title: String,
    val summary: String,
    val evidence: String,
    val reproduction: String,
    val rootCauseLabel: String,
    val rootCause: String,
    val suggestedFix: String,
    val verificationStatus: String,
    val lifecycle: IssueLifecycle,
    val firstSeenMs: Long,
    val lastSeenMs: Long,
    val occurrences: Int = 1,
    val resolvedAtMs: Long? = null
)

data class NexoraScanSummary(
    val scanId: String,
    val mode: ScanMode,
    val timestampMs: Long,
    val appVersionName: String,
    val appVersionCode: Long,
    val deviceLabel: String,
    val sdkInt: Int,
    val totalChecks: Int,
    val passedCount: Int,
    val failedCount: Int,
    val warningCount: Int,
    val skippedCount: Int,
    val notSupportedCount: Int,
    val healthScore: Int,
    val overallHealth: OverallHealth,
    val newIssues: List<NexoraIssueRecord>,
    val knownIssues: List<NexoraIssueRecord>,
    val resolvedIssues: List<NexoraIssueRecord>,
    val regressedIssues: List<NexoraIssueRecord>,
    val unverifiedIssues: List<NexoraIssueRecord>,
    val criticalCount: Int,
    val highCount: Int,
    val mediumCount: Int,
    val lowCount: Int,
    val results: List<NexoraDiagnosticResult>,
    val limitations: List<String>,
    val cancelled: Boolean = false,
    val forensicAudit: ProjectDirectoryForensicAudit? = null
)

data class NexoraDiagnosticProgress(
    val currentModule: DiagnosticModule,
    val currentCheckTitle: String,
    val completedChecks: Int,
    val totalChecks: Int,
    val failedChecks: Int
)

interface NexoraDiagnosticCheck {
    val id: String
    val module: DiagnosticModule
    val title: String
    val quickEligible: Boolean get() = false
    val timeoutMs: Long get() = 4_000L

    suspend fun run(): NexoraDiagnosticResult
}
