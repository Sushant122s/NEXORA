package com.acf.standalone.v9.engine

import android.content.Context
import com.acf.standalone.v9.ui.V9RenderSnapshot
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class V9DraftData(
    val schemaVersion: Int = 10,
    val videoUriString: String?,
    val snapshot: V9RenderSnapshot,
    val beatMarkersMs: List<Long> = emptyList(),
    val attachedAudioUriString: String? = null,
    val rotationDeg: Float = 0f,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    val maskType: Int = 0,
    val textOffsetX: Float = 0f,
    val textOffsetY: Float = 0f,
    val pipOffsetX: Float = 0f,
    val pipOffsetY: Float = 0f,
    val overlayOpacity: Float = 0.9f,
    val karaokeOn: Boolean = false,
    val karaokePresetId: String = "shayari_gold",
    val canvasRatio: String = "Original",
    val activeTransitionId: String = "none",
    val activeAnimationId: String = "none",
    val clipAnimationsJson: String = "",
    val clipEffectsJson: String = "",
    val keyframeTimesMs: List<Long> = emptyList(),
    val keyframes: List<V9Keyframe> = emptyList(),
    val overlayVideoUriString: String? = null,
    val overlayImageUriString: String? = null,
    val clips: List<V9TimelineClip> = emptyList(),
    val shakeEnabled: Boolean = false,
    val shakeStartMs: Long = 0L,
    val shakeEndMs: Long = 4000L,
    val shakeIntensity: Float = 0.55f,
    val activeAnimMode: String = "In",
    val activeAnimDurationMs: Long = 1500L,
    val canvasZoom: Float = 1f,
    val activeTransitionName: String = "None",
    val activeTransitionDurationMs: Long = 600L,
    val activeEffectTrackType: String = "Shake",
    val activeSticker: String = "",
    val stickerOffsetX: Float = 0f,
    val stickerOffsetY: Float = -40f,
    val stickerScale: Float = 1f,
    val canvasBgName: String = "Black",
    val clipOpacity: Float = 1f,
    val mainClipMuted: Boolean = false,
    val audioMuted: Boolean = false,
    val audioFadeMs: Long = 0L,
    val overlayScale: Float = 1f,
    val overlayMuted: Boolean = true,
    val overlayStartMs: Long = 0L,
    val overlayEndMs: Long = 5000L,
    val overlaySpliceName: String = "Normal",
    val voiceFxId: String = "normal",
    val voicePitch: Float = 1f,
    val exportHeight: Int = 1080,
    val exportFps: Int = 30,
    val exportHevc: Boolean = false,
    val exportBitrateMbps: Int = 10,
    val maskFeather: Float = 0.06f,
    val maskSize: Float = 0.36f,
    val maskRotation: Float = 0f,
    val maskInvert: Boolean = false,
    val maskCenterX: Float = 0.5f,
    val maskCenterY: Float = 0.5f,
    val chromaColorMode: Int = 0,
    val chromaFeather: Float = 0.14f,
    val chromaSpill: Float = 0.5f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val fade: Float = 0f,
    val proTextStyleJson: String = "",
    val extraTextLayersJson: String = "",
    val srtCuesJson: String = "",
    val audioEqJson: String = "",
    val sfxClipsJson: String = "",
    val stickerRotationDeg: Float = 0f,
    val stickerStartMs: Long = 0L,
    val stickerEndMs: Long = 60000L,
    val filmGrain: Float = 0f,
    val dreamyGlow: Float = 0f,
    val videoFadeSec: Float = 0f,
    val cinemaBars: Boolean = false,
    val beatFlash: Boolean = false,
    val proGradeId: Int = 0,
    val filmScratches: Boolean = false,
    val invertXray: Boolean = false,
    val pixelate: Float = 0f,
    val comicMode: Boolean = false,
    val kaleidoscope: Boolean = false,
    val savedAtMs: Long = System.currentTimeMillis()
)

object NexoraV9ProjectStore {

    private fun draftFile(context: Context): File = File(context.filesDir, "nexora_v9_active_draft.json")
    private fun backupFile(context: Context): File = File(context.filesDir, "nexora_v9_active_draft.json.bak")
    private fun tempFile(context: Context): File = File(context.filesDir, "nexora_v9_active_draft.json.tmp")

    fun serializeDraft(draft: V9DraftData): String {
        val obj = JSONObject().apply {
            put("schemaVersion", draft.schemaVersion)
            put("videoUri", draft.videoUriString ?: "")
            put("attachedAudioUri", draft.attachedAudioUriString ?: "")
            put("overlayVideoUri", draft.overlayVideoUriString ?: "")
            put("overlayImageUri", draft.overlayImageUriString ?: "")
            put("savedAtMs", draft.savedAtMs)
            put("rotationDeg", draft.rotationDeg.toDouble())
            put("flipX", draft.flipX)
            put("flipY", draft.flipY)
            put("maskType", draft.maskType)
            put("textOffsetX", draft.textOffsetX.toDouble())
            put("textOffsetY", draft.textOffsetY.toDouble())
            put("pipOffsetX", draft.pipOffsetX.toDouble())
            put("pipOffsetY", draft.pipOffsetY.toDouble())
            put("overlayOpacity", draft.overlayOpacity.toDouble())
            put("karaokeOn", draft.karaokeOn)
            put("karaokePresetId", draft.karaokePresetId)
            put("canvasRatio", draft.canvasRatio)
            put("activeTransitionId", draft.activeTransitionId)
            put("activeAnimationId", draft.activeAnimationId)
            put("clipAnimationsJson", draft.clipAnimationsJson)
            put("clipEffectsJson", draft.clipEffectsJson)
            put("shakeEnabled", draft.shakeEnabled)
            put("shakeStartMs", draft.shakeStartMs)
            put("shakeEndMs", draft.shakeEndMs)
            put("shakeIntensity", draft.shakeIntensity.toDouble())
            put("activeAnimMode", draft.activeAnimMode)
            put("activeAnimDurationMs", draft.activeAnimDurationMs)
            put("canvasZoom", draft.canvasZoom.toDouble())
            put("activeTransitionName", draft.activeTransitionName)
            put("activeTransitionDurationMs", draft.activeTransitionDurationMs)
            put("activeEffectTrackType", draft.activeEffectTrackType)
            put("activeSticker", draft.activeSticker)
            put("stickerOffsetX", draft.stickerOffsetX.toDouble())
            put("stickerOffsetY", draft.stickerOffsetY.toDouble())
            put("stickerScale", draft.stickerScale.toDouble())
            put("canvasBgName", draft.canvasBgName)
            put("clipOpacity", draft.clipOpacity.toDouble())
            put("mainClipMuted", draft.mainClipMuted)
            put("audioMuted", draft.audioMuted)
            put("audioFadeMs", draft.audioFadeMs)
            put("overlayScale", draft.overlayScale.toDouble())
            put("overlayMuted", draft.overlayMuted)
            put("overlayStartMs", draft.overlayStartMs)
            put("overlayEndMs", draft.overlayEndMs)
            put("overlaySpliceName", draft.overlaySpliceName)
            put("voiceFxId", draft.voiceFxId)
            put("voicePitch", draft.voicePitch.toDouble())
            put("exportHeight", draft.exportHeight)
            put("exportFps", draft.exportFps)
            put("exportHevc", draft.exportHevc)
            put("exportBitrateMbps", draft.exportBitrateMbps)
            put("maskFeather", draft.maskFeather.toDouble())
            put("maskSize", draft.maskSize.toDouble())
            put("maskRotation", draft.maskRotation.toDouble())
            put("maskInvert", draft.maskInvert)
            put("maskCenterX", draft.maskCenterX.toDouble())
            put("maskCenterY", draft.maskCenterY.toDouble())
            put("chromaColorMode", draft.chromaColorMode)
            put("chromaFeather", draft.chromaFeather.toDouble())
            put("chromaSpill", draft.chromaSpill.toDouble())
            put("whites", draft.whites.toDouble())
            put("blacks", draft.blacks.toDouble())
            put("fade", draft.fade.toDouble())
            put("proTextStyleJson", draft.proTextStyleJson)
            put("extraTextLayersJson", draft.extraTextLayersJson)
            put("srtCuesJson", draft.srtCuesJson)
            put("audioEqJson", draft.audioEqJson)
            put("sfxClipsJson", draft.sfxClipsJson)
            put("stickerRotationDeg", draft.stickerRotationDeg.toDouble())
            put("stickerStartMs", draft.stickerStartMs)
            put("stickerEndMs", draft.stickerEndMs)
            put("filmGrain", draft.filmGrain.toDouble())
            put("dreamyGlow", draft.dreamyGlow.toDouble())
            put("videoFadeSec", draft.videoFadeSec.toDouble())
            put("cinemaBars", draft.cinemaBars)
            put("beatFlash", draft.beatFlash)
            put("proGradeId", draft.proGradeId)
            put("filmScratches", draft.filmScratches)
            put("invertXray", draft.invertXray)
            put("pixelate", draft.pixelate.toDouble())
            put("comicMode", draft.comicMode)
            put("kaleidoscope", draft.kaleidoscope)

            put("brightness", draft.snapshot.brightness.toDouble())
            put("contrast", draft.snapshot.contrast.toDouble())
            put("saturation", draft.snapshot.saturation.toDouble())
            put("warmth", draft.snapshot.warmth.toDouble())
            put("rgbSplit", draft.snapshot.rgbSplit.toDouble())
            put("vhsAmount", draft.snapshot.vhsAmount.toDouble())
            put("vignette", draft.snapshot.vignette.toDouble())
            put("chromaKey", draft.snapshot.chromaKey.toDouble())
            put("speed", draft.snapshot.speed.toDouble())
            put("volume", draft.snapshot.volume.toDouble())
            put("customText", draft.snapshot.customText)
            put("captionCount", draft.snapshot.captionCount)
            put("exposure", draft.snapshot.exposure.toDouble())
            put("highlights", draft.snapshot.highlights.toDouble())
            put("shadows", draft.snapshot.shadows.toDouble())
            put("sharpness", draft.snapshot.sharpness.toDouble())
            put("tint", draft.snapshot.tint.toDouble())

            put("beats", JSONArray().apply { draft.beatMarkersMs.forEach { put(it) } })
            val effectiveKfs = if (draft.keyframes.isNotEmpty()) draft.keyframes else draft.keyframeTimesMs.map { V9Keyframe(it) }
            put("keyframes", JSONArray().apply { effectiveKfs.forEach { put(it.timeMs) } })
            put("keyframeItems", JSONArray().apply {
                effectiveKfs.forEach { kf ->
                    put(JSONObject().apply {
                        put("timeMs", kf.timeMs)
                        put("scale", kf.scale.toDouble())
                        put("offsetX", kf.offsetX.toDouble())
                        put("offsetY", kf.offsetY.toDouble())
                        put("rotationDeg", kf.rotationDeg.toDouble())
                        put("alpha", kf.alpha.toDouble())
                        put("volume", kf.volume.toDouble())
                        put("easing", kf.easing.name)
                    })
                }
            })
            put("clips", JSONArray().apply {
                draft.clips.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("label", c.label)
                        put("trackType", c.trackType.name)
                        put("startMs", c.startMs)
                        put("endMs", c.endMs)
                        put("trimInMs", c.trimInMs)
                        put("trimOutMs", c.trimOutMs)
                        if (!c.sourceUri.isNullOrBlank()) put("sourceUri", c.sourceUri)
                        put("isReversed", c.isReversed)
                        put("isMuted", c.isMuted)
                        put("sourceDurationMs", c.sourceDurationMs)
                        put("speed", c.speed.toDouble())
                        put("volume", c.volume.toDouble())
                        put("isLocked", c.isLocked)
                        put("isDisabled", c.isDisabled)
                        put("colorTag", c.colorTag)
                        if (!c.groupId.isNullOrBlank()) put("groupId", c.groupId)
                        if (!c.linkedClipId.isNullOrBlank()) put("linkedClipId", c.linkedClipId)
                        put("isFreezeFrame", c.isFreezeFrame)
                    })
                }
            })
        }
        return obj.toString(2)
    }

    fun deserializeDraft(jsonText: String): V9DraftData {
        val obj = JSONObject(jsonText)
        val snap = V9RenderSnapshot(
            brightness = obj.optDouble("brightness", 0.0).toFloat(),
            contrast = obj.optDouble("contrast", 1.0).toFloat(),
            saturation = obj.optDouble("saturation", 1.0).toFloat(),
            warmth = obj.optDouble("warmth", 0.0).toFloat(),
            rgbSplit = obj.optDouble("rgbSplit", 0.0).toFloat(),
            vhsAmount = obj.optDouble("vhsAmount", 0.0).toFloat(),
            vignette = obj.optDouble("vignette", 0.0).toFloat(),
            chromaKey = obj.optDouble("chromaKey", 0.0).toFloat(),
            speed = obj.optDouble("speed", 1.0).toFloat(),
            volume = obj.optDouble("volume", 1.0).toFloat(),
            customText = obj.optString("customText", ""),
            captionCount = obj.optInt("captionCount", 0),
            exposure = obj.optDouble("exposure", 0.0).toFloat(),
            highlights = obj.optDouble("highlights", 0.0).toFloat(),
            shadows = obj.optDouble("shadows", 0.0).toFloat(),
            sharpness = obj.optDouble("sharpness", 0.0).toFloat(),
            tint = obj.optDouble("tint", 0.0).toFloat()
        )
        val beats = mutableListOf<Long>()
        obj.optJSONArray("beats")?.let { arr -> for (i in 0 until arr.length()) beats.add(arr.optLong(i)) }
        val kfs = mutableListOf<Long>()
        obj.optJSONArray("keyframes")?.let { arr -> for (i in 0 until arr.length()) kfs.add(arr.optLong(i)) }
        val fullKfs = mutableListOf<V9Keyframe>()
        obj.optJSONArray("keyframeItems")?.let { arr ->
            for (i in 0 until arr.length()) {
                val ko = arr.optJSONObject(i) ?: continue
                fullKfs.add(
                    V9Keyframe(
                        timeMs = ko.optLong("timeMs", 0L),
                        scale = ko.optDouble("scale", 1.0).toFloat(),
                        offsetX = ko.optDouble("offsetX", 0.0).toFloat(),
                        offsetY = ko.optDouble("offsetY", 0.0).toFloat(),
                        rotationDeg = ko.optDouble("rotationDeg", 0.0).toFloat(),
                        alpha = ko.optDouble("alpha", 1.0).toFloat(),
                        volume = ko.optDouble("volume", 1.0).toFloat(),
                        easing = runCatching {
                            V9EasingType.valueOf(ko.optString("easing", V9EasingType.EASE_IN_OUT.name))
                        }.getOrDefault(V9EasingType.EASE_IN_OUT)
                    )
                )
            }
        }
        if (fullKfs.isEmpty() && kfs.isNotEmpty()) {
            kfs.forEach { fullKfs.add(V9Keyframe(it)) }
        }
        val clips = mutableListOf<V9TimelineClip>()
        obj.optJSONArray("clips")?.let { arr ->
            for (i in 0 until arr.length()) {
                val co = arr.optJSONObject(i) ?: continue
                val tt = runCatching { V9TrackType.valueOf(co.optString("trackType", "VIDEO")) }.getOrDefault(V9TrackType.VIDEO)
                clips.add(
                    V9TimelineClip(
                        id = co.optString("id"),
                        label = co.optString("label", "Clip"),
                        trackType = tt,
                        startMs = co.optLong("startMs", 0L),
                        endMs = co.optLong("endMs", 1000L),
                        trimInMs = co.optLong("trimInMs", 0L),
                        trimOutMs = co.optLong("trimOutMs", 1000L),
                        sourceUri = co.optString("sourceUri", "").takeIf { it.isNotBlank() },
                        isReversed = co.optBoolean("isReversed", false),
                        isMuted = co.optBoolean("isMuted", false),
                        sourceDurationMs = co.optLong("sourceDurationMs", co.optLong("trimOutMs", 1000L)),
                        speed = co.optDouble("speed", 1.0).toFloat(),
                        volume = co.optDouble("volume", 1.0).toFloat(),
                        isLocked = co.optBoolean("isLocked", false),
                        isDisabled = co.optBoolean("isDisabled", false),
                        colorTag = co.optInt("colorTag", 0),
                        groupId = co.optString("groupId", "").takeIf { it.isNotBlank() },
                        linkedClipId = co.optString("linkedClipId", "").takeIf { it.isNotBlank() },
                        isFreezeFrame = co.optBoolean("isFreezeFrame", false)
                    )
                )
            }
        }
        return V9DraftData(
            schemaVersion = obj.optInt("schemaVersion", 1),
            videoUriString = obj.optString("videoUri", "").takeIf { it.isNotBlank() },
            snapshot = snap,
            beatMarkersMs = beats,
            attachedAudioUriString = obj.optString("attachedAudioUri", "").takeIf { it.isNotBlank() },
            rotationDeg = obj.optDouble("rotationDeg", 0.0).toFloat(),
            flipX = obj.optBoolean("flipX", false),
            flipY = obj.optBoolean("flipY", false),
            maskType = obj.optInt("maskType", 0),
            textOffsetX = obj.optDouble("textOffsetX", 0.0).toFloat(),
            textOffsetY = obj.optDouble("textOffsetY", 0.0).toFloat(),
            pipOffsetX = obj.optDouble("pipOffsetX", 0.0).toFloat(),
            pipOffsetY = obj.optDouble("pipOffsetY", 0.0).toFloat(),
            overlayOpacity = obj.optDouble("overlayOpacity", 0.9).toFloat(),
            karaokeOn = obj.optBoolean("karaokeOn", false),
            karaokePresetId = obj.optString("karaokePresetId", "shayari_gold"),
            canvasRatio = obj.optString("canvasRatio", "Original"),
            activeTransitionId = obj.optString("activeTransitionId", "none"),
            activeAnimationId = obj.optString("activeAnimationId", "none"),
            clipAnimationsJson = obj.optString("clipAnimationsJson", ""),
            clipEffectsJson = obj.optString("clipEffectsJson", ""),
            shakeEnabled = obj.optBoolean("shakeEnabled", false),
            shakeStartMs = obj.optLong("shakeStartMs", 0L),
            shakeEndMs = obj.optLong("shakeEndMs", 4000L),
            shakeIntensity = obj.optDouble("shakeIntensity", 0.55).toFloat(),
            activeAnimMode = obj.optString("activeAnimMode", "In"),
            activeAnimDurationMs = obj.optLong("activeAnimDurationMs", 1500L),
            canvasZoom = obj.optDouble("canvasZoom", 1.0).toFloat(),
            activeTransitionName = obj.optString("activeTransitionName", "None"),
            activeTransitionDurationMs = obj.optLong("activeTransitionDurationMs", 600L),
            activeEffectTrackType = obj.optString("activeEffectTrackType", "Shake"),
            activeSticker = obj.optString("activeSticker", ""),
            stickerOffsetX = obj.optDouble("stickerOffsetX", 0.0).toFloat(),
            stickerOffsetY = obj.optDouble("stickerOffsetY", -40.0).toFloat(),
            stickerScale = obj.optDouble("stickerScale", 1.0).toFloat(),
            canvasBgName = obj.optString("canvasBgName", "Black"),
            clipOpacity = obj.optDouble("clipOpacity", 1.0).toFloat(),
            mainClipMuted = obj.optBoolean("mainClipMuted", false),
            audioMuted = obj.optBoolean("audioMuted", false),
            audioFadeMs = obj.optLong("audioFadeMs", 0L),
            overlayScale = obj.optDouble("overlayScale", 1.0).toFloat(),
            overlayMuted = obj.optBoolean("overlayMuted", true),
            overlayStartMs = obj.optLong("overlayStartMs", 0L),
            overlayEndMs = obj.optLong("overlayEndMs", 5000L),
            overlaySpliceName = obj.optString("overlaySpliceName", "Normal"),
            voiceFxId = obj.optString("voiceFxId", "normal"),
            voicePitch = obj.optDouble("voicePitch", 1.0).toFloat(),
            exportHeight = obj.optInt("exportHeight", 1080),
            exportFps = obj.optInt("exportFps", 30),
            exportHevc = obj.optBoolean("exportHevc", false),
            exportBitrateMbps = obj.optInt("exportBitrateMbps", 10),
            maskFeather = obj.optDouble("maskFeather", 0.06).toFloat(),
            maskSize = obj.optDouble("maskSize", 0.36).toFloat(),
            maskRotation = obj.optDouble("maskRotation", 0.0).toFloat(),
            maskInvert = obj.optBoolean("maskInvert", false),
            maskCenterX = obj.optDouble("maskCenterX", 0.5).toFloat(),
            maskCenterY = obj.optDouble("maskCenterY", 0.5).toFloat(),
            chromaColorMode = obj.optInt("chromaColorMode", 0),
            chromaFeather = obj.optDouble("chromaFeather", 0.14).toFloat(),
            chromaSpill = obj.optDouble("chromaSpill", 0.5).toFloat(),
            whites = obj.optDouble("whites", 0.0).toFloat(),
            blacks = obj.optDouble("blacks", 0.0).toFloat(),
            fade = obj.optDouble("fade", 0.0).toFloat(),
            proTextStyleJson = obj.optString("proTextStyleJson", ""),
            extraTextLayersJson = obj.optString("extraTextLayersJson", ""),
            srtCuesJson = obj.optString("srtCuesJson", ""),
            audioEqJson = obj.optString("audioEqJson", ""),
            sfxClipsJson = obj.optString("sfxClipsJson", ""),
            stickerRotationDeg = obj.optDouble("stickerRotationDeg", 0.0).toFloat(),
            stickerStartMs = obj.optLong("stickerStartMs", 0L),
            stickerEndMs = obj.optLong("stickerEndMs", 60000L),
            filmGrain = obj.optDouble("filmGrain", 0.0).toFloat(),
            dreamyGlow = obj.optDouble("dreamyGlow", 0.0).toFloat(),
            videoFadeSec = obj.optDouble("videoFadeSec", 0.0).toFloat(),
            cinemaBars = obj.optBoolean("cinemaBars", false),
            beatFlash = obj.optBoolean("beatFlash", false),
            proGradeId = obj.optInt("proGradeId", 0),
            filmScratches = obj.optBoolean("filmScratches", false),
            invertXray = obj.optBoolean("invertXray", false),
            pixelate = obj.optDouble("pixelate", 0.0).toFloat(),
            comicMode = obj.optBoolean("comicMode", false),
            kaleidoscope = obj.optBoolean("kaleidoscope", false),
            keyframeTimesMs = if (kfs.isNotEmpty()) kfs else fullKfs.map { it.timeMs },
            keyframes = fullKfs,
            overlayVideoUriString = obj.optString("overlayVideoUri", "").takeIf { it.isNotBlank() },
            overlayImageUriString = obj.optString("overlayImageUri", "").takeIf { it.isNotBlank() },
            clips = clips,
            savedAtMs = obj.optLong("savedAtMs", System.currentTimeMillis())
        )
    }

    /**
     * Atomic write: write to .tmp -> backup existing to .bak -> rename .tmp to active.
     */
    fun saveDraft(context: Context, draft: V9DraftData): Result<File> = runCatching {
        val json = serializeDraft(draft)
        val tmp = tempFile(context)
        val active = draftFile(context)
        val bak = backupFile(context)

        java.io.FileOutputStream(tmp).use { fos ->
            fos.write(json.toByteArray(Charsets.UTF_8))
            fos.flush()
            fos.fd.sync()
        }
        if (!tmp.exists() || tmp.length() == 0L) {
            throw IllegalStateException("Draft temp write failed (empty file)")
        }
        if (active.exists() && active.length() > 0L) {
            active.copyTo(bak, overwrite = true)
        }
        if (!tmp.renameTo(active)) {
            tmp.copyTo(active, overwrite = true)
            tmp.delete()
        }
        if (!active.exists() || active.length() == 0L) {
            throw IllegalStateException("Draft active file verification failed")
        }
        active
    }

    /**
     * Loads active draft; if corrupt, attempts crash-recovery from .bak instead of silently wiping.
     */
    fun loadDraft(context: Context): V9DraftData? {
        val active = draftFile(context)
        if (active.exists() && active.length() > 0L) {
            runCatching { deserializeDraft(active.readText(Charsets.UTF_8)) }.getOrNull()?.let { return it }
        }
        val bak = backupFile(context)
        if (bak.exists() && bak.length() > 0L) {
            return runCatching { deserializeDraft(bak.readText(Charsets.UTF_8)) }.getOrNull()
        }
        return null
    }

    private fun projectsDir(context: Context): File = File(context.filesDir, "nexora_projects").apply { mkdirs() }
    private fun projectDraftFile(context: Context, projectId: String): File = File(projectsDir(context), "draft_${projectId}.json")
    private fun projectBackupFile(context: Context, projectId: String): File = File(projectsDir(context), "draft_${projectId}.json.bak")
    private fun projectTempFile(context: Context, projectId: String): File = File(projectsDir(context), "draft_${projectId}.json.tmp")

    fun saveProjectDraft(context: Context, projectId: String, draft: V9DraftData): Result<File> = runCatching {
        val json = serializeDraft(draft)
        val tmp = projectTempFile(context, projectId)
        val active = projectDraftFile(context, projectId)
        val bak = projectBackupFile(context, projectId)
        java.io.FileOutputStream(tmp).use { fos ->
            fos.write(json.toByteArray(Charsets.UTF_8))
            fos.flush()
            fos.fd.sync()
        }
        if (active.exists() && active.length() > 0L) {
            active.copyTo(bak, overwrite = true)
        }
        if (!tmp.renameTo(active)) {
            tmp.copyTo(active, overwrite = true)
            tmp.delete()
        }
        saveDraft(context, draft)
        active
    }

    fun loadProjectDraft(context: Context, projectId: String): V9DraftData? {
        val active = projectDraftFile(context, projectId)
        if (active.exists() && active.length() > 0L) {
            runCatching { deserializeDraft(active.readText(Charsets.UTF_8)) }.getOrNull()?.let { return it }
        }
        val bak = projectBackupFile(context, projectId)
        if (bak.exists() && bak.length() > 0L) {
            runCatching { deserializeDraft(bak.readText(Charsets.UTF_8)) }.getOrNull()?.let { return it }
        }
        return null
    }

    fun duplicateProjectDraft(context: Context, srcId: String, dstId: String): Boolean {
        val src = projectDraftFile(context, srcId)
        if (!src.exists() || src.length() == 0L) return false
        return runCatching {
            src.copyTo(projectDraftFile(context, dstId), overwrite = true)
            true
        }.getOrDefault(false)
    }

    fun deleteProjectDraftFile(context: Context, projectId: String) {
        runCatching { projectDraftFile(context, projectId).delete() }
        runCatching { projectBackupFile(context, projectId).delete() }
        runCatching { projectTempFile(context, projectId).delete() }
    }

    fun saveAndSyncProject(
        context: Context,
        projectId: String?,
        projectName: String?,
        draft: V9DraftData,
        durationMs: Long
    ): String {
        val pm = NexoraV9ProjectManager(context)
        val jsonBytes = serializeDraft(draft).toByteArray(Charsets.UTF_8).size.toLong()
        val rec = pm.upsertProjectStats(
            projectId = projectId,
            name = projectName,
            durationMs = durationMs,
            fileSizeBytes = jsonBytes,
            primaryMediaUri = draft.videoUriString,
            aspectRatio = draft.canvasRatio,
            exportHeight = draft.exportHeight,
            exportFps = draft.exportFps
        )
        saveProjectDraft(context, rec.id, draft)
        return rec.id
    }

    fun migrateLegacyIfNeeded(context: Context) {
        val pm = NexoraV9ProjectManager(context)
        if (pm.loadAll().isNotEmpty()) return
        val legacy = loadDraft(context) ?: return
        val dur = legacy.clips.maxOfOrNull { it.endMs } ?: 15000L
        saveAndSyncProject(
            context = context,
            projectId = null,
            projectName = "My Saved Project",
            draft = legacy,
            durationMs = dur
        )
    }
}
