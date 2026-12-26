package com.acf.standalone.v9.diagnostics

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.acf.standalone.v9.engine.NexoraUpdateManager
import com.acf.standalone.v9.ui.NexoraTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class DiagnosticFilterTab(val label: String) {
    ALL("All"),
    ISSUES("Issues"),
    NEW("New"),
    SKIPPED("Skipped"),
    PASSED("Passed")
}

@Composable
fun NexoraDiagnosticCenterDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val historyFile = remember { NexoraDiagnosticRegistry.historyFile(context) }
    val coordinator = remember {
        NexoraDiagnosticCoordinator(
            checks = NexoraDiagnosticRegistry.buildChecks(context),
            historyFile = historyFile,
            limitations = NexoraDiagnosticRegistry.defaultLimitations(),
            forensicProvider = { NexoraDiagnosticRegistry.runProjectForensics(context) }
        )
    }

    var historyState by remember { mutableStateOf(NexoraDiagnosticHistory.load(historyFile)) }
    var latestSummary by remember { mutableStateOf<NexoraScanSummary?>(null) }
    var progress by remember { mutableStateOf<NexoraDiagnosticProgress?>(null) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var isScanning by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(DiagnosticFilterTab.ALL) }
    var expandedIds by remember { mutableStateOf(setOf<String>()) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var shareAsJson by remember { mutableStateOf(false) }
    var pendingRestoreFile by remember { mutableStateOf<String?>(null) }
    var restoreMessage by remember { mutableStateOf<String?>(null) }

    fun startScan(mode: ScanMode) {
        if (isScanning || coordinator.isScanning) return
        isScanning = true
        progress = null
        scanJob = scope.launch {
            val summary = withContext(Dispatchers.IO) {
                coordinator.runScan(
                    mode = mode,
                    appVersionName = NexoraUpdateManager.getInstalledVersionName(context),
                    appVersionCode = NexoraUpdateManager.getInstalledVersionCode(context),
                    deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}",
                    sdkInt = Build.VERSION.SDK_INT,
                    onProgress = { p -> progress = p }
                )
            }
            if (summary != null) {
                latestSummary = summary
                historyState = withContext(Dispatchers.IO) { NexoraDiagnosticHistory.load(historyFile) }
            }
            isScanning = false
            scanJob = null
        }
    }

    fun formatStamp(ms: Long): String {
        if (ms <= 0L) return "Never"
        return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(ms))
    }

    Dialog(
        onDismissRequest = { if (!isScanning) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(NexoraTheme.BgObsidian)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("A–Z Smart Bug Detector", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    val lastScanMs = latestSummary?.timestampMs ?: historyState.scans.firstOrNull()?.timestampMs ?: 0L
                    Text("Last scan: ${formatStamp(lastScanMs)}", color = NexoraTheme.TextSecondary, fontSize = 11.sp)
                }
                TextButton(onClick = {
                    if (isScanning) scanJob?.cancel()
                    onDismiss()
                }) {
                    Text("Close", color = NexoraTheme.AccentCyan)
                }
            }

            // Action Buttons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { startScan(ScanMode.FULL) },
                    enabled = !isScanning,
                    modifier = Modifier.weight(1.4f),
                    colors = ButtonDefaults.buttonColors(containerColor = NexoraTheme.AccentCyan, contentColor = Color.Black)
                ) {
                    Text("RUN FULL SYSTEM SCAN", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { if (isScanning) scanJob?.cancel() else startScan(ScanMode.QUICK) },
                    modifier = Modifier.weight(0.9f)
                ) {
                    Text(
                        if (isScanning) "Cancel" else "Quick Scan",
                        color = if (isScanning) NexoraTheme.DangerRed else Color.White,
                        fontSize = 12.sp
                    )
                }
            }

            // Live Progress
            if (isScanning) {
                val p = progress
                val pct = if (p != null && p.totalChecks > 0) (p.completedChecks.toFloat() / p.totalChecks) else 0f
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(NexoraTheme.SurfaceCard)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier.fillMaxWidth(),
                        color = NexoraTheme.AccentCyan
                    )
                    Text(
                        text = if (p != null) "Module ${p.currentModule.code}: ${p.currentCheckTitle}" else "Preparing read-only checks...",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Completed: ${p?.completedChecks ?: 0}/${p?.totalChecks ?: 0} • Failed: ${p?.failedChecks ?: 0}",
                        color = NexoraTheme.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                latestSummary?.let { s ->
                    val healthColor = when (s.overallHealth) {
                        OverallHealth.HEALTHY -> Color(0xFF10B981)
                        OverallHealth.PARTIAL -> Color(0xFF38BDF8)
                        OverallHealth.DEGRADED -> Color(0xFFF59E0B)
                        OverallHealth.CRITICAL -> NexoraTheme.DangerRed
                    }
                    // Health Summary Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NexoraTheme.SurfaceCard)
                            .border(1.dp, healthColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(s.overallHealth.label, color = healthColor, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text("${s.healthScore}/100", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "Checks: ${s.totalChecks} • Pass: ${s.passedCount} • Fail: ${s.failedCount} • Warn: ${s.warningCount} • Skip/N-S: ${s.skippedCount + s.notSupportedCount}",
                            color = Color(0xFFCBD5E1),
                            fontSize = 11.sp
                        )
                        Text(
                            "Severity: Crit ${s.criticalCount} | High ${s.highCount} | Med ${s.mediumCount} | Low ${s.lowCount}",
                            color = NexoraTheme.TextSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            "Lifecycle: NEW ${s.newIssues.size} • KNOWN ${s.knownIssues.size} • RESOLVED ${s.resolvedIssues.size} • REGRESSED ${s.regressedIssues.size}",
                            color = NexoraTheme.AccentCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = {
                                    val body = if (shareAsJson) NexoraDiagnosticReportExporter.toJson(s)
                                    else NexoraDiagnosticReportExporter.toMarkdown(s)
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = if (shareAsJson) "application/json" else "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "NEXORA Diagnostic Report (${s.scanId})")
                                        putExtra(Intent.EXTRA_TEXT, body)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(share, "Share Redacted Report")) }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B))
                            ) {
                                Text("Share Report", color = NexoraTheme.AccentCyan, fontSize = 11.sp)
                            }
                            Text(
                                text = if (shareAsJson) "Format: JSON" else "Format: MD/TXT",
                                color = NexoraTheme.TextSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable { shareAsJson = !shareAsJson }.padding(4.dp)
                            )
                        }
                    }

                    s.forensicAudit?.let { fa ->
                        val mig = fa.migrationAudit
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF141824))
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text("Project Files & Recovery Audit", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Total: ${fa.totalJsonFiles} • proj_*: ${fa.projFilesCount} • extras_*: ${fa.extrasFilesCount} • Corrupt: ${fa.corruptFilesCount} • .bak Recoverable: ${fa.recoverableWithBackupCount}",
                                color = Color(0xFFCBD5E1),
                                fontSize = 11.sp
                            )
                            Text(
                                "V2: ${mig.v2Valid} ok / ${mig.v2Corrupt} bad • V1: ${mig.v1Migratable} migratable / ${mig.v1Corrupt} bad • Extras: ${mig.extrasValid} ok (${mig.extrasLegacyNoVersion} no-ver)",
                                color = NexoraTheme.TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }

                    // Filter Tabs
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DiagnosticFilterTab.values().forEach { tab ->
                            val active = tab == selectedTab
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) NexoraTheme.AccentCyan else NexoraTheme.SurfaceCard)
                                    .clickable { selectedTab = tab }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    tab.label,
                                    color = if (active) Color.Black else Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    val newCheckIds = s.newIssues.map { it.checkId }.toSet()
                    val filtered = s.results.filter { r ->
                        when (selectedTab) {
                            DiagnosticFilterTab.ALL -> true
                            DiagnosticFilterTab.ISSUES -> r.status == DiagnosticStatus.FAIL || r.status == DiagnosticStatus.WARNING
                            DiagnosticFilterTab.NEW -> r.checkId in newCheckIds
                            DiagnosticFilterTab.SKIPPED -> r.status == DiagnosticStatus.SKIPPED || r.status == DiagnosticStatus.NOT_SUPPORTED
                            DiagnosticFilterTab.PASSED -> r.status == DiagnosticStatus.PASS
                        }
                    }

                    filtered.forEach { r ->
                        val isExpanded = r.checkId in expandedIds
                        val badgeColor = when (r.status) {
                            DiagnosticStatus.PASS -> Color(0xFF10B981)
                            DiagnosticStatus.WARNING -> Color(0xFFF59E0B)
                            DiagnosticStatus.FAIL -> NexoraTheme.DangerRed
                            DiagnosticStatus.SKIPPED, DiagnosticStatus.NOT_SUPPORTED -> Color(0xFF60A5FA)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(NexoraTheme.SurfaceCard)
                                .clickable {
                                    expandedIds = if (isExpanded) expandedIds - r.checkId else expandedIds + r.checkId
                                }
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${r.module.code} · ${r.title}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(r.status.name, color = badgeColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(r.summary, color = Color(0xFFCBD5E1), fontSize = 11.sp)
                            if (isExpanded) {
                                if (r.relativePath.isNotBlank()) Text("Path: ${r.relativePath}", color = Color(0xFF93C5FD), fontSize = 10.sp)
                                if (r.evidence.isNotBlank()) Text("Evidence: ${NexoraIssueFingerprint.redactSensitive(r.evidence)}", color = NexoraTheme.TextSecondary, fontSize = 10.sp)
                                if (r.rootCause.isNotBlank()) Text("Root cause (${r.rootCauseLabel}): ${r.rootCause}", color = NexoraTheme.TextSecondary, fontSize = 10.sp)
                                if (r.userImpact.isNotBlank()) Text("Impact: ${r.userImpact}", color = Color(0xFFFCD34D), fontSize = 10.sp)
                                if (r.suggestedFix.isNotBlank()) Text("Fix: ${r.suggestedFix}", color = NexoraTheme.AccentCyan, fontSize = 10.sp)
                                if (r.limitation.isNotBlank()) Text("Limitation: ${r.limitation}", color = NexoraTheme.TextSecondary, fontSize = 9.sp)
                                r.details.entries.forEach { (k, v) ->
                                    Text("• $k: ${NexoraIssueFingerprint.redactSensitive(v)}", color = Color(0xFF94A3B8), fontSize = 9.sp)
                                }
                                if (r.details["backupStatus"] == BackupRecoveryStatus.BACKUP_VALID_RECOVERABLE.name && r.checkId.startsWith("H_FILE_")) {
                                    val targetFileName = r.relativePath.substringAfterLast('/')
                                    TextButton(onClick = { pendingRestoreFile = targetFileName }) {
                                        Text("Restore from .bak (with snapshot)", color = NexoraTheme.WarningAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text("Confidence: ${r.confidence} • Severity: ${r.severity} • ${r.durationMs}ms", color = NexoraTheme.TextSecondary, fontSize = 9.sp)
                            }
                        }
                    }
                } ?: run {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NexoraTheme.SurfaceCard)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Ready for Read-Only System Scan", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Tap RUN FULL SYSTEM SCAN to inspect modules A–R (startup, media import, player bypass, timeline, encoders, audio, LUTs, project JSONs, AI Keystore, storage, OTA security, permissions, and more). Never deletes projects or uploads data.",
                            color = NexoraTheme.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }

                // Scan History
                if (historyState.scans.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Scan History (${historyState.scans.size})", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Clear History",
                            color = NexoraTheme.DangerRed,
                            fontSize = 11.sp,
                            modifier = Modifier.clickable { showClearConfirm = true }.padding(4.dp)
                        )
                    }
                    historyState.scans.take(6).forEach { h ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF141824))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${formatStamp(h.timestampMs)} • ${h.mode.name} • ${h.appVersionName}", color = Color(0xFFCBD5E1), fontSize = 10.sp)
                            Text("${h.healthScore}/100 (N:${h.newCount})", color = NexoraTheme.AccentCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    pendingRestoreFile?.let { fileName ->
        AlertDialog(
            onDismissRequest = { pendingRestoreFile = null },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Restore $fileName from .bak?") },
            text = {
                Text(
                    "NEXORA will first save a timestamped rollback snapshot (.pre_restore_*.bak) of the current file, then atomically restore from the verified .bak backup and verify SHA-256.",
                    fontSize = 12.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = java.io.File(NexoraDiagnosticRegistry.projectsDir(context), fileName)
                    val res = NexoraProjectRecovery.restoreFromBackupSafely(target)
                    restoreMessage = res.message
                    pendingRestoreFile = null
                }) { Text("Confirm Restore", color = NexoraTheme.WarningAmber, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreFile = null }) { Text("Cancel", color = Color.White) }
            }
        )
    }

    restoreMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { restoreMessage = null },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Recovery Result") },
            text = { Text(msg, fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = { restoreMessage = null }) { Text("OK", color = NexoraTheme.AccentCyan) }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Clear Diagnostic History?") },
            text = { Text("Deletes only local bug-detector scan history. Projects and media remain untouched.", fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    NexoraDiagnosticHistory.clear(historyFile)
                    historyState = DiagnosticHistoryState()
                    latestSummary = null
                    showClearConfirm = false
                }) { Text("Clear", color = NexoraTheme.DangerRed) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel", color = Color.White) }
            }
        )
    }
}
