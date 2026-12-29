package com.acf.standalone.v9.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraEditorEngineUnitTest {

    @Test
    fun testTimecodeFormatting() {
        assertEquals("00:00", formatTimecode(0L))
        assertEquals("00:05", formatTimecode(5400L))
        assertEquals("01:05", formatTimecode(65_000L))
        assertEquals("02:06", formatTimecode(126_900L))
    }

    @Test
    fun testKeyframeLinearAndEaseInterpolation() {
        val base = EvaluatedTransform(1f, 0f, 0f, 0f, 1f)
        val kfsLinear = listOf(
            ClipKeyframe(timeMs = 0L, scale = 1f, offsetX = 0f, easing = KeyframeEasing.LINEAR),
            ClipKeyframe(timeMs = 1000L, scale = 2f, offsetX = 100f, easing = KeyframeEasing.LINEAR)
        )
        val midLinear = NexoraKeyframeEngine.evaluateTransform(kfsLinear, base, 500L)
        assertEquals(1.5f, midLinear.scale, 0.01f)
        assertEquals(50f, midLinear.offsetX, 0.5f)

        val kfsEaseIn = listOf(
            ClipKeyframe(timeMs = 0L, scale = 1f, easing = KeyframeEasing.EASE_IN),
            ClipKeyframe(timeMs = 1000L, scale = 2f, easing = KeyframeEasing.EASE_IN)
        )
        val midEaseIn = NexoraKeyframeEngine.evaluateTransform(kfsEaseIn, base, 500L)
        val expectedEaseInScale = 1f + com.acf.standalone.v9.engine.NexoraV9KeyframeTrack.applyEasing(
            0.5f,
            com.acf.standalone.v9.engine.V9EasingType.EASE_IN
        )
        assertEquals(expectedEaseInScale, midEaseIn.scale, 0.005f)
        assertTrue("Ease-in midpoint should lag behind linear midpoint", midEaseIn.scale < midLinear.scale)
    }

    @Test
    fun testBeatDetectionFindsPeaksWithMinSpacing() {
        val wave = listOf(0.2f, 0.9f, 0.3f, 0.2f, 0.85f, 0.1f, 0.2f, 0.95f, 0.2f)
        val beats = NexoraAudioTrackEngine.detectBeatsMs(wave, durationMs = 4500L, threshold = 0.7f)
        assertTrue("Expected at least 3 beats", beats.size >= 3)
        for (i in 1 until beats.size) {
            assertTrue("Beats must respect 380ms min gap", beats[i] - beats[i - 1] >= 380L)
        }
    }

    @Test
    fun testUndoRedoHistoryStack() {
        val history = NexoraEditorHistory(maxSteps = 10)
        val s1 = EditorSnapshot(
            emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
            null, null, null, null, null, false, false, false,
            PreviewAspect.ORIGINAL, CanvasBackgroundState()
        )
        val s2 = s1.copy(mainTrackMuted = true, aspect = PreviewAspect.PORTRAIT_9_16)

        assertFalse(history.canUndo)
        history.push(s1)
        assertTrue(history.canUndo)

        val undone = history.undo(s2)
        assertNotNull(undone)
        assertEquals(PreviewAspect.ORIGINAL, undone!!.aspect)
        assertTrue(history.canRedo)

        val redone = history.redo(undone)
        assertNotNull(redone)
        assertEquals(PreviewAspect.PORTRAIT_9_16, redone!!.aspect)
        assertTrue(redone.mainTrackMuted)
    }

    @Test
    fun testSrtParseAndFormatRoundTrip() {
        val sample = "1\n00:00:01,000 --> 00:00:03,500\nHello NEXORA\n\n2\n00:00:04,000 --> 00:00:06,250\nLine Two"
        val items = NexoraSrtHelper.parseSrt(sample)
        assertEquals(2, items.size)
        assertEquals("Hello NEXORA", items[0].text)
        assertEquals(1000L, items[0].startTimelineMs)
        assertEquals(2500L, items[0].durationMs)

        val formatted = NexoraSrtHelper.formatSrt(items)
        assertTrue(formatted.contains("00:00:01,000 --> 00:00:03,500"))
        assertTrue(formatted.contains("Line Two"))
    }

    @Test
    fun testOfflineAutoCutRespectsMinSegmentLength() {
        val wave = listOf(0.1f, 0.9f, 0.1f, 0.1f, 0.95f, 0.1f, 0.1f, 0.92f, 0.1f)
        val cuts = NexoraOfflineAutoCut.computeSplitPointsMs(
            waveform = wave,
            clipDurationMs = 9000L,
            threshold = 0.7f,
            minSegmentMs = 1500L
        )
        assertTrue("Expected at least 2 valid AutoCut points", cuts.size >= 2)
        var prev = 0L
        for (c in cuts) {
            assertTrue("Segment must be >= 1500ms", c - prev >= 1500L)
            prev = c
        }
        assertTrue("Final tail segment must be >= 1500ms", 9000L - prev >= 1500L)
    }

    @Test
    fun testNleCloseAudioGaps() {
        val starts = NexoraNleOps.packGapOffsets(listOf(9000L to 2000L, 2000L to 3000L))
        assertEquals(0L, starts[0])
        assertEquals(3000L, starts[1])
    }

    @Test
    fun testNleSlipAndRollEdit() {
        val (ns, ne) = NexoraNleOps.slipWindow(2000L, 5000L, 10000L, 1000L)
        assertEquals(3000L, ns)
        assertEquals(6000L, ne)

        val (leftEnd, rightStart) = NexoraNleOps.rollWindow(
            leftStartMs = 2000L, leftEndMs = 5000L, leftSourceDurMs = 10000L,
            rightStartMs = 1000L, rightEndMs = 5000L, deltaMs = 500L
        )
        assertEquals(5500L, leftEnd)
        assertEquals(1500L, rightStart)
    }

    @Test
    fun testNleRippleDeleteShiftsSubsequentAudio() {
        assertEquals(1000L, NexoraNleOps.rippleShiftStart(startMs = 5000L, cutStartMs = 0L, removedDurMs = 4000L))
        assertEquals(1500L, NexoraNleOps.rippleShiftStart(startMs = 1500L, cutStartMs = 0L, removedDurMs = 4000L))
    }

    @Test
    fun testExportEstimatedSizeMb() {
        val mb30 = NexoraVideoParityMath.estimateExportSizeMb(durationMs = 22_000L, bitrateMbps = 19, fps = 30, opticalFlow = false)
        val mb60 = NexoraVideoParityMath.estimateExportSizeMb(durationMs = 22_000L, bitrateMbps = 60, fps = 60, opticalFlow = true)
        assertTrue("30fps 19Mbps 22s should be ~50MB", mb30 in 45..60)
        assertTrue("60fps 60Mbps should be larger than 30fps 19Mbps", mb60 > mb30 * 3)
    }

    @Test
    fun testLiveSpinLoopAnimationEvaluation() {
        val mid = NexoraVideoParityMath.evaluateComboAnim(ComboAnimPreset.SPIN_LOOP, localMs = 800L, animDurationMs = 5000L)
        assertEquals(180f, mid.rotationDeg, 1f)
        val after = NexoraVideoParityMath.evaluateComboAnim(ComboAnimPreset.SPIN_LOOP, localMs = 6000L, animDurationMs = 5000L)
        assertEquals(0f, after.rotationDeg, 0.01f)
    }

    @Test
    fun testCanvasSnapCrosshairDetection() {
        val centered = NexoraVideoParityMath.detectCenterSnap(offsetX = 4f, offsetY = -3f)
        assertTrue(centered.snapCenterX && centered.snapCenterY)
        val off = NexoraVideoParityMath.detectCenterSnap(offsetX = 40f, offsetY = 2f)
        assertFalse(off.snapCenterX)
        assertTrue(off.snapCenterY)
    }

    @Test
    fun testMagneticLinkRippleSync() {
        assertEquals(1000L, NexoraVideoParityMath.shiftLinkedStartMs(5000L, cutStartMs = 0L, removedDurMs = 4000L))
        assertEquals(null, NexoraVideoParityMath.shiftLinkedStartMs(2000L, cutStartMs = 0L, removedDurMs = 4000L))
        assertEquals(500L, NexoraVideoParityMath.shiftLinkedStartMs(500L, cutStartMs = 1000L, removedDurMs = 3000L))
    }
}
