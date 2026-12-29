package com.acf.standalone.v9.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.acf.standalone.v9.engine.NexoraV9KeyframeTrack
import com.acf.standalone.v9.engine.V9EasingType
import kotlin.math.abs
import kotlin.math.roundToInt

data class EvaluatedTransform(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
    val rotationDeg: Float,
    val opacity: Float
)

object NexoraKeyframeEngine {

    /** Single source of truth: delegates all curve math to [NexoraV9KeyframeTrack]. */
    fun toV9Easing(easing: KeyframeEasing): V9EasingType = when (easing) {
        KeyframeEasing.LINEAR -> V9EasingType.LINEAR
        KeyframeEasing.EASE_IN -> V9EasingType.EASE_IN
        KeyframeEasing.EASE_OUT -> V9EasingType.EASE_OUT
        KeyframeEasing.EASE_IN_OUT -> V9EasingType.EASE_IN_OUT
        KeyframeEasing.BEZIER_SMOOTH -> V9EasingType.BEZIER_SMOOTH
        KeyframeEasing.BOUNCE_OUT -> V9EasingType.BOUNCE_OUT
    }

    fun applyEasing(t: Float, easing: KeyframeEasing): Float =
        NexoraV9KeyframeTrack.applyEasing(t.coerceIn(0f, 1f), toV9Easing(easing))

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun evaluateTransform(
        keyframes: List<ClipKeyframe>,
        base: EvaluatedTransform,
        localMs: Long
    ): EvaluatedTransform {
        if (keyframes.isEmpty()) return base
        val sorted = keyframes.sortedBy { it.timeMs }
        if (localMs <= sorted.first().timeMs) {
            val f = sorted.first()
            return EvaluatedTransform(f.scale, f.offsetX, f.offsetY, f.rotationDeg, f.opacity)
        }
        if (localMs >= sorted.last().timeMs) {
            val l = sorted.last()
            return EvaluatedTransform(l.scale, l.offsetX, l.offsetY, l.rotationDeg, l.opacity)
        }
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (localMs in a.timeMs..b.timeMs) {
                val span = (b.timeMs - a.timeMs).coerceAtLeast(1L).toFloat()
                val eT = applyEasing((localMs - a.timeMs) / span, b.easing)
                return EvaluatedTransform(
                    scale = lerp(a.scale, b.scale, eT),
                    offsetX = lerp(a.offsetX, b.offsetX, eT),
                    offsetY = lerp(a.offsetY, b.offsetY, eT),
                    rotationDeg = lerp(a.rotationDeg, b.rotationDeg, eT),
                    opacity = lerp(a.opacity, b.opacity, eT)
                )
            }
        }
        return base
    }

    fun evaluate(clip: EditorClip, localMs: Long): EvaluatedTransform {
        val kfs = clip.keyframes
        if (kfs.isEmpty()) {
            return EvaluatedTransform(
                scale = clip.scale,
                offsetX = clip.offsetX,
                offsetY = clip.offsetY,
                rotationDeg = clip.rotationDeg,
                opacity = clip.opacity
            )
        }
        val sorted = kfs.sortedBy { it.timeMs }
        if (localMs <= sorted.first().timeMs) {
            val f = sorted.first()
            return EvaluatedTransform(f.scale, f.offsetX, f.offsetY, f.rotationDeg, f.opacity)
        }
        if (localMs >= sorted.last().timeMs) {
            val l = sorted.last()
            return EvaluatedTransform(l.scale, l.offsetX, l.offsetY, l.rotationDeg, l.opacity)
        }
        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (localMs in a.timeMs..b.timeMs) {
                val span = (b.timeMs - a.timeMs).coerceAtLeast(1L).toFloat()
                val rawT = (localMs - a.timeMs) / span
                val eT = applyEasing(rawT, b.easing)
                return EvaluatedTransform(
                    scale = lerp(a.scale, b.scale, eT),
                    offsetX = lerp(a.offsetX, b.offsetX, eT),
                    offsetY = lerp(a.offsetY, b.offsetY, eT),
                    rotationDeg = lerp(a.rotationDeg, b.rotationDeg, eT),
                    opacity = lerp(a.opacity, b.opacity, eT)
                )
            }
        }
        return EvaluatedTransform(clip.scale, clip.offsetX, clip.offsetY, clip.rotationDeg, clip.opacity)
    }

    fun upsertKeyframe(
        clip: EditorClip,
        localMs: Long,
        scale: Float,
        offsetX: Float,
        offsetY: Float,
        rotationDeg: Float,
        opacity: Float,
        easing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT
    ): List<ClipKeyframe> {
        val clamped = localMs.coerceIn(0L, clip.timelineDurationMs)
        val existingIdx = clip.keyframes.indexOfFirst { abs(it.timeMs - clamped) < 120L }
        val next = clip.keyframes.toMutableList()
        val kf = ClipKeyframe(clamped, scale, offsetX, offsetY, rotationDeg, opacity, easing)
        if (existingIdx >= 0) next[existingIdx] = kf.copy(easing = next[existingIdx].easing)
        else next.add(kf)
        return next.sortedBy { it.timeMs }
    }
}

val nexoraStudioGradients = listOf(
    listOf(Color(0xFF1E1B4B), Color(0xFF6D28D9)),
    listOf(Color(0xFF0F172A), Color(0xFF0284C7)),
    listOf(Color(0xFF3B0764), Color(0xFFEC4899)),
    listOf(Color(0xFF064E3B), Color(0xFF10B981)),
    listOf(Color(0xFF451A03), Color(0xFFF59E0B))
)

@Composable
fun NexoraCanvasBackgroundLayer(
    bg: CanvasBackgroundState,
    sampleThumb: Bitmap?,
    modifier: Modifier = Modifier
) {
    when (bg.mode) {
        CanvasBgMode.BLACK -> Box(modifier.fillMaxSize().background(Color.Black))
        CanvasBgMode.COLOR -> Box(modifier.fillMaxSize().background(Color(bg.colorArgb)))
        CanvasBgMode.GRADIENT -> {
            val cols = nexoraStudioGradients[bg.gradientIndex.coerceIn(0, nexoraStudioGradients.lastIndex)]
            Box(modifier.fillMaxSize().background(Brush.linearGradient(cols)))
        }
        CanvasBgMode.BLUR -> {
            val softBmp = remember(sampleThumb, bg.blurIntensity) {
                if (sampleThumb != null && !sampleThumb.isRecycled) {
                    val side = (28 - (bg.blurIntensity * 20f).roundToInt()).coerceIn(6, 28)
                    Bitmap.createScaledBitmap(sampleThumb, side, side, true)
                } else null
            }
            Canvas(modifier = modifier.fillMaxSize()) {
                drawRect(Color(0xFF0B0F17))
                if (softBmp != null && !softBmp.isRecycled) {
                    drawImage(
                        image = softBmp.asImageBitmap(),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                        alpha = 0.85f
                    )
                    drawRect(Color.Black.copy(alpha = 0.25f))
                }
            }
        }
    }
}

/**
 * Live non-destructive Color Grading + Filter + Auto Enhance preview overlay.
 */
@Composable
fun NexoraColorAndFilterOverlay(
    clip: EditorClip?,
    modifier: Modifier = Modifier
) {
    if (clip == null) return
    val adj = clip.adjust
    val hasFilter = clip.filter != FilterPreset.NONE
    val hasAdjust = adj.brightness != 0f || adj.contrast != 0f || adj.saturation != 0f ||
        adj.warmth != 0f || adj.vignette > 0f || adj.clarity > 0f || adj.autoEnhance

    if (!hasFilter && !hasAdjust) return

    Canvas(modifier = modifier.fillMaxSize()) {
        // 1. Filter Preset Look
        val fk = clip.filterIntensity.coerceIn(0f, 1f)
        when (clip.filter) {
            FilterPreset.CINEMA -> {
                drawRect(Color(0xFF0F3D5E).copy(alpha = 0.22f * fk), blendMode = BlendMode.Multiply)
                drawRect(Color(0xFFF59E0B).copy(alpha = 0.14f * fk), blendMode = BlendMode.Screen)
            }
            FilterPreset.WARM -> drawRect(Color(0xFFF97316).copy(alpha = 0.24f * fk), blendMode = BlendMode.Screen)
            FilterPreset.COOL -> drawRect(Color(0xFF0284C7).copy(alpha = 0.26f * fk), blendMode = BlendMode.Screen)
            FilterPreset.VIVID -> drawRect(Color(0xFFEC4899).copy(alpha = 0.18f * fk), blendMode = BlendMode.Overlay)
            FilterPreset.NOIR -> drawRect(Color(0xFF111827).copy(alpha = 0.65f * fk), blendMode = BlendMode.Color)
            FilterPreset.FADE -> drawRect(Color(0xFFE2E8F0).copy(alpha = 0.24f * fk), blendMode = BlendMode.Screen)
            FilterPreset.GOLDEN -> drawRect(Color(0xFFFACC15).copy(alpha = 0.25f * fk), blendMode = BlendMode.Softlight)
            FilterPreset.MOODY -> drawRect(Color(0xFF1E1B4B).copy(alpha = 0.35f * fk), blendMode = BlendMode.Multiply)
            FilterPreset.CYBER -> drawRect(
                Brush.linearGradient(listOf(Color(0xFF06B6D4).copy(alpha = 0.26f * fk), Color(0xFFA855F7).copy(alpha = 0.26f * fk))),
                blendMode = BlendMode.Screen
            )
            FilterPreset.NONE -> {}
        }

        // 2. Brightness
        val effBright = (adj.brightness + if (adj.autoEnhance) 0.08f else 0f).coerceIn(-1f, 1f)
        if (effBright > 0.01f) drawRect(Color.White.copy(alpha = (effBright * 0.42f).coerceIn(0f, 0.5f)))
        else if (effBright < -0.01f) drawRect(Color.Black.copy(alpha = (-effBright * 0.55f).coerceIn(0f, 0.65f)))

        // 3. Contrast & Auto Enhance punch
        val effContrast = (adj.contrast + if (adj.autoEnhance) 0.22f else 0f).coerceIn(-1f, 1f)
        if (effContrast > 0.01f) drawRect(Color(0xFF0F172A).copy(alpha = (effContrast * 0.28f).coerceIn(0f, 0.35f)), blendMode = BlendMode.Overlay)
        else if (effContrast < -0.01f) drawRect(Color(0xFF94A3B8).copy(alpha = (-effContrast * 0.30f).coerceIn(0f, 0.35f)), blendMode = BlendMode.Screen)

        // 4. Saturation
        val effSat = (adj.saturation + if (adj.autoEnhance) 0.15f else 0f).coerceIn(-1f, 1f)
        if (effSat < -0.01f) drawRect(Color(0xFF64748B).copy(alpha = (-effSat * 0.72f).coerceIn(0f, 0.8f)), blendMode = BlendMode.Color)
        else if (effSat > 0.01f) drawRect(Color(0xFFF43F5E).copy(alpha = (effSat * 0.14f).coerceIn(0f, 0.2f)), blendMode = BlendMode.Overlay)

        // 5. Warmth
        if (adj.warmth > 0.01f) drawRect(Color(0xFFF59E0B).copy(alpha = adj.warmth * 0.25f), blendMode = BlendMode.Screen)
        else if (adj.warmth < -0.01f) drawRect(Color(0xFF38BDF8).copy(alpha = -adj.warmth * 0.25f), blendMode = BlendMode.Screen)

        // 6. Clarity / Sharpen subtle crispness
        val effClarity = (adj.clarity + if (adj.autoEnhance) 0.2f else 0f).coerceIn(0f, 1f)
        if (effClarity > 0.01f) drawRect(Color.White.copy(alpha = effClarity * 0.12f), blendMode = BlendMode.Softlight)

        // 7. Vignette
        if (adj.vignette > 0.01f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = (adj.vignette * 0.85f).coerceIn(0f, 0.9f))),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = maxOf(size.width, size.height) * 0.72f
                )
            )
        }
    }
}
