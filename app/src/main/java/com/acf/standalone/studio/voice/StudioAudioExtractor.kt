package com.acf.standalone.studio.voice

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import java.io.File
import java.nio.ByteBuffer

/**
 * Real lossless Video-to-Audio extractor using Android built-in MediaExtractor + MediaMuxer.
 * Copies the video's native audio track directly to an `.m4a` file (fast, zero re-encoding loss).
 */
object StudioAudioExtractor {

    fun extractAudioToM4a(context: Context, videoUri: Uri): Result<File> = runCatching {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        val outDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MUSIC),
            "NEXORA_Audio"
        ).apply { mkdirs() }
        val outFile = File(outDir, "extracted_${System.currentTimeMillis()}.m4a")

        try {
            extractor.setDataSource(context, videoUri, null)
            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) {
                error("This video has no audio track to extract.")
            }

            extractor.selectTrack(audioTrackIndex)
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(audioFormat)
            muxer.start()

            val maxInputSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceAtLeast(64 * 1024)
            } else {
                256 * 1024
            }
            val buffer = ByteBuffer.allocate(maxInputSize)
            val info = MediaCodec.BufferInfo()
            var wroteSamples = 0

            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                info.presentationTimeUs = extractor.sampleTime
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else 0
                muxer.writeSampleData(muxTrack, buffer, info)
                wroteSamples++
                extractor.advance()
            }

            if (wroteSamples == 0) {
                error("Audio track appears empty.")
            }
            outFile
        } catch (e: Throwable) {
            runCatching { outFile.delete() }
            throw e
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }
}
