package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.*

@Composable
fun NexoraProAudioDialog(
    initialTab: String = "SFX",
    audioEq: NexoraAudioEqState,
    sfxClips: List<NexoraSfxClip>,
    playheadMs: Long,
    onAudioEqChange: (NexoraAudioEqState) -> Unit,
    onAddSfxClip: (SfxCatalogEntry) -> Unit,
    onDeleteSfxClip: (String) -> Unit,
    onClearAllSfx: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    val accent = Color(0xFF00E5FF)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF12151F),
        titleContentColor = Color.White,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pro Audio Studio", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("SFX" to "🎛 SFX (${sfxClips.size})", "EQ" to "🎚 EQ & Gate").forEach { (id, lbl) ->
                        val sel = activeTab == id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) accent else Color(0xFF1E2230))
                                .clickable { activeTab = id }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(lbl, color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 390.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (activeTab == "SFX") {
                    Text(
                        "Tap ▶ to preview or + Add at playhead (${String.format("%.1fs", playheadMs / 1000f)})",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                    NexoraSfxSynthesizer.catalog.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF1A1E2B))
                                        .border(1.dp, Color(0xFF2B3145), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 8.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f).clickable {
                                            NexoraSfxSynthesizer.previewSfx(context, item.id)
                                        }
                                    ) {
                                        Text(item.icon, fontSize = 15.sp)
                                        Column {
                                            Text(item.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Text("▶ ${item.durationMs}ms", color = accent, fontSize = 9.sp)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(accent)
                                            .clickable { onAddSfxClip(item) }
                                            .padding(horizontal = 7.dp, vertical = 4.dp)
                                    ) {
                                        Text("+", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                        }
                    }

                    if (sfxClips.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Timeline SFX (${sfxClips.size})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "Clear all",
                                color = Color(0xFFF87171),
                                fontSize = 11.sp,
                                modifier = Modifier.clickable { onClearAllSfx() }.padding(4.dp)
                            )
                        }
                        sfxClips.sortedBy { it.startMs }.forEach { clip ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1A1E2B))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(clip.label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "At ${String.format("%.1fs", clip.startMs / 1000f)} • ${clip.durationMs}ms",
                                        color = Color(0xFF94A3B8),
                                        fontSize = 10.sp
                                    )
                                }
                                Text(
                                    "🗑",
                                    fontSize = 15.sp,
                                    modifier = Modifier.clickable { onDeleteSfxClip(clip.id) }.padding(4.dp)
                                )
                            }
                        }
                    }
                } else {
                    Text("Presets", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val labels = mapOf(
                            "flat" to "Flat",
                            "bass" to "Bass Boost",
                            "vocal" to "Vocal Clear",
                            "podcast" to "Podcast",
                            "cinema" to "Cinema",
                            "phone" to "Telephone"
                        )
                        NexoraAudioEqState.presets.forEach { (id, preset) ->
                            val sel = audioEq.presetId == id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (sel) accent else Color(0xFF1E2230))
                                    .clickable { onAudioEqChange(preset) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(labels[id] ?: id, color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    EqBandSlider("Bass (Low)", audioEq.bassDb, -10f..10f, "${audioEq.bassDb.toInt()} dB") {
                        onAudioEqChange(audioEq.copy(bassDb = it, presetId = "custom"))
                    }
                    EqBandSlider("Mid (Voice)", audioEq.midDb, -10f..10f, "${audioEq.midDb.toInt()} dB") {
                        onAudioEqChange(audioEq.copy(midDb = it, presetId = "custom"))
                    }
                    EqBandSlider("Treble (Air)", audioEq.trebleDb, -10f..10f, "${audioEq.trebleDb.toInt()} dB") {
                        onAudioEqChange(audioEq.copy(trebleDb = it, presetId = "custom"))
                    }
                    EqBandSlider("Noise Gate", audioEq.noiseGate, 0f..1f, "${(audioEq.noiseGate * 100).toInt()}%") {
                        onAudioEqChange(audioEq.copy(noiseGate = it, presetId = "custom"))
                    }
                }
            }
        },
        dismissButton = {
            if (activeTab == "EQ") {
                TextButton(onClick = { onAudioEqChange(NexoraAudioEqState()) }) {
                    Text("Reset EQ", color = Color(0xFF94A3B8))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun EqBandSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Text(valueLabel, color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFF00E5FF),
                activeTrackColor = Color(0xFF00E5FF),
                inactiveTrackColor = Color(0xFF2B3145)
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}
