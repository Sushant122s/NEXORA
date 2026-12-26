package com.acf.standalone.v9.ui

import com.acf.standalone.v9.diagnostics.NexoraProjectForensics
import com.acf.standalone.v9.diagnostics.NexoraProjectRecovery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class NexoraTask0009Milestone2Test {

    @Test
    fun safeBackupRestoreCreatesSnapshotAndVerifiesSha256() {
        val dir = Files.createTempDirectory("nexora_restore_test").toFile()
        try {
            val primary = File(dir, "proj_demo.json").apply { writeText("{corrupt") }
            val bakContent = """{"version":2,"clips":[{"id":"c1","uri":"content://media/1"}]}"""
            val bak = File(dir, "proj_demo.json.bak").apply { writeText(bakContent) }
            val expectedSha = NexoraProjectForensics.sha256Hex(bak.readBytes())

            val result = NexoraProjectRecovery.restoreFromBackupSafely(primary, nowMs = 123456L)
            assertTrue(result.success)
            assertEquals(expectedSha, result.restoredSha256)
            assertEquals(expectedSha, NexoraProjectForensics.sha256Hex(primary.readBytes()))
            assertNotNull(result.preRestoreSnapshotName)
            val snap = File(dir, result.preRestoreSnapshotName!!)
            assertTrue(snap.exists())
            assertEquals("{corrupt", snap.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun safeBackupRestoreRefusesCorruptOrMissingBackup() {
        val dir = Files.createTempDirectory("nexora_restore_refuse").toFile()
        try {
            val primary = File(dir, "proj_x.json").apply { writeText("{corrupt") }
            val missingRes = NexoraProjectRecovery.restoreFromBackupSafely(primary)
            assertFalse(missingRes.success)
            assertEquals("{corrupt", primary.readText())

            File(dir, "proj_x.json.bak").apply { writeText("{also-bad") }
            val badRes = NexoraProjectRecovery.restoreFromBackupSafely(primary)
            assertFalse(badRes.success)
            assertEquals("{corrupt", primary.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun silenceHelperComputesKeptSegmentsAndTrailingSilence() {
        // 6s audio, peaks: 1s loud, 2s silent, 1s loud, 2s trailing silent
        val peaks = listOf(0.8f, 0.01f, 0.02f, 0.9f, 0.01f, 0.01f)
        val res = NexoraAudioSilenceHelper.analyzeWaveform(peaks, durationMs = 6000L, silenceThreshold = 0.08f, minSilenceMs = 600L)
        assertEquals(2, res.silentRanges.size)
        assertEquals(2, res.keptRanges.size)
        assertEquals(4000L, res.totalSilentMs)
        assertTrue(res.formatSummary().contains("2 silent gap"))

        val loudOnly = NexoraAudioSilenceHelper.analyzeWaveform(listOf(0.5f, 0.6f, 0.7f), durationMs = 3000L)
        assertEquals(0, loudOnly.silentRanges.size)
        assertEquals(1, loudOnly.keptRanges.size)
        assertEquals("No long silence found", loudOnly.formatSummary())
    }
}
