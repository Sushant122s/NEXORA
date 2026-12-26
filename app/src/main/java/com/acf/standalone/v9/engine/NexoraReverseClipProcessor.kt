package com.acf.standalone.v9.engine

import android.content.Context
import android.media.MediaExtractor
import android.net.Uri
import android.os.Build
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Genuine reverse video/audio processor backed by bundled `libacf_ffmpeg.so`.
 * Produces a real reversed MP4 file in cacheDir/nexora_reversed/ for Media3 composition.
 */
object NexoraReverseClipProcessor {

    private const val REVERSE_TIMEOUT_SECONDS = 180L

    /**
     * Collision-free reverse cache key incorporating clip ID, source URI SHA-256 prefix, and trim window.
     * Prevents stale reversed media after relinking/replacing a clip.
     */
    internal fun reverseCacheKey(
        clipId: String,
        sourceUri: String,
        trimStartMs: Long,
        trimEndMs: Long
    ): String {
        val safeId = clipId.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(24).ifEmpty { "clip" }
        val uriHash = MessageDigest.getInstance("SHA-256")
            .digest(sourceUri.toByteArray(Charsets.UTF_8))
            .take(6)
            .joinToString("") { "%02x".format(it) }
        return "rev_${safeId}_${uriHash}_${trimStartMs.coerceAtLeast(0L)}_${trimEndMs.coerceAtLeast(0L)}.mp4"
    }

    /**
     * Pure JVM FFmpeg command builder for reversing a clip (with or without audio).
     */
    internal fun buildReverseArgs(
        ffmpegPath: String,
        inputPath: String,
        outputPath: String,
        trimStartMs: Long = 0L,
        trimEndMs: Long = 0L,
        hasAudio: Boolean = true
    ): List<String> {
        require(ffmpegPath.isNotBlank()) { "FFmpeg path must not be blank" }
        require(inputPath.isNotBlank()) { "Input path must not be blank" }
        require(outputPath.isNotBlank()) { "Output path must not be blank" }
        val safeStartMs = trimStartMs.coerceAtLeast(0L)
        if (trimEndMs > 0L && trimEndMs <= safeStartMs) {
            throw IllegalArgumentException("trimEndMs ($trimEndMs) must exceed trimStartMs ($safeStartMs)")
        }

        val cmd = mutableListOf(ffmpegPath, "-y")
        if (safeStartMs > 0L) {
            cmd.add("-ss")
            cmd.add(String.format(Locale.US, "%.3f", safeStartMs / 1000.0))
        }
        if (trimEndMs > safeStartMs) {
            val durSec = (trimEndMs - safeStartMs) / 1000.0
            cmd.add("-t")
            cmd.add(String.format(Locale.US, "%.3f", durSec))
        }
        cmd.addAll(listOf("-i", inputPath, "-vf", "reverse"))
        if (hasAudio) {
            cmd.addAll(listOf("-af", "areverse", "-c:a", "aac", "-b:a", "192k"))
        } else {
            cmd.add("-an")
        }
        cmd.addAll(
            listOf(
                "-c:v", "libx264",
                "-preset", "veryfast",
                "-crf", "20",
                "-pix_fmt", "yuv420p",
                "-movflags", "+faststart",
                outputPath
            )
        )
        return cmd
    }

    private fun killProcessCompat(proc: Process) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            proc.destroyForcibly()
        } else {
            proc.destroy()
        }
    }

    private fun waitForProcessCompat(proc: Process, timeoutSeconds: Long): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return proc.waitFor(timeoutSeconds, TimeUnit.SECONDS)
        }
        val deadlineNs = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
        while (System.nanoTime() < deadlineNs) {
            try {
                proc.exitValue()
                return true
            } catch (_: IllegalThreadStateException) {
                try {
                    Thread.sleep(100L)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return false
                }
            }
        }
        return false
    }

    private fun hasAudioTrack(path: String): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(path)
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) return true
            }
            false
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    fun reverseClipToCache(
        context: Context,
        clipId: String,
        sourceUri: Uri,
        trimStartMs: Long,
        trimEndMs: Long,
        isCancelled: () -> Boolean = { false }
    ): Result<File> = runCatching {
        val nativeDir = context.applicationInfo.nativeLibraryDir
        val ffmpegBin = File(nativeDir, "libacf_ffmpeg.so")
        if (!ffmpegBin.exists() || !ffmpegBin.canExecute()) {
            error("Bundled FFmpeg binary unavailable for reverse rendering.")
        }

        val workDir = File(context.cacheDir, "nexora_reversed").apply { mkdirs() }
        val safeId = clipId.replace(Regex("[^A-Za-z0-9_\\-]"), "_").take(24).ifEmpty { "clip" }
        val stagedInput = File(workDir, "src_${safeId}_${System.currentTimeMillis()}.mp4")
        val outFile = File(workDir, reverseCacheKey(clipId, sourceUri.toString(), trimStartMs, trimEndMs))

        // Reuse valid cached reverse result for identical trim window
        if (outFile.exists() && NexoraV9ExportEngine.validateMp4(outFile)) {
            return@runCatching outFile
        }
        if (outFile.exists()) outFile.delete()

        try {
            // Stage content:// or file:// input cleanly so FFmpeg can seek reliably
            val inputStream = context.contentResolver.openInputStream(sourceUri)
                ?: error("Unable to open clip stream for reverse rendering.")
            inputStream.use { inp ->
                FileOutputStream(stagedInput).use { out ->
                    inp.copyTo(out)
                }
            }
            if (isCancelled()) error("Reverse rendering cancelled.")

            val audioPresent = hasAudioTrack(stagedInput.absolutePath)
            val cmd = buildReverseArgs(
                ffmpegPath = ffmpegBin.absolutePath,
                inputPath = stagedInput.absolutePath,
                outputPath = outFile.absolutePath,
                trimStartMs = trimStartMs,
                trimEndMs = trimEndMs,
                hasAudio = audioPresent
            )

            val pb = ProcessBuilder(cmd)
            pb.environment()["LD_LIBRARY_PATH"] = nativeDir
            pb.redirectErrorStream(true)
            val proc = pb.start()

            val tailLog = StringBuilder()
            val readerThread = Thread {
                runCatching {
                    BufferedReader(InputStreamReader(proc.inputStream)).use { br ->
                        var line: String?
                        while (br.readLine().also { line = it } != null) {
                            if (isCancelled()) {
                                killProcessCompat(proc)
                                break
                            }
                            if (tailLog.length > 1600) tailLog.delete(0, 800)
                            tailLog.append(line).append('\n')
                        }
                    }
                }
            }.apply {
                isDaemon = true
                start()
            }

            val finished = waitForProcessCompat(proc, REVERSE_TIMEOUT_SECONDS)
            if (!finished) {
                killProcessCompat(proc)
                outFile.delete()
                error("Reverse rendering timed out (>${REVERSE_TIMEOUT_SECONDS}s). Try trimming the clip shorter.")
            }
            runCatching { readerThread.join(1000L) }

            if (isCancelled()) {
                outFile.delete()
                error("Reverse rendering cancelled.")
            }
            if (proc.exitValue() != 0 || !NexoraV9ExportEngine.validateMp4(outFile)) {
                outFile.delete()
                val detail = tailLog.toString().trim().takeLast(240)
                error("Reverse rendering failed (exit=${proc.exitValue()}): ${detail.ifEmpty { "invalid output" }}")
            }
            outFile
        } finally {
            runCatching { stagedInput.delete() }
        }
    }
}
