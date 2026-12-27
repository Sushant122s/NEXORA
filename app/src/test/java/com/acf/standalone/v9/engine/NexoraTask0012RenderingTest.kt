package com.acf.standalone.v9.engine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0012RenderingTest {

    @Test
    fun liveFxColorMatrixMatchesIdentityForResetAndFiniteForAll150Presets() {
        assertArrayEquals(
            NexoraLiveFxColorMatrix.identity(),
            NexoraLiveFxColorMatrix.buildMatrixForPresetId("fx_reset"),
            0.0001f
        )

        val all = NexoraV9AnimAndFxCatalog.ALL_FX
        assertEquals(150, all.size)
        all.forEach { fx ->
            val m = NexoraLiveFxColorMatrix.buildMatrixForPresetId(fx.id)
            assertEquals("Matrix length mismatch for ${fx.id}", 20, m.size)
            m.forEach { v -> assertTrue("Non-finite matrix entry for ${fx.id}: $v", v.isFinite()) }
        }
    }

    @Test
    fun transitionShaderUniformsStayFiniteAndBoundedForAll150Presets() {
        val all = NexoraV9TransitionCatalog.ALL_PRESETS
        assertEquals(150, all.size)
        all.forEach { tr ->
            val id = if (tr.id == "none") "" else tr.id
            val outU = NexoraTransitionShaderMath.evaluateUniformsAt(
                localMs = 2800L,
                clipDurMs = 3000L,
                outTransitionId = id,
                outTransitionDurMs = 500L,
                inTransitionId = "",
                inTransitionDurMs = 0L
            )
            assertTrue(outU.exposureBoost in -1.5f..2.0f)
            assertTrue(outU.rgbSplitBoost in 0f..1.5f)
            assertTrue(outU.vhsBoost in 0f..1.5f)
            assertTrue(outU.vignetteBoost in 0f..1.5f)
            assertTrue(outU.alpha in 0f..1f)

            val inU = NexoraTransitionShaderMath.evaluateUniformsAt(
                localMs = 200L,
                clipDurMs = 3000L,
                outTransitionId = "",
                outTransitionDurMs = 0L,
                inTransitionId = id,
                inTransitionDurMs = 500L
            )
            assertTrue(inU.alpha in 0f..1f)
            assertTrue(inU.exposureBoost.isFinite())
        }
        // Inactive middle of clip returns neutral uniforms
        val mid = NexoraTransitionShaderMath.evaluateUniformsAt(1500L, 3000L, "glitch", 500L, "flash", 500L)
        assertFalse(mid.active)
        assertEquals(1f, mid.alpha, 0.001f)
    }

    @Test
    fun abCrossDissolveScheduleBuildsTwoLaneOverlapsAndPreservesEnergy() {
        val schedule = NexoraABCrossDissolvePlanner.buildSchedule(
            clipIdsAndDurations = listOf("c1" to 3000L, "c2" to 2500L, "c3" to 400L),
            outTransitionIds = mapOf("c1" to "fade", "c2" to "zoom_punch"),
            outTransitionDurationsMs = mapOf("c1" to 600L, "c2" to 1000L)
        )
        assertEquals(3, schedule.placements.size)
        assertEquals(0, schedule.placements[0].lane)
        assertEquals(1, schedule.placements[1].lane)
        assertEquals(0, schedule.placements[2].lane)
        assertEquals(2, schedule.overlaps.size)

        // c1 -> c2 overlap is 600ms (2400..3000)
        val p0 = schedule.placements[0]
        val p1 = schedule.placements[1]
        assertEquals(2400L, p1.startMs)
        val midT = 2700L
        assertEquals(1f, p0.videoAlphaAt(midT) + p1.videoAlphaAt(midT), 0.001f)
        // Equal-power audio crossfade at midpoint: sin(45°)^2 + sin(45°)^2 = 1.0
        val g0 = p0.audioGainAt(midT)
        val g1 = p1.audioGainAt(midT)
        assertEquals(1f, g0 * g0 + g1 * g1, 0.01f)

        // c2 -> c3 clamps overlap safely to c3.dur / 2 = 200ms
        assertEquals(200L, schedule.overlaps[1].durationMs)
        assertEquals(schedule.placements.last().endMs, schedule.totalDurationMs)
    }

    @Test
    fun endToEndPresetIdentityAndBoundarySafetyHoldForShortAndUnknownClips() {
        val emptySched = NexoraABCrossDissolvePlanner.buildSchedule(emptyList(), emptyMap(), emptyMap())
        assertEquals(0L, emptySched.totalDurationMs)

        val unknownFx = NexoraProCatalogEngineBridge.resolveFxShaderParams("does_not_exist")
        assertTrue(unknownFx == null)

        val fx = NexoraProCatalogEngineBridge.resolveFxShaderParams("fx_noir_cinema")
        assertNotNull(fx)
        assertTrue(fx!!.cinemaBars)
        assertEquals(0f, fx.saturation, 0.001f)

        val matrix = NexoraLiveFxColorMatrix.buildMatrix(fx)
        assertEquals(20, matrix.size)
        // Noir cinema saturation 0 -> r/g/b rows equal Rec.709 weights scaled by contrast
        assertEquals(matrix[0], matrix[5], 0.001f)
        assertEquals(matrix[0], matrix[10], 0.001f)
    }
}
