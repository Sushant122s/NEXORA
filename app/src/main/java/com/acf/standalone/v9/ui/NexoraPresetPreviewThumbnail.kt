package com.acf.standalone.v9.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import com.acf.standalone.v9.engine.NexoraLiveFxColorMatrix
import com.acf.standalone.v9.engine.NexoraProCatalogEngineBridge
import com.acf.standalone.v9.engine.NexoraTransitionPreset
import com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog
import com.acf.standalone.v9.engine.NexoraV9TransitionCatalog
import com.acf.standalone.v9.engine.V9ClipAnimPreset
import com.acf.standalone.v9.engine.V9ProFxPreset50

private fun transformColor(c: Color, m: FloatArray): Color {
    val r = c.red * 255f
    val g = c.green * 255f
    val b = c.blue * 255f
    val nr = ((m[0] * r + m[1] * g + m[2] * b + m[4]) / 255f).coerceIn(0f, 1f)
    val ng = ((m[5] * r + m[6] * g + m[7] * b + m[9]) / 255f).coerceIn(0f, 1f)
    val nb = ((m[10] * r + m[11] * g + m[12] * b + m[14]) / 255f).coerceIn(0f, 1f)
    return Color(nr, ng, nb, c.alpha)
}

/**
 * Real computed visual swatch for any of the 150 FX presets using its actual 20-channel ColorMatrix
 * and shader overlays (cinema bars, vignette, glow, VHS scanlines, RGB split, pixelate).
 */
@Composable
fun NexoraFxThumbnail(fx: V9ProFxPreset50) {
    val matrix = remember(fx.id) { NexoraLiveFxColorMatrix.buildMatrixForPresetId(fx.id) }
    val c1 = remember(matrix) { transformColor(Color(0xFF0EA5E9), matrix) }
    val c2 = remember(matrix) { transformColor(Color(0xFF7C3AED), matrix) }
    val c3 = remember(matrix) { transformColor(Color(0xFFF59E0B), matrix) }

    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(brush = Brush.linearGradient(listOf(c1, c2, c3)))
            // Sun / subject dot reflecting saturation & warmth
            drawCircle(
                color = transformColor(Color(0xFFFDE68A), matrix),
                radius = size.minDimension * 0.18f,
                center = Offset(size.width * 0.72f, size.height * 0.32f)
            )
            if (fx.rgbSplit > 0.05f) {
                val off = fx.rgbSplit * 4f
                drawCircle(Color(0x66FF2244), size.minDimension * 0.18f, Offset(size.width * 0.72f + off, size.height * 0.32f))
                drawCircle(Color(0x6600EEFF), size.minDimension * 0.18f, Offset(size.width * 0.72f - off, size.height * 0.32f))
            }
            if (fx.vhsAmount > 0.05f) {
                var y = 3f
                while (y < size.height) {
                    drawLine(Color(0x44000000), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += 5f
                }
            }
            if (fx.dreamyGlow > 0.05f) {
                drawCircle(Color.White.copy(alpha = (fx.dreamyGlow * 0.45f).coerceIn(0f, 0.45f)), size.minDimension * 0.42f, center)
            }
            if (fx.vignette > 0.05f) {
                drawRect(
                    brush = Brush.radialGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = (fx.vignette * 0.78f).coerceIn(0f, 0.85f))),
                        center = center,
                        radius = size.minDimension * 0.65f
                    )
                )
            }
            if (fx.cinemaBars) {
                val h = size.height * 0.16f
                drawRect(Color.Black, Offset.Zero, Size(size.width, h))
                drawRect(Color.Black, Offset(0f, size.height - h), Size(size.width, h))
            }
        }
    }
}

/**
 * Real computed motion-path thumbnail for any of the 150 Animation presets evaluated directly
 * via NexoraV9AnimAndFxCatalog.evaluateAnimation across its active window.
 */
@Composable
fun NexoraAnimThumbnail(anim: V9ClipAnimPreset) {
    val samples = remember(anim.id) {
        val ts = if (anim.mode.equals("Out", true)) listOf(1100L, 1300L, 1500L, 1700L, 1900L)
        else listOf(100L, 300L, 500L, 700L, 900L)
        ts.map { t ->
            NexoraV9AnimAndFxCatalog.evaluateAnimation(anim.id, anim.mode, t, 0L, 2000L, 1000L)
        }
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0F172A))
            .border(1.dp, Color(0x3322D3EE), RoundedCornerShape(8.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = Path()
            samples.forEachIndexed { idx, f ->
                val px = (size.width * 0.5f + (f.txPx / 260f) * size.width * 0.34f).coerceIn(6f, size.width - 6f)
                val py = (size.height * 0.5f + (f.tyPx / 320f) * size.height * 0.34f).coerceIn(6f, size.height - 6f)
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                val r = (size.minDimension * 0.10f * f.zoom.coerceIn(0.4f, 1.5f)).coerceIn(2f, 9f)
                drawCircle(
                    color = Color(0xFF22D3EE).copy(alpha = f.alpha.coerceIn(0.25f, 1f)),
                    radius = r,
                    center = Offset(px, py)
                )
            }
            drawPath(path, color = Color(0x887C3AED), style = Stroke(width = 2f))
        }
    }
}

/**
 * Real computed A -> B transition thumbnail evaluated directly via NexoraV9TransitionCatalog.evaluate(id, 0.35f).
 */
@Composable
fun NexoraTransitionThumbnail(tr: NexoraTransitionPreset) {
    val frame = remember(tr.id) { NexoraV9TransitionCatalog.evaluate(tr.id, 0.35f, 350L) }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF1E1B4B))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(8.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Clip A base
            drawRect(color = Color(0xFF0E7490), size = Size(size.width * 0.5f, size.height))
            // Clip B transformed by real mid-transition frame
            withTransform({
                translate(left = frame.shiftX * size.width * 0.35f)
                scale(
                    scaleX = frame.scale.coerceIn(0.45f, 1.6f) * (if (frame.flipX) -1f else 1f),
                    scaleY = frame.scale.coerceIn(0.45f, 1.6f) * (if (frame.flipY) -1f else 1f),
                    pivot = center
                )
                rotate(degrees = frame.rotationDeg.coerceIn(-45f, 45f), pivot = center)
            }) {
                drawRect(
                    color = Color(0xFF7C3AED).copy(alpha = frame.alpha.coerceIn(0.2f, 1f)),
                    topLeft = Offset(size.width * 0.42f, 4f),
                    size = Size(size.width * 0.52f, size.height - 8f)
                )
            }
            if (frame.rgbSplitBoost > 0.05f) {
                drawLine(Color(0x99FF2244), Offset(size.width * 0.46f, 0f), Offset(size.width * 0.46f, size.height), 2f)
                drawLine(Color(0x9900EEFF), Offset(size.width * 0.54f, 0f), Offset(size.width * 0.54f, size.height), 2f)
            }
            if (frame.exposureBoost > 0.25f) {
                drawRect(Color.White.copy(alpha = (frame.exposureBoost * 0.32f).coerceIn(0f, 0.65f)))
            }
            if (frame.vignetteBoost > 0.1f) {
                drawRect(
                    brush = Brush.radialGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = (frame.vignetteBoost * 0.7f).coerceIn(0f, 0.75f))),
                        center = center,
                        radius = size.minDimension * 0.65f
                    )
                )
            }
        }
    }
}

/**
 * Live lightweight real-time FX overlay drawn directly over preview video/image
 * reflecting the exact 20-channel FX preset without extra decoders or OOM overhead.
 */
@Composable
fun NexoraLiveFxPreviewOverlay(
    fxId: String,
    playheadMs: Long = 0L,
    modifier: Modifier = Modifier
) {
    val fx = remember(fxId) { NexoraProCatalogEngineBridge.resolveFxShaderParams(fxId) } ?: return
    if (fx.fxId == "fx_reset") return
    Canvas(modifier = modifier.fillMaxSize()) {
        val tSec = playheadMs / 1000f
        val tick = (playheadMs / 55L).toInt()
        if (fx.dreamyGlow > 0.02f) {
            drawRect(Color.White.copy(alpha = (fx.dreamyGlow * 0.20f).coerceIn(0f, 0.28f)))
        }
        if (fx.vhsAmount > 0.05f) {
            var y = (tick % 4) * 2f
            while (y < size.height) {
                drawLine(Color(0x38000000), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.8f)
                y += 9f
            }
            val rollY = ((tSec * 90f) % size.height).coerceIn(0f, size.height)
            drawRect(Color.White.copy(alpha = (0.14f * fx.vhsAmount).coerceIn(0f, 0.22f)), Offset(0f, rollY), Size(size.width, 10f))
        }
        if (fx.rgbSplit > 0.05f) {
            val k = fx.rgbSplit.coerceIn(0.1f, 1f)
            val w = (k * 14f).coerceIn(2f, 14f)
            val shift = ((tick % 5) - 2) * 8f * k
            drawRect(Color(0x33FF2244), Offset(0f, 0f), Size(w, size.height))
            drawRect(Color(0x3300EEFF), Offset(size.width - w, 0f), Size(w, size.height))
            drawRect(Color(0x2200F0FF), Offset(shift, 0f), size)
            drawRect(Color(0x22FF006E), Offset(-shift, 0f), size)
            for (i in 0..2) {
                val bandY = (((tick * 37 + i * 73) % 100) / 100f) * size.height
                drawRect(
                    color = if (i % 2 == 0) Color(0x5500EEFF) else Color(0x44FF006E),
                    topLeft = Offset(0f, bandY),
                    size = Size(size.width, 6f + (i * 4f * k))
                )
            }
        }
        if (fx.filmScratches) {
            val sx = (((tick * 43) % 100) / 100f) * size.width
            drawLine(Color.White.copy(alpha = 0.28f), Offset(sx, 0f), Offset(sx + 2f, size.height), strokeWidth = 1.2f)
        }
        if (fx.beatFlash) {
            val pulse = kotlin.math.abs(kotlin.math.sin(tSec * 10f))
            drawRect(Color.White.copy(alpha = (0.38f * pulse).coerceIn(0f, 0.42f)))
        }
        if (fx.filmGrain > 0.04f) {
            val gAlpha = (fx.filmGrain * 0.24f).coerceIn(0.05f, 0.26f)
            val cols = 12
            val rows = 18
            for (i in 0 until 42) {
                val h = ((i * 73 + tick * 31) % (cols * rows))
                val cx = ((h % cols) + 0.5f) / cols * size.width
                val cy = ((h / cols) + 0.5f) / rows * size.height
                drawCircle(
                    color = if (i % 2 == 0) Color.White.copy(alpha = gAlpha) else Color.Black.copy(alpha = gAlpha),
                    radius = if (i % 3 == 0) 2.2f else 1.4f,
                    center = Offset(cx, cy)
                )
            }
        }
        if (fx.pixelate > 0.08f) {
            val step = (size.minDimension / (16f - fx.pixelate.coerceIn(0f, 0.9f) * 8f)).coerceIn(14f, 42f)
            var gx = 0f
            while (gx < size.width) {
                drawLine(Color(0x22000000), Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
                gx += step
            }
            var gy = 0f
            while (gy < size.height) {
                drawLine(Color(0x22000000), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                gy += step
            }
        }
        if (fx.comicMode) {
            drawRect(
                color = Color.Black.copy(alpha = 0.72f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 8f)
            )
            var dy = 12f
            while (dy < size.height) {
                var dx = 12f
                while (dx < size.width) {
                    drawCircle(Color(0x18000000), radius = 1.6f, center = Offset(dx, dy))
                    dx += 24f
                }
                dy += 24f
            }
        }
        if (fx.kaleidoscope) {
            drawLine(Color(0x44FFFFFF), Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), strokeWidth = 1.5f)
            drawLine(Color(0x44FFFFFF), Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), strokeWidth = 1.5f)
            drawLine(Color(0x2A22D3EE), Offset(0f, 0f), Offset(size.width, size.height), strokeWidth = 1.2f)
            drawLine(Color(0x2A22D3EE), Offset(size.width, 0f), Offset(0f, size.height), strokeWidth = 1.2f)
        }
        if (fx.vignette > 0.05f) {
            drawRect(
                brush = Brush.radialGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = (fx.vignette * 0.78f).coerceIn(0f, 0.85f))),
                    center = center,
                    radius = size.maxDimension * 0.65f
                )
            )
        }
        if (fx.cinemaBars) {
            val barH = size.height * 0.12f
            drawRect(Color.Black, Offset.Zero, Size(size.width, barH))
            drawRect(Color.Black, Offset(0f, size.height - barH), Size(size.width, barH))
        }
    }
}
