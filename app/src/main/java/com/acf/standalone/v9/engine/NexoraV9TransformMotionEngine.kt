package com.acf.standalone.v9.engine

enum class V9AlignH { LEFT, CENTER, RIGHT }
enum class V9AlignV { TOP, MIDDLE, BOTTOM }
enum class V9CanvasFitMode { FIT, FILL, CUSTOM }
enum class V9MotionPreset(val label: String) {
    NONE("None"),
    SLIDE_LEFT("Slide Left"),
    SLIDE_RIGHT("Slide Right"),
    ZOOM_IN("Zoom In"),
    ZOOM_OUT("Zoom Out"),
    SPIN_IN("Spin In"),
    FADE_IN("Fade In"),
    FADE_OUT("Fade Out"),
    FLOAT_SMOOTH("Float Smooth")
}

data class V9MotionCurve(
    val p1x: Float = 0.25f,
    val p1y: Float = 0.1f,
    val p2x: Float = 0.25f,
    val p2y: Float = 1.0f
) {
    fun evaluate(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        val u = 1f - x
        // Cubic Bezier Y approximation for smooth motion interpolation
        return (3f * u * u * x * p1y + 3f * u * x * x * p2y + x * x * x).coerceIn(-0.5f, 1.5f)
    }
}

data class V9TransformState(
    val positionX: Float = 0f,
    val positionY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val uniformScaling: Boolean = true,
    val rotationDeg: Float = 0f,
    val anchorX: Float = 0.5f,
    val anchorY: Float = 0.5f,
    val opacity: Float = 1f,
    val alignH: V9AlignH = V9AlignH.CENTER,
    val alignV: V9AlignV = V9AlignV.MIDDLE,
    val perspectiveX: Float = 0f,
    val perspectiveY: Float = 0f,
    val skewX: Float = 0f,
    val skewY: Float = 0f,
    val distortion: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val fitMode: V9CanvasFitMode = V9CanvasFitMode.FIT,
    val motionPreset: V9MotionPreset = V9MotionPreset.NONE,
    val motionCurve: V9MotionCurve = V9MotionCurve(),
    val smoothMovement: Boolean = true
) {
    fun withScale(newScaleX: Float, newScaleY: Float = newScaleX): V9TransformState {
        return if (uniformScaling) {
            val s = newScaleX.coerceIn(0.05f, 8f)
            copy(scaleX = s, scaleY = s)
        } else {
            copy(scaleX = newScaleX.coerceIn(0.05f, 8f), scaleY = newScaleY.coerceIn(0.05f, 8f))
        }
    }

    fun sanitized(): V9TransformState = copy(
        scaleX = scaleX.coerceIn(0.05f, 8f),
        scaleY = scaleY.coerceIn(0.05f, 8f),
        rotationDeg = ((rotationDeg % 360f) + 360f) % 360f,
        anchorX = anchorX.coerceIn(0f, 1f),
        anchorY = anchorY.coerceIn(0f, 1f),
        opacity = opacity.coerceIn(0f, 1f),
        perspectiveX = perspectiveX.coerceIn(-1f, 1f),
        perspectiveY = perspectiveY.coerceIn(-1f, 1f),
        skewX = skewX.coerceIn(-1f, 1f),
        skewY = skewY.coerceIn(-1f, 1f),
        distortion = distortion.coerceIn(-1f, 1f)
    )

    fun evaluateMotionAt(progress: Float): V9TransformState {
        val t = motionCurve.evaluate(progress).coerceIn(0f, 1f)
        return when (motionPreset) {
            V9MotionPreset.NONE -> this
            V9MotionPreset.SLIDE_LEFT -> copy(positionX = positionX + (1f - t) * 400f)
            V9MotionPreset.SLIDE_RIGHT -> copy(positionX = positionX - (1f - t) * 400f)
            V9MotionPreset.ZOOM_IN -> withScale(scaleX * (0.7f + 0.3f * t), scaleY * (0.7f + 0.3f * t))
            V9MotionPreset.ZOOM_OUT -> withScale(scaleX * (1.3f - 0.3f * t), scaleY * (1.3f - 0.3f * t))
            V9MotionPreset.SPIN_IN -> copy(rotationDeg = rotationDeg + (1f - t) * 180f)
            V9MotionPreset.FADE_IN -> copy(opacity = (opacity * t).coerceIn(0f, 1f))
            V9MotionPreset.FADE_OUT -> copy(opacity = (opacity * (1f - t)).coerceIn(0f, 1f))
            V9MotionPreset.FLOAT_SMOOTH -> copy(positionY = positionY + kotlin.math.sin(t * Math.PI).toFloat() * 18f)
        }
    }
}
