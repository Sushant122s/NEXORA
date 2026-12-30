package com.acf.standalone.v9.ui

import android.content.Context
import androidx.compose.ui.geometry.Offset
import com.acf.standalone.v9.engine.NexoraAtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs

data class SavedExtrasState(
    val clipExtras: Map<String, ClipProExtras> = emptyMap(),
    val tracks: List<NexoraTrackMeta> = defaultTrackMetas(),
    val stickers: List<NexoraStickerItem> = emptyList(),
    val strokes: List<NexoraDrawStroke> = emptyList(),
    val clipCombos: Map<String, Pair<ComboAnimPreset, Long>> = emptyMap(),
    val clipStabilize: Map<String, StabilizeLevel> = emptyMap()
)

object NexoraExtrasPersistence {
    const val SCHEMA_VERSION = 2

    internal fun safeExtrasFileName(projectKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(projectKey.toByteArray(Charsets.UTF_8))
        val hex = digest.take(8).joinToString("") { "%02x".format(it) }
        return "extras_$hex.json"
    }

    internal fun legacyExtrasFileName(projectKey: String): String {
        val mag = abs(projectKey.hashCode().toLong())
        return "extras_$mag.json"
    }

    private fun extrasDir(context: Context): File =
        File(context.filesDir, "nexora_v9_projects").apply { mkdirs() }

    private fun extrasFile(context: Context, projectKey: String): File =
        File(extrasDir(context), safeExtrasFileName(projectKey))

    private fun legacyExtrasFile(context: Context, projectKey: String): File =
        File(extrasDir(context), legacyExtrasFileName(projectKey))

    fun save(context: Context, projectKey: String, state: SavedExtrasState): Boolean {
        return try {
            val root = JSONObject()
            root.put("version", SCHEMA_VERSION)
            root.put("savedAt", System.currentTimeMillis())

            val extrasObj = JSONObject()
            state.clipExtras.forEach { (clipId, ex) ->
                extrasObj.put(
                    clipId,
                    JSONObject().apply {
                        put("maskShape", ex.mask.shape.name)
                        put("maskSize", ex.mask.size.toDouble())
                        put("maskFeather", ex.mask.feather.toDouble())
                        put("maskInvert", ex.mask.invert)
                        put("inAnim", ex.anim.inAnim.name)
                        put("outAnim", ex.anim.outAnim.name)
                        put("animDurMs", ex.anim.durationMs)
                        put("speedCurve", ex.speedCurve.name)
                        put("chromaEnabled", ex.chromaEnabled)
                        put("chromaColor", ex.chromaColor)
                        put("chromaStrength", ex.chromaStrength.toDouble())
                        put("cropRatio", ex.cropRatio)
                        put("reversed", ex.reversed)
                        put("eqPreset", ex.eqPreset.name)
                        put("reduceNoise", ex.reduceNoise)
                        put("enhanceVoice", ex.enhanceVoice)
                        put("audioPan", ex.audioPan.toDouble())
                        put("audioPitch", ex.audioPitch.toDouble())
                        put("proFxId", ex.proFxId)
                        put("proInAnimId", ex.proInAnimId)
                        put("proOutAnimId", ex.proOutAnimId)
                        put("proComboAnimId", ex.proComboAnimId)
                        put("proOutTransitionId", ex.proOutTransitionId)
                        put("proTransitionDurationMs", ex.proTransitionDurationMs)
                    }
                )
            }
            root.put("clipExtras", extrasObj)

            val trArr = JSONArray()
            state.tracks.forEach { t ->
                trArr.put(
                    JSONObject().apply {
                        put("id", t.id)
                        put("name", t.name)
                        put("colorArgb", t.colorArgb)
                        put("hidden", t.hidden)
                        put("locked", t.locked)
                        put("heightDp", t.heightDp)
                    }
                )
            }
            root.put("tracks", trArr)

            val stArr = JSONArray()
            state.stickers.forEach { st ->
                stArr.put(
                    JSONObject().apply {
                        put("id", st.id)
                        put("glyph", st.glyph)
                        put("startTimelineMs", st.startTimelineMs)
                        put("durationMs", st.durationMs)
                        put("xNorm", st.xNorm.toDouble())
                        put("yNorm", st.yNorm.toDouble())
                        put("scale", st.scale.toDouble())
                    }
                )
            }
            root.put("stickers", stArr)

            val drArr = JSONArray()
            state.strokes.forEach { sk ->
                val pts = JSONArray()
                sk.points.forEach { pt ->
                    pts.put(JSONObject().apply {
                        put("x", pt.x.toDouble())
                        put("y", pt.y.toDouble())
                    })
                }
                drArr.put(
                    JSONObject().apply {
                        put("id", sk.id)
                        put("colorArgb", sk.colorArgb)
                        put("strokeWidth", sk.strokeWidth.toDouble())
                        put("points", pts)
                    }
                )
            }
            root.put("strokes", drArr)

            val combosObj = JSONObject()
            state.clipCombos.forEach { (clipId, pair) ->
                if (pair.first != ComboAnimPreset.NONE) {
                    combosObj.put(
                        clipId,
                        JSONObject().apply {
                            put("preset", pair.first.name)
                            put("durationMs", pair.second.coerceIn(500L, 10000L))
                        }
                    )
                }
            }
            root.put("clipCombos", combosObj)

            val stabObj = JSONObject()
            state.clipStabilize.forEach { (clipId, lvl) ->
                if (lvl != StabilizeLevel.NONE) {
                    stabObj.put(clipId, lvl.name)
                }
            }
            root.put("clipStabilize", stabObj)

            NexoraAtomicFile.writeUtf8Atomic(extrasFile(context, projectKey), root.toString())
        } catch (_: Exception) {
            false
        }
    }

    fun load(context: Context, projectKey: String): SavedExtrasState? {
        return NexoraAtomicFile.readWithRecovery(
            target = extrasFile(context, projectKey),
            legacyFallbacks = listOf(legacyExtrasFile(context, projectKey))
        ) { raw ->
            val root = JSONObject(raw)

            val clipExtras = mutableMapOf<String, ClipProExtras>()
            val exObj = root.optJSONObject("clipExtras")
            exObj?.keys()?.forEach { clipId ->
                val o = exObj.optJSONObject(clipId) ?: return@forEach
                clipExtras[clipId] = ClipProExtras(
                    mask = ClipMaskConfig(
                        shape = runCatching { NexoraMaskShape.valueOf(o.optString("maskShape")) }.getOrDefault(NexoraMaskShape.NONE),
                        size = o.optDouble("maskSize", 0.55).toFloat(),
                        feather = o.optDouble("maskFeather", 0.08).toFloat(),
                        invert = o.optBoolean("maskInvert", false)
                    ),
                    anim = ClipAnimConfig(
                        inAnim = runCatching { ClipAnimMode.valueOf(o.optString("inAnim")) }.getOrDefault(ClipAnimMode.NONE),
                        outAnim = runCatching { ClipAnimMode.valueOf(o.optString("outAnim")) }.getOrDefault(ClipAnimMode.NONE),
                        durationMs = o.optLong("animDurMs", 600L)
                    ),
                    speedCurve = runCatching { SpeedCurvePreset.valueOf(o.optString("speedCurve")) }.getOrDefault(SpeedCurvePreset.NORMAL),
                    chromaEnabled = o.optBoolean("chromaEnabled", false),
                    chromaColor = o.optString("chromaColor", "Green"),
                    chromaStrength = o.optDouble("chromaStrength", 0.35).toFloat(),
                    cropRatio = o.optString("cropRatio", "Free"),
                    reversed = o.optBoolean("reversed", false),
                    eqPreset = runCatching { AudioEqPreset.valueOf(o.optString("eqPreset")) }.getOrDefault(AudioEqPreset.FLAT),
                    reduceNoise = o.optBoolean("reduceNoise", false),
                    enhanceVoice = o.optBoolean("enhanceVoice", false),
                    audioPan = o.optDouble("audioPan", 0.0).toFloat(),
                    audioPitch = o.optDouble("audioPitch", 1.0).toFloat(),
                    proFxId = o.optString("proFxId", ""),
                    proInAnimId = o.optString("proInAnimId", ""),
                    proOutAnimId = o.optString("proOutAnimId", ""),
                    proComboAnimId = o.optString("proComboAnimId", ""),
                    proOutTransitionId = o.optString("proOutTransitionId", ""),
                    proTransitionDurationMs = o.optLong("proTransitionDurationMs", 500L).coerceIn(100L, 3000L)
                )
            }

            val tracks = mutableListOf<NexoraTrackMeta>()
            val trArr = root.optJSONArray("tracks") ?: JSONArray()
            for (i in 0 until trArr.length()) {
                val o = trArr.getJSONObject(i)
                tracks.add(
                    NexoraTrackMeta(
                        id = o.optString("id"),
                        name = o.optString("name", "Track"),
                        colorArgb = o.optLong("colorArgb", 0xFF334155L),
                        hidden = o.optBoolean("hidden", false),
                        locked = o.optBoolean("locked", false),
                        heightDp = o.optInt("heightDp", 44)
                    )
                )
            }

            val stickers = mutableListOf<NexoraStickerItem>()
            val stArr = root.optJSONArray("stickers") ?: JSONArray()
            for (i in 0 until stArr.length()) {
                val o = stArr.getJSONObject(i)
                stickers.add(
                    NexoraStickerItem(
                        id = o.optString("id"),
                        glyph = o.optString("glyph", "✨"),
                        startTimelineMs = o.optLong("startTimelineMs"),
                        durationMs = o.optLong("durationMs", 3000L),
                        xNorm = o.optDouble("xNorm", 0.0).toFloat(),
                        yNorm = o.optDouble("yNorm", 0.0).toFloat(),
                        scale = o.optDouble("scale", 1.0).toFloat()
                    )
                )
            }

            val strokes = mutableListOf<NexoraDrawStroke>()
            val drArr = root.optJSONArray("strokes") ?: JSONArray()
            for (i in 0 until drArr.length()) {
                val o = drArr.getJSONObject(i)
                val pts = mutableListOf<Offset>()
                val pArr = o.optJSONArray("points") ?: JSONArray()
                for (j in 0 until pArr.length()) {
                    val po = pArr.getJSONObject(j)
                    pts.add(Offset(po.optDouble("x", 0.0).toFloat(), po.optDouble("y", 0.0).toFloat()))
                }
                if (pts.size > 1) {
                    strokes.add(
                        NexoraDrawStroke(
                            id = o.optString("id"),
                            colorArgb = o.optLong("colorArgb", 0xFF22D3EEL),
                            strokeWidth = o.optDouble("strokeWidth", 8.0).toFloat(),
                            points = pts
                        )
                    )
                }
            }

            val clipCombos = mutableMapOf<String, Pair<ComboAnimPreset, Long>>()
            val comboObj = root.optJSONObject("clipCombos")
            comboObj?.keys()?.forEach { clipId ->
                val co = comboObj.optJSONObject(clipId) ?: return@forEach
                val preset = runCatching { ComboAnimPreset.valueOf(co.optString("preset")) }.getOrDefault(ComboAnimPreset.NONE)
                val dur = co.optLong("durationMs", 2500L).coerceIn(500L, 10000L)
                if (preset != ComboAnimPreset.NONE) {
                    clipCombos[clipId] = preset to dur
                }
            }

            val clipStabilize = mutableMapOf<String, StabilizeLevel>()
            val stabObj = root.optJSONObject("clipStabilize")
            stabObj?.keys()?.forEach { clipId ->
                val lvl = runCatching { StabilizeLevel.valueOf(stabObj.optString(clipId)) }.getOrDefault(StabilizeLevel.NONE)
                if (lvl != StabilizeLevel.NONE) {
                    clipStabilize[clipId] = lvl
                }
            }

            SavedExtrasState(
                clipExtras = clipExtras,
                tracks = if (tracks.isNotEmpty()) tracks else defaultTrackMetas(),
                stickers = stickers,
                strokes = strokes,
                clipCombos = clipCombos,
                clipStabilize = clipStabilize
            )
        }
    }

    fun delete(context: Context, projectKey: String): Boolean =
        NexoraAtomicFile.deleteAll(
            target = extrasFile(context, projectKey),
            legacyFiles = listOf(legacyExtrasFile(context, projectKey))
        )
}
