package com.acf.standalone.v9.ui

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object NexoraAudioTrackEngine {
    private val waveformCache = LinkedHashMap<String, List<Float>>(24, 0.75f, true)

    fun probeDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 8000L
        } catch (_: Exception) {
            8000L
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    /**
     * Extracts normalized waveform peaks (0.08f..1.0f) from any audio or video URI.
     * Samples chunks across the file for fast, low-memory rendering.
     */
    /**
     * Real PCM waveform extraction with explicit failure reporting (no fake hash fallback).
     * Returns emptyList() from [extractWaveform] when audio cannot be decoded.
     */
    fun extractWaveformResult(context: Context, uri: Uri, buckets: Int = 72): Result<List<Float>> {
        val cacheKey = "${uri}_$buckets"
        synchronized(waveformCache) {
            waveformCache[cacheKey]?.let { return Result.success(it) }
        }

        val peaks = FloatArray(buckets) { 0f }
        var decodedAnyTrack = false
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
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
                return Result.failure(IllegalStateException("No audio track found in media."))
            }
            extractor.selectTrack(audioTrackIndex)
            val durationUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(500_000L)
            } else {
                probeDurationMs(context, uri) * 1000L
            }
            val mime = audioFormat.getString(MediaFormat.KEY_MIME)
                ?: return Result.failure(IllegalStateException("Audio MIME type missing."))
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val stepUs = (durationUs / buckets.coerceAtLeast(1)).coerceAtLeast(40_000L)

            for (b in 0 until buckets) {
                val targetUs = b * stepUs
                extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()

                var maxSample = 0
                var attempts = 0
                while (attempts < 4) {
                    attempts++
                    val inIdx = codec.dequeueInputBuffer(8_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val size = extractor.readSampleData(inBuf, 0)
                            if (size >= 0) {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            } else {
                                codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            }
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(info, 8_000L)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size > 1) {
                            outBuf.order(ByteOrder.LITTLE_ENDIAN)
                            val shortCount = min(info.size / 2, 1024)
                            for (s in 0 until shortCount) {
                                val v = abs(outBuf.short.toInt())
                                if (v > maxSample) maxSample = v
                            }
                            decodedAnyTrack = true
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if (maxSample > 0) break
                    }
                }
                peaks[b] = (maxSample / 32768f).coerceIn(0f, 1.0f)
            }
        } catch (e: Exception) {
            return Result.failure(e)
        } finally {
            try { codec?.stop() } catch (_: Exception) {}
            try { codec?.release() } catch (_: Exception) {}
            try { extractor.release() } catch (_: Exception) {}
        }

        if (!decodedAnyTrack) {
            return Result.failure(IllegalStateException("Unable to decode audio waveform samples."))
        }

        val maxVal = peaks.maxOrNull()?.takeIf { it > 0.001f }
            ?: return Result.failure(IllegalStateException("Audio waveform is silent or unreadable."))
        val normalized = peaks.map { (it / maxVal).coerceIn(0f, 1.0f) }
        synchronized(waveformCache) {
            if (waveformCache.size >= 24) {
                val firstKey = waveformCache.keys.firstOrNull()
                if (firstKey != null) waveformCache.remove(firstKey)
            }
            waveformCache[cacheKey] = normalized
        }
        return Result.success(normalized)
    }

    fun extractWaveform(context: Context, uri: Uri, buckets: Int = 72): List<Float> =
        extractWaveformResult(context, uri, buckets).getOrDefault(emptyList())

    /**
     * Auto-detects beat peaks from waveform amplitudes and returns local timestamps (ms).
     */
    fun detectBeatsMs(waveform: List<Float>, durationMs: Long, threshold: Float = 0.72f): List<Long> {
        if (waveform.size < 4 || durationMs <= 0L) return emptyList()
        val beats = mutableListOf<Long>()
        val minGapMs = 380L
        var lastBeat = -minGapMs
        for (i in 1 until waveform.lastIndex) {
            val cur = waveform[i]
            if (cur >= threshold && cur >= waveform[i - 1] && cur >= waveform[i + 1]) {
                val ts = ((i.toFloat() / waveform.size) * durationMs).toLong()
                if (ts - lastBeat >= minGapMs) {
                    beats.add(ts)
                    lastBeat = ts
                }
            }
        }
        return beats
    }

    /**
     * Computes live gain factoring in Fade-In and Fade-Out envelopes.
     */
    fun computeEnvelopeVolume(clip: EditorAudioClip, localTimelineMs: Long): Float {
        if (clip.muted) return 0f
        var gain = clip.volume.coerceIn(0f, 2f)
        val dur = clip.timelineDurationMs.coerceAtLeast(1L)
        if (clip.fadeInMs > 0L && localTimelineMs < clip.fadeInMs) {
            gain *= (localTimelineMs.toFloat() / clip.fadeInMs).coerceIn(0f, 1f)
        }
        val remaining = dur - localTimelineMs
        if (clip.fadeOutMs > 0L && remaining < clip.fadeOutMs) {
            gain *= (remaining.toFloat() / clip.fadeOutMs).coerceIn(0f, 1f)
        }
        return gain.coerceIn(0f, 1f) // ExoPlayer volume range 0..1
    }

    fun startVoiceoverRecorder(context: Context): Pair<MediaRecorder, File>? {
        return try {
            val dir = File(context.filesDir, "nexora_voiceovers").apply { mkdirs() }
            val outFile = File(dir, "VO_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(128_000)
            recorder.setAudioSamplingRate(44_100)
            recorder.setOutputFile(outFile.absolutePath)
            recorder.prepare()
            recorder.start()
            recorder to outFile
        } catch (_: Exception) {
            null
        }
    }
}
