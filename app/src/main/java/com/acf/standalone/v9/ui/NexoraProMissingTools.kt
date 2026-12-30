package com.acf.standalone.v9.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class NexoraMaskShape(val label: String) {
    NONE("None"),
    CIRCLE("Circle"),
    RECT("Rect"),
    LINEAR("Linear"),
    MIRROR("Mirror"),
    SPLIT("Split")
}

data class ClipMaskConfig(
    val shape: NexoraMaskShape = NexoraMaskShape.NONE,
    val size: Float = 0.55f,
    val feather: Float = 0.08f,
    val invert: Boolean = false
)

enum class ClipAnimMode(val label: String) {
    NONE("None"),
    FADE("Fade"),
    ZOOM_IN("Zoom In"),
    ZOOM_OUT("Zoom Out"),
    SLIDE_LEFT("Slide L"),
    SLIDE_RIGHT("Slide R"),
    BOUNCE("Bounce"),
    SPIN("Spin")
}

data class ClipAnimConfig(
    val inAnim: ClipAnimMode = ClipAnimMode.NONE,
    val outAnim: ClipAnimMode = ClipAnimMode.NONE,
    val durationMs: Long = 600L
)

enum class SpeedCurvePreset(val label: String, val avgSpeed: Float) {
    NORMAL("Normal", 1.0f),
    MONTAGE("Montage", 1.4f),
    HERO("Hero", 0.6f),
    BULLET("Bullet", 0.45f),
    JUMP_CUT("Jump Cut", 1.8f),
    FLASH_IN("Flash In", 1.25f)
}

enum class AudioEqPreset(val label: String) {
    FLAT("Flat"),
    BASS("Bass+"),
    VOCAL("Vocal"),
    CINEMA("Cinema"),
    LOFI("Lo-Fi"),
    PODCAST("Podcast")
}

data class ClipProExtras(
    val mask: ClipMaskConfig = ClipMaskConfig(),
    val anim: ClipAnimConfig = ClipAnimConfig(),
    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.NORMAL,
    val chromaEnabled: Boolean = false,
    val chromaColor: String = "Green",
    val chromaStrength: Float = 0.35f,
    val cropRatio: String = "Free",
    val reversed: Boolean = false,
    val eqPreset: AudioEqPreset = AudioEqPreset.FLAT,
    val reduceNoise: Boolean = false,
    val enhanceVoice: Boolean = false,
    val audioPan: Float = 0f,     // -1f (L) .. +1f (R)
    val audioPitch: Float = 1f,   // 0.5f .. 2.0f
    // TASK-0011: Exact original 450-catalog preset IDs (zero lossy enum collapsing)
    val proFxId: String = "",
    val proInAnimId: String = "",
    val proOutAnimId: String = "",
    val proComboAnimId: String = "",
    val proOutTransitionId: String = "",
    val proTransitionDurationMs: Long = 500L
)

/**
 * Live preview Mask overlay (renders non-destructive visual mask frame over preview canvas).
 */
@Composable
fun NexoraMaskPreviewOverlay(
    mask: ClipMaskConfig,
    showGuide: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (mask.shape == NexoraMaskShape.NONE) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val s = mask.size.coerceIn(0.15f, 0.98f)
        val path = Path().apply {
            when (mask.shape) {
                NexoraMaskShape.CIRCLE -> {
                    val r = (minOf(w, h) * s) / 2f
                    addOval(Rect(Offset(w / 2f - r, h / 2f - r), Size(r * 2f, r * 2f)))
                }
                NexoraMaskShape.RECT -> {
                    val rw = w * s
                    val rh = h * s
                    addRect(Rect(Offset((w - rw) / 2f, (h - rh) / 2f), Size(rw, rh)))
                }
                NexoraMaskShape.LINEAR -> {
                    addRect(Rect(Offset(0f, 0f), Size(w, h * s)))
                }
                NexoraMaskShape.MIRROR -> {
                    val mh = h * s
                    addRect(Rect(Offset(0f, (h - mh) / 2f), Size(w, mh)))
                }
                NexoraMaskShape.SPLIT -> {
                    addRect(Rect(Offset(0f, 0f), Size(w * s, h)))
                }
                NexoraMaskShape.NONE -> {}
            }
        }
        val op = if (mask.invert) ClipOp.Intersect else ClipOp.Difference
        val featherAlpha = (0.88f - (mask.feather.coerceIn(0f, 1f) * 0.25f)).coerceIn(0.55f, 0.92f)
        clipPath(path, clipOp = op) {
            drawRect(Color.Black.copy(alpha = featherAlpha))
        }
        if (showGuide) {
            val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            drawPath(
                path = path,
                color = Color(0xFFFACC15),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f, pathEffect = dash)
            )
            // Visual feather softness halo when feather > 0
            if (mask.feather > 0.02f) {
                drawPath(
                    path = path,
                    color = Color(0xFFFACC15).copy(alpha = 0.28f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f + mask.feather * 26f)
                )
            }
        }
    }
}

/**
 * Unified Pro Missing Tools Sheet: Mask, Chroma, Anim, Speed Curve, Audio EQ/Voice, Crop.
 */
@Composable
fun NexoraProToolsPanel(
    activeToolTab: String,
    extras: ClipProExtras,
    onUpdate: (ClipProExtras) -> Unit,
    onApplySpeedCurve: (SpeedCurvePreset) -> Unit,
    onClose: () -> Unit
) {
    val cyan = Color(0xFF22D3EE)
    val purple = Color(0xFF8B5CF6)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141824))
            .border(0.5.dp, Color(0xFF273043))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(activeToolTab, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClose))
        }

        when (activeToolTab) {
            "Mask" -> {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NexoraMaskShape.values().forEach { shape ->
                        val sel = extras.mask.shape == shape
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (sel) cyan else Color(0xFF1E2433))
                                .clickable { onUpdate(extras.copy(mask = extras.mask.copy(shape = shape))) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text(shape.label, color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                if (extras.mask.shape != NexoraMaskShape.NONE) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Size ${(extras.mask.size * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(68.dp))
                        Slider(value = extras.mask.size, onValueChange = { onUpdate(extras.copy(mask = extras.mask.copy(size = it))) }, valueRange = 0.15f..0.98f, modifier = Modifier.weight(1f))
                        Text(
                            if (extras.mask.invert) "Invert ON" else "Invert",
                            color = if (extras.mask.invert) cyan else Color(0xFF94A3B8),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onUpdate(extras.copy(mask = extras.mask.copy(invert = !extras.mask.invert))) }.padding(start = 6.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Feather ${(extras.mask.feather * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(74.dp))
                        Slider(value = extras.mask.feather, onValueChange = { onUpdate(extras.copy(mask = extras.mask.copy(feather = it))) }, valueRange = 0f..1f, modifier = Modifier.weight(1f))
                    }
                }
            }

            "Chroma" -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Green", "Blue", "Black").forEach { col ->
                            val sel = extras.chromaColor == col
                            Box(
                                modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) purple else Color(0xFF1E2433))
                                    .clickable { onUpdate(extras.copy(chromaColor = col, chromaEnabled = true)) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) { Text(col, color = Color.White, fontSize = 11.sp) }
                        }
                    }
                    Switch(checked = extras.chromaEnabled, onCheckedChange = { onUpdate(extras.copy(chromaEnabled = it)) })
                }
                if (extras.chromaEnabled) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Strength ${(extras.chromaStrength * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(82.dp))
                        Slider(value = extras.chromaStrength, onValueChange = { onUpdate(extras.copy(chromaStrength = it)) }, valueRange = 0.05f..1f, modifier = Modifier.weight(1f))
                    }
                    Text(
                        "Preview approx — full GL chroma key renders on export.",
                        color = Color(0xFF94A3B8),
                        fontSize = 9.sp
                    )
                }
            }

            "Anim" -> {
                Text("In Animation", color = Color(0xFF94A3B8), fontSize = 10.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClipAnimMode.values().forEach { m ->
                        val sel = extras.anim.inAnim == m
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (sel) purple else Color(0xFF1E2433))
                                .clickable { onUpdate(extras.copy(anim = extras.anim.copy(inAnim = m))) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text(m.label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Text("Out Animation", color = Color(0xFF94A3B8), fontSize = 10.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClipAnimMode.values().forEach { m ->
                        val sel = extras.anim.outAnim == m
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (sel) cyan else Color(0xFF1E2433))
                                .clickable { onUpdate(extras.copy(anim = extras.anim.copy(outAnim = m))) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text(m.label, color = if (sel) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }

            "Speed Curve" -> {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SpeedCurvePreset.values().forEach { p ->
                        val sel = extras.speedCurve == p
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (sel) cyan else Color(0xFF1E2433))
                                .clickable {
                                    onUpdate(extras.copy(speedCurve = p))
                                    onApplySpeedCurve(p)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text("${p.label} (${p.avgSpeed}x)", color = if (sel) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                val pts = speedCurveControlPoints(extras.speedCurve)
                Box(
                    modifier = Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0E131D)).padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val midY = size.height * 0.72f
                        drawLine(Color(0xFF334155), Offset(0f, midY), Offset(size.width, midY), strokeWidth = 1.5f)
                        val path = Path()
                        pts.forEachIndexed { idx, (tx, sp) ->
                            val x = tx * size.width
                            val normY = 1f - ((sp - 0.25f) / 3.25f).coerceIn(0f, 1f)
                            val y = normY * size.height
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            drawCircle(cyan, radius = 4f, center = Offset(x, y))
                        }
                        drawPath(path, color = cyan, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f))
                    }
                }
            }

            "EQ & Voice" -> {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AudioEqPreset.values().forEach { eq ->
                        val sel = extras.eqPreset == eq
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (sel) purple else Color(0xFF1E2433))
                                .clickable { onUpdate(extras.copy(eqPreset = eq)) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text(eq.label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Reduce Noise", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                    Switch(checked = extras.reduceNoise, onCheckedChange = { onUpdate(extras.copy(reduceNoise = it)) })
                    Text("Enhance Voice", color = Color(0xFFCBD5E1), fontSize = 11.sp)
                    Switch(checked = extras.enhanceVoice, onCheckedChange = { onUpdate(extras.copy(enhanceVoice = it)) })
                }
                Text("Voice Changer", color = Color(0xFF94A3B8), fontSize = 10.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Normal" to 1.0f,
                        "Deep" to 0.72f,
                        "Robot" to 0.90f,
                        "Baby" to 1.28f,
                        "Chipmunk" to 1.45f,
                        "Helium" to 1.70f
                    ).forEach { (label, pitch) ->
                        val sel = kotlin.math.abs(extras.audioPitch - pitch) < 0.04f
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (sel) cyan else Color(0xFF1E2433))
                                .clickable { onUpdate(extras.copy(audioPitch = pitch)) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text(label, color = if (sel) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Pitch ${String.format(java.util.Locale.US, "%.1f", extras.audioPitch)}x", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(66.dp))
                    Slider(value = extras.audioPitch, onValueChange = { onUpdate(extras.copy(audioPitch = it)) }, valueRange = 0.5f..2.0f, modifier = Modifier.weight(1f))
                }
            }

            "Crop" -> {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Free", "9:16", "16:9", "1:1", "4:5", "3:4").forEach { cr ->
                        val sel = extras.cropRatio == cr
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp))
                                .background(if (sel) cyan else Color(0xFF1E2433))
                                .clickable { onUpdate(extras.copy(cropRatio = cr)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text(cr, color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
    }
}


/**
 * Live preview Chroma Key indicator overlay matching Green / Blue / Black screen selection.
 */
@Composable
fun NexoraChromaPreviewOverlay(
    enabled: Boolean,
    chromaColor: String,
    strength: Float,
    modifier: Modifier = Modifier
) {
    if (!enabled) return
    val k = strength.coerceIn(0.05f, 1f)
    val tint = when (chromaColor) {
        "Blue" -> Color(0xFF1D4ED8)
        "Black" -> Color(0xFF0B0F17)
        else -> Color(0xFF16A34A)
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = tint.copy(alpha = (0.14f + 0.24f * k).coerceIn(0.12f, 0.40f)))
    }
}


fun speedCurveControlPoints(preset: SpeedCurvePreset): List<Pair<Float, Float>> = when (preset) {
    SpeedCurvePreset.NORMAL -> listOf(0f to 1f, 0.5f to 1f, 1f to 1f)
    SpeedCurvePreset.MONTAGE -> listOf(0f to 1f, 0.25f to 2.6f, 0.55f to 0.55f, 1f to 1.2f)
    SpeedCurvePreset.HERO -> listOf(0f to 1.3f, 0.35f to 0.4f, 0.65f to 0.4f, 1f to 1.5f)
    SpeedCurvePreset.BULLET -> listOf(0f to 3.2f, 0.4f to 0.35f, 0.7f to 0.35f, 1f to 2.8f)
    SpeedCurvePreset.JUMP_CUT -> listOf(0f to 1f, 0.3f to 3.0f, 0.5f to 0.75f, 0.8f to 3.0f, 1f to 1f)
    SpeedCurvePreset.FLASH_IN -> listOf(0f to 3.4f, 0.35f to 1f, 1f to 1f)
}

fun evaluateSpeedCurveAt(preset: SpeedCurvePreset, normalizedTime: Float): Float {
    if (preset == SpeedCurvePreset.NORMAL) return 1f
    val pts = speedCurveControlPoints(preset)
    val t = normalizedTime.coerceIn(0f, 1f)
    for (i in 0 until pts.lastIndex) {
        val (t0, v0) = pts[i]
        val (t1, v1) = pts[i + 1]
        if (t in t0..t1) {
            val local = ((t - t0) / (t1 - t0).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
            val smooth = local * local * (3f - 2f * local)
            return (v0 + (v1 - v0) * smooth).coerceIn(0.25f, 4f)
        }
    }
    return preset.avgSpeed.coerceIn(0.25f, 4f)
}


/**
 * Live preview transition effect rendered near the end of a clip before a cut.
 */
@Composable
fun NexoraTransitionPreviewOverlay(
    transition: ClipTransition,
    localClipMs: Long,
    clipDurationMs: Long,
    modifier: Modifier = Modifier
) {
    if (transition.type == TransitionType.NONE || clipDurationMs < 400L) return
    val d = transition.durationMs.coerceIn(180L, (clipDurationMs / 2L).coerceAtLeast(180L))
    val startMs = (clipDurationMs - d).coerceAtLeast(0L)
    if (localClipMs < startMs || localClipMs > clipDurationMs) return
    val t = ((localClipMs - startMs).toFloat() / d.toFloat()).coerceIn(0f, 1f)
    Canvas(modifier = modifier.fillMaxSize()) {
        when (transition.type) {
            TransitionType.BLACK_FADE -> drawRect(Color.Black.copy(alpha = (t * 0.92f).coerceIn(0f, 0.92f)))
            TransitionType.WHITE_FLASH -> drawRect(Color.White.copy(alpha = (t * 0.90f).coerceIn(0f, 0.90f)))
            TransitionType.GLITCH -> {
                val band = size.height / 6f
                drawRect(Color(0xFF00F0FF).copy(alpha = 0.25f * t), topLeft = Offset(0f, band * (t * 4f)), size = androidx.compose.ui.geometry.Size(size.width, band * 0.45f))
                drawRect(Color(0xFFFF006E).copy(alpha = 0.25f * t), topLeft = Offset(0f, band * (1f + t * 3f)), size = androidx.compose.ui.geometry.Size(size.width, band * 0.35f))
            }
            else -> drawRect(Color.Black.copy(alpha = 0.22f * t))
        }
    }
}
