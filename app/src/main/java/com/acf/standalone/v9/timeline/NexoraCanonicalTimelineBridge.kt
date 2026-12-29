package com.acf.standalone.v9.timeline

import com.acf.standalone.v9.engine.NexoraV9TimelineEngine
import com.acf.standalone.v9.engine.V9TimelineClip
import com.acf.standalone.v9.engine.V9TrackType
import com.acf.standalone.v9.ui.EditorAudioClip
import com.acf.standalone.v9.ui.EditorClip
import com.acf.standalone.v9.ui.EditorEffectItem
import com.acf.standalone.v9.ui.EditorOverlayItem
import com.acf.standalone.v9.ui.EditorTextItem
import com.acf.standalone.v9.ui.TimelineMarker
import java.util.UUID

/**
 * Edit interaction mode for the canonical TASK-0016 NLE Timeline.
 */
enum class TimelineEditMode(val label: String, val badge: String) {
    SELECT("Select", "↖"),
    ROLL("Roll", "⇿"),
    SLIP("Slip", "⇄"),
    SLIDE("Slide", "⇔")
}

/**
 * Single authoritative bridge between the active Compose editor state and
 * [NexoraV9TimelineEngine]. Every visible NLE timeline operation routes through
 * this bridge so there is ONE canonical editing engine instead of duplicate logic.
 */
object NexoraCanonicalTimelineBridge {

    const val MIN_CLIP_SPAN_MS = 300L

    /**
     * Populates a fresh [NexoraV9TimelineEngine] from the active editor's clip & marker lists.
     * Sequential main-track clips (including explicit gap placeholders) receive exact cumulative positions.
     */
    fun buildEngineFromEditor(
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip> = emptyList(),
        markers: List<TimelineMarker> = emptyList(),
        inPointMs: Long? = null,
        outPointMs: Long? = null
    ): NexoraV9TimelineEngine {
        val engine = NexoraV9TimelineEngine()
        var cursorMs = 0L
        clips.forEach { c ->
            val dur = c.timelineDurationMs.coerceAtLeast(100L)
            val end = cursorMs + dur
            val trimIn = c.trimStartMs.coerceAtLeast(0L)
            val trimOut = maxOf(c.trimEndMs, trimIn + 100L)
            engine.addClip(
                V9TimelineClip(
                    id = c.id,
                    label = c.label,
                    trackType = V9TrackType.VIDEO,
                    startMs = cursorMs,
                    endMs = end,
                    trimInMs = trimIn,
                    trimOutMs = trimOut,
                    sourceUri = c.uri.toString(),
                    isMuted = c.muted || c.isGap,
                    sourceDurationMs = maxOf(c.sourceDurationMs, trimOut),
                    speed = c.speed.coerceIn(0.25f, 4f),
                    volume = if (c.isGap) 0f else c.volume.coerceIn(0f, 1f),
                    isLocked = c.locked,
                    isDisabled = c.disabled || c.isGap,
                    colorTag = c.colorTag,
                    groupId = c.groupId,
                    linkedClipId = c.linkedAudioId,
                    isFreezeFrame = c.isFreezeFrame,
                    isImage = c.isImage,
                    mimeType = c.mimeType
                )
            )
            cursorMs = end
        }
        audioClips.forEach { a ->
            val dur = a.timelineDurationMs.coerceAtLeast(100L)
            val trimIn = a.trimStartMs.coerceAtLeast(0L)
            val trimOut = maxOf(a.trimEndMs, trimIn + 100L)
            engine.addClip(
                V9TimelineClip(
                    id = a.id,
                    label = a.label,
                    trackType = V9TrackType.AUDIO,
                    startMs = a.startTimelineMs.coerceAtLeast(0L),
                    endMs = a.startTimelineMs.coerceAtLeast(0L) + dur,
                    trimInMs = trimIn,
                    trimOutMs = trimOut,
                    sourceUri = a.uri.toString(),
                    isMuted = a.muted,
                    sourceDurationMs = maxOf(a.sourceDurationMs, trimOut),
                    speed = a.speed.coerceIn(0.5f, 2f),
                    volume = a.volume.coerceIn(0f, 2f),
                    linkedClipId = a.linkedVideoClipId
                )
            )
        }
        markers.forEach { m -> engine.addNamedMarker(m.timeMs, m.label) }
        if (inPointMs != null) engine.setInPoint(inPointMs)
        if (outPointMs != null) engine.setOutPoint(outPointMs)
        return engine
    }

    /**
     * Symmetric Roll Edit powered by [NexoraV9TimelineEngine.rollEdit].
     * Moves the cut boundary between clips[cutIndex] and clips[cutIndex + 1]
     * while preserving exact total sequence duration.
     */
    fun rollCut(clips: List<EditorClip>, cutIndex: Int, deltaMs: Long): List<EditorClip> {
        if (cutIndex < 0 || cutIndex >= clips.lastIndex || deltaMs == 0L) return clips
        val left = clips[cutIndex]
        val right = clips[cutIndex + 1]
        if (left.locked || right.locked || left.isFreezeFrame || right.isFreezeFrame || left.isGap || right.isGap) {
            return clips
        }
        val engine = buildEngineFromEditor(clips)
        if (!engine.rollEdit(left.id, right.id, deltaMs)) return clips
        val mapped = engine.getClips(V9TrackType.VIDEO).associateBy { it.id }
        return clips.map { c ->
            val v = mapped[c.id] ?: return@map c
            c.copy(
                trimStartMs = v.trimInMs.coerceIn(0L, c.sourceDurationMs - 100L),
                trimEndMs = v.trimOutMs.coerceIn(v.trimInMs + 100L, maxOf(c.sourceDurationMs, v.trimOutMs))
            )
        }
    }

    /**
     * Slip Edit powered by [NexoraV9TimelineEngine.slipEdit].
     * Shifts source in/out window inside the clip while keeping its timeline position & duration unchanged.
     */
    fun slipClip(clips: List<EditorClip>, clipId: String, deltaMs: Long): List<EditorClip> {
        val target = clips.firstOrNull { it.id == clipId } ?: return clips
        if (target.locked || target.isFreezeFrame || target.isImage || target.isGap || deltaMs == 0L) return clips
        val engine = buildEngineFromEditor(clips)
        if (!engine.slipEdit(clipId, deltaMs)) return clips
        val updated = engine.getClips(V9TrackType.VIDEO).firstOrNull { it.id == clipId } ?: return clips
        return clips.map { c ->
            if (c.id != clipId) c
            else c.copy(trimStartMs = updated.trimInMs, trimEndMs = updated.trimOutMs)
        }
    }

    /**
     * Slide Edit powered by [NexoraV9TimelineEngine.slideEdit].
     * Shifts clip left/right while adjusting neighboring clip boundaries to preserve surrounding timing.
     */
    fun slideClip(clips: List<EditorClip>, clipId: String, deltaMs: Long): List<EditorClip> {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0 || deltaMs == 0L) return clips
        val target = clips[idx]
        if (target.locked || target.isGap) return clips
        val engine = buildEngineFromEditor(clips)
        if (!engine.slideEdit(clipId, deltaMs)) return clips
        val mapped = engine.getClips(V9TrackType.VIDEO).associateBy { it.id }
        return clips.map { c ->
            val v = mapped[c.id] ?: return@map c
            c.copy(
                trimStartMs = v.trimInMs.coerceIn(0L, c.sourceDurationMs - 100L),
                trimEndMs = v.trimOutMs.coerceIn(v.trimInMs + 100L, maxOf(c.sourceDurationMs, v.trimOutMs))
            )
        }
    }

    /**
     * True Gap-Preserving Lift Edit: removes clip content from playback/export
     * while preserving its exact timeline slot duration as an explicit gap block.
     */
    fun liftClip(clips: List<EditorClip>, clipId: String): List<EditorClip> {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return clips
        val target = clips[idx]
        if (target.locked || target.isGap) return clips
        val gapDur = target.timelineDurationMs.coerceAtLeast(MIN_CLIP_SPAN_MS)
        val gapClip = target.copy(
            id = "gap_${UUID.randomUUID().toString().take(8)}",
            label = "GAP",
            isGap = true,
            disabled = true,
            muted = true,
            volume = 0f,
            speed = 1f,
            sourceDurationMs = gapDur,
            trimStartMs = 0L,
            trimEndMs = gapDur,
            isFreezeFrame = false
        )
        val out = clips.toMutableList()
        out[idx] = gapClip
        return out
    }

    /**
     * True NLE Extract Edit: removes the clip AND closes the gap, pulling downstream
     * audio clips earlier to maintain sync.
     */
    fun extractClip(
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip>,
        clipId: String,
        syncAudio: Boolean = true
    ): Pair<List<EditorClip>, List<EditorAudioClip>> {
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return clips to audioClips
        val target = clips[idx]
        if (target.locked) return clips to audioClips
        if (clips.size <= 1 && !target.isGap) return clips to audioClips
        val startMs = clips.take(idx).sumOf { it.timelineDurationMs }
        val removedDur = target.timelineDurationMs
        val engine = buildEngineFromEditor(clips, audioClips)
        if (!engine.extractRange(startMs, startMs + removedDur, V9TrackType.VIDEO)) {
            return clips to audioClips
        }
        val nextClips = clips.filterIndexed { i, _ -> i != idx }
        val nextAudios = if (syncAudio) {
            audioClips.map { a ->
                if (a.startTimelineMs >= startMs + removedDur) {
                    a.copy(startTimelineMs = (a.startTimelineMs - removedDur).coerceAtLeast(0L))
                } else a
            }
        } else audioClips
        return nextClips to nextAudios
    }

    /**
     * True Range Lift over [startMs, endMs]: splits at boundaries and turns the covered
     * segment into a real gap block while leaving downstream timing untouched.
     */
    fun liftRange(clips: List<EditorClip>, startMs: Long, endMs: Long): List<EditorClip> {
        val s = minOf(startMs, endMs).coerceAtLeast(0L)
        val e = maxOf(startMs, endMs)
        if (e - s < 100L) return clips
        val result = mutableListOf<EditorClip>()
        var cursor = 0L
        for (c in clips) {
            val dur = c.timelineDurationMs
            val cStart = cursor
            val cEnd = cursor + dur
            cursor = cEnd
            if (c.locked || cEnd <= s || cStart >= e) {
                result.add(c)
                continue
            }
            if (cStart < s) {
                val leftDur = s - cStart
                val leftSrc = (leftDur * c.speed).toLong().coerceAtLeast(100L)
                result.add(c.copy(trimEndMs = (c.trimStartMs + leftSrc).coerceAtMost(c.trimEndMs)))
            }
            val gapStart = maxOf(cStart, s)
            val gapEnd = minOf(cEnd, e)
            val gapDur = (gapEnd - gapStart).coerceAtLeast(100L)
            result.add(
                c.copy(
                    id = "gap_${UUID.randomUUID().toString().take(8)}",
                    label = "GAP",
                    isGap = true,
                    disabled = true,
                    muted = true,
                    volume = 0f,
                    speed = 1f,
                    sourceDurationMs = gapDur,
                    trimStartMs = 0L,
                    trimEndMs = gapDur,
                    isFreezeFrame = false
                )
            )
            if (cEnd > e) {
                val skipDur = e - cStart
                val skipSrc = (skipDur * c.speed).toLong()
                val newIn = (c.trimStartMs + skipSrc).coerceAtMost((c.trimEndMs - 100L).coerceAtLeast(c.trimStartMs))
                result.add(c.copy(id = UUID.randomUUID().toString(), trimStartMs = newIn))
            }
        }
        return result
    }

    /**
     * Inserts an explicit blank gap block after [afterClipIndex] (or at end if invalid).
     */
    fun insertGapAfter(clips: List<EditorClip>, afterClipIndex: Int, gapDurationMs: Long = 1000L): List<EditorClip> {
        if (clips.isEmpty() || gapDurationMs < 200L) return clips
        val ref = clips.getOrNull(afterClipIndex) ?: clips.last()
        val gap = ref.copy(
            id = "gap_${UUID.randomUUID().toString().take(8)}",
            label = "GAP",
            isGap = true,
            disabled = true,
            muted = true,
            volume = 0f,
            speed = 1f,
            sourceDurationMs = gapDurationMs,
            trimStartMs = 0L,
            trimEndMs = gapDurationMs,
            isFreezeFrame = false,
            groupId = null
        )
        val out = clips.toMutableList()
        val insertPos = (afterClipIndex + 1).coerceIn(0, out.size)
        out.add(insertPos, gap)
        return out
    }

    /**
     * Closes all video gap placeholders AND optionally packs audio clips end-to-end.
     */
    fun closeAllVideoGaps(clips: List<EditorClip>): List<EditorClip> =
        clips.filter { !it.isGap }

    fun closeAllAudioGaps(audioClips: List<EditorAudioClip>): List<EditorAudioClip> {
        var cursor = 0L
        return audioClips.sortedBy { it.startTimelineMs }.map { a ->
            val next = a.copy(startTimelineMs = cursor)
            cursor += a.timelineDurationMs
            next
        }
    }

    /**
     * Reorders a clip left (-1) or right (+1) via [NexoraV9TimelineEngine.moveClipOrder].
     */
    fun moveClipOrder(clips: List<EditorClip>, clipId: String, delta: Int): List<EditorClip> {
        val target = clips.firstOrNull { it.id == clipId } ?: return clips
        if (target.locked) return clips
        val engine = buildEngineFromEditor(clips)
        if (!engine.moveClipOrder(clipId, delta)) return clips
        val byId = clips.associateBy { it.id }
        return engine.getClips(V9TrackType.VIDEO).mapNotNull { byId[it.id] }
    }

    fun groupClips(clips: List<EditorClip>, ids: Set<String>): Pair<List<EditorClip>, String?> {
        val valid = ids.filter { id -> clips.any { it.id == id } }.toSet()
        if (valid.size < 2) return clips to null
        val gid = "grp_${UUID.randomUUID().toString().take(8)}"
        return clips.map { if (it.id in valid) it.copy(groupId = gid) else it } to gid
    }

    fun ungroupClips(clips: List<EditorClip>, groupId: String): List<EditorClip> =
        clips.map { if (it.groupId == groupId) it.copy(groupId = null) else it }

    fun batchDeleteSelected(clips: List<EditorClip>, selectedIds: Set<String>): List<EditorClip> {
        if (selectedIds.isEmpty()) return clips
        val remaining = clips.filter { it.id !in selectedIds || it.locked }
        return if (remaining.isEmpty()) clips else remaining
    }

    fun batchDuplicateSelected(clips: List<EditorClip>, selectedIds: Set<String>): List<EditorClip> {
        if (selectedIds.isEmpty()) return clips
        val out = mutableListOf<EditorClip>()
        clips.forEach { c ->
            out.add(c)
            if (c.id in selectedIds && !c.isGap) {
                out.add(c.copy(id = UUID.randomUUID().toString(), label = "${c.label} Copy"))
            }
        }
        return out
    }

    fun collectAllEditPoints(
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip>,
        markers: List<TimelineMarker>
    ): List<Long> {
        val pts = sortedSetOf(0L)
        var cursor = 0L
        clips.forEach {
            pts.add(cursor)
            cursor += it.timelineDurationMs
            pts.add(cursor)
        }
        audioClips.forEach {
            pts.add(it.startTimelineMs)
            pts.add(it.endTimelineMs)
        }
        markers.forEach { pts.add(it.timeMs.coerceAtLeast(0L)) }
        return pts.toList()
    }

    fun nextEditPointMs(
        playheadMs: Long,
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip>,
        markers: List<TimelineMarker>,
        totalDurationMs: Long
    ): Long = collectAllEditPoints(clips, audioClips, markers)
        .firstOrNull { it > playheadMs + 10L } ?: totalDurationMs

    fun prevEditPointMs(
        playheadMs: Long,
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip>,
        markers: List<TimelineMarker>
    ): Long = collectAllEditPoints(clips, audioClips, markers)
        .lastOrNull { it < playheadMs - 10L } ?: 0L

    /**
     * Enhanced magnetic snap using [NexoraV9TimelineEngine.snapToEnhancedPoints].
     */
    fun snapMs(
        targetMs: Long,
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip>,
        markers: List<TimelineMarker>,
        playheadMs: Long,
        fps: Int,
        thresholdMs: Long = 160L
    ): Long {
        val beatMarkers = audioClips.flatMap { ac ->
            ac.beatMarkersMs.map { ac.startTimelineMs + it }
        }
        val engine = buildEngineFromEditor(clips, audioClips, markers)
        return engine.snapToEnhancedPoints(
            targetMs = targetMs,
            playheadMs = playheadMs,
            beatMarkersMs = beatMarkers,
            fps = fps,
            snapToFrame = false,
            thresholdMs = thresholdMs
        )
    }

    /**
     * Computes exact timeline start offset for each clip (including gap blocks).
     */
    fun clipTimelineOffsets(clips: List<EditorClip>): List<Pair<Long, Long>> {
        var cursor = 0L
        return clips.map { c ->
            val start = cursor
            val end = cursor + c.timelineDurationMs
            cursor = end
            start to end
        }
    }

    /**
     * Computes total timeline duration across all canonical tracks.
     */
    fun totalTimelineDurationMs(
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip>,
        textItems: List<EditorTextItem>,
        effectItems: List<EditorEffectItem>,
        overlayItems: List<EditorOverlayItem>
    ): Long = maxOf(
        clips.sumOf { it.timelineDurationMs },
        audioClips.maxOfOrNull { it.endTimelineMs } ?: 0L,
        textItems.maxOfOrNull { it.endTimelineMs } ?: 0L,
        effectItems.maxOfOrNull { it.endTimelineMs } ?: 0L,
        overlayItems.maxOfOrNull { it.endTimelineMs } ?: 0L,
        500L
    )
}
