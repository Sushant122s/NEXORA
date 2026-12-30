package com.acf.standalone.v9.ui

import android.content.Context
import android.net.Uri
import com.acf.standalone.v9.engine.NexoraAtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs

data class SavedProjectState(
    val clips: List<EditorClip>,
    val audioClips: List<EditorAudioClip>,
    val textItems: List<EditorTextItem>,
    val effectItems: List<EditorEffectItem>,
    val overlayItems: List<EditorOverlayItem>,
    val markers: List<TimelineMarker>,
    val mainTrackMuted: Boolean,
    val audioTrackMuted: Boolean,
    val audioTrackSolo: Boolean,
    val aspect: PreviewAspect,
    val canvasBg: CanvasBackgroundState
)

object NexoraProjectPersistence {
    const val SCHEMA_VERSION = 3

    private fun projectsDir(context: Context): File =
        File(context.filesDir, "nexora_v9_projects").apply { mkdirs() }

    /**
     * Deterministic collision-resistant filename using SHA-256 prefix.
     * Avoids `hashCode()` collisions and `abs(Int.MIN_VALUE)` overflow.
     */
    internal fun safeProjectFileName(projectKey: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(projectKey.toByteArray(Charsets.UTF_8))
        val hex = digest.take(8).joinToString("") { "%02x".format(it) }
        return "proj_$hex.json"
    }

    /**
     * Legacy v1 filename kept strictly for read/delete backwards compatibility.
     */
    internal fun legacyProjectFileName(projectKey: String): String {
        val mag = abs(projectKey.hashCode().toLong())
        return "proj_$mag.json"
    }

    private fun projectFile(context: Context, projectKey: String): File =
        File(projectsDir(context), safeProjectFileName(projectKey))

    private fun legacyProjectFile(context: Context, projectKey: String): File =
        File(projectsDir(context), legacyProjectFileName(projectKey))

    fun save(context: Context, projectKey: String, state: SavedProjectState): Boolean {
        return try {
            val root = JSONObject()
            root.put("version", SCHEMA_VERSION)
            root.put("savedAt", System.currentTimeMillis())
            root.put("mainTrackMuted", state.mainTrackMuted)
            root.put("audioTrackMuted", state.audioTrackMuted)
            root.put("audioTrackSolo", state.audioTrackSolo)
            root.put("aspect", state.aspect.name)

            val bgObj = JSONObject().apply {
                put("mode", state.canvasBg.mode.name)
                put("colorArgb", state.canvasBg.colorArgb)
                put("gradientIndex", state.canvasBg.gradientIndex)
                put("blurIntensity", state.canvasBg.blurIntensity.toDouble())
            }
            root.put("canvasBg", bgObj)

            val clipsArr = JSONArray()
            state.clips.forEach { c ->
                val obj = JSONObject().apply {
                    put("id", c.id)
                    put("uri", c.uri.toString())
                    put("label", c.label)
                    put("sourceDurationMs", c.sourceDurationMs)
                    put("trimStartMs", c.trimStartMs)
                    put("trimEndMs", c.trimEndMs)
                    put("speed", c.speed.toDouble())
                    put("volume", c.volume.toDouble())
                    put("muted", c.muted)
                    put("opacity", c.opacity.toDouble())
                    put("rotationDeg", c.rotationDeg.toDouble())
                    put("flipH", c.flipH)
                    put("scale", c.scale.toDouble())
                    put("offsetX", c.offsetX.toDouble())
                    put("offsetY", c.offsetY.toDouble())
                    put("isFreezeFrame", c.isFreezeFrame)
                    put("freezeAtMs", c.freezeAtMs)
                    put("freezeDurationMs", c.freezeDurationMs)
                    put("isImage", c.isImage)
                    put("mimeType", c.mimeType)
                    put("locked", c.locked)
                    put("disabled", c.disabled)
                    put("isGap", c.isGap)
                    put("groupId", c.groupId ?: "")
                    put("colorTag", c.colorTag)
                    put("linkedAudioId", c.linkedAudioId ?: "")
                    put("filter", c.filter.name)
                    put("filterIntensity", c.filterIntensity.toDouble())
                    put("outTrType", c.outTransition.type.name)
                    put("outTrDur", c.outTransition.durationMs)
                    put("adjust", JSONObject().apply {
                        put("brightness", c.adjust.brightness.toDouble())
                        put("contrast", c.adjust.contrast.toDouble())
                        put("saturation", c.adjust.saturation.toDouble())
                        put("warmth", c.adjust.warmth.toDouble())
                        put("vignette", c.adjust.vignette.toDouble())
                        put("clarity", c.adjust.clarity.toDouble())
                        put("autoEnhance", c.adjust.autoEnhance)
                        put("lutPath", c.adjust.lutPath)
                        put("lutIntensity", c.adjust.lutIntensity.toDouble())
                    })
                    val kfArr = JSONArray()
                    c.keyframes.forEach { kf ->
                        kfArr.put(JSONObject().apply {
                            put("timeMs", kf.timeMs)
                            put("scale", kf.scale.toDouble())
                            put("offsetX", kf.offsetX.toDouble())
                            put("offsetY", kf.offsetY.toDouble())
                            put("rotationDeg", kf.rotationDeg.toDouble())
                            put("opacity", kf.opacity.toDouble())
                            put("easing", kf.easing.name)
                        })
                    }
                    put("keyframes", kfArr)
                }
                clipsArr.put(obj)
            }
            root.put("clips", clipsArr)

            val audioArr = JSONArray()
            state.audioClips.forEach { a ->
                audioArr.put(JSONObject().apply {
                    put("id", a.id)
                    put("uri", a.uri.toString())
                    put("label", a.label)
                    put("kind", a.kind.name)
                    put("startTimelineMs", a.startTimelineMs)
                    put("sourceDurationMs", a.sourceDurationMs)
                    put("trimStartMs", a.trimStartMs)
                    put("trimEndMs", a.trimEndMs)
                    put("volume", a.volume.toDouble())
                    put("fadeInMs", a.fadeInMs)
                    put("fadeOutMs", a.fadeOutMs)
                    put("speed", a.speed.toDouble())
                    put("muted", a.muted)
                    put("loop", a.loop)
                    put("linkedVideoClipId", a.linkedVideoClipId ?: "")
                    put("beatMarkersMs", JSONArray().apply { a.beatMarkersMs.forEach { put(it) } })
                })
            }
            root.put("audioClips", audioArr)

            val textArr = JSONArray()
            state.textItems.forEach { t ->
                textArr.put(JSONObject().apply {
                    put("id", t.id)
                    put("text", t.text)
                    put("startTimelineMs", t.startTimelineMs)
                    put("durationMs", t.durationMs)
                    put("xNorm", t.xNorm.toDouble())
                    put("yNorm", t.yNorm.toDouble())
                    put("fontSizeSp", t.fontSizeSp.toDouble())
                    put("colorArgb", t.colorArgb)
                    put("bgColorArgb", t.bgColorArgb)
                    put("bold", t.bold)
                    put("italic", t.italic)
                    put("animation", t.animation.name)
                    put("opacity", t.opacity.toDouble())
                    put("rotationDeg", t.rotationDeg.toDouble())
                })
            }
            root.put("textItems", textArr)

            val fxArr = JSONArray()
            state.effectItems.forEach { fx ->
                fxArr.put(JSONObject().apply {
                    put("id", fx.id)
                    put("preset", fx.preset.name)
                    put("startTimelineMs", fx.startTimelineMs)
                    put("durationMs", fx.durationMs)
                    put("intensity", fx.intensity.toDouble())
                    put("targetObject", fx.targetObject)
                })
            }
            root.put("effectItems", fxArr)

            val ovArr = JSONArray()
            state.overlayItems.forEach { ov ->
                ovArr.put(JSONObject().apply {
                    put("id", ov.id)
                    put("uri", ov.uri.toString())
                    put("label", ov.label)
                    put("isImage", ov.isImage)
                    put("startTimelineMs", ov.startTimelineMs)
                    put("durationMs", ov.durationMs)
                    put("xNorm", ov.xNorm.toDouble())
                    put("yNorm", ov.yNorm.toDouble())
                    put("scale", ov.scale.toDouble())
                    put("rotationDeg", ov.rotationDeg.toDouble())
                    put("opacity", ov.opacity.toDouble())
                    put("blendMode", ov.blendMode.name)
                    put("rowIndex", ov.rowIndex)
                    put("trimStartMs", ov.trimStartMs)
                    put("trimEndMs", ov.trimEndMs)
                    put("muted", ov.muted)
                    put("volume", ov.volume.toDouble())
                    put("visible", ov.visible)
                })
            }
            root.put("overlayItems", ovArr)

            val mkArr = JSONArray()
            state.markers.forEach { m ->
                mkArr.put(JSONObject().apply {
                    put("id", m.id)
                    put("timeMs", m.timeMs)
                    put("label", m.label)
                })
            }
            root.put("markers", mkArr)

            val target = projectFile(context, projectKey)
            val existingDisplayName = runCatching {
                if (target.exists()) JSONObject(target.readText()).optString("displayName", "").trim() else ""
            }.getOrDefault("")
            val resolvedName = existingDisplayName.ifBlank {
                state.clips.firstOrNull()?.label?.trim().orEmpty()
            }
            if (resolvedName.isNotEmpty()) {
                root.put("displayName", resolvedName)
            }
            NexoraAtomicFile.writeUtf8Atomic(target, root.toString())
        } catch (_: Exception) {
            false
        }
    }

    fun load(context: Context, projectKey: String): SavedProjectState? {
        val target = projectFile(context, projectKey)
        val legacy = legacyProjectFile(context, projectKey)
        val legacyList = if (legacy.name != target.name) listOf(legacy) else emptyList()
        return NexoraAtomicFile.readWithRecovery(target, legacyList) { raw ->
            parseProjectJson(raw)
        }
    }

    private fun parseProjectJson(raw: String): SavedProjectState? {
        return try {
            val root = JSONObject(raw)
            val clips = mutableListOf<EditorClip>()
            val cArr = root.optJSONArray("clips") ?: JSONArray()
            for (i in 0 until cArr.length()) {
                val o = cArr.getJSONObject(i)
                val adjO = o.optJSONObject("adjust")
                val kfs = mutableListOf<ClipKeyframe>()
                val kfArr = o.optJSONArray("keyframes") ?: JSONArray()
                for (k in 0 until kfArr.length()) {
                    val ko = kfArr.getJSONObject(k)
                    kfs.add(
                        ClipKeyframe(
                            timeMs = ko.optLong("timeMs"),
                            scale = ko.optDouble("scale", 1.0).toFloat(),
                            offsetX = ko.optDouble("offsetX", 0.0).toFloat(),
                            offsetY = ko.optDouble("offsetY", 0.0).toFloat(),
                            rotationDeg = ko.optDouble("rotationDeg", 0.0).toFloat(),
                            opacity = ko.optDouble("opacity", 1.0).toFloat(),
                            easing = runCatching { KeyframeEasing.valueOf(ko.optString("easing")) }.getOrDefault(KeyframeEasing.EASE_IN_OUT)
                        )
                    )
                }
                val clipUriStr = o.optString("uri")
                val clipLabel = o.optString("label", "clip")
                val clipMime = o.optString("mimeType", "")
                val clipIsImage = if (o.has("isImage")) {
                    o.optBoolean("isImage", false)
                } else {
                    NexoraMediaSourceRouter.isImageMedia(clipLabel, clipUriStr, clipMime.ifBlank { null })
                }
                clips.add(
                    EditorClip(
                        id = o.optString("id"),
                        uri = Uri.parse(clipUriStr),
                        label = clipLabel,
                        sourceDurationMs = o.optLong("sourceDurationMs", 5000L),
                        trimStartMs = o.optLong("trimStartMs", 0L),
                        trimEndMs = o.optLong("trimEndMs", 5000L),
                        speed = o.optDouble("speed", 1.0).toFloat(),
                        volume = o.optDouble("volume", 1.0).toFloat(),
                        muted = o.optBoolean("muted", false),
                        opacity = o.optDouble("opacity", 1.0).toFloat(),
                        rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
                        flipH = o.optBoolean("flipH", false),
                        scale = o.optDouble("scale", 1.0).toFloat(),
                        offsetX = o.optDouble("offsetX", 0.0).toFloat(),
                        offsetY = o.optDouble("offsetY", 0.0).toFloat(),
                        isFreezeFrame = o.optBoolean("isFreezeFrame", false),
                        freezeAtMs = o.optLong("freezeAtMs", 0L),
                        freezeDurationMs = o.optLong("freezeDurationMs", 3000L),
                        isImage = clipIsImage,
                        mimeType = clipMime,
                        locked = o.optBoolean("locked", false),
                        disabled = o.optBoolean("disabled", false),
                        isGap = o.optBoolean("isGap", false),
                        groupId = o.optString("groupId", "").takeIf { it.isNotBlank() },
                        colorTag = o.optInt("colorTag", 0),
                        linkedAudioId = o.optString("linkedAudioId", "").takeIf { it.isNotBlank() },
                        keyframes = kfs,
                        filter = runCatching { FilterPreset.valueOf(o.optString("filter")) }.getOrDefault(FilterPreset.NONE),
                        filterIntensity = o.optDouble("filterIntensity", 0.7).toFloat(),
                        adjust = if (adjO != null) ColorAdjustState(
                            brightness = adjO.optDouble("brightness", 0.0).toFloat(),
                            contrast = adjO.optDouble("contrast", 0.0).toFloat(),
                            saturation = adjO.optDouble("saturation", 0.0).toFloat(),
                            warmth = adjO.optDouble("warmth", 0.0).toFloat(),
                            vignette = adjO.optDouble("vignette", 0.0).toFloat(),
                            clarity = adjO.optDouble("clarity", 0.0).toFloat(),
                            autoEnhance = adjO.optBoolean("autoEnhance", false),
                            lutPath = adjO.optString("lutPath", ""),
                            lutIntensity = adjO.optDouble("lutIntensity", 1.0).toFloat().coerceIn(0f, 1f)
                        ) else ColorAdjustState(),
                        outTransition = ClipTransition(
                            type = runCatching { TransitionType.valueOf(o.optString("outTrType")) }.getOrDefault(TransitionType.NONE),
                            durationMs = o.optLong("outTrDur", 500L)
                        )
                    )
                )
            }
            if (clips.isEmpty()) return null

            val audioClips = mutableListOf<EditorAudioClip>()
            val aArr = root.optJSONArray("audioClips") ?: JSONArray()
            for (i in 0 until aArr.length()) {
                val o = aArr.getJSONObject(i)
                audioClips.add(
                    EditorAudioClip(
                        id = o.optString("id"),
                        uri = Uri.parse(o.optString("uri")),
                        label = o.optString("label", "audio"),
                        kind = runCatching { AudioTrackKind.valueOf(o.optString("kind")) }.getOrDefault(AudioTrackKind.MUSIC),
                        startTimelineMs = o.optLong("startTimelineMs"),
                        sourceDurationMs = o.optLong("sourceDurationMs", 8000L),
                        trimStartMs = o.optLong("trimStartMs"),
                        trimEndMs = o.optLong("trimEndMs", 8000L),
                        volume = o.optDouble("volume", 1.0).toFloat(),
                        fadeInMs = o.optLong("fadeInMs"),
                        fadeOutMs = o.optLong("fadeOutMs"),
                        speed = o.optDouble("speed", 1.0).toFloat(),
                        muted = o.optBoolean("muted", false),
                        loop = o.optBoolean("loop", false),
                        linkedVideoClipId = o.optString("linkedVideoClipId", "").takeIf { it.isNotBlank() },
                        beatMarkersMs = buildList {
                            val bArr = o.optJSONArray("beatMarkersMs")
                            if (bArr != null) {
                                for (b in 0 until bArr.length()) {
                                    add(bArr.optLong(b))
                                }
                            }
                        }
                    )
                )
            }

            val textItems = mutableListOf<EditorTextItem>()
            val tArr = root.optJSONArray("textItems") ?: JSONArray()
            for (i in 0 until tArr.length()) {
                val o = tArr.getJSONObject(i)
                textItems.add(
                    EditorTextItem(
                        id = o.optString("id"),
                        text = o.optString("text", "NEXORA"),
                        startTimelineMs = o.optLong("startTimelineMs"),
                        durationMs = o.optLong("durationMs", 3000L),
                        xNorm = o.optDouble("xNorm", 0.0).toFloat(),
                        yNorm = o.optDouble("yNorm", 0.25).toFloat(),
                        fontSizeSp = o.optDouble("fontSizeSp", 22.0).toFloat(),
                        colorArgb = o.optLong("colorArgb", 0xFFFFFFFF),
                        bgColorArgb = o.optLong("bgColorArgb", 0x99000000),
                        bold = o.optBoolean("bold", true),
                        italic = o.optBoolean("italic", false),
                        animation = runCatching { TextAnimType.valueOf(o.optString("animation")) }.getOrDefault(TextAnimType.FADE),
                        opacity = o.optDouble("opacity", 1.0).toFloat(),
                        rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat()
                    )
                )
            }

            val effectItems = mutableListOf<EditorEffectItem>()
            val fxArr = root.optJSONArray("effectItems") ?: JSONArray()
            for (i in 0 until fxArr.length()) {
                val o = fxArr.getJSONObject(i)
                effectItems.add(
                    EditorEffectItem(
                        id = o.optString("id"),
                        preset = runCatching { EffectPreset.valueOf(o.optString("preset")) }.getOrDefault(EffectPreset.SHAKE),
                        startTimelineMs = o.optLong("startTimelineMs"),
                        durationMs = o.optLong("durationMs", 3000L),
                        intensity = o.optDouble("intensity", 0.65).toFloat(),
                        targetObject = o.optString("targetObject", "Main video")
                    )
                )
            }

            val overlayItems = mutableListOf<EditorOverlayItem>()
            val ovArr = root.optJSONArray("overlayItems") ?: JSONArray()
            for (i in 0 until ovArr.length()) {
                val o = ovArr.getJSONObject(i)
                overlayItems.add(
                    EditorOverlayItem(
                        id = o.optString("id"),
                        uri = Uri.parse(o.optString("uri")),
                        label = o.optString("label", "overlay"),
                        isImage = o.optBoolean("isImage", true),
                        startTimelineMs = o.optLong("startTimelineMs"),
                        durationMs = o.optLong("durationMs", 3500L),
                        xNorm = o.optDouble("xNorm", 0.0).toFloat(),
                        yNorm = o.optDouble("yNorm", -0.15).toFloat(),
                        scale = o.optDouble("scale", 0.45).toFloat(),
                        rotationDeg = o.optDouble("rotationDeg", 0.0).toFloat(),
                        opacity = o.optDouble("opacity", 1.0).toFloat(),
                        blendMode = runCatching { OverlayBlendMode.valueOf(o.optString("blendMode")) }.getOrDefault(OverlayBlendMode.NORMAL),
                        rowIndex = o.optInt("rowIndex", 0),
                        trimStartMs = o.optLong("trimStartMs", 0L),
                        trimEndMs = o.optLong("trimEndMs", 0L),
                        muted = o.optBoolean("muted", true),
                        volume = o.optDouble("volume", 1.0).toFloat(),
                        visible = o.optBoolean("visible", true)
                    )
                )
            }

            val markers = mutableListOf<TimelineMarker>()
            val mArr = root.optJSONArray("markers") ?: JSONArray()
            for (i in 0 until mArr.length()) {
                val o = mArr.getJSONObject(i)
                markers.add(TimelineMarker(id = o.optString("id"), timeMs = o.optLong("timeMs"), label = o.optString("label", "M")))
            }

            val bgO = root.optJSONObject("canvasBg")
            val canvasBg = if (bgO != null) CanvasBackgroundState(
                mode = runCatching { CanvasBgMode.valueOf(bgO.optString("mode")) }.getOrDefault(CanvasBgMode.BLACK),
                colorArgb = bgO.optLong("colorArgb", 0xFF000000),
                gradientIndex = bgO.optInt("gradientIndex", 0),
                blurIntensity = bgO.optDouble("blurIntensity", 0.65).toFloat()
            ) else CanvasBackgroundState()

            SavedProjectState(
                clips = clips,
                audioClips = audioClips,
                textItems = textItems,
                effectItems = effectItems,
                overlayItems = overlayItems,
                markers = markers,
                mainTrackMuted = root.optBoolean("mainTrackMuted", false),
                audioTrackMuted = root.optBoolean("audioTrackMuted", false),
                audioTrackSolo = root.optBoolean("audioTrackSolo", false),
                aspect = runCatching { PreviewAspect.valueOf(root.optString("aspect")) }.getOrDefault(PreviewAspect.ORIGINAL),
                canvasBg = canvasBg
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun coverRefFile(context: Context, projectKey: String): File {
        val base = safeProjectFileName(projectKey).removeSuffix(".json")
        return File(projectsDir(context), "${base}_cover.txt")
    }

    /**
     * Saves a real cover PNG to Pictures/NEXORA/ and persists its association with [projectKey]
     * so reopening the project retains the saved cover reference.
     */
    fun saveProjectCoverBitmap(
        context: Context,
        projectKey: String,
        bmp: android.graphics.Bitmap,
        filePrefix: String = "NEXORA_Cover"
    ): Result<String> = runCatching {
        val fileName = "${filePrefix}_${System.currentTimeMillis()}.png"
        val savedRef = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/NEXORA")
                put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore insert failed")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    if (!bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)) {
                        error("PNG compression failed")
                    }
                } ?: error("OutputStream null")
                values.clear()
                values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
            uri.toString()
        } else {
            val dir = File(
                android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),
                "NEXORA"
            ).apply { mkdirs() }
            val outFile = File(dir, fileName)
            java.io.FileOutputStream(outFile).use { out ->
                if (!bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)) {
                    error("PNG compression failed")
                }
            }
            Uri.fromFile(outFile).toString()
        }
        NexoraAtomicFile.writeUtf8Atomic(coverRefFile(context, projectKey), savedRef)
        fileName
    }

    fun loadProjectCoverRef(context: Context, projectKey: String): String? =
        NexoraAtomicFile.readWithRecovery(coverRefFile(context, projectKey)) { raw ->
            raw.trim().takeIf { it.isNotEmpty() }
        }

    fun delete(context: Context, projectKey: String): Boolean {
        return runCatching {
            val target = projectFile(context, projectKey)
            val legacy = legacyProjectFile(context, projectKey)
            val legacyList = if (legacy.name != target.name) listOf(legacy) else emptyList()
            val coverOk = NexoraAtomicFile.deleteAll(coverRefFile(context, projectKey))
            NexoraAtomicFile.deleteAll(target, legacyList) && coverOk
        }.getOrDefault(false)
    }
}
