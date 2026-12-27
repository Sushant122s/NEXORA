package com.acf.standalone.v9.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0014RegressionTest {

    @Test
    fun suppressAlphaDimPreventsDoubleDimmingDuringABCrossDissolve() {
        val dimmed = NexoraTransitionShaderMath.evaluateUniformsAt(
            localMs = 2750L,
            clipDurMs = 3000L,
            outTransitionId = "fade",
            outTransitionDurMs = 500L,
            inTransitionId = "",
            inTransitionDurMs = 0L,
            suppressAlphaDim = false
        )
        assertTrue("Sequential fade must dim alpha", dimmed.alpha < 0.99f)

        val abSafe = NexoraTransitionShaderMath.evaluateUniformsAt(
            localMs = 2750L,
            clipDurMs = 3000L,
            outTransitionId = "fade",
            outTransitionDurMs = 500L,
            inTransitionId = "",
            inTransitionDurMs = 0L,
            suppressAlphaDim = true
        )
        assertEquals("Dual-sequence A/B mode must NOT double-dim uAlpha", 1f, abSafe.alpha, 0.0001f)
    }

    @Test
    fun shaderFallbackDiagnosticsTrackAndResetCleanly() {
        NexoraTransitionShaderDiagnostics.resetForExport()
        assertEquals(0, NexoraTransitionShaderDiagnostics.fallbackCount)
        assertEquals("", NexoraTransitionShaderDiagnostics.lastFallbackReason)

        NexoraTransitionShaderDiagnostics.recordFallback("GL: test compile failure")
        assertEquals(1, NexoraTransitionShaderDiagnostics.fallbackCount)
        assertTrue(NexoraTransitionShaderDiagnostics.lastFallbackReason.contains("compile failure"))

        NexoraTransitionShaderDiagnostics.resetForExport()
        assertEquals(0, NexoraTransitionShaderDiagnostics.fallbackCount)
    }

    @Test
    fun effectiveDurationAccountsForABOverlapsWithoutOverestimating() {
        val clips = listOf(
            V9TimelineClip(id = "c1", label = "A", startMs = 0L, endMs = 3000L, trimInMs = 0L, trimOutMs = 3000L, speed = 1f),
            V9TimelineClip(id = "c2", label = "B", startMs = 3000L, endMs = 6000L, trimInMs = 0L, trimOutMs = 3000L, speed = 1f)
        )
        val noOverlap = NexoraV9ExportEngine.computeEffectiveDurationMs(clips, emptyMap(), emptyMap())
        assertEquals(6000L, noOverlap)

        val withOverlap = NexoraV9ExportEngine.computeEffectiveDurationMs(
            clips,
            mapOf("c1" to "fade"),
            mapOf("c1" to 600L)
        )
        assertEquals(5400L, withOverlap)
    }
}
