package com.acf.standalone.studio.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioV12PhotoProTest {

    @Test
    fun computeRgbHistogram_separatesChannelsAndNormalizes() {
        // Pure red + pure blue pixels -> red peaks high, blue peaks high, green peaks at 0
        val px = intArrayOf(
            0xFFFF0000.toInt(),
            0xFFFF0000.toInt(),
            0xFF0000FF.toInt()
        )
        val hist = StudioPhotoMath.computeRgbHistogram(px, binCount = 16)
        assertEquals(16, hist.red.size)
        assertEquals(16, hist.green.size)
        assertEquals(16, hist.blue.size)
        // Counts: rCnt[15]=2, bCnt[15]=1, gCnt[0]=3 -> maxCount=3
        assertEquals(1f, hist.green[0], 0.001f)
        assertEquals(2f / 3f, hist.red[15], 0.001f)
        assertEquals(1f / 3f, hist.blue[15], 0.001f)
        assertEquals(0f, hist.green[15], 0.001f)
    }

    @Test
    fun computeRgbHistogram_emptyInputReturnsZeroBins() {
        val hist = StudioPhotoMath.computeRgbHistogram(IntArray(0), binCount = 12)
        assertEquals(12, hist.red.size)
        assertTrue(hist.red.all { it == 0f })
        assertTrue(hist.green.all { it == 0f })
        assertTrue(hist.blue.all { it == 0f })
    }

    @Test
    fun photoRecipe_preservesFieldsCleanly() {
        val adj = PhotoAdjustState(contrast = 0.25f, vibrance = 0.3f, grain = 0.1f)
        val r = PhotoRecipe(
            name = "Moody Blue",
            filterName = "COOL",
            filterIntensity = 0.75f,
            creativeFxName = "NONE",
            adjust = adj
        )
        assertEquals("Moody Blue", r.name)
        assertEquals("COOL", r.filterName)
        assertEquals(0.75f, r.filterIntensity, 0.001f)
        assertEquals(0.25f, r.adjust.contrast, 0.001f)
        assertTrue(r.id.isNotBlank())
    }

    @Test
    fun collageAspect_dimensionsAndRatiosAreValid() {
        assertEquals(1f, CollageAspect.SQUARE.outW.toFloat() / CollageAspect.SQUARE.outH, 0.001f)
        assertEquals(0.8f, CollageAspect.FEED_4_5.outW.toFloat() / CollageAspect.FEED_4_5.outH, 0.001f)
        assertEquals(9f / 16f, CollageAspect.REEL_9_16.outW.toFloat() / CollageAspect.REEL_9_16.outH, 0.001f)
        assertEquals(16f / 9f, CollageAspect.YT_16_9.outW.toFloat() / CollageAspect.YT_16_9.outH, 0.001f)
    }

    @Test
    fun photoTextLayer_defaultsSupportBgPill() {
        val layer = PhotoTextLayer(text = "Title", bgEnabled = true, rotationDeg = 12f)
        assertTrue(layer.bgEnabled)
        assertEquals(12f, layer.rotationDeg, 0.001f)
    }
}
