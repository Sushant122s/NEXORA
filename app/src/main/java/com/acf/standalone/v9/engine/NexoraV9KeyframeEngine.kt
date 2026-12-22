package com.acf.standalone.v9.engine

/**
 * NEXORA V10 — Keyframe (◆) Bezier Easing & Undo/Redo Engine
 * Supports Cubic Bezier curves across Position, Scale, Rotation, Opacity & Volume.
 */
enum class V9EasingType(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In-Out"),
    BEZIER_SMOOTH("Smooth Bezier"),
    BOUNCE_OUT("Bounce Out")
}

data class V9Keyframe(
    val timeMs: Long,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDeg: Float = 0f,
    val alpha: Float = 1f,
    val volume: Float = 1f,
    val easing: V9EasingType = V9EasingType.EASE_IN_OUT
)

class NexoraV9KeyframeTrack {
    private val frames = mutableListOf<V9Keyframe>()

    fun addOrUpdate(kf: V9Keyframe) {
        val idx = frames.indexOfFirst { kotlin.math.abs(it.timeMs - kf.timeMs) <= 80L }
        if (idx >= 0) {
            frames[idx] = kf
        } else {
            frames.add(kf)
            frames.sortBy { it.timeMs }
        }
    }

    fun removeAt(timeMs: Long, toleranceMs: Long = 120L): Boolean {
        return frames.removeAll { kotlin.math.abs(it.timeMs - timeMs) <= toleranceMs }
    }

    fun getAll(): List<V9Keyframe> = frames.toList()

    fun hasKeyframeNear(timeMs: Long, toleranceMs: Long = 120L): Boolean {
        return frames.any { kotlin.math.abs(it.timeMs - timeMs) <= toleranceMs }
    }

    fun evaluateAt(timeMs: Long): V9Keyframe {
        if (frames.isEmpty()) return V9Keyframe(timeMs)
        if (frames.size == 1) return frames.first()
        if (timeMs <= frames.first().timeMs) return frames.first()
        if (timeMs >= frames.last().timeMs) return frames.last()

        val nextIdx = frames.indexOfFirst { it.timeMs >= timeMs }.coerceAtLeast(1)
        val a = frames[nextIdx - 1]
        val b = frames[nextIdx]
        val span = (b.timeMs - a.timeMs).coerceAtLeast(1L).toFloat()
        val rawT = ((timeMs - a.timeMs) / span).coerceIn(0f, 1f)
        val t = applyEasing(rawT, a.easing)

        return V9Keyframe(
            timeMs = timeMs,
            scale = lerp(a.scale, b.scale, t),
            offsetX = lerp(a.offsetX, b.offsetX, t),
            offsetY = lerp(a.offsetY, b.offsetY, t),
            rotationDeg = lerp(a.rotationDeg, b.rotationDeg, t),
            alpha = lerp(a.alpha, b.alpha, t),
            volume = lerp(a.volume, b.volume, t),
            easing = a.easing
        )
    }

    fun clear() = frames.clear()

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    companion object {
        fun applyEasing(t: Float, easing: V9EasingType): Float {
            val x = t.coerceIn(0f, 1f)
            return when (easing) {
                V9EasingType.LINEAR -> x
                V9EasingType.EASE_IN -> cubicBezier(x, 0.42f, 0f, 1f, 1f)
                V9EasingType.EASE_OUT -> cubicBezier(x, 0f, 0f, 0.58f, 1f)
                V9EasingType.EASE_IN_OUT -> cubicBezier(x, 0.42f, 0f, 0.58f, 1f)
                V9EasingType.BEZIER_SMOOTH -> cubicBezier(x, 0.25f, 0.1f, 0.25f, 1f)
                V9EasingType.BOUNCE_OUT -> bounceOut(x)
            }
        }

        private fun cubicBezier(x: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
            var u = x
            repeat(6) {
                val inv = 1f - u
                val bx = 3f * inv * inv * u * x1 + 3f * inv * u * u * x2 + u * u * u
                val dbx = 3f * inv * inv * x1 + 6f * inv * u * (x2 - x1) + 3f * u * u * (1f - x2)
                if (kotlin.math.abs(dbx) < 1e-5f) return@repeat
                u = (u - (bx - x) / dbx).coerceIn(0f, 1f)
            }
            val inv = 1f - u
            return (3f * inv * inv * u * y1 + 3f * inv * u * u * y2 + u * u * u).coerceIn(0f, 1f)
        }

        private fun bounceOut(x: Float): Float {
            val n1 = 7.5625f
            val d1 = 2.75f
            var t = x
            return when {
                t < 1f / d1 -> n1 * t * t
                t < 2f / d1 -> {
                    t -= 1.5f / d1
                    n1 * t * t + 0.75f
                }
                t < 2.5f / d1 -> {
                    t -= 2.25f / d1
                    n1 * t * t + 0.9375f
                }
                else -> {
                    t -= 2.625f / d1
                    n1 * t * t + 0.984375f
                }
            }.coerceIn(0f, 1f)
        }
    }
}

/**
 * Generic Undo / Redo history stack for V9 Studio state snapshots.
 */
class V9UndoRedoStack<T>(private val maxHistory: Int = 50) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun push(snapshot: T) {
        undoStack.addLast(snapshot)
        if (undoStack.size > maxHistory) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(current: T): T? {
        if (undoStack.isEmpty()) return null
        redoStack.addLast(current)
        return undoStack.removeLast()
    }

    fun redo(current: T): T? {
        if (redoStack.isEmpty()) return null
        undoStack.addLast(current)
        return redoStack.removeLast()
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
