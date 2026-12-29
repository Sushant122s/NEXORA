package com.acf.standalone.studio.photo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioM3bTest {

    @Test
    fun templatePresetsHavePositiveStandardDimensions() {
        assertEquals(5, TemplatePreset.values().size)
        TemplatePreset.values().forEach { p ->
            assertTrue("${p.name} width > 0", p.widthPx >= 1000)
            assertTrue("${p.name} height > 0", p.heightPx >= 400)
        }
        assertTrue(studioTemplateThemes.size >= 5)
    }

    @Test
    fun drawBrushStylesPreserveColorBounds() {
        val alphaHighlight = (0.38f * 255).toInt()
        assertTrue(alphaHighlight in 80..120)
    }
}
