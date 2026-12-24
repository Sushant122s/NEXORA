package com.acf.standalone

import com.acf.standalone.v9.ai.CaptionSegment
import com.acf.standalone.v9.ai.NexoraV9KaraokeEngine
import com.acf.standalone.v9.engine.*
import com.acf.standalone.v9.ui.V9RenderSnapshot
import org.junit.Assert.*
import org.junit.Test

class NexoraV9EngineUnitTest {

    @Test
    fun testTimelineSplitDuplicateDeleteTrimSnap() {
        val engine = NexoraV9TimelineEngine()
        engine.initPrimaryVideo(10_000L, "Main")
        assertTrue(engine.splitAt(4_000L, V9TrackType.VIDEO))
        val clips = engine.getClips(V9TrackType.VIDEO)
        assertEquals(2, clips.size)
        assertEquals(4_000L, clips[0].endMs)

        assertTrue(engine.trimEnd(clips[0].id, -500L))
        assertEquals(3_500L, engine.getClips(V9TrackType.VIDEO).first { it.id == clips[0].id }.endMs)

        val dup = engine.duplicate(clips[0].id)
        assertNotNull(dup)
        assertEquals(3, engine.getClips(V9TrackType.VIDEO).size)
        assertEquals(4_000L, engine.snapToNearest(4_080L, listOf(4_000L), 160L))
        assertTrue(engine.delete(dup!!.id))
    }

    @Test
    fun testUndoRedoAndKeyframeInterpolation() {
        val stack = V9UndoRedoStack<Int>(maxHistory = 5)
        stack.push(1); stack.push(2)
        assertEquals(2, stack.undo(3))
        assertEquals(3, stack.redo(2))

        val kf = NexoraV9KeyframeTrack()
        kf.addOrUpdate(V9Keyframe(0L, scale = 1f, alpha = 0f))
        kf.addOrUpdate(V9Keyframe(2_000L, scale = 2f, alpha = 1f))
        val mid = kf.evaluateAt(1_000L)
        assertEquals(1.5f, mid.scale, 0.01f)
        assertEquals(0.5f, mid.alpha, 0.01f)
    }

    @Test
    fun testAudioBeatsSpeedCurvesAndKaraoke() {
        val audio = NexoraV9AudioEngine()
        audio.autoGenerateBeats(10_000L, 120f)
        assertTrue(audio.getBeatMarkers().size >= 19)
        val cfg = V9AudioConfig(baseVolume = 1f, fadeInMs = 1_000L, fadeOutMs = 1_000L)
        assertEquals(0.5f, audio.evaluateVolumeAt(500L, 10_000L, cfg), 0.05f)

        val hero = NexoraV9VisualFxEngine.speedCurves.first { it.id == "hero" }
        assertEquals(0.35f, NexoraV9VisualFxEngine.evaluateCurveSpeed(hero, 0.5f), 0.05f)

        val words = NexoraV9KaraokeEngine.splitToWords(CaptionSegment(0L, 3_000L, "Hello Nexora Studio"))
        assertEquals(3, words.size)
        assertEquals(0, NexoraV9KaraokeEngine.activeWordIndex(words, 100L))
    }

    @Test
    fun testRealCubeLutParserAndTrilinearEval() {
        val cube = """
            TITLE "Identity2"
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
        val parsed = NexoraV9LutLoader.parseCubeText(cube).getOrThrow()
        assertEquals("Identity2", parsed.title)
        assertEquals(2, parsed.size)
        val out = NexoraV9LutLoader.evaluateRgb(parsed, 0.5f, 0.25f, 0.75f, 1f)
        assertEquals(0.5f, out[0], 0.01f)
        assertEquals(0.25f, out[1], 0.01f)
        assertEquals(0.75f, out[2], 0.01f)

        assertTrue(NexoraV9LutLoader.parseCubeText("LUT_3D_SIZE 33\n0 0 0").isFailure)
    }

    @Test
    fun testExportEditDetection() {
        val clean = V9RenderSnapshot()
        assertFalse(NexoraV9ExportEngine.hasVisualOrAudioEdits(clean, 0f, false, false, null))
        assertTrue(NexoraV9ExportEngine.hasVisualOrAudioEdits(clean.copy(contrast = 1.2f), 0f, false, false, null))
        assertTrue(NexoraV9ExportEngine.hasVisualOrAudioEdits(clean, 90f, false, false, null))
    }

    @Test
    fun testMultiTrackRippleCopyPasteAndStates() {
        val engine = NexoraV9TimelineEngine()
        engine.initPrimaryVideo(12_000L, "Main", "content://video/1")
        assertTrue(engine.splitAt(4_000L, V9TrackType.VIDEO))
        assertTrue(engine.splitAt(8_000L, V9TrackType.VIDEO))
        val clips = engine.getClips(V9TrackType.VIDEO)
        assertEquals(3, clips.size)

        // Ripple delete middle clip (4s..8s) -> third clip shifts to 4s..8s
        assertTrue(engine.rippleDelete(clips[1].id))
        val after = engine.getClips(V9TrackType.VIDEO)
        assertEquals(2, after.size)
        assertEquals(4_000L, after[1].startMs)
        assertEquals(8_000L, after[1].endMs)

        // Copy & Paste onto OVERLAY track
        assertTrue(engine.copyClip(after[0].id))
        val pasted = engine.pasteAt(2_000L, V9TrackType.OVERLAY)
        assertNotNull(pasted)
        assertEquals(1, engine.getClips(V9TrackType.OVERLAY).size)

        // Track lock blocks edits
        engine.setTrackLocked(V9TrackType.OVERLAY, true)
        assertFalse(engine.delete(pasted!!.id))
        engine.setTrackLocked(V9TrackType.OVERLAY, false)
        assertTrue(engine.delete(pasted.id))

        // Mute / Solo audibility
        engine.setTrackMuted(V9TrackType.AUDIO, true)
        assertFalse(engine.isTrackAudible(V9TrackType.AUDIO))
        engine.setTrackSolo(V9TrackType.VIDEO, true)
        assertTrue(engine.isTrackAudible(V9TrackType.VIDEO))

        // Markers + snap
        engine.addMarker(5_000L)
        assertEquals(5_000L, engine.snapToNearest(5_080L, emptyList(), 160L))
    }

    @Test
    fun testDraftSchemaV3RoundTrip() {
        val kfs = listOf(
            V9Keyframe(timeMs = 1000L, scale = 1.35f, offsetX = 12f, offsetY = -8f, rotationDeg = 15f, alpha = 0.8f, volume = 0.6f)
        )
        val multiClips = listOf(
            V9TimelineClip(id = "c1", label = "Clip 1", startMs = 0L, endMs = 3000L, trimInMs = 0L, trimOutMs = 3000L, sourceUri = "content://media/video/10"),
            V9TimelineClip(id = "c2", label = "Clip 2", startMs = 3000L, endMs = 7000L, trimInMs = 0L, trimOutMs = 4000L, sourceUri = "content://media/video/20", isMuted = true)
        )
        val original = V9DraftData(
            videoUriString = "content://media/video/10",
            overlayVideoUriString = "content://media/video/99",
            snapshot = com.acf.standalone.v9.ui.V9RenderSnapshot(brightness = 0.1f, contrast = 1.2f),
            keyframes = kfs,
            clips = multiClips,
            shakeEnabled = true,
            shakeStartMs = 500L,
            shakeEndMs = 3500L,
            shakeIntensity = 0.75f,
            activeAnimMode = "Out",
            activeAnimDurationMs = 2200L,
            canvasZoom = 1.45f
        )
        val json = NexoraV9ProjectStore.serializeDraft(original)
        val restored = NexoraV9ProjectStore.deserializeDraft(json)
        assertEquals(10, restored.schemaVersion)
        assertTrue(restored.shakeEnabled)
        assertEquals(500L, restored.shakeStartMs)
        assertEquals(3500L, restored.shakeEndMs)
        assertEquals(0.75f, restored.shakeIntensity, 0.01f)
        assertEquals("Out", restored.activeAnimMode)
        assertEquals(2200L, restored.activeAnimDurationMs)
        assertEquals(1.45f, restored.canvasZoom, 0.01f)
        assertEquals("content://media/video/99", restored.overlayVideoUriString)
        assertEquals(2, restored.clips.size)
        assertEquals("content://media/video/20", restored.clips[1].sourceUri)
        assertTrue(restored.clips[1].isMuted)
        assertEquals(1, restored.keyframes.size)
        assertEquals(1.35f, restored.keyframes[0].scale, 0.01f)
        assertEquals(15f, restored.keyframes[0].rotationDeg, 0.01f)
        assertEquals(0.8f, restored.keyframes[0].alpha, 0.01f)
    }

    @Test
    fun testPhase4TimelineTrimInvariantsAndOverlapRippleDelete() {
        val engine = NexoraV9TimelineEngine()
        engine.addClip(
            V9TimelineClip(
                id = "v1", label = "Main 1", trackType = V9TrackType.VIDEO,
                startMs = 0L, endMs = 4000L, trimInMs = 500L, trimOutMs = 4500L, sourceDurationMs = 5000L
            )
        )
        engine.addClip(
            V9TimelineClip(
                id = "v_overlap", label = "Overlap", trackType = V9TrackType.VIDEO,
                startMs = 2500L, endMs = 5500L, trimInMs = 0L, trimOutMs = 3000L, sourceDurationMs = 3000L
            )
        )
        engine.addClip(
            V9TimelineClip(
                id = "v_after", label = "After", trackType = V9TrackType.VIDEO,
                startMs = 6000L, endMs = 8000L, trimInMs = 0L, trimOutMs = 2000L, sourceDurationMs = 2000L
            )
        )
        engine.addClip(
            V9TimelineClip(
                id = "a1", label = "BGM", trackType = V9TrackType.AUDIO,
                startMs = 6000L, endMs = 10000L, trimInMs = 0L, trimOutMs = 4000L, sourceDurationMs = 4000L
            )
        )

        // trimStart clamps against startMs >= 0 without desyncing trimInMs
        assertTrue(engine.trimStart("v1", -5000L))
        var v1 = engine.getClips(V9TrackType.VIDEO).first { it.id == "v1" }
        assertEquals(500L, v1.trimInMs)
        assertEquals(0L, v1.startMs)

        // trimEnd clamps against sourceDurationMs (cannot exceed 5000ms)
        assertTrue(engine.trimEnd("v1", 10000L))
        v1 = engine.getClips(V9TrackType.VIDEO).first { it.id == "v1" }
        assertEquals(5000L, v1.trimOutMs)
        assertEquals(5000L, v1.sourceDurationMs)

        // Track state snapshot round-trip
        engine.setTrackMuted(V9TrackType.AUDIO, true)
        engine.setTrackLocked(V9TrackType.OVERLAY, true)
        val snap = engine.createSnapshot()
        engine.setTrackMuted(V9TrackType.AUDIO, false)
        engine.restoreSnapshot(snap)
        assertTrue(engine.getTrackState(V9TrackType.AUDIO).isMuted)
        assertTrue(engine.getTrackState(V9TrackType.OVERLAY).isLocked)

        // Overlap-aware rippleDelete pulls overlapping same-track clip & never moves AUDIO track
        val deletedEnd = v1.endMs
        assertTrue(engine.rippleDelete("v1"))
        val overlapAfter = engine.getClips(V9TrackType.VIDEO).first { it.id == "v_overlap" }
        val vAfter = engine.getClips(V9TrackType.VIDEO).first { it.id == "v_after" }
        val audioAfter = engine.getClips(V9TrackType.AUDIO).first { it.id == "a1" }
        assertEquals(0L, overlapAfter.startMs)
        assertEquals(6000L - deletedEnd, vAfter.startMs)
        assertEquals(6000L, audioAfter.startMs)
    }
}
