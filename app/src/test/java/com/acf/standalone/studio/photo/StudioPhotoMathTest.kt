package com.acf.standalone.studio.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioPhotoMathTest {

    @Test
    fun straightenAndToneClampingStayBounded() {
        assertEquals(-45f, StudioPhotoMath.clampStraighten(-90f), 1e-4f)
        assertEquals(45f, StudioPhotoMath.clampStraighten(120f), 1e-4f)
        assertEquals(12f, StudioPhotoMath.clampStraighten(12f), 1e-4f)

        assertTrue(StudioPhotoMath.effectiveBrightness(1f, 1f, 1f) <= 1f)
        assertTrue(StudioPhotoMath.effectiveBrightness(-1f, -1f, 0f) >= -1f)
        assertTrue(StudioPhotoMath.effectiveContrast(1f, 0f, 1f) <= 1f)
        assertTrue(StudioPhotoMath.effectiveContrast(-1f, 1f, 0f) >= -1f)
    }

    @Test
    fun collageCellsMatchSlotCountAndStayInsideCanvas() {
        CollageLayout.values().forEach { layout ->
            val cells = StudioPhotoMath.computeCollageCells(layout, gapNorm = 0.02f)
            assertEquals(layout.slotCount, cells.size)
            cells.forEach { r ->
                assertTrue("Left >= 0", r.left >= 0f)
                assertTrue("Top >= 0", r.top >= 0f)
                assertTrue("Right <= 1", r.right <= 1f)
                assertTrue("Bottom <= 1", r.bottom <= 1f)
                assertTrue("Positive width", r.right > r.left)
                assertTrue("Positive height", r.bottom > r.top)
            }
        }
    }
}
