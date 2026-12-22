package com.acf.standalone.v9.engine

import java.util.UUID

enum class V9KfProperty {
    POSITION_X, POSITION_Y, SCALE_X, SCALE_Y, ROTATION,
    OPACITY, VOLUME, COLOR_EXPOSURE, EFFECT_INTENSITY, BLUR, MASK_SIZE, CROP_ZOOM
}

enum class V9KfEasing {
    LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT, BEZIER
}

data class V9KfPoint(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val value: Float,
    val easing: V9KfEasing = V9KfEasing.LINEAR,
    val bezierP1x: Float = 0.42f,
    val bezierP1y: Float = 0f,
    val bezierP2x: Float = 0.58f,
    val bezierP2y: Float = 1f
)

class NexoraV9KeyframeGraphEngine {
    private val tracks = mutableMapOf<V9KfProperty, MutableList<V9KfPoint>>()

    fun addOrUpdate(property: V9KfProperty, timeMs: Long, value: Float, easing: V9KfEasing = V9KfEasing.LINEAR): V9KfPoint {
        val list = tracks.getOrPut(property) { mutableListOf() }
        val existingIdx = list.indexOfFirst { it.timeMs == timeMs }
        val point = V9KfPoint(
            id = if (existingIdx >= 0) list[existingIdx].id else UUID.randomUUID().toString(),
            timeMs = timeMs.coerceAtLeast(0L),
            value = value,
            easing = easing
        )
        if (existingIdx >= 0) list[existingIdx] = point else list.add(point)
        list.sortBy { it.timeMs }
        return point
    }

    fun delete(property: V9KfProperty, id: String): Boolean =
        tracks[property]?.removeAll { it.id == id } ?: false

    fun move(property: V9KfProperty, id: String, newTimeMs: Long, newValue: Float? = null): Boolean {
        val list = tracks[property] ?: return false
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val old = list[idx]
        list[idx] = old.copy(timeMs = newTimeMs.coerceAtLeast(0L), value = newValue ?: old.value)
        list.sortBy { it.timeMs }
        return true
    }

    fun duplicate(property: V9KfProperty, id: String, offsetMs: Long = 250L): V9KfPoint? {
        val list = tracks[property] ?: return null
        val old = list.firstOrNull { it.id == id } ?: return null
        return addOrUpdate(property, old.timeMs + offsetMs, old.value, old.easing)
    }

    fun getKeyframes(property: V9KfProperty): List<V9KfPoint> =
        tracks[property]?.sortedBy { it.timeMs } ?: emptyList()

    fun previousKeyframe(property: V9KfProperty, fromMs: Long): V9KfPoint? =
        getKeyframes(property).lastOrNull { it.timeMs < fromMs }

    fun nextKeyframe(property: V9KfProperty, fromMs: Long): V9KfPoint? =
        getKeyframes(property).firstOrNull { it.timeMs > fromMs }

    fun evaluate(property: V9KfProperty, timeMs: Long, defaultValue: Float): Float {
        val list = getKeyframes(property)
        if (list.isEmpty()) return defaultValue
        if (timeMs <= list.first().timeMs) return list.first().value
        if (timeMs >= list.last().timeMs) return list.last().value
        for (i in 0 until list.lastIndex) {
            val a = list[i]
            val b = list[i + 1]
            if (timeMs in a.timeMs..b.timeMs) {
                val span = (b.timeMs - a.timeMs).coerceAtLeast(1L).toFloat()
                val rawT = ((timeMs - a.timeMs) / span).coerceIn(0f, 1f)
                val t = applyEasing(rawT, b)
                return a.value + (b.value - a.value) * t
            }
        }
        return defaultValue
    }

    fun sampleGraph(property: V9KfProperty, durationMs: Long, samples: Int = 24, defaultValue: Float = 0f): List<Pair<Long, Float>> {
        val safeDur = durationMs.coerceAtLeast(1L)
        val count = samples.coerceAtLeast(2)
        return (0 until count).map { i ->
            val tMs = (safeDur * i) / (count - 1)
            tMs to evaluate(property, tMs, defaultValue)
        }
    }

    private fun applyEasing(t: Float, target: V9KfPoint): Float = when (target.easing) {
        V9KfEasing.LINEAR -> t
        V9KfEasing.EASE_IN -> t * t
        V9KfEasing.EASE_OUT -> 1f - (1f - t) * (1f - t)
        V9KfEasing.EASE_IN_OUT -> t * t * (3f - 2f * t)
        V9KfEasing.BEZIER -> {
            val u = 1f - t
            (3f * u * u * t * target.bezierP1y + 3f * u * t * t * target.bezierP2y + t * t * t)
                .coerceIn(-0.5f, 1.5f)
        }
    }
}
