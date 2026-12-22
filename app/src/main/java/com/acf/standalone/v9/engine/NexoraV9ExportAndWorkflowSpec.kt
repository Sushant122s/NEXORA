package com.acf.standalone.v9.engine

enum class V9ExportResolution(val label: String, val width: Int, val height: Int) {
    P360("360p", 360, 640),
    P480("480p", 480, 854),
    P720("720p", 720, 1280),
    P1080("1080p", 1080, 1920),
    P2K("2K", 1440, 2560),
    P4K("4K", 2160, 3840)
}

enum class V9ExportContainer(val ext: String) { MP4("mp4"), MOV("mov") }
enum class V9VideoCodec { H264, H265_HEVC }
enum class V9SocialPreset(val label: String, val width: Int, val height: Int, val fps: Int) {
    YOUTUBE("YouTube 16:9", 1920, 1080, 30),
    YOUTUBE_SHORTS("YouTube Shorts", 1080, 1920, 30),
    INSTAGRAM_REELS("Instagram Reels", 1080, 1920, 30),
    INSTAGRAM_STORY("Instagram Story", 1080, 1920, 30),
    TIKTOK("TikTok", 1080, 1920, 30),
    FACEBOOK("Facebook", 1280, 720, 30)
}

data class V9ExportConfig(
    val resolution: V9ExportResolution = V9ExportResolution.P1080,
    val fps: Int = 30,
    val container: V9ExportContainer = V9ExportContainer.MP4,
    val codec: V9VideoCodec = V9VideoCodec.H264,
    val videoBitrateMbps: Int = 12,
    val audioBitrateKbps: Int = 192,
    val audioSampleRateHz: Int = 48000,
    val hardwareEncoding: Boolean = true,
    val constantFrameRate: Boolean = true,
    val fileNamePrefix: String = "NEXORA_EXPORT"
) {
    fun estimateFileSizeMb(durationMs: Long): Double {
        val sec = (durationMs / 1000.0).coerceAtLeast(0.0)
        val totalMbps = videoBitrateMbps + (audioBitrateKbps / 1000.0)
        return (totalMbps * sec) / 8.0
    }
}

enum class V9TemplateCategory {
    TRENDING, REELS, SHORTS, TIKTOK, YOUTUBE, BIRTHDAY, WEDDING, CINEMATIC, TRAVEL, BUSINESS, INTRO, OUTRO, SLIDESHOW, BEAT, CUSTOM
}

enum class V9CreativeToolMode {
    VIDEO_COLLAGE, PHOTO_SLIDESHOW, MONTAGE, MUSIC_VIDEO, LYRICS_VIDEO, REACTION_VIDEO,
    PODCAST, TALKING_HEAD, DOCUMENTARY, VLOG, GAMING, EDUCATIONAL, PROMOTIONAL, MEME, INTRO, OUTRO, THUMBNAIL
}

enum class V9CapabilityStatus { READY, ENGINE_SPEC_ONLY, REQUIRES_NATIVE_OR_MODEL, REQUIRES_CLOUD_API }

data class V9FeatureAvailability(
    val sectionId: String,
    val name: String,
    val status: V9CapabilityStatus,
    val note: String
)

object V9CapCutParityRegistry {
    val CLOUD_AND_AI_STATUS: List<V9FeatureAvailability> = listOf(
        V9FeatureAvailability("17", "AI Text to Speech", V9CapabilityStatus.REQUIRES_CLOUD_API, "Requires TTS API key or bundled voice engine"),
        V9FeatureAvailability("18", "AI Video Generator / Smart Cut", V9CapabilityStatus.REQUIRES_CLOUD_API, "Requires cloud AI video service"),
        V9FeatureAvailability("19", "AI Image Generator / Restore", V9CapabilityStatus.REQUIRES_CLOUD_API, "Requires cloud AI image service"),
        V9FeatureAvailability("20", "AI Human Cutout", V9CapabilityStatus.REQUIRES_NATIVE_OR_MODEL, "Requires segmentation ML model"),
        V9FeatureAvailability("21", "Motion / Face / Body Tracking", V9CapabilityStatus.REQUIRES_NATIVE_OR_MODEL, "Requires vision tracking SDK"),
        V9FeatureAvailability("22", "Face & Body Retouch", V9CapabilityStatus.REQUIRES_NATIVE_OR_MODEL, "Requires facial landmark SDK"),
        V9FeatureAvailability("26", "Optical Flow / AI Upscale / Stabilization", V9CapabilityStatus.REQUIRES_NATIVE_OR_MODEL, "Requires native GPU/ML pipeline"),
        V9FeatureAvailability("30", "Cloud Projects & Team Collaboration", V9CapabilityStatus.REQUIRES_CLOUD_API, "Requires backend storage & auth")
    )
}
