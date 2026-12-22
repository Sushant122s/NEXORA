package com.acf.standalone.v9.ai

import androidx.compose.ui.graphics.Color

/**
 * NEXORA V9 — Pillar 4: Karaoke / Word-by-Word Highlighted Captions Engine
 * Optimized for clean floating Devanagari & Roman typography without heavy boxes.
 */
data class V9WordTiming(
    val word: String,
    val startMs: Long,
    val endMs: Long
)

data class V9CaptionStylePreset(
    val id: String,
    val name: String,
    val baseColor: Color,
    val highlightColor: Color,
    val shadowColor: Color,
    val fontSizeSp: Float = 18f
)

object NexoraV9KaraokeEngine {

    val stylePresets = listOf(
        V9CaptionStylePreset(
            id = "minimal_white",
            name = "Minimal White",
            baseColor = Color.White.copy(alpha = 0.72f),
            highlightColor = Color.White,
            shadowColor = Color.Black.copy(alpha = 0.9f),
            fontSizeSp = 18f
        ),
        V9CaptionStylePreset(
            id = "shayari_gold",
            name = "Shayari Gold",
            baseColor = Color.White.copy(alpha = 0.78f),
            highlightColor = Color(0xFFFBBF24),
            shadowColor = Color.Black.copy(alpha = 0.92f),
            fontSizeSp = 20f
        ),
        V9CaptionStylePreset(
            id = "neon_sky",
            name = "Neon Sky",
            baseColor = Color.White.copy(alpha = 0.7f),
            highlightColor = Color(0xFF38BDF8),
            shadowColor = Color(0xFF0C4A6E).copy(alpha = 0.9f),
            fontSizeSp = 19f
        ),
        V9CaptionStylePreset(
            id = "rose_glow",
            name = "Rose Glow",
            baseColor = Color.White.copy(alpha = 0.75f),
            highlightColor = Color(0xFFF472B6),
            shadowColor = Color.Black.copy(alpha = 0.9f),
            fontSizeSp = 19f
        )
    )

    /**
     * Splits a CaptionSegment into weighted word-by-word timings.
     */
    fun splitToWords(segment: CaptionSegment): List<V9WordTiming> {
        val rawWords = segment.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (rawWords.isEmpty()) return emptyList()

        val totalDur = (segment.endMs - segment.startMs).coerceAtLeast(rawWords.size * 100L)
        val totalWeight = rawWords.sumOf { it.length.coerceAtLeast(2) }.toFloat()

        val out = mutableListOf<V9WordTiming>()
        var cursor = segment.startMs
        rawWords.forEachIndexed { idx, w ->
            val weight = w.length.coerceAtLeast(2).toFloat() / totalWeight
            val wDur = (totalDur * weight).toLong().coerceAtLeast(80L)
            val end = if (idx == rawWords.lastIndex) segment.endMs else (cursor + wDur).coerceAtMost(segment.endMs)
            out.add(V9WordTiming(word = w, startMs = cursor, endMs = end))
            cursor = end
        }
        return out
    }

    /**
     * Returns the index of the currently spoken word at playheadMs, or -1 if outside range.
     */
    fun activeWordIndex(words: List<V9WordTiming>, playheadMs: Long): Int {
        return words.indexOfFirst { playheadMs in it.startMs..it.endMs }
    }
}
