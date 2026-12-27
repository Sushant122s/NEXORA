package com.acf.standalone.v9.engine

/**
 * Pure-JVM two-lane (Track A / Track B) A/B cross-dissolve schedule & audio crossfade planner.
 * Guarantees exact timeline continuity, short-clip clamping, and alpha/audio energy balance
 * for simultaneous overlapping clip transitions.
 */
data class ABLaneClipPlacement(
    val clipId: String,
    val lane: Int,              // 0 = Track A (even), 1 = Track B (odd)
    val startMs: Long,
    val endMs: Long,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val inTransitionId: String,
    val outTransitionId: String
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1L)

    fun videoAlphaAt(timelineMs: Long): Float {
        if (timelineMs < startMs || timelineMs > endMs) return 0f
        var a = 1f
        if (fadeInMs > 0L && timelineMs < startMs + fadeInMs) {
            a = minOf(a, ((timelineMs - startMs).toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f))
        }
        if (fadeOutMs > 0L && timelineMs > endMs - fadeOutMs) {
            a = minOf(a, ((endMs - timelineMs).toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f))
        }
        return a.coerceIn(0f, 1f)
    }

    /** Equal-power cosine crossfade preserves perceived audio loudness across A/B overlap. */
    fun audioGainAt(timelineMs: Long): Float {
        if (timelineMs < startMs || timelineMs > endMs) return 0f
        var g = 1f
        if (fadeInMs > 0L && timelineMs < startMs + fadeInMs) {
            val p = ((timelineMs - startMs).toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
            g = minOf(g, kotlin.math.sin(p * (Math.PI.toFloat() / 2f)))
        }
        if (fadeOutMs > 0L && timelineMs > endMs - fadeOutMs) {
            val p = ((endMs - timelineMs).toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f)
            g = minOf(g, kotlin.math.sin(p * (Math.PI.toFloat() / 2f)))
        }
        return g.coerceIn(0f, 1f)
    }
}

data class ABTimelineSchedule(
    val placements: List<ABLaneClipPlacement>,
    val totalDurationMs: Long,
    val overlaps: List<ABOverlapWindow>
)

object NexoraABCrossDissolvePlanner {

    fun buildSchedule(
        clipIdsAndDurations: List<Pair<String, Long>>,
        outTransitionIds: Map<String, String>,
        outTransitionDurationsMs: Map<String, Long>
    ): ABTimelineSchedule {
        if (clipIdsAndDurations.isEmpty()) return ABTimelineSchedule(emptyList(), 0L, emptyList())
        val placements = mutableListOf<ABLaneClipPlacement>()
        val overlaps = mutableListOf<ABOverlapWindow>()
        var cursorMs = 0L

        for (i in clipIdsAndDurations.indices) {
            val (id, rawDur) = clipIdsAndDurations[i]
            val dur = rawDur.coerceAtLeast(200L)
            val prev = if (i > 0) clipIdsAndDurations[i - 1] else null
            val prevTrId = prev?.let { outTransitionIds[it.first].orEmpty() }.orEmpty()
            val prevTrReq = prev?.let { outTransitionDurationsMs[it.first] ?: 500L } ?: 0L

            val overlapDur = if (prev != null && prevTrId.isNotBlank() && prevTrId != "none" &&
                NexoraProCatalogEngineBridge.resolveTransition(prevTrId) != null
            ) {
                val maxSafe = minOf(prev.second.coerceAtLeast(200L) / 2L, dur / 2L).coerceAtLeast(100L)
                prevTrReq.coerceIn(100L, maxSafe)
            } else 0L

            val startMs = (cursorMs - overlapDur).coerceAtLeast(0L)
            val endMs = startMs + dur
            if (prev != null && overlapDur > 0L) {
                overlaps.add(
                    ABOverlapWindow(
                        outgoingClipId = prev.first,
                        incomingClipId = id,
                        transitionId = prevTrId,
                        boundaryMs = startMs + overlapDur / 2L,
                        overlapStartMs = startMs,
                        overlapEndMs = startMs + overlapDur,
                        durationMs = overlapDur
                    )
                )
                val lastIdx = placements.lastIndex
                placements[lastIdx] = placements[lastIdx].copy(fadeOutMs = overlapDur)
            }

            val myOutTrId = outTransitionIds[id].orEmpty().takeIf { it != "none" }.orEmpty()
            placements.add(
                ABLaneClipPlacement(
                    clipId = id,
                    lane = i % 2,
                    startMs = startMs,
                    endMs = endMs,
                    fadeInMs = overlapDur,
                    fadeOutMs = 0L,
                    inTransitionId = if (overlapDur > 0L) prevTrId else "",
                    outTransitionId = myOutTrId
                )
            )
            cursorMs = endMs
        }
        return ABTimelineSchedule(
            placements = placements,
            totalDurationMs = placements.maxOfOrNull { it.endMs } ?: 0L,
            overlaps = overlaps
        )
    }
}
