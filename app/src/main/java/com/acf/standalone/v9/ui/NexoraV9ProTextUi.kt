package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.NexoraProTextEngine
import com.acf.standalone.v9.engine.NexoraTextLayer
import com.acf.standalone.v9.engine.ProTextStyle
import com.acf.standalone.v9.engine.SrtCue
import kotlin.math.roundToInt

private fun composeFontFamily(fontId: String): FontFamily = when (fontId) {
    "serif" -> FontFamily.Serif
    "mono" -> FontFamily.Monospace
    "cursive" -> FontFamily.Cursive
    else -> FontFamily.SansSerif
}

@Composable
fun NexoraStyledTextPreviewBox(
    text: String,
    style: ProTextStyle,
    playheadMs: Long,
    startMs: Long,
    endMs: Long,
    offsetX: Float,
    offsetY: Float,
    selected: Boolean = false,
    onDrag: (Float, Float) -> Unit,
    onTap: () -> Unit = {}
) {
    val frame = NexoraProTextEngine.evaluateAnimation(text, playheadMs, startMs, endMs, style)
    if (frame.visibleText.isBlank() || frame.alpha <= 0.01f) return
    val hasBg = (style.bgColorArgb ushr 24) > 0 && style.bgAlpha > 0.02f
    val bgColor = if (hasBg) Color(style.bgColorArgb).copy(alpha = style.bgAlpha) else Color.Transparent
    val animOffsetPx = (frame.offsetYNorm * 220f).roundToInt()

    Box(
        modifier = Modifier
            .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt() + animOffsetPx) }
            .scale(frame.scale)
            .alpha(frame.alpha)
            .pointerInput(text, startMs) {
                detectDragGestures { change, drag ->
                    change.consume()
                    onDrag(drag.x, drag.y)
                }
            }
            .clickable(onClick = onTap)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .then(
                if (selected) Modifier.border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(8.dp))
                else Modifier
            )
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        val textShadow = when {
            style.strokeWidth > 0.2f && (style.strokeColorArgb ushr 24) > 0 -> Shadow(
                color = Color(style.strokeColorArgb),
                offset = Offset(0f, 0f),
                blurRadius = style.strokeWidth * 2.5f
            )
            style.shadowEnabled -> Shadow(
                color = Color.Black.copy(alpha = 0.85f),
                offset = Offset(2f, 3f),
                blurRadius = 6f
            )
            else -> null
        }
        Text(
            text = frame.visibleText,
            style = TextStyle(
                color = Color(style.textColorArgb),
                fontSize = style.fontSizeSp.sp,
                fontFamily = composeFontFamily(style.fontId),
                fontWeight = if (style.bold) FontWeight.ExtraBold else FontWeight.Normal,
                fontStyle = if (style.italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (style.underline) TextDecoration.Underline else TextDecoration.None,
                letterSpacing = (style.letterSpacing * 12f).sp,
                shadow = textShadow,
                textAlign = TextAlign.Center
            )
        )
    }
}

@Composable
fun NexoraSrtSubtitleOverlay(
    cues: List<SrtCue>,
    playheadMs: Long,
    modifier: Modifier = Modifier
) {
    val active = NexoraProTextEngine.activeCueAt(cues, playheadMs) ?: return
    Box(
        modifier = modifier
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(horizontal = 12.dp, vertical = 5.dp)
    ) {
        Text(
            text = active.text,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun NexoraProTextStyleDialog(
    style: ProTextStyle,
    extraLayers: List<NexoraTextLayer>,
    playheadMs: Long,
    durationMs: Long,
    onStyleChange: (ProTextStyle) -> Unit,
    onAddLayer: (String, Long, Long) -> Unit,
    onDeleteLayer: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var activeSection by remember { mutableStateOf("Font") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151822),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("NEXORA Text Studio", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("${extraLayers.size + 1} Layers", color = Color(0xFF22D3EE), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("Font", "Color", "Box & Stroke", "Anim", "Layers").forEach { sec ->
                        val sel = activeSection == sec
                        Text(
                            text = sec,
                            color = if (sel) Color(0xFF0A0C12) else Color(0xFFE2E8F0),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (sel) Color(0xFF22D3EE) else Color(0xFF232736))
                                .clickable { activeSection = sec }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                when (activeSection) {
                    "Font" -> {
                        Text("Font Family", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NexoraProTextEngine.fontOptions.forEach { (id, lbl) ->
                                val sel = style.fontId == id
                                Text(
                                    lbl,
                                    color = if (sel) Color(0xFF0A0C12) else Color.White,
                                    fontSize = 12.sp,
                                    fontFamily = composeFontFamily(id),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (sel) Color(0xFF22D3EE) else Color(0xFF232736))
                                        .clickable { onStyleChange(style.copy(fontId = id)) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StyleTogglePill("B", style.bold) { onStyleChange(style.copy(bold = !style.bold)) }
                            StyleTogglePill("I", style.italic) { onStyleChange(style.copy(italic = !style.italic)) }
                            StyleTogglePill("U", style.underline) { onStyleChange(style.copy(underline = !style.underline)) }
                            StyleTogglePill("Shadow", style.shadowEnabled) { onStyleChange(style.copy(shadowEnabled = !style.shadowEnabled)) }
                        }
                        ProTextSlider("Size ${style.fontSizeSp.toInt()}sp", style.fontSizeSp, 12f..48f) {
                            onStyleChange(style.copy(fontSizeSp = it))
                        }
                        ProTextSlider("Spacing ${(style.letterSpacing * 100).toInt()}%", style.letterSpacing, 0f..0.32f) {
                            onStyleChange(style.copy(letterSpacing = it))
                        }
                    }

                    "Color" -> {
                        Text("Text Color", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NexoraProTextEngine.colorSwatches.forEach { (_, argb) ->
                                val sel = style.textColorArgb == argb
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(if (sel) 2.5.dp else 1.dp, if (sel) Color(0xFF22D3EE) else Color(0xFF475569), CircleShape)
                                        .clickable { onStyleChange(style.copy(textColorArgb = argb)) }
                                )
                            }
                        }
                    }

                    "Box & Stroke" -> {
                        Text("Background Box", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NexoraProTextEngine.bgSwatches.forEach { (lbl, argb) ->
                                val sel = style.bgColorArgb == argb
                                StyleTogglePill(lbl, sel) { onStyleChange(style.copy(bgColorArgb = argb)) }
                            }
                        }
                        if ((style.bgColorArgb ushr 24) > 0) {
                            ProTextSlider("Box Opacity ${(style.bgAlpha * 100).toInt()}%", style.bgAlpha, 0.1f..1f) {
                                onStyleChange(style.copy(bgAlpha = it))
                            }
                        }
                        Text("Outline / Stroke", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NexoraProTextEngine.strokeSwatches.forEach { (lbl, argb) ->
                                val sel = style.strokeColorArgb == argb && (argb == 0 || style.strokeWidth > 0.2f)
                                StyleTogglePill(lbl, sel) {
                                    onStyleChange(
                                        style.copy(
                                            strokeColorArgb = argb,
                                            strokeWidth = if (argb == 0) 0f else style.strokeWidth.coerceAtLeast(3f)
                                        )
                                    )
                                }
                            }
                        }
                        if (style.strokeWidth > 0.2f) {
                            ProTextSlider("Stroke ${style.strokeWidth.toInt()}px", style.strokeWidth, 1f..8f) {
                                onStyleChange(style.copy(strokeWidth = it))
                            }
                        }
                    }

                    "Anim" -> {
                        Text("Text Animation", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            NexoraProTextEngine.animOptions.forEach { (id, lbl) ->
                                StyleTogglePill(lbl, style.animationId == id) {
                                    onStyleChange(style.copy(animationId = id))
                                }
                            }
                        }
                        if (style.animationId != "none") {
                            ProTextSlider("Speed ${String.format("%.1f", style.animDurationMs / 1000f)}s", style.animDurationMs / 1000f, 0.2f..2.5f) {
                                onStyleChange(style.copy(animDurationMs = (it * 1000f).toLong()))
                            }
                        }
                    }

                    "Layers" -> {
                        Text("Timed Extra Text Layers", color = Color(0xFF94A3B8), fontSize = 11.sp)
                        Button(
                            onClick = {
                                val st = playheadMs.coerceAtLeast(0L)
                                val en = (st + 3000L).coerceAtMost(durationMs.coerceAtLeast(st + 1000L))
                                onAddLayer("Layer ${extraLayers.size + 2}", st, en)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE), contentColor = Color(0xFF0A0C12)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("+ Add Timed Layer at Current Playhead", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        if (extraLayers.isEmpty()) {
                            Text("No extra layers yet. Tap above to add a timed text layer.", color = Color(0xFF64748B), fontSize = 11.sp)
                        } else {
                            extraLayers.forEach { lyr ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF1E2230))
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(lyr.text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${lyr.startMs / 1000f}s – ${lyr.endMs / 1000f}s", color = Color(0xFF94A3B8), fontSize = 10.sp)
                                    }
                                    Text(
                                        "Delete",
                                        color = Color(0xFFF87171),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable { onDeleteLayer(lyr.id) }.padding(4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { onStyleChange(ProTextStyle()) }) {
                Text("Reset Style", color = Color(0xFF94A3B8))
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE), contentColor = Color(0xFF0A0C12))
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun StyleTogglePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) Color(0xFF0A0C12) else Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF22D3EE) else Color(0xFF232736))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

@Composable
private fun ProTextSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, color = Color(0xFFCBD5E1), fontSize = 11.sp)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color(0xFF22D3EE), activeTrackColor = Color(0xFF22D3EE))
        )
    }
}
