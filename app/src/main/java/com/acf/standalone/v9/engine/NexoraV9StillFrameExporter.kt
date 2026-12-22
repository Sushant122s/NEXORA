package com.acf.standalone.v9.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.FileOutputStream

/**
 * NEXORA V9 — Step 13: Real Still Frame Capture (Freeze-to-Photo)
 * Extracts an exact frame at playheadMs as a PNG image into Download/ via MediaStore on API 29+.
 */
object NexoraV9StillFrameExporter {

    fun saveFrameToDownloads(
        context: Context,
        videoUri: Uri,
        playheadMs: Long
    ): Result<File> = runCatching {
        val retriever = MediaMetadataRetriever()
        val frame = try {
            retriever.setDataSource(context, videoUri)
            retriever.getFrameAtTime(
                playheadMs.coerceAtLeast(0L) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST
            )
        } finally {
            runCatching { retriever.release() }
        }
        require(frame != null) { "Could not decode frame at ${playheadMs}ms" }

        val fileName = "NEXORA_FRAME_${System.currentTimeMillis()}.png"
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "image/png")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("Failed to create MediaStore entry for $fileName")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        frame.compress(Bitmap.CompressFormat.PNG, 100, out)
                    } ?: error("Failed to open output stream for $fileName")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                File(fileName)
            } else {
                @Suppress("DEPRECATION")
                val outDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                outDir.mkdirs()
                val outFile = File(outDir, fileName)
                FileOutputStream(outFile).use { out ->
                    frame.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                outFile
            }
        } finally {
            frame.recycle()
        }
    }
}
