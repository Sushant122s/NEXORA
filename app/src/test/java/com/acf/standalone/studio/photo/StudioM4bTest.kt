package com.acf.standalone.studio.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioM4bTest {

    @Test
    fun exportDimensionsScaleProportionally() {
        assertEquals(2000 to 1000, StudioPhotoMath.computeExportDimensions(2000, 1000, PhotoExportScale.ORIGINAL))
        assertEquals(1500 to 750, StudioPhotoMath.computeExportDimensions(2000, 1000, PhotoExportScale.SCALE_75))
        assertEquals(1000 to 500, StudioPhotoMath.computeExportDimensions(2000, 1000, PhotoExportScale.SCALE_50))
        assertEquals(1080 to 540, StudioPhotoMath.computeExportDimensions(2000, 1000, PhotoExportScale.HD_1080))
        assertEquals(800 to 600, StudioPhotoMath.computeExportDimensions(800, 600, PhotoExportScale.HD_1080))
    }

    @Test
    fun posterizeStaysBoundedAndQuantizes() {
        assertEquals(0, StudioPhotoMath.posterizeChannel(0, 5))
        assertEquals(255, StudioPhotoMath.posterizeChannel(255, 5))
        val q = StudioPhotoMath.posterizeChannel(120, 5)
        assertTrue(q in 0..255)
        assertEquals(5, PhotoCreativeFx.values().size)
    }
}
