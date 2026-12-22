package com.acf.standalone.v9.engine

/**
 * NEXORA V9 — Pillar 2: Audio Pro Suite
 * Handles Beat Markers, Fade In/Out volume envelopes, and Waveform peak bins.
 */
data class V9AudioConfig(
    val baseVolume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val isMuted: Boolean = false
)

class NexoraV9AudioEngine {
    private val beatMarkersMs = mutableListOf<Long>()

    fun getBeatMarkers(): List<Long> = beatMarkersMs.toList()

    fun addBeat(timeMs: Long) {
        val t = timeMs.coerceAtLeast(0L)
        if (beatMarkersMs.none { kotlin.math.abs(it - t) <= 120L }) {
            beatMarkersMs.add(t)
            beatMarkersMs.sort()
        }
    }

    fun removeBeatNear(timeMs: Long, toleranceMs: Long = 150L): Boolean {
        return beatMarkersMs.removeAll { kotlin.math.abs(it - timeMs) <= toleranceMs }
    }

    fun autoGenerateBeats(durationMs: Long, bpm: Float = 120f) {
        beatMarkersMs.clear()
        val safeBpm = bpm.coerceIn(40f, 220f)
        val intervalMs = (60_000f / safeBpm).toLong().coerceAtLeast(250L)
        var t = 0L
        while (t < durationMs) {
            beatMarkersMs.add(t)
            t += intervalMs
        }
    }

    fun clearBeats() = beatMarkersMs.clear()

    /**
     * Evaluates effective audio volume at playheadMs with smooth Fade In / Fade Out.
     */
    fun evaluateVolumeAt(playheadMs: Long, durationMs: Long, cfg: V9AudioConfig): Float {
        if (cfg.isMuted) return 0f
        var factor = 1f
        if (cfg.fadeInMs > 0L && playheadMs < cfg.fadeInMs) {
            factor *= (playheadMs.toFloat() / cfg.fadeInMs.toFloat()).coerceIn(0f, 1f)
        }
        if (cfg.fadeOutMs > 0L && durationMs > cfg.fadeOutMs && playheadMs > durationMs - cfg.fadeOutMs) {
            val rem = (durationMs - playheadMs).coerceAtLeast(0L)
            factor *= (rem.toFloat() / cfg.fadeOutMs.toFloat()).coerceIn(0f, 1f)
        }
        return (cfg.baseVolume * factor).coerceIn(0f, 1f)
    }

    /**
     * Generates normalized waveform bar heights (0.1f..1.0f) for timeline rendering.
     */
    fun buildPlaceholderWaveform(barCount: Int = 48): List<Float> {
        val count = barCount.coerceIn(8, 256)
        return List(count) { i ->
            val v = kotlin.math.abs(kotlin.math.sin(i * 0.45) * 0.65 + kotlin.math.cos(i * 0.92) * 0.35)
            v.toFloat().coerceIn(0.15f, 1f)
        }
    }
}
