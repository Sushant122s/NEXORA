package com.acf.standalone.v9.engine

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.abs
import kotlin.math.sin

enum class NexoraFxCategory(val label: String) {
    BASIC("Basic"),
    GLITCH("Glitch"),
    LIGHT("Light"),
    COLOR("Color"),
    DISTORT("Distort"),
    CAMERA("Camera"),
    RETRO("Retro"),
    ARTISTIC("Artistic"),
    ADVANCED("Advanced"),
    SPECIAL("Special")
}

enum class NexoraFxBlendMode(val label: String) {
    NORMAL("Normal"),
    ADD("Add"),
    SCREEN("Screen"),
    MULTIPLY("Multiply"),
    OVERLAY("Overlay"),
    SOFT_LIGHT("Soft Light"),
    DIFFERENCE("Difference")
}

data class NexoraFxPreset(
    val id: String,
    val label: String,
    val category: NexoraFxCategory,
    val defaultDurationMs: Long = 2000L,
    val defaultIntensity: Float = 0.7f,
    val requiresMlModel: Boolean = false,
    val shaderKey: String = id
)

data class NexoraFxInstance(
    val uid: String = UUID.randomUUID().toString(),
    val presetId: String,
    val category: NexoraFxCategory,
    val enabled: Boolean = true,
    val startMs: Long = 0L,
    val durationMs: Long = 2000L,
    val intensity: Float = 0.7f,
    val opacity: Float = 1f,
    val speed: Float = 1f,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val rotationDeg: Float = 0f,
    val scale: Float = 1f,
    val blendMode: NexoraFxBlendMode = NexoraFxBlendMode.NORMAL,
    val colorShift: Float = 0f
)

data class NexoraFxUniforms(
    val blur: Float = 0f,
    val pixelate: Float = 0f,
    val sharpen: Float = 0f,
    val rgbSplit: Float = 0f,
    val glitch: Float = 0f,
    val scanLines: Float = 0f,
    val glow: Float = 0f,
    val flash: Float = 0f,
    val grain: Float = 0f,
    val scratches: Float = 0f,
    val invert: Float = 0f,
    val sepia: Float = 0f,
    val bw: Float = 0f,
    val vintage: Float = 0f,
    val hueShift: Float = 0f,
    val temperature: Float = 0f,
    val distortWave: Float = 0f,
    val distortFisheye: Float = 0f,
    val shakeX: Float = 0f,
    val shakeY: Float = 0f,
    val shakeZoom: Float = 1f,
    val shakeRot: Float = 0f,
    val comic: Float = 0f,
    val edge: Float = 0f,
    val posterize: Float = 0f,
    val mirror: Boolean = false,
    val kaleidoscope: Float = 0f,
    val strobeAlpha: Float = 1f,
    val chromaKey: Float = 0f
)

object NexoraEffectsEngine {
    var clipboard: NexoraFxInstance? = null

    val presets: List<NexoraFxPreset> = listOf(
        // 1. BASIC (10)
        NexoraFxPreset("fx_blur", "Blur", NexoraFxCategory.BASIC),
        NexoraFxPreset("fx_gaussian_blur", "Gaussian Blur", NexoraFxCategory.BASIC),
        NexoraFxPreset("fx_motion_blur", "Motion Blur", NexoraFxCategory.BASIC),
        NexoraFxPreset("fx_dir_blur", "Dir Blur", NexoraFxCategory.BASIC),
        NexoraFxPreset("fx_radial_blur", "Radial Blur", NexoraFxCategory.BASIC),
        NexoraFxPreset("fx_zoom_blur", "Zoom Blur", NexoraFxCategory.BASIC),
        NexoraFxPreset("fx_spin_blur", "Spin Blur", NexoraFxCategory.BASIC),
        NexoraFxPreset("fx_pixelate", "Pixelate", NexoraFxCategory.BASIC),
        NexoraFxPreset("fx_mosaic", "Mosaic", NexoraFxCategory.BASIC),
        NexoraFxPreset("fx_sharpen", "Sharpen", NexoraFxCategory.BASIC),

        // 2. GLITCH & DIGITAL (10)
        NexoraFxPreset("fx_glitch", "Digital Glitch", NexoraFxCategory.GLITCH),
        NexoraFxPreset("fx_rgb_split", "RGB Split", NexoraFxCategory.GLITCH),
        NexoraFxPreset("fx_chromatic", "Chromatic", NexoraFxCategory.GLITCH),
        NexoraFxPreset("fx_vhs", "VHS", NexoraFxCategory.GLITCH),
        NexoraFxPreset("fx_crt", "CRT TV", NexoraFxCategory.GLITCH),
        NexoraFxPreset("fx_scanlines", "Scan Lines", NexoraFxCategory.GLITCH),
        NexoraFxPreset("fx_digital_noise", "Digital Noise", NexoraFxCategory.GLITCH),
        NexoraFxPreset("fx_signal_dist", "Signal Distort", NexoraFxCategory.GLITCH),
        NexoraFxPreset("fx_datamosh", "Datamosh", NexoraFxCategory.GLITCH),
        NexoraFxPreset("fx_pixel_sort", "Pixel Sort", NexoraFxCategory.GLITCH),

        // 3. LIGHT & GLOW (10)
        NexoraFxPreset("fx_glow", "Glow", NexoraFxCategory.LIGHT),
        NexoraFxPreset("fx_soft_glow", "Soft Glow", NexoraFxCategory.LIGHT),
        NexoraFxPreset("fx_neon_glow", "Neon Glow", NexoraFxCategory.LIGHT),
        NexoraFxPreset("fx_bloom", "Bloom", NexoraFxCategory.LIGHT),
        NexoraFxPreset("fx_lens_flare", "Lens Flare", NexoraFxCategory.LIGHT),
        NexoraFxPreset("fx_light_leak", "Light Leak", NexoraFxCategory.LIGHT),
        NexoraFxPreset("fx_light_rays", "Light Rays", NexoraFxCategory.LIGHT),
        NexoraFxPreset("fx_prism", "Prism Light", NexoraFxCategory.LIGHT),
        NexoraFxPreset("fx_light_streaks", "Light Streaks", NexoraFxCategory.LIGHT),
        NexoraFxPreset("fx_flash", "Flash", NexoraFxCategory.LIGHT),

        // 4. COLOR & CINEMATIC (10)
        NexoraFxPreset("fx_invert", "Color Invert", NexoraFxCategory.COLOR),
        NexoraFxPreset("fx_bw", "B & W", NexoraFxCategory.COLOR),
        NexoraFxPreset("fx_sepia", "Sepia", NexoraFxCategory.COLOR),
        NexoraFxPreset("fx_vintage", "Vintage", NexoraFxCategory.COLOR),
        NexoraFxPreset("fx_teal_orange", "Teal & Orange", NexoraFxCategory.COLOR),
        NexoraFxPreset("fx_film_grain", "Film Grain", NexoraFxCategory.COLOR),
        NexoraFxPreset("fx_color_fade", "Color Fade", NexoraFxCategory.COLOR),
        NexoraFxPreset("fx_color_shift", "Color Shift", NexoraFxCategory.COLOR),
        NexoraFxPreset("fx_temp", "Color Temp", NexoraFxCategory.COLOR),
        NexoraFxPreset("fx_selective", "Selective Color", NexoraFxCategory.COLOR),

        // 5. DISTORTION (10)
        NexoraFxPreset("fx_fisheye", "Fisheye", NexoraFxCategory.DISTORT),
        NexoraFxPreset("fx_barrel", "Barrel", NexoraFxCategory.DISTORT),
        NexoraFxPreset("fx_wave", "Wave", NexoraFxCategory.DISTORT),
        NexoraFxPreset("fx_ripple", "Ripple", NexoraFxCategory.DISTORT),
        NexoraFxPreset("fx_heat", "Heat Wave", NexoraFxCategory.DISTORT),
        NexoraFxPreset("fx_liquid", "Liquid", NexoraFxCategory.DISTORT),
        NexoraFxPreset("fx_twirl", "Twirl", NexoraFxCategory.DISTORT),
        NexoraFxPreset("fx_pinch", "Pinch", NexoraFxCategory.DISTORT),
        NexoraFxPreset("fx_bulge", "Bulge", NexoraFxCategory.DISTORT),
        NexoraFxPreset("fx_perspective", "Perspective", NexoraFxCategory.DISTORT),

        // 6. CAMERA & MOTION (10)
        NexoraFxPreset("fx_cam_shake", "Camera Shake", NexoraFxCategory.CAMERA),
        NexoraFxPreset("fx_handheld", "Handheld", NexoraFxCategory.CAMERA),
        NexoraFxPreset("fx_smooth_cam", "Smooth Move", NexoraFxCategory.CAMERA),
        NexoraFxPreset("fx_zoom_shake", "Zoom Shake", NexoraFxCategory.CAMERA),
        NexoraFxPreset("fx_rot_shake", "Rot Shake", NexoraFxCategory.CAMERA),
        NexoraFxPreset("fx_h_shake", "H-Shake", NexoraFxCategory.CAMERA),
        NexoraFxPreset("fx_v_shake", "V-Shake", NexoraFxCategory.CAMERA),
        NexoraFxPreset("fx_dolly_zoom", "Dolly Zoom", NexoraFxCategory.CAMERA),
        NexoraFxPreset("fx_dyn_zoom", "Dynamic Zoom", NexoraFxCategory.CAMERA),
        NexoraFxPreset("fx_speed_ramp", "Speed Ramp", NexoraFxCategory.CAMERA),

        // 7. RETRO & FILM (10)
        NexoraFxPreset("fx_old_film", "Old Film", NexoraFxCategory.RETRO),
        NexoraFxPreset("fx_film_burn", "Film Burn", NexoraFxCategory.RETRO),
        NexoraFxPreset("fx_film_damage", "Film Damage", NexoraFxCategory.RETRO),
        NexoraFxPreset("fx_dust_scratch", "Dust & Scratch", NexoraFxCategory.RETRO),
        NexoraFxPreset("fx_super8", "Super 8", NexoraFxCategory.RETRO),
        NexoraFxPreset("fx_16mm", "16mm Film", NexoraFxCategory.RETRO),
        NexoraFxPreset("fx_35mm", "35mm Film", NexoraFxCategory.RETRO),
        NexoraFxPreset("fx_retro_vhs", "Retro VHS", NexoraFxCategory.RETRO),
        NexoraFxPreset("fx_retro_cam", "Retro Cam", NexoraFxCategory.RETRO),
        NexoraFxPreset("fx_analog_noise", "Analog Noise", NexoraFxCategory.RETRO),

        // 8. ARTISTIC & CREATIVE (10)
        NexoraFxPreset("fx_cartoon", "Cartoon", NexoraFxCategory.ARTISTIC),
        NexoraFxPreset("fx_sketch", "Sketch", NexoraFxCategory.ARTISTIC),
        NexoraFxPreset("fx_oil", "Oil Paint", NexoraFxCategory.ARTISTIC),
        NexoraFxPreset("fx_watercolor", "Watercolor", NexoraFxCategory.ARTISTIC),
        NexoraFxPreset("fx_posterize", "Posterize", NexoraFxCategory.ARTISTIC),
        NexoraFxPreset("fx_duotone", "Duotone", NexoraFxCategory.ARTISTIC),
        NexoraFxPreset("fx_halftone", "Halftone", NexoraFxCategory.ARTISTIC),
        NexoraFxPreset("fx_edge", "Edge Detect", NexoraFxCategory.ARTISTIC),
        NexoraFxPreset("fx_emboss", "Emboss", NexoraFxCategory.ARTISTIC),
        NexoraFxPreset("fx_comic", "Comic Book", NexoraFxCategory.ARTISTIC),

        // 9. ADVANCED VISUAL (10)
        NexoraFxPreset("fx_mirror", "Mirror", NexoraFxCategory.ADVANCED),
        NexoraFxPreset("fx_kaleidoscope", "Kaleidoscope", NexoraFxCategory.ADVANCED),
        NexoraFxPreset("fx_split_screen", "Split Screen", NexoraFxCategory.ADVANCED),
        NexoraFxPreset("fx_clone", "Clone", NexoraFxCategory.ADVANCED),
        NexoraFxPreset("fx_ghost_trail", "Ghost Trail", NexoraFxCategory.ADVANCED),
        NexoraFxPreset("fx_echo", "Echo", NexoraFxCategory.ADVANCED),
        NexoraFxPreset("fx_afterimage", "Afterimage", NexoraFxCategory.ADVANCED),
        NexoraFxPreset("fx_double_exp", "Double Expose", NexoraFxCategory.ADVANCED),
        NexoraFxPreset("fx_freeze_fx", "Freeze FX", NexoraFxCategory.ADVANCED),
        NexoraFxPreset("fx_strobe", "Strobe", NexoraFxCategory.ADVANCED),

        // 10. PROFESSIONAL SPECIAL (10) - ML items flagged explicitly
        NexoraFxPreset("fx_chroma_key", "Chroma Key", NexoraFxCategory.SPECIAL),
        NexoraFxPreset("fx_bg_remove", "BG Removal", NexoraFxCategory.SPECIAL, requiresMlModel = true),
        NexoraFxPreset("fx_ai_cutout", "AI Cutout", NexoraFxCategory.SPECIAL, requiresMlModel = true),
        NexoraFxPreset("fx_ai_relight", "AI Relight", NexoraFxCategory.SPECIAL, requiresMlModel = true),
        NexoraFxPreset("fx_face_track", "Face Track", NexoraFxCategory.SPECIAL, requiresMlModel = true),
        NexoraFxPreset("fx_obj_track", "Object Track", NexoraFxCategory.SPECIAL, requiresMlModel = true),
        NexoraFxPreset("fx_motion_track", "Motion Track", NexoraFxCategory.SPECIAL, requiresMlModel = true),
        NexoraFxPreset("fx_mask", "Masking", NexoraFxCategory.SPECIAL),
        NexoraFxPreset("fx_ai_body", "AI Body FX", NexoraFxCategory.SPECIAL, requiresMlModel = true),
        NexoraFxPreset("fx_ai_enhance", "AI Enhance", NexoraFxCategory.SPECIAL, requiresMlModel = true)
    )

    fun presetsFor(category: NexoraFxCategory): List<NexoraFxPreset> = presets.filter { it.category == category }
    fun presetById(id: String): NexoraFxPreset? = presets.firstOrNull { it.id == id }

    fun evaluateStack(effects: List<NexoraFxInstance>, playheadMs: Long): NexoraFxUniforms {
        var blur = 0f; var pixelate = 0f; var sharpen = 0f
        var rgbSplit = 0f; var glitch = 0f; var scanLines = 0f
        var glow = 0f; var flash = 0f; var grain = 0f; var scratches = 0f
        var invert = 0f; var sepia = 0f; var bw = 0f; var vintage = 0f
        var hueShift = 0f; var temp = 0f
        var wave = 0f; var fisheye = 0f
        var shakeX = 0f; var shakeY = 0f; var shakeZoom = 1f; var shakeRot = 0f
        var comic = 0f; var edge = 0f; var posterize = 0f
        var mirror = false; var kaleido = 0f; var strobeAlpha = 1f; var chroma = 0f

        val tSec = playheadMs / 1000.0
        for (fx in effects) {
            if (!fx.enabled) continue
            if (fx.durationMs > 0L && (playheadMs < fx.startMs || playheadMs > fx.startMs + fx.durationMs)) continue
            val w = (fx.intensity * fx.opacity).coerceIn(0f, 2f)
            val s = tSec * fx.speed.coerceIn(0.1f, 5f)
            when (fx.presetId) {
                "fx_blur", "fx_gaussian_blur", "fx_motion_blur", "fx_dir_blur", "fx_radial_blur", "fx_zoom_blur", "fx_spin_blur" ->
                    blur += 0.65f * w
                "fx_pixelate", "fx_mosaic" -> pixelate += 0.7f * w
                "fx_sharpen" -> sharpen += 0.8f * w
                "fx_rgb_split", "fx_chromatic" -> rgbSplit += 0.6f * w
                "fx_glitch", "fx_signal_dist", "fx_datamosh", "fx_pixel_sort" -> {
                    glitch += 0.7f * w
                    rgbSplit += 0.35f * w * abs(sin(s * 18.0)).toFloat()
                }
                "fx_vhs", "fx_crt", "fx_scanlines", "fx_retro_vhs" -> {
                    scanLines += 0.7f * w; grain += 0.3f * w; rgbSplit += 0.18f * w
                }
                "fx_digital_noise", "fx_analog_noise", "fx_film_grain" -> grain += 0.6f * w
                "fx_glow", "fx_soft_glow", "fx_neon_glow", "fx_bloom", "fx_lens_flare", "fx_light_leak", "fx_light_rays", "fx_prism", "fx_light_streaks" ->
                    glow += 0.65f * w
                "fx_flash" -> flash += (abs(sin(s * 6.0)).toFloat() * w)
                "fx_invert" -> invert = maxOf(invert, w.coerceIn(0f, 1f))
                "fx_bw" -> bw = maxOf(bw, w.coerceIn(0f, 1f))
                "fx_sepia" -> sepia = maxOf(sepia, w.coerceIn(0f, 1f))
                "fx_vintage", "fx_old_film", "fx_super8", "fx_16mm", "fx_35mm", "fx_retro_cam" -> {
                    vintage = maxOf(vintage, 0.7f * w); grain += 0.3f * w
                }
                "fx_film_burn", "fx_film_damage", "fx_dust_scratch" -> {
                    scratches += 0.7f * w; grain += 0.35f * w
                }
                "fx_teal_orange" -> { temp += 0.35f * w; hueShift += 0.08f * w }
                "fx_color_fade" -> vintage += 0.4f * w
                "fx_color_shift" -> hueShift += (0.5f * w) + fx.colorShift
                "fx_temp" -> temp += 0.6f * w
                "fx_wave", "fx_ripple", "fx_heat", "fx_liquid" -> wave += 0.6f * w
                "fx_fisheye", "fx_barrel", "fx_twirl", "fx_pinch", "fx_bulge", "fx_perspective" -> fisheye += 0.6f * w
                "fx_cam_shake", "fx_handheld", "fx_smooth_cam" -> {
                    shakeX += (sin(s * 24.0) * 18.0 * w).toFloat()
                    shakeY += (sin(s * 19.0 + 1.2) * 14.0 * w).toFloat()
                }
                "fx_h_shake" -> shakeX += (sin(s * 30.0) * 24.0 * w).toFloat()
                "fx_v_shake" -> shakeY += (sin(s * 30.0) * 24.0 * w).toFloat()
                "fx_zoom_shake", "fx_dolly_zoom", "fx_dyn_zoom" ->
                    shakeZoom *= (1f + (abs(sin(s * 8.0)).toFloat() * 0.16f * w))
                "fx_rot_shake" -> shakeRot += (sin(s * 22.0) * 6.0 * w).toFloat()
                "fx_cartoon", "fx_comic", "fx_oil", "fx_watercolor", "fx_halftone" -> comic = maxOf(comic, w.coerceIn(0f, 1f))
                "fx_sketch", "fx_edge", "fx_emboss" -> edge = maxOf(edge, w.coerceIn(0f, 1f))
                "fx_posterize", "fx_duotone" -> posterize = maxOf(posterize, w.coerceIn(0f, 1f))
                "fx_mirror" -> mirror = true
                "fx_kaleidoscope" -> kaleido = maxOf(kaleido, w.coerceIn(0f, 1f))
                "fx_strobe" -> strobeAlpha *= if (sin(s * 28.0) > 0) 1f else (1f - 0.8f * w).coerceIn(0.1f, 1f)
                "fx_chroma_key" -> chroma = maxOf(chroma, w.coerceIn(0f, 1f))
            }
        }

        return NexoraFxUniforms(
            blur = blur.coerceIn(0f, 1f),
            pixelate = pixelate.coerceIn(0f, 1f),
            sharpen = sharpen.coerceIn(0f, 1f),
            rgbSplit = rgbSplit.coerceIn(0f, 1.5f),
            glitch = glitch.coerceIn(0f, 1f),
            scanLines = scanLines.coerceIn(0f, 1f),
            glow = glow.coerceIn(0f, 1f),
            flash = flash.coerceIn(0f, 1f),
            grain = grain.coerceIn(0f, 1f),
            scratches = scratches.coerceIn(0f, 1f),
            invert = invert,
            sepia = sepia,
            bw = bw,
            vintage = vintage.coerceIn(0f, 1f),
            hueShift = hueShift,
            temperature = temp.coerceIn(-1f, 1f),
            distortWave = wave.coerceIn(0f, 1f),
            distortFisheye = fisheye.coerceIn(0f, 1f),
            shakeX = shakeX,
            shakeY = shakeY,
            shakeZoom = shakeZoom.coerceIn(0.5f, 2.5f),
            shakeRot = shakeRot,
            comic = comic,
            edge = edge,
            posterize = posterize,
            mirror = mirror,
            kaleidoscope = kaleido,
            strobeAlpha = strobeAlpha,
            chromaKey = chroma
        )
    }

    fun toJson(effects: List<NexoraFxInstance>): String {
        val arr = JSONArray()
        effects.forEach { e ->
            arr.put(JSONObject().apply {
                put("uid", e.uid)
                put("presetId", e.presetId)
                put("category", e.category.name)
                put("enabled", e.enabled)
                put("startMs", e.startMs)
                put("durationMs", e.durationMs)
                put("intensity", e.intensity.toDouble())
                put("opacity", e.opacity.toDouble())
                put("speed", e.speed.toDouble())
                put("posX", e.posX.toDouble())
                put("posY", e.posY.toDouble())
                put("rotationDeg", e.rotationDeg.toDouble())
                put("scale", e.scale.toDouble())
                put("blendMode", e.blendMode.name)
                put("colorShift", e.colorShift.toDouble())
            })
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<NexoraFxInstance> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cat = runCatching { NexoraFxCategory.valueOf(o.optString("category", "BASIC")) }.getOrDefault(NexoraFxCategory.BASIC)
                    val bm = runCatching { NexoraFxBlendMode.valueOf(o.optString("blendMode", "NORMAL")) }.getOrDefault(NexoraFxBlendMode.NORMAL)
                    add(
                        NexoraFxInstance(
                            uid = o.optString("uid", UUID.randomUUID().toString()),
                            presetId = o.optString("presetId", "fx_blur"),
                            category = cat,
                            enabled = o.optBoolean("enabled", true),
                            startMs = o.optLong("startMs", 0L),
                            durationMs = o.optLong("durationMs", 2000L),
                            intensity = o.optDouble("intensity", 0.7).toFloat(),
                            opacity = o.optDouble("opacity", 1.0).toFloat(),
                            speed = o.optDouble("speed", 1.0).toFloat(),
                            posX = o.optDouble("posX", 0.0).toFloat(),
                            posY = o.optDouble("posY", 0.0).toFloat(),
                            rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
                            scale = o.optDouble("scale", 1.0).toFloat(),
                            blendMode = bm,
                            colorShift = o.optDouble("colorShift", 0.0).toFloat()
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
