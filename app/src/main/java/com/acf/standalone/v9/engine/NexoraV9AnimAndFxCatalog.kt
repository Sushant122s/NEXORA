package com.acf.standalone.v9.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class V9ClipAnimPreset(val id: String, val label: String, val mode: String)
data class V9ClipAnimFrame(
    val alpha: Float = 1f, val zoom: Float = 1f, val blur: Float = 0f,
    val rotDeg: Float = 0f, val txPx: Float = 0f, val tyPx: Float = 0f
)
data class V9ProFxPreset50(
    val id: String, val label: String, val category: String,
    val filmGrain: Float = 0f, val dreamyGlow: Float = 0f,
    val cinemaBars: Boolean = false, val beatFlash: Boolean = false,
    val proGradeId: Int = 0, val filmScratches: Boolean = false,
    val invertXray: Boolean = false, val pixelate: Float = 0f,
    val comicMode: Boolean = false, val kaleidoscope: Boolean = false,
    val rgbSplit: Float = 0f, val vhsAmount: Float = 0f, val vignette: Float = 0f,
    val saturation: Float = 1f, val contrast: Float = 1f, val warmth: Float = 0f,
    val tint: Float = 0f, val brightness: Float = 0f, val exposure: Float = 0f,
    val sharpness: Float = 0f
)

object NexoraV9AnimAndFxCatalog {
    val ANIMATIONS_54: List<V9ClipAnimPreset> = listOf(
        // IN (18)
        V9ClipAnimPreset("fade_in", "Fade In", "In"), V9ClipAnimPreset("zoom_in", "Zoom In", "In"),
        V9ClipAnimPreset("zoom_out_in", "Zoom Out", "In"), V9ClipAnimPreset("blur_in", "Blur In", "In"),
        V9ClipAnimPreset("slide_left", "Slide L", "In"), V9ClipAnimPreset("slide_right", "Slide R", "In"),
        V9ClipAnimPreset("slide_up", "Slide Up", "In"), V9ClipAnimPreset("slide_down", "Slide Down", "In"),
        V9ClipAnimPreset("spin_cw_in", "Spin CW", "In"), V9ClipAnimPreset("spin_ccw_in", "Spin CCW", "In"),
        V9ClipAnimPreset("swing_l_in", "Swing L", "In"), V9ClipAnimPreset("swing_r_in", "Swing R", "In"),
        V9ClipAnimPreset("bounce_in", "Bounce", "In"), V9ClipAnimPreset("shake_in", "Shake In", "In"),
        V9ClipAnimPreset("rock_v_in", "Rock V", "In"), V9ClipAnimPreset("rock_h_in", "Rock H", "In"),
        V9ClipAnimPreset("pop_in", "Pop In", "In"), V9ClipAnimPreset("flash_in", "Flash In", "In"),
        // OUT (18)
        V9ClipAnimPreset("fade_out", "Fade Out", "Out"), V9ClipAnimPreset("zoom_out", "Zoom Out", "Out"),
        V9ClipAnimPreset("zoom_in_out", "Zoom In", "Out"), V9ClipAnimPreset("blur_out", "Blur Out", "Out"),
        V9ClipAnimPreset("out_left", "Slide L", "Out"), V9ClipAnimPreset("out_right", "Slide R", "Out"),
        V9ClipAnimPreset("out_up", "Slide Up", "Out"), V9ClipAnimPreset("out_down", "Slide Down", "Out"),
        V9ClipAnimPreset("spin_cw_out", "Spin CW", "Out"), V9ClipAnimPreset("spin_ccw_out", "Spin CCW", "Out"),
        V9ClipAnimPreset("swing_l_out", "Swing L", "Out"), V9ClipAnimPreset("swing_r_out", "Swing R", "Out"),
        V9ClipAnimPreset("shrink_out", "Shrink", "Out"), V9ClipAnimPreset("shake_out", "Shake Out", "Out"),
        V9ClipAnimPreset("drop_out", "Drop", "Out"), V9ClipAnimPreset("rise_out", "Rise", "Out"),
        V9ClipAnimPreset("snap_out", "Snap Out", "Out"), V9ClipAnimPreset("flash_out", "Flash Out", "Out"),
        // COMBO (18)
        V9ClipAnimPreset("combo_pulse", "Pulse", "Combo"), V9ClipAnimPreset("combo_breathe", "Breathe", "Combo"),
        V9ClipAnimPreset("combo_pendulum", "Pendulum", "Combo"), V9ClipAnimPreset("combo_float", "Float", "Combo"),
        V9ClipAnimPreset("combo_wobble", "Wobble", "Combo"), V9ClipAnimPreset("combo_beat", "Beat Pop", "Combo"),
        V9ClipAnimPreset("combo_pan_l", "Pan Left", "Combo"), V9ClipAnimPreset("combo_pan_r", "Pan Right", "Combo"),
        V9ClipAnimPreset("combo_kb_in", "Ken Burns In", "Combo"), V9ClipAnimPreset("combo_kb_out", "Ken Burns Out", "Combo"),
        V9ClipAnimPreset("combo_drift_u", "Drift Up", "Combo"), V9ClipAnimPreset("combo_drift_d", "Drift Down", "Combo"),
        V9ClipAnimPreset("combo_glitch", "Glitch Shake", "Combo"), V9ClipAnimPreset("combo_heart", "Heartbeat", "Combo"),
        V9ClipAnimPreset("combo_cinema", "Cinema Zoom", "Combo"), V9ClipAnimPreset("combo_tilt", "Tilt Wave", "Combo"),
        V9ClipAnimPreset("combo_micro", "Micro Shake", "Combo"), V9ClipAnimPreset("combo_orbit", "Orbit", "Combo")
    )

    val ALL_ANIMATIONS: List<V9ClipAnimPreset>
        get() = ANIMATIONS_54 + NexoraV9AnimExtended150.PRESETS

    fun animationsByMode(mode: String): List<V9ClipAnimPreset> =
        ALL_ANIMATIONS.filter { it.mode.equals(mode, ignoreCase = true) }

    fun evaluateAnimation(animId: String, mode: String, playheadMs: Long, clipStartMs: Long, clipEndMs: Long, animDurMs: Long): V9ClipAnimFrame {
        if (animId == "none" || animId.isBlank()) return V9ClipAnimFrame()
        val dur = animDurMs.coerceAtLeast(200L).toFloat()
        val clipDur = (clipEndMs - clipStartMs).coerceAtLeast(400L).toFloat()
        val tSec = (playheadMs - clipStartMs).coerceAtLeast(0L) / 1000f
        val pIn = ((playheadMs - clipStartMs).toFloat() / dur).coerceIn(0f, 1f)
        val pOut = ((clipEndMs - playheadMs).toFloat() / dur).coerceIn(0f, 1f)
        val pAll = ((playheadMs - clipStartMs).toFloat() / clipDur).coerceIn(0f, 1f)
        val easeIn = 1f - (1f - pIn) * (1f - pIn) * (1f - pIn)
        val easeOut = 1f - (1f - pOut) * (1f - pOut) * (1f - pOut)
        val k = if (mode.equals("Out", true)) easeOut else easeIn
        val inv = 1f - k

        return when (animId) {
            "fade", "fade_in" -> V9ClipAnimFrame(alpha = easeIn)
            "zoom", "zoom_in" -> V9ClipAnimFrame(zoom = 0.68f + 0.32f * easeIn)
            "zoom_out_in" -> V9ClipAnimFrame(zoom = 1.45f - 0.45f * easeIn)
            "blur_in" -> V9ClipAnimFrame(blur = 1f - pIn, alpha = 0.55f + 0.45f * easeIn)
            "slide_left" -> V9ClipAnimFrame(txPx = (1f - easeIn) * 260f, alpha = 0.5f + 0.5f * easeIn)
            "slide_right" -> V9ClipAnimFrame(txPx = -(1f - easeIn) * 260f, alpha = 0.5f + 0.5f * easeIn)
            "slide_up" -> V9ClipAnimFrame(tyPx = (1f - easeIn) * 320f, alpha = 0.5f + 0.5f * easeIn)
            "slide_down" -> V9ClipAnimFrame(tyPx = -(1f - easeIn) * 320f, alpha = 0.5f + 0.5f * easeIn)
            "spin_cw_in" -> V9ClipAnimFrame(rotDeg = -(1f - easeIn) * 180f, zoom = 0.55f + 0.45f * easeIn)
            "spin_ccw_in" -> V9ClipAnimFrame(rotDeg = (1f - easeIn) * 180f, zoom = 0.55f + 0.45f * easeIn)
            "swing_l_in" -> V9ClipAnimFrame(rotDeg = -18f * (1f - easeIn) * cos(pIn * PI.toFloat() * 3f))
            "swing_r_in" -> V9ClipAnimFrame(rotDeg = 18f * (1f - easeIn) * cos(pIn * PI.toFloat() * 3f))
            "bounce_in" -> { val b = 1f - abs(cos(pIn * PI.toFloat() * 2.5f)) * (1f - pIn); V9ClipAnimFrame(zoom = 0.55f + 0.45f * b, tyPx = -(1f - b) * 70f) }
            "shake_in" -> V9ClipAnimFrame(txPx = sin(pIn * 45f) * 24f * (1f - pIn), tyPx = cos(pIn * 38f) * 12f * (1f - pIn))
            "rock_v_in" -> V9ClipAnimFrame(tyPx = sin(pIn * PI.toFloat() * 3f) * 32f * (1f - pIn))
            "rock_h_in" -> V9ClipAnimFrame(txPx = sin(pIn * PI.toFloat() * 3f) * 32f * (1f - pIn))
            "pop_in" -> V9ClipAnimFrame(zoom = if (pIn < 0.7f) 0.4f + (pIn / 0.7f) * 0.72f else 1.12f - ((pIn - 0.7f) / 0.3f) * 0.12f)
            "flash_in" -> V9ClipAnimFrame(alpha = 0.5f + 0.5f * easeIn, blur = (1f - easeIn) * 0.35f)
            "fade_out" -> V9ClipAnimFrame(alpha = easeOut)
            "zoom_out" -> V9ClipAnimFrame(zoom = 0.65f + 0.35f * easeOut, alpha = 0.2f + 0.8f * easeOut)
            "zoom_in_out" -> V9ClipAnimFrame(zoom = 1.48f - 0.48f * easeOut, alpha = easeOut)
            "blur_out" -> V9ClipAnimFrame(blur = 1f - pOut, alpha = 0.3f + 0.7f * easeOut)
            "out_left" -> V9ClipAnimFrame(txPx = -inv * 260f, alpha = 0.25f + 0.75f * k)
            "out_right" -> V9ClipAnimFrame(txPx = inv * 260f, alpha = 0.25f + 0.75f * k)
            "out_up" -> V9ClipAnimFrame(tyPx = -inv * 320f, alpha = 0.25f + 0.75f * k)
            "out_down" -> V9ClipAnimFrame(tyPx = inv * 320f, alpha = 0.25f + 0.75f * k)
            "spin_cw_out" -> V9ClipAnimFrame(rotDeg = inv * 180f, zoom = 0.45f + 0.55f * k, alpha = k)
            "spin_ccw_out" -> V9ClipAnimFrame(rotDeg = -inv * 180f, zoom = 0.45f + 0.55f * k, alpha = k)
            "swing_l_out" -> V9ClipAnimFrame(rotDeg = -18f * inv * cos(pOut * PI.toFloat() * 3f), alpha = k)
            "swing_r_out" -> V9ClipAnimFrame(rotDeg = 18f * inv * cos(pOut * PI.toFloat() * 3f), alpha = k)
            "shrink_out" -> V9ClipAnimFrame(zoom = 0.25f + 0.75f * k, alpha = k)
            "shake_out" -> V9ClipAnimFrame(txPx = sin(pOut * 45f) * 24f * inv, alpha = 0.25f + 0.75f * k)
            "drop_out" -> V9ClipAnimFrame(tyPx = inv * 360f, rotDeg = inv * 12f, alpha = k)
            "rise_out" -> V9ClipAnimFrame(tyPx = -inv * 360f, alpha = k)
            "snap_out" -> V9ClipAnimFrame(zoom = 0.85f + 0.15f * k, alpha = k * k)
            "flash_out" -> V9ClipAnimFrame(alpha = k, blur = inv * 0.4f)
            "combo_pulse" -> V9ClipAnimFrame(zoom = 1.0f + 0.08f * sin(tSec * 4.5f))
            "combo_breathe" -> V9ClipAnimFrame(zoom = 1.04f + 0.04f * sin(tSec * 2.1f))
            "combo_pendulum" -> V9ClipAnimFrame(zoom = 1.08f, rotDeg = 4.5f * sin(tSec * 2.4f))
            "combo_float" -> V9ClipAnimFrame(zoom = 1.05f, tyPx = 18f * sin(tSec * 2.2f))
            "combo_wobble" -> V9ClipAnimFrame(zoom = 1.08f, rotDeg = 3.2f * sin(tSec * 5.2f), txPx = 8f * cos(tSec * 4.0f))
            "combo_beat" -> V9ClipAnimFrame(zoom = 1.0f + 0.12f * abs(sin(tSec * PI.toFloat() * 2f)))
            "combo_pan_l" -> V9ClipAnimFrame(zoom = 1.16f, txPx = 38f - 76f * pAll)
            "combo_pan_r" -> V9ClipAnimFrame(zoom = 1.16f, txPx = -38f + 76f * pAll)
            "combo_kb_in" -> V9ClipAnimFrame(zoom = 1.0f + 0.24f * pAll)
            "combo_kb_out" -> V9ClipAnimFrame(zoom = 1.24f - 0.24f * pAll)
            "combo_drift_u" -> V9ClipAnimFrame(zoom = 1.14f, tyPx = 32f - 64f * pAll)
            "combo_drift_d" -> V9ClipAnimFrame(zoom = 1.14f, tyPx = -32f + 64f * pAll)
            "combo_glitch" -> V9ClipAnimFrame(txPx = if ((tSec * 12f).toInt() % 5 == 0) 14f * sin(tSec * 60f) else 0f)
            "combo_heart" -> V9ClipAnimFrame(zoom = 1.0f + 0.10f * sin(tSec * 7.5f).coerceAtLeast(0f))
            "combo_cinema" -> V9ClipAnimFrame(zoom = 1.03f + 0.14f * pAll, tyPx = -10f * pAll)
            "combo_tilt" -> V9ClipAnimFrame(zoom = 1.10f, rotDeg = 3.5f * cos(tSec * 1.8f))
            "combo_micro" -> V9ClipAnimFrame(zoom = 1.04f, txPx = 4f * sin(tSec * 22f), tyPx = 3f * cos(tSec * 19f))
            "combo_orbit" -> V9ClipAnimFrame(zoom = 1.12f, txPx = 16f * cos(tSec * 1.8f), tyPx = 16f * sin(tSec * 1.8f))
            else -> NexoraV9AnimExtended150.evaluateIfExtended(animId, mode, pIn, pOut, tSec, pAll) ?: V9ClipAnimFrame()
        }
    }

    val FX_CATEGORIES = listOf("All", "Trending", "Cinema", "Retro", "Glow", "Distort", "B&W", "Color", "Film", "Mood", "Creative")

    val ALL_FX: List<V9ProFxPreset50>
        get() = PRO_FX_50 + NexoraV9FxExtended150.PRESETS

    val PRO_FX_50: List<V9ProFxPreset50> = listOf(
        V9ProFxPreset50("fx_reset", "None", "Trending"),
        V9ProFxPreset50("fx_beat_pop", "Beat Flash", "Trending", beatFlash = true, contrast = 1.08f, saturation = 1.12f),
        V9ProFxPreset50("fx_rgb_punch", "RGB Punch", "Trending", rgbSplit = 0.55f, contrast = 1.10f),
        V9ProFxPreset50("fx_rgb_subtle", "Chromatic Edge", "Trending", rgbSplit = 0.25f, vignette = 0.22f),
        V9ProFxPreset50("fx_glitch_vhs", "Glitch VHS", "Trending", rgbSplit = 0.45f, vhsAmount = 0.55f, filmGrain = 0.25f),
        V9ProFxPreset50("fx_cyber_pulse", "Cyber Pulse", "Trending", beatFlash = true, tint = -0.18f, warmth = -0.22f, rgbSplit = 0.30f),
        V9ProFxPreset50("fx_neon_night", "Neon Night", "Trending", saturation = 1.45f, contrast = 1.20f, tint = 0.14f, dreamyGlow = 0.35f),
        V9ProFxPreset50("fx_hyper_sharp", "Hyper Sharp", "Trending", sharpness = 0.72f, contrast = 1.18f, saturation = 1.18f),
        V9ProFxPreset50("fx_cinema_bars", "2.39 Cinema", "Cinema", cinemaBars = true, contrast = 1.10f, vignette = 0.28f),
        V9ProFxPreset50("fx_teal_orange", "Teal & Orange", "Cinema", cinemaBars = true, proGradeId = 1, contrast = 1.14f, saturation = 1.12f),
        V9ProFxPreset50("fx_blockbuster", "Blockbuster", "Cinema", proGradeId = 1, cinemaBars = true, sharpness = 0.25f, vignette = 0.32f),
        V9ProFxPreset50("fx_moody_dark", "Moody Dark", "Cinema", exposure = -0.12f, contrast = 1.22f, saturation = 0.78f, vignette = 0.45f),
        V9ProFxPreset50("fx_hollywood", "Hollywood Warm", "Cinema", warmth = 0.18f, dreamyGlow = 0.20f, contrast = 1.12f, cinemaBars = true),
        V9ProFxPreset50("fx_matrix", "Matrix Green", "Cinema", tint = -0.28f, warmth = -0.15f, contrast = 1.25f, saturation = 0.85f),
        V9ProFxPreset50("fx_arctic", "Arctic Blue", "Cinema", warmth = -0.32f, exposure = 0.06f, contrast = 1.10f, vignette = 0.18f),
        V9ProFxPreset50("fx_golden_hour", "Golden Hour", "Cinema", warmth = 0.28f, brightness = 0.05f, dreamyGlow = 0.32f, saturation = 1.18f),
        V9ProFxPreset50("fx_noir_cinema", "Noir Cinema", "Cinema", cinemaBars = true, saturation = 0f, contrast = 1.38f, filmGrain = 0.30f, vignette = 0.48f),
        V9ProFxPreset50("fx_vhs_90s", "VHS 90s", "Retro", vhsAmount = 0.60f, filmGrain = 0.35f, saturation = 0.88f),
        V9ProFxPreset50("fx_old_film", "Old Film", "Retro", filmScratches = true, filmGrain = 0.55f, warmth = 0.16f, vignette = 0.42f),
        V9ProFxPreset50("fx_8mm", "8mm Reel", "Retro", filmScratches = true, filmGrain = 0.65f, contrast = 1.12f, warmth = 0.22f),
        V9ProFxPreset50("fx_kodak", "Kodak Warm", "Retro", warmth = 0.18f, filmGrain = 0.28f, contrast = 1.08f, saturation = 1.08f),
        V9ProFxPreset50("fx_sepia", "Sepia Tone", "Retro", saturation = 0.28f, warmth = 0.36f, filmGrain = 0.30f, vignette = 0.35f),
        V9ProFxPreset50("fx_polaroid", "Polaroid", "Retro", brightness = 0.06f, contrast = 0.94f, warmth = 0.12f, vignette = 0.25f),
        V9ProFxPreset50("fx_retro_fade", "Retro Fade", "Retro", contrast = 0.88f, saturation = 0.78f, filmGrain = 0.32f, warmth = 0.10f),
        V9ProFxPreset50("fx_camcorder", "Camcorder", "Retro", vhsAmount = 0.40f, rgbSplit = 0.20f, sharpness = 0.18f),
        V9ProFxPreset50("fx_vintage_dust", "Vintage Dust", "Retro", filmScratches = true, filmGrain = 0.45f, vignette = 0.36f),
        V9ProFxPreset50("fx_dream_glow", "Dreamy Glow", "Glow", dreamyGlow = 0.55f, brightness = 0.04f, contrast = 0.96f),
        V9ProFxPreset50("fx_soft_bloom", "Soft Bloom", "Glow", dreamyGlow = 0.35f, warmth = 0.08f),
        V9ProFxPreset50("fx_angelic", "Angelic", "Glow", dreamyGlow = 0.72f, exposure = 0.12f, saturation = 0.90f),
        V9ProFxPreset50("fx_halcyon", "Halcyon Mist", "Glow", dreamyGlow = 0.48f, warmth = 0.14f, vignette = 0.20f),
        V9ProFxPreset50("fx_starlight", "Starlight", "Glow", dreamyGlow = 0.40f, warmth = -0.14f, contrast = 1.15f),
        V9ProFxPreset50("fx_sunset_glow", "Sunset Glow", "Glow", dreamyGlow = 0.44f, warmth = 0.30f, tint = 0.10f),
        V9ProFxPreset50("fx_pastel_dream", "Pastel Dream", "Glow", dreamyGlow = 0.38f, brightness = 0.08f, saturation = 0.82f),
        V9ProFxPreset50("fx_ethereal", "Ethereal", "Glow", dreamyGlow = 0.60f, saturation = 1.08f, vignette = 0.24f),
        V9ProFxPreset50("fx_kaleido", "Kaleidoscope", "Distort", kaleidoscope = true, saturation = 1.18f),
        V9ProFxPreset50("fx_comic", "Comic Pop", "Distort", comicMode = true, saturation = 1.35f, contrast = 1.25f),
        V9ProFxPreset50("fx_comic_bw", "Manga Ink", "Distort", comicMode = true, saturation = 0f, contrast = 1.45f),
        V9ProFxPreset50("fx_pixel_low", "Pixel 8-Bit", "Distort", pixelate = 0.35f, contrast = 1.10f),
        V9ProFxPreset50("fx_pixel_heavy", "Mosaic Blur", "Distort", pixelate = 0.72f),
        V9ProFxPreset50("fx_xray", "X-Ray Invert", "Distort", invertXray = true, contrast = 1.15f),
        V9ProFxPreset50("fx_acid_xray", "Acid Invert", "Distort", invertXray = true, rgbSplit = 0.40f, saturation = 1.40f),
        V9ProFxPreset50("fx_rgb_heavy", "Split Prism", "Distort", rgbSplit = 0.85f, contrast = 1.12f),
        V9ProFxPreset50("fx_trippy", "Trippy Mirror", "Distort", kaleidoscope = true, rgbSplit = 0.35f, tint = 0.18f),
        V9ProFxPreset50("fx_bw_classic", "Classic B&W", "B&W", saturation = 0f, contrast = 1.18f),
        V9ProFxPreset50("fx_bw_crisp", "Crisp Mono", "B&W", saturation = 0f, contrast = 1.32f, sharpness = 0.35f),
        V9ProFxPreset50("fx_bw_soft", "Soft Silver", "B&W", saturation = 0f, contrast = 0.96f, dreamyGlow = 0.22f),
        V9ProFxPreset50("fx_bw_grain", "Tri-X 400", "B&W", saturation = 0f, contrast = 1.28f, filmGrain = 0.58f),
        V9ProFxPreset50("fx_bw_vintage", "1920s Silent", "B&W", saturation = 0f, filmScratches = true, filmGrain = 0.50f, vignette = 0.52f),
        V9ProFxPreset50("fx_bw_dramatic", "Dramatic Ink", "B&W", saturation = 0f, contrast = 1.48f, exposure = -0.06f, vignette = 0.40f),
        V9ProFxPreset50("fx_bw_cinema", "Silver Screen", "B&W", saturation = 0f, cinemaBars = true, contrast = 1.24f, filmGrain = 0.22f)
    )
}
