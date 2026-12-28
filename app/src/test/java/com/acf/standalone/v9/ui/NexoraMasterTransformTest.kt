package com.acf.standalone.v9.ui

import com.acf.standalone.ai.MarkdownFormatter
import com.acf.standalone.creator.CreatorToolkit
import com.acf.standalone.v9.engine.NexoraV9AiConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM verification tests for the NEXORA Master Transformation (v10.0.26-production):
 * - Preview aspect-ratio lock & non-stretching fit geometry (BUG-01 / BUG-F03)
 * - JSON recent-drafts encoding & pipe-safe legacy migration (BUG-F10)
 * - SUSHANT AI Markdown normalization helper (BUG-F07)
 * - Creator Toolkit honest status cycling, BrandKit roundtrip & content pack (Phase 6)
 */
class NexoraMasterTransformTest {

    @Test
    fun previewGeometry_fitsPortraitVideoWithoutStretchingWhenSheetOpens() {
        val ratio = NexoraPreviewGeometry.resolveCanvasAspectRatio(
            selectedAspectRatio = null,
            primaryClipCropRatio = null,
            primaryMediaWidth = 720,
            primaryMediaHeight = 1600,
            rotationDeg = 0
        )
        assertEquals(720f / 1600f, ratio, 0.001f)

        // Full editor preview space vs compressed space when Export Settings sheet opens
        val (fullW, fullH) = NexoraPreviewGeometry.fitWithinBounds(1080f, 1300f, ratio)
        val (sheetW, sheetH) = NexoraPreviewGeometry.fitWithinBounds(1080f, 650f, ratio)

        assertEquals(ratio, fullW / fullH, 0.01f)
        assertEquals(ratio, sheetW / sheetH, 0.01f)
        assertTrue("Shrinking height must shrink width proportionally", sheetW < fullW)
        assertTrue(sheetH < fullH)
    }

    @Test
    fun previewGeometry_respectsRotationAndExplicitAspect() {
        val rotated = NexoraPreviewGeometry.resolveCanvasAspectRatio(
            selectedAspectRatio = null,
            primaryClipCropRatio = null,
            primaryMediaWidth = 1920,
            primaryMediaHeight = 1080,
            rotationDeg = 90
        )
        assertEquals(1080f / 1920f, rotated, 0.001f)

        val explicit = NexoraPreviewGeometry.resolveCanvasAspectRatio(
            selectedAspectRatio = 16f / 9f,
            primaryClipCropRatio = "9:16",
            primaryMediaWidth = 720,
            primaryMediaHeight = 1280,
            rotationDeg = 0
        )
        assertEquals(16f / 9f, explicit, 0.001f)
    }

    @Test
    fun recentDrafts_jsonRoundTripPreservesPipeCharacters() {
        val input = listOf(
            Triple("content://media/video/1", "Reel | Final Cut | v2.mp4", 1700000000000L),
            Triple("content://media/video/2", "Clip_B.mp4", 1700000001000L)
        )
        val encoded = NexoraV9AiConfig.encodeRecentDraftsJson(input)
        assertTrue(encoded.startsWith("["))
        val decoded = NexoraV9AiConfig.parseRecentDrafts(encoded)
        assertEquals(2, decoded.size)
        assertEquals("Reel | Final Cut | v2.mp4", decoded[0].second)
        assertEquals(1700000000000L, decoded[0].third)
    }

    @Test
    fun recentDrafts_migratesLegacyPipeDelimitedEntriesWithPipesInLabel() {
        val legacy = "content://media/video/9|My | Reel | Draft.mp4|1700000005000\n"
        val parsed = NexoraV9AiConfig.parseRecentDrafts(legacy)
        assertEquals(1, parsed.size)
        assertEquals("content://media/video/9", parsed[0].first)
        assertEquals("My | Reel | Draft.mp4", parsed[0].second)
        assertEquals(1700000005000L, parsed[0].third)
    }

    @Test
    fun markdownFormatter_normalizesHeadingsBulletsBoldAndCodeSafely() {
        val md = "## Title\n- **Bold** item with `code`\n```kotlin\nval x = 1\n```"
        val plain = MarkdownFormatter.normalizePlainPreview(md)
        assertTrue(plain.contains("Title"))
        assertTrue(plain.contains("• Bold item with code"))
        assertTrue(plain.contains("val x = 1"))
        assertFalse(plain.contains("**"))
    }

    @Test
    fun creatorToolkit_usesHonestDraftStatusesAndFullPack() {
        assertEquals(CreatorToolkit.STATUS_READY, CreatorToolkit.nextHonestStatus(CreatorToolkit.STATUS_DRAFT))
        assertEquals(CreatorToolkit.STATUS_REMINDER, CreatorToolkit.nextHonestStatus(CreatorToolkit.STATUS_READY))
        assertEquals(CreatorToolkit.STATUS_DRAFT, CreatorToolkit.nextHonestStatus(CreatorToolkit.STATUS_REMINDER))

        val pack = CreatorToolkit.generateCreatorPack("NEXORA Edit", "YouTube Shorts", "Educational", "Hindi / Hinglish")
        assertTrue(pack.contains("HOOKS"))
        assertTrue(pack.contains("THUMBNAIL CONCEPT"))
        assertTrue(pack.contains("No Auto-Post"))
        assertFalse(pack.contains("Published successfully"))

        val bk = CreatorToolkit.BrandKit().apply {
            brandName = "Sushant Studio"
            watermarkText = "@sushant"
        }
        val restored = CreatorToolkit.BrandKit.fromSerialized(bk.serialize())
        assertEquals("Sushant Studio", restored.brandName)
        assertEquals("@sushant", restored.watermarkText)
    }
}
