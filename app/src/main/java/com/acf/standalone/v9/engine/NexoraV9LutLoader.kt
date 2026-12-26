package com.acf.standalone.v9.engine

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.math.abs
import kotlin.math.floor

data class V9ParsedLut(
    val title: String,
    val size: Int,
    val is3D: Boolean,
    val domainMin: FloatArray,
    val domainMax: FloatArray,
    val table: FloatArray,
    val brightnessOffset: Float,
    val contrastScale: Float,
    val saturationScale: Float,
    val warmthOffset: Float
)

object NexoraV9LutLoader {

    private const val MAX_CUBE_FILE_BYTES = 8L * 1024L * 1024L // 8 MB safety cap
    private const val MAX_CUBE_LINES = 300_000

    fun parseCubeLut(context: Context, uri: Uri): Result<V9ParsedLut> = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            val buf = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val n = stream.read(chunk)
                if (n <= 0) break
                total += n
                require(total <= MAX_CUBE_FILE_BYTES) { "LUT file exceeds 8 MB safety limit" }
                buf.write(chunk, 0, n)
            }
            buf.toString(Charsets.UTF_8.name())
        } ?: error("Cannot open .cube LUT stream")
        parseCubeText(text).getOrThrow()
    }

    /**
     * Reads, validates (<= 8 MB), and caches a .cube LUT inside app-private storage
     * using a SHA-256 filename so projects can reliably reload and export the exact 3D LUT.
     */
    fun cacheCubeToAppStorage(context: Context, uri: Uri): Result<Pair<String, V9ParsedLut>> = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.use { stream ->
            val buf = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val n = stream.read(chunk)
                if (n <= 0) break
                total += n
                require(total <= MAX_CUBE_FILE_BYTES) { "LUT file exceeds 8 MB safety limit" }
                buf.write(chunk, 0, n)
            }
            buf.toString(Charsets.UTF_8.name())
        } ?: error("Cannot open .cube LUT stream")

        val parsed = parseCubeText(text).getOrThrow()
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
        val hex = digest.take(12).joinToString("") { "%02x".format(it) }
        val dir = java.io.File(context.filesDir, "nexora_luts").apply { mkdirs() }
        val dest = java.io.File(dir, "lut_$hex.cube")
        if (!dest.exists()) {
            check(NexoraAtomicFile.writeUtf8Atomic(dest, text)) { "Failed to cache .cube LUT file" }
        }
        dest.absolutePath to parsed
    }

    fun parseCubeText(rawText: String): Result<V9ParsedLut> = runCatching {
        require(rawText.length <= MAX_CUBE_FILE_BYTES) { "LUT text exceeds 8 MB safety limit" }
        var title = "Custom LUT"
        var size3d = 0
        var size1d = 0
        var domainMin = floatArrayOf(0f, 0f, 0f)
        var domainMax = floatArrayOf(1f, 1f, 1f)
        val entries = ArrayList<Float>()

        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var lineCount = 0

        rawText.lineSequence().forEach { raw ->
            lineCount++
            require(lineCount <= MAX_CUBE_LINES) { "LUT exceeds maximum line limit ($MAX_CUBE_LINES)" }
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            when {
                line.startsWith("TITLE") -> title = line.removePrefix("TITLE").trim().trim('"')
                line.startsWith("LUT_3D_SIZE") -> size3d = line.removePrefix("LUT_3D_SIZE").trim().toIntOrNull() ?: 0
                line.startsWith("LUT_1D_SIZE") -> size1d = line.removePrefix("LUT_1D_SIZE").trim().toIntOrNull() ?: 0
                line.startsWith("DOMAIN_MIN") -> {
                    val p = line.removePrefix("DOMAIN_MIN").trim().split(Regex("\\s+"))
                    if (p.size == 3) domainMin = floatArrayOf(p[0].toFloatOrNull() ?: 0f, p[1].toFloatOrNull() ?: 0f, p[2].toFloatOrNull() ?: 0f)
                }
                line.startsWith("DOMAIN_MAX") -> {
                    val p = line.removePrefix("DOMAIN_MAX").trim().split(Regex("\\s+"))
                    if (p.size == 3) domainMax = floatArrayOf(p[0].toFloatOrNull() ?: 1f, p[1].toFloatOrNull() ?: 1f, p[2].toFloatOrNull() ?: 1f)
                }
                else -> {
                    val p = line.split(Regex("\\s+"))
                    if (p.size == 3) {
                        val r = p[0].toFloatOrNull()
                        val g = p[1].toFloatOrNull()
                        val b = p[2].toFloatOrNull()
                        if (r != null && g != null && b != null) {
                            entries.add(r); entries.add(g); entries.add(b)
                            sumR += r; sumG += g; sumB += b
                        }
                    }
                }
            }
        }

        val count = entries.size / 3
        require(count > 0) { "No valid RGB entries in .cube file" }

        val is3D = size3d > 0
        val size = if (is3D) size3d else size1d
        require(size in 2..65) { "Unsupported LUT size: $size" }
        val expected = if (is3D) size * size * size else size
        require(count == expected) { "LUT entry mismatch: expected $expected, found $count" }

        val avgR = (sumR / count).toFloat()
        val avgG = (sumG / count).toFloat()
        val avgB = (sumB / count).toFloat()
        val avgLuma = (avgR + avgG + avgB) / 3f

        V9ParsedLut(
            title = title.ifBlank { "Custom LUT" },
            size = size,
            is3D = is3D,
            domainMin = domainMin,
            domainMax = domainMax,
            table = entries.toFloatArray(),
            brightnessOffset = ((avgLuma - 0.5f) * 0.5f).coerceIn(-0.3f, 0.3f),
            contrastScale = (1.0f + (avgLuma - 0.5f) * 0.25f).coerceIn(0.75f, 1.35f),
            saturationScale = (1.0f + (abs(avgR - avgG) + abs(avgG - avgB)) * 0.8f).coerceIn(0.6f, 1.8f),
            warmthOffset = ((avgR - avgB) * 0.9f).coerceIn(-0.5f, 0.5f)
        )
    }

    /**
     * Real 3D trilinear LUT lookup for a single RGB pixel (0..1) with intensity blend.
     */
    fun evaluateRgb(lut: V9ParsedLut, r: Float, g: Float, b: Float, intensity: Float = 1f): FloatArray {
        val alpha = intensity.coerceIn(0f, 1f)
        val nr = ((r - lut.domainMin[0]) / (lut.domainMax[0] - lut.domainMin[0]).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
        val ng = ((g - lut.domainMin[1]) / (lut.domainMax[1] - lut.domainMin[1]).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
        val nb = ((b - lut.domainMin[2]) / (lut.domainMax[2] - lut.domainMin[2]).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)

        val n = lut.size
        if (!lut.is3D) {
            val idxR = (nr * (n - 1)).toInt().coerceIn(0, n - 1) * 3
            val idxG = (ng * (n - 1)).toInt().coerceIn(0, n - 1) * 3 + 1
            val idxB = (nb * (n - 1)).toInt().coerceIn(0, n - 1) * 3 + 2
            return floatArrayOf(
                r + (lut.table[idxR] - r) * alpha,
                g + (lut.table[idxG] - g) * alpha,
                b + (lut.table[idxB] - b) * alpha
            )
        }

        val fx = nr * (n - 1); val fy = ng * (n - 1); val fz = nb * (n - 1)
        val x0 = floor(fx).toInt().coerceIn(0, n - 1); val x1 = (x0 + 1).coerceAtMost(n - 1)
        val y0 = floor(fy).toInt().coerceIn(0, n - 1); val y1 = (y0 + 1).coerceAtMost(n - 1)
        val z0 = floor(fz).toInt().coerceIn(0, n - 1); val z1 = (z0 + 1).coerceAtMost(n - 1)
        val dx = fx - x0; val dy = fy - y0; val dz = fz - z0

        fun sample(x: Int, y: Int, z: Int, ch: Int): Float {
            val idx = ((z * n + y) * n + x) * 3 + ch
            return lut.table[idx]
        }

        val out = FloatArray(3)
        val src = floatArrayOf(r, g, b)
        for (ch in 0..2) {
            val c00 = sample(x0, y0, z0, ch) * (1 - dx) + sample(x1, y0, z0, ch) * dx
            val c10 = sample(x0, y1, z0, ch) * (1 - dx) + sample(x1, y1, z0, ch) * dx
            val c01 = sample(x0, y0, z1, ch) * (1 - dx) + sample(x1, y0, z1, ch) * dx
            val c11 = sample(x0, y1, z1, ch) * (1 - dx) + sample(x1, y1, z1, ch) * dx
            val c0 = c00 * (1 - dy) + c10 * dy
            val c1 = c01 * (1 - dy) + c11 * dy
            val mapped = (c0 * (1 - dz) + c1 * dz).coerceIn(0f, 1f)
            out[ch] = src[ch] + (mapped - src[ch]) * alpha
        }
        return out
    }
}
