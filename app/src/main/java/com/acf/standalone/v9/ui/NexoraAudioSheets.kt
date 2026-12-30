package com.acf.standalone.v9.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun NexoraAudioTrackRow(
    audioClips: List<EditorAudioClip>,
    selectedAudioClipId: String?,
    audioTrackMuted: Boolean,
    audioTrackSolo: Boolean,
    audioTrackLocked: Boolean,
    pxPerSec: Float,
    totalTimelineDp: Float,
    waveforms: Map<String, List<Float>>,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit,
    onToggleLock: () -> Unit,
    onAddAudioClick: () -> Unit,
    onSelectAudioClip: (String?) -> Unit,
    onDragStart: () -> Unit,
    onMoveAudioClip: (id: String, deltaMs: Long) -> Unit,
    onTrimAudioStart: (id: String, deltaMs: Long) -> Unit,
    onTrimAudioEnd: (id: String, deltaMs: Long) -> Unit
) {
    val density = LocalDensity.current
    val cyanWave = Color(0xFF22D3EE)
    val surface = Color(0xFF141824)

    Row(verticalAlignment = Alignment.CenterVertically) {
        // Left Audio Track Header (♪ + M / S / L) sitting left of 00:00
        Box(
            modifier = Modifier
                .offset(x = (-62).dp)
                .width(54.dp)
                .height(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (audioTrackMuted) Color(0xFF3F1D24) else surface)
                .border(
                    1.dp,
                    when {
                        audioTrackSolo -> Color(0xFFF59E0B)
                        audioTrackLocked -> Color(0xFFEC4899)
                        else -> Color(0xFF273043)
                    },
                    RoundedCornerShape(8.dp)
                )
                .padding(3.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("♪", color = cyanWave, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "M",
                        color = if (audioTrackMuted) Color(0xFFEF4444) else Color(0xFF94A3B8),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onToggleMute)
                    )
                    Text(
                        "S",
                        color = if (audioTrackSolo) Color(0xFFF59E0B) else Color(0xFF94A3B8),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onToggleSolo)
                    )
                    Text(
                        if (audioTrackLocked) "🔒" else "L",
                        color = if (audioTrackLocked) Color(0xFFEC4899) else Color(0xFF94A3B8),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onToggleLock)
                    )
                }
            }
        }

        // Audio Track Canvas
        Box(
            modifier = Modifier
                .offset(x = (-54).dp)
                .width(totalTimelineDp.dp + 120.dp)
                .height(44.dp)
        ) {
            if (audioClips.isEmpty()) {
                // "+ Add audio" empty strip matching PDF page 1
                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(38.dp)
                        .align(Alignment.CenterStart)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF171C28))
                        .border(1.dp, Color(0xFF273043), RoundedCornerShape(8.dp))
                        .clickable(onClick = onAddAudioClick)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text("+ Add audio", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                audioClips.forEach { clip ->
                    val startX = ((clip.startTimelineMs / 1000f) * pxPerSec).coerceAtLeast(0f)
                    val clipW = ((clip.timelineDurationMs / 1000f) * pxPerSec).coerceAtLeast(48f)
                    val isSelected = clip.id == selectedAudioClipId
                    val peaks = waveforms[clip.uri.toString()].orEmpty()
                    val bgTint = when (clip.kind) {
                        AudioTrackKind.VOICEOVER -> Color(0xFF0F3D3E)
                        AudioTrackKind.EXTRACTED -> Color(0xFF0C3547)
                        AudioTrackKind.MUSIC -> Color(0xFF0E2F44)
                    }

                    Box(
                        modifier = Modifier
                            .offset(x = startX.dp)
                            .width(clipW.dp)
                            .height(42.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(bgTint)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color.White else cyanWave.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable {
                                onSelectAudioClip(if (isSelected) null else clip.id)
                            }
                            .pointerInput(clip.id, audioTrackLocked, pxPerSec) {
                                if (!audioTrackLocked) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { onDragStart() },
                                        onHorizontalDrag = { _, dragAmount ->
                                            val deltaMs = ((dragAmount / density.density) / pxPerSec * 1000f).toLong()
                                            onMoveAudioClip(clip.id, deltaMs)
                                        }
                                    )
                                }
                            }
                    ) {
                        // Cyan Mirrored Waveform Canvas (PDF page 9)
                        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 4.dp)) {
                            val midY = size.height / 2f
                            val count = (size.width / 4.5f).toInt().coerceIn(8, 220)
                            val barW = size.width / count
                            for (i in 0 until count) {
                                val amp = if (peaks.isNotEmpty()) {
                                    peaks[(i * peaks.size) / count]
                                } else {
                                    0.35f
                                }
                                val halfH = (amp * midY * 0.92f).coerceAtLeast(2f)
                                val x = i * barW + barW * 0.5f
                                drawLine(
                                    color = if (clip.muted || audioTrackMuted) Color(0xFF64748B) else cyanWave,
                                    start = Offset(x, midY - halfH),
                                    end = Offset(x, midY + halfH),
                                    strokeWidth = (barW * 0.55f).coerceIn(1.5f, 3.5f)
                                )
                            }
                        }

                        // Label + Fade/Loop badge
                        Text(
                            text = "${clip.kind.badge}: ${clip.label}${if (clip.loop) " 🔁" else ""}",
                            color = Color.White,
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )

                        // Yellow Beat Markers
                        clip.beatMarkersMs.forEach { beatMs ->
                            val bx = ((beatMs / 1000f) * pxPerSec).coerceIn(4f, clipW - 8f)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .offset(x = bx.dp, y = (-2).dp)
                                    .size(6.5.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFACC15))
                                    .border(0.75.dp, Color.Black.copy(alpha = 0.75f), CircleShape)
                            )
                        }

                        // Left & Right Trim Handles when selected & unlocked
                        if (isSelected && !audioTrackLocked) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .width(10.dp)
                                    .fillMaxHeight()
                                    .background(Color.White)
                                    .pointerInput(clip.id, pxPerSec) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { onDragStart() },
                                            onHorizontalDrag = { _, dragAmount ->
                                                val deltaMs = ((dragAmount / density.density) / pxPerSec * 1000f * clip.speed).toLong()
                                                onTrimAudioStart(clip.id, deltaMs)
                                            }
                                        )
                                    }
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .width(10.dp)
                                    .fillMaxHeight()
                                    .background(Color.White)
                                    .pointerInput(clip.id, pxPerSec) {
                                        detectHorizontalDragGestures(
                                            onDragStart = { onDragStart() },
                                            onHorizontalDrag = { _, dragAmount ->
                                                val deltaMs = ((dragAmount / density.density) / pxPerSec * 1000f * clip.speed).toLong()
                                                onTrimAudioEnd(clip.id, deltaMs)
                                            }
                                        )
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NexoraAudioAndMarkerSubSheets(
    activeSheet: EditorSubSheet,
    selectedAudio: EditorAudioClip?,
    markers: List<TimelineMarker>,
    playheadMs: Long,
    isRecordingVoice: Boolean,
    voiceRecordSec: Int,
    onCloseSheet: () -> Unit,
    onUpdateAudio: (EditorAudioClip) -> Unit,
    onAutoDetectBeats: () -> Unit,
    onToggleManualBeat: () -> Unit,
    onToggleRecordVoice: () -> Unit,
    onAddMarker: () -> Unit,
    onJumpToMarker: (Long) -> Unit,
    onDeleteMarker: (String) -> Unit,
    onDetectSilence: (() -> Unit)? = null,
    onDragStart: () -> Unit = {}
) {
    val cyan = Color(0xFF22D3EE)
    when (activeSheet) {
        EditorSubSheet.AUDIO_VOLUME -> {
            val a = selectedAudio ?: return
            var undoPushed by remember(a.id) { mutableStateOf(false) }
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Audio Gain: ${(a.volume * 100).toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                }
                Slider(
                    value = a.volume,
                    onValueChange = {
                        if (!undoPushed) { onDragStart(); undoPushed = true }
                        onUpdateAudio(a.copy(volume = it, muted = it == 0f))
                    },
                    onValueChangeFinished = { undoPushed = false },
                    valueRange = 0f..2f
                )
            }
        }

        EditorSubSheet.AUDIO_FADE -> {
            val a = selectedAudio ?: return
            val maxFade = (a.timelineDurationMs / 2L).coerceIn(100L, 5000L).toFloat()
            var fadeInUndo by remember(a.id) { mutableStateOf(false) }
            var fadeOutUndo by remember(a.id) { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Fade In: ${String.format(java.util.Locale.US, "%.1f", a.fadeInMs / 1000f)}s · Fade Out: ${String.format(java.util.Locale.US, "%.1f", a.fadeOutMs / 1000f)}s",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                }
                Slider(
                    value = a.fadeInMs.toFloat().coerceIn(0f, maxFade),
                    onValueChange = {
                        if (!fadeInUndo) { onDragStart(); fadeInUndo = true }
                        onUpdateAudio(a.copy(fadeInMs = it.toLong()))
                    },
                    onValueChangeFinished = { fadeInUndo = false },
                    valueRange = 0f..maxFade
                )
                Slider(
                    value = a.fadeOutMs.toFloat().coerceIn(0f, maxFade),
                    onValueChange = {
                        if (!fadeOutUndo) { onDragStart(); fadeOutUndo = true }
                        onUpdateAudio(a.copy(fadeOutMs = it.toLong()))
                    },
                    onValueChangeFinished = { fadeOutUndo = false },
                    valueRange = 0f..maxFade
                )
            }
        }

        EditorSubSheet.AUDIO_SPEED -> {
            val a = selectedAudio ?: return
            var undoPushed by remember(a.id) { mutableStateOf(false) }
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Audio Speed: ${String.format(java.util.Locale.US, "%.2f", a.speed)}x", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                }
                Slider(
                    value = a.speed,
                    onValueChange = {
                        if (!undoPushed) { onDragStart(); undoPushed = true }
                        onUpdateAudio(a.copy(speed = it))
                    },
                    onValueChangeFinished = { undoPushed = false },
                    valueRange = 0.5f..2f
                )
            }
        }

        EditorSubSheet.AUDIO_BEATS -> {
            val a = selectedAudio ?: return
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Beats (${a.beatMarkersMs.size})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet).padding(horizontal = 4.dp))
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0E7490))
                            .clickable(onClick = onAutoDetectBeats)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("⚡ Auto Beats", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (onDetectSilence != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF4C1D95))
                                .clickable(onClick = onDetectSilence)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("🔇 Silence", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF334155))
                            .clickable(onClick = onToggleManualBeat)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("+ Beat Here", color = Color(0xFFFACC15), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        EditorSubSheet.VOICEOVER_RECORD -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        if (isRecordingVoice) "Recording Voiceover... ${voiceRecordSec}s" else "Tap mic to record at ${formatTimecode(playheadMs)}",
                        color = if (isRecordingVoice) Color(0xFFF43F5E) else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text("Saves directly to Audio Track", color = Color(0xFF94A3B8), fontSize = 10.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isRecordingVoice) Color(0xFFEF4444) else Color(0xFF1E293B))
                            .border(2.dp, Color(0xFFEF4444), CircleShape)
                            .clickable(onClick = onToggleRecordVoice),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(if (isRecordingVoice) "■" else "🎙", color = Color.White, fontSize = 15.sp)
                    }
                    Text("Close", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                }
            }
        }

        EditorSubSheet.MARKERS -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Timeline Markers (${markers.size})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("+ Add @ ${formatTimecode(playheadMs)}", color = Color(0xFFFACC15), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onAddMarker))
                        Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                    }
                }
                if (markers.isEmpty()) {
                    Text("Koi marker nahi hai. Playhead rakh kar '+ Add' dabao.", color = Color(0xFF94A3B8), fontSize = 11.sp)
                } else {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        markers.forEach { m ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1E293B))
                                    .clickable { onJumpToMarker(m.timeMs) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("🚩 ${formatTimecode(m.timeMs)}", color = Color.White, fontSize = 10.sp)
                                Text("✕", color = Color(0xFFEF4444), fontSize = 10.sp, modifier = Modifier.clickable { onDeleteMarker(m.id) })
                            }
                        }
                    }
                }
            }
        }

        else -> {}
    }
}
