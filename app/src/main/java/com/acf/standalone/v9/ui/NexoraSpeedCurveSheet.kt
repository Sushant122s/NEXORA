package com.acf.standalone.v9.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.V9AdvSpeedCurvePreset
import com.acf.standalone.v9.engine.V9SlowMoMode
import kotlin.math.hypot

private data class SpeedGraphNode(val t: Float, val speed: Float)

@Composable
fun NexoraSpeedCurveSheet(
    currentSpeed: Float,
    durationMs: Long,
    accentCyan: Color = Color(0xFF00E5FF),
    surfaceColor: Color = Color(0xFF14151D),
    onSpeedChange: (Float) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableIntStateOf(0) } // 0=Normal, 1=Curve, 2=Velocity
    var selectedPreset by remember { mutableStateOf(V9AdvSpeedCurvePreset.CUSTOM) }
    var slowMoMode by remember { mutableStateOf(V9SlowMoMode.NONE) }

    val nodes = remember {
        mutableStateListOf(
            SpeedGraphNode(0.0f, 1.0f),
            SpeedGraphNode(0.25f, 1.6f),
            SpeedGraphNode(0.5f, 0.5f),
            SpeedGraphNode(0.75f, 2.2f),
            SpeedGraphNode(1.0f, 1.0f)
        )
    }

    fun applyPresetPoints(preset: V9AdvSpeedCurvePreset) {
        selectedPreset = preset
        val pts = when (preset.name) {
            "MONTAGE" -> listOf(0.0f to 1.0f, 0.25f to 2.5f, 0.5f to 0.5f, 0.75f to 2.2f, 1.0f to 1.0f)
            "HERO" -> listOf(0.0f to 1.0f, 0.3f to 0.4f, 0.6f to 2.4f, 0.85f to 0.6f, 1.0f to 1.0f)
            "BULLET" -> listOf(0.0f to 1.5f, 0.35f to 0.35f, 0.65f to 0.35f, 1.0f to 1.5f)
            "JUMP_CUT" -> listOf(0.0f to 0.8f, 0.3f to 2.8f, 0.5f to 0.5f, 0.7f to 2.8f, 1.0f to 0.8f)
            "FLASH_IN" -> listOf(0.0f to 2.8f, 0.35f to 1.0f, 1.0f to 1.0f)
            "FLASH_OUT" -> listOf(0.0f to 1.0f, 0.65f to 1.0f, 1.0f to 2.8f)
            else -> listOf(0.0f to 1.0f, 0.5f to currentSpeed.coerceIn(0.25f, 3.0f), 1.0f to 1.0f)
        }
        nodes.clear()
        pts.forEach { nodes.add(SpeedGraphNode(it.first, it.second)) }
        val midSpeed = nodes[nodes.size / 2].speed.coerceIn(0.25f, 3.0f)
        onSpeedChange(midSpeed)
        onToast("Curve: ${preset.label}")
    }

    val safeDurSec = (durationMs.coerceAtLeast(1000L)) / 1000f
    val estDurSec = (safeDurSec / currentSpeed.coerceIn(0.25f, 3.0f))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(surfaceColor)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Consistent CapCut-style Sheet Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Reset",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        onSpeedChange(1.0f)
                        selectedPreset = V9AdvSpeedCurvePreset.CUSTOM
                        nodes.clear()
                        nodes.addAll(
                            listOf(
                                SpeedGraphNode(0.0f, 1.0f),
                                SpeedGraphNode(0.5f, 1.0f),
                                SpeedGraphNode(1.0f, 1.0f)
                            )
                        )
                        onToast("Speed reset to 1.0x")
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
            Text(
                text = "Speed",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "✓",
                color = accentCyan,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            )
        }

        // Mode Tabs: Normal | Curve | Velocity
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1F222E))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Normal", "Curve", "Velocity").forEachIndexed { idx, label ->
                val active = mode == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) accentCyan else Color.Transparent)
                        .clickable { mode = idx }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.Black else Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        when (mode) {
            0 -> {
                // Normal Speed Slider + Quick Presets
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${String.format("%.2f", currentSpeed)}x",
                        color = accentCyan,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${String.format("%.1f", safeDurSec)}s → ${String.format("%.1f", estDurSec)}s",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
                Slider(
                    value = currentSpeed.coerceIn(0.25f, 3.0f),
                    onValueChange = { onSpeedChange(it.coerceIn(0.25f, 3.0f)) },
                    valueRange = 0.25f..3.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = accentCyan,
                        activeTrackColor = accentCyan
                    ),
                    modifier = Modifier.fillMaxWidth().height(28.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { sp ->
                        val active = kotlin.math.abs(currentSpeed - sp) < 0.05f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) accentCyan else Color(0xFF232632))
                                .clickable { onSpeedChange(sp) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${sp}x",
                                color = if (active) Color.Black else Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            1 -> {
                // Interactive Curve Graph
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    V9AdvSpeedCurvePreset.values().forEach { preset ->
                        val selected = preset == selectedPreset
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) accentCyan else Color(0xFF232632))
                                .clickable { applyPresetPoints(preset) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = preset.label,
                                color = if (selected) Color.Black else Color.White,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Draggable Canvas Graph (0.25x - 3.0x)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0D0F15))
                        .border(1.dp, Color(0xFF2A2E3D), RoundedCornerShape(8.dp))
                        .pointerInput(nodes.size) {
                            var activeIdx = -1
                            detectDragGestures(
                                onDragStart = { start ->
                                    val w = size.width.toFloat().coerceAtLeast(1f)
                                    val h = size.height.toFloat().coerceAtLeast(1f)
                                    activeIdx = nodes.indices.minByOrNull { idx ->
                                        val px = nodes[idx].t * w
                                        val py = (1f - ((nodes[idx].speed - 0.25f) / 2.75f)) * h
                                        hypot(start.x - px, start.y - py)
                                    } ?: -1
                                },
                                onDrag = { change, _ ->
                                    if (activeIdx in nodes.indices) {
                                        change.consume()
                                        val w = size.width.toFloat().coerceAtLeast(1f)
                                        val h = size.height.toFloat().coerceAtLeast(1f)
                                        val newT = if (activeIdx == 0) 0f else if (activeIdx == nodes.lastIndex) 1f else (change.position.x / w).coerceIn(0.05f, 0.95f)
                                        val ratioY = (1f - (change.position.y / h)).coerceIn(0f, 1f)
                                        val newSp = (0.25f + ratioY * 2.75f).coerceIn(0.25f, 3.0f)
                                        nodes[activeIdx] = SpeedGraphNode(newT, newSp)
                                        onSpeedChange(newSp)
                                    }
                                },
                                onDragEnd = { activeIdx = -1 },
                                onDragCancel = { activeIdx = -1 }
                            )
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    // 1.0x reference line
                    val yOne = (1f - ((1.0f - 0.25f) / 2.75f)) * h
                    drawLine(
                        color = Color(0xFF334155),
                        start = Offset(0f, yOne),
                        end = Offset(w, yOne),
                        strokeWidth = 1.5f
                    )

                    val sorted = nodes.sortedBy { it.t }
                    if (sorted.size >= 2) {
                        val path = Path()
                        sorted.forEachIndexed { idx, pt ->
                            val x = pt.t * w
                            val y = (1f - ((pt.speed - 0.25f) / 2.75f)) * h
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = accentCyan,
                            style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                        )
                    }
                    sorted.forEach { pt ->
                        val x = pt.t * w
                        val y = (1f - ((pt.speed - 0.25f) / 2.75f)) * h
                        drawCircle(color = Color.White, radius = 8f, center = Offset(x, y))
                        drawCircle(color = accentCyan, radius = 4f, center = Offset(x, y))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${String.format("%.1f", safeDurSec)}s → ${String.format("%.1f", estDurSec)}s (${String.format("%.2f", currentSpeed)}x)",
                        color = Color(0xFF94A3B8),
                        fontSize = 10.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "+ Beat",
                            color = accentCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF232632))
                                .clickable {
                                    if (nodes.size < 8) {
                                        nodes.add(SpeedGraphNode(0.5f, 1.5f))
                                        onToast("Beat point added")
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                        Text(
                            text = "- Beat",
                            color = Color(0xFFEF4444),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF232632))
                                .clickable {
                                    if (nodes.size > 2) {
                                        nodes.removeAt(nodes.lastIndex - 1)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            else -> {
                // Velocity & Smooth Slow-Mo Modes
                Text("Smooth Slow-Mo", color = Color(0xFFCBD5E1), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    V9SlowMoMode.values().forEach { sm ->
                        val active = slowMoMode == sm
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) accentCyan else Color(0xFF232632))
                                .clickable {
                                    slowMoMode = sm
                                    onToast("Slow-mo: ${sm.name.replace('_', ' ')}")
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = sm.name.replace('_', ' '),
                                color = if (active) Color.Black else Color.White,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Tip: Drag dots in Curve tab for real-time beat ramping.",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp
                )
            }
        }
    }
}
