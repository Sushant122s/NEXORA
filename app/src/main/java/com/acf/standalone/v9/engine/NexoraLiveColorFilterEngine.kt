package com.acf.standalone.v9.engine

/**
 * Pure-JVM 4x5 RGBA ColorMatrix builder that unifies:
 * - Filter preset + intensity
 * - Manual ColorAdjustState (brightness, contrast, saturation, warmth, autoEnhance)
 * - Active 150-FX preset matrix ([NexoraLiveFxColorMatrix])
 *
 * Gives instant, live real-time preview feedback matching exported color grading.
 */
object NexoraLiveColorFilterEngine {

    fun identity(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    fun multiply(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(20)
        for (row in 0..3) {
            val r = row * 5
            for (col in 0..3) {
                out[r + col] =
                    a[r] * b[col] +
                    a[r + 1] * b[5 + col] +
                    a[r + 2] * b[10 + col] +
                    a[r + 3] * b[15 + col]
            }
            out[r + 4] =
                a[r] * b[4] +
                a[r + 1] * b[9] +
                a[r + 2] * b[14] +
                a[r + 3] * b[19] +
                a[r + 4]
        }
        return out
    }

    fun saturation(sat: Float): FloatArray {
        val s = sat.coerceIn(0f, 2.5f)
        val inv = 1f - s
        val r = 0.213f * inv
        val g = 0.715f * inv
        val b = 0.072f * inv
        return floatArrayOf(
            r + s, g, b, 0f, 0f,
            r, g + s, b, 0f, 0f,
            r, g, b + s, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun contrastAndBrightness(contrast: Float, brightness: Float): FloatArray {
        val c = contrast.coerceIn(0.2f, 2.5f)
        val t = (1f - c) * 127.5f + brightness.coerceIn(-1f, 1f) * 90f
        return floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun warmth(w: Float): FloatArray {
        val v = w.coerceIn(-1f, 1f)
        return floatArrayOf(
            1f + v * 0.14f, 0f, 0f, 0f, v * 12f,
            0f, 1f + v * 0.03f, 0f, 0f, 0f,
            0f, 0f, 1f - v * 0.14f, 0f, -v * 12f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun blendWithIdentity(target: FloatArray, amount: Float): FloatArray {
        val k = amount.coerceIn(0f, 1f)
        val id = identity()
        return FloatArray(20) { i -> id[i] + (target[i] - id[i]) * k }
    }

    fun filterMatrix(filterName: String, intensity: Float): FloatArray {
        val raw = when (filterName.uppercase(java.util.Locale.US)) {
            "CINEMA" -> multiply(contrastAndBrightness(1.18f, -0.04f), multiply(saturation(0.88f), warmth(0.18f)))
            "WARM" -> multiply(warmth(0.55f), saturation(1.12f))
            "COOL" -> multiply(warmth(-0.55f), contrastAndBrightness(1.06f, 0.02f))
            "VIVID" -> multiply(saturation(1.42f), contrastAndBrightness(1.14f, 0.03f))
            "NOIR" -> multiply(saturation(0f), contrastAndBrightness(1.32f, -0.05f))
            "FADE" -> floatArrayOf(
                0.86f, 0f, 0f, 0f, 18f,
                0f, 0.86f, 0f, 0f, 18f,
                0f, 0f, 0.88f, 0f, 22f,
                0f, 0f, 0f, 1f, 0f
            )
            "GOLDEN" -> multiply(warmth(0.70f), contrastAndBrightness(1.12f, 0.06f))
            "MOODY" -> multiply(contrastAndBrightness(1.22f, -0.14f), saturation(0.72f))
            "CYBER" -> floatArrayOf(
                0.96f, 0f, 0.16f, 0f, 4f,
                0f, 0.92f, 0.08f, 0f, 0f,
                0.14f, 0f, 1.24f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f
            )
            else -> return identity()
        }
        return blendWithIdentity(raw, intensity)
    }

    /**
     * Composes filter + manual adjust + optional 150-FX preset.
     * Returns null when effectively neutral (zero overhead on preview rendering).
     */
    fun buildCombinedMatrix(
        filterName: String,
        filterIntensity: Float,
        brightness: Float,
        contrastDelta: Float,
        saturationDelta: Float,
        warmthValue: Float,
        autoEnhance: Boolean,
        fxPresetId: String
    ): FloatArray? {
        val hasFilter = filterName != "NONE" && filterIntensity > 0.01f
        val hasAdj = kotlin.math.abs(brightness) > 0.01f ||
            kotlin.math.abs(contrastDelta) > 0.01f ||
            kotlin.math.abs(saturationDelta) > 0.01f ||
            kotlin.math.abs(warmthValue) > 0.01f ||
            autoEnhance
        val hasFx = fxPresetId.isNotBlank() && fxPresetId != "fx_reset"
        if (!hasFilter && !hasAdj && !hasFx) return null

        var m = identity()
        if (hasFilter) {
            m = multiply(filterMatrix(filterName, filterIntensity), m)
        }
        if (hasAdj) {
            val b = brightness + if (autoEnhance) 0.06f else 0f
            val c = 1f + contrastDelta + if (autoEnhance) 0.18f else 0f
            val s = 1f + saturationDelta + if (autoEnhance) 0.14f else 0f
            m = multiply(contrastAndBrightness(c, b), m)
            m = multiply(saturation(s), m)
            if (kotlin.math.abs(warmthValue) > 0.01f) {
                m = multiply(warmth(warmthValue), m)
            }
        }
        if (hasFx) {
            val fx = NexoraLiveFxColorMatrix.buildMatrixForPresetId(fxPresetId)
            m = multiply(fx, m)
        }
        return m
    }
}
