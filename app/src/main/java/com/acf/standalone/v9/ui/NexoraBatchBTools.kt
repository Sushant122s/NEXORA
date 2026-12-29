package com.acf.standalone.v9.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID

// --- 1. Track Manager ---
data class NexoraTrackMeta(
    val id: String,
    val name: String,
    val colorArgb: Long,
    val hidden: Boolean = false,
    val locked: Boolean = false,
    val heightDp: Int = 44
)

fun defaultTrackMetas(): List<NexoraTrackMeta> = listOf(
    NexoraTrackMeta("video_main", "Main Video", 0xFF334155L, heightDp = 52),
    NexoraTrackMeta("audio_main", "Audio", 0xFF22D3EEL, heightDp = 44),
    NexoraTrackMeta("text_main", "Text / SRT", 0xFFF97316L, heightDp = 34),
    NexoraTrackMeta("fx_main", "Effects", 0xFF8B5CF6L, heightDp = 34),
    NexoraTrackMeta("overlay_main", "Overlay PIP", 0xFF14B8A6L, heightDp = 34)
)

// --- 2. Pro NLE Operations ---
object NexoraNleOps {

    fun slipWindow(trimStartMs: Long, trimEndMs: Long, sourceDurationMs: Long, deltaMs: Long): Pair<Long, Long> {
        val span = trimEndMs - trimStartMs
        val maxStart = (sourceDurationMs - span).coerceAtLeast(0L)
        val nextStart = (trimStartMs + deltaMs).coerceIn(0L, maxStart)
        return nextStart to (nextStart + span)
    }

    fun rollWindow(
        leftStartMs: Long, leftEndMs: Long, leftSourceDurMs: Long,
        rightStartMs: Long, rightEndMs: Long,
        deltaMs: Long
    ): Pair<Long, Long> {
        val minDelta = maxOf(leftStartMs + 300L - leftEndMs, -rightStartMs)
        val maxDelta = minOf(leftSourceDurMs - leftEndMs, rightEndMs - 300L - rightStartMs)
        val applied = deltaMs.coerceIn(minDelta, maxOf(minDelta, maxDelta))
        return (leftEndMs + applied) to (rightStartMs + applied)
    }

    fun packGapOffsets(items: List<Pair<Long, Long>>): List<Long> {
        var cursor = 0L
        return items.sortedBy { it.first }.map { (_, dur) ->
            val start = cursor
            cursor += dur
            start
        }
    }

    fun rippleShiftStart(startMs: Long, cutStartMs: Long, removedDurMs: Long): Long {
        return if (startMs >= cutStartMs + removedDurMs) (startMs - removedDurMs).coerceAtLeast(0L) else startMs
    }

    /**
     * Slip Edit: shifts source in/out window without changing clip duration on timeline.
     */
    fun slipClip(clip: EditorClip, deltaMs: Long): EditorClip {
        val (ns, ne) = slipWindow(clip.trimStartMs, clip.trimEndMs, clip.sourceDurationMs, deltaMs)
        return clip.copy(trimStartMs = ns, trimEndMs = ne)
    }

    /**
     * Roll Edit: moves edit cut between clips[index] and clips[index + 1].
     */
    fun rollEdit(clips: List<EditorClip>, cutIndex: Int, deltaMs: Long): List<EditorClip> {
        if (cutIndex < 0 || cutIndex >= clips.lastIndex) return clips
        val left = clips[cutIndex]
        val right = clips[cutIndex + 1]
        if (left.isFreezeFrame || right.isFreezeFrame) return clips

        val (nextLeftEnd, nextRightStart) = rollWindow(
            left.trimStartMs, left.trimEndMs, left.sourceDurationMs,
            right.trimStartMs, right.trimEndMs, deltaMs
        )

        val out = clips.toMutableList()
        out[cutIndex] = left.copy(trimEndMs = nextLeftEnd)
        out[cutIndex + 1] = right.copy(trimStartMs = nextRightStart)
        return out
    }

    /**
     * Slide Edit: moves audio/layer clip horizontally without trimming.
     */
    fun slideAudioClip(clip: EditorAudioClip, deltaMs: Long): EditorAudioClip {
        return clip.copy(startTimelineMs = (clip.startTimelineMs + deltaMs).coerceAtLeast(0L))
    }

    /**
     * Close Gaps: packs all audio clips end-to-end starting at 0ms.
     */
    fun closeAudioGaps(clips: List<EditorAudioClip>): List<EditorAudioClip> {
        val sorted = clips.sortedBy { it.startTimelineMs }
        val starts = packGapOffsets(sorted.map { it.startTimelineMs to it.timelineDurationMs })
        return sorted.mapIndexed { idx, c -> c.copy(startTimelineMs = starts[idx]) }
    }

    /**
     * Ripple Delete: removes selected video clip and shifts subsequent audio clips left.
     */
    fun rippleDeleteVideo(
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip>,
        clipId: String
    ): Pair<List<EditorClip>, List<EditorAudioClip>> {
        if (clips.isEmpty()) return clips to audioClips
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return clips to audioClips
        val removedDur = clips[idx].timelineDurationMs
        val cutStart = clips.take(idx).sumOf { it.timelineDurationMs }
        val newClips = clips.filterNot { it.id == clipId }
        val newAudio = audioClips.map { a ->
            a.copy(startTimelineMs = rippleShiftStart(a.startTimelineMs, cutStart, removedDur))
        }
        return newClips to newAudio
    }
}

// --- 3. Stickers & Freehand Draw Models ---
data class NexoraStickerItem(
    val id: String = UUID.randomUUID().toString(),
    val glyph: String,
    val startTimelineMs: Long,
    val durationMs: Long = 3000L,
    val xNorm: Float = 0f,
    val yNorm: Float = 0f,
    val scale: Float = 1f
)

data class NexoraDrawStroke(
    val id: String = UUID.randomUUID().toString(),
    val colorArgb: Long = 0xFF22D3EEL,
    val strokeWidth: Float = 8f,
    val points: List<Offset> = emptyList()
)

val nexoraStickerCatalog = listOf("🔥", "✨", "❤️", "😂", "🎬", "⚡", "👑", "💯", "🎵", "⭐", "🚀", "💥", "➡️", "⬆️", "✅", "❗")

val nexoraTextTemplates = listOf(
    "Title" to (30f to 0xFFFFFFFFL),
    "Neon" to (24f to 0xFF22D3EEL),
    "Gold" to (24f to 0xFFFACC15L),
    "Cinema" to (20f to 0xFFE2E8F0L),
    "Alert" to (22f to 0xFFF43F5EL)
)

@Composable
fun NexoraStickerAndDrawPreviewOverlay(
    playheadMs: Long,
    stickers: List<NexoraStickerItem>,
    strokes: List<NexoraDrawStroke>,
    drawModeEnabled: Boolean,
    activeBrushColor: Long,
    activeBrushWidth: Float,
    onDragSticker: (id: String, dxNorm: Float, dyNorm: Float) -> Unit,
    onAddStroke: (NexoraDrawStroke) -> Unit
) {
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Stickers Layer
        stickers.filter { playheadMs in it.startTimelineMs..(it.startTimelineMs + it.durationMs) }.forEach { st ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = maxWidth * st.xNorm, y = maxHeight * st.yNorm)
                    .pointerInput(st.id) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            onDragSticker(st.id, drag.x / boxW, drag.y / boxH)
                        }
                    }
            ) {
                Text(st.glyph, fontSize = (36f * st.scale).sp)
            }
        }

        // Draw / Doodle Canvas
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (drawModeEnabled) {
                        Modifier.pointerInput(activeBrushColor, activeBrushWidth) {
                            detectDragGestures(
                                onDragStart = { start -> currentPoints = listOf(start) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentPoints = currentPoints + change.position
                                },
                                onDragEnd = {
                                    if (currentPoints.size > 1) {
                                        onAddStroke(
                                            NexoraDrawStroke(
                                                colorArgb = activeBrushColor,
                                                strokeWidth = activeBrushWidth,
                                                points = currentPoints
                                            )
                                        )
                                    }
                                    currentPoints = emptyList()
                                }
                            )
                        }
                    } else Modifier
                )
        ) {
            fun drawOne(pts: List<Offset>, color: Color, width: Float) {
                if (pts.size < 2) return
                val path = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
                }
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            strokes.forEach { st -> drawOne(st.points, Color(st.colorArgb), st.strokeWidth) }
            if (currentPoints.size > 1) drawOne(currentPoints, Color(activeBrushColor), activeBrushWidth)
        }
    }
}

@Composable
fun NexoraBatchBPanel(
    tab: String,
    tracks: List<NexoraTrackMeta>,
    onUpdateTracks: (List<NexoraTrackMeta>) -> Unit,
    onNleAction: (String) -> Unit,
    onAddSticker: (String) -> Unit,
    brushColor: Long,
    brushWidth: Float,
    onBrushColor: (Long) -> Unit,
    onBrushWidth: (Float) -> Unit,
    onUndoStroke: () -> Unit,
    onClearStrokes: () -> Unit,
    selectedText: EditorTextItem?,
    onUpdateText: (EditorTextItem) -> Unit,
    onClose: () -> Unit
) {
    val cyan = Color(0xFF22D3EE)
    val purple = Color(0xFF8B5CF6)
    val orange = Color(0xFFF97316)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF141824))
            .border(0.5.dp, Color(0xFF273043))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(tab, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClose))
        }

        when (tab) {
            "Tracks" -> {
                var renamingId by remember { mutableStateOf<String?>(null) }
                val palette = listOf(0xFF334155L, 0xFF22D3EEL, 0xFFF97316L, 0xFF8B5CF6L, 0xFF14B8A6L, 0xFFEF4444L)
                tracks.forEachIndexed { idx, tr ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1E2433))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(tr.colorArgb))
                                    .clickable {
                                        val nextCol = palette[(palette.indexOf(tr.colorArgb) + 1) % palette.size]
                                        onUpdateTracks(tracks.map { if (it.id == tr.id) it.copy(colorArgb = nextCol) else it })
                                    }
                            )
                            Text(
                                tr.name,
                                color = if (tr.hidden) Color(0xFF64748B) else Color.White,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable { renamingId = if (renamingId == tr.id) null else tr.id }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (tr.hidden) "🚫" else "👁", fontSize = 12.sp, modifier = Modifier.clickable {
                                onUpdateTracks(tracks.map { if (it.id == tr.id) it.copy(hidden = !it.hidden) else it })
                            })
                            Text(if (tr.locked) "🔒" else "🔓", fontSize = 12.sp, modifier = Modifier.clickable {
                                onUpdateTracks(tracks.map { if (it.id == tr.id) it.copy(locked = !it.locked) else it })
                            })
                            Text("${tr.heightDp}dp", color = cyan, fontSize = 10.sp, modifier = Modifier.clickable {
                                val nextH = when (tr.heightDp) { 34 -> 44; 44 -> 58; else -> 34 }
                                onUpdateTracks(tracks.map { if (it.id == tr.id) it.copy(heightDp = nextH) else it })
                            })
                            if (idx > 0) {
                                Text("↑", color = Color.White, fontSize = 12.sp, modifier = Modifier.clickable {
                                    val m = tracks.toMutableList()
                                    val tmp = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = tmp
                                    onUpdateTracks(m)
                                })
                            }
                        }
                    }
                    if (renamingId == tr.id) {
                        OutlinedTextField(
                            value = tr.name,
                            onValueChange = { nv -> onUpdateTracks(tracks.map { if (it.id == tr.id) it.copy(name = nv) else it }) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = cyan)
                        )
                    }
                }
            }

            "NLE" -> {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Ripple Del", "Lift", "Extract", "Close Gaps", "Slip -0.5s", "Slip +0.5s", "Roll -0.3s", "Roll +0.3s").forEach { action ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E2433))
                                .clickable { onNleAction(action) }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) { Text(action, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }

            "Stickers" -> {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    nexoraStickerCatalog.forEach { glyph ->
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF1E2433))
                                .clickable { onAddSticker(glyph) },
                            contentAlignment = Alignment.Center
                        ) { Text(glyph, fontSize = 22.sp) }
                    }
                }
            }

            "Draw" -> {
                val colors = listOf(0xFF22D3EEL, 0xFFF43F5EL, 0xFFFACC15L, 0xFFFFFFFFL, 0xFFA855F7L, 0xFF10B981L)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colors.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (brushColor == argb) 2.dp else 0.dp, Color.White, CircleShape)
                                    .clickable { onBrushColor(argb) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Undo", color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onUndoStroke))
                        Text("Clear", color = Color(0xFFEF4444), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onClearStrokes))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Brush ${brushWidth.toInt()}px", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(66.dp))
                    Slider(value = brushWidth, onValueChange = onBrushWidth, valueRange = 3f..26f, modifier = Modifier.weight(1f))
                }
            }

            "Text Templates" -> {
                val t = selectedText
                if (t == null) {
                    Text("Pehle ek Text clip select karo ya '+ Add text' dabao.", color = Color(0xFF94A3B8), fontSize = 11.sp)
                } else {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        nexoraTextTemplates.forEach { (name, pair) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1E2433))
                                    .border(1.dp, orange, RoundedCornerShape(8.dp))
                                    .clickable { onUpdateText(t.copy(fontSizeSp = pair.first, colorArgb = pair.second, bold = true)) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) { Text(name, color = Color(pair.second), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}
