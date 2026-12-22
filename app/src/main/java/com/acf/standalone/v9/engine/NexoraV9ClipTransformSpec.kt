package com.acf.standalone.v9.engine

data class V9CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    fun normalized(): V9CropRect {
        val l = left.coerceIn(0f, 0.95f)
        val t = top.coerceIn(0f, 0.95f)
        val r = right.coerceIn(l + 0.05f, 1f)
        val b = bottom.coerceIn(t + 0.05f, 1f)
        return V9CropRect(l, t, r, b)
    }
}

enum class V9AspectPreset(val label: String, val widthRatio: Int, val heightRatio: Int) {
    PORTRAIT_9_16("9:16", 9, 16),
    LANDSCAPE_16_9("16:9", 16, 9),
    SQUARE_1_1("1:1", 1, 1),
    CLASSIC_4_5("4:5", 4, 5),
    CINEMA_21_9("21:9", 21, 9)
}

data class V9ClipEditSpec(
    val crop: V9CropRect = V9CropRect(),
    val rotationDeg: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val positionX: Float = 0f,
    val positionY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val opacity: Float = 1f,
    val speed: Float = 1f,
    val reversed: Boolean = false,
    val freezeFrameAtMs: Long? = null,
    val audioDetached: Boolean = false,
    val audioExtractedUri: String? = null,
    val aspectPreset: V9AspectPreset = V9AspectPreset.PORTRAIT_9_16,
    val stabilizationStrength: Float = 0f,
    val flickerRemovalEnabled: Boolean = false,
    val noiseReductionStrength: Float = 0f,
    val enhancementStrength: Float = 0f
) {
    fun sanitized(): V9ClipEditSpec = copy(
        crop = crop.normalized(),
        rotationDeg = ((rotationDeg % 360f) + 360f) % 360f,
        scaleX = scaleX.coerceIn(0.1f, 5f),
        scaleY = scaleY.coerceIn(0.1f, 5f),
        opacity = opacity.coerceIn(0f, 1f),
        speed = speed.coerceIn(0.1f, 16f),
        stabilizationStrength = stabilizationStrength.coerceIn(0f, 1f),
        noiseReductionStrength = noiseReductionStrength.coerceIn(0f, 1f),
        enhancementStrength = enhancementStrength.coerceIn(0f, 1f)
    )

    fun effectiveDurationMs(sourceDurationMs: Long): Long =
        (sourceDurationMs / speed.coerceIn(0.1f, 16f)).toLong().coerceAtLeast(100L)

    fun pendingNativeCapabilities(): List<String> = buildList {
        if (reversed) add("reverse_video")
        if (stabilizationStrength > 0f) add("video_stabilization")
        if (flickerRemovalEnabled) add("flicker_removal")
        if (noiseReductionStrength > 0f) add("noise_reduction")
        if (enhancementStrength > 0f) add("video_enhancement")
    }
}
