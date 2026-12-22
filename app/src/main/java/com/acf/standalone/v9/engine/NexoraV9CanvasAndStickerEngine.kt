package com.acf.standalone.v9.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter

data class NexoraCanvasBgPreset(
    val name: String,
    val isGradient: Boolean,
    val startArgb: Int,
    val endArgb: Int
)

object NexoraCanvasBgCatalog {
    val solids = listOf(
        NexoraCanvasBgPreset("Black", false, 0xFF000000.toInt(), 0xFF000000.toInt()),
        NexoraCanvasBgPreset("Slate", false, 0xFF1E293B.toInt(), 0xFF1E293B.toInt()),
        NexoraCanvasBgPreset("Navy", false, 0xFF0F172A.toInt(), 0xFF0F172A.toInt()),
        NexoraCanvasBgPreset("Burgundy", false, 0xFF450A0A.toInt(), 0xFF450A0A.toInt()),
        NexoraCanvasBgPreset("Cream", false, 0xFFF5F5DC.toInt(), 0xFFF5F5DC.toInt()),
        NexoraCanvasBgPreset("Cyan", false, 0xFF083344.toInt(), 0xFF083344.toInt())
    )

    val gradients = listOf(
        NexoraCanvasBgPreset("Sunset", true, 0xFFFF5F6D.toInt(), 0xFFFFC371.toInt()),
        NexoraCanvasBgPreset("Neon", true, 0xFF00F5A0.toInt(), 0xFF00D9F5.toInt()),
        NexoraCanvasBgPreset("Ocean", true, 0xFF2193B0.toInt(), 0xFF6DD5ED.toInt()),
        NexoraCanvasBgPreset("Emerald", true, 0xFF134E5E.toInt(), 0xFF71B280.toInt()),
        NexoraCanvasBgPreset("Rose", true, 0xFF642B73.toInt(), 0xFFC6426E.toInt()),
        NexoraCanvasBgPreset("Midnight", true, 0xFF0F2027.toInt(), 0xFF2C5364.toInt())
    )

    val all: List<NexoraCanvasBgPreset> = solids + gradients

    fun find(name: String): NexoraCanvasBgPreset =
        all.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: solids.first()

    fun resolvePreviewBrush(name: String): Brush {
        val p = find(name)
        return if (p.isGradient) {
            Brush.linearGradient(listOf(Color(p.startArgb), Color(p.endArgb)))
        } else {
            Brush.verticalGradient(listOf(Color(p.startArgb), Color(p.endArgb)))
        }
    }

    fun renderStickerBitmap(emoji: String, sizePx: Int = 220): Bitmap {
        val safeSize = sizePx.coerceIn(96, 360)
        val bmp = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = safeSize * 0.68f
            textAlign = Paint.Align.CENTER
            color = AColor.WHITE
        }
        val fm = paint.fontMetrics
        val cy = safeSize / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(emoji, safeSize / 2f, cy, paint)
        return bmp
    }

    fun renderCanvasBorderMatte(name: String, width: Int = 720, height: Int = 1280, padPx: Int = 18): Bitmap? {
        if (name.equals("Black", ignoreCase = true)) return null
        val p = find(name)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (p.isGradient) {
            paint.shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                p.startArgb, p.endArgb, Shader.TileMode.CLAMP
            )
        } else {
            paint.color = p.startArgb
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
        canvas.drawRect(
            padPx.toFloat(), padPx.toFloat(),
            (width - padPx).toFloat(), (height - padPx).toFloat(),
            clearPaint
        )
        return bmp
    }
}

object NexoraBlendModeHelper {
    val splicePresets: List<Pair<String, Float>> = listOf(
        "Normal" to 1.0f,
        "Soft" to 0.72f,
        "Ghost" to 0.45f,
        "Subtle" to 0.28f,
        "Screen" to 0.90f,
        "Multiply" to 0.90f,
        "Lighten" to 0.88f,
        "Overlay" to 0.88f
    )

    fun composeColorFilter(spliceName: String): ColorFilter? = when (spliceName) {
        "Screen" -> ColorFilter.tint(Color(0x66FFFFFF), BlendMode.Screen)
        "Multiply" -> ColorFilter.tint(Color(0x558899AA), BlendMode.Multiply)
        "Lighten" -> ColorFilter.tint(Color(0x44FFFFFF), BlendMode.Lighten)
        "Overlay" -> ColorFilter.tint(Color(0x4480D8FF), BlendMode.Overlay)
        else -> null
    }

    fun applyBlendToBitmap(src: Bitmap, spliceName: String): Bitmap {
        val mode = when (spliceName) {
            "Screen" -> PorterDuff.Mode.SCREEN
            "Multiply" -> PorterDuff.Mode.MULTIPLY
            "Lighten" -> PorterDuff.Mode.LIGHTEN
            "Overlay" -> PorterDuff.Mode.OVERLAY
            else -> return src
        }
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val tint = when (spliceName) {
                "Screen" -> 0x44FFFFFF
                "Multiply" -> 0x4499AABB
                "Lighten" -> 0x33FFFFFF
                "Overlay" -> 0x3380D8FF
                else -> 0x00000000
            }
            colorFilter = PorterDuffColorFilter(tint, mode)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }
}
