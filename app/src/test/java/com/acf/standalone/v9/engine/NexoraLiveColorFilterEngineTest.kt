package com.acf.standalone.v9.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM verification tests for real-time live Filter, Color Adjust & FX preview matrix composition.
 */
class NexoraLiveColorFilterEngineTest {

    @Test
    fun neutralSettings_returnNullForZeroPreviewOverhead() {
        val result = NexoraLiveColorFilterEngine.buildCombinedMatrix(
            filterName = "NONE",
            filterIntensity = 0.7f,
            brightness = 0f,
            contrastDelta = 0f,
            saturationDelta = 0f,
            warmthValue = 0f,
            autoEnhance = false,
            fxPresetId = ""
        )
        assertNull(result)
    }

    @Test
    fun noirFilter_desaturatesRgbChannelsEvenly() {
        val m = NexoraLiveColorFilterEngine.buildCombinedMatrix(
            filterName = "NOIR",
            filterIntensity = 1f,
            brightness = 0f,
            contrastDelta = 0f,
            saturationDelta = 0f,
            warmthValue = 0f,
            autoEnhance = false,
            fxPresetId = ""
        )
        assertNotNull(m)
        // Red/Green/Blue rows should have identical luminance weights
        assertEquals(m!![0], m[5], 0.001f)
        assertEquals(m[5], m[10], 0.001f)
        assertEquals(m[1], m[6], 0.001f)
    }

    @Test
    fun manualAdjustAndWarmth_produceValid20ElementColorMatrix() {
        val m = NexoraLiveColorFilterEngine.buildCombinedMatrix(
            filterName = "CINEMA",
            filterIntensity = 0.8f,
            brightness = 0.15f,
            contrastDelta = 0.25f,
            saturationDelta = 0.1f,
            warmthValue = 0.4f,
            autoEnhance = true,
            fxPresetId = ""
        )
        assertNotNull(m)
        assertEquals(20, m!!.size)
        assertTrue("Alpha scale must remain 1", kotlin.math.abs(m[18] - 1f) < 0.001f)
        assertTrue("Matrix values must all be finite", m.all { it.isFinite() })
    }

    @Test
    fun blendWithIdentity_zeroReturnsExactIdentity() {
        val target = NexoraLiveColorFilterEngine.filterMatrix("VIVID", 1f)
        val blended = NexoraLiveColorFilterEngine.blendWithIdentity(target, 0f)
        val id = NexoraLiveColorFilterEngine.identity()
        for (i in 0 until 20) {
            assertEquals(id[i], blended[i], 0.0001f)
        }
    }
}
