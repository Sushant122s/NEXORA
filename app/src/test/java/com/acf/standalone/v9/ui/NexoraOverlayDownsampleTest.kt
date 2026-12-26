package com.acf.standalone.v9.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraOverlayDownsampleTest {

    @Test
    fun testInSampleSizePreventsFullResolutionOom() {
        // 48MP image (8000x6000) decoded for maxSide=720 must downsample significantly by power-of-two
        val s48mp = calculateOverlayInSampleSize(8000, 6000, 720)
        assertTrue("Expected inSampleSize >= 8 for 8000x6000 -> 720, got $s48mp", s48mp >= 8)
        assertEquals("inSampleSize must be power of two", 0, s48mp and (s48mp - 1))

        // 4K image (3840x2160) -> maxSide=720
        val s4k = calculateOverlayInSampleSize(3840, 2160, 720)
        assertTrue("Expected inSampleSize >= 4 for 4K -> 720, got $s4k", s4k >= 4)

        // Small image stays at full quality (inSampleSize = 1)
        assertEquals(1, calculateOverlayInSampleSize(320, 240, 720))

        // Zero or negative inputs fail safely to 1
        assertEquals(1, calculateOverlayInSampleSize(0, 1000, 720))
        assertEquals(1, calculateOverlayInSampleSize(-10, -10, 720))
        assertEquals(1, calculateOverlayInSampleSize(1000, 1000, 0))
    }
}
