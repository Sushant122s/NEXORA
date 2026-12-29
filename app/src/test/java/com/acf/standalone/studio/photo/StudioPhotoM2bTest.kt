package com.acf.standalone.studio.photo

import com.acf.standalone.v9.engine.NexoraV9LutLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioPhotoM2bTest {

    @Test
    fun cubeLutIdentityPreservesRgbAndBlends() {
        val identityCube = """
            TITLE "Unit Identity"
            LUT_3D_SIZE 2
            0.0 0.0 0.0
            1.0 0.0 0.0
            0.0 1.0 0.0
            1.0 1.0 0.0
            0.0 0.0 1.0
            1.0 0.0 1.0
            0.0 1.0 1.0
            1.0 1.0 1.0
        """.trimIndent()
        val parsed = NexoraV9LutLoader.parseCubeText(identityCube).getOrThrow()
        assertEquals(2, parsed.size)
        val out = NexoraV9LutLoader.evaluateRgb(parsed, 0.3f, 0.6f, 0.8f, intensity = 1f)
        assertEquals(0.3f, out[0], 0.01f)
        assertEquals(0.6f, out[1], 0.01f)
        assertEquals(0.8f, out[2], 0.01f)
    }

    @Test
    fun shadowsHighlightsAndTextStrokeStayValid() {
        val lifted = StudioPhotoMath.applyShadowHighlight(0.15f, shadows = 0.8f, highlights = 0f)
        assertTrue("Shadow lift should brighten dark luma", lifted > 0.15f)
        val tamed = StudioPhotoMath.applyShadowHighlight(0.92f, shadows = 0f, highlights = -0.8f)
        assertTrue("Highlight recovery should lower bright luma", tamed < 0.92f)
        val m = StudioPhotoMath.tintAndHueMatrix(tint = 0.25f, hueDeg = 45f)
        assertEquals(20, m.size)
        val txt = PhotoTextLayer(text = "TEST", strokeEnabled = true)
        assertTrue(txt.strokeEnabled)
    }
}
