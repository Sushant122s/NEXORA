package com.acf.standalone.v9.ui

import com.acf.standalone.v9.engine.NexoraV9LocalAiEngine

data class SilenceAnalysisSummary(
    val silentRanges: List<NexoraV9LocalAiEngine.SilenceRange>,
    val keptRanges: List<NexoraV9LocalAiEngine.SilenceRange>,
    val totalSilentMs: Long,
    val totalDurationMs: Long
) {
    fun formatSummary(): String =
        if (silentRanges.isEmpty()) "No long silence found"
        else "${silentRanges.size} silent gap(s) • ${String.format(java.util.Locale.US, "%.1f", totalSilentMs / 1000f)}s silence"
}

/**
 * Pure-JVM bridge turning [NexoraV9LocalAiEngine.detectSilenceRanges]
 * into actionable kept-segment ranges and concise editor feedback.
 */
object NexoraAudioSilenceHelper {

    fun analyzeWaveform(
        peaks: List<Float>,
        durationMs: Long,
        silenceThreshold: Float = 0.08f,
        minSilenceMs: Long = 600L
    ): SilenceAnalysisSummary {
        if (peaks.isEmpty() || durationMs <= 0L) {
            return SilenceAnalysisSummary(emptyList(), emptyList(), 0L, durationMs.coerceAtLeast(0L))
        }
        val silent = NexoraV9LocalAiEngine.detectSilenceRanges(peaks, durationMs, silenceThreshold, minSilenceMs)
        val kept = mutableListOf<NexoraV9LocalAiEngine.SilenceRange>()
        var cursor = 0L
        for (gap in silent) {
            if (gap.startMs > cursor) {
                kept.add(NexoraV9LocalAiEngine.SilenceRange(cursor, gap.startMs))
            }
            cursor = maxOf(cursor, gap.endMs)
        }
        if (cursor < durationMs) {
            kept.add(NexoraV9LocalAiEngine.SilenceRange(cursor, durationMs))
        }
        val totalSilent = silent.sumOf { it.durationMs }
        return SilenceAnalysisSummary(
            silentRanges = silent,
            keptRanges = kept,
            totalSilentMs = totalSilent,
            totalDurationMs = durationMs
        )
    }
}
