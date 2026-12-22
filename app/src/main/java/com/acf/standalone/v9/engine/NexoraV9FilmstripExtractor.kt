package com.acf.standalone.v9.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * NEXORA V9 — Real Filmstrip Thumbnail Extractor
 * Extracts evenly spaced lightweight video frame thumbnails for the CapCut-style timeline.
 */
object NexoraV9FilmstripExtractor {

    fun extractThumbnails(
        context: Context,
        videoUri: Uri,
        frameCount: Int = 10,
        targetWidth: Int = 96,
        targetHeight: Int = 64
    ): List<ImageBitmap> = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)

            val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 10_000L
            val safeCount = frameCount.coerceIn(4, 20)
            val stepUs = (durMs * 1000L) / safeCount

            val thumbs = mutableListOf<ImageBitmap>()
            for (i in 0 until safeCount) {
                val timeUs = (i * stepUs).coerceAtLeast(0L)
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    val scaled = Bitmap.createScaledBitmap(raw, targetWidth, targetHeight, true)
                    thumbs.add(scaled.asImageBitmap())
                    if (scaled !== raw) raw.recycle()
                }
            }
            thumbs
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrElse { emptyList() }
}
