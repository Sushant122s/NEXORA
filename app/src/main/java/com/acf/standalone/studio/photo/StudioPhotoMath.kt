package com.acf.standalone.studio.photo

import java.util.UUID

/**
 * Pure-Kotlin data models and math for NEXORA AI v11 Photo Editor & Collage Maker.
 * 100% JVM unit-testable without Android dependencies.
 */
data class PhotoAdjustState(
    val brightness: Float = 0f,   // -1f..1f
    val contrast: Float = 0f,     // -1f..1f
    val saturation: Float = 0f,   // -1f..1f
    val warmth: Float = 0f,       // -1f..1f
    val exposure: Float = 0f,     // -1f..1f
    val shadows: Float = 0f,      // -1f..1f
    val highlights: Float = 0f,   // -1f..1f
    val tint: Float = 0f,         // -1f..1f (green <-> magenta)
    val hueDeg: Float = 0f,       // -180f..180f
    val fade: Float = 0f,         // 0f..1f
    val vignette: Float = 0f,     // 0f..1f
    val focusBlur: Float = 0f,    // 0f..1f (selective radial background blur)
    val grain: Float = 0f,        // 0f..1f (film grain texture)
    val vibrance: Float = 0f,     // -1f..1f (smart low-saturation boost)
    val clarity: Float = 0f,      // 0f..1f
    val straightenDeg: Float = 0f // -45f..45f
)

enum class DrawBrushStyle(val label: String) {
    BRUSH("Brush"),
    HIGHLIGHTER("Highlighter"),
    NEON("Neon")
}

enum class PhotoCreativeFx(val label: String) {
    NONE("None"),
    RGB_SPLIT("RGB Split"),
    PIXELATE("Pixelate"),
    POSTERIZE("Posterize"),
    INVERT("Invert")
}

enum class PhotoExportScale(val label: String, val factor: Float) {
    ORIGINAL("Original", 1.0f),
    SCALE_75("75%", 0.75f),
    SCALE_50("50%", 0.50f),
    HD_1080("1080px", -1f)
}

enum class PhotoShapeKind(val label: String) {
    CIRCLE("Circle"),
    BOX("Box"),
    STAR("Star"),
    BADGE_SUB("SUB"),
    BADGE_NEW("NEW"),
    BADGE_PRO("PRO")
}

data class PhotoShapeLayer(
    val id: String = UUID.randomUUID().toString(),
    val kind: PhotoShapeKind = PhotoShapeKind.STAR,
    val xNorm: Float = 0.5f,
    val yNorm: Float = 0.5f,
    val sizeRatio: Float = 0.16f, // relative to min side
    val colorArgb: Int = 0xFF22D3EE.toInt()
)

data class PhotoFrameConfig(
    val thicknessNorm: Float = 0f,  // 0f..0.08f of min image side
    val cornerNorm: Float = 0f,     // 0f..0.18f of min image side
    val colorArgb: Int = 0xFFFFFFFF.toInt()
)

data class PhotoTextLayer(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "NEXORA",
    val xNorm: Float = 0.5f,        // 0..1 relative to image width
    val yNorm: Float = 0.5f,        // 0..1 relative to image height
    val sizeRatio: Float = 0.075f,  // relative to min image side
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val strokeEnabled: Boolean = false,
    val strokeColorArgb: Int = 0xFF000000.toInt(),
    val bold: Boolean = true,
    val bgEnabled: Boolean = false,
    val bgColorArgb: Int = 0xCC090C11.toInt(),
    val rotationDeg: Float = 0f
)

enum class CollageAspect(val label: String, val outW: Int, val outH: Int) {
    SQUARE("1:1", 1080, 1080),
    FEED_4_5("4:5", 1080, 1350),
    REEL_9_16("9:16", 1080, 1920),
    YT_16_9("16:9", 1920, 1080)
}

enum class CollageLayout(val label: String, val slotCount: Int) {
    SPLIT_2_H("2 Side", 2),
    SPLIT_2_V("2 Stack", 2),
    GRID_3("3 Grid", 3),
    GRID_4("4 Grid", 4)
}

data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

data class RgbHistogram(val red: FloatArray, val green: FloatArray, val blue: FloatArray)

data class PhotoRecipe(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val filterName: String,
    val filterIntensity: Float,
    val creativeFxName: String,
    val adjust: PhotoAdjustState
)

object StudioPhotoMath {

    fun clampStraighten(deg: Float): Float = deg.coerceIn(-45f, 45f)

    fun effectiveBrightness(brightness: Float, exposure: Float, fade: Float): Float {
        return (brightness + exposure * 0.55f + fade * 0.14f).coerceIn(-1f, 1f)
    }

    fun effectiveContrast(contrast: Float, fade: Float, clarity: Float): Float {
        return (contrast - fade * 0.25f + clarity * 0.18f).coerceIn(-1f, 1f)
    }

    /** Computes a pure-Kotlin shadow/highlight luminance adjustment in 0..1 range. */
    fun applyShadowHighlight(luma01: Float, shadows: Float, highlights: Float): Float {
        val x = luma01.coerceIn(0f, 1f)
        val shadowWeight = (1f - x) * (1f - x)
        val highlightWeight = x * x
        return (x + shadows.coerceIn(-1f, 1f) * 0.35f * shadowWeight +
            highlights.coerceIn(-1f, 1f) * 0.35f * highlightWeight).coerceIn(0f, 1f)
    }

    /** Builds a 4x5 RGBA ColorMatrix applying hue rotation (degrees) and green/magenta tint. */
    fun tintAndHueMatrix(tint: Float, hueDeg: Float): FloatArray {
        val t = tint.coerceIn(-1f, 1f)
        val rad = Math.toRadians(hueDeg.coerceIn(-180f, 180f).toDouble())
        val cosA = kotlin.math.cos(rad).toFloat()
        val sinA = kotlin.math.sin(rad).toFloat()
        val lumR = 0.213f; val lumG = 0.715f; val lumB = 0.072f
        return floatArrayOf(
            lumR + cosA * (1f - lumR) + sinA * (-lumR) + t * 0.08f, lumG + cosA * (-lumG) + sinA * (-lumG), lumB + cosA * (-lumB) + sinA * (1f - lumB), 0f, t * 8f,
            lumR + cosA * (-lumR) + sinA * 0.143f, lumG + cosA * (1f - lumG) + sinA * 0.140f - t * 0.08f, lumB + cosA * (-lumB) + sinA * (-0.283f), 0f, -t * 10f,
            lumR + cosA * (-lumR) + sinA * (-(1f - lumR)), lumG + cosA * (-lumG) + sinA * lumG, lumB + cosA * (1f - lumB) + sinA * lumB + t * 0.08f, 0f, t * 8f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun computeCollageCells(layout: CollageLayout, gapNorm: Float): List<NormalizedRect> {
        val g = gapNorm.coerceIn(0f, 0.06f)
        val half = 0.5f
        return when (layout) {
            CollageLayout.SPLIT_2_H -> listOf(
                NormalizedRect(g, g, half - g / 2f, 1f - g),
                NormalizedRect(half + g / 2f, g, 1f - g, 1f - g)
            )
            CollageLayout.SPLIT_2_V -> listOf(
                NormalizedRect(g, g, 1f - g, half - g / 2f),
                NormalizedRect(g, half + g / 2f, 1f - g, 1f - g)
            )
            CollageLayout.GRID_3 -> listOf(
                NormalizedRect(g, g, half - g / 2f, 1f - g),
                NormalizedRect(half + g / 2f, g, 1f - g, half - g / 2f),
                NormalizedRect(half + g / 2f, half + g / 2f, 1f - g, 1f - g)
            )
            CollageLayout.GRID_4 -> listOf(
                NormalizedRect(g, g, half - g / 2f, half - g / 2f),
                NormalizedRect(half + g / 2f, g, 1f - g, half - g / 2f),
                NormalizedRect(g, half + g / 2f, half - g / 2f, 1f - g),
                NormalizedRect(half + g / 2f, half + g / 2f, 1f - g, 1f - g)
            )
        }
    }

    /** Computes a normalized luminance histogram (0..1) from raw ARGB pixels. */
    fun computeHistogramBins(pixelsArgb: IntArray, binCount: Int = 32): FloatArray {
        val bins = binCount.coerceIn(8, 64)
        val counts = IntArray(bins)
        if (pixelsArgb.isEmpty()) return FloatArray(bins)
        var maxCount = 1
        val step = (pixelsArgb.size / 4096).coerceAtLeast(1)
        var i = 0
        while (i < pixelsArgb.size) {
            val c = pixelsArgb[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 255f)
            val idx = ((luma / 255f) * (bins - 1)).toInt().coerceIn(0, bins - 1)
            counts[idx]++
            if (counts[idx] > maxCount) maxCount = counts[idx]
            i += step
        }
        return FloatArray(bins) { idx -> counts[idx].toFloat() / maxCount.toFloat() }
    }

    /** Computes normalized 3-channel RGB histograms (0..1) from raw ARGB pixels. */
    fun computeRgbHistogram(pixelsArgb: IntArray, binCount: Int = 32): RgbHistogram {
        val bins = binCount.coerceIn(8, 64)
        val rCnt = IntArray(bins)
        val gCnt = IntArray(bins)
        val bCnt = IntArray(bins)
        if (pixelsArgb.isEmpty()) return RgbHistogram(FloatArray(bins), FloatArray(bins), FloatArray(bins))
        var maxCount = 1
        val step = (pixelsArgb.size / 4096).coerceAtLeast(1)
        var i = 0
        while (i < pixelsArgb.size) {
            val c = pixelsArgb[i]
            val ri = (((c ushr 16) and 0xFF) / 255f * (bins - 1)).toInt().coerceIn(0, bins - 1)
            val gi = (((c ushr 8) and 0xFF) / 255f * (bins - 1)).toInt().coerceIn(0, bins - 1)
            val bi = ((c and 0xFF) / 255f * (bins - 1)).toInt().coerceIn(0, bins - 1)
            rCnt[ri]++; gCnt[gi]++; bCnt[bi]++
            if (rCnt[ri] > maxCount) maxCount = rCnt[ri]
            if (gCnt[gi] > maxCount) maxCount = gCnt[gi]
            if (bCnt[bi] > maxCount) maxCount = bCnt[bi]
            i += step
        }
        val denom = maxCount.toFloat()
        return RgbHistogram(
            red = FloatArray(bins) { rCnt[it] / denom },
            green = FloatArray(bins) { gCnt[it] / denom },
            blue = FloatArray(bins) { bCnt[it] / denom }
        )
    }

    /** Deterministic pseudo-random film grain offset in [-amount, +amount] (0..1 space). */
    fun deterministicGrain(index: Int, intensity: Float): Float {
        val h = ((index * 1103515245 + 12345) ushr 16) and 0x7FFF
        val n = (h / 32767f) * 2f - 1f
        return n * intensity.coerceIn(0f, 1f) * 0.16f
    }

    /** Smart vibrance boost that lifts muted pixels more than already-saturated pixels. */
    fun vibranceGain(r: Float, g: Float, b: Float, vibrance: Float): Float {
        val maxC = maxOf(r, maxOf(g, b))
        val minC = minOf(r, minOf(g, b))
        val sat = (maxC - minC).coerceIn(0f, 1f)
        return 1f + vibrance.coerceIn(-1f, 1f) * (1f - sat) * 0.65f
    }

    /** Computes safe scaled export dimensions preserving aspect ratio. */
    fun computeExportDimensions(srcW: Int, srcH: Int, scale: PhotoExportScale): Pair<Int, Int> {
        val w = srcW.coerceAtLeast(1)
        val h = srcH.coerceAtLeast(1)
        return when (scale) {
            PhotoExportScale.ORIGINAL -> w to h
            PhotoExportScale.SCALE_75 -> (w * 0.75f).toInt().coerceAtLeast(1) to (h * 0.75f).toInt().coerceAtLeast(1)
            PhotoExportScale.SCALE_50 -> (w * 0.50f).toInt().coerceAtLeast(1) to (h * 0.50f).toInt().coerceAtLeast(1)
            PhotoExportScale.HD_1080 -> {
                val maxSide = maxOf(w, h)
                if (maxSide <= 1080) w to h
                else {
                    val r = 1080f / maxSide.toFloat()
                    (w * r).toInt().coerceAtLeast(1) to (h * r).toInt().coerceAtLeast(1)
                }
            }
        }
    }

    /** Quantizes a 0..255 color channel to [levels] posterized steps. */
    fun posterizeChannel(v: Int, levels: Int = 5): Int {
        val l = levels.coerceIn(2, 16)
        val step = 255f / (l - 1)
        val bucket = kotlin.math.round(v.coerceIn(0, 255) / step)
        return (bucket * step).toInt().coerceIn(0, 255)
    }
}

/**
 * Lightweight bounded Undo / Redo snapshot stack for Photo Editor state.
 */
class StudioHistoryStack<T>(private val maxSteps: Int = 25) {
    private val undoStack = ArrayDeque<T>()
    private val redoStack = ArrayDeque<T>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun push(snapshot: T) {
        undoStack.addLast(snapshot)
        if (undoStack.size > maxSteps) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(current: T): T? {
        if (undoStack.isEmpty()) return null
        redoStack.addLast(current)
        return undoStack.removeLast()
    }

    fun redo(current: T): T? {
        if (redoStack.isEmpty()) return null
        undoStack.addLast(current)
        return redoStack.removeLast()
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
    }
}
