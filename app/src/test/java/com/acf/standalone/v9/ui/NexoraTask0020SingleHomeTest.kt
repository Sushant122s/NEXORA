package com.acf.standalone.v9.ui

import com.acf.standalone.v9.engine.NexoraV9KeyframeTrack
import com.acf.standalone.v9.engine.V9EasingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TASK-0020: Verifies single-source-of-truth keyframe easing delegation,
 * mask feather defaults, and speed-curve control point invariants.
 */
class NexoraTask0020SingleHomeTest {

    @Test
    fun keyframeEasingDelegatesToCanonicalV9Engine() {
        val sampleTs = listOf(0f, 0.15f, 0.35f, 0.5f, 0.72f, 0.9f, 1f)
        KeyframeEasing.values().forEach { ease ->
            val v9Type = NexoraKeyframeEngine.toV9Easing(ease)
            sampleTs.forEach { t ->
                val actual = NexoraKeyframeEngine.applyEasing(t, ease)
                val expected = NexoraV9KeyframeTrack.applyEasing(t, v9Type)
                assertEquals("Easing mismatch for $ease at t=$t", expected, actual, 1e-5f)
                assertTrue("Easing out of [0,1] for $ease at t=$t: $actual", actual in 0f..1f)
            }
            assertEquals(0f, NexoraKeyframeEngine.applyEasing(0f, ease), 1e-4f)
            assertEquals(1f, NexoraKeyframeEngine.applyEasing(1f, ease), 1e-4f)
        }
        assertEquals(6, KeyframeEasing.values().size)
        assertEquals(V9EasingType.BEZIER_SMOOTH, NexoraKeyframeEngine.toV9Easing(KeyframeEasing.BEZIER_SMOOTH))
        assertEquals(V9EasingType.BOUNCE_OUT, NexoraKeyframeEngine.toV9Easing(KeyframeEasing.BOUNCE_OUT))
    }

    @Test
    fun maskFeatherAndSpeedCurvesStayBounded() {
        val mask = ClipMaskConfig(shape = NexoraMaskShape.CIRCLE, size = 0.6f, feather = 0.25f, invert = true)
        assertTrue(mask.feather in 0f..1f)
        assertTrue(mask.invert)

        SpeedCurvePreset.values().forEach { preset ->
            val pts = speedCurveControlPoints(preset)
            assertTrue("Speed curve $preset must have >= 3 control points", pts.size >= 3)
            val evaluated = evaluateSpeedCurveAt(preset, 0.5f)
            assertTrue("Speed curve $preset midpoint out of bounds: $evaluated", evaluated in 0.25f..4f)
        }
    }
}
