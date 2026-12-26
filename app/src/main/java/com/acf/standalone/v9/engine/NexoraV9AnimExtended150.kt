package com.acf.standalone.v9.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Extended 96 mathematically distinct animation presets complementing [NexoraV9AnimAndFxCatalog.ANIMATIONS_54]
 * to reach 150 unique, validated animations (TASK-0009 §8.2).
 *
 * Every entry defines an explicit motion curve across alpha, zoom, blur, rotation, and X/Y translation.
 */
internal data class AnimCurveDef(
    val preset: V9ClipAnimPreset,
    val eval: (p: Float, tSec: Float, pAll: Float) -> V9ClipAnimFrame
)

internal object NexoraV9AnimExtended150 {
    private val definitions: List<AnimCurveDef> = buildList {
        // === IN (+32) ===
        val inSpecs: List<Triple<String, String, (Float) -> V9ClipAnimFrame>> = listOf(
            Triple("in_elastic_zoom", "Elastic Zoom") { p -> val e = 1f - 2f.pow(-8f * p) * cos(p * 12f); V9ClipAnimFrame(zoom = 0.5f + 0.5f * e, alpha = p.coerceIn(0f, 1f)) },
            Triple("in_spring_up", "Spring Rise") { p -> val e = 1f - (1f - p).pow(3) * cos(p * 9f); V9ClipAnimFrame(tyPx = (1f - e) * 280f, alpha = (p * 1.4f).coerceIn(0f, 1f)) },
            Triple("in_spring_down", "Spring Drop") { p -> val e = 1f - (1f - p).pow(3) * cos(p * 9f); V9ClipAnimFrame(tyPx = -(1f - e) * 280f, alpha = (p * 1.4f).coerceIn(0f, 1f)) },
            Triple("in_spring_left", "Spring Left") { p -> val e = 1f - (1f - p).pow(3) * cos(p * 9f); V9ClipAnimFrame(txPx = (1f - e) * 280f, alpha = (p * 1.4f).coerceIn(0f, 1f)) },
            Triple("in_spring_right", "Spring Right") { p -> val e = 1f - (1f - p).pow(3) * cos(p * 9f); V9ClipAnimFrame(txPx = -(1f - e) * 280f, alpha = (p * 1.4f).coerceIn(0f, 1f)) },
            Triple("in_diag_tl", "Corner Enter TL") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = -240f * inv, tyPx = -240f * inv, zoom = 0.72f + 0.28f * p, alpha = p) },
            Triple("in_diag_tr", "Corner Enter TR") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = 240f * inv, tyPx = -240f * inv, zoom = 0.72f + 0.28f * p, alpha = p) },
            Triple("in_diag_bl", "Corner Enter BL") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = -240f * inv, tyPx = 240f * inv, zoom = 0.72f + 0.28f * p, alpha = p) },
            Triple("in_diag_br", "Corner Enter BR") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = 240f * inv, tyPx = 240f * inv, zoom = 0.72f + 0.28f * p, alpha = p) },
            Triple("in_spiral_cw", "Spiral CW In") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(rotDeg = -360f * inv, zoom = 0.25f + 0.75f * p, alpha = p) },
            Triple("in_spiral_ccw", "Spiral CCW In") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(rotDeg = 360f * inv, zoom = 0.25f + 0.75f * p, alpha = p) },
            Triple("in_tilt_snap_l", "Tilt Snap L") { p -> val inv = (1f - p).pow(3); V9ClipAnimFrame(rotDeg = -28f * inv, txPx = -120f * inv, zoom = 1.15f - 0.15f * p) },
            Triple("in_tilt_snap_r", "Tilt Snap R") { p -> val inv = (1f - p).pow(3); V9ClipAnimFrame(rotDeg = 28f * inv, txPx = 120f * inv, zoom = 1.15f - 0.15f * p) },
            Triple("in_whip_l", "Whip Enter L") { p -> val inv = (1f - p).pow(4); V9ClipAnimFrame(txPx = 420f * inv, blur = inv * 0.8f, alpha = 0.4f + 0.6f * p) },
            Triple("in_whip_r", "Whip Enter R") { p -> val inv = (1f - p).pow(4); V9ClipAnimFrame(txPx = -420f * inv, blur = inv * 0.8f, alpha = 0.4f + 0.6f * p) },
            Triple("in_whip_u", "Whip Enter Up") { p -> val inv = (1f - p).pow(4); V9ClipAnimFrame(tyPx = 420f * inv, blur = inv * 0.8f, alpha = 0.4f + 0.6f * p) },
            Triple("in_whip_d", "Whip Enter Down") { p -> val inv = (1f - p).pow(4); V9ClipAnimFrame(tyPx = -420f * inv, blur = inv * 0.8f, alpha = 0.4f + 0.6f * p) },
            Triple("in_stomp_slam", "Stomp Slam") { p -> val z = if (p < 0.6f) 2.1f - (p / 0.6f) * 1.18f else 0.92f + ((p - 0.6f) / 0.4f) * 0.08f; V9ClipAnimFrame(zoom = z, tyPx = if (p in 0.55f..0.75f) sin(p * 60f) * 16f else 0f) },
            Triple("in_soft_rise", "Soft Mist Rise") { p -> val e = 1f - (1f - p).pow(2); V9ClipAnimFrame(tyPx = 64f * (1f - e), alpha = e * e, blur = (1f - e) * 0.5f) },
            Triple("in_soft_drop", "Soft Mist Drop") { p -> val e = 1f - (1f - p).pow(2); V9ClipAnimFrame(tyPx = -64f * (1f - e), alpha = e * e, blur = (1f - e) * 0.5f) },
            Triple("in_micro_zoom", "Micro Zoom In") { p -> V9ClipAnimFrame(zoom = 0.88f + 0.12f * (1f - (1f - p).pow(2)), alpha = p) },
            Triple("in_macro_zoom", "Macro Zoom In") { p -> V9ClipAnimFrame(zoom = 1.9f - 0.9f * (1f - (1f - p).pow(3)), blur = (1f - p) * 0.6f) },
            Triple("in_pendulum_drop", "Pendulum Drop") { p -> val inv = 1f - p; V9ClipAnimFrame(tyPx = -200f * inv * inv, rotDeg = 22f * sin(p * PI.toFloat() * 3f) * inv, alpha = p) },
            Triple("in_tremor_fade", "Tremor Fade In") { p -> val inv = 1f - p; V9ClipAnimFrame(txPx = sin(p * 55f) * 18f * inv, alpha = p) },
            Triple("in_focus_pull", "Focus Pull In") { p -> val inv = 1f - p; V9ClipAnimFrame(zoom = 1.12f - 0.12f * p, blur = inv * inv * 0.95f) },
            Triple("in_overshoot_l", "Overshoot Left") { p -> val s = sin(p * PI.toFloat() * 1.3f) * (1f - p); V9ClipAnimFrame(txPx = 220f * (1f - p) - 45f * s) },
            Triple("in_overshoot_r", "Overshoot Right") { p -> val s = sin(p * PI.toFloat() * 1.3f) * (1f - p); V9ClipAnimFrame(txPx = -220f * (1f - p) + 45f * s) },
            Triple("in_double_pop", "Double Pop In") { p -> val z = 0.5f + 0.5f * p + 0.16f * abs(sin(p * PI.toFloat() * 2f)) * (1f - p); V9ClipAnimFrame(zoom = z, alpha = (p * 1.8f).coerceIn(0f, 1f)) },
            Triple("in_spin_drop", "Spin Drop In") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(tyPx = -260f * inv, rotDeg = -90f * inv, alpha = p) },
            Triple("in_spin_rise", "Spin Rise In") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(tyPx = 260f * inv, rotDeg = 90f * inv, alpha = p) },
            Triple("in_roll_left", "Roll Enter L") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = -300f * inv, rotDeg = -135f * inv, alpha = p) },
            Triple("in_roll_right", "Roll Enter R") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = 300f * inv, rotDeg = 135f * inv, alpha = p) }
        )
        inSpecs.forEach { (id, label, fn) ->
            add(AnimCurveDef(V9ClipAnimPreset(id, label, "In")) { p, _, _ -> fn(p) })
        }

        // === OUT (+32) ===
        val outSpecs: List<Triple<String, String, (Float) -> V9ClipAnimFrame>> = listOf(
            Triple("out_elastic_zoom", "Elastic Out") { p -> val e = 1f - 2f.pow(-8f * p) * cos(p * 12f); V9ClipAnimFrame(zoom = 0.45f + 0.55f * e, alpha = p) },
            Triple("out_spring_down", "Spring Fall") { p -> val inv = 1f - p; V9ClipAnimFrame(tyPx = inv * inv * 300f, rotDeg = inv * 6f, alpha = p) },
            Triple("out_spring_up", "Spring Launch") { p -> val inv = 1f - p; V9ClipAnimFrame(tyPx = -inv * inv * 300f, rotDeg = -inv * 6f, alpha = p) },
            Triple("out_spring_left", "Spring Fling L") { p -> val inv = 1f - p; V9ClipAnimFrame(txPx = -inv * inv * 310f, rotDeg = -inv * 8f, alpha = p) },
            Triple("out_spring_right", "Spring Fling R") { p -> val inv = 1f - p; V9ClipAnimFrame(txPx = inv * inv * 310f, rotDeg = inv * 8f, alpha = p) },
            Triple("out_diag_tl", "Corner Exit TL") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = -240f * inv, tyPx = -240f * inv, zoom = 0.7f + 0.3f * p, alpha = p) },
            Triple("out_diag_tr", "Corner Exit TR") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = 240f * inv, tyPx = -240f * inv, zoom = 0.7f + 0.3f * p, alpha = p) },
            Triple("out_diag_bl", "Corner Exit BL") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = -240f * inv, tyPx = 240f * inv, zoom = 0.7f + 0.3f * p, alpha = p) },
            Triple("out_diag_br", "Corner Exit BR") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = 240f * inv, tyPx = 240f * inv, zoom = 0.7f + 0.3f * p, alpha = p) },
            Triple("out_spiral_cw", "Spiral CW Out") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(rotDeg = 360f * inv, zoom = 0.2f + 0.8f * p, alpha = p) },
            Triple("out_spiral_ccw", "Spiral CCW Out") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(rotDeg = -360f * inv, zoom = 0.2f + 0.8f * p, alpha = p) },
            Triple("out_tilt_away_l", "Tilt Away L") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(rotDeg = -30f * inv, txPx = -140f * inv, alpha = p) },
            Triple("out_tilt_away_r", "Tilt Away R") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(rotDeg = 30f * inv, txPx = 140f * inv, alpha = p) },
            Triple("out_whip_l", "Whip Exit L") { p -> val inv = (1f - p).pow(4); V9ClipAnimFrame(txPx = -440f * inv, blur = inv * 0.85f, alpha = p) },
            Triple("out_whip_r", "Whip Exit R") { p -> val inv = (1f - p).pow(4); V9ClipAnimFrame(txPx = 440f * inv, blur = inv * 0.85f, alpha = p) },
            Triple("out_whip_u", "Whip Exit Up") { p -> val inv = (1f - p).pow(4); V9ClipAnimFrame(tyPx = -440f * inv, blur = inv * 0.85f, alpha = p) },
            Triple("out_whip_d", "Whip Exit Down") { p -> val inv = (1f - p).pow(4); V9ClipAnimFrame(tyPx = 440f * inv, blur = inv * 0.85f, alpha = p) },
            Triple("out_zoom_burst", "Zoom Burst Out") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(zoom = 1f + inv * 1.4f, alpha = p * p, blur = inv * 0.7f) },
            Triple("out_soft_sink", "Soft Mist Sink") { p -> val inv = 1f - p; V9ClipAnimFrame(tyPx = 70f * inv, alpha = p * p, blur = inv * 0.55f) },
            Triple("out_soft_float", "Soft Mist Float") { p -> val inv = 1f - p; V9ClipAnimFrame(tyPx = -70f * inv, alpha = p * p, blur = inv * 0.55f) },
            Triple("out_micro_shrink", "Micro Shrink") { p -> V9ClipAnimFrame(zoom = 0.84f + 0.16f * p, alpha = p) },
            Triple("out_deep_vanish", "Deep Vanish") { p -> val sq = p * p; V9ClipAnimFrame(zoom = 0.1f + 0.9f * sq, alpha = sq, blur = (1f - p) * 0.65f) },
            Triple("out_pendulum_fall", "Pendulum Fall") { p -> val inv = 1f - p; V9ClipAnimFrame(tyPx = 220f * inv * inv, rotDeg = -25f * sin(p * PI.toFloat() * 3f) * inv, alpha = p) },
            Triple("out_tremor_fade", "Tremor Fade Out") { p -> val inv = 1f - p; V9ClipAnimFrame(txPx = sin(p * 55f) * 20f * inv, alpha = p) },
            Triple("out_focus_blur", "Focus Blur Out") { p -> val inv = 1f - p; V9ClipAnimFrame(zoom = 1f + 0.14f * inv, blur = inv * 0.98f, alpha = 0.25f + 0.75f * p) },
            Triple("out_roll_left", "Roll Exit L") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = -320f * inv, rotDeg = -150f * inv, alpha = p) },
            Triple("out_roll_right", "Roll Exit R") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(txPx = 320f * inv, rotDeg = 150f * inv, alpha = p) },
            Triple("out_spin_sink", "Spin Sink Out") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(tyPx = 280f * inv, rotDeg = 100f * inv, alpha = p) },
            Triple("out_spin_lift", "Spin Lift Out") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(tyPx = -280f * inv, rotDeg = -100f * inv, alpha = p) },
            Triple("out_gravity_tilt", "Gravity Tilt") { p -> val inv = (1f - p).pow(2); V9ClipAnimFrame(tyPx = 340f * inv, rotDeg = 38f * inv, alpha = p) },
            Triple("out_bounce_away", "Bounce Away") { p -> val inv = 1f - p; V9ClipAnimFrame(zoom = 0.4f + 0.6f * p + 0.12f * abs(sin(p * PI.toFloat() * 3f)) * inv, alpha = p) },
            Triple("out_quick_cut", "Quick Dip Out") { p -> V9ClipAnimFrame(alpha = if (p < 0.25f) p * 4f else 1f, zoom = 0.92f + 0.08f * p) }
        )
        outSpecs.forEach { (id, label, fn) ->
            add(AnimCurveDef(V9ClipAnimPreset(id, label, "Out")) { p, _, _ -> fn(p) })
        }

        // === COMBO (+32) ===
        val comboSpecs: List<Triple<String, String, (Float, Float) -> V9ClipAnimFrame>> = listOf(
            Triple("cb_lissajous", "Lissajous Drift") { t, _ -> V9ClipAnimFrame(zoom = 1.12f, txPx = 22f * sin(t * 2f), tyPx = 14f * sin(t * 3f)) },
            Triple("cb_figure8", "Figure-8 Flow") { t, _ -> V9ClipAnimFrame(zoom = 1.14f, txPx = 26f * sin(t * 1.8f), tyPx = 15f * sin(t * 3.6f)) },
            Triple("cb_kb_diag_tl", "Ken Burns TL") { _, a -> V9ClipAnimFrame(zoom = 1.05f + 0.22f * a, txPx = 32f * a, tyPx = 22f * a) },
            Triple("cb_kb_diag_tr", "Ken Burns TR") { _, a -> V9ClipAnimFrame(zoom = 1.05f + 0.22f * a, txPx = -32f * a, tyPx = 22f * a) },
            Triple("cb_kb_diag_bl", "Ken Burns BL") { _, a -> V9ClipAnimFrame(zoom = 1.05f + 0.22f * a, txPx = 32f * a, tyPx = -22f * a) },
            Triple("cb_kb_diag_br", "Ken Burns BR") { _, a -> V9ClipAnimFrame(zoom = 1.05f + 0.22f * a, txPx = -32f * a, tyPx = -22f * a) },
            Triple("cb_dolly_in", "Cinema Dolly In") { _, a -> val e = a * a * (3f - 2f * a); V9ClipAnimFrame(zoom = 1.02f + 0.30f * e) },
            Triple("cb_dolly_out", "Cinema Dolly Out") { _, a -> val e = a * a * (3f - 2f * a); V9ClipAnimFrame(zoom = 1.32f - 0.30f * e) },
            Triple("cb_dutch_sway_l", "Dutch Sway L") { t, a -> V9ClipAnimFrame(zoom = 1.15f, rotDeg = -5f + 3f * sin(t * 1.5f), txPx = 12f * (a - 0.5f)) },
            Triple("cb_dutch_sway_r", "Dutch Sway R") { t, a -> V9ClipAnimFrame(zoom = 1.15f, rotDeg = 5f - 3f * sin(t * 1.5f), txPx = -12f * (a - 0.5f)) },
            Triple("cb_handheld_soft", "Handheld Soft") { t, _ -> V9ClipAnimFrame(zoom = 1.06f, txPx = 6f * sin(t * 3.1f), tyPx = 5f * cos(t * 2.7f), rotDeg = 0.9f * sin(t * 1.9f)) },
            Triple("cb_handheld_raw", "Handheld Action") { t, _ -> V9ClipAnimFrame(zoom = 1.10f, txPx = 12f * sin(t * 9.5f), tyPx = 9f * cos(t * 8.2f), rotDeg = 2.2f * sin(t * 6.4f)) },
            Triple("cb_double_beat", "Double Beat Hit") { t, _ -> V9ClipAnimFrame(zoom = 1.02f + 0.14f * (sin(t * 6.28f).coerceAtLeast(0f).pow(3))) },
            Triple("cb_slow_breathe", "Slow Breathe") { t, _ -> V9ClipAnimFrame(zoom = 1.03f + 0.06f * sin(t * 1.1f), alpha = 0.92f + 0.08f * cos(t * 1.1f)) },
            Triple("cb_spiral_drift", "Spiral Drift") { t, a -> V9ClipAnimFrame(zoom = 1.08f + 0.12f * a, rotDeg = 6f * sin(t * 1.4f), txPx = 10f * cos(t * 1.4f), tyPx = 10f * sin(t * 1.4f)) },
            Triple("cb_crane_up", "Crane Shot Up") { _, a -> V9ClipAnimFrame(zoom = 1.18f - 0.08f * a, tyPx = 46f - 92f * a) },
            Triple("cb_crane_down", "Crane Shot Down") { _, a -> V9ClipAnimFrame(zoom = 1.10f + 0.08f * a, tyPx = -46f + 92f * a) },
            Triple("cb_hover_bounce", "Hover Bounce") { t, _ -> V9ClipAnimFrame(zoom = 1.06f, tyPx = -20f * abs(sin(t * 3.5f))) },
            Triple("cb_sway_fast", "Fast Sway") { t, _ -> V9ClipAnimFrame(zoom = 1.12f, txPx = 28f * sin(t * 4.8f), rotDeg = 2.8f * sin(t * 4.8f)) },
            Triple("cb_sway_slow", "Calm Sway") { t, _ -> V9ClipAnimFrame(zoom = 1.09f, txPx = 18f * sin(t * 1.3f), rotDeg = 1.6f * sin(t * 1.3f)) },
            Triple("cb_pulse_rot", "Pulse Rotate") { t, _ -> V9ClipAnimFrame(zoom = 1.05f + 0.07f * sin(t * 3.8f), rotDeg = 4f * cos(t * 3.8f)) },
            Triple("cb_tremor_cam", "Camera Tremor") { t, _ -> V9ClipAnimFrame(zoom = 1.08f, txPx = 7f * sin(t * 28f), tyPx = 6f * cos(t * 31f)) },
            Triple("cb_wave_pan", "Wave Pan") { t, a -> V9ClipAnimFrame(zoom = 1.16f, txPx = -42f + 84f * a, tyPx = 14f * sin(t * 3.2f)) },
            Triple("cb_arc_left", "Arc Left") { _, a -> val r = a * PI.toFloat(); V9ClipAnimFrame(zoom = 1.16f, txPx = -36f * cos(r), tyPx = -22f * sin(r)) },
            Triple("cb_arc_right", "Arc Right") { _, a -> val r = a * PI.toFloat(); V9ClipAnimFrame(zoom = 1.16f, txPx = 36f * cos(r), tyPx = -22f * sin(r)) },
            Triple("cb_stutter_zoom", "Stutter Zoom") { t, a -> val step = (t * 4f).toInt() / 4f; V9ClipAnimFrame(zoom = 1.0f + 0.18f * a + 0.04f * sin(step * 12f)) },
            Triple("cb_blur_pulse", "Blur Pulse") { t, _ -> V9ClipAnimFrame(zoom = 1.04f + 0.05f * sin(t * 3f), blur = 0.28f * abs(sin(t * 3f))) },
            Triple("cb_vignette_breathe", "Mood Breathe") { t, _ -> V9ClipAnimFrame(zoom = 1.08f + 0.03f * sin(t * 1.8f), alpha = 0.85f + 0.15f * cos(t * 1.8f)) },
            Triple("cb_whip_pingpong", "Whip PingPong") { t, _ -> V9ClipAnimFrame(zoom = 1.18f, txPx = 44f * sin(t * 2.5f).pow(3)) },
            Triple("cb_orbit_fast", "Orbit Fast") { t, _ -> V9ClipAnimFrame(zoom = 1.15f, txPx = 22f * cos(t * 4.2f), tyPx = 22f * sin(t * 4.2f)) },
            Triple("cb_rock_tilt", "Rocking Tilt") { t, _ -> V9ClipAnimFrame(zoom = 1.11f, rotDeg = 7f * sin(t * 2.6f), tyPx = 8f * abs(sin(t * 2.6f))) },
            Triple("cb_micro_drift", "Subtle Drift") { _, a -> V9ClipAnimFrame(zoom = 1.04f + 0.06f * a, txPx = -12f + 24f * a, rotDeg = -1.2f + 2.4f * a) }
        )
        comboSpecs.forEach { (id, label, fn) ->
            add(AnimCurveDef(V9ClipAnimPreset(id, label, "Combo")) { _, tSec, pAll -> fn(tSec, pAll) })
        }
    }

    val PRESETS: List<V9ClipAnimPreset> = definitions.map { it.preset }
    private val map: Map<String, AnimCurveDef> = definitions.associateBy { it.preset.id }

    fun evaluateIfExtended(
        animId: String,
        mode: String,
        pIn: Float,
        pOut: Float,
        tSec: Float,
        pAll: Float
    ): V9ClipAnimFrame? {
        val def = map[animId] ?: return null
        val p = if (mode.equals("Out", true)) pOut else pIn
        return def.eval(p, tSec, pAll)
    }
}
