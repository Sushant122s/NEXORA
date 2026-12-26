package com.acf.standalone.v9.engine

import kotlin.math.PI
import kotlin.math.sin

/**
 * Shared pure-JVM transition evaluation math for both preview and Media3 export.
 * Guarantees consistent motion, scale, shake, and fade behavior across pipelines.
 */
data class V9TransitionFrame(
    val scale: Float = 1f,
    val txNorm: Float = 0f,
    val tyNorm: Float = 0f,
    val rotDeg: Float = 0f,
    val blackAlpha: Float = 0f,
    val whiteAlpha: Float = 0f
)

object NexoraTransitionMath {

    fun calculateTransitionProgress(
        localTimeMs: Long,
        clipDurationMs: Long,
        transitionDurationMs: Long
    ): Float {
        if (clipDurationMs <= 0L || transitionDurationMs <= 0L) return 0f
        val safeDur = transitionDurationMs.coerceAtMost(clipDurationMs / 2L).coerceAtLeast(1L)
        val startMs = (clipDurationMs - safeDur).coerceAtLeast(0L)
        if (localTimeMs < startMs) return 0f
        return ((localTimeMs - startMs).toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Evaluates an outgoing transition at normalized [progress] in [0f, 1f].
     * Accepts enum names (e.g. "BLACK_FADE", "WHITE_FLASH", "ZOOM_IN", "SLIDE_LEFT", "SHAKE", "GLITCH").
     */
    fun evaluateOutTransition(type: String, progress: Float): V9TransitionFrame {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0f) return V9TransitionFrame()
        return when (type.trim().uppercase()) {
            "BLACK_FADE" -> V9TransitionFrame(blackAlpha = p)
            "WHITE_FLASH" -> V9TransitionFrame(whiteAlpha = sin(p * PI).toFloat().coerceIn(0f, 1f))
            "ZOOM_IN" -> V9TransitionFrame(scale = 1f + p * 0.55f, blackAlpha = (p * 0.28f).coerceIn(0f, 1f))
            "SLIDE_LEFT" -> V9TransitionFrame(txNorm = -p * 1.15f)
            "SHAKE" -> {
                val wave = sin(p * PI * 6.0).toFloat()
                V9TransitionFrame(
                    txNorm = wave * 0.08f * (1f - p * 0.3f),
                    tyNorm = sin(p * PI * 9.0).toFloat() * 0.04f,
                    rotDeg = wave * 3.5f,
                    scale = 1f + 0.06f * sin(p * PI).toFloat()
                )
            }
            "GLITCH" -> {
                val jitter = sin(p * PI * 12.0).toFloat()
                V9TransitionFrame(
                    txNorm = jitter * 0.11f,
                    scale = 1f + (p * 0.18f),
                    whiteAlpha = (if (p in 0.4f..0.65f) 0.35f else 0f)
                )
            }
            else -> V9TransitionFrame()
        }
    }
}
