package com.acf.standalone.v9.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * NEXORA V10 — True PCM Audio Waveform Extractor
 * Decodes evenly-spaced slices via MediaCodec to compute real 16-bit PCM RMS peaks,
 * with a safe compressed-frame fallback and strict try/finally resource cleanup.
 */
object NexoraV9WaveformExtractor {

    fun extractNormalizedPeaks(
        context: Context,
        mediaUri: Uri,
        barCount: Int = 64
    ): List<Float> = runCatching {
        val safeBars = barCount.coerceIn(16, 128)
        val pcm = decodePcmPeaks(context, mediaUri, safeBars)
        if (pcm.isNotEmpty()) return@runCatching normalize(pcm, barCount)

        val fallback = extractCompressedFallback(context, mediaUri, safeBars)
        if (fallback.isNotEmpty()) return@runCatching normalize(fallback, barCount)

        List(barCount) { 0.2f }
    }.getOrElse {
        List(barCount) { 0.22f }
    }

    private fun decodePcmPeaks(
        context: Context,
        mediaUri: Uri,
        safeBars: Int
    ): List<Float> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var codecStarted = false
        val peaks = mutableListOf<Float>()
        try {
            extractor.setDataSource(context, mediaUri, null)
            var audioIdx = -1
            var audioFormat: MediaFormat? = null
            var durationUs = 0L
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    audioFormat = fmt
                    if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                        durationUs = fmt.getLong(MediaFormat.KEY_DURATION)
                    }
                    break
                }
            }
            if (audioIdx < 0 || audioFormat == null) return emptyList()
            val mime = audioFormat.getString(MediaFormat.KEY_MIME) ?: return emptyList()
            if (durationUs <= 500_000L) return emptyList()

            extractor.selectTrack(audioIdx)
            val dec = MediaCodec.createDecoderByType(mime)
            codec = dec
            dec.configure(audioFormat, null, null, 0)
            dec.start()
            codecStarted = true

            val info = MediaCodec.BufferInfo()
            val stepUs = durationUs / safeBars
            val deadlineNs = System.nanoTime() + 4_500_000_000L // 4.5s hard cap

            for (b in 0 until safeBars) {
                if (System.nanoTime() > deadlineNs) break
                extractor.seekTo(b * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                dec.flush()

                var sumSq = 0.0
                var sampleCount = 0L
                var queued = 0
                var outFrames = 0

                while (queued < 3 || outFrames < 2) {
                    if (System.nanoTime() > deadlineNs) break
                    if (queued < 3) {
                        val inIdx = dec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = dec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                inBuf.clear()
                                val read = extractor.readSampleData(inBuf, 0)
                                if (read > 0) {
                                    dec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime.coerceAtLeast(0L), 0)
                                    extractor.advance()
                                    queued++
                                } else {
                                    queued = 3
                                }
                            } else {
                                queued = 3
                            }
                        }
                    }

                    val outIdx = dec.dequeueOutputBuffer(info, 12_000L)
                    if (outIdx >= 0) {
                        val outBuf = dec.getOutputBuffer(outIdx)
                        if (outBuf != null && info.size >= 2) {
                            outBuf.position(info.offset)
                            outBuf.limit(info.offset + info.size)
                            val pcmShorts = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val n = pcmShorts.remaining()
                            val stride = (n / 128).coerceAtLeast(1)
                            var idx = 0
                            while (idx < n) {
                                val s = pcmShorts.get(idx).toDouble() / 32768.0
                                sumSq += s * s
                                sampleCount++
                                idx += stride
                            }
                            outFrames++
                        }
                        dec.releaseOutputBuffer(outIdx, false)
                    } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && queued >= 3) {
                        break
                    }
                }

                val rms = if (sampleCount > 0L) sqrt(sumSq / sampleCount).toFloat() else 0f
                peaks.add(rms)
            }
            return peaks
        } catch (_: Throwable) {
            return emptyList()
        } finally {
            if (codecStarted) runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun extractCompressedFallback(
        context: Context,
        mediaUri: Uri,
        safeBars: Int
    ): List<Float> {
        val extractor = MediaExtractor()
        val rawSamples = mutableListOf<Float>()
        try {
            extractor.setDataSource(context, mediaUri, null)
            var audioIdx = -1
            var durationUs = 0L
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                        durationUs = fmt.getLong(MediaFormat.KEY_DURATION)
                    }
                    break
                }
            }
            if (audioIdx < 0) return emptyList()

            extractor.selectTrack(audioIdx)
            val buf = ByteBuffer.allocate(32 * 1024)
            if (durationUs > 500_000L) {
                val stepUs = durationUs / safeBars
                for (b in 0 until safeBars) {
                    extractor.seekTo(b * stepUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    var binEnergy = 0f
                    var frames = 0
                    while (frames < 3) {
                        buf.clear()
                        val size = extractor.readSampleData(buf, 0)
                        if (size <= 0) break
                        var sum = 0f
                        val step = (size / 16).coerceAtLeast(1)
                        var idx = 0
                        while (idx < size) {
                            sum += abs(buf.get(idx).toInt())
                            idx += step
                        }
                        binEnergy += sum / ((size / step).coerceAtLeast(1))
                        frames++
                        if (!extractor.advance()) break
                    }
                    rawSamples.add(if (frames > 0) binEnergy / frames else 0f)
                }
            } else {
                while (rawSamples.size < safeBars * 4) {
                    buf.clear()
                    val size = extractor.readSampleData(buf, 0)
                    if (size < 0) break
                    var sum = 0f
                    val step = (size / 16).coerceAtLeast(1)
                    var idx = 0
                    while (idx < size) {
                        sum += abs(buf.get(idx).toInt())
                        idx += step
                    }
                    rawSamples.add(sum)
                    extractor.advance()
                }
            }
            return rawSamples
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun normalize(rawSamples: List<Float>, barCount: Int): List<Float> {
        val maxVal = (rawSamples.maxOrNull() ?: 1f).coerceAtLeast(1e-4f)
        val chunkSize = (rawSamples.size.toFloat() / barCount).coerceAtLeast(1f)
        return List(barCount) { b ->
            val start = (b * chunkSize).toInt().coerceIn(0, rawSamples.lastIndex)
            val end = (((b + 1) * chunkSize).toInt()).coerceIn(start + 1, rawSamples.size)
            val avg = rawSamples.subList(start, end).average().toFloat()
            (avg / maxVal).coerceIn(0.12f, 1.0f)
        }
    }
}
