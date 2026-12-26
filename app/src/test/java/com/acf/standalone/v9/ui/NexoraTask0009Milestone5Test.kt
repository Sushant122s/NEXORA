package com.acf.standalone.v9.ui

import com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog
import com.acf.standalone.v9.engine.NexoraV9LutLoader
import com.acf.standalone.v9.engine.NexoraV9TransitionCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0009Milestone5Test {

    @Test
    fun applyFxToColorAdjustClampsAndResetsCleanly() {
        val reset = NexoraProCatalogMapper.applyFxToColorAdjust(
            NexoraV9AnimAndFxCatalog.ALL_FX.first { it.id == "fx_reset" },
            base = ColorAdjustState(brightness = 0.4f, contrast = 0.3f, saturation = 0.5f, vignette = 0.6f)
        )
        assertEquals(ColorAdjustState(), reset)

        val noir = NexoraV9AnimAndFxCatalog.ALL_FX.first { it.id == "fx_noir_cinema" }
        val graded = NexoraProCatalogMapper.applyFxToColorAdjust(noir)
        assertEquals(-1f, graded.saturation, 0.001f)
        assertTrue(graded.contrast > 0.3f)
        assertTrue(graded.vignette in 0f..1f)
    }

    @Test
    fun applyLutToColorAdjustParsesCubeAndClampsRanges() {
        val sampleCube = """
            TITLE "Warm Test"
            LUT_3D_SIZE 2
            0.0 0.0 0.0
            1.0 0.1 0.0
            0.2 0.9 0.1
            1.0 1.0 0.2
            0.1 0.0 0.8
            1.0 0.2 0.8
            0.2 0.9 0.9
            1.0 1.0 0.9
        """.trimIndent()
        val parsed = NexoraV9LutLoader.parseCubeText(sampleCube).getOrThrow()
        assertEquals("Warm Test", parsed.title)
        assertTrue(parsed.is3D)

        val adjusted = NexoraProCatalogMapper.applyLutToColorAdjust(
            parsed,
            base = ColorAdjustState(brightness = 0.95f, contrast = 0.95f, saturation = 0.95f, warmth = 0.95f)
        )
        assertTrue(adjusted.brightness in -1f..1f)
        assertTrue(adjusted.contrast in -1f..1f)
        assertTrue(adjusted.saturation in -1f..1f)
        assertTrue(adjusted.warmth in -1f..1f)
    }

    @Test
    fun all150AnimationsEffectsAndTransitionsMapWithoutFailure() {
        val anims = NexoraV9AnimAndFxCatalog.ALL_ANIMATIONS
        val fx = NexoraV9AnimAndFxCatalog.ALL_FX
        val trans = NexoraV9TransitionCatalog.ALL_PRESETS

        assertEquals(150, anims.size)
        assertEquals(150, fx.size)
        assertEquals(150, trans.size)

        anims.forEach { assertNotNull(NexoraProCatalogMapper.mapAnimPresetToClipAnimMode(it)) }
        fx.forEach {
            assertNotNull(NexoraProCatalogMapper.applyFxToColorAdjust(it))
            assertTrue(NexoraProCatalogMapper.summarizeFx(it).isNotBlank())
        }
        trans.forEach { assertNotNull(NexoraProCatalogMapper.mapTransitionPresetToType(it)) }
    }

    @Test
    fun mapFxToOverlayEffectPresetHandlesCreativeAndResetEntries() {
        val byId = NexoraV9AnimAndFxCatalog.ALL_FX.associateBy { it.id }
        assertNull(NexoraProCatalogMapper.mapFxToOverlayEffectPreset(byId.getValue("fx_reset")))
        assertEquals(EffectPreset.VHS_RETRO, NexoraProCatalogMapper.mapFxToOverlayEffectPreset(byId.getValue("fx_vhs_90s")))
        assertEquals(EffectPreset.CINEMA_BARS, NexoraProCatalogMapper.mapFxToOverlayEffectPreset(byId.getValue("fx_cinema_bars")))
        assertEquals(EffectPreset.GLITCH, NexoraProCatalogMapper.mapFxToOverlayEffectPreset(byId.getValue("fx_rgb_punch")))
    }
}
