package com.acf.standalone.v9.engine

import android.net.Uri
import java.util.UUID

data class NexoraAudioClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val name: String,
    val startMs: Long,
    val endMs: Long,
    val sourceOffsetMs: Long = 0L,
    val volume: Float = 1f,
    val muted: Boolean = false
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)

    fun contains(timeMs: Long): Boolean = timeMs in startMs until endMs

    fun splitAt(timeMs: Long, minDurationMs: Long = 200L): Pair<NexoraAudioClip, NexoraAudioClip>? {
        if (timeMs - startMs < minDurationMs || endMs - timeMs < minDurationMs) return null
        val left = copy(endMs = timeMs)
        val right = copy(
            id = UUID.randomUUID().toString(),
            startMs = timeMs,
            sourceOffsetMs = sourceOffsetMs + (timeMs - startMs)
        )
        return left to right
    }
}

fun List<NexoraAudioClip>.splitClipAt(clipId: String?, playheadMs: Long): List<NexoraAudioClip> {
    if (isEmpty()) return this
    val targetIdx = if (clipId != null) {
        indexOfFirst { it.id == clipId && it.contains(playheadMs) }
    } else {
        indexOfFirst { it.contains(playheadMs) }
    }
    if (targetIdx < 0) return this
    val pair = this[targetIdx].splitAt(playheadMs) ?: return this
    return toMutableList().apply {
        removeAt(targetIdx)
        add(targetIdx, pair.first)
        add(targetIdx + 1, pair.second)
    }.sortedBy { it.startMs }
}
