package com.acf.standalone.v9.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI

data class ProTextStyle(
    val fontId: String = "sans",
    val fontSizeSp: Float = 22f,
    val textColorArgb: Int = 0xFFFFFFFF.toInt(),
    val bgColorArgb: Int = 0x00000000,
    val bgAlpha: Float = 0.55f,
    val strokeColorArgb: Int = 0xFF000000.toInt(),
    val strokeWidth: Float = 0f,
    val shadowEnabled: Boolean = true,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val letterSpacing: Float = 0f,
    val animationId: String = "none",
    val animDurationMs: Long = 700L,
    val opacity: Float = 1f,
    val rotationDeg: Float = 0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("fontId", fontId)
        put("fontSizeSp", fontSizeSp.toDouble())
        put("textColorArgb", textColorArgb)
        put("bgColorArgb", bgColorArgb)
        put("bgAlpha", bgAlpha.toDouble())
        put("strokeColorArgb", strokeColorArgb)
        put("strokeWidth", strokeWidth.toDouble())
        put("shadowEnabled", shadowEnabled)
        put("bold", bold)
        put("italic", italic)
        put("underline", underline)
        put("letterSpacing", letterSpacing.toDouble())
        put("animationId", animationId)
        put("animDurationMs", animDurationMs)
        put("opacity", opacity.coerceIn(0f, 1f).toDouble())
        put("rotationDeg", rotationDeg.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): ProTextStyle {
            if (obj == null) return ProTextStyle()
            return ProTextStyle(
                fontId = obj.optString("fontId", "sans"),
                fontSizeSp = obj.optDouble("fontSizeSp", 22.0).toFloat().coerceIn(12f, 52f),
                textColorArgb = obj.optInt("textColorArgb", 0xFFFFFFFF.toInt()),
                bgColorArgb = obj.optInt("bgColorArgb", 0x00000000),
                bgAlpha = obj.optDouble("bgAlpha", 0.55).toFloat().coerceIn(0f, 1f),
                strokeColorArgb = obj.optInt("strokeColorArgb", 0xFF000000.toInt()),
                strokeWidth = obj.optDouble("strokeWidth", 0.0).toFloat().coerceIn(0f, 10f),
                shadowEnabled = obj.optBoolean("shadowEnabled", true),
                bold = obj.optBoolean("bold", true),
                italic = obj.optBoolean("italic", false),
                underline = obj.optBoolean("underline", false),
                letterSpacing = obj.optDouble("letterSpacing", 0.0).toFloat().coerceIn(0f, 0.35f),
                animationId = obj.optString("animationId", "none"),
                animDurationMs = obj.optLong("animDurationMs", 700L).coerceIn(200L, 3000L),
                opacity = obj.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
                rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat().coerceIn(-360f, 360f)
            )
        }
    }
}

data class NexoraTextLayer(
    val id: String,
    val text: String,
    val startMs: Long = 0L,
    val endMs: Long = 5000L,
    val offsetX: Float = 0f,
    val offsetY: Float = -60f,
    val style: ProTextStyle = ProTextStyle()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("text", text)
        put("startMs", startMs)
        put("endMs", endMs)
        put("offsetX", offsetX.toDouble())
        put("offsetY", offsetY.toDouble())
        put("style", style.toJson())
    }

    companion object {
        fun fromJson(obj: JSONObject): NexoraTextLayer = NexoraTextLayer(
            id = obj.optString("id", "txt_${System.currentTimeMillis()}"),
            text = obj.optString("text", ""),
            startMs = obj.optLong("startMs", 0L),
            endMs = obj.optLong("endMs", 5000L),
            offsetX = obj.optDouble("offsetX", 0.0).toFloat(),
            offsetY = obj.optDouble("offsetY", -60.0).toFloat(),
            style = ProTextStyle.fromJson(obj.optJSONObject("style"))
        )

        fun listToJsonString(list: List<NexoraTextLayer>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String): List<NexoraTextLayer> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
            }.getOrDefault(emptyList())
        }
    }
}

data class SrtCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("startMs", startMs)
        put("endMs", endMs)
        put("text", text)
    }

    companion object {
        fun listToJsonString(list: List<SrtCue>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String): List<SrtCue> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    SrtCue(o.optLong("startMs", 0L), o.optLong("endMs", 0L), o.optString("text", ""))
                }
            }.getOrDefault(emptyList())
        }
    }
}

data class TextAnimFrame(
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val offsetYNorm: Float = 0f,
    val visibleText: String = ""
)

object NexoraProTextEngine {
    val fontOptions = listOf(
        "sans" to "Sans",
        "serif" to "Serif",
        "mono" to "Mono",
        "condensed" to "Impact",
        "cursive" to "Script"
    )

    val animOptions = listOf(
        "none" to "None",
        "fade" to "Fade",
        "slide_up" to "Slide Up",
        "zoom" to "Zoom",
        "bounce" to "Bounce",
        "typewriter" to "Typewriter"
    )

    val colorSwatches = listOf(
        "White" to 0xFFFFFFFF.toInt(),
        "Yellow" to 0xFFFACC15.toInt(),
        "Cyan" to 0xFF22D3EE.toInt(),
        "Pink" to 0xFFF472B6.toInt(),
        "Orange" to 0xFFFB923C.toInt(),
        "Red" to 0xFFEF4444.toInt(),
        "Lime" to 0xFF4ADE80.toInt(),
        "Purple" to 0xFFA855F7.toInt(),
        "Black" to 0xFF0B0E14.toInt()
    )

    val bgSwatches = listOf(
        "None" to 0x00000000,
        "Black" to 0xFF000000.toInt(),
        "White" to 0xFFFFFFFF.toInt(),
        "Cyan" to 0xFF0891B2.toInt(),
        "Red" to 0xFFDC2626.toInt(),
        "Yellow" to 0xFFEAB308.toInt(),
        "Purple" to 0xFF7C3AED.toInt()
    )

    val strokeSwatches = listOf(
        "Off" to 0x00000000,
        "Black" to 0xFF000000.toInt(),
        "White" to 0xFFFFFFFF.toInt(),
        "Cyan" to 0xFF00E5FF.toInt(),
        "Red" to 0xFFEF4444.toInt()
    )

    fun resolveTypeface(fontId: String, bold: Boolean, italic: Boolean): Typeface {
        val styleFlags = when {
            bold && italic -> Typeface.BOLD_ITALIC
            bold -> Typeface.BOLD
            italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val base = when (fontId) {
            "serif" -> Typeface.SERIF
            "mono" -> Typeface.MONOSPACE
            "condensed" -> Typeface.create("sans-serif-condensed", styleFlags)
            "cursive" -> Typeface.create("cursive", styleFlags)
            else -> Typeface.SANS_SERIF
        }
        return Typeface.create(base, styleFlags)
    }

    fun evaluateAnimation(
        text: String,
        playMs: Long,
        startMs: Long,
        endMs: Long,
        style: ProTextStyle
    ): TextAnimFrame {
        if (text.isBlank()) return TextAnimFrame(alpha = 0f, visibleText = "")
        val elapsed = (playMs - startMs).coerceAtLeast(0L)
        val remaining = (endMs - playMs).coerceAtLeast(0L)
        val dur = style.animDurationMs.coerceAtLeast(200L).toFloat()
        val pIn = (elapsed / dur).coerceIn(0f, 1f)
        val pOut = if (endMs > startMs) (remaining / (dur * 0.6f)).coerceIn(0f, 1f) else 1f
        return when (style.animationId) {
            "fade" -> TextAnimFrame(alpha = (pIn * pOut).coerceIn(0f, 1f), visibleText = text)
            "slide_up" -> {
                val ease = 1f - (1f - pIn) * (1f - pIn)
                TextAnimFrame(
                    alpha = (ease * pOut).coerceIn(0f, 1f),
                    offsetYNorm = (1f - ease) * 0.14f,
                    visibleText = text
                )
            }
            "zoom" -> {
                val ease = 1f - (1f - pIn) * (1f - pIn)
                TextAnimFrame(
                    alpha = pOut,
                    scale = 0.35f + 0.65f * ease,
                    visibleText = text
                )
            }
            "bounce" -> {
                val sc = if (pIn >= 1f) 1f else {
                    (1f - kotlin.math.exp((-6f * pIn).toDouble()).toFloat() * kotlin.math.cos((pIn * 3.5f * PI).toDouble()).toFloat())
                        .coerceIn(0.2f, 1.35f)
                }
                TextAnimFrame(alpha = pOut, scale = sc, visibleText = text)
            }
            "typewriter" -> {
                val count = ((text.length * pIn).toInt()).coerceIn(1, text.length)
                TextAnimFrame(alpha = pOut, visibleText = text.substring(0, count))
            }
            else -> TextAnimFrame(alpha = 1f, scale = 1f, offsetYNorm = 0f, visibleText = text)
        }
    }

    fun renderStyledTextBitmap(text: String, style: ProTextStyle, scaleFactor: Float = 2.2f): Bitmap {
        if (text.isBlank()) {
            return Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        }
        val textPx = (style.fontSizeSp * scaleFactor).coerceIn(24f, 160f)
        val safeOpacity = style.opacity.coerceIn(0f, 1f)
        val tf = resolveTypeface(style.fontId, style.bold, style.italic)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.textColorArgb
            alpha = ((android.graphics.Color.alpha(style.textColorArgb) / 255f) * safeOpacity * 255f).toInt().coerceIn(0, 255)
            textSize = textPx
            typeface = tf
            isUnderlineText = style.underline
            letterSpacing = style.letterSpacing
            textAlign = Paint.Align.CENTER
            if (style.shadowEnabled) {
                setShadowLayer(textPx * 0.14f, 0f, textPx * 0.08f, AndroidColor.argb(190, 0, 0, 0))
            }
        }
        val strokePaint = if (style.strokeWidth > 0.2f && (style.strokeColorArgb ushr 24) > 0) {
            Paint(fillPaint).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = style.strokeWidth * scaleFactor * 0.9f
                strokeJoin = Paint.Join.ROUND
                color = style.strokeColorArgb
                alpha = ((android.graphics.Color.alpha(style.strokeColorArgb) / 255f) * safeOpacity * 255f).toInt().coerceIn(0, 255)
                clearShadowLayer()
            }
        } else null

        val lines = text.split("\n").ifEmpty { listOf(text) }
        val fm = fillPaint.fontMetrics
        val lineH = (fm.descent - fm.ascent) * 1.18f
        val maxW = lines.maxOfOrNull { fillPaint.measureText(it) } ?: textPx
        val padX = (textPx * 0.65f + style.strokeWidth * scaleFactor).toInt()
        val padY = (textPx * 0.40f + style.strokeWidth * scaleFactor).toInt()
        val bmpW = (maxW + padX * 2).toInt().coerceIn(32, 1600)
        val bmpH = (lineH * lines.size + padY * 2).toInt().coerceIn(32, 900)

        val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val hasBg = (style.bgColorArgb ushr 24) > 0 && style.bgAlpha > 0.02f
        if (hasBg) {
            val alphaInt = (style.bgAlpha * safeOpacity * 255f).toInt().coerceIn(0, 255)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = (style.bgColorArgb and 0x00FFFFFF) or (alphaInt shl 24)
            }
            val radius = textPx * 0.28f
            canvas.drawRoundRect(RectF(2f, 2f, bmpW - 2f, bmpH - 2f), radius, radius, bgPaint)
        }

        val cx = bmpW / 2f
        var y = padY - fm.ascent
        lines.forEach { line ->
            strokePaint?.let { canvas.drawText(line, cx, y, it) }
            canvas.drawText(line, cx, y, fillPaint)
            y += lineH
        }
        val safeRot = style.rotationDeg.coerceIn(-360f, 360f)
        if (kotlin.math.abs(safeRot) > 0.5f) {
            val matrix = android.graphics.Matrix().apply { postRotate(safeRot) }
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            if (rotated !== bmp) bmp.recycle()
            return rotated
        }
        return bmp
    }

    fun parseSrtOrVtt(raw: String): List<SrtCue> {
        val cleaned = raw.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (cleaned.isEmpty()) return emptyList()
        val timeRegex = Regex("""(\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}\s*-->\s*(\d{1,2}:)?\d{2}:\d{2}[.,]\d{3}""")
        val blocks = cleaned.split(Regex("\n\\s*\n"))
        val result = mutableListOf<SrtCue>()
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty() || lines.first().startsWith("WEBVTT", ignoreCase = true) || lines.first().startsWith("NOTE")) continue
            val tsIdx = lines.indexOfFirst { timeRegex.containsMatchIn(it) }
            if (tsIdx < 0 || tsIdx + 1 >= lines.size) continue
            val tsLine = lines[tsIdx]
            val parts = tsLine.split("-->")
            if (parts.size < 2) continue
            val start = parseTimestampMs(parts[0].trim())
            val end = parseTimestampMs(parts[1].trim().substringBefore(" "))
            val body = lines.drop(tsIdx + 1).joinToString("\n").replace(Regex("<[^>]+>"), "").trim()
            if (body.isNotEmpty() && end > start) {
                result.add(SrtCue(start, end, body))
            }
        }
        return result.sortedBy { it.startMs }
    }

    private fun parseTimestampMs(ts: String): Long {
        val norm = ts.replace(',', '.')
        val segs = norm.split(":")
        return try {
            val h: Long
            val m: Long
            val secPart: String
            if (segs.size == 3) {
                h = segs[0].toLong()
                m = segs[1].toLong()
                secPart = segs[2]
            } else if (segs.size == 2) {
                h = 0L
                m = segs[0].toLong()
                secPart = segs[1]
            } else {
                return 0L
            }
            val secSegs = secPart.split(".")
            val s = secSegs[0].toLong()
            val ms = secSegs.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLong() ?: 0L
            ((h * 3600L) + (m * 60L) + s) * 1000L + ms
        } catch (_: Throwable) {
            0L
        }
    }

    fun activeCueAt(cues: List<SrtCue>, playMs: Long): SrtCue? =
        cues.firstOrNull { playMs in it.startMs..it.endMs }
}
