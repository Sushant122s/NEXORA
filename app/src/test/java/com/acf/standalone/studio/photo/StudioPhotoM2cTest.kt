package com.acf.standalone.studio.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioPhotoM2cTest {

    @Test
    fun histogramBinsNormalizeAndHandleEmptyInput() {
        val empty = StudioPhotoMath.computeHistogramBins(IntArray(0), binCount = 24)
        assertEquals(24, empty.size)
        assertTrue(empty.all { it == 0f })

        val sample = intArrayOf(
            0xFF000000.toInt(),
            0xFF000000.toInt(),
            0xFF808080.toInt(),
            0xFFFFFFFF.toInt()
        )
        val bins = StudioPhotoMath.computeHistogramBins(sample, binCount = 16)
        assertEquals(16, bins.size)
        assertEquals(1.0f, bins[0], 1e-4f)
        assertTrue("All bins within [0,1]", bins.all { it in 0f..1f })
    }

    @Test
    fun shapeLayerAndFocusBlurBoundsAreValid() {
        val s = PhotoShapeLayer(kind = PhotoShapeKind.BADGE_SUB, sizeRatio = 0.18f)
        assertEquals(PhotoShapeKind.BADGE_SUB, s.kind)
        assertEquals(6, PhotoShapeKind.values().size)
        val adj = PhotoAdjustState(focusBlur = 0.45f)
        assertTrue(adj.focusBlur in 0f..1f)
    }
}
