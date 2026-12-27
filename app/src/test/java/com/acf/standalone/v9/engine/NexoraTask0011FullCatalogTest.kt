package com.acf.standalone.v9.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0011FullCatalogTest {

    @Test
    fun all150FxPresetsResolveWithExactIdAnd20ChannelParameters() {
        val all = NexoraV9AnimAndFxCatalog.ALL_FX
        assertEquals(150, all.size)

        val resolved = all.map { preset ->
            val params = NexoraProCatalogEngineBridge.resolveFxShaderParams(preset.id)
            assertNotNull("FX failed to resolve: ${preset.id}", params)
            assertEquals(preset.id, params!!.fxId)
            assertTrue(params.contrast in 0.2f..2.5f)
            assertTrue(params.saturation in 0f..2.5f)
            assertTrue(params.vignette in 0f..1f)
            assertTrue(params.rgbSplit in 0f..1f)
            assertTrue(params.vhsAmount in 0f..1f)
            params
        }
        val signatures = resolved.map {
            "${it.filmGrain}|${it.dreamyGlow}|${it.cinemaBars}|${it.beatFlash}|${it.proGradeId}|${it.filmScratches}|${it.invertXray}|${it.pixelate}|${it.comicMode}|${it.kaleidoscope}|${it.rgbSplit}|${it.vhsAmount}|${it.vignette}|${it.saturation}|${it.contrast}|${it.warmth}|${it.tint}|${it.brightness}|${it.exposure}|${it.sharpness}"
        }.toSet()
        assertEquals("Expected 150 unique resolved FX shader signatures", 150, signatures.size)
    }

    @Test
    fun all150AnimationPresetsEvaluateDirectlyThroughBridge() {
        val all = NexoraV9AnimAndFxCatalog.ALL_ANIMATIONS
        assertEquals(150, all.size)

        all.forEach { preset ->
            assertNotNull(NexoraProCatalogEngineBridge.resolveAnimation(preset.id))
            val frame = when {
                preset.mode.equals("In", true) -> NexoraProCatalogEngineBridge.evaluateCombinedAnimations(
                    inAnimId = preset.id, outAnimId = "", comboAnimId = "", localMs = 250L, clipDurMs = 2000L, animDurMs = 600L
                )
                preset.mode.equals("Out", true) -> NexoraProCatalogEngineBridge.evaluateCombinedAnimations(
                    inAnimId = "", outAnimId = preset.id, comboAnimId = "", localMs = 1750L, clipDurMs = 2000L, animDurMs = 600L
                )
                else -> NexoraProCatalogEngineBridge.evaluateCombinedAnimations(
                    inAnimId = "", outAnimId = "", comboAnimId = preset.id, localMs = 800L, clipDurMs = 2000L, animDurMs = 600L
                )
            }
            assertTrue("Alpha out of bounds for ${preset.id}", frame.alpha in 0.05f..1f)
            assertTrue("Zoom out of bounds for ${preset.id}", frame.zoom in 0.1f..4f)
            assertTrue("Blur out of bounds for ${preset.id}", frame.blur in 0f..1f)
        }
    }

    @Test
    fun all150TransitionPresetsSupportExactABOverlapPlanningAndEvaluation() {
        val all = NexoraV9TransitionCatalog.ALL_PRESETS
        assertEquals(150, all.size)

        all.forEach { preset ->
            assertNotNull(NexoraProCatalogEngineBridge.resolveTransition(preset.id))
            if (preset.id == "none") {
                assertNull(NexoraABTransitionPlanner.planOverlapWindow("a", "b", 0L, 3000L, 3000L, "none", 600L))
                return@forEach
            }
            val win = NexoraABTransitionPlanner.planOverlapWindow("a", "b", 0L, 3000L, 3000L, preset.id, 600L)
            assertNotNull("Overlap window null for ${preset.id}", win)
            assertEquals(preset.id, win!!.transitionId)
            assertEquals(3000L, win.boundaryMs)
            assertEquals(2700L, win.overlapStartMs)
            assertEquals(3300L, win.overlapEndMs)
            assertEquals(600L, win.durationMs)

            val outEval = NexoraABTransitionPlanner.evaluateOutgoing(preset.id, 2800L, 3000L, 600L)
            val inEval = NexoraABTransitionPlanner.evaluateIncoming(preset.id, 200L, 3000L, 600L)
            assertNotNull("Outgoing eval null for ${preset.id}", outEval)
            assertNotNull("Incoming eval null for ${preset.id}", inEval)
            assertEquals(1f, outEval!!.blendWeightOut + outEval.blendWeightIn, 0.001f)
            assertEquals(1f, inEval!!.blendWeightOut + inEval.blendWeightIn, 0.001f)
        }

        assertTrue(NexoraProCatalogEngineBridge.isLegacySharedFormulaTransition("fade"))
        assertTrue(NexoraProCatalogEngineBridge.isLegacySharedFormulaTransition("dissolve"))
        assertFalse(NexoraProCatalogEngineBridge.isLegacySharedFormulaTransition("zoom_punch"))
    }

    @Test
    fun abOverlapWindowClampsSafelyForShortClips() {
        val win = NexoraABTransitionPlanner.planOverlapWindow("a", "b", 1000L, 500L, 400L, "glitch", 1200L)
        assertNotNull(win)
        assertEquals(200L, win!!.durationMs)
        assertEquals(1500L, win.boundaryMs)
        assertEquals(1400L, win.overlapStartMs)
        assertEquals(1600L, win.overlapEndMs)
    }
}
