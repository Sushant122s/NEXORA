package com.acf.standalone.v9.timeline

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.theme.StudioColors
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.ui.EditorAudioClip
import com.acf.standalone.v9.ui.EditorClip
import com.acf.standalone.v9.ui.EditorEffectItem
import com.acf.standalone.v9.ui.EditorOverlayItem
import com.acf.standalone.v9.ui.EditorTextItem
import com.acf.standalone.v9.ui.NexoraAudioTrackRow
import com.acf.standalone.v9.ui.NexoraFrameTimebase
import com.acf.standalone.v9.ui.NexoraGenericLayerTrackRow
import com.acf.standalone.v9.ui.NexoraTheme
import com.acf.standalone.v9.ui.TimelineMarker
import com.acf.standalone.v9.ui.TransitionType
import com.acf.standalone.v9.ui.formatTimecode
import kotlin.math.abs

/**
 * TASK-0016: Canonical Professional Multi-Track NLE Timeline Workspace.
 * Replaces the legacy inline `NexoraTimelineSection` inside `NexoraEditorScreen.kt`.
 *
 * All professional editing operations (Roll, Slip, Slide, Lift, Extract, Gap insert/close,
 * Multi-Select, Group/Ungroup, Reorder, Edit-Point Nav, In/Out Loop Range) execute
 * deterministically through [NexoraCanonicalTimelineBridge] -> [NexoraV9TimelineEngine].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NexoraProTimelineWorkspace(
    context: Context,
    surface: Color,
    purple: Color,
    orange: Color,
    projectFps: Int,
    timelineZoom: Float,
    timelineScroll: androidx.compose.foundation.ScrollState,
    timelineVScroll: androidx.compose.foundation.ScrollState,
    pxPerSec: Float,
    totalTimelineDp: Float,
    totalDurationMs: Long,
    playheadMs: Long,
    mainTrackMuted: Boolean,
    audioTrackMuted: Boolean,
    audioTrackSolo: Boolean,
    audioTrackLocked: Boolean,
    loopRangeEnabled: Boolean,
    inPointMs: Long?,
    outPointMs: Long?,
    clips: List<EditorClip>,
    activeClip: EditorClip?,
    selectedClipId: String?,
    audioClips: List<EditorAudioClip>,
    selectedAudioClipId: String?,
    textItems: List<EditorTextItem>,
    selectedTextId: String?,
    effectItems: List<EditorEffectItem>,
    selectedEffectId: String?,
    overlayItems: List<EditorOverlayItem>,
    selectedOverlayId: String?,
    markers: List<TimelineMarker>,
    thumbCache: Map<String, List<Bitmap>>,
    waveformCache: Map<String, List<Float>>,
    onTimelineZoom: (Float) -> Unit,
    onSeekTimelineTo: (Long) -> Unit,
    onPushUndo: () -> Unit,
    onClearAllSelection: () -> Unit,
    onToggleMainMute: () -> Unit,
    onCaptureCover: () -> Unit,
    onClips: (List<EditorClip>) -> Unit,
    onSelectedClipId: (String?) -> Unit,
    onOpenTransition: (Int) -> Unit,
    onAddVideo: () -> Unit,
    onToggleAudioMute: () -> Unit,
    onToggleAudioSolo: () -> Unit,
    onToggleAudioLock: () -> Unit,
    onAddAudio: () -> Unit,
    onAudioClips: (List<EditorAudioClip>) -> Unit,
    onSelectedAudioClipId: (String?) -> Unit,
    onAddText: () -> Unit,
    onTextItems: (List<EditorTextItem>) -> Unit,
    onSelectedTextId: (String?) -> Unit,
    onAddEffect: () -> Unit,
    onEffectItems: (List<EditorEffectItem>) -> Unit,
    onSelectedEffectId: (String?) -> Unit,
    onAddOverlay: () -> Unit,
    onOverlayItems: (List<EditorOverlayItem>) -> Unit,
    onSelectedOverlayId: (String?) -> Unit,
    onInPointChange: (Long?) -> Unit = {},
    onOutPointChange: (Long?) -> Unit = {},
    onToggleLoopRange: () -> Unit = {}
) {
    val cyan = NexoraTheme.AccentCyan
    val latestTimelineZoom by rememberUpdatedState(timelineZoom)
    val latestClips by rememberUpdatedState(clips)
    val latestAudioClips by rememberUpdatedState(audioClips)
    val latestTextItems by rememberUpdatedState(textItems)
    val latestEffectItems by rememberUpdatedState(effectItems)
    val latestOverlayItems by rememberUpdatedState(overlayItems)
    val density = LocalDensity.current

    var editMode by remember { mutableStateOf(TimelineEditMode.SELECT) }
    var showAdvancedTools by remember { mutableStateOf(false) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var multiSelectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var expanded by remember { mutableStateOf(false) }

    // Keep multi-select clean when clips are removed
    LaunchedEffect(clips) {
        val validIds = clips.map { it.id }.toSet()
        if (multiSelectedIds.any { it !in validIds }) {
            multiSelectedIds = multiSelectedIds.intersect(validIds)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A0D14))
    ) {
        // === CLEAN SIMPLE-FIRST HEADER BAR (Advanced NLE tools hidden by default) ===
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(Color(0xFF0E131E))
                .border(0.5.dp, NexoraTheme.BorderHairline)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (showAdvancedTools || editMode != TimelineEditMode.SELECT) {
                    "${editMode.badge} ${editMode.label} · ${NexoraFrameTimebase.formatFrameCounter(playheadMs, projectFps)}"
                } else {
                    "Timeline"
                },
                color = if (editMode != TimelineEditMode.SELECT) cyan else Color(0xFF94A3B8),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TimelineProChip(
                    label = if (showAdvancedTools) "Simple ▴" else "Advanced ▾",
                    highlighted = showAdvancedTools
                ) {
                    showAdvancedTools = !showAdvancedTools
                    if (!showAdvancedTools) {
                        editMode = TimelineEditMode.SELECT
                        multiSelectMode = false
                        multiSelectedIds = emptySet()
                    }
                }
                TimelineProChip(
                    label = if (expanded) "Collapse ▾" else "Expand ▴",
                    highlighted = expanded
                ) {
                    expanded = !expanded
                }
            }
        }

        // === EXPANDABLE ADVANCED NLE TOOLS STRIP (Preserves 100% of TASK-0016 engine power) ===
        if (showAdvancedTools) Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(Color(0xFF101521))
                .border(0.5.dp, NexoraTheme.BorderHairline)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Spacer(Modifier.width(6.dp))
            // FPS & Frame Timecode Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF192030))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    "${NexoraFrameTimebase.formatFrameCounter(playheadMs, projectFps)} · ${projectFps}fps",
                    color = cyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Edit Modes: Select | Roll | Slip | Slide
            TimelineEditMode.values().forEach { mode ->
                val active = editMode == mode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (active) cyan else Color(0xFF1A202E))
                        .clickable {
                            editMode = mode
                            Toast.makeText(
                                context,
                                when (mode) {
                                    TimelineEditMode.SELECT -> "Select/Trim mode"
                                    TimelineEditMode.ROLL -> "Roll mode: drag cut seams (keeps total duration)"
                                    TimelineEditMode.SLIP -> "Slip mode: drag clip body (shifts source range)"
                                    TimelineEditMode.SLIDE -> "Slide mode: drag clip body between neighbors"
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        "${mode.badge} ${mode.label}",
                        color = if (active) Color.Black else Color(0xFFCBD5E1),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Pro Operations: Lift | Extract | Close Gaps | +Gap
            TimelineProChip("Lift") {
                if (inPointMs != null && outPointMs != null && outPointMs > inPointMs) {
                    onPushUndo()
                    onClips(NexoraCanonicalTimelineBridge.liftRange(latestClips, inPointMs, outPointMs))
                    Toast.makeText(context, "Range lifted (gap preserved)", Toast.LENGTH_SHORT).show()
                } else {
                    val targetId = selectedClipId ?: activeClip?.id ?: return@TimelineProChip
                    onPushUndo()
                    onClips(NexoraCanonicalTimelineBridge.liftClip(latestClips, targetId))
                    onSelectedClipId(null)
                    Toast.makeText(context, "Clip lifted (gap preserved)", Toast.LENGTH_SHORT).show()
                }
            }
            TimelineProChip("Extract") {
                val targetId = selectedClipId ?: activeClip?.id ?: return@TimelineProChip
                val (nc, na) = NexoraCanonicalTimelineBridge.extractClip(latestClips, latestAudioClips, targetId, true)
                if (nc.size != latestClips.size) {
                    onPushUndo()
                    onClips(nc)
                    onAudioClips(na)
                    onSelectedClipId(null)
                    Toast.makeText(context, "Clip extracted & gap closed", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Cannot extract last or locked clip", Toast.LENGTH_SHORT).show()
                }
            }
            TimelineProChip("Close Gaps") {
                val nextV = NexoraCanonicalTimelineBridge.closeAllVideoGaps(latestClips)
                val nextA = NexoraCanonicalTimelineBridge.closeAllAudioGaps(latestAudioClips)
                onPushUndo()
                onClips(nextV)
                onAudioClips(nextA)
                Toast.makeText(context, "All gaps closed", Toast.LENGTH_SHORT).show()
            }
            TimelineProChip("+Gap 1s") {
                val idx = latestClips.indexOfFirst { it.id == (selectedClipId ?: activeClip?.id) }
                    .takeIf { it >= 0 } ?: latestClips.lastIndex
                onPushUndo()
                onClips(NexoraCanonicalTimelineBridge.insertGapAfter(latestClips, idx, 1000L))
                Toast.makeText(context, "Inserted 1s gap", Toast.LENGTH_SHORT).show()
            }

            // Multi-Selection & Grouping
            TimelineProChip(
                label = if (multiSelectedIds.isNotEmpty()) "Multi (${multiSelectedIds.size})" else "Multi",
                highlighted = multiSelectMode
            ) {
                multiSelectMode = !multiSelectMode
                if (!multiSelectMode) multiSelectedIds = emptySet()
            }
            if (multiSelectedIds.size >= 2) {
                TimelineProChip("Group", accent = purple) {
                    onPushUndo()
                    val (updated, gid) = NexoraCanonicalTimelineBridge.groupClips(latestClips, multiSelectedIds)
                    onClips(updated)
                    if (gid != null) Toast.makeText(context, "Grouped ${multiSelectedIds.size} clips", Toast.LENGTH_SHORT).show()
                }
                TimelineProChip("Dup Sel", accent = cyan) {
                    onPushUndo()
                    onClips(NexoraCanonicalTimelineBridge.batchDuplicateSelected(latestClips, multiSelectedIds))
                    multiSelectedIds = emptySet()
                }
                TimelineProChip("Del Sel", accent = Color(0xFFEF4444)) {
                    onPushUndo()
                    val next = NexoraCanonicalTimelineBridge.batchDeleteSelected(latestClips, multiSelectedIds)
                    onClips(next)
                    if (selectedClipId in multiSelectedIds || next.none { it.id == selectedClipId }) {
                        onSelectedClipId(next.firstOrNull()?.id)
                    }
                    multiSelectedIds = emptySet()
                }
            }

            // In / Out Range Loop Controls
            TimelineProChip("[I", highlighted = inPointMs != null) {
                onInPointChange(playheadMs)
                Toast.makeText(context, "In: ${formatTimecode(playheadMs)}", Toast.LENGTH_SHORT).show()
            }
            TimelineProChip("O]", highlighted = outPointMs != null) {
                onOutPointChange(playheadMs)
                Toast.makeText(context, "Out: ${formatTimecode(playheadMs)}", Toast.LENGTH_SHORT).show()
            }
            TimelineProChip("Loop", highlighted = loopRangeEnabled, accent = Color(0xFF10B981)) {
                onToggleLoopRange()
            }
            if (inPointMs != null || outPointMs != null) {
                TimelineProChip("Clr I/O") {
                    onInPointChange(null)
                    onOutPointChange(null)
                }
            }

            // Reorder & Edit-Point Navigation
            TimelineProChip("◀ Ord") {
                val id = selectedClipId ?: activeClip?.id ?: return@TimelineProChip
                val moved = NexoraCanonicalTimelineBridge.moveClipOrder(latestClips, id, -1)
                if (moved != latestClips) { onPushUndo(); onClips(moved) }
            }
            TimelineProChip("Ord ▶") {
                val id = selectedClipId ?: activeClip?.id ?: return@TimelineProChip
                val moved = NexoraCanonicalTimelineBridge.moveClipOrder(latestClips, id, 1)
                if (moved != latestClips) { onPushUndo(); onClips(moved) }
            }
            TimelineProChip("|◀") {
                onSeekTimelineTo(
                    NexoraCanonicalTimelineBridge.prevEditPointMs(playheadMs, latestClips, latestAudioClips, markers)
                )
            }
            TimelineProChip("▶|") {
                onSeekTimelineTo(
                    NexoraCanonicalTimelineBridge.nextEditPointMs(playheadMs, latestClips, latestAudioClips, markers, totalDurationMs)
                )
            }
            TimelineProChip("Fit") {
                val targetZoom = (320f / ((totalDurationMs.coerceAtLeast(1000L) / 1000f) * 56f)).coerceIn(0.35f, 4.0f)
                onTimelineZoom(targetZoom)
            }
            Spacer(Modifier.width(6.dp))
        }

        // === MULTI-TRACK TIMELINE CANVAS ===
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (expanded) 340.dp else 212.dp)
                .background(Color(0xFF0D1017))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        do {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            if (event.changes.count { it.pressed } >= 2) {
                                val z = event.calculateZoom()
                                if (abs(z - 1f) > 0.002f) {
                                    onTimelineZoom((latestTimelineZoom * z).coerceIn(0.35f, 6.0f))
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            val halfW = maxWidth / 2
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(timelineVScroll)
                    .horizontalScroll(timelineScroll)
                    .padding(horizontal = halfW, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // FPS-aware Time Ruler + In/Out Range Highlight + Beat/Named Markers
                Box(
                    modifier = Modifier
                        .width(totalTimelineDp.dp + 120.dp)
                        .height(24.dp)
                ) {
                    if (inPointMs != null && outPointMs != null && outPointMs > inPointMs) {
                        val rStart = ((inPointMs / 1000f) * pxPerSec).dp
                        val rWidth = (((outPointMs - inPointMs) / 1000f) * pxPerSec).coerceAtLeast(2f).dp
                        Box(
                            modifier = Modifier
                                .offset(x = rStart, y = 0.dp)
                                .width(rWidth)
                                .height(24.dp)
                                .background(Color(0xFF10B981).copy(alpha = 0.25f))
                                .border(0.75.dp, Color(0xFF10B981))
                        )
                    }
                    val totalSecs = (totalDurationMs / 1000L).toInt().coerceAtLeast(1)
                    val labelStep = when {
                        pxPerSec < 12f -> 15
                        pxPerSec < 18f -> 10
                        pxPerSec < 28f -> 5
                        pxPerSec < 42f -> 2
                        else -> 1
                    }
                    val showHalfTicks = pxPerSec >= 42f
                    val showFrames = pxPerSec >= 100f
                    for (s in 0..totalSecs) {
                        val xDp = (s * pxPerSec).dp
                        val showEndLabel = s == totalSecs && (s % labelStep == 0 || (s % labelStep) * pxPerSec >= 34f)
                        if (s % labelStep == 0 || showEndLabel) {
                            Text(
                                String.format(java.util.Locale.US, "%02d:%02d", s / 60, s % 60),
                                color = Color(0xFF94A3B8),
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.offset(x = xDp + 4.dp, y = 0.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = xDp, y = 17.dp)
                                    .width(1.dp)
                                    .height(7.dp)
                                    .background(Color(0xFF64748B))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .offset(x = xDp, y = 19.dp)
                                    .width(1.dp)
                                    .height(5.dp)
                                    .background(NexoraTheme.BorderHairline)
                            )
                        }
                        if (s < totalSecs && showFrames) {
                            val halfF = projectFps / 2
                            val fx = (s * pxPerSec + pxPerSec * 0.5f).dp
                            Text("${halfF}f", color = Color(0xFF475569), fontSize = 7.sp, lineHeight = 9.sp, modifier = Modifier.offset(x = fx + 2.dp, y = 2.dp))
                            Box(modifier = Modifier.offset(x = fx, y = 18.dp).width(1.dp).height(5.dp).background(NexoraTheme.BorderHairline))
                        } else if (s < totalSecs && showHalfTicks) {
                            Box(modifier = Modifier.offset(x = (s * pxPerSec + pxPerSec * 0.5f).dp, y = 19.dp).width(1.dp).height(4.dp).background(NexoraTheme.BorderHairline))
                        }
                    }
                    audioClips.forEach { ac ->
                        ac.beatMarkersMs.forEach { localBeatMs ->
                            val absMs = ac.startTimelineMs + localBeatMs
                            if (absMs in 0L..totalDurationMs) {
                                val bx = ((absMs / 1000f) * pxPerSec).dp
                                Box(
                                    modifier = Modifier
                                        .offset(x = bx - 3.dp, y = 15.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFACC15))
                                        .border(0.75.dp, Color.Black.copy(alpha = 0.7f), CircleShape)
                                        .clickable { onSeekTimelineTo(absMs) }
                                )
                            }
                        }
                    }
                    markers.forEach { m ->
                        val mx = ((m.timeMs / 1000f) * pxPerSec).dp
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = m.label,
                            tint = StudioColors.Cyan,
                            modifier = Modifier.offset(x = mx - 2.dp, y = 8.dp).size(13.dp).clickable {
                                StudioHaptics.tick(context)
                                onSeekTimelineTo(m.timeMs)
                            }
                        )
                    }
                }

                // === PRIMARY VIDEO TRACK (supports Gaps, Groups, Lock, Select/Roll/Slip/Slide) ===
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(modifier = Modifier.offset(x = (-118).dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier.width(52.dp).height(54.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (mainTrackMuted) Color(0xFF3F1D24) else surface)
                                .border(1.dp, if (mainTrackMuted) Color(0xFFEF4444) else NexoraTheme.BorderHairline, RoundedCornerShape(8.dp))
                                .clickable(onClick = onToggleMainMute),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = if (mainTrackMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                    contentDescription = if (mainTrackMuted) "Muted" else "Mute",
                                    tint = if (mainTrackMuted) Color(0xFFF87171) else StudioColors.TextPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(if (mainTrackMuted) "Muted" else "Mute", color = StudioColors.TextSecondary, fontSize = 8.sp)
                            }
                        }
                        Box(
                            modifier = Modifier.width(54.dp).height(54.dp).clip(RoundedCornerShape(8.dp))
                                .background(surface).border(1.dp, NexoraTheme.BorderHairline, RoundedCornerShape(8.dp))
                                .clickable {
                                    StudioHaptics.tap(context)
                                    onCaptureCover()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Rounded.Image,
                                    contentDescription = "Cover",
                                    tint = StudioColors.Cyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text("Cover", color = StudioColors.TextSecondary, fontSize = 8.sp)
                            }
                        }
                    }

                    Box(modifier = Modifier.offset(x = (-110).dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            clips.forEach { clip ->
                                val clipW = ((clip.timelineDurationMs / 1000f) * pxPerSec).coerceAtLeast(4f)
                                val isSelected = clip.id == selectedClipId
                                val isMultiSel = clip.id in multiSelectedIds
                                val thumbs = if (clip.isGap) emptyList() else thumbCache[clip.uri.toString()].orEmpty()
                                val borderColor = when {
                                    isMultiSel -> cyan
                                    isSelected -> Color.White
                                    clip.groupId != null -> purple
                                    clip.isGap -> Color(0xFF475569)
                                    else -> NexoraTheme.BorderHairline
                                }

                                Box(
                                    modifier = Modifier
                                        .width(clipW.dp)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            when {
                                                clip.isGap -> Color(0xFF111622)
                                                clip.isFreezeFrame -> Color(0xFF1E3A5F)
                                                else -> Color(0xFF1E293B)
                                            }
                                        )
                                        .border(if (isSelected || isMultiSel) 2.dp else 1.dp, borderColor, RoundedCornerShape(6.dp))
                                        .combinedClickable(
                                            onClick = {
                                                if (multiSelectMode) {
                                                    multiSelectedIds = if (clip.id in multiSelectedIds) multiSelectedIds - clip.id else multiSelectedIds + clip.id
                                                } else {
                                                    val wasSel = isSelected
                                                    onClearAllSelection()
                                                    if (!wasSel) onSelectedClipId(clip.id)
                                                }
                                            },
                                            onLongClick = {
                                                multiSelectMode = true
                                                multiSelectedIds = if (clip.id in multiSelectedIds) multiSelectedIds - clip.id else multiSelectedIds + clip.id
                                            }
                                        )
                                        .then(
                                            if (editMode == TimelineEditMode.SLIP || editMode == TimelineEditMode.SLIDE) {
                                                Modifier.pointerInput(clip.id, editMode, timelineZoom) {
                                                    var accumPx = 0f
                                                    detectHorizontalDragGestures(onDragStart = { onPushUndo() }) { _, drag ->
                                                        accumPx += drag
                                                        val deltaMs = ((accumPx / density.density) / pxPerSec * 1000f).toLong()
                                                        if (abs(deltaMs) >= 16L) {
                                                            accumPx -= (deltaMs / 1000f) * pxPerSec * density.density
                                                            val next = if (editMode == TimelineEditMode.SLIP) {
                                                                NexoraCanonicalTimelineBridge.slipClip(latestClips, clip.id, deltaMs)
                                                            } else {
                                                                NexoraCanonicalTimelineBridge.slideClip(latestClips, clip.id, deltaMs)
                                                            }
                                                            onClips(next)
                                                        }
                                                    }
                                                }
                                            } else Modifier
                                        )
                                ) {
                                    if (clip.isGap) {
                                        Text(
                                            "GAP · ${formatTimecode(clip.timelineDurationMs)}",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.align(Alignment.Center)
                                        )
                                    } else if (thumbs.isNotEmpty()) {
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            val tileCount = (clipW / 44f).toInt().coerceIn(1, 16)
                                            for (t in 0 until tileCount) {
                                                Image(
                                                    bitmap = thumbs[t % thumbs.size].asImageBitmap(),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                                )
                                            }
                                        }
                                    }
                                    if (!clip.isGap) {
                                        Text(
                                            text = buildString {
                                                if (clip.locked) append("🔒 ")
                                                if (clip.groupId != null) append("G ")
                                                when {
                                                    clip.isFreezeFrame -> append("❄ Freeze")
                                                    clip.isImage -> append("🖼 ${formatTimecode(clip.timelineDurationMs)}")
                                                    clip.speed != 1f -> append("${formatTimecode(clip.timelineDurationMs)} · ${clip.speed}x")
                                                    else -> append(formatTimecode(clip.timelineDurationMs))
                                                }
                                            },
                                            color = Color.White,
                                            fontSize = 8.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(start = if (isSelected && editMode == TimelineEditMode.SELECT && !clip.isFreezeFrame && !clip.locked) 18.dp else 4.dp, top = 3.dp, end = 3.dp)
                                                .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
                                                .padding(horizontal = 3.dp, vertical = 1.dp)
                                        )
                                        clip.keyframes.forEach { kf ->
                                            val kfX = ((kf.timeMs / 1000f) * pxPerSec).coerceIn(0f, (clipW - 12f).coerceAtLeast(0f))
                                            Text("◆", color = Color(0xFFF472B6), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterStart).offset(x = kfX.dp))
                                        }
                                        if (editMode == TimelineEditMode.SLIP) {
                                            Text(
                                                "⇄ SLIP ${formatTimecode(clip.trimStartMs)}",
                                                color = cyan,
                                                fontSize = 7.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                                            )
                                        } else if (editMode == TimelineEditMode.SLIDE) {
                                            Text(
                                                "⇔ SLIDE",
                                                color = orange,
                                                fontSize = 7.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                                                    .padding(horizontal = 3.dp, vertical = 1.dp)
                                            )
                                        }
                                    }

                                    // Sleek CapCut-grade pill trim handles in Select mode
                                    if (isSelected && editMode == TimelineEditMode.SELECT && !clip.isFreezeFrame && !clip.locked) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterStart)
                                                .width(14.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp))
                                                .background(Color.White)
                                                .pointerInput(clip.id, timelineZoom) {
                                                    detectHorizontalDragGestures(onDragStart = { onPushUndo() }) { _, drag ->
                                                        val d = ((drag / density.density) / pxPerSec * 1000f * clip.speed).toLong()
                                                        onClips(latestClips.map { c ->
                                                            if (c.id == clip.id) {
                                                                val maxStart = (c.trimEndMs - 300L).coerceAtLeast(0L)
                                                                c.copy(trimStartMs = (c.trimStartMs + d).coerceIn(0L, maxStart))
                                                            } else c
                                                        })
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(18.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(Color(0xFF1E293B))
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.CenterEnd)
                                                .width(14.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp))
                                                .background(Color.White)
                                                .pointerInput(clip.id, timelineZoom) {
                                                    detectHorizontalDragGestures(onDragStart = { onPushUndo() }) { _, drag ->
                                                        val d = ((drag / density.density) / pxPerSec * 1000f * clip.speed).toLong()
                                                        onClips(latestClips.map { c ->
                                                            if (c.id == clip.id) {
                                                                val minEnd = (c.trimStartMs + 300L).coerceAtMost(c.sourceDurationMs)
                                                                c.copy(trimEndMs = (c.trimEndMs + d).coerceIn(minEnd, c.sourceDurationMs))
                                                            } else c
                                                        })
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(2.dp)
                                                    .height(18.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(Color(0xFF1E293B))
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
                                    .clickable(onClick = onAddVideo),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Rounded.Add, contentDescription = "Add clip", tint = StudioColors.BgObsidian, modifier = Modifier.size(20.dp)) }
                        }

                        // Cut Seam Badges: Transitions (Select mode) OR Draggable Roll Handles (Roll mode)
                        var seamAccumDp = 0f
                        clips.forEachIndexed { index, clip ->
                            seamAccumDp += ((clip.timelineDurationMs / 1000f) * pxPerSec).coerceAtLeast(4f)
                            if (index < clips.lastIndex) {
                                val hasTr = clip.outTransition.type != TransitionType.NONE
                                val isRoll = editMode == TimelineEditMode.ROLL
                                val seamX = seamAccumDp - 11f
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .offset(x = seamX.dp)
                                        .size(if (isRoll) 24.dp else 20.dp)
                                        .clip(RoundedCornerShape(if (isRoll) 12.dp else 4.dp))
                                        .background(
                                            when {
                                                isRoll -> cyan
                                                hasTr -> purple
                                                else -> Color.White
                                            }
                                        )
                                        .border(1.dp, Color(0xFF0A0C12), RoundedCornerShape(if (isRoll) 12.dp else 4.dp))
                                        .clickable(enabled = !isRoll) { onOpenTransition(index) }
                                        .then(
                                            if (isRoll) {
                                                Modifier.pointerInput(index, timelineZoom) {
                                                    var accumPx = 0f
                                                    detectHorizontalDragGestures(onDragStart = { onPushUndo() }) { _, drag ->
                                                        accumPx += drag
                                                        val deltaMs = ((accumPx / density.density) / pxPerSec * 1000f).toLong()
                                                        if (abs(deltaMs) >= 16L) {
                                                            accumPx -= (deltaMs / 1000f) * pxPerSec * density.density
                                                            onClips(NexoraCanonicalTimelineBridge.rollCut(latestClips, index, deltaMs))
                                                        }
                                                    }
                                                }
                                            } else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        when {
                                            isRoll -> "⇿"
                                            hasTr -> "✦"
                                            else -> "|"
                                        },
                                        color = if (isRoll || !hasTr) Color.Black else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                // === AUDIO TRACK (Real PCM waveforms from NexoraAudioTrackEngine) ===
                NexoraAudioTrackRow(
                    audioClips = audioClips, selectedAudioClipId = selectedAudioClipId,
                    audioTrackMuted = audioTrackMuted, audioTrackSolo = audioTrackSolo, audioTrackLocked = audioTrackLocked,
                    pxPerSec = pxPerSec, totalTimelineDp = totalTimelineDp, waveforms = waveformCache,
                    onToggleMute = onToggleAudioMute, onToggleSolo = onToggleAudioSolo, onToggleLock = onToggleAudioLock,
                    onAddAudioClick = onAddAudio,
                    onSelectAudioClip = { id -> onClearAllSelection(); onSelectedAudioClipId(id) },
                    onDragStart = onPushUndo,
                    onMoveAudioClip = { id, d -> onAudioClips(latestAudioClips.map { a -> if (a.id == id) a.copy(startTimelineMs = (a.startTimelineMs + d).coerceAtLeast(0L)) else a }) },
                    onTrimAudioStart = { id, d ->
                        onAudioClips(latestAudioClips.map { a ->
                            if (a.id == id) {
                                val maxStart = (a.trimEndMs - 300L).coerceAtLeast(0L)
                                a.copy(trimStartMs = (a.trimStartMs + d).coerceIn(0L, maxStart))
                            } else a
                        })
                    },
                    onTrimAudioEnd = { id, d ->
                        onAudioClips(latestAudioClips.map { a ->
                            if (a.id == id) {
                                val minEnd = (a.trimStartMs + 300L).coerceAtMost(a.sourceDurationMs)
                                a.copy(trimEndMs = (a.trimEndMs + d).coerceIn(minEnd, a.sourceDurationMs))
                            } else a
                        })
                    }
                )

                // === TEXT, EFFECT & OVERLAY TRACKS ===
                NexoraGenericLayerTrackRow(
                    icon = "T", emptyLabel = "+ Add text", barColor = Color(0xFF9A3412), borderColor = orange,
                    items = textItems.map { Triple(it.id, it.startTimelineMs to it.durationMs, "T  ${it.text}") },
                    selectedId = selectedTextId, pxPerSec = pxPerSec, totalTimelineDp = totalTimelineDp,
                    onAddClick = onAddText, onSelect = { id -> onClearAllSelection(); onSelectedTextId(id) }, onDragStart = onPushUndo,
                    onMove = { id, d -> onTextItems(latestTextItems.map { if (it.id == id) it.copy(startTimelineMs = (it.startTimelineMs + d).coerceAtLeast(0L)) else it }) },
                    onTrimStart = { id, d ->
                        onTextItems(latestTextItems.map {
                            if (it.id == id) {
                                val origEnd = it.startTimelineMs + it.durationMs
                                val newStart = (it.startTimelineMs + d).coerceIn(0L, (origEnd - 400L).coerceAtLeast(0L))
                                it.copy(startTimelineMs = newStart, durationMs = (origEnd - newStart).coerceAtLeast(400L))
                            } else it
                        })
                    },
                    onTrimEnd = { id, d -> onTextItems(latestTextItems.map { if (it.id == id) it.copy(durationMs = (it.durationMs + d).coerceAtLeast(400L)) else it }) }
                )

                NexoraGenericLayerTrackRow(
                    icon = "✦", emptyLabel = "+ Add effect", barColor = Color(0xFF4C1D95), borderColor = purple,
                    items = effectItems.map { Triple(it.id, it.startTimelineMs to it.durationMs, "${it.targetObject} | ${it.preset.label}") },
                    selectedId = selectedEffectId, pxPerSec = pxPerSec, totalTimelineDp = totalTimelineDp,
                    onAddClick = onAddEffect, onSelect = { id -> onClearAllSelection(); onSelectedEffectId(id) }, onDragStart = onPushUndo,
                    onMove = { id, d -> onEffectItems(latestEffectItems.map { if (it.id == id) it.copy(startTimelineMs = (it.startTimelineMs + d).coerceAtLeast(0L)) else it }) },
                    onTrimStart = { id, d ->
                        onEffectItems(latestEffectItems.map {
                            if (it.id == id) {
                                val origEnd = it.startTimelineMs + it.durationMs
                                val newStart = (it.startTimelineMs + d).coerceIn(0L, (origEnd - 400L).coerceAtLeast(0L))
                                it.copy(startTimelineMs = newStart, durationMs = (origEnd - newStart).coerceAtLeast(400L))
                            } else it
                        })
                    },
                    onTrimEnd = { id, d -> onEffectItems(latestEffectItems.map { if (it.id == id) it.copy(durationMs = (it.durationMs + d).coerceAtLeast(400L)) else it }) }
                )

                NexoraGenericLayerTrackRow(
                    icon = "⧉", emptyLabel = "+ Add overlay", barColor = Color(0xFF115E59), borderColor = Color(0xFF14B8A6),
                    items = overlayItems.map { Triple(it.id, it.startTimelineMs to it.durationMs, "PIP · ${it.label}") },
                    selectedId = selectedOverlayId, pxPerSec = pxPerSec, totalTimelineDp = totalTimelineDp,
                    onAddClick = onAddOverlay, onSelect = { id -> onClearAllSelection(); onSelectedOverlayId(id) }, onDragStart = onPushUndo,
                    onMove = { id, d -> onOverlayItems(latestOverlayItems.map { if (it.id == id) it.copy(startTimelineMs = (it.startTimelineMs + d).coerceAtLeast(0L)) else it }) },
                    onTrimStart = { id, d ->
                        onOverlayItems(latestOverlayItems.map {
                            if (it.id == id) {
                                val origEnd = it.startTimelineMs + it.durationMs
                                val newStart = (it.startTimelineMs + d).coerceIn(0L, (origEnd - 400L).coerceAtLeast(0L))
                                val actualDelta = newStart - it.startTimelineMs
                                val nextTrimStart = if (it.isImage) 0L else (it.trimStartMs + actualDelta).coerceAtLeast(0L)
                                it.copy(
                                    startTimelineMs = newStart,
                                    durationMs = (origEnd - newStart).coerceAtLeast(400L),
                                    trimStartMs = nextTrimStart
                                )
                            } else it
                        })
                    },
                    onTrimEnd = { id, d -> onOverlayItems(latestOverlayItems.map { if (it.id == id) it.copy(durationMs = (it.durationMs + d).coerceAtLeast(400L)) else it }) }
                )
            }

            // Center Playhead Line with sleek rounded top cap
            Column(
                modifier = Modifier.align(Alignment.Center).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .width(10.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                        .background(Color.White)
                )
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(Color.White)
                )
            }
        }
    }
}

@Composable
private fun TimelineProChip(
    label: String,
    highlighted: Boolean = false,
    accent: Color = NexoraTheme.AccentCyan,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (highlighted) accent.copy(alpha = 0.25f) else Color(0xFF181E2B))
            .border(
                width = 0.75.dp,
                color = if (highlighted) accent else Color(0xFF2B3446),
                shape = RoundedCornerShape(5.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            label,
            color = if (highlighted) accent else Color(0xFFCBD5E1),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false
        )
    }
}
