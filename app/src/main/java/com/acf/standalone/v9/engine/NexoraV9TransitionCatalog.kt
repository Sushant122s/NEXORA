package com.acf.standalone.v9.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class NexoraTransitionPreset(
    val id: String,
    val name: String,
    val category: String
)

data class NexoraTransitionFrame(
    val alpha: Float = 1f,
    val shiftX: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val exposureBoost: Float = 0f,
    val rgbSplitBoost: Float = 0f,
    val vhsBoost: Float = 0f,
    val vignetteBoost: Float = 0f,
    val shakeBoost: Float = 0f,
    val flipX: Boolean = false,
    val flipY: Boolean = false
)

object NexoraV9TransitionCatalog {
    val presets: List<NexoraTransitionPreset> = listOf(
        // Basic (6)
        NexoraTransitionPreset("none", "None", "Basic"),
        NexoraTransitionPreset("fade", "Mix Fade", "Basic"),
        NexoraTransitionPreset("dissolve", "Soft Dissolve", "Basic"),
        NexoraTransitionPreset("black_fade", "Black Fade", "Basic"),
        NexoraTransitionPreset("white_fade", "White Fade", "Basic"),
        NexoraTransitionPreset("dip_dim", "Dip Dark", "Basic"),
        // Slide / Push (8)
        NexoraTransitionPreset("slide_left", "Slide Left", "Slide"),
        NexoraTransitionPreset("slide_right", "Slide Right", "Slide"),
        NexoraTransitionPreset("whip_left", "Whip Left", "Slide"),
        NexoraTransitionPreset("whip_right", "Whip Right", "Slide"),
        NexoraTransitionPreset("push_fast_l", "Fast Push L", "Slide"),
        NexoraTransitionPreset("push_fast_r", "Fast Push R", "Slide"),
        NexoraTransitionPreset("elastic_l", "Elastic Left", "Slide"),
        NexoraTransitionPreset("elastic_r", "Elastic Right", "Slide"),
        // Zoom (8)
        NexoraTransitionPreset("zoom_in", "Zoom In", "Zoom"),
        NexoraTransitionPreset("zoom_out", "Zoom Out", "Zoom"),
        NexoraTransitionPreset("zoom_punch", "Zoom Punch", "Zoom"),
        NexoraTransitionPreset("zoom_blur", "Zoom Glow", "Zoom"),
        NexoraTransitionPreset("hyper_zoom", "Hyper Zoom", "Zoom"),
        NexoraTransitionPreset("pull_back", "Pull Back", "Zoom"),
        NexoraTransitionPreset("snap_zoom", "Snap Zoom", "Zoom"),
        NexoraTransitionPreset("pulse_zoom", "Pulse Zoom", "Zoom"),
        // Flash / Light (7)
        NexoraTransitionPreset("flash", "White Flash", "Light"),
        NexoraTransitionPreset("strobe_flash", "Strobe Flash", "Light"),
        NexoraTransitionPreset("camera_flash", "Camera Pop", "Light"),
        NexoraTransitionPreset("gold_burn", "Light Burn", "Light"),
        NexoraTransitionPreset("overexpose", "Overexpose", "Light"),
        NexoraTransitionPreset("bloom_pop", "Bloom Pop", "Light"),
        NexoraTransitionPreset("noir_blink", "Noir Blink", "Light"),
        // Glitch / Digital (8)
        NexoraTransitionPreset("glitch", "RGB Glitch", "Glitch"),
        NexoraTransitionPreset("rgb_pulse", "RGB Pulse", "Glitch"),
        NexoraTransitionPreset("vhs_cut", "VHS Cut", "Glitch"),
        NexoraTransitionPreset("vhs_warp", "VHS Warp", "Glitch"),
        NexoraTransitionPreset("cyber_split", "Cyber Split", "Glitch"),
        NexoraTransitionPreset("bad_signal", "Bad Signal", "Glitch"),
        NexoraTransitionPreset("chrom_shake", "Chroma Shake", "Glitch"),
        NexoraTransitionPreset("static_snap", "Static Snap", "Glitch"),
        // Spin / Flip (7)
        NexoraTransitionPreset("spin_cw", "Spin CW", "Spin"),
        NexoraTransitionPreset("spin_ccw", "Spin CCW", "Spin"),
        NexoraTransitionPreset("tilt_left", "Tilt Left", "Spin"),
        NexoraTransitionPreset("tilt_right", "Tilt Right", "Spin"),
        NexoraTransitionPreset("swirl_zoom", "Swirl Zoom", "Spin"),
        NexoraTransitionPreset("mirror_flip", "Mirror Flip", "Spin"),
        NexoraTransitionPreset("flip_vert", "Vertical Flip", "Spin"),
        // Camera / Shake / Cinema (6)
        NexoraTransitionPreset("shake_cut", "Shake Cut", "Camera"),
        NexoraTransitionPreset("bass_hit", "Bass Hit", "Camera"),
        NexoraTransitionPreset("handheld", "Handheld Pop", "Camera"),
        NexoraTransitionPreset("iris_vignette", "Iris Shadow", "Camera"),
        NexoraTransitionPreset("cinema_cut", "Cinema Cut", "Camera"),
        NexoraTransitionPreset("dramatic_in", "Dramatic In", "Camera")
    )

    fun evaluate(id: String, trP: Float, playheadMs: Long): NexoraTransitionFrame {
        if (id == "none" || trP >= 0.999f) return NexoraTransitionFrame()
        val inv = (1f - trP).coerceIn(0f, 1f)
        val ease = inv * inv
        val wave = sin(trP * Math.PI.toFloat())
        val jitter = ((playheadMs % 5) - 2) * 0.025f
        return when (id) {
            "fade", "dissolve" -> NexoraTransitionFrame(alpha = 0.15f + trP * 0.85f)
            "black_fade" -> NexoraTransitionFrame(alpha = trP, exposureBoost = -0.6f * inv)
            "white_fade" -> NexoraTransitionFrame(alpha = 0.35f + trP * 0.65f, exposureBoost = 1.2f * inv)
            "dip_dim" -> NexoraTransitionFrame(exposureBoost = -0.9f * wave, vignetteBoost = 0.6f * wave)

            "slide_left" -> NexoraTransitionFrame(shiftX = ease * 0.55f)
            "slide_right" -> NexoraTransitionFrame(shiftX = -ease * 0.55f)
            "whip_left" -> NexoraTransitionFrame(shiftX = ease * 0.95f, rgbSplitBoost = 0.5f * inv, shakeBoost = 0.2f * inv)
            "whip_right" -> NexoraTransitionFrame(shiftX = -ease * 0.95f, rgbSplitBoost = 0.5f * inv, shakeBoost = 0.2f * inv)
            "push_fast_l" -> NexoraTransitionFrame(shiftX = inv * 0.75f, scale = 1f + 0.1f * inv)
            "push_fast_r" -> NexoraTransitionFrame(shiftX = -inv * 0.75f, scale = 1f + 0.1f * inv)
            "elastic_l" -> NexoraTransitionFrame(shiftX = cos(trP * 6.28f) * inv * 0.35f)
            "elastic_r" -> NexoraTransitionFrame(shiftX = -cos(trP * 6.28f) * inv * 0.35f)

            "zoom_in" -> NexoraTransitionFrame(scale = 0.68f + trP * 0.32f, alpha = 0.4f + trP * 0.6f)
            "zoom_out" -> NexoraTransitionFrame(scale = 1f + ease * 0.65f, alpha = 0.4f + trP * 0.6f)
            "zoom_punch" -> NexoraTransitionFrame(scale = 1f + wave * 0.42f, shakeBoost = 0.35f * wave)
            "zoom_blur" -> NexoraTransitionFrame(scale = 1f + ease * 0.45f, exposureBoost = 0.45f * inv, vignetteBoost = 0.35f * inv)
            "hyper_zoom" -> NexoraTransitionFrame(scale = 0.45f + trP * 0.55f, rotationDeg = inv * 8f)
            "pull_back" -> NexoraTransitionFrame(scale = 1.85f - trP * 0.85f, vignetteBoost = 0.4f * inv)
            "snap_zoom" -> NexoraTransitionFrame(scale = if (trP < 0.35f) 1.35f else 1f, shakeBoost = if (trP < 0.35f) 0.4f else 0f)
            "pulse_zoom" -> NexoraTransitionFrame(scale = 1f + abs(sin(trP * 9.42f)) * 0.25f * inv)

            "flash" -> NexoraTransitionFrame(exposureBoost = 1.4f * wave, alpha = 0.55f + 0.45f * trP)
            "strobe_flash" -> NexoraTransitionFrame(exposureBoost = if ((playheadMs / 45L) % 2L == 0L) 1.2f * inv else -0.25f * inv)
            "camera_flash" -> NexoraTransitionFrame(exposureBoost = 1.6f * ease, scale = 1f + 0.08f * ease)
            "gold_burn" -> NexoraTransitionFrame(exposureBoost = 0.9f * wave, vignetteBoost = 0.5f * inv, rgbSplitBoost = 0.25f * wave)
            "overexpose" -> NexoraTransitionFrame(exposureBoost = 1.8f * ease)
            "bloom_pop" -> NexoraTransitionFrame(exposureBoost = 0.85f * wave, scale = 1f + 0.14f * wave)
            "noir_blink" -> NexoraTransitionFrame(exposureBoost = -0.8f * wave, alpha = 0.2f + 0.8f * trP)

            "glitch" -> NexoraTransitionFrame(shiftX = jitter * 2.2f, rgbSplitBoost = 0.85f * inv, shakeBoost = 0.3f * inv)
            "rgb_pulse" -> NexoraTransitionFrame(rgbSplitBoost = 1.1f * wave, scale = 1f + 0.07f * wave)
            "vhs_cut" -> NexoraTransitionFrame(vhsBoost = 1.0f * inv, shiftX = jitter * 1.4f)
            "vhs_warp" -> NexoraTransitionFrame(vhsBoost = 1.0f * wave, rgbSplitBoost = 0.6f * wave, shakeBoost = 0.25f * wave)
            "cyber_split" -> NexoraTransitionFrame(rgbSplitBoost = 1.0f * inv, shiftX = if (trP < 0.5f) -0.18f * inv else 0.18f * inv)
            "bad_signal" -> NexoraTransitionFrame(vhsBoost = 0.95f * inv, rgbSplitBoost = 0.7f * inv, alpha = if ((playheadMs / 40L) % 3L == 0L) 0.55f else 1f)
            "chrom_shake" -> NexoraTransitionFrame(rgbSplitBoost = 0.95f * inv, shakeBoost = 0.55f * inv)
            "static_snap" -> NexoraTransitionFrame(vhsBoost = 1.0f * ease, exposureBoost = 0.45f * ease, shakeBoost = 0.35f * ease)

            "spin_cw" -> NexoraTransitionFrame(rotationDeg = ease * 90f, scale = 1f + 0.25f * ease)
            "spin_ccw" -> NexoraTransitionFrame(rotationDeg = -ease * 90f, scale = 1f + 0.25f * ease)
            "tilt_left" -> NexoraTransitionFrame(rotationDeg = -ease * 22f, shiftX = -ease * 0.2f)
            "tilt_right" -> NexoraTransitionFrame(rotationDeg = ease * 22f, shiftX = ease * 0.2f)
            "swirl_zoom" -> NexoraTransitionFrame(rotationDeg = ease * 45f, scale = 0.75f + trP * 0.25f)
            "mirror_flip" -> NexoraTransitionFrame(flipX = trP < 0.45f, scale = 1f + 0.15f * wave)
            "flip_vert" -> NexoraTransitionFrame(flipY = trP < 0.45f, scale = 1f + 0.15f * wave)

            "shake_cut" -> NexoraTransitionFrame(shakeBoost = 0.85f * inv, scale = 1f + 0.12f * inv)
            "bass_hit" -> NexoraTransitionFrame(scale = 1f + 0.3f * ease, shakeBoost = 0.7f * ease, rgbSplitBoost = 0.45f * ease)
            "handheld" -> NexoraTransitionFrame(shakeBoost = 0.45f * wave, shiftX = sin(trP * 18f) * 0.04f * inv)
            "iris_vignette" -> NexoraTransitionFrame(vignetteBoost = 1.0f * inv, scale = 0.82f + trP * 0.18f)
            "cinema_cut" -> NexoraTransitionFrame(vignetteBoost = 0.75f * wave, exposureBoost = -0.35f * wave, scale = 1f + 0.06f * wave)
            "dramatic_in" -> NexoraTransitionFrame(scale = 1.35f - trP * 0.35f, vignetteBoost = 0.85f * inv, exposureBoost = -0.25f * inv)
            else -> NexoraTransitionFrame()
        }
    }
}
