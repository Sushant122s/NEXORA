package com.acf.standalone.v9.engine

/**
 * NEXORA V9 — Pillar 3: Speed Curve (Velocity), Masking & Blending Modes
 */
data class V9SpeedCurvePreset(
    val id: String,
    val name: String,
    /** Normalized control points (progress 0..1 -> speed multiplier 0.1x..6.0x) */
    val points: List<Pair<Float, Float>>
)

enum class V9MaskType(val label: String) {
    NONE("None"),
    LINEAR("Linear"),
    MIRROR("Mirror"),
    CIRCLE("Circle"),
    RECTANGLE("Rectangle"),
    HEART("Heart")
}

data class V9MaskConfig(
    val type: V9MaskType = V9MaskType.NONE,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val radius: Float = 0.4f,
    val feather: Float = 0.08f,
    val inverted: Boolean = false
)

enum class V9BlendMode(val label: String) {
    NORMAL("Normal"),
    OVERLAY("Overlay"),
    SCREEN("Screen"),
    MULTIPLY("Multiply"),
    SOFT_LIGHT("Soft Light"),
    ADD("Add")
}

object NexoraV9VisualFxEngine {
    val speedCurves = listOf(
        V9SpeedCurvePreset(
            id = "custom_normal",
            name = "Normal",
            points = listOf(0f to 1f, 1f to 1f)
        ),
        V9SpeedCurvePreset(
            id = "montage",
            name = "Montage",
            points = listOf(0f to 1.0f, 0.25f to 2.2f, 0.5f to 0.5f, 0.75f to 2.4f, 1f to 1.0f)
        ),
        V9SpeedCurvePreset(
            id = "hero",
            name = "Hero",
            points = listOf(0f to 1.0f, 0.3f to 3.0f, 0.5f to 0.35f, 0.7f to 3.0f, 1f to 1.0f)
        ),
        V9SpeedCurvePreset(
            id = "bullet",
            name = "Bullet",
            points = listOf(0f to 2.5f, 0.4f to 0.4f, 0.6f to 0.4f, 1f to 2.5f)
        ),
        V9SpeedCurvePreset(
            id = "jump_cut",
            name = "Jump Cut",
            points = listOf(0f to 1.0f, 0.33f to 3.5f, 0.66f to 0.7f, 1f to 2.8f)
        ),
        V9SpeedCurvePreset(
            id = "flash_in",
            name = "Flash In",
            points = listOf(0f to 3.2f, 0.35f to 1.0f, 1f to 1.0f)
        ),
        V9SpeedCurvePreset(
            id = "flash_out",
            name = "Flash Out",
            points = listOf(0f to 1.0f, 0.65f to 1.0f, 1f to 3.2f)
        )
    )

    /**
     * Evaluates instantaneous playback speed at normalized clip progress (0f..1f).
     */
    fun evaluateCurveSpeed(preset: V9SpeedCurvePreset, progress: Float): Float {
        val pts = preset.points
        if (pts.isEmpty()) return 1f
        if (pts.size == 1) return pts.first().second
        val p = progress.coerceIn(0f, 1f)
        if (p <= pts.first().first) return pts.first().second
        if (p >= pts.last().first) return pts.last().second

        val nextIdx = pts.indexOfFirst { it.first >= p }.coerceAtLeast(1)
        val a = pts[nextIdx - 1]
        val b = pts[nextIdx]
        val span = (b.first - a.first).coerceAtLeast(0.0001f)
        val t = ((p - a.first) / span).coerceIn(0f, 1f)
        return (a.second + (b.second - a.second) * t).coerceIn(0.1f, 6.0f)
    }
}
