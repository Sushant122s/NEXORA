package com.acf.standalone.v9.engine

enum class V9AdvSpeedCurvePreset(val label: String) {
    CUSTOM("Custom"),
    MONTAGE("Montage"),
    HERO("Hero"),
    BULLET("Bullet"),
    JUMP_CUT("Jump Cut"),
    FLASH_IN("Flash In"),
    FLASH_OUT("Flash Out"),
    SPEED_UP("Speed Up"),
    SLOW_DOWN("Slow Down")
}

enum class V9SlowMoMode { NONE, FRAME_BLENDING, OPTICAL_FLOW }

data class V9SpeedPoint(
    val normalizedTime: Float, // 0f..1f
    val speed: Float           // 0.1f..10f
)

data class V9SpeedConfig(
    val normalSpeed: Float = 1f,
    val useCurve: Boolean = false,
    val curvePreset: V9AdvSpeedCurvePreset = V9AdvSpeedCurvePreset.CUSTOM,
    val curvePoints: List<V9SpeedPoint> = listOf(V9SpeedPoint(0f, 1f), V9SpeedPoint(1f, 1f)),
    val slowMoMode: V9SlowMoMode = V9SlowMoMode.NONE,
    val reverseSpeed: Boolean = false,
    val smoothTransition: Boolean = true
) {
    companion object {
        val NORMAL_PRESETS = listOf(0.1f, 0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 4f, 8f)

        fun presetPoints(preset: V9AdvSpeedCurvePreset): List<V9SpeedPoint> = when (preset) {
            V9AdvSpeedCurvePreset.MONTAGE -> listOf(
                V9SpeedPoint(0f, 1f), V9SpeedPoint(0.25f, 2.8f), V9SpeedPoint(0.55f, 0.6f), V9SpeedPoint(1f, 1.2f)
            )
            V9AdvSpeedCurvePreset.HERO -> listOf(
                V9SpeedPoint(0f, 1.2f), V9SpeedPoint(0.35f, 0.35f), V9SpeedPoint(0.65f, 0.35f), V9SpeedPoint(1f, 1.5f)
            )
            V9AdvSpeedCurvePreset.BULLET -> listOf(
                V9SpeedPoint(0f, 4.0f), V9SpeedPoint(0.4f, 0.3f), V9SpeedPoint(0.7f, 0.3f), V9SpeedPoint(1f, 3.0f)
            )
            V9AdvSpeedCurvePreset.JUMP_CUT -> listOf(
                V9SpeedPoint(0f, 1f), V9SpeedPoint(0.3f, 3.5f), V9SpeedPoint(0.5f, 0.8f), V9SpeedPoint(0.8f, 3.5f), V9SpeedPoint(1f, 1f)
            )
            V9AdvSpeedCurvePreset.FLASH_IN -> listOf(
                V9SpeedPoint(0f, 4.5f), V9SpeedPoint(0.35f, 1f), V9SpeedPoint(1f, 1f)
            )
            V9AdvSpeedCurvePreset.FLASH_OUT -> listOf(
                V9SpeedPoint(0f, 1f), V9SpeedPoint(0.65f, 1f), V9SpeedPoint(1f, 4.5f)
            )
            V9AdvSpeedCurvePreset.SPEED_UP -> listOf(
                V9SpeedPoint(0f, 0.5f), V9SpeedPoint(1f, 3.5f)
            )
            V9AdvSpeedCurvePreset.SLOW_DOWN -> listOf(
                V9SpeedPoint(0f, 3.5f), V9SpeedPoint(1f, 0.4f)
            )
            V9AdvSpeedCurvePreset.CUSTOM -> listOf(V9SpeedPoint(0f, 1f), V9SpeedPoint(1f, 1f))
        }
    }

    fun speedAt(normalizedTime: Float): Float {
        if (!useCurve || curvePoints.isEmpty()) return normalSpeed.coerceIn(0.1f, 16f)
        val sorted = curvePoints.sortedBy { it.normalizedTime }
        val t = normalizedTime.coerceIn(0f, 1f)
        if (t <= sorted.first().normalizedTime) return sorted.first().speed.coerceIn(0.1f, 16f)
        if (t >= sorted.last().normalizedTime) return sorted.last().speed.coerceIn(0.1f, 16f)
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (t in a.normalizedTime..b.normalizedTime) {
                val span = (b.normalizedTime - a.normalizedTime).coerceAtLeast(0.0001f)
                val local = ((t - a.normalizedTime) / span).coerceIn(0f, 1f)
                val eased = if (smoothTransition) local * local * (3f - 2f * local) else local
                return (a.speed + (b.speed - a.speed) * eased).coerceIn(0.1f, 16f)
            }
        }
        return normalSpeed.coerceIn(0.1f, 16f)
    }

    fun estimateOutputDurationMs(sourceDurationMs: Long, samples: Int = 32): Long {
        if (sourceDurationMs <= 0L) return 0L
        if (!useCurve) return (sourceDurationMs / normalSpeed.coerceIn(0.1f, 16f)).toLong().coerceAtLeast(100L)
        var acc = 0.0
        val step = 1.0 / samples
        for (i in 0 until samples) {
            val s = speedAt(((i + 0.5f) / samples)).coerceAtLeast(0.1f)
            acc += step / s
        }
        return (sourceDurationMs * acc).toLong().coerceAtLeast(100L)
    }

    fun pendingNativeRequirements(): List<String> = buildList {
        if (slowMoMode == V9SlowMoMode.OPTICAL_FLOW) add("optical_flow_interpolation")
        if (reverseSpeed) add("reverse_speed_remux")
    }
}
