package com.acf.standalone.v9.engine

import android.media.audiofx.Equalizer

data class NexoraEqVariant(
    val id: String,
    val name: String,
    /** Normalized 5-band gains in range -1.0f..1.0f (Sub, Low, Mid, High-Mid, Air) */
    val bands: List<Float>
)

object NexoraV9EqPresets {
    val variants: List<NexoraEqVariant> = listOf(
        NexoraEqVariant("flat", "Studio Flat", listOf(0f, 0f, 0f, 0f, 0f)),
        NexoraEqVariant("bass_boost", "Bass Boost", listOf(0.90f, 0.65f, 0f, -0.10f, 0.05f)),
        NexoraEqVariant("deep_sub", "Deep Sub", listOf(1.00f, 0.50f, -0.15f, -0.20f, -0.10f)),
        NexoraEqVariant("vocal_clarity", "Vocal Clarity", listOf(-0.25f, -0.10f, 0.65f, 0.55f, 0.20f)),
        NexoraEqVariant("pop", "Pop Punch", listOf(0.25f, 0.40f, -0.10f, 0.35f, 0.50f)),
        NexoraEqVariant("rock", "Rock Drive", listOf(0.55f, 0.30f, -0.20f, 0.45f, 0.65f)),
        NexoraEqVariant("hiphop", "Hip-Hop 808", listOf(0.95f, 0.60f, -0.05f, 0.25f, 0.40f)),
        NexoraEqVariant("lofi", "Lo-Fi Chill", listOf(0.35f, 0.20f, -0.10f, -0.45f, -0.75f)),
        NexoraEqVariant("treble_crisp", "Treble Crisp", listOf(-0.10f, -0.05f, 0.10f, 0.60f, 0.90f)),
        NexoraEqVariant("acoustic", "Acoustic Warm", listOf(0.20f, 0.35f, 0.25f, 0.40f, 0.30f)),
        NexoraEqVariant("cinema", "Cinematic", listOf(0.75f, 0.35f, 0.10f, 0.30f, 0.60f)),
        NexoraEqVariant("night", "Night Mode", listOf(-0.40f, -0.15f, 0.45f, 0.30f, -0.20f)),
        NexoraEqVariant("podcast", "Podcast Voice", listOf(-0.50f, -0.10f, 0.70f, 0.45f, 0.10f)),
        NexoraEqVariant("warm_vinyl", "Warm Vinyl", listOf(0.45f, 0.40f, 0.15f, -0.20f, -0.45f)),
        NexoraEqVariant("edm", "EDM Club", listOf(0.85f, 0.45f, -0.25f, 0.40f, 0.75f)),
        NexoraEqVariant("rnb", "R&B Smooth", listOf(0.60f, 0.40f, 0.15f, 0.20f, 0.35f)),
        NexoraEqVariant("classical", "Classical", listOf(0.25f, 0.10f, -0.10f, 0.25f, 0.45f)),
        NexoraEqVariant("live_stage", "Live Stage", listOf(0.40f, 0.20f, 0.10f, 0.50f, 0.65f)),
        NexoraEqVariant("vintage_radio", "Vintage Radio", listOf(-0.85f, -0.45f, 0.85f, 0.55f, -0.75f)),
        NexoraEqVariant("phone_boost", "Phone Boost", listOf(-0.30f, 0.15f, 0.55f, 0.75f, 0.45f))
    )

    fun applyToSession(sessionId: Int, eqState: NexoraAudioEqState): Equalizer? {
        if (sessionId <= 0) return null
        return runCatching {
            val eq = Equalizer(0, sessionId)
            val range = eq.bandLevelRange
            val minDb = range[0].toInt()
            val maxDb = range[1].toInt()
            val count = eq.numberOfBands.toInt()
            val active = eqState.isActive()
            eq.enabled = active
            if (active && count > 0) {
                val low = eqState.bassDb.coerceIn(-12f, 12f) / 12f
                val mid = eqState.midDb.coerceIn(-12f, 12f) / 12f
                val high = eqState.trebleDb.coerceIn(-12f, 12f) / 12f
                for (b in 0 until count) {
                    val pos = if (count == 1) 0.5f else b.toFloat() / (count - 1).toFloat()
                    val norm = when {
                        pos < 0.33f -> low
                        pos < 0.66f -> mid
                        else -> high
                    }
                    val target = if (norm >= 0f) (norm * maxDb).toInt() else (-norm * minDb).toInt()
                    eq.setBandLevel(b.toShort(), target.coerceIn(minDb, maxDb).toShort())
                }
            }
            eq
        }.getOrNull()
    }
}
