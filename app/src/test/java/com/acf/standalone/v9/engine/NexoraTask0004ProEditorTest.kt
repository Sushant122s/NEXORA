package com.acf.standalone.v9.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0004ProEditorTest {

    @Test
    fun testBuildReverseArgsWithAudioAndTrim() {
        val cmd = NexoraReverseClipProcessor.buildReverseArgs(
            ffmpegPath = "/data/lib/libacf_ffmpeg.so",
            inputPath = "/cache/my input clip.mp4",
            outputPath = "/cache/my output rev.mp4",
            trimStartMs = 1500L,
            trimEndMs = 4500L,
            hasAudio = true
        )
        assertTrue(cmd.contains("-ss"))
        assertTrue(cmd.contains("1.500"))
        assertTrue(cmd.contains("-t"))
        assertTrue(cmd.contains("3.000"))
        assertTrue(cmd.contains("reverse"))
        assertTrue(cmd.contains("areverse"))
        assertFalse(cmd.contains("-an"))
        assertEquals("/cache/my output rev.mp4", cmd.last())
    }

    @Test
    fun testBuildReverseArgsSilentFullClip() {
        val cmd = NexoraReverseClipProcessor.buildReverseArgs(
            ffmpegPath = "/data/lib/libacf_ffmpeg.so",
            inputPath = "/cache/in.mp4",
            outputPath = "/cache/out.mp4",
            trimStartMs = 0L,
            trimEndMs = 0L,
            hasAudio = false
        )
        assertFalse(cmd.contains("-ss"))
        assertFalse(cmd.contains("-t"))
        assertTrue(cmd.contains("reverse"))
        assertTrue(cmd.contains("-an"))
        assertFalse(cmd.contains("areverse"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun testBuildReverseArgsRejectsInvalidTrimRange() {
        NexoraReverseClipProcessor.buildReverseArgs(
            ffmpegPath = "/data/lib/libacf_ffmpeg.so",
            inputPath = "/cache/in.mp4",
            outputPath = "/cache/out.mp4",
            trimStartMs = 5000L,
            trimEndMs = 3000L,
            hasAudio = true
        )
    }

    @Test
    fun testExportPreflightStorageAndFps() {
        assertEquals(setOf(24, 25, 30, 50, 60), NexoraExportPreflight.SUPPORTED_FPS)
        assertEquals(1080, NexoraExportPreflight.evenDimension(1081))
        assertEquals(720, NexoraExportPreflight.evenDimension(720))

        val req = NexoraExportPreflight.estimateRequiredBytes(durationMs = 60_000L, bitrateMbps = 10)
        assertTrue(req >= NexoraExportPreflight.MIN_SAFETY_MARGIN_BYTES)
        assertTrue(NexoraExportPreflight.hasEnoughStorage(req, req))
        assertFalse(NexoraExportPreflight.hasEnoughStorage(req - 1L, req))

        assertTrue(NexoraExportPreflight.validateExportRequest(10_000L, 10, 25, 200L * 1024L * 1024L).isSuccess)
        assertTrue(NexoraExportPreflight.validateExportRequest(10_000L, 10, 50, 200L * 1024L * 1024L).isSuccess)
        assertTrue(NexoraExportPreflight.validateExportRequest(100L, 10, 30, 200L * 1024L * 1024L).isFailure)
        assertTrue(NexoraExportPreflight.validateExportRequest(10_000L, 10, 120, 200L * 1024L * 1024L).isFailure)
        assertTrue(NexoraExportPreflight.validateExportRequest(60_000L, 20, 30, 10L * 1024L * 1024L).isFailure)
    }

    @Test
    fun testSupportedFrameDropFpsAndOverlayTimingBounds() {
        listOf(24, 25, 30, 50, 60).forEach { fps ->
            assertTrue("Expected $fps FPS to be supported", NexoraV9ExportEngine.isSupportedFrameDropFps(fps))
        }
        listOf(0, -1, 15, 48, 120).forEach { fps ->
            assertFalse("Expected $fps FPS to be rejected", NexoraV9ExportEngine.isSupportedFrameDropFps(fps))
        }

        assertFalse(NexoraV9ExportEngine.isOverlayVisibleAt(999L, 1000L, 3000L))
        assertTrue(NexoraV9ExportEngine.isOverlayVisibleAt(1000L, 1000L, 3000L))
        assertTrue(NexoraV9ExportEngine.isOverlayVisibleAt(2000L, 1000L, 3000L))
        assertTrue(NexoraV9ExportEngine.isOverlayVisibleAt(3000L, 1000L, 3000L))
        assertFalse(NexoraV9ExportEngine.isOverlayVisibleAt(3001L, 1000L, 3000L))
    }
}
