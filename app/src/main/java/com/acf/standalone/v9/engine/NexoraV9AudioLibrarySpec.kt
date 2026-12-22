package com.acf.standalone.v9.engine

enum class V9MusicMood { TRENDING, CINEMATIC, EMOTIONAL, SAD, HAPPY, ACTION, HORROR, AMBIENT, INSTRUMENTAL }
enum class V9SfxType { WHOOSH, IMPACT, EXPLOSION, FOOTSTEPS, RAIN, THUNDER, WIND, CROWD, NOTIFICATION }

data class V9LibraryAudioItem(
    val id: String,
    val title: String,
    val isSfx: Boolean,
    val category: String,
    val durationMs: Long = 0L,
    val uriOrAssetPath: String = "",
    val favorite: Boolean = false
)

data class V9BeatMarkerSpec(
    val bpm: Float = 120f,
    val beatPositionsMs: List<Long> = emptyList(),
    val autoSyncEnabled: Boolean = false
) {
    fun generateEvenBeats(durationMs: Long): List<Long> {
        val safeBpm = bpm.coerceIn(40f, 240f)
        val intervalMs = (60_000f / safeBpm).toLong().coerceAtLeast(150L)
        val out = mutableListOf<Long>()
        var t = 0L
        while (t <= durationMs) {
            out.add(t)
            t += intervalMs
        }
        return out
    }
}
