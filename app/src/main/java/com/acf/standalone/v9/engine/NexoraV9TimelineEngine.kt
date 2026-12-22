package com.acf.standalone.v9.engine

import java.util.UUID

enum class V9TrackType(val label: String) {
    VIDEO("Video"),
    OVERLAY("PIP"),
    AUDIO("Audio"),
    TEXT("Text")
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
    val sourceDurationMs: Long = trimOutMs.coerceAtLeast(100L)
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(100L)
}

data class V9TimelineSnapshot(
    val clips: List<V9TimelineClip>,
    val markersMs: List<Long>,
    val trackStates: Map<V9TrackType, V9TrackState> = emptyMap()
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
            trackStates = trackStates.toMap()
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
}
