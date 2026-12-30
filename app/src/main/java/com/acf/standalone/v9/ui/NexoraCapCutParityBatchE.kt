package com.acf.standalone.v9.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import com.acf.standalone.v9.engine.NexoraAnimCategory
import com.acf.standalone.v9.engine.NexoraAnimationEngine
import kotlin.math.sin

// --- 1. Pure-Kotlin Video Parity Math (Testable on JVM) ---
enum class ComboAnimPreset(val label: String) {
    NONE("None"),
    SPIN_LOOP("Spin Loop"),
    ZOOM_PULSE("Zoom Pulse"),
    SWING("Swing"),
    PENDULUM("Pendulum"),
    BOUNCE_LOOP("Bounce")
}

enum class StabilizeLevel(val label: String, val cropPct: Int) {
    NONE("None", 0),
    MINIMAL("Minimal cropping", 4),
    RECOMMENDED("Recommended", 8),
    MOST_STABLE("Most stable", 14)
}

data class LiveAnimDelta(
    val rotationDeg: Float = 0f,
    val scaleMul: Float = 1f,
    val offsetXPx: Float = 0f,
    val alphaMul: Float = 1f
)

data class SnapGuideState(
    val snapCenterX: Boolean,
    val snapCenterY: Boolean
)

object NexoraVideoParityMath {

    /**
     * Live Estimated File Size (MB) matching resolution, fps, optical flow & bitrate (Mbps).
     */
    fun estimateExportSizeMb(
        durationMs: Long,
        bitrateMbps: Int,
        fps: Int,
        opticalFlow: Boolean
    ): Int {
        val durSec = (durationMs / 1000.0).coerceAtLeast(1.0)
        val fpsFactor = when {
            fps >= 60 -> 1.18
            fps >= 50 -> 1.10
            fps <= 24 -> 0.90
            else -> 1.0
        }
        val optFactor = if (opticalFlow) 1.08 else 1.0
        // Mbps / 8 = MB/sec + ~0.04 MB/sec audio overhead (UI slider clamped to encoder 4–40 Mbps range)
        val videoMb = ((bitrateMbps.coerceIn(4, 100) / 8.0) * durSec * fpsFactor * optFactor)
        val audioMb = durSec * 0.04
        return (videoMb + audioMb).toInt().coerceAtLeast(1)
    }

    /**
     * Evaluates live Combo animation motion (e.g. Spin Loop, Swing, Zoom Pulse) at local clip time.
     */
    fun evaluateComboAnim(
        preset: ComboAnimPreset,
        localMs: Long,
        animDurationMs: Long
    ): LiveAnimDelta {
        if (preset == ComboAnimPreset.NONE || animDurationMs <= 0L || localMs > animDurationMs) {
            return LiveAnimDelta()
        }
        val cycleSec = (localMs % 1600L) / 1600f
        val rad = (cycleSec * 2f * PI).toFloat()
        return when (preset) {
            ComboAnimPreset.SPIN_LOOP -> LiveAnimDelta(
                rotationDeg = cycleSec * 360f,
                scaleMul = 1f + 0.08f * sin(rad)
            )
            ComboAnimPreset.ZOOM_PULSE -> LiveAnimDelta(
                scaleMul = 1f + 0.16f * abs(sin(rad))
            )
            ComboAnimPreset.SWING -> LiveAnimDelta(
                rotationDeg = 12f * sin(rad)
            )
            ComboAnimPreset.PENDULUM -> LiveAnimDelta(
                rotationDeg = 18f * sin(rad),
                offsetXPx = 16f * sin(rad)
            )
            ComboAnimPreset.BOUNCE_LOOP -> LiveAnimDelta(
                scaleMul = 0.94f + 0.14f * abs(sin(rad))
            )
            ComboAnimPreset.NONE -> LiveAnimDelta()
        }
    }

    /**
     * Detects when preview drag position is near canvas center for cyan snap crosshairs.
     */
    fun detectCenterSnap(offsetX: Float, offsetY: Float, thresholdPx: Float = 14f): SnapGuideState {
        return SnapGuideState(
            snapCenterX = abs(offsetX) <= thresholdPx,
            snapCenterY = abs(offsetY) <= thresholdPx
        )
    }

    /**
     * Magnetic Link: shifts or trims layer start timestamps when a main track clip is ripple-deleted.
     */
    fun shiftLinkedStartMs(itemStartMs: Long, cutStartMs: Long, removedDurMs: Long): Long? {
        return when {
            itemStartMs >= cutStartMs + removedDurMs -> (itemStartMs - removedDurMs).coerceAtLeast(0L)
            itemStartMs in cutStartMs until (cutStartMs + removedDurMs) -> null // linked item removed with clip
            else -> itemStartMs
        }
    }
}

// --- 2. Canvas Center Snap Crosshairs Overlay ---
@Composable
fun NexoraCanvasSnapCrosshairs(
    offsetX: Float,
    offsetY: Float,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    if (!isSelected) return
    val snap = NexoraVideoParityMath.detectCenterSnap(offsetX, offsetY)
    if (!snap.snapCenterX && !snap.snapCenterY) return
    val cyan = Color(0xFF22D3EE)
    Canvas(modifier = modifier.fillMaxSize()) {
        if (snap.snapCenterX) {
            drawLine(
                color = cyan.copy(alpha = 0.85f),
                start = Offset(size.width / 2f, 0f),
                end = Offset(size.width / 2f, size.height),
                strokeWidth = 2.5f
            )
        }
        if (snap.snapCenterY) {
            drawLine(
                color = cyan.copy(alpha = 0.85f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 2.5f
            )
        }
    }
}

// --- 3. Video-Exact Export Settings Sheet (Resolution + FPS + Bitrate + Optical Flow + Live MB) ---
@Composable
fun NexoraProExportSettingsSheet(
    totalDurationMs: Long,
    exportRes: String,
    exportFps: Int,
    bitrateMbps: Int,
    opticalFlow: Boolean,
    onResChange: (String) -> Unit,
    onFpsChange: (Int) -> Unit,
    onBitrateChange: (Int) -> Unit,
    onOpticalFlowChange: (Boolean) -> Unit,
    onClose: () -> Unit
) {
    val cyan = Color(0xFF22D3EE)
    val estMb = remember(totalDurationMs, bitrateMbps, exportFps, opticalFlow) {
        NexoraVideoParityMath.estimateExportSizeMb(totalDurationMs, bitrateMbps, exportFps, opticalFlow)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141824))
            .border(0.5.dp, Color(0xFF273043))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Export Settings · Est. $estMb MB", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClose))
        }

        // Resolution
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("480P", "720P", "1080P", "2K", "4K").forEach { res ->
                val sel = exportRes.equals(res, ignoreCase = true)
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (sel) cyan else Color(0xFF1E2433))
                        .clickable { onResChange(res) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) { Text(res, color = if (sel) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
        }

        // Frame Rate
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(24, 25, 30, 50, 60).forEach { fps ->
                val sel = exportFps == fps
                Box(
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (sel) Color(0xFF8B5CF6) else Color(0xFF1E2433))
                        .clickable { onFpsChange(fps) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) { Text("${fps}fps", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
            }
        }

        // Bitrate Slider (matches encoder clamp 4–40 Mbps honestly)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Bitrate ${bitrateMbps.coerceIn(4, 40)} Mbps", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(88.dp))
            Slider(
                value = bitrateMbps.toFloat().coerceIn(4f, 40f),
                onValueChange = { onBitrateChange(it.toInt().coerceIn(4, 40)) },
                valueRange = 4f..40f,
                modifier = Modifier.weight(1f)
            )
        }

        // Bitrate Boost Toggle + Live Size Summary (honest label: optical flow not implemented)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Bitrate+ (+10% quality)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("Raises target bitrate by 10% · Est: ~$estMb MB ($exportRes · ${exportFps}fps)", color = cyan, fontSize = 10.sp)
            }
            Switch(checked = opticalFlow, onCheckedChange = onOpticalFlowChange)
        }
    }
}

// --- 4. CapCut-Style In | Out | Combo Animation Sheet (with Yellow Duration Bar) ---
@Composable
fun NexoraCapCutAnimSheet(
    clipDurationMs: Long,
    extras: ClipProExtras,
    comboPreset: ComboAnimPreset,
    comboDurationMs: Long,
    onUpdateExtras: (ClipProExtras) -> Unit,
    onComboChange: (ComboAnimPreset, Long) -> Unit,
    onClose: () -> Unit
) {
    val cyan = Color(0xFF22D3EE)
    val yellow = Color(0xFFFACC15)
    var tab by remember { mutableIntStateOf(2) } // 0=In, 1=Out, 2=Combo
    val maxDur = clipDurationMs.coerceAtLeast(500L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141824))
            .border(0.5.dp, Color(0xFF273043))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf("In", "Out", "Combo").forEachIndexed { idx, label ->
                    Text(
                        label,
                        color = if (tab == idx) cyan else Color(0xFF94A3B8),
                        fontSize = 12.sp,
                        fontWeight = if (tab == idx) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.clickable { tab = idx }
                    )
                }
            }
            Text("Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClose))
        }

        if (tab == 2) {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ComboAnimPreset.values().forEach { preset ->
                    val sel = comboPreset == preset
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .background(if (sel) cyan else Color(0xFF1E2433))
                            .border(
                                width = if (sel) 1.dp else 0.5.dp,
                                color = if (sel) Color.White else Color(0xFF273043),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable {
                                // Sensible 2.5s default when enabling a Combo preset instead of maxing out to full clip (e.g. 51.5s)
                                val defaultShortDur = 2500L.coerceIn(300L, maxDur)
                                val nextDur = when {
                                    preset == ComboAnimPreset.NONE -> defaultShortDur
                                    comboPreset == ComboAnimPreset.NONE -> defaultShortDur
                                    comboDurationMs >= maxDur - 200L -> defaultShortDur
                                    else -> comboDurationMs.coerceIn(300L, maxDur)
                                }
                                onComboChange(preset, nextDur)
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(preset.label, color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Duration ${String.format(java.util.Locale.US, "%.1f", comboDurationMs / 1000f)}s", color = yellow, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(86.dp))
                Slider(
                    value = comboDurationMs.toFloat().coerceIn(300f, maxDur.toFloat()),
                    onValueChange = { onComboChange(comboPreset, it.toLong()) },
                    valueRange = 300f..maxDur.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = yellow, activeTrackColor = yellow),
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ClipAnimMode.values().forEach { mode ->
                    val sel = if (tab == 0) extras.anim.inAnim == mode else extras.anim.outAnim == mode
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .background(if (sel) cyan else Color(0xFF1E2433))
                            .clickable {
                                val nextAnim = if (tab == 0) extras.anim.copy(inAnim = mode) else extras.anim.copy(outAnim = mode)
                                onUpdateExtras(extras.copy(anim = nextAnim))
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text(mode.label, color = if (sel) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

// --- 5. CapCut-Style Interactive Beats Sheet (Auto-generate + Yellow Dots + Light-Intense + Add Beat) ---
@Composable
fun NexoraCapCutBeatsSheet(
    waveform: List<Float>,
    durationMs: Long,
    playheadMs: Long,
    beatsMs: List<Long>,
    autoGenerate: Boolean,
    intensity: Float, // 0f = Light, 1f = Intense
    onToggleAuto: (Boolean) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onAddManualBeat: () -> Unit,
    onClearBeats: () -> Unit,
    onClose: () -> Unit
) {
    val cyan = Color(0xFF22D3EE)
    val yellow = Color(0xFFFACC15)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141824))
            .border(0.5.dp, Color(0xFF273043))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Beats (${beatsMs.size} dots)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Clear", color = Color(0xFFEF4444), fontSize = 11.sp, modifier = Modifier.clickable(onClick = onClearBeats))
                Text("Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClose))
            }
        }

        // Waveform + Yellow Beat Dots strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF0E131D))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bars = waveform.ifEmpty { List(48) { 0.35f } }
                val step = size.width / bars.size.coerceAtLeast(1)
                bars.forEachIndexed { idx, amp ->
                    val bh = (size.height * 0.65f * amp.coerceIn(0.1f, 1f))
                    val x = idx * step + step / 2f
                    drawLine(
                        color = cyan.copy(alpha = 0.75f),
                        start = Offset(x, size.height * 0.42f - bh / 2f),
                        end = Offset(x, size.height * 0.42f + bh / 2f),
                        strokeWidth = (step * 0.55f).coerceIn(2f, 5f)
                    )
                }
                val safeDur = durationMs.coerceAtLeast(1L).toFloat()
                beatsMs.forEach { bMs ->
                    val bx = ((bMs / safeDur).coerceIn(0f, 1f)) * size.width
                    drawCircle(color = Color.Black.copy(alpha = 0.7f), radius = 5.2.dp.toPx(), center = Offset(bx, size.height - 6.dp.toPx()))
                    drawCircle(color = yellow, radius = 4.dp.toPx(), center = Offset(bx, size.height - 6.dp.toPx()))
                }
                val px = ((playheadMs / safeDur).coerceIn(0f, 1f)) * size.width
                drawLine(color = Color.White, start = Offset(px, 0f), end = Offset(px, size.height), strokeWidth = 2f)
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Auto-generate", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Switch(checked = autoGenerate, onCheckedChange = onToggleAuto)
            }
            Box(
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(yellow)
                    .clickable(onClick = onAddManualBeat)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) { Text("+ Add beat", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Light", color = Color(0xFF94A3B8), fontSize = 10.sp)
            Slider(value = intensity, onValueChange = onIntensityChange, valueRange = 0f..1f, modifier = Modifier.weight(1f).padding(horizontal = 6.dp))
            Text("Intense", color = Color(0xFF94A3B8), fontSize = 10.sp)
        }
    }
}

// --- 6. Stabilize 4-Step Sheet (None -> Minimal cropping -> Recommended -> Most stable) ---
@Composable
fun NexoraStabilizeSheet(
    current: StabilizeLevel,
    onSelect: (StabilizeLevel) -> Unit,
    onClose: () -> Unit
) {
    val cyan = Color(0xFF22D3EE)
    val levels = StabilizeLevel.values()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141824))
            .border(0.5.dp, Color(0xFF273043))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Stabilize · ${current.label}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    if (current == StabilizeLevel.NONE) "No framing crop" else "Preview framing zoom (${current.cropPct}% crop)",
                    color = Color(0xFF94A3B8),
                    fontSize = 9.5.sp
                )
            }
            Text("Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClose))
        }
        Slider(
            value = current.ordinal.toFloat(),
            onValueChange = { idx -> onSelect(levels[idx.toInt().coerceIn(0, levels.lastIndex)]) },
            valueRange = 0f..(levels.lastIndex.toFloat()),
            steps = levels.size - 2
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            levels.forEach { lvl ->
                Text(
                    lvl.label.replace(" cropping", ""),
                    color = if (lvl == current) cyan else Color(0xFF94A3B8),
                    fontSize = 9.sp,
                    fontWeight = if (lvl == current) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clickable { onSelect(lvl) }
                )
            }
        }
    }
}


fun evaluateClipAnimCombined(
    anim: ClipAnimConfig,
    comboPreset: ComboAnimPreset,
    comboDurationMs: Long,
    localMs: Long,
    clipDurationMs: Long
): LiveAnimDelta {
    val safeClipDur = clipDurationMs.coerceAtLeast(300L)
    val d = anim.durationMs.coerceIn(200L, safeClipDur)
    var rot = 0f
    var sc = 1f
    var ox = 0f
    var alpha = 1f

    // IN animation
    if (anim.inAnim != ClipAnimMode.NONE && localMs in 0L..d) {
        val t = (localMs.toFloat() / d.toFloat()).coerceIn(0f, 1f)
        val e = 1f - (1f - t) * (1f - t)
        when (anim.inAnim) {
            ClipAnimMode.FADE -> alpha *= e
            ClipAnimMode.ZOOM_IN -> sc *= (0.55f + 0.45f * e)
            ClipAnimMode.ZOOM_OUT -> sc *= (1.45f - 0.45f * e)
            ClipAnimMode.SLIDE_LEFT -> ox -= (1f - e) * 260f
            ClipAnimMode.SLIDE_RIGHT -> ox += (1f - e) * 260f
            ClipAnimMode.BOUNCE -> sc *= (0.6f + 0.4f * kotlin.math.abs(sin(t * PI.toFloat() * 1.5f)))
            ClipAnimMode.SPIN -> rot += (1f - e) * -180f
            ClipAnimMode.NONE -> {}
        }
    }

    // OUT animation
    val outStart = (safeClipDur - d).coerceAtLeast(0L)
    if (anim.outAnim != ClipAnimMode.NONE && localMs in outStart..safeClipDur) {
        val t = ((localMs - outStart).toFloat() / d.toFloat()).coerceIn(0f, 1f)
        val e = 1f - (1f - t) * (1f - t)
        when (anim.outAnim) {
            ClipAnimMode.FADE -> alpha *= (1f - e)
            ClipAnimMode.ZOOM_IN -> sc *= (1f + 0.45f * e)
            ClipAnimMode.ZOOM_OUT -> sc *= (1f - 0.45f * e)
            ClipAnimMode.SLIDE_LEFT -> ox -= e * 260f
            ClipAnimMode.SLIDE_RIGHT -> ox += e * 260f
            ClipAnimMode.BOUNCE -> sc *= (1f - 0.4f * e)
            ClipAnimMode.SPIN -> rot += e * 180f
            ClipAnimMode.NONE -> {}
        }
    }

    // COMBO animation
    val comboDelta = NexoraVideoParityMath.evaluateComboAnim(comboPreset, localMs, comboDurationMs)
    return LiveAnimDelta(
        rotationDeg = rot + comboDelta.rotationDeg,
        scaleMul = (sc * comboDelta.scaleMul).coerceIn(0.2f, 3.5f),
        offsetXPx = ox + comboDelta.offsetXPx,
        alphaMul = (alpha * comboDelta.alphaMul).coerceIn(0.05f, 1f)
    )
}
