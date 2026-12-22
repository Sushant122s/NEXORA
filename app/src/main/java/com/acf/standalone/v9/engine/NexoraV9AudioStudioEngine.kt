package com.acf.standalone.v9.engine

enum class V9AudioChannelMode { STEREO, LEFT_ONLY, RIGHT_ONLY }

enum class V9VoiceEffectPreset(val label: String, val pitchMultiplier: Float, val rateMultiplier: Float) {
    NONE("Original", 1.0f, 1.0f),
    ROBOT("Robot", 0.9f, 1.0f),
    DEEP("Deep Voice", 0.72f, 0.96f),
    HIGH("High Voice", 1.35f, 1.0f),
    CHIPMUNK("Chipmunk", 1.65f, 1.15f),
    ECHO("Echo Voice", 1.0f, 1.0f),
    RADIO("Radio", 1.0f, 1.0f),
    TELEPHONE("Telephone", 1.0f, 1.0f),
    MEGAPHONE("Megaphone", 1.05f, 1.0f),
    REVERB("Reverb", 1.0f, 1.0f),
    DISTORTION("Distortion", 0.95f, 1.0f),
    CUSTOM("Custom", 1.0f, 1.0f)
}

data class V9AudioEqSpec(
    val bassDb: Float = 0f,    // -12f..12f
    val midDb: Float = 0f,     // -12f..12f
    val trebleDb: Float = 0f   // -12f..12f
)

data class V9AudioTrackConfig(
    val volume: Float = 1f,          // 0f..2f
    val muted: Boolean = false,
    val speed: Float = 1f,           // 0.25f..4f
    val pitch: Float = 1f,           // 0.5f..2f
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val looping: Boolean = false,
    val channelMode: V9AudioChannelMode = V9AudioChannelMode.STEREO,
    val pan: Float = 0f,             // -1f (L) .. 1f (R)
    val duckingEnabled: Boolean = false,
    val duckingReduction: Float = 0.45f,
    val normalizeLoudness: Boolean = false,
    val compressorEnabled: Boolean = false,
    val noiseGateEnabled: Boolean = false,
    val eq: V9AudioEqSpec = V9AudioEqSpec(),
    val reverbAmount: Float = 0f,
    val echoAmount: Float = 0f,
    val delayMs: Long = 0L,
    // 13.3 Enhancement flags
    val noiseRemovalStrength: Float = 0f,
    val voiceEnhancement: Boolean = false,
    val vocalIsolation: Boolean = false,
    val vocalRemoval: Boolean = false,
    val echoRemoval: Boolean = false,
    val windNoiseReduction: Boolean = false,
    val speechEnhancement: Boolean = false,
    // 13.4 Voice FX
    val voiceEffect: V9VoiceEffectPreset = V9VoiceEffectPreset.NONE
) {
    fun effectiveGains(): Pair<Float, Float> {
        if (muted) return 0f to 0f
        val base = volume.coerceIn(0f, 2f)
        val p = pan.coerceIn(-1f, 1f)
        return when (channelMode) {
            V9AudioChannelMode.LEFT_ONLY -> base to 0f
            V9AudioChannelMode.RIGHT_ONLY -> 0f to base
            V9AudioChannelMode.STEREO -> {
                val left = (base * (if (p > 0f) 1f - p else 1f)).coerceIn(0f, 2f)
                val right = (base * (if (p < 0f) 1f + p else 1f)).coerceIn(0f, 2f)
                left to right
            }
        }
    }

    fun pendingNativeProcessors(): List<String> = buildList {
        if (noiseRemovalStrength > 0f) add("background_noise_removal")
        if (voiceEnhancement) add("voice_enhancement")
        if (vocalIsolation) add("vocal_isolation")
        if (vocalRemoval) add("vocal_removal")
        if (echoRemoval) add("echo_removal")
        if (windNoiseReduction) add("wind_noise_reduction")
        if (speechEnhancement) add("speech_enhancement")
    }
}
