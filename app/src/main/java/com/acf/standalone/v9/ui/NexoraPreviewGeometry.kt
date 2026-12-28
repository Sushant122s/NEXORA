package com.acf.standalone.v9.ui

/**
 * Pure-JVM aspect-fit geometry helper for the NEXORA video preview canvas.
 * Prevents horizontal/vertical stretching when bottom sheets resize the preview slot,
 * and locks the project aspect ratio across multi-clip scrubbing.
 */
object NexoraPreviewGeometry {

    const val DEFAULT_PORTRAIT_RATIO = 9f / 16f

    /**
     * Resolves a single stable canvas aspect ratio (width / height) for the project.
     * In ORIGINAL mode, anchors to the primary clip's crop/dimensions rather than jumping per scrubbed clip.
     */
    fun resolveCanvasAspectRatio(
        selectedAspectRatio: Float?,
        primaryClipCropRatio: String?,
        primaryMediaWidth: Int,
        primaryMediaHeight: Int,
        rotationDeg: Int = 0
    ): Float {
        // Explicit project aspect ratio always wins
        if (selectedAspectRatio != null && selectedAspectRatio > 0.1f && selectedAspectRatio < 10f) {
            return selectedAspectRatio
        }
        // Optional explicit crop override on the primary clip
        parseRatioLabel(primaryClipCropRatio)?.let { return it }

        // Otherwise lock to the primary clip's actual decoded media dimensions (respecting 90/270 rotation)
        if (primaryMediaWidth > 0 && primaryMediaHeight > 0) {
            val normalizedRot = ((rotationDeg % 360) + 360) % 360
            val swap = normalizedRot == 90 || normalizedRot == 270
            val w = (if (swap) primaryMediaHeight else primaryMediaWidth).toFloat()
            val h = (if (swap) primaryMediaWidth else primaryMediaHeight).toFloat()
            return (w / h).coerceIn(0.25f, 4f)
        }
        return DEFAULT_PORTRAIT_RATIO
    }

    fun parseRatioLabel(label: String?): Float? = when (label?.trim()) {
        "9:16" -> 9f / 16f
        "16:9" -> 16f / 9f
        "1:1" -> 1f
        "4:5" -> 4f / 5f
        "3:4" -> 3f / 4f
        "4:3" -> 4f / 3f
        "21:9" -> 21f / 9f
        else -> null
    }

    /**
     * Computes exact fitted (width, height) that preserves [targetRatio] and stays inside
     * ([containerWidth], [containerHeight]) * [paddingScale].
     */
    fun fitWithinBounds(
        containerWidth: Float,
        containerHeight: Float,
        targetRatio: Float,
        paddingScale: Float = 0.94f
    ): Pair<Float, Float> {
        val safeW = (containerWidth * paddingScale).coerceAtLeast(1f)
        val safeH = (containerHeight * paddingScale).coerceAtLeast(1f)
        val ratio = targetRatio.coerceIn(0.25f, 4f)
        val containerRatio = safeW / safeH
        return if (containerRatio > ratio) {
            // Container is wider than video -> constrain by height
            (safeH * ratio) to safeH
        } else {
            // Container is taller than video -> constrain by width
            safeW to (safeW / ratio)
        }
    }
}
