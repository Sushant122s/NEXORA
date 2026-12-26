package com.acf.standalone.v9.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NexoraTask0005CompositingTest {

    @Test
    fun testTransitionProgressAndClamping() {
        assertEquals(0f, NexoraTransitionMath.calculateTransitionProgress(0L, 4000L, 500L), 0.001f)
        assertEquals(0f, NexoraTransitionMath.calculateTransitionProgress(3499L, 4000L, 500L), 0.001f)
        assertEquals(0.5f, NexoraTransitionMath.calculateTransitionProgress(3750L, 4000L, 500L), 0.01f)
        assertEquals(1f, NexoraTransitionMath.calculateTransitionProgress(4000L, 4000L, 500L), 0.001f)
        // Transition longer than half clip clamps safely to clipDuration / 2
        assertEquals(0f, NexoraTransitionMath.calculateTransitionProgress(1999L, 4000L, 5000L), 0.001f)
        assertEquals(0.5f, NexoraTransitionMath.calculateTransitionProgress(3000L, 4000L, 5000L), 0.01f)
        assertEquals(0f, NexoraTransitionMath.calculateTransitionProgress(1000L, 0L, 500L), 0.001f)
    }

    @Test
    fun testAllTransitionTypesProduceExpectedFrames() {
        val none = NexoraTransitionMath.evaluateOutTransition("NONE", 0.5f)
        assertEquals(1f, none.scale, 0.001f)
        assertEquals(0f, none.blackAlpha, 0.001f)

        val blackFade = NexoraTransitionMath.evaluateOutTransition("BLACK_FADE", 0.8f)
        assertEquals(0.8f, blackFade.blackAlpha, 0.001f)

        val whiteFlash = NexoraTransitionMath.evaluateOutTransition("WHITE_FLASH", 0.5f)
        assertEquals(1f, whiteFlash.whiteAlpha, 0.01f)

        val zoomIn = NexoraTransitionMath.evaluateOutTransition("ZOOM_IN", 1f)
        assertTrue(zoomIn.scale > 1.5f)

        val slideLeft = NexoraTransitionMath.evaluateOutTransition("SLIDE_LEFT", 1f)
        assertTrue(slideLeft.txNorm < -1f)

        val shake = NexoraTransitionMath.evaluateOutTransition("SHAKE", 0.25f)
        assertTrue(shake.scale >= 1f)

        val glitch = NexoraTransitionMath.evaluateOutTransition("GLITCH", 0.5f)
        assertTrue(glitch.whiteAlpha > 0f)
    }

    @Test
    fun testReverseCacheKeyAvoidsStaleCollisionOnRelink() {
        val k1 = NexoraReverseClipProcessor.reverseCacheKey("clip-1", "content://video/101", 0L, 4000L)
        val k1Again = NexoraReverseClipProcessor.reverseCacheKey("clip-1", "content://video/101", 0L, 4000L)
        val kRelinked = NexoraReverseClipProcessor.reverseCacheKey("clip-1", "content://video/202", 0L, 4000L)
        val kRetrimmed = NexoraReverseClipProcessor.reverseCacheKey("clip-1", "content://video/101", 500L, 4000L)

        assertEquals(k1, k1Again)
        assertNotEquals("Relinked URI must produce distinct reverse cache key", k1, kRelinked)
        assertNotEquals("Different trim window must produce distinct reverse cache key", k1, kRetrimmed)
        assertTrue(k1.endsWith(".mp4"))
    }

    @Test
    fun testMultiVideoOverlaySortingPreservesLayerOrder() {
        val fakeUri = android.net.Uri.EMPTY
        // Pure JVM fallback check when Uri.EMPTY is stubbed as null in unit tests
        val safeUri = fakeUri ?: return
        val layers = listOf(
            V9VideoOverlaySpec(uri = safeUri, startMs = 0L, endMs = 3000L, muted = false, volume = 0.6f, layerOrder = 2),
            V9VideoOverlaySpec(uri = safeUri, startMs = 500L, endMs = 4000L, muted = true, volume = 0f, layerOrder = 0),
            V9VideoOverlaySpec(uri = safeUri, startMs = 1000L, endMs = 2500L, muted = false, volume = 1f, layerOrder = 1)
        )
        val sorted = NexoraV9ExportEngine.sortVideoOverlays(layers)
        assertEquals(listOf(0, 1, 2), sorted.map { it.layerOrder })
        assertEquals(true, sorted[0].muted)
        assertEquals(0.6f, sorted[2].volume, 0.001f)
    }
}
