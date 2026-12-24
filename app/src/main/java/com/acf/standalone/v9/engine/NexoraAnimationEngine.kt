package com.acf.standalone.v9.engine

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.*

enum class NexoraAnimCategory(val label: String) {
    IN("In"),
    OUT("Out"),
    COMBO("Combo"),
    MOTION("Motion"),
    ADVANCED("Advanced")
}

enum class NexoraAnimDirection(val label: String, val signX: Float, val signY: Float) {
    AUTO("Auto", 1f, 1f),
    LEFT("Left", -1f, 0f),
    RIGHT("Right", 1f, 0f),
    UP("Up", 0f, -1f),
    DOWN("Down", 0f, 1f)
}

enum class NexoraAnimEasing(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In Out"),
    EASE_IN_CUBIC("Ease In Cubic"),
    EASE_OUT_CUBIC("Ease Out Cubic"),
    EASE_IN_BACK("Ease In Back"),
    EASE_OUT_BACK("Ease Out Back"),
    EASE_IN_BOUNCE("Ease In Bounce"),
    EASE_OUT_BOUNCE("Ease Out Bounce"),
    EASE_IN_ELASTIC("Ease In Elastic"),
    EASE_OUT_ELASTIC("Ease Out Elastic"),
    SMOOTH("Smooth"),
    SPRING("Spring"),
    CUSTOM_BEZIER("Custom Bezier")
}

data class NexoraAnimKeyframe(
    val timeFraction: Float, // 0f..1f within animation duration
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val txPx: Float = 0f,
    val tyPx: Float = 0f,
    val alpha: Float = 1f
)

data class NexoraAnimPreset(
    val id: String,
    val label: String,
    val category: NexoraAnimCategory,
    val defaultDurationMs: Long = 600L
)

data class NexoraAnimInstance(
    val uid: String = java.util.UUID.randomUUID().toString(),
    val presetId: String,
    val category: NexoraAnimCategory,
    val startOffsetMs: Long = 0L,
    val durationMs: Long = 600L,
    val delayMs: Long = 0L,
    val speed: Float = 1f,
    val intensity: Float = 1f,
    val direction: NexoraAnimDirection = NexoraAnimDirection.AUTO,
    val scaleOverride: Float = 1f,
    val rotationOverrideDeg: Float = 0f,
    val offsetXOverridePx: Float = 0f,
    val offsetYOverridePx: Float = 0f,
    val opacityOverride: Float = 1f,
    val motionBlurStrength: Float = 0f,
    val reverse: Boolean = false,
    val loopCount: Int = 1, // 0 = infinite within clip
    val easing: NexoraAnimEasing = NexoraAnimEasing.EASE_OUT_CUBIC,
    val bezierX1: Float = 0.25f,
    val bezierY1: Float = 0.1f,
    val bezierX2: Float = 0.25f,
    val bezierY2: Float = 1.0f,
    val keyframes: List<NexoraAnimKeyframe> = emptyList()
)

data class NexoraAnimFrame(
    val alpha: Float = 1f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val txPx: Float = 0f,
    val tyPx: Float = 0f,
    val rotXDeg: Float = 0f,
    val rotYDeg: Float = 0f,
    val rotZDeg: Float = 0f,
    val blur: Float = 0f,
    val rgbSplit: Float = 0f,
    val glitch: Float = 0f,
    val cameraDistance: Float = 12f
)

object NexoraAnimationEngine {

    // === 75 WORKING LIVE-PREVIEW ANIMATION PRESETS ===
    val presets: List<NexoraAnimPreset> = listOf(
        // 1. IN (12)
        NexoraAnimPreset("in_fade", "Fade In", NexoraAnimCategory.IN, 550L),
        NexoraAnimPreset("in_slide_left", "Slide In Left", NexoraAnimCategory.IN, 500L),
        NexoraAnimPreset("in_slide_right", "Slide In Right", NexoraAnimCategory.IN, 500L),
        NexoraAnimPreset("in_slide_up", "Slide In Up", NexoraAnimCategory.IN, 500L),
        NexoraAnimPreset("in_slide_down", "Slide In Down", NexoraAnimCategory.IN, 500L),
        NexoraAnimPreset("in_zoom", "Zoom In", NexoraAnimCategory.IN, 550L),
        NexoraAnimPreset("in_zoom_2", "Zoom Out In", NexoraAnimCategory.IN, 600L),
        NexoraAnimPreset("in_pop_up", "Pop Up", NexoraAnimCategory.IN, 450L),
        NexoraAnimPreset("in_bounce", "Bounce In", NexoraAnimCategory.IN, 700L),
        NexoraAnimPreset("in_rotate", "Rotate In", NexoraAnimCategory.IN, 600L),
        NexoraAnimPreset("in_blur", "Blur In", NexoraAnimCategory.IN, 650L),
        NexoraAnimPreset("in_whip", "Whip In", NexoraAnimCategory.IN, 520L),
        NexoraAnimPreset("in_tilt_up", "Tilt Up In", NexoraAnimCategory.IN, 620L),
        NexoraAnimPreset("in_elastic_pop", "Elastic Pop", NexoraAnimCategory.IN, 680L),
        NexoraAnimPreset("in_glitch_snap", "Glitch Snap In", NexoraAnimCategory.IN, 580L),

        // 2. OUT (12)
        NexoraAnimPreset("out_fade", "Fade Out", NexoraAnimCategory.OUT, 550L),
        NexoraAnimPreset("out_slide_left", "Slide Out Left", NexoraAnimCategory.OUT, 500L),
        NexoraAnimPreset("out_slide_right", "Slide Out Right", NexoraAnimCategory.OUT, 500L),
        NexoraAnimPreset("out_slide_up", "Slide Out Up", NexoraAnimCategory.OUT, 500L),
        NexoraAnimPreset("out_slide_down", "Slide Out Down", NexoraAnimCategory.OUT, 500L),
        NexoraAnimPreset("out_zoom", "Zoom Out", NexoraAnimCategory.OUT, 550L),
        NexoraAnimPreset("out_zoom_2", "Zoom In Out", NexoraAnimCategory.OUT, 600L),
        NexoraAnimPreset("out_pop_out", "Pop Out", NexoraAnimCategory.OUT, 450L),
        NexoraAnimPreset("out_bounce", "Bounce Out", NexoraAnimCategory.OUT, 700L),
        NexoraAnimPreset("out_rotate", "Rotate Out", NexoraAnimCategory.OUT, 600L),
        NexoraAnimPreset("out_blur", "Blur Out", NexoraAnimCategory.OUT, 650L),
        NexoraAnimPreset("out_whip", "Whip Out", NexoraAnimCategory.OUT, 520L),
        NexoraAnimPreset("out_tilt_down", "Tilt Down Out", NexoraAnimCategory.OUT, 620L),
        NexoraAnimPreset("out_elastic_shrink", "Elastic Shrink", NexoraAnimCategory.OUT, 680L),
        NexoraAnimPreset("out_glitch_snap", "Glitch Snap Out", NexoraAnimCategory.OUT, 580L),

        // 3. COMBO (12)
        NexoraAnimPreset("cb_spin", "Spin Loop", NexoraAnimCategory.COMBO, 1200L),
        NexoraAnimPreset("cb_pulse", "Zoom Pulse", NexoraAnimCategory.COMBO, 950L),
        NexoraAnimPreset("cb_swing", "Swing", NexoraAnimCategory.COMBO, 1200L),
        NexoraAnimPreset("cb_pendulum", "Pendulum", NexoraAnimCategory.COMBO, 1400L),
        NexoraAnimPreset("cb_bounce", "Bounce Loop", NexoraAnimCategory.COMBO, 1000L),
        NexoraAnimPreset("cb_wobble", "Wobble", NexoraAnimCategory.COMBO, 1000L),
        NexoraAnimPreset("cb_heartbeat", "Heartbeat", NexoraAnimCategory.COMBO, 1000L),
        NexoraAnimPreset("cb_rubber_band", "Rubber Band", NexoraAnimCategory.COMBO, 950L),
        NexoraAnimPreset("cb_jello", "Jello", NexoraAnimCategory.COMBO, 1000L),
        NexoraAnimPreset("cb_flip", "Flip 3D", NexoraAnimCategory.COMBO, 1100L),
        NexoraAnimPreset("cb_orbit", "Orbit", NexoraAnimCategory.COMBO, 1500L),
        NexoraAnimPreset("cb_glitch", "Glitch Loop", NexoraAnimCategory.COMBO, 900L),
        NexoraAnimPreset("cb_float", "Float Wave", NexoraAnimCategory.COMBO, 1400L),
        NexoraAnimPreset("cb_shake_zoom", "Shake Zoom", NexoraAnimCategory.COMBO, 950L),
        NexoraAnimPreset("cb_disco_pulse", "Disco Pulse", NexoraAnimCategory.COMBO, 850L),

        // 4. MOTION (12)
        NexoraAnimPreset("mo_slow_zoom_in", "Slow Zoom In", NexoraAnimCategory.MOTION, 2000L),
        NexoraAnimPreset("mo_slow_zoom_out", "Slow Zoom Out", NexoraAnimCategory.MOTION, 2000L),
        NexoraAnimPreset("mo_ken_burns", "Ken Burns", NexoraAnimCategory.MOTION, 2500L),
        NexoraAnimPreset("mo_pan_left", "Camera Pan Left", NexoraAnimCategory.MOTION, 1800L),
        NexoraAnimPreset("mo_pan_right", "Camera Pan Right", NexoraAnimCategory.MOTION, 1800L),
        NexoraAnimPreset("mo_pan_up", "Camera Pan Up", NexoraAnimCategory.MOTION, 1800L),
        NexoraAnimPreset("mo_pan_down", "Camera Pan Down", NexoraAnimCategory.MOTION, 1800L),
        NexoraAnimPreset("mo_3d_zoom", "3D Zoom", NexoraAnimCategory.MOTION, 2000L),
        NexoraAnimPreset("mo_parallax", "Parallax Motion", NexoraAnimCategory.MOTION, 2200L),
        NexoraAnimPreset("mo_cinematic", "Cinematic Camera", NexoraAnimCategory.MOTION, 2600L),
        NexoraAnimPreset("mo_drift_diag", "Drift Diagonal", NexoraAnimCategory.MOTION, 2000L),
        NexoraAnimPreset("mo_dolly_pull", "Dolly Pull", NexoraAnimCategory.MOTION, 1900L),
        NexoraAnimPreset("mo_crane_up", "Crane Rise", NexoraAnimCategory.MOTION, 2100L),
        NexoraAnimPreset("mo_roll_pan", "Roll Pan", NexoraAnimCategory.MOTION, 2000L),
        NexoraAnimPreset("mo_zoom_spin", "Zoom Spin", NexoraAnimCategory.MOTION, 2200L),

        // 5. ADVANCED (12)
        NexoraAnimPreset("ad_motion_blur", "Motion Blur", NexoraAnimCategory.ADVANCED, 700L),
        NexoraAnimPreset("ad_glitch", "Glitch Motion", NexoraAnimCategory.ADVANCED, 800L),
        NexoraAnimPreset("ad_rgb_split", "RGB Split", NexoraAnimCategory.ADVANCED, 850L),
        NexoraAnimPreset("ad_elastic_scale", "Elastic Scale", NexoraAnimCategory.ADVANCED, 900L),
        NexoraAnimPreset("ad_smooth_rot", "Smooth Rotation", NexoraAnimCategory.ADVANCED, 1000L),
        NexoraAnimPreset("ad_3d_flip_x", "3D Flip X", NexoraAnimCategory.ADVANCED, 900L),
        NexoraAnimPreset("ad_3d_flip_y", "3D Flip Y", NexoraAnimCategory.ADVANCED, 900L),
        NexoraAnimPreset("ad_perspective_zoom", "Perspective Zoom", NexoraAnimCategory.ADVANCED, 1100L),
        NexoraAnimPreset("ad_whip", "Whip Motion", NexoraAnimCategory.ADVANCED, 600L),
        NexoraAnimPreset("ad_velocity", "Velocity", NexoraAnimCategory.ADVANCED, 1200L),
        NexoraAnimPreset("ad_strobe", "Strobe Pulse", NexoraAnimCategory.ADVANCED, 750L),
        NexoraAnimPreset("ad_warp_shake", "Warp Shake", NexoraAnimCategory.ADVANCED, 850L),
        NexoraAnimPreset("ad_prism_split", "Prism Split", NexoraAnimCategory.ADVANCED, 900L),
        NexoraAnimPreset("ad_cinema_push", "Cinema Push", NexoraAnimCategory.ADVANCED, 1600L),
        NexoraAnimPreset("ad_vhs_jitter", "VHS Jitter", NexoraAnimCategory.ADVANCED, 820L)
    )

    var clipboard: NexoraAnimInstance? = null

    fun presetsFor(category: NexoraAnimCategory): List<NexoraAnimPreset> =
        presets.filter { it.category == category }

    fun presetById(id: String): NexoraAnimPreset? =
        presets.firstOrNull { it.id == id }

    // === 15 EASING FUNCTIONS ===
    fun ease(
        rawT: Float,
        easing: NexoraAnimEasing,
        x1: Float = 0.25f, y1: Float = 0.1f,
        x2: Float = 0.25f, y2: Float = 1.0f
    ): Float {
        val t = rawT.coerceIn(0f, 1f)
        return when (easing) {
            NexoraAnimEasing.LINEAR -> t
            NexoraAnimEasing.EASE_IN -> t * t
            NexoraAnimEasing.EASE_OUT -> 1f - (1f - t) * (1f - t)
            NexoraAnimEasing.EASE_IN_OUT -> if (t < 0.5f) 2f * t * t else 1f - (-2f * t + 2f).pow(2) / 2f
            NexoraAnimEasing.EASE_IN_CUBIC -> t * t * t
            NexoraAnimEasing.EASE_OUT_CUBIC -> 1f - (1f - t).pow(3)
            NexoraAnimEasing.EASE_IN_BACK -> { val c1 = 1.70158f; val c3 = c1 + 1f; c3 * t * t * t - c1 * t * t }
            NexoraAnimEasing.EASE_OUT_BACK -> { val c1 = 1.70158f; val c3 = c1 + 1f; 1f + c3 * (t - 1f).pow(3) + c1 * (t - 1f).pow(2) }
            NexoraAnimEasing.EASE_IN_BOUNCE -> 1f - bounceOut(1f - t)
            NexoraAnimEasing.EASE_OUT_BOUNCE -> bounceOut(t)
            NexoraAnimEasing.EASE_IN_ELASTIC -> elasticIn(t)
            NexoraAnimEasing.EASE_OUT_ELASTIC -> elasticOut(t)
            NexoraAnimEasing.SMOOTH -> t * t * (3f - 2f * t)
            NexoraAnimEasing.SPRING -> 1f - exp(-6f * t) * cos(12f * t)
            NexoraAnimEasing.CUSTOM_BEZIER -> cubicBezier(t, x1, y1, x2, y2)
        }
    }

    private fun bounceOut(t: Float): Float {
        val n1 = 7.5625f; val d1 = 2.75f
        return when {
            t < 1f / d1 -> n1 * t * t
            t < 2f / d1 -> { val u = t - 1.5f / d1; n1 * u * u + 0.75f }
            t < 2.5f / d1 -> { val u = t - 2.25f / d1; n1 * u * u + 0.9375f }
            else -> { val u = t - 2.625f / d1; n1 * u * u + 0.984375f }
        }
    }

    private fun elasticIn(t: Float): Float {
        if (t <= 0f) return 0f; if (t >= 1f) return 1f
        val c4 = (2f * PI.toFloat()) / 3f
        return -2f.pow(10f * t - 10f) * sin((t * 10f - 10.75f) * c4)
    }

    private fun elasticOut(t: Float): Float {
        if (t <= 0f) return 0f; if (t >= 1f) return 1f
        val c4 = (2f * PI.toFloat()) / 3f
        return 2f.pow(-10f * t) * sin((t * 10f - 0.75f) * c4) + 1f
    }

    private fun cubicBezier(x: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        if (x <= 0f) return 0f; if (x >= 1f) return 1f
        var u = x
        repeat(6) {
            val bx = sampleCurve(u, x1, x2) - x
            val d = sampleDeriv(u, x1, x2)
            if (abs(d) < 1e-5f) return@repeat
            u = (u - bx / d).coerceIn(0f, 1f)
        }
        return sampleCurve(u, y1, y2)
    }

    private fun sampleCurve(t: Float, p1: Float, p2: Float): Float =
        ((1f - 3f * p2 + 3f * p1) * t + (3f * p2 - 6f * p1)) * t * t + 3f * p1 * t

    private fun sampleDeriv(t: Float, p1: Float, p2: Float): Float =
        (3f * (1f - 3f * p2 + 3f * p1) * t + 2f * (3f * p2 - 6f * p1)) * t + 3f * p1

    // === STACKED EVALUATION (COMMON ENGINE FOR PREVIEW & EXPORT) ===
    fun evaluateStack(
        animations: List<NexoraAnimInstance>,
        playheadMs: Long,
        clipStartMs: Long,
        clipEndMs: Long
    ): NexoraAnimFrame {
        if (animations.isEmpty()) return NexoraAnimFrame()
        var alpha = 1f; var sx = 1f; var sy = 1f
        var tx = 0f; var ty = 0f
        var rx = 0f; var ry = 0f; var rz = 0f
        var blur = 0f; var rgb = 0f; var glitch = 0f
        var camDist = 12f
        for (inst in animations) {
            val f = evaluateSingle(inst, playheadMs, clipStartMs, clipEndMs)
            alpha *= f.alpha
            sx *= f.scaleX
            sy *= f.scaleY
            tx += f.txPx
            ty += f.tyPx
            rx += f.rotXDeg
            ry += f.rotYDeg
            rz += f.rotZDeg
            blur = max(blur, f.blur)
            rgb = max(rgb, f.rgbSplit)
            glitch = max(glitch, f.glitch)
            camDist = min(camDist, f.cameraDistance)
        }
        return NexoraAnimFrame(
            alpha = alpha.coerceIn(0f, 1f),
            scaleX = sx.coerceIn(0.1f, 4f),
            scaleY = sy.coerceIn(0.1f, 4f),
            txPx = tx, tyPx = ty,
            rotXDeg = rx, rotYDeg = ry, rotZDeg = rz,
            blur = blur.coerceIn(0f, 1f),
            rgbSplit = rgb.coerceIn(0f, 1f),
            glitch = glitch.coerceIn(0f, 1f),
            cameraDistance = camDist
        )
    }

    fun evaluateSingle(
        inst: NexoraAnimInstance,
        playheadMs: Long,
        clipStartMs: Long,
        clipEndMs: Long
    ): NexoraAnimFrame {
        val clipDur = (clipEndMs - clipStartMs).coerceAtLeast(100L)
        val effectiveDur = (inst.durationMs / inst.speed.coerceIn(0.1f, 4f)).toLong().coerceAtLeast(120L)
        val localMs = playheadMs - clipStartMs - inst.delayMs

        val windowStart = when (inst.category) {
            NexoraAnimCategory.OUT -> (clipDur - effectiveDur).coerceAtLeast(0L) + inst.startOffsetMs
            else -> inst.startOffsetMs
        }

        val elapsed = localMs - windowStart
        val activeRange = when (inst.category) {
            NexoraAnimCategory.IN, NexoraAnimCategory.OUT -> {
                if (elapsed < 0L) return if (inst.category == NexoraAnimCategory.OUT) NexoraAnimFrame() else neutralFirstOrEnd(inst, false)
                if (elapsed > effectiveDur) return if (inst.category == NexoraAnimCategory.IN) NexoraAnimFrame() else neutralFirstOrEnd(inst, true)
                elapsed
            }
            else -> {
                if (elapsed < 0L) return NexoraAnimFrame()
                if (inst.loopCount > 0 && elapsed > effectiveDur * inst.loopCount) return NexoraAnimFrame()
                elapsed % effectiveDur
            }
        }

        var rawT = (activeRange.toFloat() / effectiveDur.toFloat()).coerceIn(0f, 1f)
        if (inst.reverse) rawT = 1f - rawT

        val e = ease(rawT, inst.easing, inst.bezierX1, inst.bezierY1, inst.bezierX2, inst.bezierY2)
        val inv = 1f - e
        val k = inst.intensity.coerceIn(0.1f, 2f)
        val dirX = if (inst.direction == NexoraAnimDirection.AUTO) 1f else inst.direction.signX
        val dirY = if (inst.direction == NexoraAnimDirection.AUTO) 1f else inst.direction.signY

        val base = when (inst.presetId) {
            // === IN (10) ===
            "in_fade" -> NexoraAnimFrame(alpha = 0.08f + 0.92f * e)
            "in_slide_left" -> NexoraAnimFrame(txPx = -280f * inv * k, alpha = 0.35f + 0.65f * e)
            "in_slide_right" -> NexoraAnimFrame(txPx = 280f * inv * k, alpha = 0.35f + 0.65f * e)
            "in_slide_up" -> NexoraAnimFrame(tyPx = 300f * inv * k, alpha = 0.35f + 0.65f * e)
            "in_slide_down" -> NexoraAnimFrame(tyPx = -300f * inv * k, alpha = 0.35f + 0.65f * e)
            "in_zoom" -> NexoraAnimFrame(scaleX = 0.55f + 0.45f * e, scaleY = 0.55f + 0.45f * e, alpha = 0.3f + 0.7f * e)
            "in_zoom_2" -> NexoraAnimFrame(scaleX = 1.65f - 0.65f * e, scaleY = 1.65f - 0.65f * e, alpha = 0.25f + 0.75f * e)
            "in_pop_up" -> {
                val sc = 0.25f + 0.75f * ease(rawT, NexoraAnimEasing.EASE_OUT_BACK)
                NexoraAnimFrame(scaleX = sc, scaleY = sc, alpha = (rawT * 2.2f).coerceIn(0.3f, 1f))
            }
            "in_bounce" -> {
                val b = ease(rawT, NexoraAnimEasing.EASE_OUT_BOUNCE)
                NexoraAnimFrame(scaleX = 0.5f + 0.5f * b, scaleY = 0.5f + 0.5f * b, tyPx = -120f * (1f - b) * k)
            }
            "in_rotate" -> NexoraAnimFrame(rotZDeg = -180f * inv * k, scaleX = 0.5f + 0.5f * e, scaleY = 0.5f + 0.5f * e, alpha = 0.4f + 0.6f * e)

            // === OUT (10) ===
            "out_fade" -> NexoraAnimFrame(alpha = 1f - 0.92f * e)
            "out_slide_left" -> NexoraAnimFrame(txPx = -280f * e * k, alpha = 1f - 0.65f * e)
            "out_slide_right" -> NexoraAnimFrame(txPx = 280f * e * k, alpha = 1f - 0.65f * e)
            "out_slide_up" -> NexoraAnimFrame(tyPx = -300f * e * k, alpha = 1f - 0.65f * e)
            "out_slide_down" -> NexoraAnimFrame(tyPx = 300f * e * k, alpha = 1f - 0.65f * e)
            "out_zoom" -> NexoraAnimFrame(scaleX = 1f - 0.5f * e, scaleY = 1f - 0.5f * e, alpha = 1f - 0.8f * e)
            "out_zoom_2" -> NexoraAnimFrame(scaleX = 1f + 0.7f * e, scaleY = 1f + 0.7f * e, alpha = 1f - 0.85f * e)
            "out_pop_out" -> {
                val sc = 1f - 0.75f * ease(rawT, NexoraAnimEasing.EASE_IN_BACK)
                NexoraAnimFrame(scaleX = sc.coerceAtLeast(0.1f), scaleY = sc.coerceAtLeast(0.1f), alpha = 1f - 0.7f * e)
            }
            "out_bounce" -> {
                val b = ease(rawT, NexoraAnimEasing.EASE_IN_BOUNCE)
                NexoraAnimFrame(scaleX = 1f - 0.45f * b, scaleY = 1f - 0.45f * b, tyPx = 120f * b * k, alpha = 1f - 0.7f * b)
            }
            "out_rotate" -> NexoraAnimFrame(rotZDeg = 180f * e * k, scaleX = 1f - 0.5f * e, scaleY = 1f - 0.5f * e, alpha = 1f - 0.75f * e)

            // === COMBO (10) ===
            "cb_swing" -> NexoraAnimFrame(rotZDeg = 14f * k * sin(rawT * 2f * PI.toFloat()), scaleX = 1.08f, scaleY = 1.08f)
            "cb_wobble" -> {
                val s = sin(rawT * 4f * PI.toFloat())
                NexoraAnimFrame(txPx = 18f * k * s, rotZDeg = 5f * k * s, scaleX = 1.06f, scaleY = 1.06f)
            }
            "cb_shake" -> NexoraAnimFrame(
                txPx = 16f * k * sin(rawT * 38f),
                tyPx = 10f * k * cos(rawT * 31f),
                scaleX = 1.06f, scaleY = 1.06f
            )
            "cb_pendulum" -> NexoraAnimFrame(rotZDeg = 18f * k * sin(rawT * 2f * PI.toFloat()), tyPx = 8f * cos(rawT * 4f * PI.toFloat()), scaleX = 1.1f, scaleY = 1.1f)
            "cb_heartbeat" -> {
                val beat = abs(sin(rawT * 2f * PI.toFloat())).pow(3)
                val sc = 1f + 0.18f * k * beat
                NexoraAnimFrame(scaleX = sc, scaleY = sc)
            }
            "cb_pulse" -> {
                val sc = 1f + 0.14f * k * sin(rawT * 2f * PI.toFloat())
                NexoraAnimFrame(scaleX = sc, scaleY = sc)
            }
            "cb_rubber_band" -> {
                val w = sin(rawT * 3f * PI.toFloat()) * (1f - rawT * 0.4f)
                NexoraAnimFrame(scaleX = 1f + 0.2f * k * w, scaleY = 1f - 0.14f * k * w)
            }
            "cb_jello" -> {
                val w = sin(rawT * 4f * PI.toFloat()) * (1f - rawT * 0.5f)
                NexoraAnimFrame(scaleX = 1f + 0.14f * k * w, scaleY = 1f - 0.14f * k * w, rotZDeg = 4f * k * w)
            }
            "cb_flip" -> NexoraAnimFrame(rotYDeg = 360f * e, cameraDistance = 10f)
            "cb_spin" -> NexoraAnimFrame(rotZDeg = 360f * e)

            // === MOTION (10) ===
            "mo_slow_zoom_in" -> { val sc = 1f + 0.25f * k * e; NexoraAnimFrame(scaleX = sc, scaleY = sc) }
            "mo_slow_zoom_out" -> { val sc = 1.25f - 0.25f * k * e; NexoraAnimFrame(scaleX = sc, scaleY = sc) }
            "mo_ken_burns" -> { val sc = 1.05f + 0.22f * k * e; NexoraAnimFrame(scaleX = sc, scaleY = sc, txPx = -40f * k * e, tyPx = -20f * k * e) }
            "mo_pan_left" -> NexoraAnimFrame(txPx = 60f * k * (0.5f - e), scaleX = 1.18f, scaleY = 1.18f)
            "mo_pan_right" -> NexoraAnimFrame(txPx = -60f * k * (0.5f - e), scaleX = 1.18f, scaleY = 1.18f)
            "mo_pan_up" -> NexoraAnimFrame(tyPx = 60f * k * (0.5f - e), scaleX = 1.18f, scaleY = 1.18f)
            "mo_pan_down" -> NexoraAnimFrame(tyPx = -60f * k * (0.5f - e), scaleX = 1.18f, scaleY = 1.18f)
            "mo_3d_zoom" -> { val sc = 1f + 0.35f * k * e; NexoraAnimFrame(scaleX = sc, scaleY = sc, rotXDeg = 10f * sin(rawT * PI.toFloat()), cameraDistance = 8f) }
            "mo_parallax" -> NexoraAnimFrame(txPx = 50f * k * sin(rawT * PI.toFloat()), scaleX = 1.14f + 0.08f * e, scaleY = 1.14f + 0.08f * e, rotYDeg = 8f * k * cos(rawT * PI.toFloat()))
            "mo_cinematic" -> NexoraAnimFrame(scaleX = 1.08f + 0.14f * e, scaleY = 1.08f + 0.14f * e, txPx = 30f * k * sin(rawT * PI.toFloat()), tyPx = -16f * k * e, rotZDeg = 1.8f * k * sin(rawT * 2f * PI.toFloat()))

            // === ADVANCED (10) ===
            "ad_motion_blur" -> NexoraAnimFrame(txPx = 120f * inv * dirX * k, blur = (0.7f * inv * k).coerceIn(0f, 1f), scaleX = 1.06f, scaleY = 1.06f)
            "ad_glitch" -> {
                val j = if (sin(rawT * 47f) > 0.3f) 1f else -1f
                NexoraAnimFrame(txPx = 18f * k * j * inv, rgbSplit = 0.6f * k * (1f - rawT * 0.4f), glitch = 0.8f * k * (1f - rawT * 0.3f))
            }
            "ad_rgb_split" -> NexoraAnimFrame(rgbSplit = (0.8f * k * sin(rawT * PI.toFloat())).coerceIn(0f, 1f), scaleX = 1.04f + 0.04f * sin(rawT * PI.toFloat()), scaleY = 1.04f + 0.04f * sin(rawT * PI.toFloat()))
            "ad_elastic_scale" -> { val sc = 0.45f + 0.55f * ease(rawT, NexoraAnimEasing.EASE_OUT_ELASTIC); NexoraAnimFrame(scaleX = sc, scaleY = sc) }
            "ad_smooth_rot" -> NexoraAnimFrame(rotZDeg = 360f * ease(rawT, NexoraAnimEasing.EASE_IN_OUT), scaleX = 1f + 0.12f * sin(rawT * PI.toFloat()), scaleY = 1f + 0.12f * sin(rawT * PI.toFloat()))
            "ad_3d_flip_x" -> NexoraAnimFrame(rotXDeg = 180f * inv * k, cameraDistance = 9f)
            "ad_3d_flip_y" -> NexoraAnimFrame(rotYDeg = 180f * inv * k, cameraDistance = 9f)
            "ad_perspective_zoom" -> NexoraAnimFrame(scaleX = 0.6f + 0.55f * e, scaleY = 0.6f + 0.55f * e, rotXDeg = 22f * inv * k, cameraDistance = 7f)
            "ad_whip" -> {
                val w = ease(rawT, NexoraAnimEasing.EASE_OUT_CUBIC)
                NexoraAnimFrame(txPx = 320f * (1f - w) * dirX * k, blur = 0.85f * (1f - w) * k, scaleX = 1.1f + 0.12f * (1f - w), scaleY = 1.1f - 0.05f * (1f - w))
            }
            "ad_velocity" -> {
                val v = sin(rawT * PI.toFloat()).pow(2)
                NexoraAnimFrame(scaleX = 1f + 0.28f * k * v, scaleY = 1f + 0.28f * k * v, blur = 0.35f * k * v)
            }
            "in_blur" -> NexoraAnimFrame(blur = (0.85f * inv * k).coerceIn(0f, 1f), alpha = 0.35f + 0.65f * e)
            "in_whip" -> NexoraAnimFrame(txPx = 320f * inv * dirX * k, blur = (0.75f * inv * k).coerceIn(0f, 1f), scaleX = 1.12f - 0.12f * e)
            "out_blur" -> NexoraAnimFrame(blur = (0.85f * e * k).coerceIn(0f, 1f), alpha = 1f - 0.75f * e)
            "out_whip" -> NexoraAnimFrame(txPx = -320f * e * dirX * k, blur = (0.75f * e * k).coerceIn(0f, 1f), scaleX = 1f + 0.12f * e)
            "cb_bounce" -> NexoraAnimFrame(scaleX = 0.92f + 0.16f * abs(sin(rawT * 2f * PI.toFloat())), scaleY = 0.92f + 0.16f * abs(sin(rawT * 2f * PI.toFloat())))
            "cb_orbit" -> NexoraAnimFrame(txPx = 24f * k * cos(rawT * 2f * PI.toFloat()), tyPx = 24f * k * sin(rawT * 2f * PI.toFloat()), rotZDeg = 18f * k * sin(rawT * 2f * PI.toFloat()))
            "cb_glitch" -> NexoraAnimFrame(txPx = 18f * k * sin(rawT * 42f), rgbSplit = 0.65f * k * abs(sin(rawT * 12f)), glitch = 0.75f * k)
            "mo_drift_diag" -> NexoraAnimFrame(txPx = 55f * k * (e - 0.5f), tyPx = -45f * k * (e - 0.5f), scaleX = 1.14f, scaleY = 1.14f)
            "mo_dolly_pull" -> NexoraAnimFrame(scaleX = 1.32f - 0.28f * e, scaleY = 1.32f - 0.28f * e, rotXDeg = -8f * sin(rawT * PI.toFloat()), cameraDistance = 8f)
            "ad_strobe" -> NexoraAnimFrame(alpha = if (sin(rawT * 36f) > 0f) 1f else (1f - 0.75f * k).coerceIn(0.15f, 1f), scaleX = 1f + 0.06f * k * abs(sin(rawT * 18f)), scaleY = 1f + 0.06f * k * abs(sin(rawT * 18f)))
            "ad_warp_shake" -> NexoraAnimFrame(rotZDeg = 10f * k * sin(rawT * 28f), scaleX = 1f + 0.15f * k * abs(sin(rawT * 14f)), scaleY = 1f - 0.10f * k * abs(sin(rawT * 14f)), glitch = 0.5f * k)
            "in_tilt_up" -> NexoraAnimFrame(rotXDeg = 35f * inv * k, tyPx = 140f * inv * k, alpha = 0.25f + 0.75f * e, cameraDistance = 8f)
            "in_elastic_pop" -> {
                val sc = 0.2f + 0.8f * ease(rawT, NexoraAnimEasing.EASE_OUT_ELASTIC)
                NexoraAnimFrame(scaleX = sc, scaleY = sc, alpha = (rawT * 2.5f).coerceIn(0.25f, 1f))
            }
            "in_glitch_snap" -> NexoraAnimFrame(txPx = 28f * inv * k * sin(rawT * 52f), rgbSplit = (0.75f * inv * k).coerceIn(0f, 1f), glitch = (0.85f * inv * k).coerceIn(0f, 1f), alpha = 0.35f + 0.65f * e)
            "out_tilt_down" -> NexoraAnimFrame(rotXDeg = -35f * e * k, tyPx = 140f * e * k, alpha = 1f - 0.85f * e, cameraDistance = 8f)
            "out_elastic_shrink" -> {
                val sc = 1f - 0.78f * ease(rawT, NexoraAnimEasing.EASE_IN_ELASTIC)
                NexoraAnimFrame(scaleX = sc.coerceAtLeast(0.12f), scaleY = sc.coerceAtLeast(0.12f), alpha = 1f - 0.8f * e)
            }
            "out_glitch_snap" -> NexoraAnimFrame(txPx = -28f * e * k * sin(rawT * 52f), rgbSplit = (0.75f * e * k).coerceIn(0f, 1f), glitch = (0.85f * e * k).coerceIn(0f, 1f), alpha = 1f - 0.8f * e)
            "cb_float" -> NexoraAnimFrame(tyPx = 20f * k * sin(rawT * 2f * PI.toFloat()), rotZDeg = 3f * k * cos(rawT * 2f * PI.toFloat()), scaleX = 1.04f, scaleY = 1.04f)
            "cb_shake_zoom" -> NexoraAnimFrame(txPx = 14f * k * sin(rawT * 36f), tyPx = 10f * k * cos(rawT * 29f), scaleX = 1.08f + 0.12f * k * abs(sin(rawT * 2f * PI.toFloat())), scaleY = 1.08f + 0.12f * k * abs(sin(rawT * 2f * PI.toFloat())))
            "cb_disco_pulse" -> NexoraAnimFrame(scaleX = 1f + 0.16f * k * abs(sin(rawT * 4f * PI.toFloat())), scaleY = 1f + 0.16f * k * abs(sin(rawT * 4f * PI.toFloat())), rgbSplit = (0.45f * k * abs(sin(rawT * 4f * PI.toFloat()))).coerceIn(0f, 1f))
            "mo_crane_up" -> NexoraAnimFrame(tyPx = 85f * k * (0.5f - e), scaleX = 1.12f + 0.08f * e, scaleY = 1.12f + 0.08f * e, rotXDeg = -6f * e, cameraDistance = 10f)
            "mo_roll_pan" -> NexoraAnimFrame(txPx = 70f * k * (e - 0.5f), rotZDeg = 6f * k * sin(rawT * 2f * PI.toFloat()), scaleX = 1.2f, scaleY = 1.2f)
            "mo_zoom_spin" -> NexoraAnimFrame(scaleX = 1f + 0.28f * k * e, scaleY = 1f + 0.28f * k * e, rotZDeg = 18f * k * sin(rawT * PI.toFloat()))
            "ad_prism_split" -> NexoraAnimFrame(rgbSplit = (0.9f * k * sin(rawT * PI.toFloat())).coerceIn(0f, 1f), rotZDeg = 4f * k * sin(rawT * 2f * PI.toFloat()), scaleX = 1.05f, scaleY = 1.05f)
            "ad_cinema_push" -> NexoraAnimFrame(scaleX = 1f + 0.3f * k * e, scaleY = 1f + 0.3f * k * e, tyPx = -24f * k * e, blur = (0.18f * k * sin(rawT * PI.toFloat())).coerceIn(0f, 1f))
            "ad_vhs_jitter" -> NexoraAnimFrame(txPx = 12f * k * sin(rawT * 60f), tyPx = 8f * k * cos(rawT * 44f), rgbSplit = 0.5f * k, glitch = 0.65f * k)
            else -> NexoraAnimFrame()
        }

        // Apply custom keyframes if present
        val kf = interpolateKeyframes(inst.keyframes, rawT)
        return base.copy(
            alpha = (base.alpha * inst.opacityOverride * kf.alpha).coerceIn(0f, 1f),
            scaleX = (base.scaleX * inst.scaleOverride * kf.scale).coerceIn(0.1f, 4f),
            scaleY = (base.scaleY * inst.scaleOverride * kf.scale).coerceIn(0.1f, 4f),
            txPx = base.txPx + inst.offsetXOverridePx + kf.txPx + (if (inst.direction != NexoraAnimDirection.AUTO) dirX * 0f else 0f),
            tyPx = base.tyPx + inst.offsetYOverridePx + kf.tyPx + (if (inst.direction != NexoraAnimDirection.AUTO) dirY * 0f else 0f),
            rotZDeg = base.rotZDeg + inst.rotationOverrideDeg + kf.rotationDeg,
            blur = max(base.blur, inst.motionBlurStrength).coerceIn(0f, 1f)
        )
    }

    private fun neutralFirstOrEnd(inst: NexoraAnimInstance, isOutEnd: Boolean): NexoraAnimFrame =
        if (isOutEnd && inst.presetId == "out_fade") NexoraAnimFrame(alpha = 0f) else NexoraAnimFrame()

    private fun interpolateKeyframes(kfs: List<NexoraAnimKeyframe>, t: Float): NexoraAnimKeyframe {
        if (kfs.isEmpty()) return NexoraAnimKeyframe(t)
        val sorted = kfs.sortedBy { it.timeFraction }
        if (t <= sorted.first().timeFraction) return sorted.first()
        if (t >= sorted.last().timeFraction) return sorted.last()
        val hiIdx = sorted.indexOfFirst { it.timeFraction >= t }
        val a = sorted[hiIdx - 1]; val b = sorted[hiIdx]
        val f = ((t - a.timeFraction) / (b.timeFraction - a.timeFraction).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
        return NexoraAnimKeyframe(
            timeFraction = t,
            scale = a.scale + (b.scale - a.scale) * f,
            rotationDeg = a.rotationDeg + (b.rotationDeg - a.rotationDeg) * f,
            txPx = a.txPx + (b.txPx - a.txPx) * f,
            tyPx = a.tyPx + (b.tyPx - a.tyPx) * f,
            alpha = a.alpha + (b.alpha - a.alpha) * f
        )
    }

    // === FFMPEG EXPORT FILTER PARITY HELPER ===
    fun buildFfmpegFilterForClip(animations: List<NexoraAnimInstance>, clipDurationSec: Float): String {
        val parts = mutableListOf<String>()
        for (inst in animations) {
            val durSec = (inst.durationMs / 1000f / inst.speed.coerceAtLeast(0.1f)).coerceAtLeast(0.1f)
            val startSec = (inst.delayMs + inst.startOffsetMs) / 1000f
            when (inst.presetId) {
                "in_fade" -> parts += "fade=t=in:st=$startSec:d=$durSec"
                "out_fade" -> {
                    val outStart = (clipDurationSec - durSec).coerceAtLeast(0f)
                    parts += "fade=t=out:st=$outStart:d=$durSec"
                }
                "cb_spin", "ad_smooth_rot" -> parts += "rotate='2*PI*t/$durSec':fillcolor=black@0"
                "in_zoom", "mo_slow_zoom_in" -> parts += "zoompan=z='min(1+0.25*on/(30*$durSec),1.3)':d=1:s=720x1280"
                "ad_motion_blur", "ad_whip" -> if (inst.motionBlurStrength > 0.1f) parts += "tmix=frames=3"
            }
        }
        return parts.joinToString(",")
    }

    // === JSON SERIALIZATION (PHASE 7 READY) ===
    fun toJson(list: List<NexoraAnimInstance>): String {
        val arr = JSONArray()
        list.forEach { a ->
            val obj = JSONObject().apply {
                put("uid", a.uid)
                put("presetId", a.presetId)
                put("category", a.category.name)
                put("startOffsetMs", a.startOffsetMs)
                put("durationMs", a.durationMs)
                put("delayMs", a.delayMs)
                put("speed", a.speed.toDouble())
                put("intensity", a.intensity.toDouble())
                put("direction", a.direction.name)
                put("scaleOverride", a.scaleOverride.toDouble())
                put("rotationOverrideDeg", a.rotationOverrideDeg.toDouble())
                put("offsetXOverridePx", a.offsetXOverridePx.toDouble())
                put("offsetYOverridePx", a.offsetYOverridePx.toDouble())
                put("opacityOverride", a.opacityOverride.toDouble())
                put("motionBlurStrength", a.motionBlurStrength.toDouble())
                put("reverse", a.reverse)
                put("loopCount", a.loopCount)
                put("easing", a.easing.name)
                put("bezierX1", a.bezierX1.toDouble())
                put("bezierY1", a.bezierY1.toDouble())
                put("bezierX2", a.bezierX2.toDouble())
                put("bezierY2", a.bezierY2.toDouble())
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<NexoraAnimInstance> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                NexoraAnimInstance(
                    uid = o.optString("uid", java.util.UUID.randomUUID().toString()),
                    presetId = o.optString("presetId"),
                    category = runCatching { NexoraAnimCategory.valueOf(o.optString("category", "IN")) }.getOrDefault(NexoraAnimCategory.IN),
                    startOffsetMs = o.optLong("startOffsetMs", 0L),
                    durationMs = o.optLong("durationMs", 600L),
                    delayMs = o.optLong("delayMs", 0L),
                    speed = o.optDouble("speed", 1.0).toFloat(),
                    intensity = o.optDouble("intensity", 1.0).toFloat(),
                    direction = runCatching { NexoraAnimDirection.valueOf(o.optString("direction", "AUTO")) }.getOrDefault(NexoraAnimDirection.AUTO),
                    scaleOverride = o.optDouble("scaleOverride", 1.0).toFloat(),
                    rotationOverrideDeg = o.optDouble("rotationOverrideDeg", 0.0).toFloat(),
                    offsetXOverridePx = o.optDouble("offsetXOverridePx", 0.0).toFloat(),
                    offsetYOverridePx = o.optDouble("offsetYOverridePx", 0.0).toFloat(),
                    opacityOverride = o.optDouble("opacityOverride", 1.0).toFloat(),
                    motionBlurStrength = o.optDouble("motionBlurStrength", 0.0).toFloat(),
                    reverse = o.optBoolean("reverse", false),
                    loopCount = o.optInt("loopCount", 1),
                    easing = runCatching { NexoraAnimEasing.valueOf(o.optString("easing", "EASE_OUT_CUBIC")) }.getOrDefault(NexoraAnimEasing.EASE_OUT_CUBIC),
                    bezierX1 = o.optDouble("bezierX1", 0.25).toFloat(),
                    bezierY1 = o.optDouble("bezierY1", 0.1).toFloat(),
                    bezierX2 = o.optDouble("bezierX2", 0.25).toFloat(),
                    bezierY2 = o.optDouble("bezierY2", 1.0).toFloat()
                )
            }
        }.getOrDefault(emptyList())
    }
}
