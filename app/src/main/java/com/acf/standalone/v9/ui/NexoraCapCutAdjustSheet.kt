package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NexoraCapCutAdjustSheet(
    clip: EditorClip,
    initialTab: String = "Adjust",
    opticalFlowOn: Boolean,
    onToggleOpticalFlow: (Boolean) -> Unit,
    onUpdateClip: (EditorClip) -> Unit,
    onSelectStabilize: () -> Unit,
    onClose: () -> Unit
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var activeAdjustKey by remember { mutableStateOf("Brightness") }
    val cyan = Color(0xFF00F0FF)
    val chipBg = Color(0xFF1A1F2B)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0D1017))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Top Tabs
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                listOf("Filters", "Adjust", "Video quality").forEach { tab ->
                    val sel = activeTab == tab
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { activeTab = tab }
                    ) {
                        Text(
                            text = tab,
                            color = if (sel) Color.White else Color(0xFF64748B),
                            fontSize = 13.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(if (sel) 34.dp else 0.dp)
                                .height(2.dp)
                                .background(if (sel) Color.White else Color.Transparent)
                        )
                    }
                }
            }
            Text(
                text = "Done",
                color = cyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(onClick = onClose)
            )
        }

        when (activeTab) {
            "Filters" -> {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterPreset.values().forEach { preset ->
                        val sel = clip.filter == preset
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) cyan else chipBg)
                                .clickable { onUpdateClip(clip.copy(filter = preset)) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = preset.label,
                                color = if (sel) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            "Adjust" -> {
                val adj = clip.adjust
                val value = when (activeAdjustKey) {
                    "Brightness" -> adj.brightness
                    "Contrast" -> adj.contrast
                    "Saturation" -> adj.saturation
                    "Warmth" -> adj.warmth
                    "Vignette" -> adj.vignette
                    "Clarity" -> adj.clarity
                    else -> adj.brightness
                }
                val range = when (activeAdjustKey) {
                    "Vignette", "Clarity" -> 0f..1f
                    else -> -1f..1f
                }

                // Active Slider
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$activeAdjustKey: ${String.format(java.util.Locale.US, "%.2f", value)}",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        modifier = Modifier.width(108.dp)
                    )
                    Slider(
                        value = value.coerceIn(range.start, range.endInclusive),
                        onValueChange = { v ->
                            val nextAdj = when (activeAdjustKey) {
                                "Brightness" -> adj.copy(brightness = v)
                                "Contrast" -> adj.copy(contrast = v)
                                "Saturation" -> adj.copy(saturation = v)
                                "Warmth" -> adj.copy(warmth = v)
                                "Vignette" -> adj.copy(vignette = v)
                                "Clarity" -> adj.copy(clarity = v)
                                else -> adj
                            }
                            onUpdateClip(clip.copy(adjust = nextAdj))
                        },
                        valueRange = range,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Quick Smart + Parameter Chips + Reset
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdjustChip("Auto adjust", false, cyan, Color(0xFF132A2E)) {
                        onUpdateClip(
                            clip.copy(
                                adjust = adj.copy(
                                    brightness = 0.08f,
                                    contrast = 0.14f,
                                    saturation = 0.12f,
                                    clarity = 0.25f
                                )
                            )
                        )
                    }
                    listOf("Brightness", "Contrast", "Saturation", "Warmth", "Clarity", "Vignette").forEach { key ->
                        val sel = activeAdjustKey == key
                        AdjustChip(
                            label = key,
                            selected = sel,
                            activeBg = cyan,
                            idleBg = chipBg
                        ) { activeAdjustKey = key }
                    }
                    AdjustChip("Reset", false, cyan, Color(0xFF2B1A1F)) {
                        onUpdateClip(clip.copy(adjust = ColorAdjustState()))
                    }
                }
            }

            "Video quality" -> {
                val adj = clip.adjust
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdjustChip("Auto enhance", false, cyan, chipBg) {
                        onUpdateClip(
                            clip.copy(
                                adjust = adj.copy(
                                    brightness = 0.06f,
                                    contrast = 0.15f,
                                    saturation = 0.10f,
                                    clarity = 0.35f
                                )
                            )
                        )
                    }
                    AdjustChip("Enhance quality", false, cyan, chipBg) {
                        onUpdateClip(
                            clip.copy(
                                adjust = adj.copy(
                                    contrast = (adj.contrast + 0.12f).coerceIn(-1f, 1f),
                                    clarity = (adj.clarity + 0.30f).coerceIn(0f, 1f)
                                )
                            )
                        )
                    }
                    AdjustChip("Auto adjust", false, cyan, chipBg) {
                        onUpdateClip(
                            clip.copy(
                                adjust = adj.copy(
                                    brightness = 0.05f,
                                    contrast = 0.12f,
                                    saturation = 0.08f
                                )
                            )
                        )
                    }
                    AdjustChip("Super resolution", false, cyan, chipBg) {
                        onUpdateClip(
                            clip.copy(
                                adjust = adj.copy(
                                    clarity = 0.75f,
                                    contrast = 0.18f
                                )
                            )
                        )
                    }
                    AdjustChip("Remove flickers", false, cyan, chipBg) {
                        onUpdateClip(
                            clip.copy(
                                adjust = adj.copy(
                                    brightness = 0.02f,
                                    contrast = 0.05f,
                                    vignette = 0f
                                )
                            )
                        )
                    }
                    AdjustChip("Stabilize", false, cyan, chipBg) {
                        onSelectStabilize()
                    }
                    AdjustChip(
                        label = if (opticalFlowOn) "Bitrate+ ON" else "Bitrate+",
                        selected = opticalFlowOn,
                        activeBg = cyan,
                        idleBg = chipBg
                    ) { onToggleOpticalFlow(!opticalFlowOn) }
                    AdjustChip("Reset", false, cyan, Color(0xFF2B1A1F)) {
                        onToggleOpticalFlow(false)
                        onUpdateClip(clip.copy(adjust = ColorAdjustState()))
                    }
                }
            }
        }
    }
}

@Composable
private fun AdjustChip(
    label: String,
    selected: Boolean,
    activeBg: Color,
    idleBg: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) activeBg else idleBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
