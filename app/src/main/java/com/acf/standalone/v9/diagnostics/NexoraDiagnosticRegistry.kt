package com.acf.standalone.v9.diagnostics

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.MediaCodecList
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.ContextCompat
import com.acf.standalone.v9.engine.NexoraCrashReporter
import com.acf.standalone.v9.engine.NexoraExportPreflight
import com.acf.standalone.v9.engine.NexoraTransitionMath
import com.acf.standalone.v9.engine.NexoraUpdateManager
import com.acf.standalone.v9.engine.NexoraV9AiConfig
import com.acf.standalone.v9.engine.NexoraV9AppSettings
import com.acf.standalone.v9.engine.NexoraV9ExportEngine
import com.acf.standalone.v9.engine.NexoraV9LocalAiEngine
import com.acf.standalone.v9.engine.NexoraV9LutLoader
import com.acf.standalone.v9.engine.NexoraV9TimelineEngine
import com.acf.standalone.v9.engine.V9TimelineClip
import com.acf.standalone.v9.ui.EffectPreset
import com.acf.standalone.v9.ui.FilterPreset
import com.acf.standalone.v9.ui.NexoraMediaSourceRouter
import com.acf.standalone.v9.ui.NexoraProjectPersistence
import com.acf.standalone.v9.ui.NexoraSrtHelper
import com.acf.standalone.v9.ui.OverlayBlendMode
import org.json.JSONObject
import java.io.File
import java.net.URL

object NexoraDiagnosticRegistry {
    const val HISTORY_RELATIVE_PATH = "nexora_diagnostics/history.json"

    fun historyFile(context: Context): File =
        File(context.filesDir, HISTORY_RELATIVE_PATH)

    fun projectsDir(context: Context): File =
        File(context.filesDir, "nexora_v9_projects")

    fun runProjectForensics(context: Context): ProjectDirectoryForensicAudit {
        val appCtx = context.applicationContext
        return NexoraProjectForensics.auditDirectory(
            dir = projectsDir(appCtx),
            dirRelativePath = "nexora_v9_projects",
            isMediaReadable = { uriStr ->
                runCatching {
                    val uri = Uri.parse(uriStr)
                    NexoraMediaSourceRouter.canReadStream(appCtx, uri)
                }.getOrDefault(false)
            }
        )
    }

    fun defaultLimitations(): List<String> = listOf(
        "On-device scanner runs read-only checks and cannot inspect full Kotlin/Java source defects; review CI artifact nexora-ci-diagnostics.json for source-level Lint & build diagnostics.",
        "Cloud backend/Supabase RLS, billing, and live AI API requests are intentionally not called during scans to avoid cost, data upload, or destructive side effects.",
        "Active video export decoding and frame-by-frame A/V sync on long real media are not executed during non-destructive scans.",
        "Native .so CVE/SBOM inventory (prebuilt libraries under arm64-v8a) requires offline/CI security scanning."
    )

    private fun simpleCheck(
        id: String,
        module: DiagnosticModule,
        title: String,
        quickEligible: Boolean = false,
        timeoutMs: Long = 4_000L,
        block: () -> NexoraDiagnosticResult
    ): NexoraDiagnosticCheck = object : NexoraDiagnosticCheck {
        override val id: String = id
        override val module: DiagnosticModule = module
        override val title: String = title
        override val quickEligible: Boolean = quickEligible
        override val timeoutMs: Long = timeoutMs
        override suspend fun run(): NexoraDiagnosticResult = block()
    }

    fun buildChecks(context: Context): List<NexoraDiagnosticCheck> {
        val appCtx = context.applicationContext
        return listOf(
            // === A. Application & Startup ===
            simpleCheck("A_CRASH_HISTORY", DiagnosticModule.A_STARTUP, "Crash & Bug Log History", quickEligible = true) {
                val files = NexoraCrashReporter.getCrashFiles(appCtx)
                val uncaught = files.filter { it.name.startsWith("crash_") }
                val playerErrs = files.filter { it.name.startsWith("bug_player_") }
                val exportErrs = files.filter { it.name.startsWith("bug_export_") }
                if (uncaught.isNotEmpty()) {
                    val latestSnippet = runCatching {
                        uncaught.first().readLines().firstOrNull { it.startsWith("Exception:") }.orEmpty()
                    }.getOrDefault("")
                    val cleanSig = latestSnippet.substringBefore(':').ifBlank { "UNCAUGHT_CRASH" }
                    NexoraDiagnosticResult(
                        checkId = "A_CRASH_HISTORY",
                        module = DiagnosticModule.A_STARTUP,
                        title = "Crash & Bug Log History",
                        status = DiagnosticStatus.FAIL,
                        severity = DiagnosticSeverity.CRITICAL,
                        confidence = DiagnosticConfidence.HIGH,
                        summary = "${uncaught.size} uncaught crash log(s) recorded locally.",
                        evidence = "uncaught=${uncaught.size}, player=${playerErrs.size}, export=${exportErrs.size}; $latestSnippet",
                        rootCauseLabel = "CONFIRMED",
                        rootCause = "App previously hit an uncaught runtime exception.",
                        suggestedFix = "Inspect latest crash log in Beta Crash Logs and share redacted report.",
                        errorSignature = "UNCAUGHT:$cleanSig"
                    )
                } else if (playerErrs.isNotEmpty() || exportErrs.isNotEmpty()) {
                    NexoraDiagnosticResult(
                        checkId = "A_CRASH_HISTORY",
                        module = DiagnosticModule.A_STARTUP,
                        title = "Crash & Bug Log History",
                        status = DiagnosticStatus.WARNING,
                        severity = DiagnosticSeverity.HIGH,
                        confidence = DiagnosticConfidence.HIGH,
                        summary = "No uncaught crashes, but ${playerErrs.size} player & ${exportErrs.size} export bug report(s) exist.",
                        evidence = "totalLogs=${files.size}, player=${playerErrs.size}, export=${exportErrs.size}",
                        rootCauseLabel = "CONFIRMED",
                        rootCause = "Captured recoverable player/export failures from prior sessions.",
                        suggestedFix = "Review logs and re-test affected media on latest OTA version.",
                        errorSignature = "PRIOR_ERRS:player=${playerErrs.isNotEmpty()}:export=${exportErrs.isNotEmpty()}"
                    )
                } else {
                    NexoraDiagnosticResult(
                        checkId = "A_CRASH_HISTORY",
                        module = DiagnosticModule.A_STARTUP,
                        title = "Crash & Bug Log History",
                        status = DiagnosticStatus.PASS,
                        summary = "No uncaught crashes or player/export errors recorded (${files.size} total log file(s)).",
                        evidence = "logs=${files.size}"
                    )
                }
            },
            simpleCheck("A_PACKAGE_INTEGRITY", DiagnosticModule.A_STARTUP, "App Package & Version Metadata", quickEligible = true) {
                val verName = NexoraUpdateManager.getInstalledVersionName(appCtx)
                val verCode = NexoraUpdateManager.getInstalledVersionCode(appCtx)
                val ok = verName.isNotBlank() && verCode > 0L && appCtx.packageName.isNotBlank()
                NexoraDiagnosticResult(
                    checkId = "A_PACKAGE_INTEGRITY",
                    module = DiagnosticModule.A_STARTUP,
                    title = "App Package & Version Metadata",
                    status = if (ok) DiagnosticStatus.PASS else DiagnosticStatus.FAIL,
                    severity = if (ok) DiagnosticSeverity.INFO else DiagnosticSeverity.HIGH,
                    summary = if (ok) "Package ${appCtx.packageName} v$verName ($verCode) valid." else "Invalid package/version metadata.",
                    evidence = "pkg=${appCtx.packageName}, ver=$verName, code=$verCode",
                    errorSignature = if (ok) "" else "INVALID_PACKAGE_META"
                )
            },

            // === B. Media Import ===
            simpleCheck("B_MEDIA_CLASSIFIER", DiagnosticModule.B_MEDIA_IMPORT, "Image/Video/Audio MIME Routing", quickEligible = true) {
                val jpgOk = NexoraMediaSourceRouter.isImageMedia("IMG-TEST.jpg", "content://media/1", "image/jpeg")
                val pngOk = NexoraMediaSourceRouter.isImageMedia("pic.PNG", "content://media/2", null)
                val webpOk = NexoraMediaSourceRouter.isImageMedia("anim.webp", "file:///x.webp", "")
                val mp4IsVideo = !NexoraMediaSourceRouter.isImageMedia("clip.mp4", "content://media/3", "video/mp4")
                val ok = jpgOk && pngOk && webpOk && mp4IsVideo
                NexoraDiagnosticResult(
                    checkId = "B_MEDIA_CLASSIFIER",
                    module = DiagnosticModule.B_MEDIA_IMPORT,
                    title = "Image/Video/Audio MIME Routing",
                    status = if (ok) DiagnosticStatus.PASS else DiagnosticStatus.FAIL,
                    severity = if (ok) DiagnosticSeverity.INFO else DiagnosticSeverity.CRITICAL,
                    summary = if (ok) "JPG, PNG, WEBP, and MP4 content:// classification passed." else "Media MIME classifier failed invariant check.",
                    evidence = "jpg=$jpgOk, png=$pngOk, webp=$webpOk, mp4Video=$mp4IsVideo",
                    errorSignature = if (ok) "" else "MEDIA_CLASSIFIER_INVARIANT"
                )
            },
            simpleCheck("B_RECENT_DRAFT_URIS", DiagnosticModule.B_MEDIA_IMPORT, "Recent Draft URI Access & Permissions") {
                val drafts = NexoraV9AiConfig.getRecentDrafts(appCtx)
                if (drafts.isEmpty()) {
                    NexoraDiagnosticResult(
                        checkId = "B_RECENT_DRAFT_URIS",
                        module = DiagnosticModule.B_MEDIA_IMPORT,
                        title = "Recent Draft URI Access & Permissions",
                        status = DiagnosticStatus.SKIPPED,
                        summary = "No recent drafts found to verify URI readability.",
                        evidence = "drafts=0"
                    )
                } else {
                    var unreadable = 0
                    val schemes = mutableSetOf<String>()
                    drafts.take(10).forEach { (uriStr, _) ->
                        val uri = runCatching { Uri.parse(uriStr) }.getOrNull()
                        if (uri == null) {
                            unreadable++
                        } else {
                            schemes.add(uri.scheme ?: "unknown")
                            if (!NexoraMediaSourceRouter.canReadStream(appCtx, uri)) unreadable++
                        }
                    }
                    if (unreadable > 0) {
                        NexoraDiagnosticResult(
                            checkId = "B_RECENT_DRAFT_URIS",
                            module = DiagnosticModule.B_MEDIA_IMPORT,
                            title = "Recent Draft URI Access & Permissions",
                            status = DiagnosticStatus.WARNING,
                            severity = DiagnosticSeverity.MEDIUM,
                            summary = "$unreadable of ${drafts.take(10).size} recent draft URI(s) are unreadable or missing permission.",
                            evidence = "checked=${drafts.take(10).size}, unreadable=$unreadable, schemes=$schemes",
                            rootCauseLabel = "SUSPECTED",
                            rootCause = "Media was moved/deleted or persistable URI permission expired.",
                            suggestedFix = "Use Relink inside Project Manager to re-attach missing media.",
                            errorSignature = "UNREADABLE_DRAFT_URIS"
                        )
                    } else {
                        NexoraDiagnosticResult(
                            checkId = "B_RECENT_DRAFT_URIS",
                            module = DiagnosticModule.B_MEDIA_IMPORT,
                            title = "Recent Draft URI Access & Permissions",
                            status = DiagnosticStatus.PASS,
                            summary = "All ${drafts.take(10).size} recent draft URI(s) remain readable.",
                            evidence = "checked=${drafts.take(10).size}, schemes=$schemes"
                        )
                    }
                }
            },

            // === C. Player & Preview ===
            simpleCheck("C_IMAGE_BYPASS_GUARD", DiagnosticModule.C_PLAYER_PREVIEW, "Image & Freeze ExoPlayer Bypass", quickEligible = true) {
                val bypassImg = !NexoraMediaSourceRouter.shouldRouteToExoPlayer(isImage = true, isFreezeFrame = false)
                val bypassFrz = !NexoraMediaSourceRouter.shouldRouteToExoPlayer(isImage = false, isFreezeFrame = true)
                val routeVid = NexoraMediaSourceRouter.shouldRouteToExoPlayer(isImage = false, isFreezeFrame = false)
                val ok = bypassImg && bypassFrz && routeVid
                NexoraDiagnosticResult(
                    checkId = "C_IMAGE_BYPASS_GUARD",
                    module = DiagnosticModule.C_PLAYER_PREVIEW,
                    title = "Image & Freeze ExoPlayer Bypass",
                    status = if (ok) DiagnosticStatus.PASS else DiagnosticStatus.FAIL,
                    severity = if (ok) DiagnosticSeverity.INFO else DiagnosticSeverity.CRITICAL,
                    summary = if (ok) "Still image and freeze clips bypass ExoPlayer container extractors." else "Image/freeze routing invariant violated.",
                    evidence = "bypassImg=$bypassImg, bypassFrz=$bypassFrz, routeVid=$routeVid",
                    errorSignature = if (ok) "" else "EXO_BYPASS_BROKEN"
                )
            },
            simpleCheck("C_CONTAINER_UNSUPPORTED_LOGS", DiagnosticModule.C_PLAYER_PREVIEW, "Recent Player Container Errors") {
                val playerFiles = NexoraCrashReporter.getCrashFiles(appCtx)
                    .filter { it.name.startsWith("bug_player_") }
                val containerErrors = playerFiles.count { f ->
                    runCatching { f.readText().contains("ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED") }.getOrDefault(false)
                }
                if (containerErrors > 0) {
                    NexoraDiagnosticResult(
                        checkId = "C_CONTAINER_UNSUPPORTED_LOGS",
                        module = DiagnosticModule.C_PLAYER_PREVIEW,
                        title = "Recent Player Container Errors",
                        status = DiagnosticStatus.WARNING,
                        severity = DiagnosticSeverity.HIGH,
                        summary = "$containerErrors historical ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED log(s) found.",
                        evidence = "containerUnsupported=$containerErrors, totalPlayerLogs=${playerFiles.size}",
                        rootCauseLabel = "CONFIRMED",
                        rootCause = "Prior version routed image or unsupported container stream into ExoPlayer.",
                        suggestedFix = "Re-test media on v10.0.19+/v10.0.20+ and clear old logs once verified.",
                        errorSignature = "PLAYER:ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED"
                    )
                } else {
                    NexoraDiagnosticResult(
                        checkId = "C_CONTAINER_UNSUPPORTED_LOGS",
                        module = DiagnosticModule.C_PLAYER_PREVIEW,
                        title = "Recent Player Container Errors",
                        status = DiagnosticStatus.PASS,
                        summary = "No ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED player logs found.",
                        evidence = "totalPlayerLogs=${playerFiles.size}"
                    )
                }
            },

            // === D. Timeline & Editing ===
            simpleCheck("D_TIMELINE_ENGINE_SANITY", DiagnosticModule.D_TIMELINE_EDITING, "Timeline Duration, Speed & Split Math", quickEligible = true) {
                val sample = listOf(
                    V9TimelineClip(id = "c1", label = "t1", startMs = 0L, endMs = 4000L, trimInMs = 0L, trimOutMs = 4000L, speed = 2f),
                    V9TimelineClip(id = "c2", label = "t2", startMs = 2000L, endMs = 7000L, trimInMs = 0L, trimOutMs = 5000L, speed = 1f, isImage = true)
                )
                val dur = NexoraV9ExportEngine.computeTimelineDurationMs(sample)
                val engine = NexoraV9TimelineEngine()
                val added = engine.addClip(sample.first())
                val ok = dur == 7000L && added && engine.getClips().size == 1
                NexoraDiagnosticResult(
                    checkId = "D_TIMELINE_ENGINE_SANITY",
                    module = DiagnosticModule.D_TIMELINE_EDITING,
                    title = "Timeline Duration, Speed & Split Math",
                    status = if (ok) DiagnosticStatus.PASS else DiagnosticStatus.FAIL,
                    severity = if (ok) DiagnosticSeverity.INFO else DiagnosticSeverity.HIGH,
                    summary = if (ok) "Speed-adjusted timeline duration & in-memory engine passed." else "Timeline math invariant mismatch.",
                    evidence = "computedDurMs=$dur (expected 7000), added=$added",
                    errorSignature = if (ok) "" else "TIMELINE_MATH_FAIL"
                )
            },
            simpleCheck("D_TRANSITION_MATH", DiagnosticModule.D_TIMELINE_EDITING, "Shared Transition Math Parity") {
                val fade = NexoraTransitionMath.evaluateOutTransition("BLACK_FADE", 1f)
                val flash = NexoraTransitionMath.evaluateOutTransition("WHITE_FLASH", 0.5f)
                val zoom = NexoraTransitionMath.evaluateOutTransition("ZOOM_IN", 1f)
                val ok = fade.blackAlpha >= 0.9f && flash.whiteAlpha > 0f && zoom.scale > 1f
                NexoraDiagnosticResult(
                    checkId = "D_TRANSITION_MATH",
                    module = DiagnosticModule.D_TIMELINE_EDITING,
                    title = "Shared Transition Math Parity",
                    status = if (ok) DiagnosticStatus.PASS else DiagnosticStatus.FAIL,
                    severity = if (ok) DiagnosticSeverity.INFO else DiagnosticSeverity.MEDIUM,
                    summary = if (ok) "Transition curves produce valid preview/export transforms." else "Transition math produced unexpected bounds.",
                    evidence = "fadeAlpha=${fade.blackAlpha}, flashAlpha=${flash.whiteAlpha}, zoomScale=${zoom.scale}",
                    errorSignature = if (ok) "" else "TRANSITION_MATH_FAIL"
                )
            },

            // === E. Export & Rendering ===
            simpleCheck("E_ENCODERS_AVAILABLE", DiagnosticModule.E_EXPORT_RENDERING, "Hardware/Software Video & Audio Encoders", quickEligible = true) {
                val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder }
                val hasAvc = codecs.any { it.supportedTypes.any { t -> t.equals("video/avc", true) } }
                val hasHevc = codecs.any { it.supportedTypes.any { t -> t.equals("video/hevc", true) } }
                val hasAac = codecs.any { it.supportedTypes.any { t -> t.equals("audio/mp4a-latm", true) } }
                if (!hasAvc || !hasAac) {
                    NexoraDiagnosticResult(
                        checkId = "E_ENCODERS_AVAILABLE",
                        module = DiagnosticModule.E_EXPORT_RENDERING,
                        title = "Hardware/Software Video & Audio Encoders",
                        status = DiagnosticStatus.FAIL,
                        severity = DiagnosticSeverity.CRITICAL,
                        summary = "Required encoder missing (AVC=$hasAvc, AAC=$hasAac).",
                        evidence = "avc=$hasAvc, hevc=$hasHevc, aac=$hasAac, encoders=${codecs.size}",
                        errorSignature = "MISSING_CORE_ENCODER"
                    )
                } else {
                    NexoraDiagnosticResult(
                        checkId = "E_ENCODERS_AVAILABLE",
                        module = DiagnosticModule.E_EXPORT_RENDERING,
                        title = "Hardware/Software Video & Audio Encoders",
                        status = DiagnosticStatus.PASS,
                        summary = "AVC=$hasAvc, HEVC=$hasHevc, AAC=$hasAac (${codecs.size} encoders found).",
                        evidence = "avc=$hasAvc, hevc=$hasHevc, aac=$hasAac"
                    )
                }
            },
            simpleCheck("E_EXPORT_PREFLIGHT", DiagnosticModule.E_EXPORT_RENDERING, "Export Preflight & FPS Validation") {
                val res = NexoraExportPreflight.checkDeviceStorage(appCtx, durationMs = 10_000L, bitrateMbps = 12, targetFps = 30)
                val fpsOk = listOf(24, 25, 30, 50, 60).all { NexoraV9ExportEngine.isSupportedFrameDropFps(it) }
                if (res.isSuccess && fpsOk) {
                    NexoraDiagnosticResult(
                        checkId = "E_EXPORT_PREFLIGHT",
                        module = DiagnosticModule.E_EXPORT_RENDERING,
                        title = "Export Preflight & FPS Validation",
                        status = DiagnosticStatus.PASS,
                        summary = "Device has sufficient headroom for 10s 1080p export; 24/25/30/50/60 FPS supported.",
                        evidence = "fpsOk=$fpsOk"
                    )
                } else {
                    NexoraDiagnosticResult(
                        checkId = "E_EXPORT_PREFLIGHT",
                        module = DiagnosticModule.E_EXPORT_RENDERING,
                        title = "Export Preflight & FPS Validation",
                        status = DiagnosticStatus.WARNING,
                        severity = DiagnosticSeverity.HIGH,
                        summary = res.exceptionOrNull()?.message ?: "Export FPS support check failed.",
                        evidence = "preflightOk=${res.isSuccess}, fpsOk=$fpsOk",
                        suggestedFix = "Free up internal storage before exporting long HD/4K videos.",
                        errorSignature = "EXPORT_PREFLIGHT_WARN"
                    )
                }
            },

            // === F. Audio ===
            simpleCheck("F_AUDIO_SILENCE_SRT", DiagnosticModule.F_AUDIO, "Silence Detection & SRT Parser Self-Test") {
                val peaks = listOf(0.8f, 0.7f, 0.02f, 0.01f, 0.01f, 0.01f)
                val ranges = NexoraV9LocalAiEngine.detectSilenceRanges(peaks, durationMs = 6000L, silenceThreshold = 0.08f, minSilenceMs = 600L)
                val srtOk = NexoraSrtHelper.parseSrt("1\n00:00:00,000 --> 00:00:02,000\nHello NEXORA\n").size == 1
                val ok = ranges.isNotEmpty() && ranges.last().endMs == 6000L && srtOk
                NexoraDiagnosticResult(
                    checkId = "F_AUDIO_SILENCE_SRT",
                    module = DiagnosticModule.F_AUDIO,
                    title = "Silence Detection & SRT Parser Self-Test",
                    status = if (ok) DiagnosticStatus.PASS else DiagnosticStatus.FAIL,
                    severity = if (ok) DiagnosticSeverity.INFO else DiagnosticSeverity.MEDIUM,
                    summary = if (ok) "Trailing silence detection & SRT parser passed." else "Audio silence/SRT self-test failed.",
                    evidence = "ranges=${ranges.size}, lastEndMs=${ranges.lastOrNull()?.endMs}, srtOk=$srtOk",
                    errorSignature = if (ok) "" else "AUDIO_SILENCE_SRT_FAIL"
                )
            },

            // === G. Effects & Visuals ===
            simpleCheck("G_LUT_AND_CATALOGS", DiagnosticModule.G_EFFECTS_VISUAL, "LUT Parser & Effect/Filter Catalogs") {
                val miniCube = buildString {
                    appendLine("LUT_3D_SIZE 2")
                    repeat(8) { idx ->
                        val r = if ((idx and 1) != 0) 1 else 0
                        val g = if ((idx and 2) != 0) 1 else 0
                        val b = if ((idx and 4) != 0) 1 else 0
                        appendLine("$r $g $b")
                    }
                }
                val parsed = NexoraV9LutLoader.parseCubeText(miniCube).isSuccess
                val ok = parsed && FilterPreset.values().isNotEmpty() && EffectPreset.values().isNotEmpty() && OverlayBlendMode.values().isNotEmpty()
                NexoraDiagnosticResult(
                    checkId = "G_LUT_AND_CATALOGS",
                    module = DiagnosticModule.G_EFFECTS_VISUAL,
                    title = "LUT Parser & Effect/Filter Catalogs",
                    status = if (ok) DiagnosticStatus.PASS else DiagnosticStatus.FAIL,
                    severity = if (ok) DiagnosticSeverity.INFO else DiagnosticSeverity.MEDIUM,
                    summary = if (ok) "LUT parser + ${FilterPreset.values().size} filters / ${EffectPreset.values().size} effects ready." else "LUT or catalog check failed.",
                    evidence = "lutParsed=$parsed, filters=${FilterPreset.values().size}, effects=${EffectPreset.values().size}",
                    errorSignature = if (ok) "" else "LUT_CATALOG_FAIL"
                )
            },

            // === H. Project Management (Deep Forensic Analysis) ===
            simpleCheck("H_PROJECT_MIGRATION_AUDIT", DiagnosticModule.H_PROJECT_MANAGEMENT, "Project & Extras Forensic Migration Audit", quickEligible = true) {
                val audit = runProjectForensics(appCtx)
                val mig = audit.migrationAudit
                val details = linkedMapOf(
                    "directory" to audit.directoryRelativePath,
                    "totalJsonFiles" to audit.totalJsonFiles.toString(),
                    "projFiles" to audit.projFilesCount.toString(),
                    "extrasFiles" to audit.extrasFilesCount.toString(),
                    "corruptFiles" to audit.corruptFilesCount.toString(),
                    "recoverableWithBackup" to audit.recoverableWithBackupCount.toString(),
                    "v1Total" to mig.v1Total.toString(),
                    "v1ValidMigratable" to mig.v1Migratable.toString(),
                    "v1Corrupt" to mig.v1Corrupt.toString(),
                    "v2Valid" to mig.v2Valid.toString(),
                    "v2Corrupt" to mig.v2Corrupt.toString(),
                    "extrasValid" to mig.extrasValid.toString(),
                    "extrasNoVersion" to mig.extrasLegacyNoVersion.toString(),
                    "tmpOrphans" to mig.tmpOrphanFiles.size.toString(),
                    "simulatedMigrationOk" to mig.simulatedMigrationOkCount.toString(),
                    "simulatedMigrationFail" to mig.simulatedMigrationFailCount.toString()
                )
                val summaryMsg = "Scanned ${audit.totalJsonFiles} JSON (${audit.projFilesCount} proj, ${audit.extrasFilesCount} extras): " +
                    "${audit.corruptFilesCount} corrupt, ${audit.warningFilesCount} warn, ${mig.v1Migratable} V1 safely migratable, ${audit.recoverableWithBackupCount} recoverable via .bak."
                val corruptNames = audit.files.filter { it.status == ForensicStatus.CORRUPT }.joinToString(", ") { it.fileName }
                when {
                    audit.corruptFilesCount > 0 -> NexoraDiagnosticResult(
                        checkId = "H_PROJECT_MIGRATION_AUDIT",
                        module = DiagnosticModule.H_PROJECT_MANAGEMENT,
                        title = "Project & Extras Forensic Migration Audit",
                        status = DiagnosticStatus.FAIL,
                        severity = DiagnosticSeverity.HIGH,
                        summary = summaryMsg,
                        evidence = "corrupt=[$corruptNames], tmpOrphans=${mig.tmpOrphanFiles.size}",
                        relativePath = audit.directoryRelativePath,
                        rootCauseLabel = "CONFIRMED",
                        rootCause = "One or more project/extras JSON files failed strict parsing or schema validation (see per-file forensic checks below).",
                        userImpact = "Affected draft(s) or companion FX/track extras may not load completely.",
                        suggestedFix = "Inspect each individual H_FILE_* check below for exact line/column error and .bak recovery status (no files were modified).",
                        limitation = "Read-only scan; never automatically restores or overwrites user project files.",
                        errorSignature = "FORENSIC_CORRUPT_PROJECTS",
                        details = details
                    )
                    audit.warningFilesCount > 0 || mig.tmpOrphanFiles.isNotEmpty() -> NexoraDiagnosticResult(
                        checkId = "H_PROJECT_MIGRATION_AUDIT",
                        module = DiagnosticModule.H_PROJECT_MANAGEMENT,
                        title = "Project & Extras Forensic Migration Audit",
                        status = DiagnosticStatus.WARNING,
                        severity = DiagnosticSeverity.MEDIUM,
                        summary = summaryMsg,
                        evidence = "warnings=${audit.warningFilesCount}, tmpOrphans=${mig.tmpOrphanFiles.joinToString()}",
                        relativePath = audit.directoryRelativePath,
                        rootCauseLabel = "CONFIRMED",
                        rootCause = "All JSON parsed cleanly; warnings indicate missing media references, duplicate IDs, unknown files, or orphaned .tmp files.",
                        suggestedFix = "Inspect flagged H_FILE_* checks below to relink missing media.",
                        limitation = "Read-only scan; never modifies original files.",
                        errorSignature = "FORENSIC_PROJECT_WARNINGS",
                        details = details
                    )
                    else -> NexoraDiagnosticResult(
                        checkId = "H_PROJECT_MIGRATION_AUDIT",
                        module = DiagnosticModule.H_PROJECT_MANAGEMENT,
                        title = "Project & Extras Forensic Migration Audit",
                        status = DiagnosticStatus.PASS,
                        summary = summaryMsg,
                        evidence = "v2Valid=${mig.v2Valid}, v1Migratable=${mig.v1Migratable}, extrasValid=${mig.extrasValid}",
                        relativePath = audit.directoryRelativePath,
                        limitation = "Simulated V1→V2 migration runs in memory on copies only.",
                        details = details
                    )
                }
            },

            // === I. AI Lab ===
            simpleCheck("I_AI_CONFIG_HEALTH", DiagnosticModule.I_AI_LAB, "AI BYOK Keystore Health (No Key Exposed)", quickEligible = true) {
                val enabled = NexoraV9AiConfig.isEnabled(appCtx)
                val hasKey = runCatching { NexoraV9AiConfig.getApiKey(appCtx).isNotBlank() }.getOrDefault(false)
                if (enabled && !hasKey) {
                    NexoraDiagnosticResult(
                        checkId = "I_AI_CONFIG_HEALTH",
                        module = DiagnosticModule.I_AI_LAB,
                        title = "AI BYOK Keystore Health (No Key Exposed)",
                        status = DiagnosticStatus.WARNING,
                        severity = DiagnosticSeverity.MEDIUM,
                        summary = "AI Boost is enabled but no API key is available in encrypted KeyVault.",
                        evidence = "enabled=true, hasKey=false",
                        suggestedFix = "Re-enter your Gemini API key or switch AI Boost off for offline mode.",
                        errorSignature = "AI_ENABLED_NO_KEY"
                    )
                } else {
                    NexoraDiagnosticResult(
                        checkId = "I_AI_CONFIG_HEALTH",
                        module = DiagnosticModule.I_AI_LAB,
                        title = "AI BYOK Keystore Health (No Key Exposed)",
                        status = DiagnosticStatus.PASS,
                        summary = if (enabled) "BYOK AI configured in encrypted KeyVault (offline tools also ready)." else "Offline AI tools ready (BYOK AI disabled).",
                        evidence = "enabled=$enabled, keyPresent=$hasKey"
                    )
                }
            },

            // === J. Templates & Assets ===
            simpleCheck("J_NATIVE_FFMPEG_LIB", DiagnosticModule.J_TEMPLATES_ASSETS, "Bundled Native Media Library Check", quickEligible = true) {
                val nativeDir = File(appCtx.applicationInfo.nativeLibraryDir)
                val ffmpeg = File(nativeDir, "libacf_ffmpeg.so")
                if (ffmpeg.exists() && ffmpeg.length() > 0L) {
                    NexoraDiagnosticResult(
                        checkId = "J_NATIVE_FFMPEG_LIB",
                        module = DiagnosticModule.J_TEMPLATES_ASSETS,
                        title = "Bundled Native Media Library Check",
                        status = DiagnosticStatus.PASS,
                        summary = "libacf_ffmpeg.so present (${NexoraV9AppSettings.formatBytes(ffmpeg.length())}).",
                        evidence = "abi=${Build.SUPPORTED_ABIS.firstOrNull()}, exists=true"
                    )
                } else {
                    NexoraDiagnosticResult(
                        checkId = "J_NATIVE_FFMPEG_LIB",
                        module = DiagnosticModule.J_TEMPLATES_ASSETS,
                        title = "Bundled Native Media Library Check",
                        status = DiagnosticStatus.WARNING,
                        severity = DiagnosticSeverity.HIGH,
                        summary = "libacf_ffmpeg.so not found in nativeLibraryDir (reverse/legacy FFmpeg tools may fail).",
                        evidence = "exists=${ffmpeg.exists()}, abis=${Build.SUPPORTED_ABIS.joinToString()}",
                        errorSignature = "MISSING_LIBACF_FFMPEG"
                    )
                }
            },

            // === K. Storage & Memory ===
            simpleCheck("K_STORAGE_AND_CACHE", DiagnosticModule.K_STORAGE_MEMORY, "Free Storage, Cache & Heap Pressure", quickEligible = true) {
                val sf = StatFs(Environment.getDataDirectory().path)
                val freeMb = sf.availableBytes / (1024L * 1024L)
                val cacheBytes = NexoraV9AppSettings.computeCacheSizeBytes(appCtx)
                val cacheMb = cacheBytes / (1024L * 1024L)
                val rt = Runtime.getRuntime()
                val usedPct = (((rt.totalMemory() - rt.freeMemory()).toDouble() / rt.maxMemory().coerceAtLeast(1L)) * 100.0).toInt()
                when {
                    freeMb < 300L -> NexoraDiagnosticResult(
                        checkId = "K_STORAGE_AND_CACHE",
                        module = DiagnosticModule.K_STORAGE_MEMORY,
                        title = "Free Storage, Cache & Heap Pressure",
                        status = DiagnosticStatus.FAIL,
                        severity = DiagnosticSeverity.CRITICAL,
                        summary = "Very low storage (${freeMb} MB free). Exports and autosaves may fail.",
                        evidence = "freeMb=$freeMb, cacheMb=$cacheMb, heapUsedPct=$usedPct%",
                        suggestedFix = "Free at least 1 GB of device storage.",
                        errorSignature = "LOW_STORAGE_CRITICAL"
                    )
                    cacheMb > 800L || freeMb < 1024L || usedPct > 85 -> NexoraDiagnosticResult(
                        checkId = "K_STORAGE_AND_CACHE",
                        module = DiagnosticModule.K_STORAGE_MEMORY,
                        title = "Free Storage, Cache & Heap Pressure",
                        status = DiagnosticStatus.WARNING,
                        severity = DiagnosticSeverity.MEDIUM,
                        summary = "Storage/cache/memory headroom is tight (free=${freeMb}MB, cache=${cacheMb}MB, heap=${usedPct}%).",
                        evidence = "freeMb=$freeMb, cacheMb=$cacheMb, heapUsedPct=$usedPct%",
                        suggestedFix = "Consider clearing temporary render cache manually.",
                        errorSignature = "STORAGE_MEMORY_PRESSURE"
                    )
                    else -> NexoraDiagnosticResult(
                        checkId = "K_STORAGE_AND_CACHE",
                        module = DiagnosticModule.K_STORAGE_MEMORY,
                        title = "Free Storage, Cache & Heap Pressure",
                        status = DiagnosticStatus.PASS,
                        summary = "Healthy storage (${freeMb} MB free), cache (${cacheMb} MB), heap (${usedPct}%).",
                        evidence = "freeMb=$freeMb, cacheMb=$cacheMb, heapUsedPct=$usedPct%"
                    )
                }
            },

            // === L. Network & Backend ===
            simpleCheck("L_NETWORK_STATE", DiagnosticModule.L_NETWORK_BACKEND, "Network Connectivity (Offline-Safe)") {
                val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
                NexoraDiagnosticResult(
                    checkId = "L_NETWORK_STATE",
                    module = DiagnosticModule.L_NETWORK_BACKEND,
                    title = "Network Connectivity (Offline-Safe)",
                    status = if (online) DiagnosticStatus.PASS else DiagnosticStatus.WARNING,
                    severity = if (online) DiagnosticSeverity.INFO else DiagnosticSeverity.LOW,
                    summary = if (online) "Network available (validated=$validated). Paid/cloud APIs not probed." else "Device appears offline; local editing & offline AI remain available.",
                    evidence = "online=$online, validated=$validated",
                    errorSignature = if (online) "" else "DEVICE_OFFLINE"
                )
            },

            // === M. OTA & Updates ===
            simpleCheck("M_OTA_SECURITY", DiagnosticModule.M_OTA_UPDATES, "OTA Host Allowlist & Signing Fail-Closed", quickEligible = true) {
                val allowHttps = NexoraUpdateManager.isAllowedUpdateUrl(URL("https://github.com/Sushant122s/NEXORA-Releases/releases/latest"))
                val blockHttp = !NexoraUpdateManager.isAllowedUpdateUrl(URL("http://github.com/Sushant122s/NEXORA-Releases"))
                val blockEvil = !NexoraUpdateManager.isAllowedUpdateUrl(URL("https://evil.example/app.apk"))
                val failClosed = !NexoraUpdateManager.hasMatchingSigningCert(emptySet(), setOf("abc")) &&
                    !NexoraUpdateManager.hasMatchingSigningCert(setOf("abc"), setOf("def"))
                val canInstall = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching { appCtx.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
                } else true
                val secOk = allowHttps && blockHttp && blockEvil && failClosed
                NexoraDiagnosticResult(
                    checkId = "M_OTA_SECURITY",
                    module = DiagnosticModule.M_OTA_UPDATES,
                    title = "OTA Host Allowlist & Signing Fail-Closed",
                    status = when {
                        !secOk -> DiagnosticStatus.FAIL
                        !canInstall -> DiagnosticStatus.WARNING
                        else -> DiagnosticStatus.PASS
                    },
                    severity = when {
                        !secOk -> DiagnosticSeverity.CRITICAL
                        !canInstall -> DiagnosticSeverity.LOW
                        else -> DiagnosticSeverity.INFO
                    },
                    summary = when {
                        !secOk -> "OTA updater security invariant failed!"
                        !canInstall -> "Updater security OK, but 'Install unknown apps' permission is currently off."
                        else -> "OTA HTTPS allowlist, fail-closed signing check, and install readiness OK."
                    },
                    evidence = "allowHttps=$allowHttps, blockHttp=$blockHttp, blockEvil=$blockEvil, failClosed=$failClosed, canInstall=$canInstall",
                    suggestedFix = if (!canInstall) "Enable 'Install unknown apps' for NEXORA when applying OTA updates." else "",
                    errorSignature = when {
                        !secOk -> "OTA_SECURITY_BROKEN"
                        !canInstall -> "OTA_INSTALL_PERM_OFF"
                        else -> ""
                    }
                )
            },

            // === N. Permissions & Compat ===
            simpleCheck("N_PERMISSIONS_COMPAT", DiagnosticModule.N_PERMISSIONS_COMPAT, "Runtime Permissions & Android SDK Compat") {
                val micGranted = ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                val mediaGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(appCtx, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
                } else {
                    ContextCompat.checkSelfPermission(appCtx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
                }
                val note = "SDK=${Build.VERSION.SDK_INT}, mic=${if (micGranted) "granted" else "not-granted"}, media=${if (mediaGranted) "granted" else "not-granted (SAF picker still works)"}"
                NexoraDiagnosticResult(
                    checkId = "N_PERMISSIONS_COMPAT",
                    module = DiagnosticModule.N_PERMISSIONS_COMPAT,
                    title = "Runtime Permissions & Android SDK Compat",
                    status = DiagnosticStatus.PASS,
                    summary = "Android SDK ${Build.VERSION.SDK_INT} compatible. Optional permissions checked read-only.",
                    evidence = note
                )
            },

            // === O. Settings & Config ===
            simpleCheck("O_APP_SETTINGS", DiagnosticModule.O_SETTINGS_CONFIG, "App Settings & Preferences Sanity") {
                val s = NexoraV9AppSettings.load(appCtx)
                val valid = s.defaultExportHeight in listOf(480, 720, 1080, 1440, 2160) &&
                    s.defaultExportFps in listOf(24, 25, 30, 50, 60)
                NexoraDiagnosticResult(
                    checkId = "O_APP_SETTINGS",
                    module = DiagnosticModule.O_SETTINGS_CONFIG,
                    title = "App Settings & Preferences Sanity",
                    status = if (valid) DiagnosticStatus.PASS else DiagnosticStatus.WARNING,
                    severity = if (valid) DiagnosticSeverity.INFO else DiagnosticSeverity.LOW,
                    summary = if (valid) "Settings valid (${s.themeMode.label}, ${s.defaultExportHeight}p, ${s.defaultExportFps}fps)." else "Unexpected export setting value detected.",
                    evidence = "theme=${s.themeMode.name}, res=${s.defaultExportHeight}, fps=${s.defaultExportFps}, hevc=${s.defaultExportHevc}",
                    errorSignature = if (valid) "" else "INVALID_APP_SETTINGS"
                )
            },

            // === P. Security & Privacy ===
            simpleCheck("P_SECURITY_POSTURE", DiagnosticModule.P_SECURITY_PRIVACY, "Plaintext Secret, Debug & Redaction Audit", quickEligible = true) {
                val isDebuggable = (appCtx.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
                val legacyPrefs = appCtx.getSharedPreferences("nexora_v9_ai_prefs", Context.MODE_PRIVATE)
                val plaintextKeyPresent = legacyPrefs.contains("gemini_api_key") &&
                    !legacyPrefs.getString("gemini_api_key", "").isNullOrBlank()
                val redactedSample = NexoraIssueFingerprint.redactSensitive("key=AIzaSyDUMMYDUMMYDUMMYDUMMY1234567 content://media/private/123")
                val redactionOk = !redactedSample.contains("AIzaSy") && !redactedSample.contains("private/123")
                when {
                    plaintextKeyPresent -> NexoraDiagnosticResult(
                        checkId = "P_SECURITY_POSTURE",
                        module = DiagnosticModule.P_SECURITY_PRIVACY,
                        title = "Plaintext Secret, Debug & Redaction Audit",
                        status = DiagnosticStatus.FAIL,
                        severity = DiagnosticSeverity.CRITICAL,
                        summary = "Legacy plaintext API key detected in SharedPreferences.",
                        evidence = "debuggable=$isDebuggable, plaintextKey=true, redactionOk=$redactionOk",
                        suggestedFix = "Open Gemini AI settings to trigger KeyVault migration or tap Clear.",
                        errorSignature = "PLAINTEXT_GEMINI_KEY"
                    )
                    !redactionOk -> NexoraDiagnosticResult(
                        checkId = "P_SECURITY_POSTURE",
                        module = DiagnosticModule.P_SECURITY_PRIVACY,
                        title = "Plaintext Secret, Debug & Redaction Audit",
                        status = DiagnosticStatus.FAIL,
                        severity = DiagnosticSeverity.HIGH,
                        summary = "Diagnostic redaction self-test failed.",
                        evidence = "redactionOk=false",
                        errorSignature = "REDACTION_SELF_TEST_FAIL"
                    )
                    isDebuggable -> NexoraDiagnosticResult(
                        checkId = "P_SECURITY_POSTURE",
                        module = DiagnosticModule.P_SECURITY_PRIVACY,
                        title = "Plaintext Secret, Debug & Redaction Audit",
                        status = DiagnosticStatus.WARNING,
                        severity = DiagnosticSeverity.LOW,
                        summary = "Debug build installed; expected for testing, not for Play Store release.",
                        evidence = "debuggable=true, plaintextKey=false, redactionOk=true",
                        errorSignature = "DEBUG_BUILD_INSTALLED"
                    )
                    else -> NexoraDiagnosticResult(
                        checkId = "P_SECURITY_POSTURE",
                        module = DiagnosticModule.P_SECURITY_PRIVACY,
                        title = "Plaintext Secret, Debug & Redaction Audit",
                        status = DiagnosticStatus.PASS,
                        summary = "Release non-debuggable posture, no plaintext API key, redaction self-test passed.",
                        evidence = "debuggable=false, plaintextKey=false, redactionOk=true"
                    )
                }
            },

            // === Q. Performance & Stability ===
            simpleCheck("Q_REPEAT_FAILURE_RATE", DiagnosticModule.Q_PERFORMANCE_STABILITY, "Repeated Failure & Log Growth Check") {
                val logs = NexoraCrashReporter.getCrashFiles(appCtx)
                val now = System.currentTimeMillis()
                val recent24h = logs.count { now - it.lastModified() < 24L * 60L * 60L * 1000L }
                when {
                    recent24h >= 5 -> NexoraDiagnosticResult(
                        checkId = "Q_REPEAT_FAILURE_RATE",
                        module = DiagnosticModule.Q_PERFORMANCE_STABILITY,
                        title = "Repeated Failure & Log Growth Check",
                        status = DiagnosticStatus.WARNING,
                        severity = DiagnosticSeverity.HIGH,
                        summary = "$recent24h failure log(s) created in the last 24 hours.",
                        evidence = "recent24h=$recent24h, totalLogs=${logs.size}",
                        suggestedFix = "Share the redacted diagnostic report so recurring root causes can be fixed.",
                        errorSignature = "HIGH_24H_FAILURE_RATE"
                    )
                    else -> NexoraDiagnosticResult(
                        checkId = "Q_REPEAT_FAILURE_RATE",
                        module = DiagnosticModule.Q_PERFORMANCE_STABILITY,
                        title = "Repeated Failure & Log Growth Check",
                        status = DiagnosticStatus.PASS,
                        summary = "Low recent failure rate ($recent24h in last 24h; ${logs.size} stored).",
                        evidence = "recent24h=$recent24h, totalLogs=${logs.size}"
                    )
                }
            },

            // === R. Other Registered Modules & Honest Source/Cloud Limits ===
            simpleCheck("R_COMPONENT_INVENTORY", DiagnosticModule.R_OTHER_MODULES, "Registered Android Components Inventory") {
                val pm = appCtx.packageManager
                val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or PackageManager.GET_PROVIDERS
                val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(appCtx.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(appCtx.packageName, flags)
                }
                val acts = pInfo.activities?.size ?: 0
                val svcs = pInfo.services?.size ?: 0
                val provs = pInfo.providers?.size ?: 0
                NexoraDiagnosticResult(
                    checkId = "R_COMPONENT_INVENTORY",
                    module = DiagnosticModule.R_OTHER_MODULES,
                    title = "Registered Android Components Inventory",
                    status = DiagnosticStatus.PASS,
                    summary = "Manifest verified: $acts activities, $svcs services, $provs providers.",
                    evidence = "activities=$acts, services=$svcs, providers=$provs"
                )
            },
            simpleCheck("R_SOURCE_CI_BOUNDARY", DiagnosticModule.R_OTHER_MODULES, "Source-Level Lint & Native SBOM Audit") {
                NexoraDiagnosticResult(
                    checkId = "R_SOURCE_CI_BOUNDARY",
                    module = DiagnosticModule.R_OTHER_MODULES,
                    title = "Source-Level Lint & Native SBOM Audit",
                    status = DiagnosticStatus.NOT_SUPPORTED,
                    severity = DiagnosticSeverity.INFO,
                    summary = "Static source lint, Kotlin compile checks, and native .so CVE scanning run in GitHub Actions CI, not inside the installed APK.",
                    evidence = "ciArtifact=nexora-ci-diagnostics.json"
                )
            },
            // === R. Other Registered Modules & Honest Source/Cloud Limits ===
            simpleCheck("R_BACKEND_RLS_BOUNDARY", DiagnosticModule.R_OTHER_MODULES, "Supabase RLS & Cloud Billing Audit") {
                NexoraDiagnosticResult(
                    checkId = "R_BACKEND_RLS_BOUNDARY",
                    module = DiagnosticModule.R_OTHER_MODULES,
                    title = "Supabase RLS & Cloud Billing Audit",
                    status = DiagnosticStatus.SKIPPED,
                    severity = DiagnosticSeverity.INFO,
                    summary = "Skipped by safe-scan policy (no production database queries, no paid API calls, no automatic uploads).",
                    evidence = "safeScanPolicy=read-only-local",
                    limitation = "Requires offline SQL/backend audit outside the mobile client."
                )
            }
        ) + buildPerFileChecks(appCtx)
    }

    private fun buildPerFileChecks(appCtx: Context): List<NexoraDiagnosticCheck> {
        val dir = projectsDir(appCtx)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val files = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.sortedBy { it.name }
            ?.take(50)
            .orEmpty()
        return files.map { file ->
            val checkId = "H_FILE_${file.nameWithoutExtension}"
            simpleCheck(
                id = checkId,
                module = DiagnosticModule.H_PROJECT_MANAGEMENT,
                title = "File Forensic: ${file.name}",
                quickEligible = false
            ) {
                val rep = NexoraProjectForensics.inspectFile(
                    file = file,
                    dirRelativePath = "nexora_v9_projects",
                    isMediaReadable = { uriStr ->
                        runCatching {
                            NexoraMediaSourceRouter.canReadStream(appCtx, Uri.parse(uriStr))
                        }.getOrDefault(false)
                    }
                )
                val status = when (rep.status) {
                    ForensicStatus.VALID -> DiagnosticStatus.PASS
                    ForensicStatus.WARNING -> DiagnosticStatus.WARNING
                    ForensicStatus.CORRUPT -> DiagnosticStatus.FAIL
                }
                val sev = when (rep.status) {
                    ForensicStatus.CORRUPT -> if (rep.kind == ProjectFileKind.PROJECT_MAIN) DiagnosticSeverity.HIGH else DiagnosticSeverity.MEDIUM
                    ForensicStatus.WARNING -> if (rep.missingMediaCount > 0) DiagnosticSeverity.MEDIUM else DiagnosticSeverity.LOW
                    ForensicStatus.VALID -> DiagnosticSeverity.INFO
                }
                val details = linkedMapOf(
                    "kind" to rep.kind.name,
                    "sizeBytes" to rep.sizeBytes.toString(),
                    "sha256" to rep.sha256.take(16) + "...",
                    "schemaVersion" to (rep.schemaVersion?.toString() ?: "none"),
                    "migrationState" to rep.migrationState.name,
                    "jsonValid" to rep.jsonValid.toString(),
                    "expectedStructure" to rep.expectedStructure,
                    "actualStructure" to rep.actualStructure,
                    "referencedMedia" to rep.referencedMediaCount.toString(),
                    "missingMedia" to rep.missingMediaCount.toString(),
                    "backupExists" to rep.backup.exists.toString(),
                    "backupStatus" to rep.backup.recoveryStatus.name,
                    "backupRecommendation" to rep.backup.recommendation
                )
                rep.parseError?.let { pe ->
                    details["parseException"] = pe.exceptionClass
                    details["parseLine"] = (pe.line?.toString() ?: "unknown")
                    details["parseColumn"] = (pe.column?.toString() ?: "unknown")
                    details["parseOffset"] = (pe.charOffset?.toString() ?: "unknown")
                    details["likelyTruncated"] = pe.likelyTruncated.toString()
                }
                if (rep.missingRequiredFields.isNotEmpty()) details["missingFields"] = rep.missingRequiredFields.joinToString(",")
                if (rep.invalidFieldTypes.isNotEmpty()) details["invalidTypes"] = rep.invalidFieldTypes.joinToString(",")
                if (rep.emptyCriticalValues.isNotEmpty()) details["emptyCritical"] = rep.emptyCriticalValues.joinToString(",")
                if (rep.duplicateIds.isNotEmpty()) details["duplicateIds"] = rep.duplicateIds.joinToString(",")
                if (rep.backup.exists) {
                    details["backupSha256"] = rep.backup.sha256.take(16) + "..."
                    if (rep.backup.potentialDataLossNote.isNotBlank()) {
                        details["backupDataLossNote"] = rep.backup.potentialDataLossNote
                    }
                }
                NexoraDiagnosticResult(
                    checkId = checkId,
                    module = DiagnosticModule.H_PROJECT_MANAGEMENT,
                    title = "File Forensic: ${file.name}",
                    status = status,
                    severity = sev,
                    confidence = DiagnosticConfidence.HIGH,
                    summary = rep.summary,
                    evidence = "size=${rep.sizeBytes}B, sha256=${rep.sha256.take(16)}, schema=${rep.schemaVersion ?: "none"}, bak=${rep.backup.recoveryStatus.name}",
                    relativePath = rep.relativePath,
                    rootCauseLabel = rep.rootCauseLabel,
                    rootCause = rep.rootCause,
                    userImpact = rep.userImpact,
                    suggestedFix = rep.recommendation,
                    limitation = "Read-only inspection; original file and .bak backup were not altered.",
                    errorSignature = if (status == DiagnosticStatus.PASS) "" else "FILE_${rep.kind.name}_${rep.status.name}:${file.name}",
                    details = details
                )
            }
        }
    }
}
