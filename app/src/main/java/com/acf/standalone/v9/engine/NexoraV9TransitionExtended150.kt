package com.acf.standalone.v9.engine

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Extended 100 distinct transition presets complementing [NexoraV9TransitionCatalog.presets]
 * to reach 150 unique, validated transitions (TASK-0009 §8.4).
 */
internal data class TrCurveDef(
    val preset: NexoraTransitionPreset,
    val eval: (trP: Float, playheadMs: Long) -> NexoraTransitionFrame
)

internal object NexoraV9TransitionExtended150 {
    private val definitions: List<TrCurveDef> = buildList {
        val specs: List<Triple<String, Pair<String, String>, (Float, Long) -> NexoraTransitionFrame>> = listOf(
            // === Basic / Dissolve (+15) ===
            Triple("tr_b_slow_dip", "Slow Dip Dark" to "Basic") { p, _ -> val w = sin(p * 3.14159f).pow(2); NexoraTransitionFrame(exposureBoost = -1.2f * w, alpha = 0.4f + 0.6f * p) },
            Triple("tr_b_warm_dip", "Warm Dip" to "Basic") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(exposureBoost = 0.65f * w, vignetteBoost = 0.45f * w) },
            Triple("tr_b_soft_ease", "Cubic Ease Fade" to "Basic") { p, _ -> val e = p * p * (3f - 2f * p); NexoraTransitionFrame(alpha = 0.08f + 0.92f * e) },
            Triple("tr_b_quick_cut", "Snap Fade" to "Basic") { p, _ -> NexoraTransitionFrame(alpha = if (p < 0.3f) 0.25f else p) },
            Triple("tr_b_velvet", "Velvet Dissolve" to "Basic") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(alpha = p, vignetteBoost = 0.32f * w) },
            Triple("tr_b_veil_dark", "Shadow Veil" to "Basic") { p, _ -> NexoraTransitionFrame(alpha = p.pow(1.6f), exposureBoost = -0.45f * (1f - p)) },
            Triple("tr_b_veil_light", "Light Veil" to "Basic") { p, _ -> NexoraTransitionFrame(alpha = p.pow(0.7f), exposureBoost = 0.75f * (1f - p)) },
            Triple("tr_b_flash_dim", "Flash & Dim" to "Basic") { p, _ -> NexoraTransitionFrame(exposureBoost = if (p < 0.5f) 1.0f * (1f - p * 2f) else -0.7f * ((p - 0.5f) * 2f)) },
            Triple("tr_b_dim_flash", "Dim & Flash" to "Basic") { p, _ -> NexoraTransitionFrame(exposureBoost = if (p < 0.5f) -0.7f * (1f - p * 2f) else 1.1f * ((p - 0.5f) * 2f)) },
            Triple("tr_b_double_dip", "Double Dip" to "Basic") { p, _ -> val w = abs(sin(p * 6.283f)); NexoraTransitionFrame(exposureBoost = -0.8f * w) },
            Triple("tr_b_crisp_fade", "Crisp Fade" to "Basic") { p, _ -> NexoraTransitionFrame(alpha = 0.5f + 0.5f * p, scale = 0.96f + 0.04f * p) },
            Triple("tr_b_deep_fade", "Deep Fade" to "Basic") { p, _ -> NexoraTransitionFrame(alpha = p * p, vignetteBoost = 0.7f * (1f - p)) },
            Triple("tr_b_silk_in", "Silk In" to "Basic") { p, _ -> val e = 1f - (1f - p).pow(3); NexoraTransitionFrame(alpha = e, scale = 1.04f - 0.04f * e) },
            Triple("tr_b_horizon", "Horizon Dim" to "Basic") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(vignetteBoost = 0.9f * w, scale = 1f + 0.03f * w) },
            Triple("tr_b_fade_pop", "Fade Pop" to "Basic") { p, _ -> NexoraTransitionFrame(alpha = p, scale = 1.12f - 0.12f * p) },

            // === Slide / Wipe (+20) ===
            Triple("tr_s_slide_up", "Slide Up" to "Slide") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(shiftX = 0f, scale = 1f + 0.18f * e, alpha = 0.5f + 0.5f * p) },
            Triple("tr_s_push_l2", "Heavy Push L" to "Slide") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(shiftX = 1.1f * e, scale = 1f + 0.08f * e) },
            Triple("tr_s_push_r2", "Heavy Push R" to "Slide") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(shiftX = -1.1f * e, scale = 1f + 0.08f * e) },
            Triple("tr_s_glide_l", "Glide Left" to "Slide") { p, _ -> val e = 1f - p; NexoraTransitionFrame(shiftX = 0.42f * e, alpha = 0.45f + 0.55f * p) },
            Triple("tr_s_glide_r", "Glide Right" to "Slide") { p, _ -> val e = 1f - p; NexoraTransitionFrame(shiftX = -0.42f * e, alpha = 0.45f + 0.55f * p) },
            Triple("tr_s_snap_l", "Snap Left" to "Slide") { p, _ -> val e = (1f - p).pow(4); NexoraTransitionFrame(shiftX = 0.85f * e, shakeBoost = 0.25f * e) },
            Triple("tr_s_snap_r", "Snap Right" to "Slide") { p, _ -> val e = (1f - p).pow(4); NexoraTransitionFrame(shiftX = -0.85f * e, shakeBoost = 0.25f * e) },
            Triple("tr_s_drift_l", "Slow Drift L" to "Slide") { p, _ -> val e = 1f - p; NexoraTransitionFrame(shiftX = 0.28f * e, scale = 1.06f - 0.06f * p) },
            Triple("tr_s_drift_r", "Slow Drift R" to "Slide") { p, _ -> val e = 1f - p; NexoraTransitionFrame(shiftX = -0.28f * e, scale = 1.06f - 0.06f * p) },
            Triple("tr_s_spring_l", "Spring Slide L" to "Slide") { p, _ -> val e = (1f - p) * cos(p * 9f); NexoraTransitionFrame(shiftX = 0.5f * e) },
            Triple("tr_s_spring_r", "Spring Slide R" to "Slide") { p, _ -> val e = (1f - p) * cos(p * 9f); NexoraTransitionFrame(shiftX = -0.5f * e) },
            Triple("tr_s_whip_l2", "Turbo Whip L" to "Slide") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(shiftX = 1.25f * e, rgbSplitBoost = 0.72f * e) },
            Triple("tr_s_whip_r2", "Turbo Whip R" to "Slide") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(shiftX = -1.25f * e, rgbSplitBoost = 0.72f * e) },
            Triple("tr_s_slam_l", "Slam Left" to "Slide") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(shiftX = 0.9f * e, rotationDeg = -6f * e, shakeBoost = 0.35f * e) },
            Triple("tr_s_slam_r", "Slam Right" to "Slide") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(shiftX = -0.9f * e, rotationDeg = 6f * e, shakeBoost = 0.35f * e) },
            Triple("tr_s_wave_l", "Wave Slide L" to "Slide") { p, _ -> val e = 1f - p; NexoraTransitionFrame(shiftX = 0.6f * e + 0.08f * sin(p * 12f) * e) },
            Triple("tr_s_wave_r", "Wave Slide R" to "Slide") { p, _ -> val e = 1f - p; NexoraTransitionFrame(shiftX = -0.6f * e - 0.08f * sin(p * 12f) * e) },
            Triple("tr_s_cinema_l", "Cinema Pan L" to "Slide") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(shiftX = 0.65f * e, vignetteBoost = 0.45f * e) },
            Triple("tr_s_cinema_r", "Cinema Pan R" to "Slide") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(shiftX = -0.65f * e, vignetteBoost = 0.45f * e) },
            Triple("tr_s_bounce_push", "Bounce Push" to "Slide") { p, _ -> val e = 1f - p; NexoraTransitionFrame(shiftX = 0.45f * e, scale = 1f + 0.14f * abs(sin(p * 6.28f)) * e) },

            // === Zoom (+15) ===
            Triple("tr_z_dolly_fast", "Fast Dolly Zoom" to "Zoom") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(scale = 0.55f + 0.45f * p, vignetteBoost = 0.5f * e) },
            Triple("tr_z_crash_in", "Crash Zoom In" to "Zoom") { p, _ -> val e = (1f - p).pow(4); NexoraTransitionFrame(scale = 2.4f - 1.4f * p, shakeBoost = 0.6f * e) },
            Triple("tr_z_crash_out", "Crash Zoom Out" to "Zoom") { p, _ -> val e = (1f - p).pow(4); NexoraTransitionFrame(scale = 0.3f + 0.7f * p, shakeBoost = 0.5f * e) },
            Triple("tr_z_elastic_in", "Elastic Zoom In" to "Zoom") { p, _ -> val e = 2f.pow(-7f * p) * cos(p * 10f); NexoraTransitionFrame(scale = 1f - 0.38f * e) },
            Triple("tr_z_elastic_out", "Elastic Zoom Out" to "Zoom") { p, _ -> val e = 2f.pow(-7f * p) * cos(p * 10f); NexoraTransitionFrame(scale = 1f + 0.45f * e) },
            Triple("tr_z_double_hit", "Double Zoom Hit" to "Zoom") { p, _ -> val e = 1f - p; NexoraTransitionFrame(scale = 1f + 0.34f * abs(sin(p * 6.28f)) * e) },
            Triple("tr_z_warp_in", "Warp Zoom In" to "Zoom") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(scale = 0.6f + 0.4f * p, rgbSplitBoost = 0.48f * w) },
            Triple("tr_z_warp_out", "Warp Zoom Out" to "Zoom") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(scale = 1.6f - 0.6f * p, rgbSplitBoost = 0.48f * w) },
            Triple("tr_z_micro_pop", "Micro Zoom Pop" to "Zoom") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(scale = 1f + 0.14f * w) },
            Triple("tr_z_macro_pop", "Macro Zoom Pop" to "Zoom") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(scale = 1f + 0.58f * w, exposureBoost = 0.35f * w) },
            Triple("tr_z_spiral_in", "Spiral Zoom In" to "Zoom") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(scale = 0.52f + 0.48f * p, rotationDeg = 120f * e) },
            Triple("tr_z_spiral_out", "Spiral Zoom Out" to "Zoom") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(scale = 1.72f - 0.72f * p, rotationDeg = -120f * e) },
            Triple("tr_z_lens_breathe", "Lens Breathe" to "Zoom") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(scale = 0.88f + 0.24f * w, vignetteBoost = 0.38f * w) },
            Triple("tr_z_bounce_in", "Bounce Zoom In" to "Zoom") { p, _ -> val e = 1f - p; NexoraTransitionFrame(scale = 0.64f + 0.36f * p + 0.18f * abs(sin(p * 9f)) * e) },
            Triple("tr_z_tunnel", "Tunnel Dive" to "Zoom") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(scale = 2.1f - 1.1f * p, vignetteBoost = 0.92f * e, exposureBoost = -0.35f * e) },

            // === Light (+15) ===
            Triple("tr_l_flash_soft", "Soft Flash" to "Light") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(exposureBoost = 0.75f * w) },
            Triple("tr_l_flash_hard", "Hard Flash" to "Light") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(exposureBoost = 2.1f * e, alpha = 0.6f + 0.4f * p) },
            Triple("tr_l_flare_burn", "Solar Burn" to "Light") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(exposureBoost = 1.3f * w, vignetteBoost = 0.42f * w, scale = 1f + 0.08f * w) },
            Triple("tr_l_double_flash", "Double Flash" to "Light") { p, _ -> val w = abs(sin(p * 6.283f)); NexoraTransitionFrame(exposureBoost = 1.15f * w) },
            Triple("tr_l_triple_strobe", "Triple Strobe" to "Light") { p, _ -> val w = abs(sin(p * 9.424f)); NexoraTransitionFrame(exposureBoost = 1.05f * w) },
            Triple("tr_l_shutter_blink", "Shutter Blink" to "Light") { p, _ -> NexoraTransitionFrame(exposureBoost = if (p < 0.2f || p > 0.8f) 0f else -1.5f) },
            Triple("tr_l_paparazzi", "Paparazzi" to "Light") { p, t -> NexoraTransitionFrame(exposureBoost = if ((t / 30L) % 2L == 0L) 1.5f * (1f - p) else 0.1f) },
            Triple("tr_l_aura_pop", "Aura Pop" to "Light") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(exposureBoost = 0.65f * w, scale = 1f + 0.22f * w) },
            Triple("tr_l_glow_sweep", "Glow Sweep" to "Light") { p, _ -> val e = 1f - p; NexoraTransitionFrame(exposureBoost = 0.95f * e, shiftX = 0.22f * e) },
            Triple("tr_l_neon_flash", "Neon Flash" to "Light") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(exposureBoost = 0.9f * w, rgbSplitBoost = 0.68f * w) },
            Triple("tr_l_prism_burn", "Prism Burn" to "Light") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(exposureBoost = 0.7f * w, rgbSplitBoost = 0.95f * w) },
            Triple("tr_l_dark_pulse", "Dark Pulse" to "Light") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(exposureBoost = -1.1f * w, vignetteBoost = 0.85f * w) },
            Triple("tr_l_warm_glow", "Amber Flash" to "Light") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(exposureBoost = 0.8f * w, rgbSplitBoost = 0.18f * w, vignetteBoost = 0.35f * w) },
            Triple("tr_l_sunburst", "Sunburst" to "Light") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(exposureBoost = 1.65f * e, scale = 1.24f - 0.24f * p) },
            Triple("tr_l_fade_burst", "Fade Burst" to "Light") { p, _ -> val e = 1f - p; NexoraTransitionFrame(alpha = p, exposureBoost = 1.35f * e) },

            // === Glitch (+15) ===
            Triple("tr_g_rgb_slam", "RGB Slam" to "Glitch") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(rgbSplitBoost = 1.3f * e, scale = 1f + 0.18f * e, shakeBoost = 0.5f * e) },
            Triple("tr_g_tape_rip", "Tape Rip" to "Glitch") { p, t -> val j = ((t % 7) - 3) * 0.03f; NexoraTransitionFrame(vhsBoost = 1.2f * (1f - p), shiftX = j) },
            Triple("tr_g_signal_drop", "Signal Drop" to "Glitch") { p, t -> val drop = if ((t / 35L) % 2L == 0L) 0.45f else 1f; NexoraTransitionFrame(alpha = drop, vhsBoost = (1f - p)) },
            Triple("tr_g_cyber_flick", "Cyber Flicker" to "Glitch") { p, t -> val f = if ((t / 25L) % 3L == 0L) 1.1f else 0.2f; NexoraTransitionFrame(rgbSplitBoost = f * (1f - p)) },
            Triple("tr_g_jitter_x", "Jitter X" to "Glitch") { p, t -> val j = sin(t * 0.4f) * 0.14f * (1f - p); NexoraTransitionFrame(shiftX = j, rgbSplitBoost = 0.65f * (1f - p)) },
            Triple("tr_g_rgb_wave", "RGB Wave" to "Glitch") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(rgbSplitBoost = 1.0f * w, shiftX = 0.15f * sin(p * 12f)) },
            Triple("tr_g_vhs_zoom", "VHS Zoom" to "Glitch") { p, _ -> val e = 1f - p; NexoraTransitionFrame(vhsBoost = e, scale = 1.26f - 0.26f * p) },
            Triple("tr_g_vhs_spin", "VHS Spin" to "Glitch") { p, _ -> val e = 1f - p; NexoraTransitionFrame(vhsBoost = e, rotationDeg = 18f * e) },
            Triple("tr_g_chroma_pop", "Chroma Pop" to "Glitch") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(rgbSplitBoost = 1.2f * w, exposureBoost = 0.5f * w) },
            Triple("tr_g_broken_tv", "Broken TV" to "Glitch") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(vhsBoost = 1.3f * e, exposureBoost = -0.4f * e, shakeBoost = 0.65f * e) },
            Triple("tr_g_split_l", "Split Glitch L" to "Glitch") { p, _ -> val e = 1f - p; NexoraTransitionFrame(shiftX = -0.34f * e, rgbSplitBoost = 0.9f * e) },
            Triple("tr_g_split_r", "Split Glitch R" to "Glitch") { p, _ -> val e = 1f - p; NexoraTransitionFrame(shiftX = 0.34f * e, rgbSplitBoost = 0.9f * e) },
            Triple("tr_g_buzz_cut", "Buzz Cut" to "Glitch") { p, t -> NexoraTransitionFrame(shakeBoost = 0.9f * (1f - p), vhsBoost = 0.7f * (1f - p), shiftX = ((t % 3) - 1) * 0.05f) },
            Triple("tr_g_analog_roll", "Analog Roll" to "Glitch") { p, _ -> val e = 1f - p; NexoraTransitionFrame(vhsBoost = 0.85f * e, rotationDeg = -10f * e, rgbSplitBoost = 0.45f * e) },
            Triple("tr_g_prism_shake", "Prism Shake" to "Glitch") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(rgbSplitBoost = 1.05f * w, shakeBoost = 0.72f * w) },

            // === Spin / Camera (+20) ===
            Triple("tr_r_spin180_cw", "Spin 180 CW" to "Spin") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(rotationDeg = 180f * e, scale = 1f + 0.32f * e) },
            Triple("tr_r_spin180_ccw", "Spin 180 CCW" to "Spin") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(rotationDeg = -180f * e, scale = 1f + 0.32f * e) },
            Triple("tr_r_spin360_cw", "Spin 360 CW" to "Spin") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(rotationDeg = 360f * e, alpha = 0.35f + 0.65f * p) },
            Triple("tr_r_spin360_ccw", "Spin 360 CCW" to "Spin") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(rotationDeg = -360f * e, alpha = 0.35f + 0.65f * p) },
            Triple("tr_r_tilt_snap_l", "Snap Tilt L" to "Spin") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(rotationDeg = -36f * e, scale = 1.15f - 0.15f * p) },
            Triple("tr_r_tilt_snap_r", "Snap Tilt R" to "Spin") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(rotationDeg = 36f * e, scale = 1.15f - 0.15f * p) },
            Triple("tr_r_flip_x_fast", "Quick Flip X" to "Spin") { p, _ -> NexoraTransitionFrame(flipX = p < 0.35f, scale = 1f + 0.2f * sin(p * 3.14159f)) },
            Triple("tr_r_flip_y_fast", "Quick Flip Y" to "Spin") { p, _ -> NexoraTransitionFrame(flipY = p < 0.35f, scale = 1f + 0.2f * sin(p * 3.14159f)) },
            Triple("tr_r_flip_both", "Dual Mirror Flip" to "Spin") { p, _ -> NexoraTransitionFrame(flipX = p < 0.5f, flipY = p < 0.5f, scale = 1f + 0.12f * (1f - p)) },
            Triple("tr_r_swirl_cw", "Swirl CW" to "Spin") { p, _ -> val e = 1f - p; NexoraTransitionFrame(rotationDeg = 68f * e, scale = 0.7f + 0.3f * p, vignetteBoost = 0.45f * e) },
            Triple("tr_c_quake_hit", "Quake Hit" to "Camera") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(shakeBoost = 1.25f * e, scale = 1f + 0.22f * e) },
            Triple("tr_c_punch_hard", "Hard Beat Punch" to "Camera") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(scale = 1.48f - 0.48f * p, exposureBoost = 0.55f * e) },
            Triple("tr_c_punch_soft", "Soft Beat Punch" to "Camera") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(scale = 1.18f - 0.18f * p, exposureBoost = 0.22f * e) },
            Triple("tr_c_wobble_cam", "Wobble Cut" to "Camera") { p, _ -> val e = 1f - p; NexoraTransitionFrame(rotationDeg = 12f * sin(p * 12f) * e, scale = 1.08f - 0.08f * p) },
            Triple("tr_c_cinema_dark", "Cinema Dark Cut" to "Camera") { p, _ -> val w = sin(p * 3.14159f); NexoraTransitionFrame(vignetteBoost = 0.95f * w, exposureBoost = -0.6f * w, scale = 1.08f - 0.08f * p) },
            Triple("tr_c_cinema_zoom", "Cinema Zoom Cut" to "Camera") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(scale = 1.28f - 0.28f * p, vignetteBoost = 0.65f * e) },
            Triple("tr_c_focus_snap", "Focus Snap" to "Camera") { p, _ -> val e = (1f - p).pow(3); NexoraTransitionFrame(scale = 1.14f - 0.14f * p, vignetteBoost = 0.52f * e, rgbSplitBoost = 0.24f * e) },
            Triple("tr_c_dramatic_out", "Dramatic Out" to "Camera") { p, _ -> val e = 1f - p; NexoraTransitionFrame(scale = 0.72f + 0.28f * p, vignetteBoost = 0.88f * e, exposureBoost = -0.3f * e) },
            Triple("tr_c_swing_cut", "Swing Cut" to "Camera") { p, _ -> val e = (1f - p).pow(2); NexoraTransitionFrame(rotationDeg = 18f * cos(p * 6.28f) * e, shiftX = 0.14f * e) },
            Triple("tr_c_heartbeat_cut", "Heartbeat Cut" to "Camera") { p, _ -> val w = abs(sin(p * 6.283f)); NexoraTransitionFrame(scale = 1f + 0.2f * w, vignetteBoost = 0.4f * w) }
        )
        specs.forEach { (id, nameCat, fn) ->
            add(TrCurveDef(NexoraTransitionPreset(id, nameCat.first, nameCat.second), fn))
        }
    }

    val PRESETS: List<NexoraTransitionPreset> = definitions.map { it.preset }
    private val map: Map<String, TrCurveDef> = definitions.associateBy { it.preset.id }

    fun evaluateIfExtended(id: String, trP: Float, playheadMs: Long): NexoraTransitionFrame? =
        map[id]?.eval(trP, playheadMs)
}
