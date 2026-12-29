package com.acf.standalone.v9.timeline

import com.acf.standalone.v9.engine.NexoraV9TimelineEngine
import com.acf.standalone.v9.engine.V9TimelineClip
import com.acf.standalone.v9.engine.V9TrackType
import com.acf.standalone.v9.ui.NexoraNleOps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * TASK-0016: Comprehensive pure-JVM unit tests verifying the canonical NLE timeline engine,
 * exact frame-rate rounding, symmetric Roll Edit, Slip/Slide, Lift/Extract, Gaps, Locking,
 * Multi-Selection, Grouping, Full-Snapshot Undo/Redo, and Enhanced Magnetic Snapping.
 */
class NexoraTask0016TimelineTest {

    private fun twoClipEngine(): NexoraV9TimelineEngine = NexoraV9TimelineEngine().apply {
        addClip(
            V9TimelineClip(
                id = "c1", label = "A", trackType = V9TrackType.VIDEO,
                startMs = 0L, endMs = 4000L, trimInMs = 1000L, trimOutMs = 5000L, sourceDurationMs = 8000L
            )
        )
        addClip(
            V9TimelineClip(
                id = "c2", label = "B", trackType = V9TrackType.VIDEO,
                startMs = 4000L, endMs = 8000L, trimInMs = 500L, trimOutMs = 4500L, sourceDurationMs = 8000L
            )
        )
    }

    @Test
    fun frameTimebase_roundTripsAccuratelyAcrossSupportedFps() {
        val eng = NexoraV9TimelineEngine()
        listOf(24, 25, 30, 50, 60).forEach { fps ->
            for (frame in listOf(0L, 1L, 15L, 29L, 30L, 120L, 1800L)) {
                val ms = eng.frameToMs(frame, fps)
                val back = eng.msToFrame(ms, fps)
                assertEquals("FPS=$fps frame=$frame ms=$ms", frame, back)
            }
        }
    }

    @Test
    fun rollEdit_symmetricallyClampsAndPreservesTotalSequenceDuration() {
        val eng = twoClipEngine()
        val originalTotal = eng.totalDurationMs()

        // Try rolling WAY past right clip's trimInMs (500ms) -> must clamp symmetrically to -500ms
        assertTrue(eng.rollEdit("c1", "c2", -2500L))
        val c1 = eng.getClips(V9TrackType.VIDEO).first { it.id == "c1" }
        val c2 = eng.getClips(V9TrackType.VIDEO).first { it.id == "c2" }

        assertEquals("Right clip trimIn clamped at 0", 0L, c2.trimInMs)
        assertEquals("Left clip end must match right clip start", c1.endMs, c2.startMs)
        assertEquals("Total duration MUST be preserved", originalTotal, eng.totalDurationMs())
        assertEquals(3500L, c1.endMs)
        assertEquals(3500L, c2.startMs)
    }

    @Test
    fun nleOpsRollWindow_preventsAsymmetricDurationDrift() {
        // Right clip only has 200ms head handle; requesting -900ms must clamp BOTH sides to -200ms
        val (leftEnd, rightStart) = NexoraNleOps.rollWindow(
            leftStartMs = 0L, leftEndMs = 4000L, leftSourceDurMs = 8000L,
            rightStartMs = 200L, rightEndMs = 4200L,
            deltaMs = -900L
        )
        assertEquals(3800L, leftEnd)
        assertEquals(0L, rightStart)
    }

    @Test
    fun slipEdit_shiftsSourceWindowWithoutChangingTimelineSpan() {
        val eng = twoClipEngine()
        assertTrue(eng.slipEdit("c1", 700L))
        val c1 = eng.getClips(V9TrackType.VIDEO).first { it.id == "c1" }
        assertEquals(0L, c1.startMs)
        assertEquals(4000L, c1.endMs)
        assertEquals(1700L, c1.trimInMs)
        assertEquals(5700L, c1.trimOutMs)
    }

    @Test
    fun slideEdit_movesMiddleClipAndAdjustsNeighborsPreservingOuterBounds() {
        val eng = NexoraV9TimelineEngine().apply {
            addClip(V9TimelineClip(id = "c1", label = "A", startMs = 0L, endMs = 3000L, trimInMs = 0L, trimOutMs = 3000L, sourceDurationMs = 6000L))
            addClip(V9TimelineClip(id = "c2", label = "B", startMs = 3000L, endMs = 5000L, trimInMs = 0L, trimOutMs = 2000L, sourceDurationMs = 5000L))
            addClip(V9TimelineClip(id = "c3", label = "C", startMs = 5000L, endMs = 8000L, trimInMs = 1000L, trimOutMs = 4000L, sourceDurationMs = 6000L))
        }
        assertTrue(eng.slideEdit("c2", 500L))
        val list = eng.getClips(V9TrackType.VIDEO)
        assertEquals(0L, list[0].startMs)
        assertEquals(3500L, list[0].endMs)
        assertEquals(3500L, list[1].startMs)
        assertEquals(5500L, list[1].endMs)
        assertEquals(5500L, list[2].startMs)
        assertEquals(8000L, list[2].endMs)
    }

    @Test
    fun liftAndExtractRange_preserveOrCloseGapsCorrectly() {
        val eng = twoClipEngine()
        assertTrue(eng.liftRange(2000L, 4000L, V9TrackType.VIDEO))
        val lifted = eng.getClips(V9TrackType.VIDEO)
        assertEquals(2000L, lifted[0].endMs)
        assertEquals("Gap preserved before c2", 4000L, lifted[1].startMs)

        // Undo and test extractRange -> gap must close!
        assertTrue(eng.undo())
        assertTrue(eng.extractRange(2000L, 4000L, V9TrackType.VIDEO))
        val extracted = eng.getClips(V9TrackType.VIDEO)
        assertEquals(2000L, extracted[0].endMs)
        assertEquals("Gap closed after extract", 2000L, extracted[1].startMs)
        assertEquals(6000L, eng.totalDurationMs())
    }

    @Test
    fun fullSnapshotUndoRedo_restoresTracksMarkersAndInOutRange() {
        val eng = twoClipEngine()
        val baseTrackCount = eng.getTracks().size
        eng.pushUndo()
        val created = eng.createTrack(V9TrackType.VIDEO, "B-Roll")
        eng.addNamedMarker(2500L, "Beat Drop", 2)
        eng.setInPoint(1000L)
        eng.setOutPoint(6000L)

        assertEquals(baseTrackCount + 1, eng.getTracks().size)
        assertEquals(1, eng.getDetailedMarkers().size)
        assertEquals(1000L, eng.getInPoint())
        assertEquals(6000L, eng.getOutPoint())
        assertNotNull(created.trackId)

        assertTrue(eng.undo())
        assertEquals("Undo must restore track list", baseTrackCount, eng.getTracks().size)
        assertEquals("Undo must restore detailed markers", 0, eng.getDetailedMarkers().size)
        assertNull(eng.getInPoint())
        assertNull(eng.getOutPoint())

        assertTrue(eng.redo())
        assertEquals(baseTrackCount + 1, eng.getTracks().size)
        assertEquals(1000L, eng.getInPoint())
        assertEquals(6000L, eng.getOutPoint())
    }

    @Test
    fun multiSelectToggleRangeAndLocks_respectLockedClips() {
        val eng = twoClipEngine()
        eng.setClipLocked("c1", true)
        assertTrue(eng.toggleClipSelection("c1"))
        assertTrue(eng.toggleClipSelection("c2"))
        assertEquals(setOf("c1", "c2"), eng.getSelectedClipIds())

        // Roll edit involving locked clip must fail
        assertFalse(eng.rollEdit("c1", "c2", 200L))
        // Batch delete must keep locked clip c1 and delete unlocked c2
        val deleted = eng.deleteSelected()
        assertEquals(1, deleted)
        assertEquals(listOf("c1"), eng.getClips(V9TrackType.VIDEO).map { it.id })
    }

    @Test
    fun enhancedSnap_snapsToPlayheadInOutMarkersAndBeats() {
        val eng = twoClipEngine()
        eng.setInPoint(1200L)
        eng.addNamedMarker(6300L, "Hook")
        assertEquals(1200L, eng.snapToEnhancedPoints(1140L, playheadMs = 9999L, thresholdMs = 150L))
        assertEquals(6300L, eng.snapToEnhancedPoints(6220L, playheadMs = 9999L, thresholdMs = 150L))
        assertEquals(3000L, eng.snapToEnhancedPoints(3080L, playheadMs = 9999L, beatMarkersMs = listOf(3000L), thresholdMs = 150L))
        assertEquals(2250L, eng.snapToEnhancedPoints(2250L, playheadMs = 2190L, thresholdMs = 40L))
    }

    @Test
    fun groupingAndUngrouping_updatesCanonicalGroupIds() {
        val eng = twoClipEngine()
        val gid = eng.groupClips(listOf("c1", "c2"))
        assertNotNull(gid)
        assertTrue(eng.getClips(V9TrackType.VIDEO).all { it.groupId == gid })
        assertTrue(eng.ungroupClips(gid!!))
        assertTrue(eng.getClips(V9TrackType.VIDEO).all { it.groupId == null })
    }
}
