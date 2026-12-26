package com.acf.standalone.v9.engine

import com.acf.standalone.auth.AuthRepository
import com.acf.standalone.v9.ui.NexoraAudioTrackEngine
import com.acf.standalone.v9.ui.V9RenderSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0003RegressionTest {

    @Test
    fun testSpeedAdjustedTimelineDurationCalculation() {
        assertEquals(0L, NexoraV9ExportEngine.computeTimelineDurationMs(emptyList()))

        val clips = listOf(
            V9TimelineClip(id = "c1", label = "Normal", startMs = 0L, endMs = 4000L, trimInMs = 0L, trimOutMs = 4000L, speed = 1f),
            V9TimelineClip(id = "c2", label = "Fast2x", startMs = 4000L, endMs = 6000L, trimInMs = 0L, trimOutMs = 4000L, speed = 2f),
            V9TimelineClip(id = "c3", label = "SlowHalf", startMs = 6000L, endMs = 14000L, trimInMs = 0L, trimOutMs = 4000L, speed = 0.5f)
        )
        // 4000/1 + 4000/2 + 4000/0.5 = 4000 + 2000 + 8000 = 14000ms
        assertEquals(14_000L, NexoraV9ExportEngine.computeTimelineDurationMs(clips))

        // Extreme speeds clamp safely to [0.25f, 4f] and clip floor is >= 200ms
        val clamped = listOf(
            V9TimelineClip(id = "s1", label = "MinSpeed", startMs = 0L, endMs = 4000L, trimInMs = 0L, trimOutMs = 1000L, speed = 0.05f),
            V9TimelineClip(id = "s2", label = "MaxSpeed", startMs = 4000L, endMs = 4250L, trimInMs = 0L, trimOutMs = 400L, speed = 10f)
        )
        // 1000/0.25 = 4000ms; 400/4 = 100 -> clamped to 200ms
        assertEquals(4_200L, NexoraV9ExportEngine.computeTimelineDurationMs(clamped))
    }

    @Test
    fun testPerClipExportOverridesAreIndependent() {
        val ov1 = V9ClipExportOverrides(
            snap = V9RenderSnapshot(brightness = 0.3f, contrast = 1.2f),
            rotationDeg = 0f,
            proGradeId = 1,
            maskType = 3,
            audioPitch = 1.0f
        )
        val ov2 = V9ClipExportOverrides(
            snap = V9RenderSnapshot(brightness = -0.2f, contrast = 1.5f),
            rotationDeg = 90f,
            proGradeId = 4,
            maskType = 0,
            audioPitch = 1.25f
        )
        val map = mapOf("clip1" to ov1, "clip2" to ov2)
        assertNotEquals(map["clip1"]!!.snap.brightness, map["clip2"]!!.snap.brightness, 0.01f)
        assertNotEquals(map["clip1"]!!.proGradeId, map["clip2"]!!.proGradeId)
        assertEquals(90f, map["clip2"]!!.rotationDeg, 0.01f)
        assertEquals(1.25f, map["clip2"]!!.audioPitch, 0.01f)
    }

    @Test
    fun testEmptyWaveformNeverProducesFakeBeats() {
        val beats = NexoraAudioTrackEngine.detectBeatsMs(emptyList(), durationMs = 10_000L, threshold = 0.5f)
        assertTrue(beats.isEmpty())
    }

    @Test
    fun testPasswordPolicyRequiresEightChars() {
        assertFalse(AuthRepository.isValidStrongPassword("Ab1!"))
        assertFalse(AuthRepository.isValidStrongPassword("Ab1!xyz")) // 7 chars
        assertFalse(AuthRepository.isValidStrongPassword("abcdefgh"))
        assertFalse(AuthRepository.isValidStrongPassword("12345678"))
        assertFalse(AuthRepository.isValidStrongPassword("Nexora2026")) // missing symbol
        assertTrue(AuthRepository.isValidStrongPassword("Ab1!wxyz")) // 8 chars
        assertTrue(AuthRepository.isValidStrongPassword("Nexora@2026"))
    }
}
