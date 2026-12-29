package com.acf.standalone.v9.engine

import java.util.UUID
import kotlin.math.roundToLong

enum class V9TrackType(val label: String) {
    VIDEO("Video"),
    OVERLAY("PIP"),
    AUDIO("Audio"),
    TEXT("Text"),
    EFFECT("Effect"),
    PIP("PIP")
}

data class V9TrackState(
    val type: V9TrackType,
    val isLocked: Boolean = false,
    val isHidden: Boolean = false,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val orderIndex: Int = type.ordinal
)

data class V9TimelineClip(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val trackType: V9TrackType = V9TrackType.VIDEO,
    val startMs: Long,
    val endMs: Long,
    val trimInMs: Long = 0L,
    val trimOutMs: Long = endMs,
    val sourceUri: String? = null,
    val isReversed: Boolean = false,
    val isMuted: Boolean = false,
    val sourceDurationMs: Long = trimOutMs.coerceAtLeast(100L),
    val speed: Float = 1f,
    val volume: Float = 1f,
    val isLocked: Boolean = false,
    val isDisabled: Boolean = false,
    val colorTag: Int = 0,
    val groupId: String? = null,
    val linkedClipId: String? = null,
    val isFreezeFrame: Boolean = false,
    val isImage: Boolean = false,
    val mimeType: String = ""
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(100L)
}

data class V9TimelineTrack(
    val trackId: String = "trk_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val type: V9TrackType,
    val orderIndex: Int = type.ordinal,
    val heightDp: Float = 56f,
    val colorTag: Int = 0,
    val groupId: String? = null,
    val isLocked: Boolean = false,
    val isHidden: Boolean = false,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val isSyncLocked: Boolean = true,
    val isTargeted: Boolean = true
)

data class V9ProTimelineMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val label: String = "Marker",
    val colorTag: Int = 0
)

data class V9TimelineSnapshot(
    val clips: List<V9TimelineClip>,
    val markersMs: List<Long>,
    val trackStates: Map<V9TrackType, V9TrackState> = emptyMap(),
    val tracks: List<V9TimelineTrack> = emptyList(),
    val detailedMarkers: List<V9ProTimelineMarker> = emptyList(),
    val inPointMs: Long? = null,
    val outPointMs: Long? = null
)

class NexoraV9TimelineEngine {
    private val clips = mutableListOf<V9TimelineClip>()
    private val markersMs = mutableListOf<Long>()
    private val trackStates = V9TrackType.values().associateWith { V9TrackState(it) }.toMutableMap()
    private var clipboard: V9TimelineClip? = null

    fun createSnapshot(): V9TimelineSnapshot =
        V9TimelineSnapshot(
            clips = clips.toList(),
            markersMs = markersMs.toList(),
            trackStates = trackStates.toMap(),
            tracks = tracks.toList(),
            detailedMarkers = detailedMarkers.toList(),
            inPointMs = inPointMs,
            outPointMs = outPointMs
        )

    fun restoreSnapshot(snap: V9TimelineSnapshot) {
        clips.clear()
        clips.addAll(snap.clips)
        markersMs.clear()
        markersMs.addAll(snap.markersMs)
        if (snap.trackStates.isNotEmpty()) {
            trackStates.clear()
            V9TrackType.values().forEach { tt ->
                trackStates[tt] = snap.trackStates[tt] ?: V9TrackState(tt)
            }
        }
        if (snap.tracks.isNotEmpty()) {
            tracks.clear()
            tracks.addAll(snap.tracks)
        }
        detailedMarkers.clear()
        detailedMarkers.addAll(snap.detailedMarkers)
        inPointMs = snap.inPointMs
        outPointMs = snap.outPointMs
    }

    fun getTrackState(trackType: V9TrackType): V9TrackState =
        trackStates[trackType] ?: V9TrackState(trackType)

    fun setTrackLocked(trackType: V9TrackType, locked: Boolean) {
        trackStates[trackType] = getTrackState(trackType).copy(isLocked = locked)
    }

    fun setTrackHidden(trackType: V9TrackType, hidden: Boolean) {
        trackStates[trackType] = getTrackState(trackType).copy(isHidden = hidden)
    }

    fun setTrackMuted(trackType: V9TrackType, muted: Boolean) {
        trackStates[trackType] = getTrackState(trackType).copy(isMuted = muted)
    }

    fun setTrackSolo(trackType: V9TrackType, solo: Boolean) {
        trackStates[trackType] = getTrackState(trackType).copy(isSolo = solo)
    }

    fun isTrackAudible(trackType: V9TrackType): Boolean {
        val anySolo = trackStates.values.any { it.isSolo }
        val st = getTrackState(trackType)
        return if (anySolo) st.isSolo && !st.isMuted else !st.isMuted
    }

    fun getOrderedTrackTypes(): List<V9TrackType> =
        trackStates.values.sortedBy { it.orderIndex }.map { it.type }

    fun getClips(trackType: V9TrackType? = null): List<V9TimelineClip> {
        return if (trackType == null) clips.sortedWith(compareBy({ getTrackState(it.trackType).orderIndex }, { it.startMs }))
        else clips.filter { it.trackType == trackType }.sortedBy { it.startMs }
    }

    fun initPrimaryVideo(durationMs: Long, label: String = "Main Clip", sourceUri: String? = null) {
        if (getTrackState(V9TrackType.VIDEO).isLocked) return
        clips.removeAll { it.trackType == V9TrackType.VIDEO }
        val safeDur = durationMs.coerceAtLeast(1000L)
        clips.add(
            V9TimelineClip(
                label = label,
                trackType = V9TrackType.VIDEO,
                startMs = 0L,
                endMs = safeDur,
                trimInMs = 0L,
                trimOutMs = safeDur,
                sourceUri = sourceUri,
                sourceDurationMs = safeDur
            )
        )
    }

    fun addClip(clip: V9TimelineClip): Boolean {
        if (getTrackState(clip.trackType).isLocked) return false
        val safeStart = clip.startMs.coerceAtLeast(0L)
        val safeEnd = clip.endMs.coerceAtLeast(safeStart + 100L)
        val safeTrimIn = clip.trimInMs.coerceAtLeast(0L)
        val safeTrimOut = clip.trimOutMs.coerceAtLeast(safeTrimIn + 100L)
        val safeSourceDur = maxOf(clip.sourceDurationMs, safeTrimOut)
        clips.add(
            clip.copy(
                startMs = safeStart,
                endMs = safeEnd,
                trimInMs = safeTrimIn,
                trimOutMs = safeTrimOut,
                sourceDurationMs = safeSourceDur
            )
        )
        clips.sortBy { it.startMs }
        return true
    }

    fun splitAt(playheadMs: Long, trackType: V9TrackType = V9TrackType.VIDEO): Boolean {
        if (getTrackState(trackType).isLocked) return false
        val idx = clips.indexOfFirst {
            it.trackType == trackType && playheadMs > it.startMs + 200L && playheadMs < it.endMs - 200L
        }
        if (idx < 0) return false
        val original = clips[idx]
        val offset = playheadMs - original.startMs
        val splitTrim = (original.trimInMs + offset).coerceIn(original.trimInMs + 100L, (original.trimOutMs - 100L).coerceAtLeast(original.trimInMs + 100L))
        val left = original.copy(
            endMs = playheadMs,
            trimOutMs = splitTrim
        )
        val right = original.copy(
            id = UUID.randomUUID().toString(),
            label = "${original.label} (2)",
            startMs = playheadMs,
            trimInMs = splitTrim
        )
        clips[idx] = left
        clips.add(idx + 1, right)
        return true
    }

    fun duplicate(clipId: String): V9TimelineClip? {
        val original = clips.firstOrNull { it.id == clipId } ?: return null
        if (getTrackState(original.trackType).isLocked) return null
        val dur = original.durationMs
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            label = "${original.label} Copy",
            startMs = original.endMs,
            endMs = original.endMs + dur
        )
        clips.add(copy)
        clips.sortBy { it.startMs }
        return copy
    }

    fun copyClip(clipId: String): Boolean {
        val c = clips.firstOrNull { it.id == clipId } ?: return false
        clipboard = c
        return true
    }

    fun pasteAt(playheadMs: Long, targetTrack: V9TrackType? = null): V9TimelineClip? {
        val src = clipboard ?: return null
        val track = targetTrack ?: src.trackType
        if (getTrackState(track).isLocked) return null
        val dur = src.durationMs
        val start = playheadMs.coerceAtLeast(0L)
        val pasted = src.copy(
            id = UUID.randomUUID().toString(),
            label = "${src.label} Paste",
            trackType = track,
            startMs = start,
            endMs = start + dur
        )
        clips.add(pasted)
        clips.sortBy { it.startMs }
        return pasted
    }

    fun delete(clipId: String): Boolean {
        val target = clips.firstOrNull { it.id == clipId } ?: return false
        if (getTrackState(target.trackType).isLocked) return false
        return clips.removeAll { it.id == clipId }
    }

    fun deleteLeftAt(playheadMs: Long, trackType: V9TrackType = V9TrackType.VIDEO): Boolean {
        if (getTrackState(trackType).isLocked) return false
        val idx = clips.indexOfFirst {
            it.trackType == trackType && playheadMs > it.startMs + 200L && playheadMs < it.endMs - 200L
        }
        if (idx < 0) return false
        val target = clips[idx]
        val cutDelta = playheadMs - target.startMs
        val newTrimIn = (target.trimInMs + cutDelta).coerceAtMost((target.trimOutMs - 300L).coerceAtLeast(target.trimInMs))
        val actualCut = newTrimIn - target.trimInMs
        if (actualCut <= 0L) return false
        clips[idx] = target.copy(
            startMs = target.startMs,
            endMs = (target.endMs - actualCut).coerceAtLeast(target.startMs + 300L),
            trimInMs = newTrimIn
        )
        for (i in clips.indices) {
            if (i == idx) continue
            val c = clips[i]
            if (c.trackType == trackType && c.startMs >= target.endMs) {
                val ns = (c.startMs - actualCut).coerceAtLeast(0L)
                val ne = (c.endMs - actualCut).coerceAtLeast(ns + 100L)
                clips[i] = c.copy(startMs = ns, endMs = ne)
            }
        }
        clips.sortBy { it.startMs }
        return true
    }

    fun deleteRightAt(playheadMs: Long, trackType: V9TrackType = V9TrackType.VIDEO): Boolean {
        if (getTrackState(trackType).isLocked) return false
        val idx = clips.indexOfFirst {
            it.trackType == trackType && playheadMs > it.startMs + 200L && playheadMs < it.endMs - 200L
        }
        if (idx < 0) return false
        val target = clips[idx]
        val keepDur = (playheadMs - target.startMs).coerceAtLeast(300L)
        val cutDelta = (target.endMs - target.startMs) - keepDur
        if (cutDelta <= 0L) return false
        clips[idx] = target.copy(
            endMs = target.startMs + keepDur,
            trimOutMs = (target.trimInMs + keepDur).coerceAtMost(target.trimOutMs)
        )
        for (i in clips.indices) {
            if (i == idx) continue
            val c = clips[i]
            if (c.trackType == trackType && c.startMs >= target.endMs) {
                val ns = (c.startMs - cutDelta).coerceAtLeast(0L)
                val ne = (c.endMs - cutDelta).coerceAtLeast(ns + 100L)
                clips[i] = c.copy(startMs = ns, endMs = ne)
            }
        }
        clips.sortBy { it.startMs }
        return true
    }

    /**
     * Overlap-aware Ripple Delete: removes target clip and closes the gap on the SAME track only.
     * Clips starting inside [target.startMs, target.endMs) are pulled to target.startMs.
     * Other tracks are never moved.
     */
    fun rippleDelete(clipId: String): Boolean {
        val target = clips.firstOrNull { it.id == clipId } ?: return false
        if (getTrackState(target.trackType).isLocked) return false
        val gap = target.durationMs
        val removed = clips.removeAll { it.id == clipId }
        if (!removed) return false
        for (i in clips.indices) {
            val c = clips[i]
            if (c.trackType != target.trackType) continue
            when {
                c.startMs >= target.endMs -> {
                    val ns = (c.startMs - gap).coerceAtLeast(0L)
                    val ne = (c.endMs - gap).coerceAtLeast(ns + 100L)
                    clips[i] = c.copy(startMs = ns, endMs = ne)
                }
                c.startMs >= target.startMs && c.startMs < target.endMs -> {
                    val shift = c.startMs - target.startMs
                    val ns = target.startMs.coerceAtLeast(0L)
                    val ne = (c.endMs - shift).coerceAtLeast(ns + 100L)
                    clips[i] = c.copy(startMs = ns, endMs = ne)
                }
            }
        }
        clips.sortBy { it.startMs }
        return true
    }

    fun replaceClipSource(clipId: String, newSourceUri: String, newLabel: String): Boolean {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return false
        val c = clips[idx]
        if (getTrackState(c.trackType).isLocked) return false
        clips[idx] = c.copy(sourceUri = newSourceUri, label = newLabel)
        return true
    }

    /**
     * Trims clip start while enforcing:
     * 0 <= trimInMs < trimOutMs <= sourceDurationMs, startMs >= 0, endMs - startMs >= 300ms.
     */
    fun trimStart(clipId: String, deltaMs: Long): Boolean {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return false
        val c = clips[idx]
        if (getTrackState(c.trackType).isLocked) return false
        val minDelta = maxOf(-c.startMs, -c.trimInMs)
        val maxDelta = minOf(c.endMs - c.startMs - 300L, c.trimOutMs - c.trimInMs - 300L)
        if (maxDelta < minDelta) return false
        val clampedDelta = deltaMs.coerceIn(minDelta, maxDelta)
        clips[idx] = c.copy(
            startMs = c.startMs + clampedDelta,
            trimInMs = c.trimInMs + clampedDelta
        )
        return true
    }

    /**
     * Trims clip end while enforcing:
     * 0 <= trimInMs < trimOutMs <= sourceDurationMs, endMs - startMs >= 300ms.
     */
    fun trimEnd(clipId: String, deltaMs: Long): Boolean {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return false
        val c = clips[idx]
        if (getTrackState(c.trackType).isLocked) return false
        val effectiveSourceDur = maxOf(c.sourceDurationMs, c.trimOutMs)
        val minDelta = maxOf(c.startMs + 300L - c.endMs, c.trimInMs + 300L - c.trimOutMs)
        val maxDelta = effectiveSourceDur - c.trimOutMs
        val clampedDelta = deltaMs.coerceIn(minDelta, maxOf(minDelta, maxDelta))
        clips[idx] = c.copy(
            endMs = c.endMs + clampedDelta,
            trimOutMs = c.trimOutMs + clampedDelta,
            sourceDurationMs = effectiveSourceDur
        )
        return true
    }

    fun addMarker(timeMs: Long) {
        val t = timeMs.coerceAtLeast(0L)
        if (markersMs.none { kotlin.math.abs(it - t) <= 100L }) {
            markersMs.add(t)
            markersMs.sort()
        }
    }

    fun removeMarkerNear(timeMs: Long, toleranceMs: Long = 150L): Boolean =
        markersMs.removeAll { kotlin.math.abs(it - timeMs) <= toleranceMs }

    fun getMarkers(): List<Long> = markersMs.toList()

    fun snapToNearest(
        targetMs: Long,
        beatMarkersMs: List<Long> = emptyList(),
        thresholdMs: Long = 160L
    ): Long {
        val candidates = mutableListOf<Long>()
        candidates.add(0L)
        clips.forEach {
            candidates.add(it.startMs)
            candidates.add(it.endMs)
        }
        candidates.addAll(beatMarkersMs)
        candidates.addAll(markersMs)
        val nearest = candidates.minByOrNull { kotlin.math.abs(it - targetMs) } ?: return targetMs
        return if (kotlin.math.abs(nearest - targetMs) <= thresholdMs) nearest else targetMs
    }

    fun moveClipOrder(clipId: String, delta: Int): Boolean {
        val target = clips.firstOrNull { it.id == clipId } ?: return false
        val trackClips = clips.filter { it.trackType == target.trackType }.sortedBy { it.startMs }.toMutableList()
        val idx = trackClips.indexOfFirst { it.id == clipId }
        val newIdx = (idx + delta).coerceIn(0, trackClips.lastIndex)
        if (idx < 0 || idx == newIdx) return false
        val moving = trackClips.removeAt(idx)
        trackClips.add(newIdx, moving)
        var cursor = 0L
        val updated = trackClips.map { c ->
            val dur = (c.endMs - c.startMs).coerceAtLeast(200L)
            val nc = c.copy(startMs = cursor, endMs = cursor + dur)
            cursor += dur
            nc
        }
        clips.removeAll { it.trackType == target.trackType }
        clips.addAll(updated)
        return true
    }

    fun totalDurationMs(): Long = clips.maxOfOrNull { it.endMs } ?: 0L

    // === PRO NLE STATE (UNDO/REDO, SELECTION, IN/OUT LOOP) ===
    private val undoStack = ArrayDeque<V9TimelineSnapshot>()
    private val redoStack = ArrayDeque<V9TimelineSnapshot>()
    private val maxHistory = 40
    private val selectedClipIds = linkedSetOf<String>()
    private var inPointMs: Long? = null
    private var outPointMs: Long? = null

    fun pushUndo() {
        undoStack.addLast(createSnapshot())
        while (undoStack.size > maxHistory) undoStack.removeFirst()
        redoStack.clear()
    }

    fun canUndo(): Boolean = undoStack.isNotEmpty()
    fun canRedo(): Boolean = redoStack.isNotEmpty()

    fun undo(): Boolean {
        if (undoStack.isEmpty()) return false
        redoStack.addLast(createSnapshot())
        restoreSnapshot(undoStack.removeLast())
        return true
    }

    fun redo(): Boolean {
        if (redoStack.isEmpty()) return false
        undoStack.addLast(createSnapshot())
        restoreSnapshot(redoStack.removeLast())
        return true
    }

    // === MULTI-SELECTION ===
    fun selectClip(clipId: String, multiSelect: Boolean = false) {
        if (!multiSelect) selectedClipIds.clear()
        if (clips.any { it.id == clipId }) selectedClipIds.add(clipId)
    }

    fun clearSelection() = selectedClipIds.clear()
    fun getSelectedClipIds(): Set<String> = selectedClipIds.toSet()

    fun deleteSelected(): Int {
        if (selectedClipIds.isEmpty()) return 0
        pushUndo()
        val before = clips.size
        clips.removeAll { it.id in selectedClipIds && !it.isLocked }
        selectedClipIds.clear()
        return before - clips.size
    }

    // === CLIP PROPERTIES ===
    private fun updateClip(clipId: String, allowLocked: Boolean = false, transform: (V9TimelineClip) -> V9TimelineClip): Boolean {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return false
        val c = clips[idx]
        if (!allowLocked && (c.isLocked || getTrackState(c.trackType).isLocked)) return false
        pushUndo()
        clips[idx] = transform(c)
        return true
    }

    fun renameClip(clipId: String, newLabel: String): Boolean =
        if (newLabel.isBlank()) false else updateClip(clipId) { it.copy(label = newLabel.trim()) }

    fun setClipColorTag(clipId: String, colorTag: Int): Boolean =
        updateClip(clipId) { it.copy(colorTag = colorTag) }

    fun setClipLocked(clipId: String, locked: Boolean): Boolean =
        updateClip(clipId, allowLocked = true) { it.copy(isLocked = locked) }

    fun setClipDisabled(clipId: String, disabled: Boolean): Boolean =
        updateClip(clipId) { it.copy(isDisabled = disabled) }

    fun setClipSpeed(clipId: String, speed: Float): Boolean {
        val safeSpeed = speed.coerceIn(0.1f, 8f)
        return updateClip(clipId) { c ->
            val srcDur = (c.trimOutMs - c.trimInMs).coerceAtLeast(100L)
            val newDur = (srcDur / safeSpeed).toLong().coerceAtLeast(100L)
            c.copy(speed = safeSpeed, endMs = c.startMs + newDur)
        }
    }

    fun setClipVolume(clipId: String, volume: Float): Boolean =
        updateClip(clipId) { it.copy(volume = volume.coerceIn(0f, 4f)) }

    fun toggleReverse(clipId: String): Boolean =
        updateClip(clipId) { it.copy(isReversed = !it.isReversed) }

    fun moveClipTo(clipId: String, newStartMs: Long, targetTrack: V9TrackType? = null): Boolean {
        val safeStart = newStartMs.coerceAtLeast(0L)
        return updateClip(clipId) { c ->
            val dur = c.durationMs
            c.copy(
                startMs = safeStart,
                endMs = safeStart + dur,
                trackType = targetTrack ?: c.trackType
            )
        }
    }

    fun createFreezeFrameAt(playheadMs: Long, durationMs: Long = 2000L, trackType: V9TrackType = V9TrackType.VIDEO): V9TimelineClip? {
        val src = clips.firstOrNull { it.trackType == trackType && playheadMs in it.startMs..it.endMs } ?: return null
        if (src.isLocked || getTrackState(trackType).isLocked) return null
        pushUndo()
        val freezeDur = durationMs.coerceAtLeast(200L)
        val freezeClip = src.copy(
            id = UUID.randomUUID().toString(),
            label = "${src.label} (Freeze)",
            startMs = playheadMs,
            endMs = playheadMs + freezeDur,
            trimInMs = (playheadMs - src.startMs + src.trimInMs).coerceAtLeast(0L),
            trimOutMs = (playheadMs - src.startMs + src.trimInMs).coerceAtLeast(0L) + 40L,
            speed = 1f,
            isMuted = true,
            isFreezeFrame = true
        )
        // Shift downstream clips on the same track
        for (i in clips.indices) {
            val c = clips[i]
            if (c.trackType == trackType && c.id != src.id && c.startMs >= playheadMs) {
                clips[i] = c.copy(startMs = c.startMs + freezeDur, endMs = c.endMs + freezeDur)
            }
        }
        clips.add(freezeClip)
        return freezeClip
    }

    // === LINK / UNLINK & GROUPING ===
    fun linkClips(clipAId: String, clipBId: String): Boolean {
        val a = clips.indexOfFirst { it.id == clipAId }
        val b = clips.indexOfFirst { it.id == clipBId }
        if (a < 0 || b < 0 || a == b) return false
        pushUndo()
        clips[a] = clips[a].copy(linkedClipId = clipBId)
        clips[b] = clips[b].copy(linkedClipId = clipAId)
        return true
    }

    fun unlinkClip(clipId: String): Boolean {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return false
        val linked = clips[idx].linkedClipId ?: return false
        pushUndo()
        clips[idx] = clips[idx].copy(linkedClipId = null)
        val lIdx = clips.indexOfFirst { it.id == linked }
        if (lIdx >= 0) clips[lIdx] = clips[lIdx].copy(linkedClipId = null)
        return true
    }

    fun groupClips(ids: Collection<String>): String? {
        val valid = ids.filter { id -> clips.any { it.id == id } }
        if (valid.size < 2) return null
        pushUndo()
        val gId = "grp_${UUID.randomUUID().toString().take(8)}"
        for (i in clips.indices) {
            if (clips[i].id in valid) clips[i] = clips[i].copy(groupId = gId)
        }
        return gId
    }

    fun ungroupClips(groupId: String): Boolean {
        var changed = false
        for (i in clips.indices) {
            if (clips[i].groupId == groupId) {
                if (!changed) { pushUndo(); changed = true }
                clips[i] = clips[i].copy(groupId = null)
            }
        }
        return changed
    }

    // === PRO NLE: ROLL, SLIP, SLIDE, INSERT (RIPPLE), OVERWRITE ===
    fun rollEdit(leftClipId: String, rightClipId: String, deltaMs: Long): Boolean {
        val li = clips.indexOfFirst { it.id == leftClipId }
        val ri = clips.indexOfFirst { it.id == rightClipId }
        if (li < 0 || ri < 0 || deltaMs == 0L) return false
        val left = clips[li]; val right = clips[ri]
        if (left.isLocked || right.isLocked || left.trackType != right.trackType) return false
        if (getTrackState(left.trackType).isLocked) return false
        // Symmetrically clamp deltaMs to BOTH clips so total sequence duration never drifts
        val minDelta = maxOf(
            left.startMs + 100L - left.endMs,
            left.trimInMs + 100L - left.trimOutMs,
            -right.trimInMs
        )
        val maxDelta = minOf(
            left.sourceDurationMs - left.trimOutMs,
            right.endMs - 100L - right.startMs,
            right.trimOutMs - 100L - right.trimInMs
        )
        val applied = deltaMs.coerceIn(minDelta, maxOf(minDelta, maxDelta))
        if (applied == 0L) return false
        pushUndo()
        clips[li] = left.copy(endMs = left.endMs + applied, trimOutMs = left.trimOutMs + applied)
        clips[ri] = right.copy(startMs = right.startMs + applied, trimInMs = right.trimInMs + applied)
        return true
    }

    fun slipEdit(clipId: String, deltaMs: Long): Boolean {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0 || deltaMs == 0L) return false
        val c = clips[idx]
        if (c.isLocked || getTrackState(c.trackType).isLocked) return false
        val newIn = c.trimInMs + deltaMs
        val newOut = c.trimOutMs + deltaMs
        if (newIn < 0L || newOut > c.sourceDurationMs) return false
        pushUndo()
        clips[idx] = c.copy(trimInMs = newIn, trimOutMs = newOut)
        return true
    }

    fun slideEdit(clipId: String, deltaMs: Long): Boolean {
        val target = clips.firstOrNull { it.id == clipId } ?: return false
        if (target.isLocked || deltaMs == 0L) return false
        val ordered = clips.filter { it.trackType == target.trackType }.sortedBy { it.startMs }
        val pos = ordered.indexOfFirst { it.id == clipId }
        val newStart = target.startMs + deltaMs
        val newEnd = target.endMs + deltaMs
        if (newStart < 0L) return false
        val prev = if (pos > 0) ordered[pos - 1] else null
        val next = if (pos < ordered.lastIndex) ordered[pos + 1] else null
        if (prev != null && newStart - prev.startMs < 100L) return false
        if (next != null && next.endMs - newEnd < 100L) return false
        pushUndo()
        val ti = clips.indexOfFirst { it.id == target.id }
        clips[ti] = target.copy(startMs = newStart, endMs = newEnd)
        if (prev != null) {
            val pi = clips.indexOfFirst { it.id == prev.id }
            clips[pi] = prev.copy(endMs = newStart, trimOutMs = (prev.trimOutMs + deltaMs).coerceIn(prev.trimInMs + 100L, prev.sourceDurationMs))
        }
        if (next != null) {
            val ni = clips.indexOfFirst { it.id == next.id }
            clips[ni] = next.copy(startMs = newEnd, trimInMs = (next.trimInMs + deltaMs).coerceIn(0L, next.trimOutMs - 100L))
        }
        return true
    }

    fun insertClipRipple(newClip: V9TimelineClip): Boolean {
        if (getTrackState(newClip.trackType).isLocked) return false
        pushUndo()
        val dur = newClip.durationMs
        for (i in clips.indices) {
            val c = clips[i]
            if (c.trackType == newClip.trackType && c.startMs >= newClip.startMs) {
                clips[i] = c.copy(startMs = c.startMs + dur, endMs = c.endMs + dur)
            }
        }
        clips.add(newClip)
        return true
    }

    fun overwriteClip(newClip: V9TimelineClip): Boolean {
        if (getTrackState(newClip.trackType).isLocked) return false
        pushUndo()
        val nStart = newClip.startMs
        val nEnd = newClip.endMs
        val updated = mutableListOf<V9TimelineClip>()
        for (c in clips) {
            if (c.trackType != newClip.trackType || c.endMs <= nStart || c.startMs >= nEnd) {
                updated.add(c)
            } else {
                if (c.startMs < nStart) {
                    val leftDur = nStart - c.startMs
                    updated.add(c.copy(endMs = nStart, trimOutMs = (c.trimInMs + leftDur).coerceAtMost(c.sourceDurationMs)))
                }
                if (c.endMs > nEnd) {
                    val skip = nEnd - c.startMs
                    updated.add(c.copy(id = UUID.randomUUID().toString(), startMs = nEnd, trimInMs = (c.trimInMs + skip).coerceAtMost(c.trimOutMs - 100L)))
                }
            }
        }
        updated.add(newClip)
        clips.clear()
        clips.addAll(updated)
        return true
    }

    // === TRACK REORDERING ===
    fun reorderTrack(trackType: V9TrackType, newOrderIndex: Int): Boolean {
        val current = getTrackState(trackType)
        trackStates[trackType] = current.copy(orderIndex = newOrderIndex.coerceAtLeast(0))
        return true
    }

    // === NAVIGATION, FRAME STEP & IN/OUT LOOP ===
    fun stepFrame(playheadMs: Long, fps: Int = 30, deltaFrames: Int = 1): Long {
        val frameMs = (1000.0 / fps.coerceIn(12, 120)).toLong().coerceAtLeast(1L)
        return (playheadMs + deltaFrames * frameMs).coerceIn(0L, totalDurationMs().coerceAtLeast(0L))
    }

    fun previousEditPoint(playheadMs: Long, trackType: V9TrackType? = null): Long {
        val points = collectEditPoints(trackType)
        return points.lastOrNull { it < playheadMs - 5L } ?: 0L
    }

    fun nextEditPoint(playheadMs: Long, trackType: V9TrackType? = null): Long {
        val points = collectEditPoints(trackType)
        return points.firstOrNull { it > playheadMs + 5L } ?: totalDurationMs()
    }

    private fun collectEditPoints(trackType: V9TrackType?): List<Long> {
        val set = sortedSetOf<Long>(0L)
        clips.filter { trackType == null || it.trackType == trackType }.forEach {
            set.add(it.startMs); set.add(it.endMs)
        }
        set.addAll(markersMs)
        return set.toList()
    }

    fun setInPoint(ms: Long) { inPointMs = ms.coerceAtLeast(0L) }
    fun setOutPoint(ms: Long) { outPointMs = ms.coerceAtLeast(0L) }
    fun clearInOut() { inPointMs = null; outPointMs = null }
    fun getInPoint(): Long? = inPointMs
    fun getOutPoint(): Long? = outPointMs

    // === PHASE 1: DYNAMIC MULTI-TRACK REGISTRY (STABLE TRACK IDs) ===
    private val tracks = mutableListOf<V9TimelineTrack>().apply {
        V9TrackType.values().forEachIndexed { i, t ->
            add(V9TimelineTrack(trackId = "trk_${t.name.lowercase()}_0", name = t.label, type = t, orderIndex = i))
        }
    }

    fun getTracks(): List<V9TimelineTrack> = tracks.sortedBy { it.orderIndex }

    fun createTrack(type: V9TrackType, name: String = "${type.label} ${tracks.count { it.type == type } + 1}"): V9TimelineTrack {
        val trk = V9TimelineTrack(name = name, type = type, orderIndex = (tracks.maxOfOrNull { it.orderIndex } ?: -1) + 1)
        tracks.add(trk)
        return trk
    }

    fun deleteTrack(trackId: String): Boolean {
        val idx = tracks.indexOfFirst { it.trackId == trackId }
        if (idx < 0 || tracks.size <= 1) return false
        tracks.removeAt(idx)
        return true
    }

    fun duplicateTrack(trackId: String): V9TimelineTrack? {
        val src = tracks.firstOrNull { it.trackId == trackId } ?: return null
        val copy = src.copy(
            trackId = "trk_${UUID.randomUUID().toString().take(8)}",
            name = "${src.name} Copy",
            orderIndex = src.orderIndex + 1
        )
        tracks.add(copy)
        return copy
    }

    fun renameTrack(trackId: String, newName: String): Boolean =
        updateTrack(trackId) { if (newName.isBlank()) it else it.copy(name = newName.trim()) }

    fun setTrackHeight(trackId: String, heightDp: Float): Boolean =
        updateTrack(trackId) { it.copy(heightDp = heightDp.coerceIn(32f, 160f)) }

    fun setTrackColor(trackId: String, colorTag: Int): Boolean =
        updateTrack(trackId) { it.copy(colorTag = colorTag) }

    fun setTrackSyncLock(trackId: String, syncLocked: Boolean): Boolean =
        updateTrack(trackId) { it.copy(isSyncLocked = syncLocked) }

    fun setTrackTargeted(trackId: String, targeted: Boolean): Boolean =
        updateTrack(trackId) { it.copy(isTargeted = targeted) }

    fun groupTracks(trackIds: Collection<String>): String? {
        val valid = trackIds.filter { id -> tracks.any { it.trackId == id } }
        if (valid.size < 2) return null
        val gId = "tgrp_${UUID.randomUUID().toString().take(8)}"
        for (i in tracks.indices) if (tracks[i].trackId in valid) tracks[i] = tracks[i].copy(groupId = gId)
        return gId
    }

    private fun updateTrack(trackId: String, fn: (V9TimelineTrack) -> V9TimelineTrack): Boolean {
        val idx = tracks.indexOfFirst { it.trackId == trackId }
        if (idx < 0) return false
        tracks[idx] = fn(tracks[idx])
        return true
    }

    // === MARKER CRUD & NAVIGATION ===
    private val detailedMarkers = mutableListOf<V9ProTimelineMarker>()

    fun addNamedMarker(timeMs: Long, label: String = "Marker", colorTag: Int = 0): V9ProTimelineMarker {
        val m = V9ProTimelineMarker(timeMs = timeMs.coerceAtLeast(0L), label = label.ifBlank { "Marker" }, colorTag = colorTag)
        detailedMarkers.add(m)
        if (!markersMs.contains(m.timeMs)) markersMs.add(m.timeMs)
        return m
    }

    fun renameMarker(markerId: String, newLabel: String): Boolean {
        val idx = detailedMarkers.indexOfFirst { it.id == markerId }
        if (idx < 0 || newLabel.isBlank()) return false
        detailedMarkers[idx] = detailedMarkers[idx].copy(label = newLabel.trim())
        return true
    }

    fun deleteMarker(markerId: String): Boolean {
        val m = detailedMarkers.firstOrNull { it.id == markerId } ?: return false
        detailedMarkers.remove(m)
        markersMs.remove(m.timeMs)
        return true
    }

    fun getDetailedMarkers(): List<V9ProTimelineMarker> = detailedMarkers.sortedBy { it.timeMs }

    fun nextMarker(playheadMs: Long): Long? =
        (detailedMarkers.map { it.timeMs } + markersMs).distinct().sorted().firstOrNull { it > playheadMs + 5L }

    fun previousMarker(playheadMs: Long): Long? =
        (detailedMarkers.map { it.timeMs } + markersMs).distinct().sorted().lastOrNull { it < playheadMs - 5L }

    // === PRO NLE: CUT, LIFT, EXTRACT, REPLACE, GAPS, MULTI-TRACK RIPPLE ===
    fun cutClip(clipId: String): Boolean {
        if (!copyClip(clipId)) return false
        return rippleDelete(clipId)
    }

    fun replaceClipMedia(clipId: String, newUri: String, newLabel: String, newDurationMs: Long): Boolean {
        return updateClip(clipId) { c ->
            val targetDur = c.durationMs.coerceAtMost(newDurationMs.coerceAtLeast(100L))
            c.copy(
                sourceUri = newUri,
                label = newLabel.ifBlank { c.label },
                sourceDurationMs = newDurationMs.coerceAtLeast(100L),
                trimInMs = 0L,
                trimOutMs = targetDur
            )
        }
    }

    fun liftRange(startMs: Long, endMs: Long, trackType: V9TrackType): Boolean {
        if (endMs <= startMs || getTrackState(trackType).isLocked) return false
        pushUndo()
        val updated = mutableListOf<V9TimelineClip>()
        for (c in clips) {
            if (c.trackType != trackType || c.endMs <= startMs || c.startMs >= endMs) {
                updated.add(c)
            } else {
                if (c.startMs < startMs) {
                    val keep = startMs - c.startMs
                    updated.add(c.copy(endMs = startMs, trimOutMs = (c.trimInMs + keep).coerceAtMost(c.sourceDurationMs)))
                }
                if (c.endMs > endMs) {
                    val skip = endMs - c.startMs
                    updated.add(c.copy(id = UUID.randomUUID().toString(), startMs = endMs, trimInMs = (c.trimInMs + skip).coerceAtMost(c.trimOutMs - 100L)))
                }
            }
        }
        clips.clear(); clips.addAll(updated)
        return true
    }

    fun extractRange(startMs: Long, endMs: Long, trackType: V9TrackType): Boolean {
        if (!liftRange(startMs, endMs, trackType)) return false
        val gap = endMs - startMs
        for (i in clips.indices) {
            val c = clips[i]
            if (c.trackType == trackType && c.startMs >= endMs) {
                clips[i] = c.copy(startMs = (c.startMs - gap).coerceAtLeast(0L), endMs = (c.endMs - gap).coerceAtLeast(100L))
            }
        }
        return true
    }

    fun closeAllGaps(trackType: V9TrackType): Int {
        if (getTrackState(trackType).isLocked) return 0
        val ordered = clips.filter { it.trackType == trackType }.sortedBy { it.startMs }
        if (ordered.isEmpty()) return 0
        pushUndo()
        var cursor = 0L
        var closed = 0
        val updated = ordered.map { c ->
            if (c.startMs > cursor) closed++
            val dur = c.durationMs
            val nc = c.copy(startMs = cursor, endMs = cursor + dur)
            cursor += dur
            nc
        }
        clips.removeAll { it.trackType == trackType }
        clips.addAll(updated)
        return closed
    }

    fun createGapAt(timeMs: Long, gapDurationMs: Long, trackType: V9TrackType): Boolean {
        if (gapDurationMs <= 0L || getTrackState(trackType).isLocked) return false
        pushUndo()
        for (i in clips.indices) {
            val c = clips[i]
            if (c.trackType == trackType && c.startMs >= timeMs) {
                clips[i] = c.copy(startMs = c.startMs + gapDurationMs, endMs = c.endMs + gapDurationMs)
            }
        }
        return true
    }

    fun multiTrackRippleShift(fromMs: Long, deltaMs: Long): Int {
        if (deltaMs == 0L) return 0
        pushUndo()
        var shifted = 0
        for (i in clips.indices) {
            val c = clips[i]
            if (c.isLocked || getTrackState(c.trackType).isLocked) continue
            if (c.startMs >= fromMs) {
                val ns = (c.startMs + deltaMs).coerceAtLeast(0L)
                clips[i] = c.copy(startMs = ns, endMs = ns + c.durationMs)
                shifted++
            }
        }
        return shifted
    }

    fun toggleClipSelection(clipId: String): Boolean {
        if (clips.none { it.id == clipId }) return false
        return if (clipId in selectedClipIds) {
            selectedClipIds.remove(clipId)
            false
        } else {
            selectedClipIds.add(clipId)
            true
        }
    }

    fun selectAllOnTrack(trackType: V9TrackType): Int {
        selectedClipIds.clear()
        clips.filter { it.trackType == trackType }.forEach { selectedClipIds.add(it.id) }
        return selectedClipIds.size
    }

    fun selectRange(startMs: Long, endMs: Long, trackType: V9TrackType? = null): Int {
        val s = minOf(startMs, endMs)
        val e = maxOf(startMs, endMs)
        selectedClipIds.clear()
        clips.filter {
            (trackType == null || it.trackType == trackType) && it.endMs > s && it.startMs < e
        }.forEach { selectedClipIds.add(it.id) }
        return selectedClipIds.size
    }

    fun batchUpdateSelected(transform: (V9TimelineClip) -> V9TimelineClip): Int {
        if (selectedClipIds.isEmpty()) return 0
        pushUndo()
        var count = 0
        for (i in clips.indices) {
            val c = clips[i]
            if (c.id in selectedClipIds && !c.isLocked && !getTrackState(c.trackType).isLocked) {
                clips[i] = transform(c)
                count++
            }
        }
        return count
    }

    fun msToFrame(ms: Long, fps: Int = 30): Long {
        val safeFps = fps.coerceIn(1, 120)
        return ((ms.coerceAtLeast(0L) * safeFps) / 1000.0).roundToLong()
    }

    fun frameToMs(frame: Long, fps: Int = 30): Long {
        val safeFps = fps.coerceIn(1, 120)
        return ((frame.coerceAtLeast(0L) * 1000.0) / safeFps).roundToLong()
    }

    fun snapToFrameGrid(ms: Long, fps: Int = 30): Long = frameToMs(msToFrame(ms, fps), fps)

    fun snapToEnhancedPoints(
        targetMs: Long,
        playheadMs: Long = 0L,
        beatMarkersMs: List<Long> = emptyList(),
        fps: Int = 30,
        snapToFrame: Boolean = false,
        thresholdMs: Long = 160L
    ): Long {
        val candidates = mutableListOf<Long>()
        candidates.add(0L)
        if (playheadMs >= 0L) candidates.add(playheadMs)
        inPointMs?.let { candidates.add(it) }
        outPointMs?.let { candidates.add(it) }
        clips.forEach {
            candidates.add(it.startMs)
            candidates.add(it.endMs)
        }
        candidates.addAll(beatMarkersMs)
        candidates.addAll(markersMs)
        detailedMarkers.forEach { candidates.add(it.timeMs) }
        val nearest = candidates.minByOrNull { kotlin.math.abs(it - targetMs) }
        val snapped = if (nearest != null && kotlin.math.abs(nearest - targetMs) <= thresholdMs) {
            nearest
        } else {
            targetMs
        }
        return if (snapToFrame) snapToFrameGrid(snapped, fps) else snapped.coerceAtLeast(0L)
    }

    fun validateIntegrity(): List<String> {
        val issues = mutableListOf<String>()
        val ids = mutableSetOf<String>()
        clips.forEach { c ->
            if (!ids.add(c.id)) issues.add("Duplicate clip ID: ${c.id}")
            if (c.endMs <= c.startMs) issues.add("Invalid duration on ${c.label} (${c.startMs}..${c.endMs})")
            if (c.trimOutMs < c.trimInMs) issues.add("Invalid trim range on ${c.label}")
        }
        return issues
    }
}
