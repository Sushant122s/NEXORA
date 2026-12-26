package com.acf.standalone.v9.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for TASK-0006 §13 (vivo V2321 / SDK 35 image clip playback crash):
 * IMG-20261226-WA0002.jpg routed into ExoPlayer produced
 * ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED.
 */
class NexoraTask0006ImageRoutingTest {

    @Test
    fun classifiesJpgJpegPngWebpIncludingContentUris() {
        assertTrue(
            NexoraMediaSourceRouter.isImageMedia(
                displayName = "IMG-20261226-WA0002.jpg",
                uriString = "content://com.android.providers.media.documents/document/image%3A42",
                mimeType = "image/jpeg"
            )
        )
        assertTrue(
            NexoraMediaSourceRouter.isImageMedia(
                displayName = "photo.JPEG",
                uriString = "content://media/external/images/media/101",
                mimeType = null
            )
        )
        assertTrue(
            NexoraMediaSourceRouter.isImageMedia(
                displayName = "clip",
                uriString = "content://media/external/images/media/202",
                mimeType = "image/png"
            )
        )
        assertTrue(
            NexoraMediaSourceRouter.isImageMedia(
                displayName = "sticker.webp",
                uriString = "file:///storage/emulated/0/Download/sticker.webp",
                mimeType = null
            )
        )
        assertFalse(
            NexoraMediaSourceRouter.isImageMedia(
                displayName = "VID-20261226-WA0001.mp4",
                uriString = "content://com.android.providers.media.documents/document/video%3A9",
                mimeType = "video/mp4"
            )
        )
    }

    @Test
    fun neverRoutesImageOrFreezeClipsToExoPlayer() {
        assertEquals(
            MainClipRendererType.IMAGE_FRAME,
            NexoraMediaSourceRouter.resolveMainClipRenderer(isImage = true, isFreezeFrame = false)
        )
        assertFalse(NexoraMediaSourceRouter.shouldRouteToExoPlayer(isImage = true, isFreezeFrame = false))

        assertEquals(
            MainClipRendererType.FREEZE_FRAME,
            NexoraMediaSourceRouter.resolveMainClipRenderer(isImage = false, isFreezeFrame = true)
        )
        assertFalse(NexoraMediaSourceRouter.shouldRouteToExoPlayer(isImage = false, isFreezeFrame = true))

        assertEquals(
            MainClipRendererType.EXO_PLAYER_VIDEO,
            NexoraMediaSourceRouter.resolveMainClipRenderer(isImage = false, isFreezeFrame = false)
        )
        assertTrue(NexoraMediaSourceRouter.shouldRouteToExoPlayer(isImage = false, isFreezeFrame = false))
    }

    @Test
    fun resolvesImageExportAcrossContentAndFileUris() {
        assertTrue(
            NexoraMediaSourceRouter.isImageClipForExport(
                explicitIsImage = true,
                sourceUriString = "content://media/external/images/media/55",
                resolvedMimeType = "image/jpeg"
            )
        )
        assertTrue(
            NexoraMediaSourceRouter.isImageClipForExport(
                explicitIsImage = false,
                sourceUriString = "content://com.provider/item/99",
                resolvedMimeType = "image/webp"
            )
        )
        assertTrue(
            NexoraMediaSourceRouter.isImageClipForExport(
                explicitIsImage = false,
                sourceUriString = "file:///cache/nexora_freeze/freeze_1.png",
                resolvedMimeType = ""
            )
        )
        assertFalse(
            NexoraMediaSourceRouter.isImageClipForExport(
                explicitIsImage = false,
                sourceUriString = "content://media/external/video/media/7",
                resolvedMimeType = "video/mp4"
            )
        )
    }

    @Test
    fun imageDefaultDurationDoesNotUseVideoFallback() {
        assertEquals(
            NexoraMediaSourceRouter.DEFAULT_IMAGE_CLIP_DURATION_MS,
            NexoraMediaSourceRouter.defaultDurationForMediaMs(isImage = true, probedDurationMs = 8000L)
        )
        assertEquals(
            12_340L,
            NexoraMediaSourceRouter.defaultDurationForMediaMs(isImage = false, probedDurationMs = 12_340L)
        )
        assertEquals(
            500L,
            NexoraMediaSourceRouter.defaultDurationForMediaMs(isImage = false, probedDurationMs = 10L)
        )
    }

    @Test
    fun resolvesImageMimeTypesAndPrivacySafeDiagnostics() {
        assertEquals(
            "image/jpeg",
            NexoraMediaSourceRouter.resolveImageMimeType("IMG-20261226-WA0002.jpg", "content://media/1", null)
        )
        assertEquals(
            "image/png",
            NexoraMediaSourceRouter.resolveImageMimeType("cover", "content://media/2", "image/png")
        )
        assertEquals(
            "image/webp",
            NexoraMediaSourceRouter.resolveImageMimeType("anim.WEBP", "content://media/3", "")
        )

        val diag = NexoraMediaSourceRouter.formatPlayerDiagnosticContext(
            rendererType = MainClipRendererType.EXO_PLAYER_VIDEO,
            uriScheme = "content",
            mimeType = "image/jpeg",
            isImage = true,
            isFreezeFrame = false,
            playheadMs = 0L,
            totalDurationMs = 5000L,
            clipCount = 1,
            streamReadable = true,
            causeSummary = "UnrecognizedInputFormatException: None of the available extractors"
        )
        assertTrue(diag.contains("renderer=EXO_PLAYER_VIDEO"))
        assertTrue(diag.contains("scheme=content"))
        assertTrue(diag.contains("mime=image/jpeg"))
        assertTrue(diag.contains("isImage=true"))
        assertTrue(diag.contains("streamReadable=true"))
        assertTrue(diag.contains("UnrecognizedInputFormatException"))
        assertFalse(diag.contains("WA0002"))
        assertFalse(diag.contains("content://"))
    }
}
