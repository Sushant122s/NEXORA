package com.acf.standalone.v9.ui

import kotlin.math.roundToLong

/**
 * Pure-JVM frame-accurate timebase utilities for timeline navigation and frame counters.
 */
object NexoraFrameTimebase {
    fun frameDurationMs(fps: Int): Double = 1000.0 / fps.coerceIn(1, 120)

    fun stepFrameMs(
        currentMs: Long,
        fps: Int,
        deltaFrames: Int,
        totalDurationMs: Long
    ): Long {
        val safeTotal = totalDurationMs.coerceAtLeast(0L)
        val deltaMs = (frameDurationMs(fps) * deltaFrames).roundToLong()
        return (currentMs + deltaMs).coerceIn(0L, safeTotal)
    }

    fun formatFrameCounter(ms: Long, fps: Int): String {
        val safeFps = fps.coerceIn(1, 120)
        val safeMs = ms.coerceAtLeast(0L)
        val totalFrames = ((safeMs / 1000.0) * safeFps).roundToLong()
        val secs = totalFrames / safeFps
        val frameInSec = totalFrames % safeFps
        val mins = secs / 60
        val remSecs = secs % 60
        return String.format(java.util.Locale.US, "%02d:%02d:%02df", mins, remSecs, frameInSec)
    }
}
