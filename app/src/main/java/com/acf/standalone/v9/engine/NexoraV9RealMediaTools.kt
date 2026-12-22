package com.acf.standalone.v9.engine

import android.content.Context
import android.media.*
import android.net.Uri
import android.os.Build
import android.os.Environment
import java.io.FileInputStream
import android.provider.MediaStore
import android.content.ContentValues
import java.io.File
import java.nio.ByteBuffer

/**
 * NEXORA V9 — Step 1 Real Media Tools:
 * 1. Real Voiceover recording (.m4a via MediaRecorder)
 * 2. Real Audio Extraction from video (.m4a via MediaExtractor + MediaMuxer)
 */
class NexoraV9RealMediaTools(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var currentVoFile: File? = null

    fun startVoiceoverRecording(): Result<File> = runCatching {
        stopVoiceoverRecording()
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), "voiceovers")
        dir.mkdirs()
        val outFile = File(dir, "VO_${System.currentTimeMillis()}.m4a")

        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        mr.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioEncodingBitRate(128_000)
            setAudioSamplingRate(44_100)
            setOutputFile(outFile.absolutePath)
            prepare()
            start()
        }
        recorder = mr
        currentVoFile = outFile
        outFile
    }

    fun stopVoiceoverRecording(): File? {
        val mr = recorder ?: return null
        val file = currentVoFile
        var stoppedCleanly = false
        try {
            mr.stop()
            stoppedCleanly = true
        } catch (_: Throwable) {
            stoppedCleanly = false
        } finally {
            runCatching { mr.release() }
            recorder = null
            currentVoFile = null
        }
        if (!stoppedCleanly) {
            runCatching { file?.delete() }
            return null
        }
        return if (file != null && file.exists() && file.length() > 256L) file else null
    }

    /**
     * Extracts the first audio track from a video Uri into a real .m4a file in Download/.
     */
    fun extractAudioToDownloads(videoUri: Uri): Result<File> = runCatching {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var outFile: File? = null
        var succeeded = false
        try {
            extractor.setDataSource(context, videoUri, null)

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = fmt
                    break
                }
            }
            require(audioTrackIndex >= 0 && audioFormat != null) { "No audio track found in video" }

            extractor.selectTrack(audioTrackIndex)
            val audioFileName = "NEXORA_AUDIO_${System.currentTimeMillis()}.m4a"
            val outDir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.cacheDir
            } else {
                @Suppress("DEPRECATION")
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            }
            outDir.mkdirs()
            outFile = File(outDir, audioFileName)

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxTrack = muxer.addTrack(audioFormat)
            muxer.start()
            muxerStarted = true

            val maxInput = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceIn(64 * 1024, 2 * 1024 * 1024)
            } else {
                256 * 1024
            }
            val buffer = ByteBuffer.allocate(maxInput)
            val info = MediaCodec.BufferInfo()

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                info.offset = 0
                info.size = sampleSize
                info.presentationTimeUs = extractor.sampleTime
                info.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                muxer.writeSampleData(muxTrack, buffer, info)
                extractor.advance()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && outFile.exists()) {
                runCatching { muxer.stop(); muxerStarted = false }
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, outFile.name)
                    put(MediaStore.Downloads.MIME_TYPE, "audio/mp4")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val dlUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (dlUri != null) {
                    try {
                        resolver.openOutputStream(dlUri)?.use { out ->
                            FileInputStream(outFile).use { input -> input.copyTo(out) }
                        }
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(dlUri, values, null, null)
                    } catch (e: Throwable) {
                        runCatching { resolver.delete(dlUri, null, null) }
                        throw e
                    }
                }
            }
            succeeded = true
            outFile
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            if (!succeeded) runCatching { outFile?.delete() }
        }
    }
}
