package com.acf.standalone.v9.ui

import com.acf.standalone.v9.engine.NexoraV9LutLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0009Milestone3Test {

    @Test
    fun frameStepNavigationIsAccurateAndClamped() {
        assertEquals(33L, NexoraFrameTimebase.stepFrameMs(0L, fps = 30, deltaFrames = 1, totalDurationMs = 5000L))
        assertEquals(0L, NexoraFrameTimebase.stepFrameMs(10L, fps = 30, deltaFrames = -1, totalDurationMs = 5000L))
        assertEquals(5000L, NexoraFrameTimebase.stepFrameMs(4990L, fps = 60, deltaFrames = 1, totalDurationMs = 5000L))
        assertEquals(42L, NexoraFrameTimebase.stepFrameMs(0L, fps = 24, deltaFrames = 1, totalDurationMs = 5000L))
        assertEquals(40L, NexoraFrameTimebase.stepFrameMs(0L, fps = 25, deltaFrames = 1, totalDurationMs = 5000L))
    }

    @Test
    fun frameCounterFormatsMinutesSecondsAndFrames() {
        assertEquals("00:00:00f", NexoraFrameTimebase.formatFrameCounter(0L, 30))
        assertEquals("00:01:15f", NexoraFrameTimebase.formatFrameCounter(1500L, 30))
        assertEquals("01:02:00f", NexoraFrameTimebase.formatFrameCounter(62_000L, 24))
    }

    @Test
    fun cubeLutLoaderRejectsInvalidOrMissingSizeHeader() {
        assertTrue(NexoraV9LutLoader.parseCubeText("TITLE Empty").isFailure)
        assertTrue(NexoraV9LutLoader.parseCubeText("LUT_3D_SIZE 2\n0 0 0\n").isFailure)
    }
}
