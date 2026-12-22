package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.V9AudioChannelMode
import com.acf.standalone.v9.engine.V9AudioTrackConfig
import com.acf.standalone.v9.engine.V9ChromaKeySpec
import com.acf.standalone.v9.engine.V9ColorStandard
import com.acf.standalone.v9.engine.V9ExportConfig
import com.acf.standalone.v9.engine.V9ExportContainer
import com.acf.standalone.v9.engine.V9ExportResolution
import com.acf.standalone.v9.engine.V9SocialPreset
import com.acf.standalone.v9.engine.V9VideoCodec
import com.acf.standalone.v9.engine.V9VoiceEffectPreset
import java.util.Locale

enum class V9ProPanelTab(val label: String) {
    PROJECT("Project"),
    COLOR("Color"),
    AUDIO("Audio"),
    CHROMA("Chroma"),
    EXPORT("Export")
}

@Composable
fun NexoraProModulesDrawer(
    durationMs: Long,
    accentCyan: Color = Color(0xFF00E5FF),
    surfaceColor: Color = Color(0xFF14151B),
    onApplyExportPreset: (V9ExportConfig) -> Unit = {},
    onToast: (String) -> Unit = {},
    onClose: () -> Unit = {}
) {
    var activeTab by remember { mutableStateOf(V9ProPanelTab.EXPORT) }
    var exportCfg by remember { mutableStateOf(V9ExportConfig()) }
    var audioCfg by remember { mutableStateOf(V9AudioTrackConfig()) }
    var chromaSpec by remember { mutableStateOf(V9ChromaKeySpec()) }
    var colorStd by remember { mutableStateOf(V9ColorStandard.SDR_REC709) }
    var projFps by remember { mutableStateOf(30) }
    var projRatio by remember { mutableStateOf("9:16") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(surfaceColor)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Tab bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                V9ProPanelTab.values().forEach { tab ->
                    PanelChip(tab.label, activeTab == tab, accentCyan) { activeTab = tab }
                }
            }
            Text(
                text = "✕",
                color = Color(0xFF94A3B8),
                fontSize = 14.sp,
                modifier = Modifier.clickable { onClose() }.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        when (activeTab) {
            V9ProPanelTab.PROJECT -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("9:16", "16:9", "1:1", "4:5").forEach { r ->
                        PanelChip(r, projRatio == r, accentCyan) {
                            projRatio = r
                            onToast("Project ratio: $r")
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(24, 25, 30, 50, 60).forEach { f ->
                        PanelChip("${f}fps", projFps == f, accentCyan) {
                            projFps = f
                            onToast("Project FPS: $f")
                        }
                    }
                }
            }

            V9ProPanelTab.COLOR -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    V9ColorStandard.values().forEach { std ->
                        PanelChip(std.name.replace("_", " "), colorStd == std, accentCyan) {
                            colorStd = std
                            onToast("Color space: ${std.name}")
                        }
                    }
                }
                Text(
                    text = "Live color grading & GLSL export shader active (Vignette, RGB Split, Sharpness, Chroma)",
                    color = Color(0xFF94A3B8),
                    fontSize = 10.sp
                )
            }

            V9ProPanelTab.AUDIO -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    V9AudioChannelMode.values().forEach { m ->
                        PanelChip(m.name.replace("_", " "), audioCfg.channelMode == m, accentCyan) {
                            audioCfg = audioCfg.copy(channelMode = m)
                            onToast("Channel: ${m.name}")
                        }
                    }
                    PanelChip("Ducking", audioCfg.duckingEnabled, accentCyan) {
                        audioCfg = audioCfg.copy(duckingEnabled = !audioCfg.duckingEnabled)
                    }
                }
                PanelSlider("Pan", audioCfg.pan, -1f..1f, accentCyan) {
                    audioCfg = audioCfg.copy(pan = it)
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    V9VoiceEffectPreset.values().forEach { fx ->
                        PanelChip(fx.label, audioCfg.voiceEffect == fx, accentCyan) {
                            audioCfg = audioCfg.copy(voiceEffect = fx)
                            onToast("Voice FX: ${fx.label}")
                        }
                    }
                }
            }

            V9ProPanelTab.CHROMA -> {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PanelChip("Green Key", chromaSpec.enabled && chromaSpec.keyColorHex == "#00FF00", accentCyan) {
                        chromaSpec = V9ChromaKeySpec.greenScreenPreset()
                        onToast("Green screen preset")
                    }
                    PanelChip("Blue Key", chromaSpec.enabled && chromaSpec.keyColorHex == "#0000FF", accentCyan) {
                        chromaSpec = V9ChromaKeySpec.blueScreenPreset()
                        onToast("Blue screen preset")
                    }
                    PanelChip("Off", !chromaSpec.enabled, accentCyan) {
                        chromaSpec = chromaSpec.copy(enabled = false)
                    }
                }
                PanelSlider("Intensity", chromaSpec.intensity, 0f..1f, accentCyan) {
                    chromaSpec = chromaSpec.copy(intensity = it)
                }
                PanelSlider("Feather", chromaSpec.edgeFeather, 0f..1f, accentCyan) {
                    chromaSpec = chromaSpec.copy(edgeFeather = it)
                }
            }

            V9ProPanelTab.EXPORT -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    V9ExportResolution.values().forEach { res ->
                        PanelChip(res.label, exportCfg.resolution == res, accentCyan) {
                            exportCfg = exportCfg.copy(resolution = res)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    V9ExportContainer.values().forEach { c ->
                        PanelChip(c.name, exportCfg.container == c, accentCyan) {
                            exportCfg = exportCfg.copy(container = c)
                        }
                    }
                    V9VideoCodec.values().forEach { vc ->
                        PanelChip(vc.name, exportCfg.codec == vc, accentCyan) {
                            exportCfg = exportCfg.copy(codec = vc)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    V9SocialPreset.values().forEach { sp ->
                        PanelChip(sp.label, false, accentCyan) {
                            val res = when {
                                sp.height <= 720 -> V9ExportResolution.P720
                                sp.height <= 1080 -> V9ExportResolution.P1080
                                else -> V9ExportResolution.P1080
                            }
                            exportCfg = exportCfg.copy(resolution = res, fps = sp.fps)
                            onApplyExportPreset(exportCfg)
                            onToast("Preset: ${sp.label}")
                        }
                    }
                }
                val estMb = String.format(Locale.US, "%.1f", exportCfg.estimateFileSizeMb(durationMs))
                Text(
                    text = "Est. size: ~${estMb} MB (${exportCfg.resolution.label}, ${exportCfg.fps}fps, ${exportCfg.videoBitrateMbps} Mbps)",
                    color = accentCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun PanelChip(label: String, selected: Boolean, accentCyan: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) accentCyan else Color(0xFF232632))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color(0xFFE2E8F0),
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun PanelSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accentCyan: Color,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(62.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = accentCyan, activeTrackColor = accentCyan),
            modifier = Modifier.weight(1f).height(24.dp)
        )
    }
}
