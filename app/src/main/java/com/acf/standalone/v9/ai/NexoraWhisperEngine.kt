package com.acf.standalone.v9.ai

import android.content.Context
import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CaptionSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val language: String = "hi-en"
)

class NexoraWhisperEngine(private val context: Context) {

    private var nativeLoaded: Boolean = false

    init {
        nativeLoaded = try {
            System.loadLibrary("whisper")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    fun isNativeReady(): Boolean = nativeLoaded

    fun getModelsDir(): File = File(context.filesDir, "models").apply { if (!exists()) mkdirs() }

    fun getActiveModelFile(): File {
        val base = File(getModelsDir(), "ggml-base.bin")
        if (base.exists() && base.length() > 10_000_000L) return base
        return File(getModelsDir(), "ggml-tiny.bin")
    }

    fun isModelReady(): Boolean {
        val f = getActiveModelFile()
        return f.exists() && f.length() > 10_000_000L
    }

    /**
     * Honest offline transcription check: never fakes success with placeholder captions.
     */
    fun transcribeOffline(mediaDurationMs: Long, languageHint: String = "hi"): Result<List<CaptionSegment>> {
        if (!isModelReady()) {
            return Result.failure(
                IllegalStateException("Whisper model missing: place ggml-tiny.bin or ggml-base.bin in ${getModelsDir().absolutePath}")
            )
        }
        if (!nativeLoaded) {
            return Result.failure(
                IllegalStateException("Native libwhisper.so is not bundled in this APK yet")
            )
        }
        return Result.failure(
            UnsupportedOperationException("Native JNI transcribe entrypoint pending for ${getActiveModelFile().name} ($languageHint, ${mediaDurationMs}ms)")
        )
    }

    fun saveSubtitleToDownloads(segments: List<CaptionSegment>, format: String = "srt"): File? {
        if (segments.isEmpty()) return null
        return try {
            val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val ext = format.lowercase(Locale.US).takeIf { it in listOf("srt", "vtt", "ass") } ?: "srt"
            val fileName = "NEXORA_CAPTIONS_${ts}.$ext"
            val content = when (ext) {
                "vtt" -> formatVtt(segments)
                "ass" -> formatAss(segments)
                else -> formatSrt(segments)
            }
            val bytes = content.toByteArray(Charsets.UTF_8)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val mimeType = when (ext) {
                    "vtt" -> "text/vtt"
                    else -> "text/plain"
                }
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
                try {
                    val outStream = resolver.openOutputStream(uri) ?: run {
                        resolver.delete(uri, null, null)
                        return null
                    }
                    outStream.use { os ->
                        os.write(bytes)
                        os.flush()
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (_: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    return null
                }
                val cacheCopy = File(context.cacheDir, fileName)
                cacheCopy.writeBytes(bytes)
                cacheCopy
            } else {
                val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!dl.exists()) dl.mkdirs()
                val out = File(dl, fileName)
                out.writeBytes(bytes)
                out
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun formatSrt(segments: List<CaptionSegment>): String {
        if (segments.isEmpty()) return ""
        val sb = StringBuilder()
        segments.forEachIndexed { idx, seg ->
            sb.append(idx + 1).append('\n')
            sb.append(toTime(seg.startMs, ',')).append(" --> ").append(toTime(seg.endMs, ',')).append('\n')
            sb.append(seg.text).append("\n\n")
        }
        return sb.toString()
    }

    fun formatVtt(segments: List<CaptionSegment>): String {
        if (segments.isEmpty()) return ""
        val sb = StringBuilder("WEBVTT\n\n")
        segments.forEach { seg ->
            sb.append(toTime(seg.startMs, '.')).append(" --> ").append(toTime(seg.endMs, '.')).append('\n')
            sb.append(seg.text).append("\n\n")
        }
        return sb.toString()
    }

    fun formatAss(segments: List<CaptionSegment>): String {
        if (segments.isEmpty()) return ""
        val sb = StringBuilder(
            "[Script Info]\nScriptType: v4.00+\nPlayResX: 1080\nPlayResY: 1920\n\n" +
            "[V4+ Styles]\nFormat: Name, Fontname, Fontsize, PrimaryColour, OutlineColour, Bold, Alignment\n" +
            "Style: Default,Noto Sans Devanagari,56,&H00FFFFFF,&H00000000,-1,2\n\n" +
            "[Events]\nFormat: Layer, Start, End, Style, Text\n"
        )
        segments.forEach { seg ->
            sb.append("Dialogue: 0,")
                .append(toAssTime(seg.startMs)).append(',')
                .append(toAssTime(seg.endMs)).append(",Default,")
                .append(seg.text.replace("\n", "\\N")).append('\n')
        }
        return sb.toString()
    }

    private fun toTime(rawMs: Long, sep: Char): String {
        val ms = rawMs.coerceAtLeast(0L)
        val hrs = ms / 3_600_000L
        val mins = (ms % 3_600_000L) / 60_000L
        val secs = (ms % 60_000L) / 1000L
        val millis = ms % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d%c%03d", hrs, mins, secs, sep, millis)
    }

    private fun toAssTime(rawMs: Long): String {
        val ms = rawMs.coerceAtLeast(0L)
        val hrs = ms / 3_600_000L
        val mins = (ms % 3_600_000L) / 60_000L
        val secs = (ms % 60_000L) / 1000L
        val cs = (ms % 1000L) / 10L
        return String.format(Locale.US, "%d:%02d:%02d.%02d", hrs, mins, secs, cs)
    }
}
