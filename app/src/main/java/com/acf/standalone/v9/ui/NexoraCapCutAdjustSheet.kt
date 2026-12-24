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

/**
 * CapCut-style tabbed bottom sheet for Filters / Adjust / Video quality.
 * Uses EditorClip.filter (FilterPreset) and EditorClip.adjust (ColorAdjustState).
 */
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0D1017))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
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
                                .background(if (sel) cyan else Color(0xFF1A1F2B))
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

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$activeAdjustKey: ${String.format("%.2f", value)}",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        modifier = Modifier.width(102.dp)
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
                    Text(
                        text = "Reset",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clickable { onUpdateClip(clip.copy(adjust = ColorAdjustState())) }
                            .padding(start = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Brightness", "Contrast", "Saturation", "Warmth", "Clarity", "Vignette").forEach { key ->
                        val sel = activeAdjustKey == key
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (sel) Color(0xFF273244) else Color(0xFF151922))
                                .clickable { activeAdjustKey = key }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = key,
                                color = if (sel) cyan else Color(0xFFCBD5E1),
                                fontSize = 11.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            "Video quality" -> {
                val adj = clip.adjust
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        (if (adj.autoEnhance) "Auto enhance ✓" else "Auto enhance") to {
                            val nextOn = !adj.autoEnhance
                            onUpdateClip(
                                clip.copy(
                                    adjust = if (nextOn) {
                                        adj.copy(
                                            autoEnhance = true,
                                            contrast = 0.16f,
                                            saturation = 0.14f,
                                            clarity = 0.25f
                                        )
                                    } else {
                                        adj.copy(
                                            autoEnhance = false,
                                            contrast = 0f,
                                            saturation = 0f,
                                            clarity = 0f
                                        )
                                    }
                                )
                            )
                        },
                        "Reduce noise" to { onUpdateClip(clip.copy(adjust = adj.copy(clarity = 0.12f))) },
                        "Stabilize" to onSelectStabilize,
                        (if (opticalFlowOn) "Optical flow ✓" else "Optical flow") to { onToggleOpticalFlow(!opticalFlowOn) }
                    ).forEach { (label, action) ->
                        val active = label.endsWith("✓")
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) cyan else Color(0xFF1A1F2B))
                                .clickable(onClick = action)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.Black else Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
