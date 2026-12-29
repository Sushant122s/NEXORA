package com.acf.standalone.studio.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioM4aTest {

    @Test
    fun grainIsDeterministicAndBounded() {
        val g1 = StudioPhotoMath.deterministicGrain(42, 0.8f)
        val g2 = StudioPhotoMath.deterministicGrain(42, 0.8f)
        assertEquals(g1, g2, 1e-6f)
        assertTrue(g1 in -0.17f..0.17f)
        assertEquals(0f, StudioPhotoMath.deterministicGrain(42, 0f), 1e-6f)
    }

    @Test
    fun vibranceBoostsMutedMoreThanSaturated() {
        val mutedGain = StudioPhotoMath.vibranceGain(0.5f, 0.48f, 0.46f, 0.8f)
        val vividGain = StudioPhotoMath.vibranceGain(1.0f, 0.0f, 0.0f, 0.8f)
        assertTrue("Muted gain ($mutedGain) should exceed vivid gain ($vividGain)", mutedGain > vividGain)
        assertEquals(3, DrawBrushStyle.values().size)
    }
}
