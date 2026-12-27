package com.acf.standalone.v9.engine

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

/**
 * Pure-JVM product differentiators & hub helpers for TASK-0015:
 * - Multi-format social/cinema presets
 * - Project Passport (portable metadata, health & SHA-256 fingerprint)
 * - Preview-Export Truth Evaluator backed by NexoraCapabilityRegistry
 * - Honest AI Lab capability classification
 * - Deterministic project search, sorting & filtering
 */

enum class NexoraFormatPreset(
    val id: String,
    val label: String,
    val ratioLabel: String,
    val subtitle: String,
    val defaultHeight: Int
) {
    VERTICAL_REEL("vertical_9_16", "Reels / Shorts", "9:16", "Vertical social video", 1080),
    SQUARE_FEED("square_1_1", "Square Post", "1:1", "Balanced social feed", 1080),
    LANDSCAPE_YT("landscape_16_9", "YouTube HD", "16:9", "Widescreen landscape", 1080),
    PORTRAIT_FEED("portrait_4_5", "Portrait Feed", "4:5", "Instagram portrait", 1080)
}

enum class TruthSeverity { OK, WARNING, BLOCKER }

data class TruthCheckItem(
    val id: String,
    val title: String,
    val severity: TruthSeverity,
    val detail: String
)

data class NexoraProjectPassport(
    val schemaVersion: Int = 1,
    val projectName: String,
    val appVersionName: String,
    val appVersionCode: Long,
    val savedAtMs: Long,
    val clipCount: Int,
    val audioClipCount: Int,
    val overlayCount: Int,
    val sizeBytes: Long,
    val aspectLabel: String,
    val missingMediaCount: Int,
    val hasReversedClip: Boolean,
    val hasPipWithTransitions: Boolean,
    val truthChecks: List<TruthCheckItem>
) {
    val hasBlockers: Boolean get() = truthChecks.any { it.severity == TruthSeverity.BLOCKER }
    val warningCount: Int get() = truthChecks.count { it.severity == TruthSeverity.WARNING }

    val statusLabel: String
        get() = when {
            hasBlockers -> "Action Needed ($missingMediaCount missing)"
            warningCount > 0 -> "Ready with Notes ($warningCount)"
            else -> "Export Ready"
        }

    fun fingerprintSha256(): String {
        val canonical = buildString {
            append(schemaVersion).append('|')
            append(projectName.trim()).append('|')
            append(appVersionCode).append('|')
            append(clipCount).append('|')
            append(audioClipCount).append('|')
            append(overlayCount).append('|')
            append(sizeBytes).append('|')
            append(aspectLabel).append('|')
            append(missingMediaCount).append('|')
            append(hasReversedClip).append('|')
            append(hasPipWithTransitions)
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(Locale.US, it) }
    }

    fun toJson(): JSONObject {
        val checks = JSONArray()
        truthChecks.forEach { c ->
            checks.put(
                JSONObject()
                    .put("id", c.id)
                    .put("title", c.title)
                    .put("severity", c.severity.name)
                    .put("detail", c.detail)
            )
        }
        return JSONObject()
            .put("schemaVersion", schemaVersion)
            .put("projectName", projectName)
            .put("appVersionName", appVersionName)
            .put("appVersionCode", appVersionCode)
            .put("savedAtMs", savedAtMs)
            .put("clipCount", clipCount)
            .put("audioClipCount", audioClipCount)
            .put("overlayCount", overlayCount)
            .put("sizeBytes", sizeBytes)
            .put("aspectLabel", aspectLabel)
            .put("missingMediaCount", missingMediaCount)
            .put("hasReversedClip", hasReversedClip)
            .put("hasPipWithTransitions", hasPipWithTransitions)
            .put("fingerprintSha256", fingerprintSha256())
            .put("truthChecks", checks)
    }

    fun toReadableSummary(): String = buildString {
        appendLine("NEXORA Project Passport (v$schemaVersion)")
        appendLine("Project: $projectName")
        appendLine("App: v$appVersionName ($appVersionCode)")
        appendLine("Aspect: $aspectLabel • Clips: $clipCount • Audio: $audioClipCount • Overlays: $overlayCount")
        appendLine("Draft Size: ${NexoraV9AppSettings.formatBytes(sizeBytes)}")
        appendLine("Status: $statusLabel")
        appendLine("Fingerprint: ${fingerprintSha256().take(16)}...")
        appendLine()
        appendLine("Preview–Export Truth Checks:")
        truthChecks.forEach { c ->
            val tag = when (c.severity) {
                TruthSeverity.OK -> "[OK]"
                TruthSeverity.WARNING -> "[WARN]"
                TruthSeverity.BLOCKER -> "[BLOCK]"
            }
            appendLine("$tag ${c.title}: ${c.detail}")
        }
    }.trim()

    companion object {
        fun build(
            projectName: String,
            appVersionName: String,
            appVersionCode: Long,
            savedAtMs: Long,
            clipCount: Int,
            audioClipCount: Int = 0,
            overlayCount: Int = 0,
            sizeBytes: Long = 0L,
            aspectLabel: String = "Original",
            missingMediaCount: Int = 0,
            hasReversedClip: Boolean = false,
            hasPipWithTransitions: Boolean = false
        ): NexoraProjectPassport {
            val checks = mutableListOf<TruthCheckItem>()
            if (clipCount <= 0) {
                checks += TruthCheckItem(
                    id = "clips_empty",
                    title = "Timeline Clips",
                    severity = TruthSeverity.BLOCKER,
                    detail = "No video or image clips found in this draft."
                )
            } else {
                checks += TruthCheckItem(
                    id = "clips_present",
                    title = "Timeline Clips",
                    severity = TruthSeverity.OK,
                    detail = "$clipCount clip(s) registered in project draft."
                )
            }
            if (missingMediaCount > 0) {
                checks += TruthCheckItem(
                    id = "missing_media",
                    title = "Media Accessibility",
                    severity = TruthSeverity.BLOCKER,
                    detail = "$missingMediaCount media reference(s) missing or inaccessible. Relink before exporting."
                )
            } else {
                checks += TruthCheckItem(
                    id = "media_accessible",
                    title = "Media Accessibility",
                    severity = TruthSeverity.OK,
                    detail = "No missing media references detected."
                )
            }
            if (hasReversedClip) {
                val cap = NexoraCapabilityRegistry.byId("reverse_clip")
                checks += TruthCheckItem(
                    id = "reverse_export_only",
                    title = "Reverse Clip Parity",
                    severity = TruthSeverity.WARNING,
                    detail = cap?.notes ?: "Reverse runs via FFmpeg during export only (not live preview)."
                )
            }
            if (hasPipWithTransitions) {
                checks += TruthCheckItem(
                    id = "pip_transition_fallback",
                    title = "PIP + A/B Transition",
                    severity = TruthSeverity.WARNING,
                    detail = "Active video PIP with transitions safely falls back to sequential shader transitions (<=2 hardware decoders)."
                )
            }
            val lutCap = NexoraCapabilityRegistry.byId("cube_lut")
            if (lutCap != null && lutCap.status == CapabilitySupport.FULL) {
                checks += TruthCheckItem(
                    id = "lut_ready",
                    title = "Color / .cube LUT Pipeline",
                    severity = TruthSeverity.OK,
                    detail = "GLES 2.0 3D LUT shader export available."
                )
            }
            return NexoraProjectPassport(
                projectName = projectName.ifBlank { "Untitled Project" },
                appVersionName = appVersionName,
                appVersionCode = appVersionCode,
                savedAtMs = savedAtMs,
                clipCount = clipCount.coerceAtLeast(0),
                audioClipCount = audioClipCount.coerceAtLeast(0),
                overlayCount = overlayCount.coerceAtLeast(0),
                sizeBytes = sizeBytes.coerceAtLeast(0L),
                aspectLabel = aspectLabel.ifBlank { "Original" },
                missingMediaCount = missingMediaCount.coerceAtLeast(0),
                hasReversedClip = hasReversedClip,
                hasPipWithTransitions = hasPipWithTransitions,
                truthChecks = checks
            )
        }
    }
}

enum class AiCapabilityBucket(val label: String) {
    AVAILABLE_OFFLINE("Ready Offline"),
    REQUIRES_BYOK("Requires BYOK Key"),
    PARTIAL("Partial / Export-Only"),
    NOT_IMPLEMENTED("Not Yet Supported")
}

data class AiLabEntry(
    val id: String,
    val title: String,
    val description: String,
    val bucket: AiCapabilityBucket,
    val actionToolId: String? // null when honestly unavailable
)

object NexoraAiLabCatalog {
    fun entries(): List<AiLabEntry> = listOf(
        AiLabEntry(
            id = "autocut",
            title = "AutoCut & Silence Detection",
            description = "Detects silent gaps locally on-device with undoable timeline markers.",
            bucket = AiCapabilityBucket.AVAILABLE_OFFLINE,
            actionToolId = "autocut"
        ),
        AiLabEntry(
            id = "auto_enhance",
            title = "Auto Enhance",
            description = "Opens editor with local color grading, LUT & adjustment controls.",
            bucket = AiCapabilityBucket.AVAILABLE_OFFLINE,
            actionToolId = "auto_enhance"
        ),
        AiLabEntry(
            id = "extract_audio",
            title = "Audio Extractor (.m4a)",
            description = "Extracts real audio track directly to Downloads offline.",
            bucket = AiCapabilityBucket.AVAILABLE_OFFLINE,
            actionToolId = "extract_audio"
        ),
        AiLabEntry(
            id = "cover_maker",
            title = "Cover Frame Maker",
            description = "Extracts crisp cover frame PNG locally without network access.",
            bucket = AiCapabilityBucket.AVAILABLE_OFFLINE,
            actionToolId = "cover_maker"
        ),
        AiLabEntry(
            id = "gemini_assistant",
            title = "Gemini Editing Copilot",
            description = "Approval-gated AI edit plans & suggestions using your encrypted Keystore key.",
            bucket = AiCapabilityBucket.REQUIRES_BYOK,
            actionToolId = "gemini_chat"
        ),
        AiLabEntry(
            id = "ai_script",
            title = "AI Script & Hook Chat",
            description = "Opens NEXORA AI Chat workspace (uses your optional provider key; no built-in billing).",
            bucket = AiCapabilityBucket.REQUIRES_BYOK,
            actionToolId = "ai_chat"
        ),
        AiLabEntry(
            id = "reverse_clip",
            title = "FFmpeg Reverse Pass",
            description = "Works during export via bundled libacf_ffmpeg.so (live reversed preview not yet supported).",
            bucket = AiCapabilityBucket.PARTIAL,
            actionToolId = "new_video"
        ),
        AiLabEntry(
            id = "whisper_captions",
            title = "Offline Whisper Auto-Captions",
            description = "Engine scaffolded; native libwhisper.so & ggml model are not bundled yet.",
            bucket = AiCapabilityBucket.NOT_IMPLEMENTED,
            actionToolId = null
        ),
        AiLabEntry(
            id = "optical_flow",
            title = "True AI Optical Flow",
            description = "Not implemented. Bitrate+ export is labeled honestly instead.",
            bucket = AiCapabilityBucket.NOT_IMPLEMENTED,
            actionToolId = null
        ),
        AiLabEntry(
            id = "ai_video_gen",
            title = "On-Device AI Video Generation",
            description = "No local video-generation model integrated in this build.",
            bucket = AiCapabilityBucket.NOT_IMPLEMENTED,
            actionToolId = null
        ),
        AiLabEntry(
            id = "ai_object_tracking",
            title = "AI Object Motion Tracking",
            description = "Not implemented in the current release.",
            bucket = AiCapabilityBucket.NOT_IMPLEMENTED,
            actionToolId = null
        )
    )
}

enum class ProjectSortMode(val label: String) {
    RECENT("Recent"),
    NAME_ASC("Name A–Z"),
    CLIPS_DESC("Most Clips"),
    SIZE_DESC("Largest")
}

enum class ProjectFilterMode(val label: String) {
    ALL("All"),
    SAVED_DRAFTS("Saved Drafts"),
    RECENT_MEDIA("Recent Media")
}

data class UnifiedProjectRecord(
    val key: String,
    val title: String,
    val savedAtMs: Long,
    val clipCount: Int,
    val sizeBytes: Long,
    val isSavedDraftFile: Boolean,
    val uriString: String? = null,
    val filePath: String? = null
)

object NexoraProjectSortFilter {
    fun apply(
        items: List<UnifiedProjectRecord>,
        query: String,
        filter: ProjectFilterMode,
        sort: ProjectSortMode
    ): List<UnifiedProjectRecord> {
        val q = query.trim().lowercase(Locale.US)
        val filtered = items.filter { item ->
            val matchesFilter = when (filter) {
                ProjectFilterMode.ALL -> true
                ProjectFilterMode.SAVED_DRAFTS -> item.isSavedDraftFile
                ProjectFilterMode.RECENT_MEDIA -> !item.isSavedDraftFile
            }
            val matchesQuery = q.isEmpty() ||
                item.title.lowercase(Locale.US).contains(q) ||
                (item.uriString?.lowercase(Locale.US)?.contains(q) == true)
            matchesFilter && matchesQuery
        }
        return when (sort) {
            ProjectSortMode.RECENT -> filtered.sortedByDescending { it.savedAtMs }
            ProjectSortMode.NAME_ASC -> filtered.sortedBy { it.title.lowercase(Locale.US) }
            ProjectSortMode.CLIPS_DESC -> filtered.sortedWith(
                compareByDescending<UnifiedProjectRecord> { it.clipCount }.thenByDescending { it.savedAtMs }
            )
            ProjectSortMode.SIZE_DESC -> filtered.sortedWith(
                compareByDescending<UnifiedProjectRecord> { it.sizeBytes }.thenByDescending { it.savedAtMs }
            )
        }
    }
}
