package com.acf.standalone.v9.ui

data class V9RenderSnapshot(
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val rgbSplit: Float = 0f,
    val vhsAmount: Float = 0f,
    val vignette: Float = 0f,
    val chromaKey: Float = 0f,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val customText: String = "",
    val captionCount: Int = 0,
    val exposure: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val sharpness: Float = 0f,
    val tint: Float = 0f
)
