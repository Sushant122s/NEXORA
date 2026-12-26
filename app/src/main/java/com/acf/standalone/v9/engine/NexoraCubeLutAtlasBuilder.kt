package com.acf.standalone.v9.engine

/**
 * Pure-JVM 2D strip atlas packer converting any parsed .cube 3D (or 1D) LUT
 * into an (N*N) x N RGBA byte array ready for GLES 2.0 texture upload.
 *
 * Layout:
 *   x = z * N + rIndex   (width  = N * N)
 *   y = gIndex           (height = N)
 */
data class LutAtlasData(
    val size: Int,
    val width: Int,
    val height: Int,
    val rgbaBytes: ByteArray
)

object NexoraCubeLutAtlasBuilder {

    const val MAX_ATLAS_LUT_SIZE = 33

    fun buildAtlas(lut: V9ParsedLut): LutAtlasData {
        val rawN = lut.size.coerceAtLeast(2)
        val n = if (lut.is3D) rawN.coerceAtMost(MAX_ATLAS_LUT_SIZE) else rawN.coerceAtMost(MAX_ATLAS_LUT_SIZE)
        val width = n * n
        val height = n
        val rgba = ByteArray(width * height * 4)

        val directExact3D = lut.is3D && lut.size == n
        for (z in 0 until n) {
            val bf = z.toFloat() / (n - 1).toFloat()
            for (y in 0 until n) {
                val gf = y.toFloat() / (n - 1).toFloat()
                for (x in 0 until n) {
                    val rgb: FloatArray = if (directExact3D) {
                        val idx = ((z * n + y) * n + x) * 3
                        floatArrayOf(lut.table[idx], lut.table[idx + 1], lut.table[idx + 2])
                    } else {
                        val rf = x.toFloat() / (n - 1).toFloat()
                        NexoraV9LutLoader.evaluateRgb(lut, rf, gf, bf, intensity = 1f)
                    }
                    val px = (y * width + (z * n + x)) * 4
                    rgba[px] = floatToU8Byte(rgb[0])
                    rgba[px + 1] = floatToU8Byte(rgb[1])
                    rgba[px + 2] = floatToU8Byte(rgb[2])
                    rgba[px + 3] = 0xFF.toByte()
                }
            }
        }
        return LutAtlasData(size = n, width = width, height = height, rgbaBytes = rgba)
    }

    internal fun floatToU8Byte(v: Float): Byte =
        (v.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()
}
