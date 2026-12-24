package com.acf.standalone.v9.ui

object NexoraOfflineAutoCut {

    /**
     * Computes valid timeline split timestamps (ms, relative to clip start) from waveform peaks.
     * Enforces minimum segment length so AutoCut never creates unusable micro-clips.
     */
    fun computeSplitPointsMs(
        waveform: List<Float>,
        clipDurationMs: Long,
        threshold: Float = 0.68f,
        minSegmentMs: Long = 1000L,
        maxSplits: Int = 12
    ): List<Long> {
        if (waveform.size < 4 || clipDurationMs < minSegmentMs * 2L) return emptyList()
        val rawBeats = NexoraAudioTrackEngine.detectBeatsMs(waveform, clipDurationMs, threshold)
        if (rawBeats.isEmpty()) return emptyList()

        val accepted = mutableListOf<Long>()
        var lastCut = 0L
        for (beat in rawBeats.sorted()) {
            if (beat - lastCut >= minSegmentMs && clipDurationMs - beat >= minSegmentMs) {
                accepted.add(beat)
                lastCut = beat
                if (accepted.size >= maxSplits) break
            }
        }
        return accepted
    }

    /**
     * Splits a single EditorClip into multiple sequential clips at the given local timeline offsets.
     */
    fun splitClipAtPoints(clip: EditorClip, localPointsMs: List<Long>): List<EditorClip> {
        if (clip.isFreezeFrame || localPointsMs.isEmpty()) return listOf(clip)
        val sortedSrcCuts = localPointsMs
            .map { (clip.trimStartMs + (it * clip.speed).toLong()).coerceIn(clip.trimStartMs, clip.trimEndMs) }
            .filter { it - clip.trimStartMs >= 300L && clip.trimEndMs - it >= 300L }
            .distinct()
            .sorted()

        if (sortedSrcCuts.isEmpty()) return listOf(clip)

        val result = mutableListOf<EditorClip>()
        var start = clip.trimStartMs
        sortedSrcCuts.forEachIndexed { idx, cut ->
            result.add(
                clip.copy(
                    id = if (idx == 0) clip.id else java.util.UUID.randomUUID().toString(),
                    trimStartMs = start,
                    trimEndMs = cut,
                    keyframes = if (idx == 0) clip.keyframes else emptyList()
                )
            )
            start = cut
        }
        result.add(
            clip.copy(
                id = java.util.UUID.randomUUID().toString(),
                trimStartMs = start,
                trimEndMs = clip.trimEndMs,
                keyframes = emptyList()
            )
        )
        return result
    }
}
