package com.acf.standalone.v9.engine

import org.junit.Assert.*
import org.junit.Test

class NexoraV9TimelineEnginePhase1Test {

    private fun newEngineWithTwoClips(): Pair<NexoraV9TimelineEngine, Pair<V9TimelineClip, V9TimelineClip>> {
        val eng = NexoraV9TimelineEngine()
        val c1 = V9TimelineClip(
            label = "Clip 1",
            trackType = V9TrackType.VIDEO,
            startMs = 0L,
            endMs = 4000L,
            trimInMs = 0L,
            trimOutMs = 4000L,
            sourceUri = "content://v1",
            sourceDurationMs = 4000L
        )
        val c2 = V9TimelineClip(
            label = "Clip 2",
            trackType = V9TrackType.VIDEO,
            startMs = 4000L,
            endMs = 8000L,
            trimInMs = 0L,
            trimOutMs = 4000L,
            sourceUri = "content://v2",
            sourceDurationMs = 4000L
        )
        assertTrue(eng.addClip(c1))
        assertTrue(eng.addClip(c2))
        return eng to (c1 to c2)
    }

    @Test
    fun testTrackCrudAndGrouping() {
        val eng = NexoraV9TimelineEngine()
        val t1 = eng.createTrack(V9TrackType.VIDEO, "B-Roll")
        val t2 = eng.createTrack(V9TrackType.AUDIO, "VO")
        assertTrue(eng.renameTrack(t1.trackId, "B-Roll Main"))
        assertTrue(eng.setTrackHeight(t1.trackId, 90f))
        assertTrue(eng.setTrackColor(t1.trackId, 2))
        assertTrue(eng.setTrackSyncLock(t1.trackId, false))
        assertTrue(eng.setTrackTargeted(t1.trackId, false))
        val gid = eng.groupTracks(listOf(t1.trackId, t2.trackId))
        assertNotNull(gid)
        val dup = eng.duplicateTrack(t1.trackId)
        assertNotNull(dup)
        assertTrue(eng.deleteTrack(dup!!.trackId))
    }

    @Test
    fun testMarkerCrudAndNavigation() {
        val eng = NexoraV9TimelineEngine()
        val m1 = eng.addNamedMarker(1000L, "Intro", 1)
        val m2 = eng.addNamedMarker(5000L, "Drop", 2)
        assertTrue(eng.renameMarker(m1.id, "Hook"))
        assertEquals(5000L, eng.nextMarker(1000L))
        assertEquals(1000L, eng.previousMarker(5000L))
        assertTrue(eng.deleteMarker(m2.id))
        assertEquals(1, eng.getDetailedMarkers().size)
    }

    @Test
    fun testLiftExtractAndGapOps() {
        val (eng, _) = newEngineWithTwoClips()
        assertTrue(eng.liftRange(2000L, 6000L, V9TrackType.VIDEO))
        assertTrue(eng.validateIntegrity().isEmpty())
        val closed = eng.closeAllGaps(V9TrackType.VIDEO)
        assertTrue(closed >= 1)
        val afterClose = eng.getClips(V9TrackType.VIDEO).sortedBy { it.startMs }
        assertEquals(0L, afterClose.first().startMs)
        assertTrue(eng.createGapAt(1000L, 1500L, V9TrackType.VIDEO))
        assertTrue(eng.extractRange(0L, 500L, V9TrackType.VIDEO))
    }

    @Test
    fun testSplitRippleCutReplaceAndFrameMath() {
        val (eng, pair) = newEngineWithTwoClips()
        val (c1, c2) = pair
        assertTrue(eng.splitAt(2000L, V9TrackType.VIDEO))
        assertEquals(3, eng.getClips(V9TrackType.VIDEO).size)
        assertTrue(eng.replaceClipMedia(c2.id, "content://v3", "Clip 3", 6000L))
        assertEquals("Clip 3", eng.getClips(V9TrackType.VIDEO).first { it.id == c2.id }.label)
        assertTrue(eng.cutClip(c1.id))
        assertEquals(2, eng.getClips(V9TrackType.VIDEO).size)
        assertTrue(eng.undo())
        assertEquals(3, eng.getClips(V9TrackType.VIDEO).size)
        assertEquals(30L, eng.msToFrame(1000L, 30))
        assertEquals(1000L, eng.frameToMs(30L, 30))
        assertTrue(eng.validateIntegrity().isEmpty())
    }
}
