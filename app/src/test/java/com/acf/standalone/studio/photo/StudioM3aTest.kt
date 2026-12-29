package com.acf.standalone.studio.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioM3aTest {

    @Test
    fun retouchMathClampsAndExpandsSafely() {
        assertEquals(0f, StudioRetouchMath.clampStrength(-0.5f), 1e-4f)
        assertEquals(1f, StudioRetouchMath.clampStrength(2.5f), 1e-4f)
        val r = StudioRetouchMath.expandRect(-10, -5, 100, 120, padRatio = 0.2f, maxW = 110, maxH = 125)
        assertTrue("Left clamped >= 0", r[0] >= 0)
        assertTrue("Top clamped >= 0", r[1] >= 0)
        assertTrue("Right clamped <= maxW", r[2] <= 110)
        assertTrue("Bottom clamped <= maxH", r[3] <= 125)
        val rad = StudioRetouchMath.eyeGlowRadius(faceWidthPx = 200f, strength = 0.5f)
        assertTrue("Eye glow radius sensible: $rad", rad in 15f..30f)
    }

    @Test
    fun retouchModesCoverCorePortraitWorkflows() {
        assertEquals(3, RetouchMode.values().size)
    }
}
