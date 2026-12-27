package com.acf.standalone.v9.engine

import java.util.UUID

enum class V9TextStyleKind {
    PLAIN, THREE_D, NEON, GRADIENT, ANIMATED, OUTLINE, GLOW, SHADOW, RETRO, CINEMATIC, SUBTITLE
}

enum class V9TextAnimKind {
    NONE, TYPEWRITER, FADE_IN, FADE_OUT, SLIDE_IN, SLIDE_OUT, ZOOM_IN, ZOOM_OUT, BOUNCE, SHAKE, POP_UP, TRACKING
}

enum class V9TextAlignMode { LEFT, CENTER, RIGHT }

data class V9RichTextLayer(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startMs: Long = 0L,
    val durationMs: Long = 3000L,
    val fontFamily: String = "sans-serif",
    val fontSizeSp: Float = 24f,
    val colorHex: String = "#FFFFFF",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val align: V9TextAlignMode = V9TextAlignMode.CENTER,
    val letterSpacing: Float = 0f,
    val lineSpacing: Float = 1.2f,
    val rotationDeg: Float = 0f,
    val positionX: Float = 0f,
    val positionY: Float = 0f,
    val opacity: Float = 1f,
    val backgroundColorHex: String? = null,
    val borderColorHex: String? = null,
    val shadowEnabled: Boolean = true,
    val strokeWidth: Float = 0f,
    val styleKind: V9TextStyleKind = V9TextStyleKind.PLAIN,
    val animation: V9TextAnimKind = V9TextAnimKind.NONE
)

data class V9SubtitleCue(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val language: String = "auto",
    val highlightWordIndex: Int = -1,
    val karaokeMode: Boolean = false
)

object V9SubtitleFormatHelper {
    fun exportSrt(cues: List<V9SubtitleCue>): String = cues.sortedBy { it.startMs }.mapIndexed { idx, c ->
        "${idx + 1}\n${fmtSrtTime(c.startMs)} --> ${fmtSrtTime(c.endMs)}\n${c.text}\n"
    }.joinToString("\n")

    fun exportVtt(cues: List<V9SubtitleCue>): String =
        "WEBVTT\n\n" + cues.sortedBy { it.startMs }.joinToString("\n") { c ->
            "${fmtVttTime(c.startMs)} --> ${fmtVttTime(c.endMs)}\n${c.text}\n"
        }

    private fun fmtSrtTime(ms: Long): String {
        val s = ms.coerceAtLeast(0L)
        return String.format(java.util.Locale.US, "%02d:%02d:%02d,%03d", s / 3600000, (s / 60000) % 60, (s / 1000) % 60, s % 1000)
    }

    private fun fmtVttTime(ms: Long): String = fmtSrtTime(ms).replace(',', '.')
}
