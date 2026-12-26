package com.acf.standalone.v9.ui

import com.acf.standalone.v9.engine.NexoraTransitionPreset
import com.acf.standalone.v9.engine.V9ClipAnimPreset
import com.acf.standalone.v9.engine.V9ParsedLut
import com.acf.standalone.v9.engine.V9ProFxPreset50
import java.util.Locale

/**
 * Pure-JVM mapping helpers bridging the 150/150/150 pro engine catalogs and parsed .cube LUTs
 * onto the canonical undoable EditorClip / ClipProExtras / EditorEffectItem state.
 */
object NexoraProCatalogMapper {

    fun applyFxToColorAdjust(fx: V9ProFxPreset50, base: ColorAdjustState = ColorAdjustState()): ColorAdjustState {
        if (fx.id == "fx_reset") return ColorAdjustState()
        val combinedBrightness = (fx.brightness + fx.exposure * 0.7f).coerceIn(-1f, 1f)
        return base.copy(
            brightness = combinedBrightness,
            contrast = (fx.contrast - 1f).coerceIn(-1f, 1f),
            saturation = (fx.saturation - 1f).coerceIn(-1f, 1f),
            warmth = fx.warmth.coerceIn(-1f, 1f),
            vignette = fx.vignette.coerceIn(0f, 1f),
            clarity = fx.sharpness.coerceIn(0f, 1f),
            autoEnhance = false
        )
    }

    fun applyLutToColorAdjust(lut: V9ParsedLut, base: ColorAdjustState = ColorAdjustState()): ColorAdjustState =
        base.copy(
            brightness = (base.brightness + lut.brightnessOffset).coerceIn(-1f, 1f),
            contrast = (base.contrast + (lut.contrastScale - 1f)).coerceIn(-1f, 1f),
            saturation = (base.saturation + (lut.saturationScale - 1f)).coerceIn(-1f, 1f),
            warmth = (base.warmth + lut.warmthOffset).coerceIn(-1f, 1f),
            autoEnhance = false
        )

    fun mapFxToOverlayEffectPreset(fx: V9ProFxPreset50): EffectPreset? = when {
        fx.id == "fx_reset" -> null
        fx.rgbSplit >= 0.25f -> EffectPreset.GLITCH
        fx.vhsAmount >= 0.25f -> EffectPreset.VHS_RETRO
        fx.cinemaBars -> EffectPreset.CINEMA_BARS
        fx.beatFlash -> EffectPreset.FLASH_PULSE
        fx.dreamyGlow >= 0.35f -> EffectPreset.NEON_GLOW
        fx.filmScratches -> EffectPreset.SEPIA_FILM
        fx.pixelate >= 0.25f -> EffectPreset.BLUR_SOFT
        fx.kaleidoscope || fx.comicMode || fx.invertXray -> EffectPreset.COOL_CYBER
        fx.vignette >= 0.4f -> EffectPreset.VIGNETTE
        else -> null
    }

    fun mapTransitionPresetToType(preset: NexoraTransitionPreset): TransitionType {
        val id = preset.id.lowercase()
        val cat = preset.category.lowercase()
        return when {
            id == "none" -> TransitionType.NONE
            id.contains("glitch") || id.contains("rgb") || id.contains("vhs") || id.contains("cyber") || id.contains("static") || cat == "glitch" -> TransitionType.GLITCH
            id.contains("flash") || id.contains("white") || id.contains("bloom") || id.contains("overexpose") || id.contains("burn") || cat == "light" -> TransitionType.WHITE_FLASH
            id.contains("shake") || id.contains("bass") || id.contains("handheld") || id.contains("hit") -> TransitionType.SHAKE
            id.contains("slide") || id.contains("whip") || id.contains("push") || id.contains("elastic") || cat == "slide" -> TransitionType.SLIDE_LEFT
            id.contains("zoom") || id.contains("pull") || id.contains("spin") || id.contains("swirl") || id.contains("tilt") || cat == "zoom" || cat == "spin" -> TransitionType.ZOOM_IN
            else -> TransitionType.BLACK_FADE
        }
    }

    fun mapAnimPresetToClipAnimMode(preset: V9ClipAnimPreset): ClipAnimMode {
        val id = preset.id.lowercase()
        return when {
            id == "none" -> ClipAnimMode.NONE
            id.contains("fade") || id.contains("blur") || id.contains("flash") -> ClipAnimMode.FADE
            id.contains("zoom_out") || id.contains("shrink") || id.contains("kb_out") -> ClipAnimMode.ZOOM_OUT
            id.contains("zoom") || id.contains("pulse") || id.contains("breathe") || id.contains("heart") || id.contains("kb_in") -> ClipAnimMode.ZOOM_IN
            id.contains("left") || id.contains("pan_l") -> ClipAnimMode.SLIDE_LEFT
            id.contains("right") || id.contains("pan_r") -> ClipAnimMode.SLIDE_RIGHT
            id.contains("bounce") || id.contains("pop") || id.contains("shake") || id.contains("beat") || id.contains("drop") || id.contains("rise") -> ClipAnimMode.BOUNCE
            id.contains("spin") || id.contains("swing") || id.contains("rock") || id.contains("pendulum") || id.contains("orbit") || id.contains("tilt") || id.contains("wobble") -> ClipAnimMode.SPIN
            else -> ClipAnimMode.FADE
        }
    }

    fun summarizeFx(fx: V9ProFxPreset50): String {
        val parts = mutableListOf<String>()
        if (fx.saturation != 1f) parts.add("Sat %.2f".format(Locale.US, fx.saturation))
        if (fx.contrast != 1f) parts.add("Con %.2f".format(Locale.US, fx.contrast))
        if (fx.warmth != 0f) parts.add("Warm %+.2f".format(Locale.US, fx.warmth))
        if (fx.vignette > 0f) parts.add("Vig %.2f".format(Locale.US, fx.vignette))
        if (fx.dreamyGlow > 0f) parts.add("Glow %.2f".format(Locale.US, fx.dreamyGlow))
        if (fx.rgbSplit > 0f) parts.add("RGB %.2f".format(Locale.US, fx.rgbSplit))
        if (fx.vhsAmount > 0f) parts.add("VHS %.2f".format(Locale.US, fx.vhsAmount))
        if (fx.filmGrain > 0f) parts.add("Grain %.2f".format(Locale.US, fx.filmGrain))
        if (fx.sharpness > 0f) parts.add("Sharp %.2f".format(Locale.US, fx.sharpness))
        if (fx.cinemaBars) parts.add("2.39 Bars")
        if (fx.beatFlash) parts.add("Flash")
        if (fx.invertXray) parts.add("Invert")
        if (fx.kaleidoscope) parts.add("Kaleido")
        if (fx.comicMode) parts.add("Comic")
        return if (parts.isEmpty()) "Reset / neutral grade" else parts.take(4).joinToString(" · ")
    }
}
