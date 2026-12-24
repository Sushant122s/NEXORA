package com.acf.standalone.v9.engine

import org.junit.Assert.*
import org.junit.Test

class NexoraAnimationEngineTest {

    @Test
    fun all50PresetsExistAndEvaluateSafely() {
        assertEquals("Expected 75 presets", 75, NexoraAnimationEngine.presets.size)
        NexoraAnimationEngine.presets.forEach { preset ->
            val inst = NexoraAnimInstance(presetId = preset.id, category = preset.category, durationMs = 600L)
            val start = NexoraAnimationEngine.evaluateSingle(inst, 0L, 0L, 3000L)
            val mid = NexoraAnimationEngine.evaluateSingle(inst, 300L, 0L, 3000L)
            val end = NexoraAnimationEngine.evaluateSingle(inst, 2700L, 0L, 3000L)
            listOf(start, mid, end).forEach { f ->
                assertFalse("NaN alpha in ${preset.id}", f.alpha.isNaN())
                assertFalse("NaN scaleX in ${preset.id}", f.scaleX.isNaN())
                assertFalse("NaN scaleY in ${preset.id}", f.scaleY.isNaN())
                assertFalse("NaN txPx in ${preset.id}", f.txPx.isNaN())
                assertFalse("NaN tyPx in ${preset.id}", f.tyPx.isNaN())
                assertFalse("NaN rotZ in ${preset.id}", f.rotZDeg.isNaN())
            }
        }
    }

    @Test
    fun all15EasingsStayBounded() {
        assertEquals(15, NexoraAnimEasing.values().size)
        NexoraAnimEasing.values().forEach { ez ->
            assertEquals("t=0 for $ez", 0f, NexoraAnimationEngine.ease(0f, ez), 0.02f)
            assertEquals("t=1 for $ez", 1f, NexoraAnimationEngine.ease(1f, ez), 0.02f)
        }
    }

    @Test
    fun jsonRoundTripPreservesStack() {
        val original = listOf(
            NexoraAnimInstance(presetId = "in_fade", category = NexoraAnimCategory.IN, durationMs = 500L, easing = NexoraAnimEasing.EASE_OUT_CUBIC),
            NexoraAnimInstance(presetId = "cb_pulse", category = NexoraAnimCategory.COMBO, durationMs = 1000L, speed = 1.5f, reverse = true, loopCount = 0)
        )
        val json = NexoraAnimationEngine.toJson(original)
        val restored = NexoraAnimationEngine.fromJson(json)
        assertEquals(2, restored.size)
        assertEquals("in_fade", restored[0].presetId)
        assertEquals("cb_pulse", restored[1].presetId)
        assertEquals(1.5f, restored[1].speed, 0.001f)
        assertTrue(restored[1].reverse)
        assertEquals(0, restored[1].loopCount)
    }

    @Test
    fun stackingCombinesMultipleAnimations() {
        val stack = listOf(
            NexoraAnimInstance(presetId = "in_fade", category = NexoraAnimCategory.IN, durationMs = 600L),
            NexoraAnimInstance(presetId = "mo_slow_zoom_in", category = NexoraAnimCategory.MOTION, durationMs = 2000L)
        )
        val f = NexoraAnimationEngine.evaluateStack(stack, 300L, 0L, 3000L)
        assertTrue("Expected zoom > 1f when stacked", f.scaleX > 1.0f)
        assertTrue("Expected partial alpha during fade in", f.alpha in 0.05f..0.99f)
    }
}
