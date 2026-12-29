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
    val fade: Float = 0f,         // 0f..1f
    val vignette: Float = 0f,     // 0f..1f
    val clarity: Float = 0f,      // 0f..1f
    val straightenDeg: Float = 0f // -45f..45f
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
    val bold: Boolean = true,
    val rotationDeg: Float = 0f
)

enum class CollageLayout(val label: String, val slotCount: Int) {
    SPLIT_2_H("2 Side", 2),
    SPLIT_2_V("2 Stack", 2),
    GRID_3("3 Grid", 3),
    GRID_4("4 Grid", 4)
}

data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

object StudioPhotoMath {

    fun clampStraighten(deg: Float): Float = deg.coerceIn(-45f, 45f)

    fun effectiveBrightness(brightness: Float, exposure: Float, fade: Float): Float {
        return (brightness + exposure * 0.55f + fade * 0.14f).coerceIn(-1f, 1f)
    }

    fun effectiveContrast(contrast: Float, fade: Float, clarity: Float): Float {
        return (contrast - fade * 0.25f + clarity * 0.18f).coerceIn(-1f, 1f)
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
}
