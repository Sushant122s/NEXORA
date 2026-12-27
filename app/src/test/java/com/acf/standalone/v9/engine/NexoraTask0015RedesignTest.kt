package com.acf.standalone.v9.engine

import org.junit.Assert.*
import org.junit.Test

class NexoraTask0015RedesignTest {

    @Test
    fun passportFlagsMissingMediaAndEmptyTimeline() {
        val passport = NexoraProjectPassport.build(
            projectName = "Test Draft",
            appVersionName = "10.0.24-production",
            appVersionCode = 1024L,
            savedAtMs = 1_700_000_000_000L,
            clipCount = 0,
            missingMediaCount = 2
        )
        assertTrue(passport.hasBlockers)
        assertTrue(passport.statusLabel.contains("Action Needed"))
        assertEquals(64, passport.fingerprintSha256().length)
        val json = passport.toJson()
        assertEquals("Test Draft", json.getString("projectName"))
        assertEquals(2, json.getInt("missingMediaCount"))
        assertTrue(json.getJSONArray("truthChecks").length() >= 2)
    }

    @Test
    fun passportWarnsOnReverseAndPipFallback() {
        val passport = NexoraProjectPassport.build(
            projectName = "Reel Cut",
            appVersionName = "10.0.24-production",
            appVersionCode = 1024L,
            savedAtMs = 1_700_000_000_000L,
            clipCount = 3,
            audioClipCount = 1,
            overlayCount = 1,
            hasReversedClip = true,
            hasPipWithTransitions = true
        )
        assertFalse(passport.hasBlockers)
        assertEquals(2, passport.warningCount)
        assertTrue(passport.toReadableSummary().contains("Reverse Clip Parity"))
        assertTrue(passport.toReadableSummary().contains("PIP + A/B Transition"))
    }

    @Test
    fun passportFingerprintIsDeterministic() {
        val a = NexoraProjectPassport.build("Demo", "10.0.24-production", 1024L, 100L, 2, 1, 0, 4096L, "9:16")
        val b = NexoraProjectPassport.build("Demo", "10.0.24-production", 1024L, 200L, 2, 1, 0, 4096L, "9:16")
        val c = NexoraProjectPassport.build("Demo", "10.0.24-production", 1024L, 100L, 3, 1, 0, 4096L, "9:16")
        assertEquals(a.fingerprintSha256(), b.fingerprintSha256())
        assertNotEquals(a.fingerprintSha256(), c.fingerprintSha256())
    }

    @Test
    fun aiLabNeverMarksUnsupportedToolsAsOfflineReady() {
        val entries = NexoraAiLabCatalog.entries()
        val unsupportedIds = setOf("whisper_captions", "optical_flow", "ai_video_gen", "ai_object_tracking")
        unsupportedIds.forEach { id ->
            val e = entries.find { it.id == id }
            assertNotNull("Expected honest entry for $id", e)
            assertEquals(AiCapabilityBucket.NOT_IMPLEMENTED, e!!.bucket)
            assertNull("Unavailable tool $id must not expose fake actionToolId", e.actionToolId)
        }
        val gemini = entries.find { it.id == "gemini_assistant" }
        assertEquals(AiCapabilityBucket.REQUIRES_BYOK, gemini?.bucket)
    }

    @Test
    fun projectSortAndFilterWorkCorrectly() {
        val items = listOf(
            UnifiedProjectRecord("1", "Zebra Reel", 100L, 2, 500L, true),
            UnifiedProjectRecord("2", "Alpha Vlog", 300L, 5, 200L, true),
            UnifiedProjectRecord("3", "Beta Clip", 200L, 1, 900L, false, uriString = "content://media/beta")
        )
        assertEquals(listOf("2", "3", "1"), NexoraProjectSortFilter.apply(items, "", ProjectFilterMode.ALL, ProjectSortMode.RECENT).map { it.key })
        assertEquals(listOf("2", "3", "1"), NexoraProjectSortFilter.apply(items, "", ProjectFilterMode.ALL, ProjectSortMode.NAME_ASC).map { it.key })
        assertEquals(listOf("2", "1", "3"), NexoraProjectSortFilter.apply(items, "", ProjectFilterMode.ALL, ProjectSortMode.CLIPS_DESC).map { it.key })
        assertEquals(listOf("3", "1", "2"), NexoraProjectSortFilter.apply(items, "", ProjectFilterMode.ALL, ProjectSortMode.SIZE_DESC).map { it.key })
        assertEquals(listOf("2", "1"), NexoraProjectSortFilter.apply(items, "", ProjectFilterMode.SAVED_DRAFTS, ProjectSortMode.RECENT).map { it.key })
        assertEquals(listOf("3"), NexoraProjectSortFilter.apply(items, "beta", ProjectFilterMode.ALL, ProjectSortMode.RECENT).map { it.key })
    }

    @Test
    fun exportResolutionLabelMatchesExpected() {
        assertEquals("4K", NexoraV9AppSettings.exportResolutionLabel(2160))
        assertEquals("1080P", NexoraV9AppSettings.exportResolutionLabel(1080))
        assertEquals("720P", NexoraV9AppSettings.exportResolutionLabel(720))
        assertEquals("480P", NexoraV9AppSettings.exportResolutionLabel(480))
    }
}
