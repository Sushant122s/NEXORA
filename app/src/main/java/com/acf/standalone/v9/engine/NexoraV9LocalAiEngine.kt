package com.acf.standalone.v9.engine

/**
 * 100% free, on-device local processing helpers (no paid API required).
 * Plugs directly into NexoraAudioEqState, waveform peaks, and studio controls.
 */
object NexoraV9LocalAiEngine {

    /** Reduces background hiss/hum using local noise gate + gentle high/low cleanup. */
    fun reduceNoiseEq(current: NexoraAudioEqState): NexoraAudioEqState = current.copy(
        bassDb = -2.0f,
        midDb = 1.0f,
        trebleDb = -2.5f,
        noiseGate = maxOf(current.noiseGate, 0.35f),
        presetId = "local_denoise"
    )

    /** Boosts vocal clarity and cuts low-end rumble. */
    fun enhanceVoiceEq(current: NexoraAudioEqState): NexoraAudioEqState = current.copy(
        bassDb = -1.5f,
        midDb = 4.5f,
        trebleDb = 2.0f,
        noiseGate = maxOf(current.noiseGate, 0.25f),
        presetId = "local_voice_boost"
    )

    /** Isolates speech range (mids) while attenuating bass & air. */
    fun isolateVoiceEq(current: NexoraAudioEqState): NexoraAudioEqState = current.copy(
        bassDb = -6.0f,
        midDb = 6.0f,
        trebleDb = -5.0f,
        noiseGate = maxOf(current.noiseGate, 0.45f),
        presetId = "local_isolate_voice"
    )

    data class SilenceRange(val startMs: Long, val endMs: Long) {
        val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
    }

    /**
     * Detects quiet/silent ranges (including trailing silence!) from normalized waveform peaks (0f..1f).
     */
    fun detectSilenceRanges(
        peaks: List<Float>,
        durationMs: Long,
        silenceThreshold: Float = 0.08f,
        minSilenceMs: Long = 600L
    ): List<SilenceRange> {
        if (peaks.isEmpty() || durationMs <= 0L || durationMs < minSilenceMs) return emptyList()
        val thr = silenceThreshold.coerceIn(0f, 1f)
        val stepMs = durationMs.toFloat() / peaks.size
        val ranges = mutableListOf<SilenceRange>()
        var silentStart = -1
        for (i in peaks.indices) {
            if (peaks[i] <= thr) {
                if (silentStart == -1) silentStart = i
            } else if (silentStart != -1) {
                val startMs = (silentStart * stepMs).toLong()
                val endMs = (i * stepMs).toLong()
                if (endMs - startMs >= minSilenceMs) {
                    ranges.add(SilenceRange(startMs, endMs))
                }
                silentStart = -1
            }
        }
        // Flush trailing silence extending to end of clip
        if (silentStart != -1) {
            val startMs = (silentStart * stepMs).toLong()
            if (durationMs - startMs >= minSilenceMs) {
                ranges.add(SilenceRange(startMs, durationMs))
            }
        }
        return ranges
    }

    /**
     * Detects quiet/silent cut points from normalized waveform peaks (0f..1f).
     * Returns timestamps in milliseconds suitable for auto-cut splitting.
     */
    fun detectSilenceCutPoints(
        peaks: List<Float>,
        durationMs: Long,
        silenceThreshold: Float = 0.08f,
        minSilenceMs: Long = 600L
    ): List<Long> = detectSilenceRanges(peaks, durationMs, silenceThreshold, minSilenceMs)
        .flatMap { listOf(it.startMs, it.endMs) }
        .distinct()
        .sorted()

    data class LocalVideoPreset(
        val id: String,
        val label: String,
        val brightness: Float,
        val contrast: Float,
        val saturation: Float,
        val sharpen: Float
    )

    val QUALITY_HD = LocalVideoPreset("quality_hd", "HD Quality", 0.03f, 1.15f, 1.08f, 0.35f)
    val RELIGHT = LocalVideoPreset("relight", "Relight", 0.12f, 1.06f, 1.05f, 0.10f)
    val RETOUCH = LocalVideoPreset("retouch", "Retouch", 0.06f, 1.02f, 1.04f, -0.10f)
}
