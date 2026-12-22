package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class NexoraSmartAdjustPreset(
    val id: String, val label: String,
    val brightness: Float = 0f, val contrast: Float = 1f, val saturation: Float = 1f,
    val exposure: Float = 0f, val warmth: Float = 0f, val tint: Float = 0f,
    val highlights: Float = 0f, val shadows: Float = 0f, val sharpness: Float = 0f,
    val vignette: Float = 0f, val whites: Float = 0f, val blacks: Float = 0f,
    val fade: Float = 0f, val filmGrain: Float = 0f, val dreamyGlow: Float = 0f
)

val NEXORA_SMART_ADJUST_PRESETS = listOf(
    NexoraSmartAdjustPreset("auto", "✨ Auto", 0.04f, 1.12f, 1.14f, 0.04f, 0f, 0f, -0.06f, 0.12f, 0.22f, 0f, 0.06f, -0.04f),
    NexoraSmartAdjustPreset("natural", "Natural", 0.02f, 1.06f, 1.06f, 0f, 0.04f, 0f, -0.05f, 0.08f, 0.12f),
    NexoraSmartAdjustPreset("vivid", "Vivid", 0f, 1.18f, 1.32f, 0.05f, 0f, 0f, -0.04f, 0.06f, 0.28f, 0f, 0.08f, -0.06f),
    NexoraSmartAdjustPreset("film", "Film", 0f, 1.08f, 0.88f, 0f, 0.12f, 0f, 0f, 0.10f, 0f, 0.28f, 0f, 0f, 0.22f, 0.34f, 0.12f),
    NexoraSmartAdjustPreset("bw", "B&W", 0f, 1.24f, 0f, 0f, 0f, 0f, 0.06f, -0.08f, 0.26f, 0.22f, 0f, 0f, 0f, 0.20f, 0f),
    NexoraSmartAdjustPreset("warm", "Warm", 0.03f, 1.10f, 1.10f, 0f, 0.22f, 0.04f, 0f, 0.08f, 0f, 0f, 0f, 0f, 0f, 0f, 0.18f),
    NexoraSmartAdjustPreset("cool", "Cool", 0f, 1.14f, 0.94f, 0f, -0.20f, -0.06f, -0.04f, 0f, 0f, 0.18f, 0f, -0.08f)
)

@Composable
fun NexoraSmartAdjustPresetsRow(
    activePresetId: String,
    previewThumb: android.graphics.Bitmap? = null,
    onSelect: (NexoraSmartAdjustPreset) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NEXORA_SMART_ADJUST_PRESETS.forEach { preset ->
            val selected = activePresetId == preset.id
            val filter = buildNexoraPreviewColorFilter(
                brightness = preset.brightness + preset.exposure * 0.6f,
                contrast = preset.contrast,
                saturation = preset.saturation,
                warmth = preset.warmth,
                tint = preset.tint
            )
            NexoraMiniThumbCard(
                thumb = previewThumb,
                label = preset.label,
                selected = selected,
                colorFilter = filter,
                modifier = Modifier.width(62.dp),
                onClick = { onSelect(preset) }
            )
        }
    }
}

@Composable
fun NexoraSingleParamResetButton(isModified: Boolean, onReset: () -> Unit) {
    if (!isModified) return
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF232631))
            .border(1.dp, Color(0xFF3A4054), RoundedCornerShape(10.dp))
            .clickable { onReset() }
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("↺ Reset", color = Color(0xFF00E5FF), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}
