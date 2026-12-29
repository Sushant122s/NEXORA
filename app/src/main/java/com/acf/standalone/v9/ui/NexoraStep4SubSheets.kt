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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs

@Composable
fun NexoraStep4SubSheets(
    activeSheet: EditorSubSheet,
    targetClip: EditorClip?,
    localClipMs: Long,
    canvasBg: CanvasBackgroundState,
    onCloseSheet: () -> Unit,
    onUpdateClip: (EditorClip) -> Unit,
    onUpdateCanvasBg: (CanvasBackgroundState) -> Unit,
    onSeekLocalClipMs: (Long) -> Unit
) {
    val cyan = Color(0xFF22D3EE)
    val purple = Color(0xFF8B5CF6)
    val pink = Color(0xFFF472B6)

    when (activeSheet) {
        EditorSubSheet.FILTERS_ADJUST -> {
            val c = targetClip ?: return
            var tab by remember { mutableIntStateOf(0) } // 0=Filters, 1=Adjust, 2=Quality
            var adjustParam by remember { mutableIntStateOf(0) } // 0..4

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("Filters", "Adjust", "Quality").forEachIndexed { idx, title ->
                            Text(
                                text = title,
                                color = if (tab == idx) cyan else Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = if (tab == idx) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.clickable { tab = idx }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Reset",
                            color = Color(0xFFEF4444),
                            fontSize = 11.sp,
                            modifier = Modifier.clickable {
                                onUpdateClip(c.copy(filter = FilterPreset.NONE, adjust = ColorAdjustState()))
                            }
                        )
                        Icon(imageVector = Icons.Rounded.Check, contentDescription = "Done", tint = cyan, modifier = Modifier.size(18.dp).clickable(onClick = onCloseSheet))
                    }
                }

                when (tab) {
                    0 -> {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterPreset.values().forEach { fp ->
                                val sel = c.filter == fp
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) purple else Color(0xFF1E2433))
                                        .clickable { onUpdateClip(c.copy(filter = fp)) }
                                        .padding(horizontal = 11.dp, vertical = 7.dp)
                                ) {
                                    Text(fp.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        if (c.filter != FilterPreset.NONE) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Intensity ${(c.filterIntensity * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(84.dp))
                                Slider(
                                    value = c.filterIntensity,
                                    onValueChange = { onUpdateClip(c.copy(filterIntensity = it)) },
                                    valueRange = 0f..1f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    1 -> {
                        val adj = c.adjust
                        val params = listOf("Brightness", "Contrast", "Saturation", "Warmth", "Vignette")
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            params.forEachIndexed { idx, name ->
                                val sel = adjustParam == idx
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) cyan else Color(0xFF1E2433))
                                        .clickable { adjustParam = idx }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(name, color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        val (value, range) = when (adjustParam) {
                            0 -> adj.brightness to (-1f..1f)
                            1 -> adj.contrast to (-1f..1f)
                            2 -> adj.saturation to (-1f..1f)
                            3 -> adj.warmth to (-1f..1f)
                            else -> adj.vignette to (0f..1f)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${(value * 100).toInt()}", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(38.dp))
                            Slider(
                                value = value,
                                onValueChange = { v ->
                                    val nextAdj = when (adjustParam) {
                                        0 -> adj.copy(brightness = v)
                                        1 -> adj.copy(contrast = v)
                                        2 -> adj.copy(saturation = v)
                                        3 -> adj.copy(warmth = v)
                                        else -> adj.copy(vignette = v)
                                    }
                                    onUpdateClip(c.copy(adjust = nextAdj))
                                },
                                valueRange = range,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    2 -> {
                        val adj = c.adjust
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Auto Enhance (HD Look)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("Balances contrast, saturation & clarity", color = Color(0xFF94A3B8), fontSize = 10.sp)
                            }
                            Switch(
                                checked = adj.autoEnhance,
                                onCheckedChange = { onUpdateClip(c.copy(adjust = adj.copy(autoEnhance = it))) }
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Clarity ${(adj.clarity * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(74.dp))
                            Slider(
                                value = adj.clarity,
                                onValueChange = { onUpdateClip(c.copy(adjust = adj.copy(clarity = it))) },
                                valueRange = 0f..1f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        EditorSubSheet.BACKGROUND -> {
            val solidColors = listOf(0xFF000000L, 0xFFFFFFFFL, 0xFF0F172AL, 0xFF1E1B4BL, 0xFF7C3AEDL, 0xFF0284C7L, 0xFFDC2626L, 0xFF059669L)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CanvasBgMode.values().forEach { m ->
                            val sel = canvasBg.mode == m
                            Text(
                                text = m.label,
                                color = if (sel) cyan else Color(0xFF94A3B8),
                                fontSize = 12.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.clickable { onUpdateCanvasBg(canvasBg.copy(mode = m)) }
                            )
                        }
                    }
                    Icon(imageVector = Icons.Rounded.Check, contentDescription = "Done", tint = cyan, modifier = Modifier.size(18.dp).clickable(onClick = onCloseSheet))
                }

                when (canvasBg.mode) {
                    CanvasBgMode.COLOR -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            solidColors.forEach { argb ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(if (canvasBg.colorArgb == argb) 2.dp else 1.dp, if (canvasBg.colorArgb == argb) cyan else Color(0xFF475569), CircleShape)
                                        .clickable { onUpdateCanvasBg(canvasBg.copy(colorArgb = argb)) }
                                )
                            }
                        }
                    }
                    CanvasBgMode.GRADIENT -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            nexoraStudioGradients.forEachIndexed { idx, cols ->
                                Box(
                                    modifier = Modifier
                                        .size(36.dp, 26.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Brush.linearGradient(cols))
                                        .border(if (canvasBg.gradientIndex == idx) 2.dp else 1.dp, if (canvasBg.gradientIndex == idx) cyan else Color(0xFF475569), RoundedCornerShape(6.dp))
                                        .clickable { onUpdateCanvasBg(canvasBg.copy(gradientIndex = idx)) }
                                )
                            }
                        }
                    }
                    CanvasBgMode.BLUR -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Blur ${(canvasBg.blurIntensity * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 11.sp, modifier = Modifier.width(68.dp))
                            Slider(
                                value = canvasBg.blurIntensity,
                                onValueChange = { onUpdateCanvasBg(canvasBg.copy(blurIntensity = it)) },
                                valueRange = 0.1f..1f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    CanvasBgMode.BLACK -> {
                        Text("Tip: Pinch/scale video on preview to reveal canvas background.", color = Color(0xFF94A3B8), fontSize = 11.sp)
                    }
                }
            }
        }

        EditorSubSheet.KEYFRAME_CURVE -> {
            val c = targetClip ?: return
            val sorted = c.keyframes.sortedBy { it.timeMs }
            val currentKf = sorted.minByOrNull { abs(it.timeMs - localClipMs) }?.takeIf { abs(it.timeMs - localClipMs) < 180L }
                ?: sorted.lastOrNull { it.timeMs <= localClipMs }
                ?: sorted.firstOrNull()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (sorted.isEmpty()) "Graphs · Add keyframes (+◇) first" else "Graphs · Keyframes (${sorted.size})",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF1E2433))
                                .clickable {
                                    sorted.lastOrNull { it.timeMs < localClipMs - 80L }?.let { onSeekLocalClipMs(it.timeMs) }
                                }.padding(horizontal = 7.dp, vertical = 4.dp)
                        ) { Text("◀ ◆", color = pink, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF1E2433))
                                .clickable {
                                    sorted.firstOrNull { it.timeMs > localClipMs + 80L }?.let { onSeekLocalClipMs(it.timeMs) }
                                }.padding(horizontal = 7.dp, vertical = 4.dp)
                        ) { Text("◆ ▶", color = pink, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                        if (sorted.isNotEmpty()) {
                            Text(
                                "Reset",
                                color = Color(0xFFEF4444),
                                fontSize = 11.sp,
                                modifier = Modifier.clickable {
                                    onUpdateClip(c.copy(scale = 1f, offsetX = 0f, offsetY = 0f, rotationDeg = 0f, keyframes = emptyList()))
                                }
                            )
                        }
                        Text("Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onCloseSheet))
                    }
                }

                // Visual Bezier / Easing Curve Cards (driven by unified NexoraKeyframeEngine math)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeyframeEasing.values().forEach { ease ->
                        val sel = currentKf?.easing == ease
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) Color(0xFF3B1D38) else Color(0xFF181E2B))
                                .border(
                                    width = if (sel) 1.5.dp else 0.75.dp,
                                    color = if (sel) pink else Color(0xFF2E384D),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    if (currentKf != null) {
                                        val updated = c.keyframes.map {
                                            if (it.timeMs == currentKf.timeMs) it.copy(easing = ease) else it
                                        }
                                        onUpdateClip(c.copy(keyframes = updated))
                                    } else {
                                        // Convenience: auto-create start + end keyframe if none exist so graph works right away
                                        val ev = NexoraKeyframeEngine.evaluate(c, localClipMs)
                                        val endMs = c.timelineDurationMs.coerceAtLeast(400L)
                                        val kfs = listOf(
                                            ClipKeyframe(0L, ev.scale, ev.offsetX, ev.offsetY, ev.rotationDeg, ev.opacity, ease),
                                            ClipKeyframe(endMs, (ev.scale * 1.15f).coerceAtMost(2.5f), ev.offsetX, ev.offsetY, ev.rotationDeg, ev.opacity, ease)
                                        )
                                        onUpdateClip(c.copy(keyframes = kfs))
                                    }
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF0E131D))
                            ) {
                                val pad = 5f
                                val gw = (size.width - pad * 2f).coerceAtLeast(1f)
                                val gh = (size.height - pad * 2f).coerceAtLeast(1f)
                                drawLine(Color(0xFF273043), Offset(pad, size.height - pad), Offset(size.width - pad, pad), strokeWidth = 1f)
                                val path = Path()
                                val steps = 20
                                for (i in 0..steps) {
                                    val tx = i / steps.toFloat()
                                    val ty = NexoraKeyframeEngine.applyEasing(tx, ease).coerceIn(0f, 1f)
                                    val x = pad + tx * gw
                                    val y = size.height - pad - ty * gh
                                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                drawPath(path, color = if (sel) pink else cyan, style = Stroke(width = 2.5f))
                                drawCircle(if (sel) pink else cyan, radius = 3f, center = Offset(pad, size.height - pad))
                                drawCircle(if (sel) pink else cyan, radius = 3f, center = Offset(size.width - pad, pad))
                            }
                            Text(
                                text = ease.label,
                                color = if (sel) Color.White else Color(0xFFCBD5E1),
                                fontSize = 9.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        else -> {}
    }
}
