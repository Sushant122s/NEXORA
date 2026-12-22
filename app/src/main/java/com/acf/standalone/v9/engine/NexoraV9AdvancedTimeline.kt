package com.acf.standalone.v9.engine

import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToLong

enum class V9AdvTrackType {
    VIDEO, AUDIO, IMAGE, TEXT, OVERLAY, STICKER, SUBTITLE, EFFECTS, TRANSITION
}

data class V9TimelineMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val label: String = "Marker",
    val colorHex: String = "#00E5FF"
)

data class V9TimelineGap(
    val trackId: String,
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class V9AdvClip(
    val id: String = UUID.randomUUID().toString(),
    val trackId: String,
    val mediaUri: String,
    val label: String = "Clip",
    val startMs: Long,
    val durationMs: Long,
    val trimInMs: Long = 0L,
    val sourceDurationMs: Long = durationMs,
    val groupId: String? = null,
    val transform: V9ClipEditSpec = V9ClipEditSpec()
) {
    val endMs: Long get() = startMs + durationMs
}

data class V9AdvTrack(
    val id: String = UUID.randomUUID().toString(),
    val type: V9AdvTrackType,
    val name: String,
    val orderIndex: Int = 0,
    val locked: Boolean = false,
    val hidden: Boolean = false,
    val muted: Boolean = false,
    val solo: Boolean = false,
    val groupId: String? = null,
    val clips: List<V9AdvClip> = emptyList()
)

data class V9AdvTimelineSnapshot(
    val tracks: List<V9AdvTrack>,
    val markers: List<V9TimelineMarker>,
    val playheadMs: Long
)

class NexoraV9AdvancedTimeline(
    var fps: Int = 30,
    var snapEnabled: Boolean = true,
    var snapThresholdMs: Long = 120L
) {
    private val tracks = mutableListOf<V9AdvTrack>()
    private val markers = mutableListOf<V9TimelineMarker>()
    private val selectedClipIds = mutableSetOf<String>()
    private val clipboard = mutableListOf<V9AdvClip>()
    private val undoStack = ArrayDeque<V9AdvTimelineSnapshot>()
    private val redoStack = ArrayDeque<V9AdvTimelineSnapshot>()

    var playheadMs: Long = 0L
        private set

    var zoomPercent: Int = 100
        private set

    // --- History ---
    private fun pushUndo() {
        undoStack.addLast(
            V9AdvTimelineSnapshot(
                tracks = tracks.map { it.copy(clips = it.clips.toList()) },
                markers = markers.toList(),
                playheadMs = playheadMs
            )
        )
        if (undoStack.size > 50) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        redoStack.addLast(V9AdvTimelineSnapshot(tracks.map { it.copy(clips = it.clips.toList()) }, markers.toList(), playheadMs))
        val prev = undoStack.removeLast()
        tracks.clear(); tracks.addAll(prev.tracks)
        markers.clear(); markers.addAll(prev.markers)
        playheadMs = prev.playheadMs
        return true
    }

    fun redo(): Boolean {
        if (redoStack.isEmpty()) return false
        undoStack.addLast(V9AdvTimelineSnapshot(tracks.map { it.copy(clips = it.clips.toList()) }, markers.toList(), playheadMs))
        val next = redoStack.removeLast()
        tracks.clear(); tracks.addAll(next.tracks)
        markers.clear(); markers.addAll(next.markers)
        playheadMs = next.playheadMs
        return true
    }

    // --- 3.1 Multi-track Management ---
    fun getTracks(): List<V9AdvTrack> = tracks.sortedBy { it.orderIndex }

    fun addTrack(type: V9AdvTrackType, name: String = type.name): V9AdvTrack {
        pushUndo()
        val track = V9AdvTrack(type = type, name = name, orderIndex = tracks.size)
        tracks.add(track)
        return track
    }

    fun reorderTrack(trackId: String, newIndex: Int): Boolean {
        val sorted = tracks.sortedBy { it.orderIndex }.toMutableList()
        val curIdx = sorted.indexOfFirst { it.id == trackId }
        if (curIdx < 0) return false
        pushUndo()
        val item = sorted.removeAt(curIdx)
        val clamped = newIndex.coerceIn(0, sorted.size)
        sorted.add(clamped, item)
        tracks.clear()
        sorted.forEachIndexed { i, t -> tracks.add(t.copy(orderIndex = i)) }
        return true
    }

    fun updateTrack(
        trackId: String,
        name: String? = null,
        locked: Boolean? = null,
        hidden: Boolean? = null,
        muted: Boolean? = null,
        solo: Boolean? = null,
        groupId: String? = null
    ): Boolean {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx < 0) return false
        pushUndo()
        val t = tracks[idx]
        tracks[idx] = t.copy(
            name = name ?: t.name,
            locked = locked ?: t.locked,
            hidden = hidden ?: t.hidden,
            muted = muted ?: t.muted,
            solo = solo ?: t.solo,
            groupId = groupId ?: t.groupId
        )
        return true
    }

    fun deleteTrack(trackId: String): Boolean {
        val idx = tracks.indexOfFirst { it.id == trackId }
        if (idx < 0) return false
        pushUndo()
        tracks.removeAt(idx)
        return true
    }

    // --- 3.2 Clip Editing ---
    private fun findTrackIndexByClip(clipId: String): Int =
        tracks.indexOfFirst { t -> t.clips.any { it.id == clipId } }

    fun insertClip(trackId: String, clip: V9AdvClip, rippleShift: Boolean = true): Boolean {
        val tIdx = tracks.indexOfFirst { it.id == trackId }
        if (tIdx < 0 || tracks[tIdx].locked) return false
        pushUndo()
        val track = tracks[tIdx]
        val start = snapTime(clip.startMs.coerceAtLeast(0L))
        val inserted = clip.copy(trackId = trackId, startMs = start)
        val updated = track.clips.map { c ->
            if (rippleShift && c.startMs >= start) c.copy(startMs = c.startMs + inserted.durationMs) else c
        } + inserted
        tracks[tIdx] = track.copy(clips = updated.sortedBy { it.startMs })
        return true
    }

    fun overwriteClip(trackId: String, clip: V9AdvClip): Boolean {
        val tIdx = tracks.indexOfFirst { it.id == trackId }
        if (tIdx < 0 || tracks[tIdx].locked) return false
        pushUndo()
        val track = tracks[tIdx]
        val placed = clip.copy(trackId = trackId, startMs = clip.startMs.coerceAtLeast(0L))
        val remaining = track.clips.filterNot { it.startMs < placed.endMs && it.endMs > placed.startMs }
        tracks[tIdx] = track.copy(clips = (remaining + placed).sortedBy { it.startMs })
        return true
    }

    fun moveClip(clipId: String, newStartMs: Long, targetTrackId: String? = null): Boolean {
        val srcIdx = findTrackIndexByClip(clipId)
        if (srcIdx < 0 || tracks[srcIdx].locked) return false
        val srcTrack = tracks[srcIdx]
        val clip = srcTrack.clips.first { it.id == clipId }
        val dstIdx = if (targetTrackId != null) tracks.indexOfFirst { it.id == targetTrackId } else srcIdx
        if (dstIdx < 0 || tracks[dstIdx].locked) return false
        pushUndo()
        val snappedStart = snapTime(newStartMs.coerceAtLeast(0L))
        val moved = clip.copy(trackId = tracks[dstIdx].id, startMs = snappedStart)
        if (srcIdx == dstIdx) {
            tracks[srcIdx] = srcTrack.copy(clips = srcTrack.clips.map { if (it.id == clipId) moved else it }.sortedBy { it.startMs })
        } else {
            tracks[srcIdx] = srcTrack.copy(clips = srcTrack.clips.filterNot { it.id == clipId })
            val dstTrack = tracks[dstIdx]
            tracks[dstIdx] = dstTrack.copy(clips = (dstTrack.clips + moved).sortedBy { it.startMs })
        }
        return true
    }

    fun splitClip(clipId: String, atMs: Long): Boolean {
        val tIdx = findTrackIndexByClip(clipId)
        if (tIdx < 0 || tracks[tIdx].locked) return false
        val track = tracks[tIdx]
        val clip = track.clips.first { it.id == clipId }
        if (atMs <= clip.startMs + 50L || atMs >= clip.endMs - 50L) return false
        pushUndo()
        val leftDur = atMs - clip.startMs
        val rightDur = clip.durationMs - leftDur
        val left = clip.copy(durationMs = leftDur)
        val right = clip.copy(
            id = UUID.randomUUID().toString(),
            startMs = atMs,
            durationMs = rightDur,
            trimInMs = clip.trimInMs + leftDur
        )
        tracks[tIdx] = track.copy(clips = (track.clips.filterNot { it.id == clipId } + left + right).sortedBy { it.startMs })
        return true
    }

    fun trimClip(clipId: String, newStartMs: Long, newEndMs: Long): Boolean {
        val tIdx = findTrackIndexByClip(clipId)
        if (tIdx < 0 || tracks[tIdx].locked) return false
        val track = tracks[tIdx]
        val clip = track.clips.first { it.id == clipId }
        val s = newStartMs.coerceAtLeast(0L)
        val e = newEndMs.coerceAtLeast(s + 50L)
        pushUndo()
        val deltaStart = s - clip.startMs
        val updated = clip.copy(
            startMs = s,
            durationMs = e - s,
            trimInMs = (clip.trimInMs + deltaStart).coerceAtLeast(0L)
        )
        tracks[tIdx] = track.copy(clips = track.clips.map { if (it.id == clipId) updated else it }.sortedBy { it.startMs })
        return true
    }

    fun deleteLeft(clipId: String, atMs: Long): Boolean {
        val tIdx = findTrackIndexByClip(clipId)
        if (tIdx < 0 || tracks[tIdx].locked) return false
        val clip = tracks[tIdx].clips.first { it.id == clipId }
        if (atMs <= clip.startMs || atMs >= clip.endMs) return false
        return trimClip(clipId, atMs, clip.endMs)
    }

    fun deleteRight(clipId: String, atMs: Long): Boolean {
        val tIdx = findTrackIndexByClip(clipId)
        if (tIdx < 0 || tracks[tIdx].locked) return false
        val clip = tracks[tIdx].clips.first { it.id == clipId }
        if (atMs <= clip.startMs || atMs >= clip.endMs) return false
        return trimClip(clipId, clip.startMs, atMs)
    }

    fun rippleDelete(clipId: String): Boolean {
        val tIdx = findTrackIndexByClip(clipId)
        if (tIdx < 0 || tracks[tIdx].locked) return false
        pushUndo()
        val track = tracks[tIdx]
        val clip = track.clips.first { it.id == clipId }
        val shift = clip.durationMs
        val updated = track.clips
            .filterNot { it.id == clipId }
            .map { c -> if (c.startMs >= clip.endMs) c.copy(startMs = (c.startMs - shift).coerceAtLeast(0L)) else c }
        tracks[tIdx] = track.copy(clips = updated.sortedBy { it.startMs })
        selectedClipIds.remove(clipId)
        return true
    }

    fun duplicateClip(clipId: String): V9AdvClip? {
        val tIdx = findTrackIndexByClip(clipId)
        if (tIdx < 0 || tracks[tIdx].locked) return null
        val track = tracks[tIdx]
        val clip = track.clips.first { it.id == clipId }
        val copy = clip.copy(id = UUID.randomUUID().toString(), startMs = clip.endMs)
        insertClip(track.id, copy, rippleShift = true)
        return copy
    }

    fun replaceClipMedia(clipId: String, newUri: String, newLabel: String? = null): Boolean {
        val tIdx = findTrackIndexByClip(clipId)
        if (tIdx < 0 || tracks[tIdx].locked) return false
        pushUndo()
        val track = tracks[tIdx]
        tracks[tIdx] = track.copy(
            clips = track.clips.map {
                if (it.id == clipId) it.copy(mediaUri = newUri, label = newLabel ?: it.label) else it
            }
        )
        return true
    }

    fun selectClip(clipId: String, multiSelect: Boolean = false) {
        if (!multiSelect) selectedClipIds.clear()
        if (clipId in selectedClipIds && multiSelect) selectedClipIds.remove(clipId) else selectedClipIds.add(clipId)
    }

    fun copySelectedClips(): Int {
        clipboard.clear()
        tracks.forEach { t -> t.clips.filter { it.id in selectedClipIds }.forEach { clipboard.add(it) } }
        return clipboard.size
    }

    fun pasteClipboardAtPlayhead(): Int {
        if (clipboard.isEmpty()) return 0
        val minStart = clipboard.minOf { it.startMs }
        var pasted = 0
        clipboard.forEach { c ->
            val offset = c.startMs - minStart
            val copy = c.copy(id = UUID.randomUUID().toString(), startMs = playheadMs + offset)
            if (insertClip(c.trackId, copy, rippleShift = false)) pasted++
        }
        return pasted
    }

    fun groupSelectedClips(): String? {
        if (selectedClipIds.size < 2) return null
        pushUndo()
        val gid = UUID.randomUUID().toString()
        for (i in tracks.indices) {
            tracks[i] = tracks[i].copy(clips = tracks[i].clips.map { if (it.id in selectedClipIds) it.copy(groupId = gid) else it })
        }
        return gid
    }

    fun ungroupClips(groupId: String) {
        pushUndo()
        for (i in tracks.indices) {
            tracks[i] = tracks[i].copy(clips = tracks[i].clips.map { if (it.groupId == groupId) it.copy(groupId = null) else it })
        }
    }

    // --- Markers, Zoom, Playhead & 3.3 Precision ---
    fun addMarker(timeMs: Long = playheadMs, label: String = "Marker"): V9TimelineMarker {
        pushUndo()
        val m = V9TimelineMarker(timeMs = timeMs.coerceAtLeast(0L), label = label)
        markers.add(m)
        return m
    }

    fun getMarkers(): List<V9TimelineMarker> = markers.sortedBy { it.timeMs }

    fun setZoom(percent: Int) { zoomPercent = percent.coerceIn(25, 800) }
    fun seekTo(ms: Long) { playheadMs = ms.coerceAtLeast(0L) }
    fun stepFrames(deltaFrames: Int): Long {
        val frameMs = 1000.0 / fps.coerceAtLeast(1)
        playheadMs = (playheadMs + deltaFrames * frameMs).roundToLong().coerceAtLeast(0L)
        return playheadMs
    }

    fun formatTimecode(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSec = safe / 1000L
        val h = totalSec / 3600L
        val m = (totalSec % 3600L) / 60L
        val s = totalSec % 60L
        val f = ((safe % 1000L) * fps / 1000L).coerceIn(0L, (fps - 1).toLong())
        return String.format(Locale.US, "%02d:%02d:%02d:%02d", h, m, s, f)
    }

    fun snapTime(candidateMs: Long): Long {
        if (!snapEnabled) return candidateMs
        val targets = mutableListOf(0L, playheadMs)
        markers.forEach { targets.add(it.timeMs) }
        tracks.forEach { t -> t.clips.forEach { targets.add(it.startMs); targets.add(it.endMs) } }
        val closest = targets.minByOrNull { abs(it - candidateMs) } ?: return candidateMs
        return if (abs(closest - candidateMs) <= snapThresholdMs) closest else candidateMs
    }

    fun detectGaps(trackId: String): List<V9TimelineGap> {
        val track = tracks.firstOrNull { it.id == trackId } ?: return emptyList()
        val sorted = track.clips.sortedBy { it.startMs }
        val gaps = mutableListOf<V9TimelineGap>()
        var cursor = 0L
        sorted.forEach { c ->
            if (c.startMs > cursor) gaps.add(V9TimelineGap(trackId, cursor, c.startMs))
            if (c.endMs > cursor) cursor = c.endMs
        }
        return gaps
    }

    fun closeAllGaps(trackId: String): Boolean {
        val tIdx = tracks.indexOfFirst { it.id == trackId }
        if (tIdx < 0 || tracks[tIdx].locked) return false
        pushUndo()
        val sorted = tracks[tIdx].clips.sortedBy { it.startMs }
        var cursor = 0L
        val packed = sorted.map { c ->
            val moved = c.copy(startMs = cursor)
            cursor += c.durationMs
            moved
        }
        tracks[tIdx] = tracks[tIdx].copy(clips = packed)
        return true
    }
}
