package com.acf.standalone.v9.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0013IntegrationTest {

    @Test
    fun porterDuffABTopLaneRampsLinearlyAcrossFadeInAndFadeOut() {
        val sched = NexoraABCrossDissolvePlanner.buildSchedule(
            clipIdsAndDurations = listOf("a" to 3000L, "b" to 3000L, "c" to 3000L),
            outTransitionIds = mapOf("a" to "fade", "b" to "dissolve"),
            outTransitionDurationsMs = mapOf("a" to 600L, "b" to 600L)
        )
        assertEquals(3, sched.placements.size)
        val laneA0 = sched.placements[0]
        val laneB = sched.placements[1]
        val laneA2 = sched.placements[2]
        assertEquals(0, laneA0.lane)
        assertEquals(1, laneB.lane)
        assertEquals(0, laneA2.lane)

        // Before overlap: top lane B is completely transparent (alpha == 0)
        assertEquals(0f, laneB.videoAlphaAt(laneB.startMs - 1L), 0.001f)
        // Start of A->B overlap: alpha == 0
        assertEquals(0f, laneB.videoAlphaAt(laneB.startMs), 0.001f)
        // Midpoint of A->B overlap: alpha == 0.5 -> Result = 0.5*B + 0.5*A
        assertEquals(0.5f, laneB.videoAlphaAt(laneB.startMs + 300L), 0.001f)
        // Middle of B: fully opaque B (alpha == 1.0)
        assertEquals(1f, laneB.videoAlphaAt(laneB.startMs + 1500L), 0.001f)
        // Midpoint of B->C overlap: alpha == 0.5 -> Result = 0.5*B + 0.5*C
        assertEquals(0.5f, laneB.videoAlphaAt(laneB.endMs - 300L), 0.001f)
        // After B ends: top lane B is transparent (alpha == 0)
        assertEquals(0f, laneB.videoAlphaAt(laneB.endMs + 1L), 0.001f)
    }

    @Test
    fun all150TransitionUniformsMatchContinuousWindowWithoutNaN() {
        NexoraV9TransitionCatalog.ALL_PRESETS.forEach { preset ->
            if (preset.id == "none") return@forEach
            val samples = listOf(0L, 125L, 250L, 375L, 500L, 2500L, 2625L, 2750L, 2875L, 3000L)
            samples.forEach { t ->
                val u = NexoraTransitionShaderMath.evaluateUniformsAt(
                    localMs = t,
                    clipDurMs = 3000L,
                    outTransitionId = preset.id,
                    outTransitionDurMs = 500L,
                    inTransitionId = preset.id,
                    inTransitionDurMs = 500L
                )
                assertTrue(u.exposureBoost.isFinite())
                assertTrue(u.rgbSplitBoost.isFinite())
                assertTrue(u.vhsBoost.isFinite())
                assertTrue(u.vignetteBoost.isFinite())
                assertTrue(u.alpha.isFinite())
            }
        }
        val midInactive = NexoraTransitionShaderMath.evaluateUniformsAt(1500L, 3000L, "flash", 500L, "vhs_cut", 500L)
        assertFalse(midInactive.active)
    }

    @Test
    fun fxParameterTracePreservesIntensityAndResetSemantics() {
        val glitch = NexoraProCatalogEngineBridge.resolveFxShaderParams("fx_rgb_punch")
        assertTrue(glitch != null && glitch.rgbSplit >= 0.5f)
        val reset = NexoraProCatalogEngineBridge.resolveFxShaderParams("fx_reset", baseBrightness = 0.2f, baseContrast = 1.1f)
        assertTrue(reset != null && reset.rgbSplit == 0f && reset.brightness == 0.2f && reset.contrast == 1.1f)
    }
}
