package com.acf.standalone.v9.engine

/**
 * Pure-JVM Capability Registry declaring honest preview/export/network status
 * for NEXORA subsystems so UI and AI never claim unsupported features.
 */
enum class CapabilitySupport {
    FULL,
    PREVIEW_AND_EXPORT_BASIC,
    REQUIRES_BYOK_API,
    NOT_IMPLEMENTED
}

data class NexoraCapability(
    val id: String,
    val label: String,
    val previewSupported: Boolean,
    val exportSupported: Boolean,
    val requiresNetwork: Boolean,
    val status: CapabilitySupport,
    val notes: String = ""
)

object NexoraCapabilityRegistry {
    val ALL: List<NexoraCapability> = listOf(
        NexoraCapability("video_import", "Video Import & Playback", true, true, false, CapabilitySupport.FULL),
        NexoraCapability("image_clips", "Image Clips (JPG/JPEG/PNG/WEBP)", true, true, false, CapabilitySupport.FULL, "Routed via Image renderer & ImageAssetLoader"),
        NexoraCapability("multi_video_pip", "Multi-Video PIP Compositing", true, true, false, CapabilitySupport.FULL),
        NexoraCapability("image_overlays", "Multi-Image Timed Overlays", true, true, false, CapabilitySupport.FULL),
        NexoraCapability("freeze_frame", "Freeze Frame Clips", true, true, false, CapabilitySupport.FULL),
        NexoraCapability("reverse_clip", "FFmpeg Reverse Video Pass", false, true, false, CapabilitySupport.PREVIEW_AND_EXPORT_BASIC, "Applied during export via libacf_ffmpeg.so"),
        NexoraCapability("transitions_shared", "Shared Transitions (6 Core)", true, true, false, CapabilitySupport.PREVIEW_AND_EXPORT_BASIC, "150 catalog presets browsable & mappable to 6 core shared transitions; A/B overlap dissolve pending"),
        NexoraCapability("audio_srt", "Audio Tracks, Fade & SRT Captions", true, true, false, CapabilitySupport.FULL),
        NexoraCapability("silence_detection", "Local Silence Detection Engine", true, false, false, CapabilitySupport.PREVIEW_AND_EXPORT_BASIC, "Engine tested & wired to AUDIO_BEATS Silence button (timeline markers)"),
        NexoraCapability("cube_lut", ".cube LUT Loader", true, false, false, CapabilitySupport.PREVIEW_AND_EXPORT_BASIC, "Bounded parser + picker wired (ColorAdjust offsets); per-pixel 3D LUT shader export pending"),
        NexoraCapability("smart_bug_detector", "A–Z Smart Bug Detector & Forensics", true, false, false, CapabilitySupport.FULL),
        NexoraCapability("gemini_assistant", "Gemini BYOK Editing Assistant", true, false, true, CapabilitySupport.REQUIRES_BYOK_API, "Requires user approval before timeline edits"),
        NexoraCapability("optical_flow", "True AI Optical Flow", false, false, false, CapabilitySupport.NOT_IMPLEMENTED, "Not claimed; bitrate boost labeled honestly as Bitrate+"),
        NexoraCapability("ai_video_gen", "AI Video Generation", false, false, true, CapabilitySupport.NOT_IMPLEMENTED, "No production video-generation model integrated"),
        NexoraCapability("ai_object_tracking", "AI Object Motion Tracking", false, false, false, CapabilitySupport.NOT_IMPLEMENTED, "Not implemented in current build")
    )

    fun byId(id: String): NexoraCapability? = ALL.find { it.id == id }
}
