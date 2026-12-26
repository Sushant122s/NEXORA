package com.acf.standalone.v9.engine

import android.content.Context
import android.media.MediaPlayer
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

data class NexoraAudioEqState(
    val bassDb: Float = 0f,
    val midDb: Float = 0f,
    val trebleDb: Float = 0f,
    val noiseGate: Float = 0f,
    val presetId: String = "flat"
) {
    fun isActive(): Boolean =
        abs(bassDb) > 0.25f || abs(midDb) > 0.25f || abs(trebleDb) > 0.25f || noiseGate > 0.02f

    fun toJson(): JSONObject = JSONObject().apply {
        put("bassDb", bassDb.toDouble())
        put("midDb", midDb.toDouble())
        put("trebleDb", trebleDb.toDouble())
        put("noiseGate", noiseGate.toDouble())
        put("presetId", presetId)
    }

    companion object {
        val presets = listOf(
            "flat" to NexoraAudioEqState(0f, 0f, 0f, 0f, "flat"),
            "bass" to NexoraAudioEqState(6f, 0f, 1f, 0f, "bass"),
            "vocal" to NexoraAudioEqState(-3f, 5f, 3f, 0.15f, "vocal"),
            "podcast" to NexoraAudioEqState(2f, 4f, 2f, 0.25f, "podcast"),
            "cinema" to NexoraAudioEqState(5f, 1f, 4f, 0f, "cinema"),
            "phone" to NexoraAudioEqState(-8f, 6f, -6f, 0.1f, "phone")
        )

        fun fromJson(obj: JSONObject?): NexoraAudioEqState {
            if (obj == null) return NexoraAudioEqState()
            return NexoraAudioEqState(
                bassDb = obj.optDouble("bassDb", 0.0).toFloat().coerceIn(-10f, 10f),
                midDb = obj.optDouble("midDb", 0.0).toFloat().coerceIn(-10f, 10f),
                trebleDb = obj.optDouble("trebleDb", 0.0).toFloat().coerceIn(-10f, 10f),
                noiseGate = obj.optDouble("noiseGate", 0.0).toFloat().coerceIn(0f, 1f),
                presetId = obj.optString("presetId", "flat")
            )
        }
    }
}

data class NexoraSfxClip(
    val id: String,
    val sfxId: String,
    val label: String,
    val startMs: Long,
    val durationMs: Long,
    val volume: Float = 0.85f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("sfxId", sfxId)
        put("label", label)
        put("startMs", startMs)
        put("durationMs", durationMs)
        put("volume", volume.toDouble())
    }

    companion object {
        fun fromJson(o: JSONObject): NexoraSfxClip = NexoraSfxClip(
            id = o.optString("id", "sfx_${System.currentTimeMillis()}"),
            sfxId = o.optString("sfxId", "whoosh"),
            label = o.optString("label", "Whoosh"),
            startMs = o.optLong("startMs", 0L),
            durationMs = o.optLong("durationMs", 500L),
            volume = o.optDouble("volume", 0.85).toFloat().coerceIn(0.1f, 1f)
        )

        fun listToJsonString(list: List<NexoraSfxClip>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString()
        }

        fun listFromJsonString(raw: String): List<NexoraSfxClip> {
            if (raw.isBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { fromJson(arr.getJSONObject(it)) }
            }.getOrDefault(emptyList())
        }
    }
}

data class SfxCatalogEntry(
    val id: String,
    val icon: String,
    val label: String,
    val durationMs: Long
)

object NexoraSfxSynthesizer {
    private const val SAMPLE_RATE = 44100

    val catalog = listOf(
        SfxCatalogEntry("whoosh", "💨", "Whoosh", 650L),
        SfxCatalogEntry("bass_drop", "💥", "Bass Drop", 900L),
        SfxCatalogEntry("pop", "🫧", "Pop", 220L),
        SfxCatalogEntry("click", "🖱", "Click", 90L),
        SfxCatalogEntry("riser", "📈", "Riser", 1400L),
        SfxCatalogEntry("bell", "🔔", "Bell", 1100L),
        SfxCatalogEntry("glitch", "⚡", "Glitch", 400L),
        SfxCatalogEntry("applause", "👏", "Clap", 450L)
    )

    fun generatePcmSamples(sfxId: String, sampleRate: Int = SAMPLE_RATE): ShortArray {
        val entry = catalog.firstOrNull { it.id == sfxId } ?: catalog.first()
        val numSamples = ((entry.durationMs * sampleRate) / 1000L).toInt().coerceAtLeast(1000)
        val out = ShortArray(numSamples)
        val rng = Random(sfxId.hashCode().toLong())
        var lpState = 0.0
        var phase = 0.0

        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val p = i.toDouble() / numSamples
            val sample = when (sfxId) {
                "whoosh" -> {
                    val env = sin(PI * p).pow(1.4)
                    val noise = rng.nextDouble() * 2.0 - 1.0
                    val cutoff = 0.04 + 0.32 * sin(PI * p)
                    lpState += cutoff * (noise - lpState)
                    lpState * env * 0.85
                }
                "bass_drop" -> {
                    val freq = 125.0 * exp(-2.4 * p) + 32.0
                    phase += 2.0 * PI * freq / sampleRate
                    val env = exp(-2.8 * p)
                    val punch = if (p < 0.03) (rng.nextDouble() * 2.0 - 1.0) * (1.0 - p / 0.03) * 0.4 else 0.0
                    (sin(phase) * env + punch) * 0.92
                }
                "pop" -> {
                    val freq = 240.0 + 540.0 * p
                    phase += 2.0 * PI * freq / sampleRate
                    val env = sin(PI * p) * exp(-2.0 * p)
                    sin(phase) * env * 0.9
                }
                "click" -> {
                    val env = exp(-28.0 * p)
                    val tone = sin(2.0 * PI * 1850.0 * t)
                    val noise = (rng.nextDouble() * 2.0 - 1.0) * 0.6
                    (tone * 0.6 + noise) * env * 0.9
                }
                "riser" -> {
                    val freq = 160.0 + 1350.0 * p * p
                    phase += 2.0 * PI * freq / sampleRate
                    val env = (p.pow(1.5)) * (1.0 - if (p > 0.92) (p - 0.92) / 0.08 else 0.0)
                    val shimmer = sin(phase * 2.0) * 0.35
                    (sin(phase) * 0.65 + shimmer) * env * 0.82
                }
                "bell" -> {
                    val env = exp(-4.2 * p)
                    val f1 = sin(2.0 * PI * 880.0 * t)
                    val f2 = sin(2.0 * PI * 1760.0 * t) * 0.45 * exp(-2.5 * p)
                    val f3 = sin(2.0 * PI * 2637.0 * t) * 0.25 * exp(-4.0 * p)
                    (f1 + f2 + f3) * env * 0.65
                }
                "glitch" -> {
                    val step = (p * 14.0).toInt()
                    val gate = if (step % 2 == 0) 1.0 else 0.2
                    val freq = 320.0 + (step * 173 % 900)
                    phase += 2.0 * PI * freq / sampleRate
                    val raw = if (sin(phase) > 0) 0.7 else -0.7
                    raw * gate * (1.0 - p * 0.5) * 0.72
                }
                "applause" -> {
                    val burst1 = exp(-35.0 * abs(p - 0.08))
                    val burst2 = exp(-30.0 * abs(p - 0.19))
                    val burst3 = exp(-25.0 * abs(p - 0.32))
                    val tail = exp(-5.0 * p) * 0.35
                    val env = (burst1 + burst2 * 0.85 + burst3 * 0.7 + tail).coerceAtMost(1.0)
                    val noise = rng.nextDouble() * 2.0 - 1.0
                    lpState += 0.28 * (noise - lpState)
                    (noise - lpState * 0.5) * env * 0.85
                }
                else -> sin(2.0 * PI * 440.0 * t) * exp(-4.0 * p) * 0.6
            }
            val clamped = (sample * 32767.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = clamped.toShort()
        }
        return out
    }

    fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int = SAMPLE_RATE) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }
        val pcmBuf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) pcmBuf.putShort(s)
        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            fos.write(pcmBuf.array())
            fos.flush()
        }
    }

    fun ensureSfxWavFile(context: Context, sfxId: String): File {
        val dir = File(context.filesDir, "nexora_sfx").apply { mkdirs() }
        val f = File(dir, "sfx_${sfxId}.wav")
        if (!f.exists() || f.length() < 100L) {
            writeWavFile(f, generatePcmSamples(sfxId))
        }
        return f
    }

    fun previewSfx(context: Context, sfxId: String, volume: Float = 0.9f) {
        Thread {
            runCatching {
                val wav = ensureSfxWavFile(context, sfxId)
                val mp = MediaPlayer()
                mp.setDataSource(wav.absolutePath)
                val v = volume.coerceIn(0.1f, 1f)
                mp.setVolume(v, v)
                mp.setOnCompletionListener { runCatching { it.release() } }
                mp.setOnErrorListener { p, _, _ -> runCatching { p.release() }; true }
                mp.prepare()
                mp.start()
            }
        }.start()
    }

    fun buildTimedSfxMixWav(context: Context, clips: List<NexoraSfxClip>, totalDurationMs: Long): File? {
        if (clips.isEmpty() || totalDurationMs <= 0L) return null
        val cappedMs = totalDurationMs.coerceIn(500L, 180_000L)
        val totalSamples = ((cappedMs * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1000)
        val mix = IntArray(totalSamples)
        val cache = mutableMapOf<String, ShortArray>()

        for (clip in clips) {
            val pcm = cache.getOrPut(clip.sfxId) { generatePcmSamples(clip.sfxId) }
            val startIdx = ((clip.startMs.coerceAtLeast(0L) * SAMPLE_RATE) / 1000L).toInt()
            val gain = clip.volume.coerceIn(0.1f, 1f)
            for (i in pcm.indices) {
                val dst = startIdx + i
                if (dst >= totalSamples) break
                mix[dst] += (pcm[i] * gain).toInt()
            }
        }
        val outSamples = ShortArray(totalSamples) { idx ->
            mix[idx].coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        val outFile = File(context.cacheDir, "nexora_sfx_mix_${System.currentTimeMillis()}.wav")
        writeWavFile(outFile, outSamples, SAMPLE_RATE)
        return outFile
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class EqNoiseGateAudioProcessor(
    private val eq: NexoraAudioEqState
) : BaseAudioProcessor() {

    private var lpState: FloatArray = FloatArray(2)
    private var hpPrevIn: FloatArray = FloatArray(2)
    private var hpPrevOut: FloatArray = FloatArray(2)

    private val bassGain = 10f.pow(eq.bassDb.coerceIn(-10f, 10f) / 20f)
    private val midGain = 10f.pow(eq.midDb.coerceIn(-10f, 10f) / 20f)
    private val trebleGain = 10f.pow(eq.trebleDb.coerceIn(-10f, 10f) / 20f)
    private val gateThreshold = (eq.noiseGate.coerceIn(0f, 1f) * 2600f)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        val ch = inputAudioFormat.channelCount.coerceAtLeast(1)
        lpState = FloatArray(ch)
        hpPrevIn = FloatArray(ch)
        hpPrevOut = FloatArray(ch)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val outBuffer = replaceOutputBuffer(remaining).order(ByteOrder.LITTLE_ENDIAN)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val frameCount = remaining / (2 * channels)
        val inLe = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        val lpAlpha = 0.045f
        val hpAlpha = 0.72f

        for (f in 0 until frameCount) {
            for (ch in 0 until channels) {
                val x = inLe.short.toFloat()
                val low = lpState[ch] + lpAlpha * (x - lpState[ch])
                lpState[ch] = low
                val high = hpAlpha * (hpPrevOut[ch] + x - hpPrevIn[ch])
                hpPrevIn[ch] = x
                hpPrevOut[ch] = high
                val mid = x - low - high

                var y = low * bassGain + mid * midGain + high * trebleGain
                if (gateThreshold > 20f && abs(y) < gateThreshold) {
                    val ratio = (abs(y) / gateThreshold).coerceIn(0f, 1f)
                    y *= ratio * ratio
                }
                val s = y.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                outBuffer.putShort(s)
            }
        }
        inputBuffer.position(inputBuffer.limit())
        outBuffer.flip()
    }

    override fun onFlush() {
        lpState.fill(0f)
        hpPrevIn.fill(0f)
        hpPrevOut.fill(0f)
    }
}
