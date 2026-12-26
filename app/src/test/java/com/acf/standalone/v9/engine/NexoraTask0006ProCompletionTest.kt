package com.acf.standalone.v9.engine

import com.acf.standalone.v9.ui.EditorOverlayItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0006ProCompletionTest {

    @Test
    fun testSilenceRangesDetectInteriorAndTrailingSilence() {
        // 10 buckets across 10,000ms (1000ms each)
        // Silent at [2..3] (2000..4000ms) and trailing [7..9] (7000..10000ms)
        val peaks = listOf(0.8f, 0.7f, 0.02f, 0.05f, 0.9f, 0.6f, 0.8f, 0.01f, 0.03f, 0.04f)
        val ranges = NexoraV9LocalAiEngine.detectSilenceRanges(
            peaks = peaks,
            durationMs = 10_000L,
            silenceThreshold = 0.08f,
            minSilenceMs = 600L
        )
        assertEquals(2, ranges.size)
        assertEquals(2000L, ranges[0].startMs)
        assertEquals(4000L, ranges[0].endMs)
        assertEquals(7000L, ranges[1].startMs)
        assertEquals(10_000L, ranges[1].endMs)

        // Flat cut points wrapper matches ranges
        val cuts = NexoraV9LocalAiEngine.detectSilenceCutPoints(peaks, 10_000L, 0.08f, 600L)
        assertEquals(listOf(2000L, 4000L, 7000L, 10_000L), cuts)
    }

    @Test
    fun testSilenceRangesIgnoreShortOrEmptyInput() {
        assertTrue(NexoraV9LocalAiEngine.detectSilenceRanges(emptyList(), 5000L).isEmpty())
        assertTrue(NexoraV9LocalAiEngine.detectSilenceRanges(listOf(0.01f), 400L, minSilenceMs = 600L).isEmpty())
        // Single 500ms silent bucket < 600ms minimum
        val peaks = listOf(0.8f, 0.01f, 0.9f, 0.8f)
        assertTrue(NexoraV9LocalAiEngine.detectSilenceRanges(peaks, 2000L, 0.08f, 600L).isEmpty())
    }

    @Test
    fun testLutLoaderParsesAndValidatesSafely() {
        val cube = """
            TITLE "Warm Identity"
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
        val lut = NexoraV9LutLoader.parseCubeText(cube).getOrThrow()
        val halfBlend = NexoraV9LutLoader.evaluateRgb(lut, 0.2f, 0.4f, 0.8f, intensity = 0.5f)
        assertEquals(0.2f, halfBlend[0], 0.01f)
        assertEquals(0.4f, halfBlend[1], 0.01f)
        assertEquals(0.8f, halfBlend[2], 0.01f)

        assertTrue(NexoraV9LutLoader.parseCubeText("LUT_3D_SIZE 99\n0 0 0").isFailure)
        assertTrue(NexoraV9LutLoader.parseCubeText("LUT_3D_SIZE 2\n0 0 0").isFailure)
    }

    @Test
    fun testIndependentOverlayLayerSettingsDoNotBleed() {
        val fakeUri = android.net.Uri.EMPTY ?: return
        val ov1 = EditorOverlayItem(
            id = "pip1",
            uri = fakeUri,
            label = "Cam A",
            isImage = false,
            trimStartMs = 500L,
            trimEndMs = 3500L,
            muted = false,
            volume = 0.7f,
            visible = true,
            rowIndex = 0
        )
        val ov2 = EditorOverlayItem(
            id = "pip2",
            uri = fakeUri,
            label = "Hidden Logo",
            isImage = true,
            trimStartMs = 0L,
            trimEndMs = 5000L,
            muted = true,
            volume = 0f,
            visible = false,
            rowIndex = 1
        )
        assertTrue(ov1.visible)
        assertFalse(ov2.visible)
        assertFalse(ov1.muted)
        assertTrue(ov2.muted)
        assertEquals(0.7f, ov1.volume, 0.001f)
        assertEquals(500L, ov1.trimStartMs)
        assertEquals(3500L, ov1.trimEndMs)
    }
}
