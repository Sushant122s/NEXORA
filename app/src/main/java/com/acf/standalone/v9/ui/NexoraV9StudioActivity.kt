package com.acf.standalone.v9.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.zIndex
import com.acf.standalone.v9.engine.NexoraAudioClip
import com.acf.standalone.v9.engine.splitClipAt
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Surface
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.acf.standalone.v9.ai.CaptionSegment
import com.acf.standalone.v9.ai.NexoraV9KaraokeEngine
import com.acf.standalone.v9.ai.NexoraWhisperEngine
import com.acf.standalone.v9.engine.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class NexoraV9StudioActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var route by remember { mutableStateOf("home") }
            var pickerPhotos by remember { mutableStateOf(false) }
            var launchCfg by remember { mutableStateOf(NexoraLaunchConfig()) }
            when (route) {
                "home" -> NexoraHomeScreen(
                    onOpenPicker = { isPhotos, cfg ->
                        pickerPhotos = isPhotos
                        launchCfg = cfg
                        route = "picker"
                    },
                    onOpenStudio = { cfg ->
                        launchCfg = cfg
                        route = "studio"
                    },
                    onCloseApp = { finish() }
                )
                "picker" -> NexoraMediaPickerScreen(
                    startWithPhotos = pickerPhotos,
                    pendingConfig = launchCfg,
                    onBack = { route = "home" },
                    onConfirm = { cfg ->
                        launchCfg = cfg
                        route = "studio"
                    }
                )
                else -> CapCutStyleNexoraScreen(
                    launchConfig = launchCfg,
                    onClose = { route = "home" }
                )
            }
        }
    }
}

private enum class StudioTab(val icon: String, val label: String) {
    NONE("", ""),
    EDIT("✂", "Edit"),
    ANIMATION("✨", "Anim"),
    AUDIO("♪", "Audio"),
    TEXT("T", "Text"),
    OVERLAY("⧉", "Overlay"),
    CAPTIONS("CC", "Captions"),
    EFFECTS("✦", "Effects"),
    STICKERS("☺", "Stickers"),
    RATIO("▭", "Ratio"),
    BACKGROUND("▣", "BG"),
    FILTERS("✿", "Filters"),
    ADJUST("◐", "Adjust")
}

private data class V9HistoryEntry(
    val label: String,
    val renderSnap: V9RenderSnapshot,
    val timelineSnap: V9TimelineSnapshot,
    val rotationDeg: Float,
    val flipX: Boolean,
    val flipY: Boolean = false,
    val maskType: Int,
    val keyframes: List<V9Keyframe>
)

@Composable
private fun CapCutStyleNexoraScreen(launchConfig: NexoraLaunchConfig = NexoraLaunchConfig(), onClose: () -> Unit) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var statusPillMsg by remember { mutableStateOf<String?>(null) }
    var statusClearToken by remember { mutableIntStateOf(0) }
    fun toast(msg: String, long: Boolean = false) {
        mainHandler.post {
            statusPillMsg = msg
            val token = ++statusClearToken
            val delayMs = if (long) 3400L else 2000L
            mainHandler.postDelayed({
                if (statusClearToken == token) statusPillMsg = null
            }, delayMs)
        }
    }

    // Core Engines
    val realMediaTools = remember { NexoraV9RealMediaTools(context) }
    val timelineEngine = remember { NexoraV9TimelineEngine() }
    val audioEngine = remember { NexoraV9AudioEngine() }
    val keyframeTrack = remember { NexoraV9KeyframeTrack() }
    var selectedEasing by remember { mutableStateOf(com.acf.standalone.v9.engine.V9EasingType.EASE_IN_OUT) }
    val whisperEngine = remember { NexoraWhisperEngine(context) }
    val undoStack = remember { V9UndoRedoStack<V9RenderSnapshot>() }
    val historyUndo = remember { mutableStateListOf<V9HistoryEntry>() }
    val historyRedo = remember { mutableStateListOf<V9HistoryEntry>() }

    // Media & Playback State
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var attachedAudioUri by remember { mutableStateOf<Uri?>(null) }
    var attachedAudioName by remember { mutableStateOf("") }
    var audioClips by remember { mutableStateOf<List<NexoraAudioClip>>(emptyList()) }
    var selectedAudioClipId by remember { mutableStateOf<String?>(null) }
    var hasVideo by remember { mutableStateOf(launchConfig.mediaUris.isNotEmpty()) }
    var isPlaying by remember { mutableStateOf(false) }
    var shakeStartMs by remember { mutableLongStateOf(0L) }
    var shakeEndMs by remember { mutableLongStateOf(4000L) }
    var shakeEnabled by remember { mutableStateOf(false) }
    var activeEffectTrackType by remember { mutableStateOf("") }
    var showEffectAdjustSlider by remember { mutableStateOf(false) }
    var shakeIntensity by remember { mutableFloatStateOf(0.55f) }
    var shakeSelected by remember { mutableStateOf(false) }
    val timelineScroll = rememberScrollState()
    var needsInitialClipInit by remember { mutableStateOf(false) }
    var playheadMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(15000L) }
    var glSurface by remember { mutableStateOf<Surface?>(null) }
    var glViewRef by remember { mutableStateOf<NexoraGlShaderView?>(null) }

    // Active Multi-Project Identity
    var currentProjectId by remember { mutableStateOf(launchConfig.projectId) }
    var currentProjectName by remember { mutableStateOf(launchConfig.projectName.ifBlank { "NEXORA Project" }) }

    // Export Progress State
    var isExporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableIntStateOf(0) }
    var exportHeight by remember { mutableIntStateOf(1080) }
    var exportCfg by remember { mutableStateOf(ProExportConfig()) }
    var showExportDialog by remember { mutableStateOf(false) }
    var audioSliderMode by remember { mutableStateOf("Volume") }
    var maskGrade by remember { mutableStateOf(ProMaskGradeState()) }
    var showMaskTuneDialog by remember { mutableStateOf(false) }
    var proTextStyle by remember { mutableStateOf(ProTextStyle()) }
    var extraTextLayers by remember { mutableStateOf<List<NexoraTextLayer>>(emptyList()) }
    var srtCues by remember { mutableStateOf<List<SrtCue>>(emptyList()) }
    var showProTextDialog by remember { mutableStateOf(false) }
    var audioEq by remember { mutableStateOf(NexoraAudioEqState()) }
    var sfxClips by remember { mutableStateOf<List<NexoraSfxClip>>(emptyList()) }
    var showProAudioDialog by remember { mutableStateOf(false) }
    var proAudioInitialTab by remember { mutableStateOf("SFX") }

    // Timeline State
    var timelineClips by remember { mutableStateOf<List<V9TimelineClip>>(emptyList()) }
    var selectedClipId by remember { mutableStateOf<String?>(null) }
    var waveformPeaks by remember { mutableStateOf<List<Float>>(emptyList()) }
    var filmstripThumbs by remember { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var timelineZoom by remember { mutableFloatStateOf(1f) }
    var beatCount by remember { mutableIntStateOf(0) }
    var showBeatsPanel by remember { mutableStateOf(false) }
    var autoBeatsEnabled by remember { mutableStateOf(false) }
    var beatIntensity by remember { mutableFloatStateOf(0.5f) }
    var audioFadeMs by remember { mutableLongStateOf(0L) }
    var audioMuted by remember { mutableStateOf(false) }
    var voiceFxId by remember { mutableStateOf("normal") }
    var voicePitch by remember { mutableStateOf(1.0f) }
    var showVoiceFxPanel by remember { mutableStateOf(false) }
    var showProFxDialog by remember { mutableStateOf(false) }
    var showFx50Dialog by remember { mutableStateOf(false) }
    var showKfGraphsDialog by remember { mutableStateOf(false) }
    var previewThumbBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var activeFx50Id by remember { mutableStateOf("fx_reset") }
    var proFx by remember { mutableStateOf(ProFxState()) }
    var overlayImageUri by remember { mutableStateOf<Uri?>(null) }
    var mainClipMuted by remember { mutableStateOf(false) }
    var canvasBgName by remember { mutableStateOf("Black") }
    var activeSticker by remember { mutableStateOf("") }
    val pinnedStickers = remember { mutableStateListOf<NexoraStickerLayerItem>() }
    var blurBgLevel by remember { mutableStateOf(NexoraBlurBgLevel.OFF) }
    var blurredBgBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var stickerRotationDeg by remember { mutableFloatStateOf(0f) }
    var stickerStartMs by remember { mutableLongStateOf(0L) }
    var stickerEndMs by remember { mutableLongStateOf(60000L) }
    var stickerOffsetX by remember { mutableFloatStateOf(0f) }
    var stickerOffsetY by remember { mutableFloatStateOf(-40f) }
    var stickerScale by remember { mutableFloatStateOf(1f) }
    var keyframeCount by remember { mutableIntStateOf(0) }
    var magneticSnap by remember { mutableStateOf(true) }

    // Active Drawer Tab
    var activeTab by remember { mutableStateOf(StudioTab.NONE) }

    // Grading, FX, Transform & Catalog State
    var brightness by remember { mutableFloatStateOf(0f) }
    var contrast by remember { mutableFloatStateOf(1f) }
    var saturation by remember { mutableFloatStateOf(1f) }
    var highlights by remember { mutableFloatStateOf(0f) }
    var shadows by remember { mutableFloatStateOf(0f) }
    var sharpness by remember { mutableFloatStateOf(0f) }
    var warmth by remember { mutableFloatStateOf(0f) }
    var tint by remember { mutableFloatStateOf(0f) }
    var exposure by remember { mutableFloatStateOf(0f) }
    var rgbSplit by remember { mutableFloatStateOf(0f) }
    var vhsAmount by remember { mutableFloatStateOf(0f) }
    var vignette by remember { mutableFloatStateOf(0f) }
    var chromaKey by remember { mutableFloatStateOf(0f) }
    var maskType by remember { mutableIntStateOf(0) }
    var speed by remember { mutableFloatStateOf(1f) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(1f) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var flipX by remember { mutableStateOf(false) }
    var flipY by remember { mutableStateOf(false) }
    var canvasRatio by remember { mutableStateOf("Original") }
    var activeTransitionId by remember { mutableStateOf("none") }
    var activeAnimationId by remember { mutableStateOf("none") }
    var activeAnimMode by remember { mutableStateOf("In") }
    var activeAnimDurationMs by remember { mutableLongStateOf(1500L) }
    var canvasZoom by remember { mutableFloatStateOf(1f) }
    var clipOpacity by remember { mutableFloatStateOf(1f) }
    var showClipOpacitySlider by remember { mutableStateOf(false) }
    var showClipMaskRow by remember { mutableStateOf(false) }
    var showTransitionSheet by remember { mutableStateOf(false) }
    var activeTransitionName by remember { mutableStateOf("None") }
    var activeTransitionDurationMs by remember { mutableLongStateOf(600L) }
    var showCanvasBorder by remember { mutableStateOf(false) }

    // Text & Karaoke State
    var customText by remember { mutableStateOf("") }
    var textOffsetX by remember { mutableFloatStateOf(0f) }
    var textOffsetY by remember { mutableFloatStateOf(0f) }
    var karaokeOn by remember { mutableStateOf(false) }
    var karaokePresetId by remember { mutableStateOf("shayari_gold") }

    // PIP Overlay State
    var overlayBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var overlayRawBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var videoAspectRatio by remember { mutableFloatStateOf(9f / 16f) }
    var overlayOpacity by remember { mutableFloatStateOf(0.9f) }
    var pipOffsetX by remember { mutableFloatStateOf(0f) }
    var overlayRotationDeg by remember { mutableFloatStateOf(0f) }
    var pipOffsetY by remember { mutableFloatStateOf(0f) }
    var overlayVideoUri by remember { mutableStateOf<Uri?>(null) }
    var overlayScale by remember { mutableFloatStateOf(1f) }
    var overlayMuted by remember { mutableStateOf(true) }
    var overlaySelected by remember { mutableStateOf(false) }
    var overlayStartMs by remember { mutableLongStateOf(0L) }
    var overlayEndMs by remember { mutableLongStateOf(5000L) }
    var overlaySpliceName by remember { mutableStateOf("Normal") }

    // Voiceover State
    var isRecordingVo by remember { mutableStateOf(false) }

    fun currentSnap() = V9RenderSnapshot(
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        highlights = highlights,
        shadows = shadows,
        sharpness = sharpness,
        warmth = warmth,
        tint = tint,
        exposure = exposure,
        rgbSplit = rgbSplit,
        vhsAmount = vhsAmount,
        vignette = vignette,
        chromaKey = chromaKey,
        speed = speed,
        volume = volume,
        customText = customText
    )

    fun applySnap(snap: V9RenderSnapshot) {
        brightness = snap.brightness
        contrast = snap.contrast
        saturation = snap.saturation
        highlights = snap.highlights
        shadows = snap.shadows
        sharpness = snap.sharpness
        warmth = snap.warmth
        tint = snap.tint
        exposure = snap.exposure
        rgbSplit = snap.rgbSplit
        vhsAmount = snap.vhsAmount
        vignette = snap.vignette
        chromaKey = snap.chromaKey
        speed = snap.speed
        volume = if (snap.volume <= 0.01f) 1f else snap.volume.coerceIn(0f, 1f)
        customText = snap.customText
    }

    val mediaAudioAttrs = remember {
        androidx.media3.common.AudioAttributes.Builder()
            .setUsage(androidx.media3.common.C.USAGE_MEDIA)
            .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
    }

    val bgAudioPlayer = remember {
        ExoPlayer.Builder(context)
            .setAudioAttributes(mediaAudioAttrs, false)
            .build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
            }
    }

    val pipPlayer = remember {
        ExoPlayer.Builder(context)
            .setAudioAttributes(mediaAudioAttrs, false)
            .build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
                volume = 0f
            }
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .setAudioAttributes(mediaAudioAttrs, true)
            .build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
            addListener(object : Player.Listener {
                override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        videoAspectRatio = (videoSize.width.toFloat() / videoSize.height.toFloat()).coerceIn(0.4f, 2.5f)
                    }
                }
                override fun onPlayerError(error: PlaybackException) {
                    toast("Playback error: ${error.errorCodeName}")
                }
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_READY && this@apply.duration > 0L && needsInitialClipInit) {
                        needsInitialClipInit = false
                        durationMs = this@apply.duration
                        timelineEngine.initPrimaryVideo(durationMs, selectedVideoUri?.lastPathSegment ?: "Clip 1", selectedVideoUri?.toString())
                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                        selectedClipId = timelineClips.firstOrNull()?.id
                    }
                }
            })
        }
    }

    fun syncClipsToPlayer(clips: List<V9TimelineClip>, seekMs: Long = 0L) {
        if (clips.isEmpty()) return
        val items = clips.mapNotNull { c ->
            val clipUri = c.sourceUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) } ?: selectedVideoUri ?: return@mapNotNull null
            MediaItem.Builder()
                .setUri(clipUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(c.trimInMs.coerceAtLeast(0L))
                        .setEndPositionMs(c.trimOutMs.coerceAtLeast(c.trimInMs + 200L))
                        .build()
                )
                .build()
        }
        if (items.isEmpty()) return
        val totalDur = clips.sumOf { it.durationMs }.coerceAtLeast(500L)
        val clampedSeek = seekMs.coerceIn(0L, totalDur)
        var acc = 0L
        var targetIdx = 0
        var localOffset = clampedSeek
        for ((i, c) in clips.withIndex()) {
            if (clampedSeek < acc + c.durationMs) {
                targetIdx = i
                localOffset = clampedSeek - acc
                break
            }
            acc += c.durationMs
        }
        val wasPlaying = isPlaying
        exoPlayer.setMediaItems(items, targetIdx, localOffset.coerceAtLeast(0L))
        exoPlayer.prepare()
        if (wasPlaying) exoPlayer.play()
        durationMs = totalDur
    }

    fun captureHistory(label: String) = V9HistoryEntry(
        label = label,
        renderSnap = currentSnap(),
        timelineSnap = timelineEngine.createSnapshot(),
        rotationDeg = rotationDeg,
        flipX = flipX,
        flipY = flipY,
        maskType = maskType,
        keyframes = keyframeTrack.getAll()
    )

    fun pushHistory(label: String) {
        historyUndo.add(captureHistory(label))
        if (historyUndo.size > 40) historyUndo.removeAt(0)
        historyRedo.clear()
        undoStack.push(currentSnap())
    }

    fun restoreHistory(entry: V9HistoryEntry) {
        applySnap(entry.renderSnap)
        timelineEngine.restoreSnapshot(entry.timelineSnap)
        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
        selectedClipId = timelineClips.firstOrNull()?.id
        rotationDeg = entry.rotationDeg
        flipX = entry.flipX
        flipY = entry.flipY
        maskType = entry.maskType
        keyframeTrack.clear()
        entry.keyframes.forEach { kf -> keyframeTrack.addOrUpdate(kf) }
        keyframeCount = keyframeTrack.getAll().size
        syncClipsToPlayer(timelineClips, playheadMs)
    }

    fun buildCurrentDraftData(): V9DraftData {
        val allKfs = keyframeTrack.getAll()
        return V9DraftData(
            videoUriString = selectedVideoUri?.toString(),
            snapshot = currentSnap(),
            beatMarkersMs = audioEngine.getBeatMarkers(),
            attachedAudioUriString = attachedAudioUri?.toString(),
            overlayVideoUriString = overlayVideoUri?.toString(),
            overlayImageUriString = overlayImageUri?.toString(),
            rotationDeg = rotationDeg,
            flipX = flipX,
            flipY = flipY,
            maskType = maskType,
            textOffsetX = textOffsetX,
            textOffsetY = textOffsetY,
            pipOffsetX = pipOffsetX,
            pipOffsetY = pipOffsetY,
            overlayOpacity = overlayOpacity,
            karaokeOn = karaokeOn,
            karaokePresetId = karaokePresetId,
            canvasRatio = canvasRatio,
            activeTransitionId = activeTransitionId,
            activeAnimationId = activeAnimationId,
            keyframeTimesMs = allKfs.map { it.timeMs },
            keyframes = allKfs,
            clips = timelineClips,
            shakeEnabled = shakeEnabled,
            shakeStartMs = shakeStartMs,
            shakeEndMs = shakeEndMs,
            shakeIntensity = shakeIntensity,
            activeAnimMode = activeAnimMode,
            activeAnimDurationMs = activeAnimDurationMs,
            canvasZoom = canvasZoom,
            activeTransitionName = activeTransitionName,
            activeTransitionDurationMs = activeTransitionDurationMs,
            activeEffectTrackType = activeEffectTrackType,
            activeSticker = activeSticker,
            stickerOffsetX = stickerOffsetX,
            stickerOffsetY = stickerOffsetY,
            stickerScale = stickerScale,
            canvasBgName = canvasBgName,
            clipOpacity = clipOpacity,
            mainClipMuted = mainClipMuted,
            audioMuted = audioMuted,
            audioFadeMs = audioFadeMs,
            overlayScale = overlayScale,
            overlayMuted = overlayMuted,
            overlayStartMs = overlayStartMs,
            overlayEndMs = overlayEndMs,
            overlaySpliceName = overlaySpliceName,
            voiceFxId = voiceFxId,
            voicePitch = voicePitch,
            exportHeight = exportHeight,
            exportFps = exportCfg.fps,
            exportHevc = exportCfg.useHevc,
            exportBitrateMbps = exportCfg.bitrateMbps,
            maskFeather = maskGrade.maskFeather,
            maskSize = maskGrade.maskSize,
            maskRotation = maskGrade.maskRotation,
            maskInvert = maskGrade.maskInvert,
            maskCenterX = maskGrade.maskCenterX,
            maskCenterY = maskGrade.maskCenterY,
            chromaColorMode = maskGrade.chromaColorMode,
            chromaFeather = maskGrade.chromaFeather,
            chromaSpill = maskGrade.chromaSpill,
            whites = maskGrade.whites,
            blacks = maskGrade.blacks,
            fade = maskGrade.fade,
            proTextStyleJson = proTextStyle.toJson().toString(),
            extraTextLayersJson = NexoraTextLayer.listToJsonString(extraTextLayers),
            srtCuesJson = SrtCue.listToJsonString(srtCues),
            audioEqJson = audioEq.toJson().toString(),
            sfxClipsJson = NexoraSfxClip.listToJsonString(sfxClips),
            stickerRotationDeg = stickerRotationDeg,
            stickerStartMs = stickerStartMs,
            stickerEndMs = stickerEndMs,
            filmGrain = proFx.filmGrain,
            dreamyGlow = proFx.dreamyGlow,
            videoFadeSec = proFx.videoFadeSec,
            cinemaBars = proFx.cinemaBars,
            beatFlash = proFx.beatFlash,
            proGradeId = proFx.proGradeId,
            filmScratches = proFx.filmScratches,
            invertXray = proFx.invertXray,
            pixelate = proFx.pixelate,
            comicMode = proFx.comicMode,
            kaleidoscope = proFx.kaleidoscope
        )
    }

    fun applyLoadedDraft(loaded: V9DraftData) {
        applySnap(loaded.snapshot)
        rotationDeg = loaded.rotationDeg
        flipX = loaded.flipX
        flipY = loaded.flipY
        maskType = loaded.maskType
        textOffsetX = loaded.textOffsetX
        textOffsetY = loaded.textOffsetY
        pipOffsetX = loaded.pipOffsetX
        pipOffsetY = loaded.pipOffsetY
        overlayOpacity = loaded.overlayOpacity
        karaokeOn = loaded.karaokeOn
        karaokePresetId = loaded.karaokePresetId
        canvasRatio = loaded.canvasRatio
        activeTransitionId = loaded.activeTransitionId
        activeAnimationId = loaded.activeAnimationId
        shakeEnabled = loaded.shakeEnabled
        shakeStartMs = loaded.shakeStartMs
        shakeEndMs = loaded.shakeEndMs
        shakeIntensity = loaded.shakeIntensity
        activeAnimMode = loaded.activeAnimMode
        activeAnimDurationMs = loaded.activeAnimDurationMs
        canvasZoom = loaded.canvasZoom
        activeTransitionName = loaded.activeTransitionName
        activeTransitionDurationMs = loaded.activeTransitionDurationMs
        activeEffectTrackType = loaded.activeEffectTrackType
        activeSticker = loaded.activeSticker
        stickerOffsetX = loaded.stickerOffsetX
        stickerOffsetY = loaded.stickerOffsetY
        stickerScale = loaded.stickerScale
        canvasBgName = loaded.canvasBgName
        clipOpacity = loaded.clipOpacity
        mainClipMuted = false
        audioMuted = false
        audioFadeMs = loaded.audioFadeMs
        overlayScale = loaded.overlayScale
        overlayMuted = loaded.overlayMuted
        overlayStartMs = loaded.overlayStartMs
        overlayEndMs = loaded.overlayEndMs
        overlaySpliceName = loaded.overlaySpliceName
        voiceFxId = loaded.voiceFxId
        voicePitch = loaded.voicePitch
        exportHeight = loaded.exportHeight
        exportCfg = exportCfg.copy(fps = loaded.exportFps, useHevc = loaded.exportHevc, bitrateMbps = loaded.exportBitrateMbps)
        maskGrade = ProMaskGradeState(
            maskFeather = loaded.maskFeather,
            maskSize = loaded.maskSize,
            maskRotation = loaded.maskRotation,
            maskInvert = loaded.maskInvert,
            maskCenterX = loaded.maskCenterX,
            maskCenterY = loaded.maskCenterY,
            chromaColorMode = loaded.chromaColorMode,
            chromaFeather = loaded.chromaFeather,
            chromaSpill = loaded.chromaSpill,
            whites = loaded.whites,
            blacks = loaded.blacks,
            fade = loaded.fade
        )
        proTextStyle = runCatching { if (loaded.proTextStyleJson.isNotBlank()) ProTextStyle.fromJson(org.json.JSONObject(loaded.proTextStyleJson)) else ProTextStyle() }.getOrDefault(ProTextStyle())
        extraTextLayers = NexoraTextLayer.listFromJsonString(loaded.extraTextLayersJson)
        srtCues = SrtCue.listFromJsonString(loaded.srtCuesJson)
        audioEq = runCatching { if (loaded.audioEqJson.isNotBlank()) NexoraAudioEqState.fromJson(org.json.JSONObject(loaded.audioEqJson)) else NexoraAudioEqState() }.getOrDefault(NexoraAudioEqState())
        sfxClips = NexoraSfxClip.listFromJsonString(loaded.sfxClipsJson)
        stickerRotationDeg = loaded.stickerRotationDeg
        stickerStartMs = loaded.stickerStartMs
        stickerEndMs = loaded.stickerEndMs
        proFx = ProFxState(
            filmGrain = loaded.filmGrain,
            dreamyGlow = loaded.dreamyGlow,
            videoFadeSec = loaded.videoFadeSec,
            cinemaBars = loaded.cinemaBars,
            beatFlash = loaded.beatFlash,
            proGradeId = loaded.proGradeId,
            filmScratches = loaded.filmScratches,
            invertXray = loaded.invertXray,
            pixelate = loaded.pixelate,
            comicMode = loaded.comicMode,
            kaleidoscope = loaded.kaleidoscope
        )
        keyframeTrack.clear()
        val kfsToLoad = if (loaded.keyframes.isNotEmpty()) loaded.keyframes else loaded.keyframeTimesMs.map { V9Keyframe(it) }
        kfsToLoad.forEach { kf -> keyframeTrack.addOrUpdate(kf) }
        keyframeCount = keyframeTrack.getAll().size
        audioEngine.clearBeats()
        loaded.beatMarkersMs.forEach { audioEngine.addBeat(it) }
        beatCount = audioEngine.getBeatMarkers().size
        // Neutral reset: clear prior project media/players so null/empty fields never leak stale state
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        bgAudioPlayer.stop()
        bgAudioPlayer.clearMediaItems()
        pipPlayer.stop()
        pipPlayer.clearMediaItems()
        attachedAudioUri = null
        attachedAudioName = ""
        overlayVideoUri = null
        selectedVideoUri = null
        selectedClipId = null
        timelineClips = emptyList()
        hasVideo = false
        needsInitialClipInit = false

        loaded.attachedAudioUriString?.takeIf { it.isNotBlank() }?.let { aStr ->
            val aUri = Uri.parse(aStr)
            attachedAudioUri = aUri
            attachedAudioName = aUri.lastPathSegment ?: "Audio Track"
            bgAudioPlayer.setMediaItem(MediaItem.fromUri(aUri))
            bgAudioPlayer.prepare()
        }
        loaded.overlayImageUriString?.takeIf { it.isNotBlank() }?.let { imgStr ->
            val iUri = Uri.parse(imgStr)
            runCatching {
                decodeScaledOverlayBitmap(context, iUri)
            }.onSuccess { raw ->
                if (raw != null) {
                    overlayImageUri = iUri
                    overlayRawBitmap = raw
                    overlayBitmap = raw.asImageBitmap()
                }
            }
        }
        loaded.overlayVideoUriString?.takeIf { it.isNotBlank() }?.let { oStr ->
            val oUri = Uri.parse(oStr)
            overlayVideoUri = oUri
            pipPlayer.setMediaItem(MediaItem.fromUri(oUri))
            pipPlayer.prepare()
            pipPlayer.volume = if (overlayMuted) 0f else volume.coerceIn(0f, 1f)
        }
        loaded.videoUriString?.takeIf { it.isNotBlank() }?.let { uStr ->
            selectedVideoUri = Uri.parse(uStr)
        }
        if (loaded.clips.isNotEmpty()) {
            timelineEngine.restoreSnapshot(V9TimelineSnapshot(clips = loaded.clips, markersMs = loaded.beatMarkersMs))
            timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
            selectedClipId = timelineClips.firstOrNull()?.id
            needsInitialClipInit = false
            glSurface?.let { exoPlayer.setVideoSurface(it) }
            syncClipsToPlayer(timelineClips, 0L)
            hasVideo = true
        } else {
            selectedVideoUri?.let { uri ->
                needsInitialClipInit = true
                mainClipMuted = false
                if (volume <= 0.01f) volume = 1f
                exoPlayer.volume = volume.coerceIn(0f, 1f)
                exoPlayer.setMediaItem(MediaItem.fromUri(uri))
                glSurface?.let { exoPlayer.setVideoSurface(it) }
                exoPlayer.prepare()
                hasVideo = true
            }
        }
    }

    DisposableEffect(context) {
        val lifecycle = (context as? androidx.lifecycle.LifecycleOwner)?.lifecycle
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE -> {
                    exoPlayer.pause()
                    bgAudioPlayer.pause()
                    pipPlayer.pause()
                    isPlaying = false
                    glViewRef?.onPause()
                }
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    if ((hasVideo || timelineClips.isNotEmpty()) && NexoraV9AppSettings.load(context).autosaveEnabled) {
                        runCatching {
                            currentProjectId = NexoraV9ProjectStore.saveAndSyncProject(
                                context, currentProjectId, currentProjectName, buildCurrentDraftData(), durationMs
                            )
                        }.onFailure { e -> toast("Autosave failed: ${e.message}") }
                    }
                }
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> {
                    glViewRef?.onResume()
                }
                else -> {}
            }
        }
        lifecycle?.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            NexoraV9ExportEngine.cancelExport()
            realMediaTools.stopVoiceoverRecording()
            exoPlayer.release()
            bgAudioPlayer.release()
            pipPlayer.release()
            glViewRef?.releaseExternalSurface()
        }
    }

    LaunchedEffect(speed, voicePitch) {
        val pp = androidx.media3.common.PlaybackParameters(
            speed.coerceIn(0.25f, 3.0f),
            voicePitch.coerceIn(0.5f, 2.0f)
        )
        exoPlayer.playbackParameters = pp
        bgAudioPlayer.playbackParameters = pp
    }
    LaunchedEffect(volume, speed, audioMuted, mainClipMuted) {
        val v = if (audioMuted) 0f else volume.coerceIn(0f, 1f)
        val sp = speed.coerceIn(0.25f, 3.0f)
        exoPlayer.volume = if (mainClipMuted) 0f else volume.coerceIn(0f, 1f)
        bgAudioPlayer.volume = v
        exoPlayer.setPlaybackSpeed(sp)
        bgAudioPlayer.setPlaybackSpeed(sp)
        pipPlayer.setPlaybackSpeed(sp)
        pipPlayer.volume = if (overlayMuted) 0f else volume.coerceIn(0f, 1f)
    }

    LaunchedEffect(selectedVideoUri) {
        val uri = selectedVideoUri ?: return@LaunchedEffect
        filmstripThumbs = withContext(Dispatchers.IO) {
            NexoraV9FilmstripExtractor.extractThumbnails(context, uri, frameCount = 12)
        }
    }

    LaunchedEffect(attachedAudioUri) {
        val audioSrc = attachedAudioUri ?: run { waveformPeaks = emptyList(); return@LaunchedEffect }
        waveformPeaks = withContext(Dispatchers.IO) {
            NexoraV9WaveformExtractor.extractNormalizedPeaks(context, audioSrc, 72)
        }
    }

    val currentClips by rememberUpdatedState(timelineClips)
    val currentDuration by rememberUpdatedState(durationMs)
    val currentSfxClips by rememberUpdatedState(sfxClips)
    LaunchedEffect(hasVideo, isPlaying) {
        var lastSfxPosMs = -1L
        while (hasVideo && isPlaying) {
            val clipsNow = currentClips
            val durNow = currentDuration.coerceAtLeast(1L)
            val idx = exoPlayer.currentMediaItemIndex.coerceIn(0, (clipsNow.size - 1).coerceAtLeast(0))
            val prevDur = clipsNow.take(idx).sumOf { it.durationMs }
            val posNow = (prevDur + exoPlayer.currentPosition.coerceAtLeast(0L)).coerceAtMost(durNow)
            if (lastSfxPosMs in 0L until posNow) {
                currentSfxClips.forEach { clip ->
                    if (clip.startMs in (lastSfxPosMs + 1L)..posNow) {
                        NexoraSfxSynthesizer.previewSfx(context, clip.sfxId, clip.volume)
                    }
                }
            }
            lastSfxPosMs = posNow
            playheadMs = posNow
            val fadeCfg = V9AudioConfig(baseVolume = volume.coerceIn(0f, 1f), fadeInMs = audioFadeMs, fadeOutMs = audioFadeMs, isMuted = audioMuted)
            bgAudioPlayer.volume = audioEngine.evaluateVolumeAt(posNow, durNow, fadeCfg)
            exoPlayer.volume = if (mainClipMuted) 0f else volume.coerceIn(0f, 1f)
            delay(50L)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        if (uri != null) {
            mainClipMuted = false
            if (volume <= 0.01f) volume = 1f
            if (hasVideo && timelineClips.isNotEmpty()) {
                // Append new clip to existing timeline instead of replacing
                val newDurMs = runCatching {
                    val mmr = android.media.MediaMetadataRetriever()
                    mmr.setDataSource(context, uri)
                    val d = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
                    mmr.release()
                    d.coerceAtLeast(500L)
                }.getOrDefault(5000L)
                val lastEnd = timelineClips.maxOfOrNull { it.endMs } ?: 0L
                val newIdx = timelineClips.size
                val appendedClip = V9TimelineClip(
                    id = "clip_${System.currentTimeMillis()}_$newIdx",
                    label = "Clip ${newIdx + 1}",
                    startMs = lastEnd,
                    endMs = lastEnd + newDurMs,
                    trimInMs = 0L,
                    trimOutMs = newDurMs,
                    sourceUri = uri.toString()
                )
                val updated = timelineClips + appendedClip
                timelineEngine.restoreSnapshot(V9TimelineSnapshot(clips = updated, markersMs = emptyList()))
                timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                selectedClipId = appendedClip.id
                durationMs = timelineClips.sumOf { (it.endMs - it.startMs).coerceAtLeast(100L) }
                exoPlayer.addMediaItem(
                    MediaItem.Builder()
                        .setUri(uri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(0L)
                                .setEndPositionMs(newDurMs)
                                .build()
                        )
                        .build()
                )
                exoPlayer.volume = volume.coerceIn(0f, 1f)
                toast("Appended Clip ${newIdx + 1}")
            } else {
                selectedVideoUri = uri
                exoPlayer.setMediaItem(MediaItem.fromUri(uri))
                glSurface?.let { exoPlayer.setVideoSurface(it) }
                mainClipMuted = false
                if (volume <= 0.01f) volume = 1f
                exoPlayer.volume = volume.coerceIn(0f, 1f)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = false
                exoPlayer.pause()
                exoPlayer.seekTo(0L)
                hasVideo = true
                isPlaying = false
                needsInitialClipInit = true
                timelineClips = emptyList()
                selectedClipId = null
            }
        }
    }

    val overlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        if (uri != null) {
            runCatching {
                decodeScaledOverlayBitmap(context, uri)
            }.onSuccess { raw ->
                overlayImageUri = if (raw != null) uri else null
                overlayRawBitmap = raw
                overlayBitmap = raw?.asImageBitmap()
                if (raw != null) toast("PIP added — drag to move")
            }
        }
    }

    val videoOverlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        if (uri != null) {
            overlayVideoUri = uri
            overlayImageUri = null
            overlayBitmap = null
            overlayRawBitmap = null
            overlayStartMs = playheadMs
            overlayEndMs = (playheadMs + 6000L).coerceAtMost(durationMs.coerceAtLeast(6000L))
            overlaySelected = true
            pipPlayer.setMediaItem(MediaItem.fromUri(uri))
            pipPlayer.prepare()
            pipPlayer.volume = if (overlayMuted) 0f else volume.coerceIn(0f, 1f)
            if (isPlaying) pipPlayer.play()
            toast("Video PIP added — drag or pinch to resize")
        }
    }

    val replaceClipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        if (uri != null) {
            pushHistory("Replace clip")
            selectedVideoUri = uri
            mainClipMuted = false
            if (volume <= 0.01f) volume = 1f
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            glSurface?.let { exoPlayer.setVideoSurface(it) }
            exoPlayer.volume = volume.coerceIn(0f, 1f)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
            exoPlayer.seekTo(0L)
            hasVideo = true
            isPlaying = false
            needsInitialClipInit = true
            toast("Clip replaced")
        }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        if (uri != null) {
            runCatching {
                val displayName = context.contentResolver.query(
                    uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                val songName = displayName ?: uri.lastPathSegment ?: "Audio Track"
                val songDurMs = runCatching {
                    val mmr = android.media.MediaMetadataRetriever()
                    mmr.setDataSource(context, uri)
                    val d = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                    mmr.release()
                    d
                }.getOrNull()?.takeIf { it > 0L } ?: durationMs.coerceAtLeast(5000L)
                val newClip = NexoraAudioClip(
                    uri = uri,
                    name = songName,
                    startMs = playheadMs.coerceAtLeast(0L),
                    endMs = playheadMs.coerceAtLeast(0L) + songDurMs
                )
                audioClips = (audioClips + newClip).sortedBy { it.startMs }
                selectedAudioClipId = newClip.id
                attachedAudioUri = uri
                attachedAudioName = songName
                audioMuted = false
                if (volume <= 0.01f) volume = 1f
                bgAudioPlayer.setMediaItem(MediaItem.fromUri(uri))
                bgAudioPlayer.prepare()
                bgAudioPlayer.seekTo(playheadMs.coerceAtLeast(0L))
                bgAudioPlayer.volume = volume.coerceIn(0f, 1f)
                bgAudioPlayer.setPlaybackSpeed(speed.coerceIn(0.25f, 3.0f))
                if (isPlaying) bgAudioPlayer.play()
                toast("Song added: $attachedAudioName")
            }.onFailure {
                toast("Could not load song — try MP3/M4A/WAV")
            }
        }
    }

    val srtPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { raw ->
                val parsed = NexoraProTextEngine.parseSrtOrVtt(raw)
                if (parsed.isNotEmpty()) {
                    srtCues = parsed
                    toast("Imported ${parsed.size} subtitles (.srt/.vtt)")
                } else {
                    toast("No valid cues found in file")
                }
            }.onFailure { toast("Failed to read subtitle file") }
        }
    }
    val lutPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        if (uri != null) {
            NexoraV9LutLoader.parseCubeLut(context, uri)
                .onSuccess { lut ->
                    undoStack.push(currentSnap())
                    brightness = lut.brightnessOffset
                    contrast = lut.contrastScale
                    saturation = lut.saturationScale
                    warmth = lut.warmthOffset
                    toast("LUT Loaded: ${lut.title} (${lut.size}^3)")
                }
                .onFailure { e -> toast("Invalid LUT: ${e.message}", long = true) }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            realMediaTools.startVoiceoverRecording().onSuccess {
                isRecordingVo = true
                toast("Recording VO...")
            }
        } else {
            toast("Mic permission denied")
        }
    }

    // Live keyframe evaluation
    val evalKf = remember(playheadMs, keyframeCount) { keyframeTrack.evaluateAt(playheadMs) }
    LaunchedEffect(launchConfig) {
        val prefs = NexoraV9AppSettings.load(context)
        exportHeight = if (launchConfig.exportHeight in listOf(480, 720, 1080, 1440, 2160)) launchConfig.exportHeight else prefs.defaultExportHeight
        exportCfg = exportCfg.copy(fps = prefs.defaultExportFps, useHevc = prefs.defaultExportHevc)
        if (launchConfig.initialRatio.isNotBlank()) canvasRatio = launchConfig.initialRatio
        if (launchConfig.initialScript.isNotBlank()) customText = launchConfig.initialScript
        if (launchConfig.karaokeOn) karaokeOn = true
        if (launchConfig.autoEnhance) {
            brightness = 0.08f
            contrast = 1.12f
            saturation = 1.18f
            warmth = 0.06f
        }
        if (launchConfig.chromaKeyOn) chromaKey = 0.55f
        when (launchConfig.initialTabName) {
            "EDIT" -> activeTab = StudioTab.EDIT
            "AUDIO" -> activeTab = StudioTab.AUDIO
            "TEXT" -> activeTab = StudioTab.TEXT
            "OVERLAY" -> activeTab = StudioTab.OVERLAY
            "ADJUST" -> activeTab = StudioTab.ADJUST
        }
        if (launchConfig.loadSavedDraft) {
            val loaded = if (!launchConfig.projectId.isNullOrBlank()) {
                NexoraV9ProjectStore.loadProjectDraft(context, launchConfig.projectId)
            } else {
                NexoraV9ProjectStore.loadDraft(context)
            }
            if (loaded != null) {
                applyLoadedDraft(loaded)
            }
        } else if (launchConfig.mediaUris.isNotEmpty()) {
            val videoUris = mutableListOf<Uri>()
            val imageUris = mutableListOf<Uri>()
            launchConfig.mediaUris.forEach { u ->
                val mime = context.contentResolver.getType(u) ?: ""
                if (mime.startsWith("image/")) imageUris.add(u) else videoUris.add(u)
            }
            if (imageUris.isNotEmpty() && videoUris.isEmpty()) {
                runCatching {
                    decodeScaledOverlayBitmap(context, imageUris.first())
                }.onSuccess { raw ->
                    overlayRawBitmap = raw
                    overlayBitmap = raw?.asImageBitmap()
                    hasVideo = true
                }
            } else if (videoUris.isNotEmpty()) {
                val firstUri = videoUris.first()
                selectedVideoUri = firstUri
                hasVideo = true

                // Build real multi-clip list with durations off the main thread
                val builtClips = withContext(Dispatchers.IO) {
                    val mmr = android.media.MediaMetadataRetriever()
                    val list = mutableListOf<V9TimelineClip>()
                    var cursorMs = 0L
                    videoUris.forEachIndexed { idx, uri ->
                        val dur = runCatching {
                            mmr.setDataSource(context, uri)
                            mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
                        }.getOrDefault(5000L).coerceAtLeast(500L)
                        list.add(
                            V9TimelineClip(
                                id = "clip_${System.currentTimeMillis()}_$idx",
                                label = "Clip ${idx + 1}",
                                startMs = cursorMs,
                                endMs = cursorMs + dur,
                                trimInMs = 0L,
                                trimOutMs = dur,
                                sourceUri = uri.toString()
                            )
                        )
                        cursorMs += dur
                    }
                    runCatching { mmr.release() }
                    list
                }

                timelineEngine.restoreSnapshot(V9TimelineSnapshot(clips = builtClips, markersMs = emptyList()))
                timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                selectedClipId = timelineClips.firstOrNull()?.id
                durationMs = timelineClips.sumOf { (it.endMs - it.startMs).coerceAtLeast(100L) }
                needsInitialClipInit = false

                val items = videoUris.zip(builtClips).map { (uri, c) ->
                    MediaItem.Builder()
                        .setUri(uri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(0L)
                                .setEndPositionMs((c.endMs - c.startMs).coerceAtLeast(500L))
                                .build()
                        )
                        .build()
                }
                mainClipMuted = false
                if (volume <= 0.01f) volume = 1f
                exoPlayer.volume = volume.coerceIn(0f, 1f)
                exoPlayer.setMediaItems(items)
                glSurface?.let { exoPlayer.setVideoSurface(it) }
                exoPlayer.prepare()
                exoPlayer.playWhenReady = false
                exoPlayer.pause()
                exoPlayer.seekTo(0L)
                isPlaying = false
                toast("Loaded ${builtClips.size} clip(s)")
            }
        }
    }

    LaunchedEffect(selectedVideoUri) {
        val u = selectedVideoUri
        previewThumbBitmap = if (u != null) NexoraV9ThumbLoader.loadFrame(context, u, 180) else null
    }

    LaunchedEffect(selectedVideoUri, blurBgLevel) {
        val u = selectedVideoUri
        blurredBgBitmap = if (u != null && blurBgLevel != NexoraBlurBgLevel.OFF) {
            NexoraV9BlurBgEngine.buildBlurredFrame(context, u, blurBgLevel.passes)
        } else null
    }

    val activeKaraokePreset = remember(karaokePresetId) {
        NexoraV9KaraokeEngine.stylePresets.firstOrNull { it.id == karaokePresetId }
            ?: NexoraV9KaraokeEngine.stylePresets.first()
    }

    var workspace by remember { mutableStateOf(com.acf.standalone.v9.engine.V9WorkspaceState()) }
    var showWorkspacePanel by remember { mutableStateOf(false) }
    val isLight = workspace.themeMode == com.acf.standalone.v9.engine.V9ThemeMode.LIGHT
    val bgDark = if (isLight) Color(0xFFF1F5F9) else Color(0xFF0A0A0D)
    val surfaceDark = if (isLight) Color(0xFFFFFFFF) else Color(0xFF14151B)
    val accentCyan = Color(0xFF00E5FF)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgDark)
            .systemBarsPadding()
    ) {
        // 1. TOP BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "✕",
                color = Color.White,
                fontSize = 18.sp,
                modifier = Modifier.clip(CircleShape).clickable {
                    if ((hasVideo || timelineClips.isNotEmpty()) && NexoraV9AppSettings.load(context).autosaveEnabled) {
                        runCatching {
                            currentProjectId = NexoraV9ProjectStore.saveAndSyncProject(
                                context, currentProjectId, currentProjectName, buildCurrentDraftData(), durationMs
                            )
                        }
                    }
                    onClose()
                }.padding(6.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF22242E))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        if (isExporting) "$exportProgress%" else "${exportHeight}p·${exportCfg.fps}",
                        color = Color(0xFFE2E8F0),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            if (!isExporting) showExportDialog = true
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isExporting) Color(0xFFEF4444) else accentCyan)
                        .clickable {
                            if (isExporting) {
                                NexoraV9ExportEngine.cancelExport()
                                isExporting = false
                                exportProgress = 0
                                toast("Export cancelled")
                                return@clickable
                            }
                            val vUri = selectedVideoUri
                            if (vUri == null) {
                                toast("Import a video first")
                            } else {
                                isExporting = true
                                exportProgress = 1
                                NexoraV9ExportEngine.exportAsync(
                                    context = context,
                                    videoUri = vUri,
                                    snap = currentSnap(),
                                    rotationDeg = rotationDeg,
                                    flipX = flipX,
                                    flipY = flipY,
                                    targetFps = exportCfg.fps,
                                    useHevc = exportCfg.useHevc,
                                    targetBitrateMbps = exportCfg.bitrateMbps,
                                    customFileName = exportCfg.customFileName,
                                    attachedAudioUri = attachedAudioUri,
                                    clips = timelineClips,
                                    pipBitmap = overlayRawBitmap,
                                    overlayVideoUri = overlayVideoUri,
                                    overlayMuted = overlayMuted,
                                    overlayStartMs = overlayStartMs,
                                    overlayEndMs = overlayEndMs,
                                    pipOffsetX = pipOffsetX,
                                    pipOffsetY = pipOffsetY,
                                    karaokeOn = karaokeOn,
                                    karaokePresetId = karaokePresetId,
                                    textOffsetX = textOffsetX,
                                    textOffsetY = textOffsetY,
                                    targetHeight = exportHeight,
                                    mainClipMuted = mainClipMuted,
                                    audioMuted = audioMuted,
                                    audioPitch = voicePitch,
                                    maskType = maskType,
                                    filmGrain = proFx.filmGrain,
                                    dreamyGlow = proFx.dreamyGlow,
                                    videoFadeSec = proFx.videoFadeSec,
                                    cinemaBars = proFx.cinemaBars,
                                    beatFlash = proFx.beatFlash,
                                    proGradeId = proFx.proGradeId,
                                    filmScratches = proFx.filmScratches,
                                    invertXray = proFx.invertXray,
                                    pixelate = proFx.pixelate,
                                    comicMode = proFx.comicMode,
                                    kaleidoscope = proFx.kaleidoscope,
                                    shakeIntensity = if (shakeEnabled && activeEffectTrackType == "Shake") shakeIntensity else 0f,
                                    shakeStartMs = shakeStartMs,
                                    shakeEndMs = shakeEndMs,
                                    clipOpacity = clipOpacity,
                                    activeSticker = activeSticker,
                                    stickerOffsetX = stickerOffsetX,
                                    stickerOffsetY = stickerOffsetY,
                                    stickerScale = stickerScale,
                                    targetAspectRatio = when (canvasRatio) {
                                        "9:16" -> 9f / 16f
                                        "16:9" -> 16f / 9f
                                        "1:1" -> 1f
                                        "4:5" -> 4f / 5f
                                        else -> 0f
                                    },
                                    overlayScale = overlayScale,
                                    overlayOpacity = overlayOpacity,
                                    audioFadeMs = audioFadeMs,
                                    maskFeather = maskGrade.maskFeather,
                                    maskSize = maskGrade.maskSize,
                                    maskRotation = maskGrade.maskRotation,
                                    maskInvert = maskGrade.maskInvert,
                                    maskCenterX = maskGrade.maskCenterX,
                                    maskCenterY = maskGrade.maskCenterY,
                                    chromaColorMode = maskGrade.chromaColorMode,
                                    chromaFeather = maskGrade.chromaFeather,
                                    chromaSpill = maskGrade.chromaSpill,
                                    whites = maskGrade.whites,
                                    blacks = maskGrade.blacks,
                                    fade = maskGrade.fade,
                                    proTextStyle = proTextStyle,
                                    extraTextLayers = extraTextLayers,
                                    srtCues = srtCues,
                                    audioEq = audioEq,
                                    sfxClips = sfxClips,
                                    canvasBgName = canvasBgName,
                                    stickerRotationDeg = stickerRotationDeg,
                                    stickerStartMs = stickerStartMs,
                                    stickerEndMs = stickerEndMs,
                                    overlaySpliceName = overlaySpliceName,
                                    onProgress = { pct -> mainHandler.post { exportProgress = pct } },
                                    onResult = { msg ->
                                        mainHandler.post {
                                            isExporting = false
                                            exportProgress = 0
                                        }
                                        toast(msg, long = true)
                                    }
                                )
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        if (isExporting) "Cancel" else "Export",
                        color = if (isExporting) Color.White else Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 2. PREVIEW CANVAS
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(brush = NexoraCanvasBgCatalog.resolvePreviewBrush(canvasBgName)),
            contentAlignment = Alignment.Center
        ) {
            if (blurBgLevel != NexoraBlurBgLevel.OFF && blurredBgBitmap != null) {
                NexoraBlurBgPreviewLayer(blurredBitmap = blurredBgBitmap, dimAlpha = blurBgLevel.dimAlpha)
            }
            if (!hasVideo) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1A1C24))
                        .clickable { videoPicker.launch(arrayOf("video/*")) }
                        .padding(horizontal = 28.dp, vertical = 20.dp)
                ) {
                    Text("+", color = accentCyan, fontSize = 32.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.height(4.dp))
                    Text("New Project", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Tap to import video", color = Color(0xFF94A3B8), fontSize = 11.sp)
                }
            } else {
                val ratioMod = when (canvasRatio) {
                    "9:16" -> Modifier.fillMaxHeight().aspectRatio(9f / 16f)
                    "16:9" -> Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    "1:1" -> Modifier.fillMaxHeight().aspectRatio(1f)
                    "4:5" -> Modifier.fillMaxHeight().aspectRatio(4f / 5f)
                    else -> Modifier.fillMaxHeight().aspectRatio(videoAspectRatio)
                }
                AndroidView(
                    factory = { ctx ->
                        NexoraGlShaderView(ctx).also { glViewRef = it }.apply {
                            renderer.onSurfaceReady = { surf ->
                                glSurface = surf
                                post { exoPlayer.setVideoSurface(surf) }
                            }
                        }
                    },
                    update = { view ->
                        view.renderer.brightness = brightness
                        view.renderer.contrast = contrast
                        view.renderer.saturation = saturation
                        view.renderer.highlights = highlights
                        view.renderer.shadows = shadows
                        view.renderer.sharpness = sharpness
                        view.renderer.warmth = warmth
                        view.renderer.tint = tint
                        view.renderer.exposure = exposure
                        view.renderer.rgbSplit = rgbSplit
                        view.renderer.vhsAmount = vhsAmount
                        view.renderer.vignette = vignette
                        view.renderer.chromaKey = chromaKey
                        view.renderer.maskType = maskType
                        val trDur = activeTransitionDurationMs.coerceIn(200L, 2000L).toFloat()
                        val cutBoundaries = if (timelineClips.size > 1) timelineClips.drop(1).map { it.startMs } else listOf(0L)
                        val nearestDist = cutBoundaries.minOfOrNull { kotlin.math.abs(playheadMs - it) } ?: Long.MAX_VALUE
                        val trP = if (activeTransitionId == "none" || nearestDist > trDur.toLong()) 1f else (nearestDist.toFloat() / trDur).coerceIn(0f, 1f)
                        val trAlpha = when (activeTransitionId) {
                            "fade", "dissolve" -> trP
                            "flash" -> if (trP < 0.5f) 0.2f + trP * 1.6f else 1f
                            else -> 1f
                        }
                        val trShiftX = when (activeTransitionId) {
                            "slide_left" -> (1f - trP) * 0.45f
                            "slide_right" -> -(1f - trP) * 0.45f
                            "glitch" -> if (trP < 0.8f) ((playheadMs % 3) - 1) * 0.04f else 0f
                            else -> 0f
                        }
                        val trScale = when (activeTransitionId) {
                            "zoom_in" -> 0.72f + trP * 0.28f
                            else -> 1f
                        }
                        view.renderer.rotationDeg = rotationDeg + evalKf.rotationDeg
                        view.renderer.flipX = if (flipX) -1f else 1f
                        view.renderer.flipY = if (flipY) -1f else 1f
                        view.renderer.zoomScale = (evalKf.scale * trScale).coerceIn(0.3f, 3f)
                        view.renderer.frameAlpha = (evalKf.alpha * trAlpha).coerceIn(0f, 1f)
                        view.renderer.shiftX = trShiftX
                        val inShakeRange = shakeEnabled && playheadMs in shakeStartMs..shakeEndMs
                        when (activeEffectTrackType) {
                            "RGB Split" -> {
                                view.renderer.shakeAmount = 0f
                                view.renderer.rgbSplit = if (inShakeRange) shakeIntensity else 0f
                            }
                            "VHS" -> {
                                view.renderer.shakeAmount = 0f
                                view.renderer.vhsAmount = if (inShakeRange) shakeIntensity else 0f
                            }
                            else -> {
                                view.renderer.shakeAmount = if (inShakeRange) shakeIntensity else 0f
                            }
                        }
                        val animDur = activeAnimDurationMs.coerceAtLeast(300L).toFloat()
                        val selClip = timelineClips.find { it.id == selectedClipId } ?: timelineClips.firstOrNull()
                        val cStart = selClip?.startMs ?: 0L
                        val cEnd = selClip?.endMs ?: durationMs.coerceAtLeast(1000L)
                        val animFrame = com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog.evaluateAnimation(
                            animId = activeAnimationId, mode = activeAnimMode,
                            playheadMs = playheadMs, clipStartMs = cStart, clipEndMs = cEnd, animDurMs = animDur.toLong()
                        )
                        view.renderer.blurAmount = animFrame.blur
                        view.renderer.zoomScale = (evalKf.scale * trScale * canvasZoom * animFrame.zoom).coerceIn(0.3f, 4f)
                        view.renderer.frameAlpha = (evalKf.alpha * trAlpha * animFrame.alpha * clipOpacity).coerceIn(0f, 1f)
                        applyProFxToRenderer(view.renderer, proFx, playheadMs, durationMs)
                        applyMaskGradeToRenderer(view.renderer, maskGrade)
                    },
                    modifier = ratioMod
                        .graphicsLayer {
                            val af = if (hasVideo && activeAnimationId != "none") {
                                val selC = timelineClips.firstOrNull { it.id == selectedClipId } ?: timelineClips.firstOrNull()
                                com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog.evaluateAnimation(
                                    animId = activeAnimationId, mode = activeAnimMode, playheadMs = playheadMs,
                                    clipStartMs = selC?.startMs ?: 0L, clipEndMs = selC?.endMs ?: durationMs.coerceAtLeast(1000L),
                                    animDurMs = activeAnimDurationMs.coerceAtLeast(200L)
                                )
                            } else com.acf.standalone.v9.engine.V9ClipAnimFrame()
                            translationX = af.txPx
                            translationY = af.tyPx
                            rotationZ = af.rotDeg
                        }
                        .border(if (showCanvasBorder) 2.dp else 0.dp, if (showCanvasBorder) accentCyan else Color.Transparent)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                canvasZoom = (canvasZoom * zoom).coerceIn(0.5f, 3.5f)
                                showCanvasBorder = canvasZoom != 1f
                            }
                        }
                )
            }

            if (hasVideo && pinnedStickers.isNotEmpty()) {
                NexoraPinnedStickersOverlay(
                    layers = pinnedStickers,
                    playheadMs = playheadMs,
                    onMove = { id, nx, ny ->
                        val i = pinnedStickers.indexOfFirst { it.id == id }
                        if (i >= 0) pinnedStickers[i] = pinnedStickers[i].copy(offsetX = nx, offsetY = ny)
                    }
                )
            }
            // Draggable, Resizable, Rotatable & Timed Sticker Overlay
            if (activeSticker.isNotBlank() && hasVideo && playheadMs in stickerStartMs..stickerEndMs) {
                Text(
                    text = activeSticker,
                    fontSize = (38f * stickerScale).coerceIn(22f, 96f).sp,
                    modifier = Modifier
                        .offset { IntOffset(stickerOffsetX.roundToInt(), stickerOffsetY.roundToInt()) }
                        .graphicsLayer { rotationZ = stickerRotationDeg }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, rot ->
                                stickerOffsetX += pan.x
                                stickerOffsetY += pan.y
                                stickerScale = (stickerScale * zoom).coerceIn(0.5f, 2.5f)
                                stickerRotationDeg = ((stickerRotationDeg + rot + 180f) % 360f + 360f) % 360f - 180f
                            }
                        }
                )
            }

            // Center-Snap Alignment Guides (visible when dragging PIP or Text near center)
            val snapX = (kotlin.math.abs(pipOffsetX) < 12f && (overlayBitmap != null || overlayVideoUri != null)) ||
                (kotlin.math.abs(textOffsetX) < 12f && customText.isNotBlank())
            val snapY = (kotlin.math.abs(pipOffsetY) < 12f && (overlayBitmap != null || overlayVideoUri != null)) ||
                (kotlin.math.abs(textOffsetY) < 12f && customText.isNotBlank())
            if (snapX && hasVideo) {
                Box(
                    Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(accentCyan.copy(alpha = 0.55f))
                )
            }
            if (snapY && hasVideo) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(accentCyan.copy(alpha = 0.55f))
                )
            }

            // Draggable & Resizable PIP Overlay (Image or Synced Video)
            val pip = overlayBitmap
            val pipInRange = playheadMs in overlayStartMs..overlayEndMs
            if (pip != null) {
                NexoraSelectionFrame(
                    selected = overlaySelected,
                    offsetX = pipOffsetX,
                    offsetY = pipOffsetY,
                    sizeDp = (110f * overlayScale).coerceIn(56f, 260f),
                    rotationDeg = overlayRotationDeg,
                    accentCyan = accentCyan,
                    onTransform = { px, py, zoom, rot ->
                        pipOffsetX += px
                        pipOffsetY += py
                        overlayScale = (overlayScale * zoom).coerceIn(0.4f, 2.5f)
                        overlayRotationDeg += rot
                    },
                    onToggleSelect = {
                        overlaySelected = !overlaySelected
                        if (overlaySelected) activeTab = StudioTab.OVERLAY
                    },
                    onDelete = {
                        overlayRawBitmap = null
                        overlaySelected = false
                        overlayRotationDeg = 0f
                        toast("Overlay deleted")
                    }
                ) {
                    Image(
                        bitmap = pip,
                        contentDescription = "PIP",
                        contentScale = ContentScale.Fit,
                        alpha = overlayOpacity,
                        colorFilter = NexoraBlendModeHelper.composeColorFilter(overlaySpliceName),
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            if (overlayVideoUri != null && pipInRange) {
                NexoraSelectionFrame(
                    selected = overlaySelected,
                    offsetX = pipOffsetX,
                    offsetY = pipOffsetY,
                    sizeDp = (120f * overlayScale).coerceIn(64f, 280f),
                    rotationDeg = overlayRotationDeg,
                    accentCyan = accentCyan,
                    onTransform = { px, py, zoom, rot ->
                        pipOffsetX += px
                        pipOffsetY += py
                        overlayScale = (overlayScale * zoom).coerceIn(0.4f, 2.5f)
                        overlayRotationDeg += rot
                    },
                    onToggleSelect = {
                        overlaySelected = !overlaySelected
                        if (overlaySelected) activeTab = StudioTab.OVERLAY
                    },
                    onDelete = {
                        overlayVideoUri = null
                        overlaySelected = false
                        overlayRotationDeg = 0f
                        toast("Overlay deleted")
                    }
                ) {
                    AndroidView(
                        factory = { ctx ->
                            android.view.TextureView(ctx).apply {
                                isOpaque = false
                                alpha = overlayOpacity
                                pipPlayer.setVideoTextureView(this)
                            }
                        },
                        update = { tv ->
                            tv.alpha = overlayOpacity
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Draggable Pro Styled Text + Karaoke + Multi-Text Layers + SRT Subtitles
            if (customText.isNotBlank()) {
                if (karaokeOn) {
                    val words = remember(customText, durationMs) {
                        NexoraV9KaraokeEngine.splitToWords(CaptionSegment(0L, durationMs.coerceAtLeast(1000L), customText))
                    }
                    val activeWordIdx = NexoraV9KaraokeEngine.activeWordIndex(words, playheadMs)
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(textOffsetX.roundToInt(), textOffsetY.roundToInt()) }
                            .pointerInput(Unit) {
                                detectDragGestures { change, drag ->
                                    change.consume()
                                    textOffsetX += drag.x
                                    textOffsetY += drag.y
                                }
                            }
                            .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                words.forEachIndexed { idx, w ->
                                    withStyle(
                                        SpanStyle(
                                            color = if (idx == activeWordIdx) activeKaraokePreset.highlightColor else activeKaraokePreset.baseColor,
                                            fontWeight = if (idx == activeWordIdx) FontWeight.ExtraBold else FontWeight.SemiBold
                                        )
                                    ) { append(w.word) }
                                    if (idx < words.lastIndex) append(" ")
                                }
                            },
                            fontSize = activeKaraokePreset.fontSizeSp.sp
                        )
                    }
                } else {
                    NexoraStyledTextPreviewBox(
                        text = customText,
                        style = proTextStyle,
                        playheadMs = playheadMs,
                        startMs = 0L,
                        endMs = durationMs.coerceAtLeast(1000L),
                        offsetX = textOffsetX,
                        offsetY = textOffsetY,
                        onDrag = { dx, dy -> textOffsetX += dx; textOffsetY += dy },
                        onTap = { showProTextDialog = true }
                    )
                }
            }
            extraTextLayers.filter { playheadMs in it.startMs..it.endMs }.forEach { lyr ->
                NexoraStyledTextPreviewBox(
                    text = lyr.text,
                    style = lyr.style,
                    playheadMs = playheadMs,
                    startMs = lyr.startMs,
                    endMs = lyr.endMs,
                    offsetX = lyr.offsetX,
                    offsetY = lyr.offsetY,
                    onDrag = { dx, dy ->
                        extraTextLayers = extraTextLayers.map {
                            if (it.id == lyr.id) it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) else it
                        }
                    },
                    onTap = { showProTextDialog = true }
                )
            }
            if (srtCues.isNotEmpty()) {
                NexoraSrtSubtitleOverlay(
                    cues = srtCues,
                    playheadMs = playheadMs,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // 3. TRANSPORT BAR
        NexoraTransportBar(
            playheadMs = playheadMs,
            durationMs = durationMs,
            isPlaying = isPlaying,
            hasVideo = hasVideo,
            canUndo = historyUndo.isNotEmpty() || undoStack.canUndo,
            canRedo = historyRedo.isNotEmpty() || undoStack.canRedo,
            mainClipMuted = mainClipMuted,
            accentCyan = accentCyan,
            onStepFrame = { deltaMs ->
                if (hasVideo) {
                    if (isPlaying) {
                        exoPlayer.pause(); bgAudioPlayer.pause(); pipPlayer.pause()
                        isPlaying = false
                    }
                    val target = (playheadMs + deltaMs).coerceIn(0L, durationMs.coerceAtLeast(0L))
                    playheadMs = target
                    exoPlayer.seekTo(target)
                }
            },
            onPlayPause = {
                if (!hasVideo) {
                    videoPicker.launch(arrayOf("video/*"))
                } else if (isPlaying) {
                    exoPlayer.pause(); bgAudioPlayer.pause(); pipPlayer.pause()
                    isPlaying = false
                } else {
                    exoPlayer.play()
                    if (overlayVideoUri != null) {
                        val localPip = (playheadMs - overlayStartMs).coerceAtLeast(0L)
                        pipPlayer.seekTo(localPip)
                        pipPlayer.play()
                    }
                    if (attachedAudioUri != null) {
                        bgAudioPlayer.seekTo(playheadMs)
                        bgAudioPlayer.play()
                    }
                    isPlaying = true
                }
            },
            onUndo = {
                if (historyUndo.isNotEmpty()) {
                    val last = historyUndo.removeAt(historyUndo.lastIndex)
                    historyRedo.add(captureHistory(last.label))
                    restoreHistory(last)
                    toast("Undo: ${last.label}")
                } else {
                    undoStack.undo(currentSnap())?.let { applySnap(it); toast("Undo: Adjust") }
                }
            },
            onRedo = {
                if (historyRedo.isNotEmpty()) {
                    val next = historyRedo.removeAt(historyRedo.lastIndex)
                    historyUndo.add(captureHistory(next.label))
                    restoreHistory(next)
                    toast("Redo: ${next.label}")
                } else {
                    undoStack.redo(currentSnap())?.let { applySnap(it); toast("Redo: Adjust") }
                }
            },
            onToggleMute = {
                mainClipMuted = !mainClipMuted
                exoPlayer.volume = if (mainClipMuted) 0f else volume.coerceIn(0f, 1f)
                toast(if (mainClipMuted) "Clip muted" else "Clip unmuted")
            },
            onSaveCover = {
                selectedVideoUri?.let {
                    NexoraV9StillFrameExporter.saveFrameToDownloads(context, it, playheadMs)
                        .onSuccess { f -> toast("Cover saved: ${f.name}") }
                        .onFailure { e -> toast("Cover error: ${e.message}") }
                }
            },
            onImport = { videoPicker.launch(arrayOf("video/*")) }
        )

        // 4. TIMELINE AREA (CapCut Fixed-Center Playhead + Multi-Track)
        val pxPerSec = (62f * timelineZoom).coerceIn(20f, 240f)
        val totalTimelineDp = ((durationMs.coerceAtLeast(4000L) / 1000f) * pxPerSec).coerceAtLeast(220f)
        val density = androidx.compose.ui.platform.LocalDensity.current

        // Auto-scroll timeline during playback so playhead stays locked at center
        LaunchedEffect(playheadMs, isPlaying) {
            if (isPlaying && !timelineScroll.isScrollInProgress) {
                val targetPx = with(density) { ((playheadMs / 1000f) * pxPerSec).dp.toPx() }.toInt()
                timelineScroll.scrollTo(targetPx.coerceIn(0, timelineScroll.maxValue))
            }
        }
        // Keep playhead anchored under fixed center line when pinching to zoom
        LaunchedEffect(timelineZoom) {
            if (!timelineScroll.isScrollInProgress) {
                val targetPx = with(density) { ((playheadMs / 1000f) * pxPerSec).dp.toPx() }.toInt()
                timelineScroll.scrollTo(targetPx.coerceIn(0, timelineScroll.maxValue))
            }
        }
        // Scrubbing timeline updates ExoPlayer seek position in real time
        LaunchedEffect(timelineScroll.value, timelineScroll.isScrollInProgress) {
            if (hasVideo && timelineScroll.isScrollInProgress) {
                val sec = with(density) { timelineScroll.value.toDp().value / pxPerSec }
                val target = (sec * 1000f).toLong().coerceIn(0L, durationMs.coerceAtLeast(1L))
                playheadMs = if (magneticSnap) timelineEngine.snapToNearest(target, audioEngine.getBeatMarkers()) else target
                var acc = 0L
                var targetIdx = 0
                var localOffset = playheadMs
                for ((i, c) in timelineClips.withIndex()) {
                    if (playheadMs < acc + c.durationMs) {
                        targetIdx = i
                        localOffset = playheadMs - acc
                        break
                    }
                    acc += c.durationMs
                }
                if (timelineClips.isNotEmpty()) exoPlayer.seekTo(targetIdx, localOffset.coerceAtLeast(0L))
                else exoPlayer.seekTo(playheadMs)
                if (attachedAudioUri != null) bgAudioPlayer.seekTo(playheadMs)
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp)
                .background(surfaceDark)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        do {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount >= 2) {
                                val zoomChange = event.calculateZoom()
                                if (kotlin.math.abs(zoomChange - 1f) > 0.005f) {
                                    timelineZoom = (timelineZoom * zoomChange).coerceIn(0.35f, 4.0f)
                                }
                                event.changes.forEach { it.consume() }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            val halfW = maxWidth / 2
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(timelineScroll)
                    .padding(horizontal = halfW, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // 4A. Pro Frame-Accurate Timecode Ruler (10f / 20f + Sub-Ticks)
                Box(modifier = Modifier.width(totalTimelineDp.dp).height(24.dp)) {
                    val totalSecs = (durationMs / 1000L).toInt().coerceAtLeast(1)
                    val step = if (pxPerSec >= 65f) 1 else if (pxPerSec >= 40f) 2 else 3
                    val subDiv = if (pxPerSec >= 130f) 6 else if (pxPerSec >= 75f) 3 else 2
                    val totalSteps = totalSecs * subDiv
                    for (i in 0..totalSteps) {
                        val secFloat = i.toFloat() / subDiv.toFloat()
                        val isMajor = (i % (step * subDiv) == 0)
                        val modSec = i % subDiv
                        val xOff = (secFloat * pxPerSec).dp
                        if (isMajor) {
                            Text(
                                text = fmtTime((secFloat * 1000f).toLong()),
                                color = Color(0xFFE2E8F0),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.offset(x = xOff)
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = xOff, y = 14.dp)
                                    .width(1.dp)
                                    .height(9.dp)
                                    .background(Color(0xFFCBD5E1))
                            )
                        } else if (subDiv >= 3 && pxPerSec >= 75f && (modSec * 30 / subDiv) in listOf(10, 20)) {
                            val frameNum = modSec * 30 / subDiv
                            Text(
                                text = "${frameNum}f",
                                color = Color(0xFF94A3B8),
                                fontSize = 8.sp,
                                modifier = Modifier.offset(x = (xOff - 5.dp).coerceAtLeast(0.dp), y = 2.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = xOff, y = 16.dp)
                                    .width(1.dp)
                                    .height(7.dp)
                                    .background(Color(0xFF64748B))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .offset(x = xOff, y = 19.dp)
                                    .width(1.dp)
                                    .height(4.dp)
                                    .background(Color(0xFF475569))
                            )
                        }
                    }
                }

                // 4B. Video Filmstrip Track + Zero-Gap Seam + Diamond Keyframes
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    val clipsToShow = if (timelineClips.isEmpty()) listOf(null) else timelineClips
                    clipsToShow.forEachIndexed { idx, clip ->
                        val isSel = clip != null && clip.id == selectedClipId
                        val clipW = if (clip == null) 220f else ((clip.durationMs / 1000f) * pxPerSec).coerceAtLeast(24f)
                        Box(
                            modifier = Modifier
                                .width(clipW.dp)
                                .height(46.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (clip == null) Color(0xFF232530) else Color(0xFF11131A))
                                .border(
                                    width = if (isSel && !shakeSelected) 2.dp else 1.dp,
                                    color = if (isSel && !shakeSelected) Color.White else Color(0xFF334155),
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable {
                                    shakeSelected = false
                                    if (clip == null) videoPicker.launch(arrayOf("video/*"))
                                    else selectedClipId = clip.id
                                },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (clip != null && filmstripThumbs.isNotEmpty()) {
                                val totalDurF = durationMs.coerceAtLeast(1L).toFloat()
                                val nThumbs = filmstripThumbs.size
                                val iStart = ((clip.trimInMs / totalDurF) * nThumbs).toInt().coerceIn(0, (nThumbs - 1).coerceAtLeast(0))
                                val iEnd = ((clip.trimOutMs / totalDurF) * nThumbs).toInt().coerceIn(iStart + 1, nThumbs)
                                val slice = filmstripThumbs.subList(iStart, iEnd)
                                Row(modifier = Modifier.fillMaxSize()) {
                                    slice.forEach { thumb ->
                                        Image(
                                            bitmap = thumb,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                        )
                                    }
                                }
                            }
                            if (clip != null) {
                                Text(
                                    text = "${String.format("%.1f", clip.durationMs / 1000f)}s",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(start = 6.dp, top = 2.dp)
                                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                                        .padding(horizontal = 3.dp)
                                )
                                // Diamond Keyframe markers directly on clip
                                val kfs = keyframeTrack.getAll().filter { it.timeMs in clip.startMs..clip.endMs }
                                kfs.forEach { kf ->
                                    val frac = ((kf.timeMs - clip.startMs).toFloat() / clip.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
                                    Text(
                                        "◆",
                                        color = Color(0xFFFFFFFF),
                                        fontSize = 11.sp,
                                        modifier = Modifier
                                            .align(Alignment.CenterStart)
                                            .offset(x = (frac * (clipW - 14f)).dp)
                                    )
                                }
                            } else {
                                Text("Tap + to import video", color = Color(0xFF94A3B8), fontSize = 10.sp, modifier = Modifier.padding(horizontal = 10.dp))
                            }
                            if (isSel && !shakeSelected) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterStart)
                                        .width(10.dp)
                                        .fillMaxHeight()
                                        .background(Color.White)
                                        .pointerInput(clip.id) {
                                            detectHorizontalDragGestures(
                                                onDragEnd = { syncClipsToPlayer(timelineClips, playheadMs) }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                val deltaMs = (dragAmount * 20f).toLong()
                                                if (deltaMs != 0L && timelineEngine.trimStart(clip.id, deltaMs)) {
                                                    timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                                    durationMs = timelineClips.sumOf { it.durationMs }.coerceAtLeast(500L)
                                                }
                                            }
                                        }
                                )
                                Box(
                                    Modifier
                                        .align(Alignment.CenterEnd)
                                        .width(10.dp)
                                        .fillMaxHeight()
                                        .background(Color.White)
                                        .pointerInput(clip.id) {
                                            detectHorizontalDragGestures(
                                                onDragEnd = { syncClipsToPlayer(timelineClips, playheadMs) }
                                            ) { change, dragAmount ->
                                                change.consume()
                                                val deltaMs = (dragAmount * 20f).toLong()
                                                if (deltaMs != 0L && timelineEngine.trimEnd(clip.id, deltaMs)) {
                                                    timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                                    durationMs = timelineClips.sumOf { it.durationMs }.coerceAtLeast(500L)
                                                }
                                            }
                                        }
                                )
                            }
                        }
                        // Zero-gap 1dp seam with floating transition button
                        if (clip != null && idx < clipsToShow.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(46.dp)
                                    .background(Color.White.copy(alpha = 0.85f))
                                    .zIndex(2f),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .requiredSize(16.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (activeTransitionId == "none") Color.White else accentCyan)
                                    .clickable {
                                        activeTab = StudioTab.EDIT
                                        val nextTr = when (activeTransitionId) {
                                            "none" -> "fade"
                                            "fade" -> "slide_left"
                                            "slide_left" -> "zoom_in"
                                            "zoom_in" -> "flash"
                                            "flash" -> "glitch"
                                            else -> "none"
                                        }
                                        activeTransitionId = nextTr
                                        exoPlayer.seekTo(0, 0L)
                                        playheadMs = 0L
                                        toast("Transition: $nextTr")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                    Text("◫", color = Color.Black, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    // Trailing + Add Clip button
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White)
                            .clickable { videoPicker.launch(arrayOf("video/*")) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+", color = Color.Black, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }

                                                // 4C + 4D + 4D2 extracted for bytecode headroom
                NexoraAudioAndTextTracksRow(
                    totalTimelineDp = totalTimelineDp,
                    pxPerSec = pxPerSec,
                    hasVideo = hasVideo,
                    waveformPeaks = waveformPeaks,
                    keyframeCount = keyframeCount,
                    keyframeTrack = keyframeTrack,
                    beatCount = beatCount,
                    audioEngine = audioEngine,
                    attachedAudioUri = attachedAudioUri,
                    attachedAudioName = attachedAudioName,
                    audioClips = audioClips,
                    selectedAudioClipId = selectedAudioClipId,
                    onSelectAudioClip = { id -> selectedAudioClipId = id },
                    onSplitAudioClip = {
                        val before = audioClips.size
                        val updated = audioClips.splitClipAt(selectedAudioClipId, playheadMs)
                        if (updated.size > before) {
                            audioClips = updated
                            toast("Audio split at ${fmtTime(playheadMs)}")
                        } else {
                            toast("Playhead ko audio clip ke beech mein rakho")
                        }
                    },
                    onDeleteAudioClip = {
                        val targetId = selectedAudioClipId
                        if (targetId != null) {
                            val updated = audioClips.filterNot { it.id == targetId }
                            audioClips = updated
                            selectedAudioClipId = null
                            if (updated.isEmpty()) {
                                attachedAudioUri = null
                                attachedAudioName = ""
                                bgAudioPlayer.stop()
                                bgAudioPlayer.clearMediaItems()
                            } else {
                                attachedAudioUri = updated.first().uri
                                attachedAudioName = updated.first().name
                            }
                            toast("Audio clip deleted")
                        }
                    },
                    customText = customText,
                    onPickAudio = { audioPicker.launch(arrayOf("audio/*", "application/ogg")) },
                    onOpenText = { activeTab = StudioTab.TEXT }
                )

                if (overlayVideoUri != null || overlayBitmap != null) {
                    NexoraOverlayPipTrackRow(
                        totalTimelineDp = totalTimelineDp,
                        pxPerSec = pxPerSec,
                        durationMs = durationMs,
                        isVideoOverlay = overlayVideoUri != null,
                        overlayStartMs = overlayStartMs,
                        overlayEndMs = overlayEndMs,
                        overlaySelected = overlaySelected,
                        onToggleSelect = {
                            overlaySelected = !overlaySelected
                            if (overlaySelected) activeTab = StudioTab.OVERLAY
                        },
                        onStartChange = { overlayStartMs = it },
                        onEndChange = { overlayEndMs = it }
                    )
                }

                                if (hasVideo && shakeEnabled) {
                    NexoraShakeEffectTrackRow(
                        totalTimelineDp = totalTimelineDp,
                        pxPerSec = pxPerSec,
                        durationMs = durationMs,
                        shakeStartMs = shakeStartMs,
                        shakeEndMs = shakeEndMs,
                        shakeSelected = shakeSelected,
                        onToggleSelect = {
                            shakeSelected = !shakeSelected
                            if (shakeSelected) activeTab = StudioTab.ADJUST
                        },
                        onStartChange = { shakeStartMs = it },
                        onEndChange = { shakeEndMs = it }
                    )
                }
            }

            // Locked Center White Playhead Line (exact CapCut style)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color.White)
            )
        }

        // 5. CONTEXTUAL TOOL DRAWER
        if (activeTab != StudioTab.NONE) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 230.dp)
                    .background(Color(0xFF191B23))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(activeTab.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Done",
                        color = accentCyan,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { activeTab = StudioTab.NONE }.padding(4.dp)
                    )
                }

                when (activeTab) {
                    StudioTab.ANIMATION -> NexoraAnimationPanel(
                        activeAnimMode = activeAnimMode,
                        activeAnimationId = activeAnimationId,
                        activeAnimDurationMs = activeAnimDurationMs,
                        onModeChange = { activeAnimMode = it },
                        onSelectAnim = { id, label ->
                            activeAnimationId = id
                            val seekPos = if (activeAnimMode == "Out") (durationMs - activeAnimDurationMs).coerceAtLeast(0L) else 0L
                            exoPlayer.seekTo(seekPos)
                            toast("Anim ($activeAnimMode): $label")
                        },
                        onDurationChange = { activeAnimDurationMs = it }
                    )
                    StudioTab.EDIT -> NexoraEditTabPanel(
                        magneticSnap = magneticSnap,
                        keyframeCount = keyframeCount,
                        selectedEasingLabel = selectedEasing.label,
                        canvasRatio = canvasRatio,
                        activeAnimMode = activeAnimMode,
                        activeAnimationId = activeAnimationId,
                        activeAnimDurationMs = activeAnimDurationMs,
                        activeTransitionName = activeTransitionName,
                        activeTransitionId = activeTransitionId,
                        onEditAction = { act ->
                            when (act) {
                                "split" -> {
                                    pushHistory("Split")
                                    if (timelineEngine.splitAt(playheadMs, V9TrackType.VIDEO)) {
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        syncClipsToPlayer(timelineClips, playheadMs)
                                        toast("Clip split (${timelineClips.size} clips)")
                                    } else toast("Move playhead inside clip")
                                }
                                "del_left" -> {
                                    pushHistory("Delete Left")
                                    if (timelineEngine.deleteLeftAt(playheadMs, V9TrackType.VIDEO)) {
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        syncClipsToPlayer(timelineClips, 0L)
                                        toast("Deleted left of playhead")
                                    } else toast("Move playhead inside clip")
                                }
                                "del_right" -> {
                                    pushHistory("Delete Right")
                                    if (timelineEngine.deleteRightAt(playheadMs, V9TrackType.VIDEO)) {
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        syncClipsToPlayer(timelineClips, playheadMs)
                                        toast("Deleted right of playhead")
                                    } else toast("Move playhead inside clip")
                                }
                                "duplicate" -> {
                                    val tid = selectedClipId ?: timelineClips.firstOrNull()?.id
                                    pushHistory("Duplicate")
                                    if (tid != null && timelineEngine.duplicate(tid) != null) {
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        syncClipsToPlayer(timelineClips, playheadMs)
                                        toast("Clip duplicated (${timelineClips.size} clips)")
                                    }
                                }
                                "ripple_del" -> {
                                    val tid = selectedClipId ?: timelineClips.firstOrNull()?.id
                                    if (timelineClips.size <= 1) {
                                        toast("Split first! Need 2+ clips to ripple delete")
                                    } else if (tid != null && run { pushHistory("Ripple Delete"); timelineEngine.rippleDelete(tid) }) {
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        selectedClipId = timelineClips.firstOrNull()?.id
                                        syncClipsToPlayer(timelineClips, playheadMs)
                                        toast("Ripple deleted (${timelineClips.size} left)")
                                    }
                                }
                                "copy" -> {
                                    val tid = selectedClipId ?: timelineClips.firstOrNull()?.id
                                    if (tid != null && timelineEngine.copyClip(tid)) toast("Clip copied")
                                }
                                "paste" -> {
                                    val pasted = timelineEngine.pasteAt(playheadMs, V9TrackType.VIDEO)
                                    if (pasted != null) {
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        selectedClipId = pasted.id
                                        syncClipsToPlayer(timelineClips, playheadMs)
                                        toast("Clip pasted (${timelineClips.size} total)")
                                    } else toast("Copy a clip first")
                                }
                                "delete" -> {
                                    val tid = selectedClipId ?: timelineClips.firstOrNull()?.id
                                    if (timelineClips.size <= 1) {
                                        timelineClips = emptyList(); selectedClipId = null
                                        exoPlayer.stop(); exoPlayer.clearMediaItems()
                                        selectedVideoUri = null; hasVideo = false; durationMs = 0L; playheadMs = 0L
                                        toast("Clip removed")
                                    } else if (tid != null && run { pushHistory("Delete"); timelineEngine.delete(tid) }) {
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        selectedClipId = timelineClips.firstOrNull()?.id
                                        syncClipsToPlayer(timelineClips, playheadMs)
                                        toast("Clip deleted (${timelineClips.size} left)")
                                    }
                                }
                                "rotate" -> { undoStack.push(currentSnap()); pushHistory("Rotate"); rotationDeg = (rotationDeg + 90f) % 360f; toast("Rotate: ${rotationDeg.toInt()}°") }
                                "mirror" -> { undoStack.push(currentSnap()); pushHistory("Mirror"); flipX = !flipX; toast(if (flipX) "Mirror ON" else "Mirror OFF") }
                                "flip_v" -> { undoStack.push(currentSnap()); pushHistory("Flip Vertical"); flipY = !flipY; toast(if (flipY) "Flip V ON" else "Flip V OFF") }
                                "trim" -> {
                                    val tid = selectedClipId ?: timelineClips.firstOrNull()?.id
                                    val clip = timelineClips.find { it.id == tid }
                                    if (clip != null && clip.endMs - clip.startMs > 1000L) {
                                        undoStack.push(currentSnap()); pushHistory("Trim")
                                        timelineEngine.trimEnd(clip.id, -500L)
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        syncClipsToPlayer(timelineClips, playheadMs)
                                        toast("Trimmed -0.5s (${durationMs / 1000}s total)")
                                    }
                                }
                                "snap" -> { magneticSnap = !magneticSnap; toast("Magnetic Snap: ${if (magneticSnap) "ON" else "OFF"}") }
                                "add_kf" -> {
                                    val nextScale = if (keyframeCount % 2 == 0) 1.0f else 1.15f
                                    pushHistory("add keyframe")
                                    keyframeTrack.addOrUpdate(V9Keyframe(playheadMs, scale = nextScale, alpha = 1f, easing = selectedEasing))
                                    keyframeCount = keyframeTrack.getAll().size
                                    toast("KF added at ${playheadMs}ms (${nextScale}x • ${selectedEasing.label})")
                                }
                                "cycle_easing" -> { showKfGraphsDialog = true }
                                "clear_kf" -> { keyframeTrack.clear(); keyframeCount = 0; toast("Keyframes cleared") }
                                "save_draft" -> {
                                    runCatching {
                                        currentProjectId = NexoraV9ProjectStore.saveAndSyncProject(
                                            context, currentProjectId, currentProjectName, buildCurrentDraftData(), durationMs
                                        )
                                    }.onSuccess { toast("Project saved!") }.onFailure { e -> toast("Save error: ${e.message}") }
                                }
                                "load_draft" -> {
                                    val loaded = NexoraV9ProjectStore.loadDraft(context)
                                    if (loaded == null) toast("No saved draft found")
                                    else { applyLoadedDraft(loaded); toast("Draft restored (v${loaded.schemaVersion})!") }
                                }
                                "freeze" -> {
                                    selectedVideoUri?.let {
                                        NexoraV9StillFrameExporter.saveFrameToDownloads(context, it, playheadMs)
                                            .onSuccess { f -> toast("Saved: ${f.name}") }
                                            .onFailure { e -> toast("Freeze error: ${e.message}") }
                                    }
                                }
                                "move_left" -> {
                                    val tid = selectedClipId ?: timelineClips.firstOrNull()?.id
                                    if (tid != null && run { pushHistory("Move Left"); timelineEngine.moveClipOrder(tid, -1) }) {
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        syncClipsToPlayer(timelineClips, playheadMs)
                                        toast("Moved clip left")
                                    } else toast("Cannot move further left")
                                }
                                "move_right" -> {
                                    val tid = selectedClipId ?: timelineClips.firstOrNull()?.id
                                    if (tid != null && run { pushHistory("Move Right"); timelineEngine.moveClipOrder(tid, 1) }) {
                                        timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                        syncClipsToPlayer(timelineClips, playheadMs)
                                        toast("Moved clip right")
                                    } else toast("Cannot move further right")
                                }
                                "toggle_marker" -> {
                                    if (timelineEngine.removeMarkerNear(playheadMs, 200L)) {
                                        toast("Marker removed")
                                    } else {
                                        timelineEngine.addMarker(playheadMs)
                                        toast("Marker added at ${fmtTime(playheadMs)} (${timelineEngine.getMarkers().size})")
                                    }
                                }
                                "next_marker" -> {
                                    val allPts = (timelineEngine.getMarkers() + audioEngine.getBeatMarkers()).distinct().sorted()
                                    if (allPts.isEmpty()) {
                                        toast("No markers yet — tap 🚩 Mark")
                                    } else {
                                        val nextPt = allPts.firstOrNull { it > playheadMs + 120L } ?: allPts.first()
                                        exoPlayer.seekTo(0, nextPt)
                                        playheadMs = nextPt
                                        toast("Jumped to ${fmtTime(nextPt)}")
                                    }
                                }
                                "open_transition" -> { showTransitionSheet = true }
                            }
                        },
                        onRatioSelect = { canvasRatio = it },
                        onAnimModeSelect = { activeAnimMode = it },
                        onAnimSelect = { label, id ->
                            activeAnimationId = id
                            val seekPos = if (activeAnimMode == "Out") (durationMs - activeAnimDurationMs).coerceAtLeast(0L) else 0L
                            exoPlayer.seekTo(0, seekPos)
                            playheadMs = seekPos
                            toast("Anim ($activeAnimMode): $label")
                        },
                        onAnimDurationChange = { activeAnimDurationMs = it },
                        onTransitionSelect = { name, id ->
                            activeTransitionId = id
                            exoPlayer.seekTo(0, 0L)
                            playheadMs = 0L
                            toast("Previewing: $name")
                        }
                    )
                    StudioTab.AUDIO -> NexoraAudioTabPanel(
                        showBeatsPanel = showBeatsPanel,
                        beatCount = beatCount,
                        waveformPeaks = waveformPeaks,
                        playheadMs = playheadMs,
                        durationMs = durationMs,
                        autoBeatsEnabled = autoBeatsEnabled,
                        beatIntensity = beatIntensity,
                        audioMuted = audioMuted,
                        hasAttachedAudio = attachedAudioUri != null,
                        isRecordingVo = isRecordingVo,
                        volume = volume,
                        audioFadeMs = audioFadeMs,
                        audioSliderMode = audioSliderMode,
                        showVoiceFxPanel = showVoiceFxPanel,
                        sfxCount = sfxClips.size,
                        eqActive = audioEq.isActive(),
                        onOpenSfx = { proAudioInitialTab = "SFX"; showProAudioDialog = true },
                        onOpenEq = { proAudioInitialTab = "EQ"; showProAudioDialog = true },
                        onCloseBeats = { showBeatsPanel = false },
                        onToggleBeatsPanel = { showBeatsPanel = !showBeatsPanel },
                        onAddBeat = {
                            audioEngine.addBeat(playheadMs)
                            beatCount = audioEngine.getBeatMarkers().size
                            toast("Beat added at ${fmtTime(playheadMs)} ($beatCount total)")
                        },
                        onToggleAutoBeats = {
                            autoBeatsEnabled = !autoBeatsEnabled
                            if (autoBeatsEnabled) {
                                val bpm = 80f + beatIntensity * 100f
                                audioEngine.autoGenerateBeats(durationMs, bpm)
                                beatCount = audioEngine.getBeatMarkers().size
                                toast("Auto beats: ${bpm.toInt()} BPM ($beatCount)")
                            } else {
                                toast("Auto-generate paused")
                            }
                        },
                        onClearBeats = {
                            audioEngine.clearBeats()
                            beatCount = 0
                            autoBeatsEnabled = false
                            toast("Beats cleared")
                        },
                        onBeatIntensity = { v ->
                            beatIntensity = v
                            if (autoBeatsEnabled) {
                                val bpm = 80f + v * 100f
                                audioEngine.autoGenerateBeats(durationMs, bpm)
                                beatCount = audioEngine.getBeatMarkers().size
                            }
                        },
                        onToggleMute = {
                            audioMuted = !audioMuted
                            bgAudioPlayer.volume = if (audioMuted) 0f else volume.coerceIn(0f, 1f)
                            toast(if (audioMuted) "Music muted" else "Music unmuted")
                        },
                        onDeleteAudio = {
                            bgAudioPlayer.stop()
                            bgAudioPlayer.clearMediaItems()
                            attachedAudioUri = null
                            attachedAudioName = ""
                            toast("Audio track removed")
                        },
                        onToggleVoiceover = {
                            if (isRecordingVo) {
                                val f = realMediaTools.stopVoiceoverRecording()
                                isRecordingVo = false
                                if (f != null && f.exists() && f.length() > 256L) {
                                    pushHistory("Voiceover")
                                    val voUri = Uri.fromFile(f)
                                    attachedAudioUri = voUri
                                    attachedAudioName = "Voiceover"
                                    audioMuted = false
                                    bgAudioPlayer.setMediaItem(MediaItem.fromUri(voUri))
                                    bgAudioPlayer.prepare()
                                    bgAudioPlayer.seekTo(playheadMs.coerceAtLeast(0L))
                                    bgAudioPlayer.volume = volume.coerceIn(0f, 1f)
                                    bgAudioPlayer.setPlaybackSpeed(speed.coerceIn(0.25f, 3.0f))
                                    if (isPlaying) bgAudioPlayer.play()
                                    toast("Voiceover added to timeline!")
                                } else {
                                    toast("Recording too short — try again")
                                }
                            } else {
                                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (ok) realMediaTools.startVoiceoverRecording().onSuccess { isRecordingVo = true }
                                else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        onExtractAudio = {
                            val src = selectedVideoUri
                            if (src == null) {
                                toast("Import a video first")
                            } else {
                                pushHistory("Extract audio")
                                attachedAudioUri = src
                                attachedAudioName = "Extracted Audio"
                                mainClipMuted = true
                                audioMuted = false
                                exoPlayer.volume = 0f
                                bgAudioPlayer.setMediaItem(MediaItem.fromUri(src))
                                bgAudioPlayer.prepare()
                                bgAudioPlayer.volume = volume.coerceIn(0f, 1f)
                                bgAudioPlayer.setPlaybackSpeed(speed.coerceIn(0.25f, 3.0f))
                                bgAudioPlayer.seekTo(playheadMs)
                                if (isPlaying) bgAudioPlayer.play()
                                toast("Audio extracted to separate track")
                            }
                        },
                        onAddMusic = { audioPicker.launch(arrayOf("audio/*", "application/ogg")) },
                        onAuto120Bpm = {
                            audioEngine.autoGenerateBeats(durationMs, 120f)
                            beatCount = audioEngine.getBeatMarkers().size
                            toast("Auto beats: $beatCount")
                        },
                        onSliderMode = { audioSliderMode = it },
                        onOpenVoiceFx = { showVoiceFxPanel = true },
                        onVolume = {
                            volume = it
                            mainClipMuted = (it <= 0.01f)
                            audioMuted = (it <= 0.01f)
                            exoPlayer.volume = it
                            bgAudioPlayer.volume = it
                        },
                        onAudioFadeSec = { audioFadeMs = (it * 1000f).toLong() }
                    )
                    StudioTab.TEXT -> NexoraTextTabPanel(
                        customText = customText,
                        karaokeOn = karaokeOn,
                        karaokePresetId = karaokePresetId,
                        srtCount = srtCues.size,
                        extraLayerCount = extraTextLayers.size,
                        onOpenProStyle = { showProTextDialog = true },
                        onImportSrt = { srtPicker.launch(arrayOf("*/*")) },
                        onClearSrt = { srtCues = emptyList(); toast("Subtitles cleared") },
                        onTextChange = { customText = it },
                        onWhisper = {
                            val res = whisperEngine.transcribeOffline(durationMs, "hi")
                            res.onSuccess { segs ->
                                if (segs.isNotEmpty()) customText = segs.first().text
                            }.onFailure { e ->
                                toast(e.message ?: "Whisper model/native lib missing", long = true)
                            }
                        },
                        onToggleKaraoke = { karaokeOn = !karaokeOn },
                        onExportSrt = {
                            if (customText.isBlank()) {
                                toast("Enter caption text first")
                            } else {
                                val segs = listOf(CaptionSegment(0L, durationMs.coerceAtLeast(1000L), customText))
                                val f = whisperEngine.saveSubtitleToDownloads(segs, "srt")
                                toast(if (f != null) "Saved: Download/${f.name}" else "SRT save failed")
                            }
                        },
                        onSelectPreset = { id ->
                            karaokePresetId = id
                            karaokeOn = true
                        }
                    )
                    StudioTab.OVERLAY -> NexoraOverlayTabPanel(
                        hasOverlayVideo = overlayVideoUri != null,
                        hasAnyOverlay = overlayBitmap != null || overlayVideoUri != null,
                        overlayMuted = overlayMuted,
                        overlaySpliceName = overlaySpliceName,
                        overlayOpacity = overlayOpacity,
                        overlayScale = overlayScale,
                        onAddVideo = { videoOverlayPicker.launch(arrayOf("video/*")) },
                        onAddPhoto = { overlayPicker.launch(arrayOf("image/*")) },
                        onToggleMute = {
                            overlayMuted = !overlayMuted
                            pipPlayer.volume = if (overlayMuted) 0f else volume.coerceIn(0f, 1f)
                            toast(if (overlayMuted) "PIP muted" else "PIP unmuted")
                        },
                        onRemove = {
                            overlayBitmap = null
                            overlayRawBitmap = null
                            pipPlayer.stop()
                            pipPlayer.clearMediaItems()
                            overlayVideoUri = null
                            overlaySelected = false
                            toast("Overlay removed")
                        },
                        onSpliceSelect = { name, op ->
                            overlaySpliceName = name
                            overlayOpacity = op
                        },
                        onOpacity = { overlayOpacity = it },
                        onScale = { overlayScale = it }
                    )
                    StudioTab.EFFECTS -> NexoraEffectsSection(
                        proFxActive = showFx50Dialog || showProFxDialog || proFx.isActive,
                        shakeEnabled = shakeEnabled,
                        rgbSplit = rgbSplit,
                        vhsAmount = vhsAmount,
                        vignette = vignette,
                        activeEffectTrackType = activeEffectTrackType,
                        shakeIntensity = shakeIntensity,
                        shakeStartMs = shakeStartMs,
                        shakeEndMs = shakeEndMs,
                        durationMs = durationMs,
                        onOpenProFx = { showFx50Dialog = true },
                        onPushHistory = { pushHistory(it) },
                        onShakeChange = { shakeEnabled = it },
                        onRgbChange = { rgbSplit = it },
                        onVhsChange = { vhsAmount = it },
                        onVignetteChange = { vignette = it },
                        onSelectTrack = { activeEffectTrackType = it },
                        onShakeEndChange = { shakeEndMs = it },
                        onShakeIntensity = { shakeIntensity = it },
                        onToast = { toast(it) }
                    )
                    StudioTab.STICKERS -> NexoraStickersSection(
                        activeSticker = activeSticker,
                        pinnedStickers = pinnedStickers,
                        stickerOffsetX = stickerOffsetX,
                        stickerOffsetY = stickerOffsetY,
                        stickerScale = stickerScale,
                        stickerRotationDeg = stickerRotationDeg,
                        stickerStartMs = stickerStartMs,
                        stickerEndMs = stickerEndMs,
                        playheadMs = playheadMs,
                        durationMs = durationMs,
                        onSetActive = { activeSticker = it },
                        onSetPos = { x, y -> stickerOffsetX = x; stickerOffsetY = y },
                        onSetScale = { stickerScale = it },
                        onSetRot = { stickerRotationDeg = it },
                        onSetRange = { a, b -> stickerStartMs = a; stickerEndMs = b },
                        onToast = { toast(it) }
                    )
                    StudioTab.RATIO -> NexoraRatioTabRow(canvasRatio) { r ->
                        pushHistory("Ratio $r"); canvasRatio = r; toast("Aspect ratio: $r")
                    }
                    StudioTab.BACKGROUND -> NexoraBackgroundSection(
                        blurBgLevel = blurBgLevel,
                        canvasBgName = canvasBgName,
                        onBlurLevel = { blurBgLevel = it; toast("Blur BG: ${it.label}") },
                        onBgName = { canvasBgName = it; toast("Background: $it") }
                    )
                    StudioTab.CAPTIONS -> NexoraCaptionsTabPanel(
                        karaokeOn = karaokeOn,
                        karaokePresetId = karaokePresetId,
                        srtCount = srtCues.size,
                        onImportSrt = { srtPicker.launch(arrayOf("*/*")) },
                        onClearSrt = { srtCues = emptyList(); toast("Subtitles cleared") },
                        onWhisper = {
                            val res = whisperEngine.transcribeOffline(durationMs, "hi")
                            res.onSuccess { segs ->
                                if (segs.isNotEmpty()) customText = segs.first().text
                            }.onFailure { e ->
                                toast(e.message ?: "Whisper model/native lib missing", long = true)
                            }
                        },
                        onToggleKaraoke = { karaokeOn = !karaokeOn },
                        onExportSrt = {
                            if (customText.isBlank()) {
                                toast("Enter caption text first")
                            } else {
                                val segs = listOf(CaptionSegment(0L, durationMs.coerceAtLeast(1000L), customText))
                                val f = whisperEngine.saveSubtitleToDownloads(segs, "srt")
                                toast(if (f != null) "Saved: Download/${f.name}" else "SRT save failed")
                            }
                        },
                        onSelectPreset = { id ->
                            karaokePresetId = id
                            karaokeOn = true
                        }
                    )
                    StudioTab.FILTERS -> NexoraFiltersTabPanel(
                        previewThumb = previewThumbBitmap,
                        onImportLut = { lutPicker.launch(arrayOf("*/*")) },
                        onReset = {
                            undoStack.push(currentSnap())
                            brightness = 0f; contrast = 1f; saturation = 1f
                            warmth = 0f; rgbSplit = 0f; vhsAmount = 0f; vignette = 0f
                        },
                        onApply = { fp ->
                            undoStack.push(currentSnap())
                            brightness = fp.brightness; contrast = fp.contrast
                            saturation = fp.saturation; warmth = fp.warmth
                            rgbSplit = fp.rgbSplit; vhsAmount = fp.vhsAmount; vignette = fp.vignette
                            toast("Filter: ${fp.name}")
                        }
                    )
                    StudioTab.ADJUST -> NexoraAdjustSection(
                        previewThumb = previewThumbBitmap,
                        brightness = brightness, contrast = contrast, saturation = saturation,
                        exposure = exposure, warmth = warmth, tint = tint,
                        highlights = highlights, shadows = shadows, sharpness = sharpness,
                        vignette = vignette, chromaKey = chromaKey, maskType = maskType,
                        maskGrade = maskGrade, proFx = proFx, showProFxDialog = showProFxDialog,
                        onMaskGradeChange = { maskGrade = it },
                        onOpenMaskTune = { showMaskTuneDialog = true },
                        onBrightness = { brightness = it }, onContrast = { contrast = it },
                        onSaturation = { saturation = it }, onExposure = { exposure = it },
                        onWarmth = { warmth = it }, onTint = { tint = it },
                        onHighlights = { highlights = it }, onShadows = { shadows = it },
                        onSharpness = { sharpness = it }, onVignette = { vignette = it },
                        onChromaKey = { chromaKey = it }, onMaskType = { maskType = it },
                        onProFxChange = { proFx = it },
                        onImportLut = { lutPicker.launch(arrayOf("*/*")) },
                        onOpenProFx = { showProFxDialog = true },
                        onApplyPreset = { p ->
                            pushHistory("Adjust: ${p.label}")
                            brightness = p.brightness; contrast = p.contrast; saturation = p.saturation
                            exposure = p.exposure; warmth = p.warmth; tint = p.tint
                            highlights = p.highlights; shadows = p.shadows
                            sharpness = p.sharpness; vignette = p.vignette
                            maskGrade = maskGrade.copy(whites = p.whites, blacks = p.blacks, fade = p.fade)
                            proFx = proFx.copy(filmGrain = p.filmGrain, dreamyGlow = p.dreamyGlow)
                            toast("Applied ${p.label}")
                        },
                        onResetAll = {
                            undoStack.push(currentSnap())
                            brightness = 0f; contrast = 1f; saturation = 1f
                            highlights = 0f; shadows = 0f; sharpness = 0f
                            warmth = 0f; tint = 0f; exposure = 0f
                            rgbSplit = 0f; vhsAmount = 0f; vignette = 0f
                            chromaKey = 0f; maskType = 0
                            maskGrade = ProMaskGradeState()
                            proFx = proFx.copy(filmGrain = 0f, dreamyGlow = 0f)
                            toast("Adjustments reset")
                        }
                    )
                    else -> {}
                }
            }
        }

        NexoraRecVoBadge(isRecording = isRecordingVo)
        NexoraStatusPill(message = statusPillMsg, accentCyan = accentCyan)
        if (hasVideo && activeEffectTrackType.isNotBlank()) {
            NexoraEffectPillBar(
                effectName = activeEffectTrackType,
                selected = activeTab == StudioTab.EFFECTS,
                onClick = {
                    showSpeedSheet = false
                    activeTab = StudioTab.EFFECTS
                },
                onRemove = {
                    activeEffectTrackType = ""
                    if (activeTab == StudioTab.EFFECTS) activeTab = StudioTab.NONE
                    toast("Effect removed")
                }
            )
        }
                if (showSpeedSheet) {
            NexoraSpeedCurveSheetHost(
                speed = speed, durationMs = durationMs,
                accentCyan = accentCyan, surfaceDark = surfaceDark,
                exoPlayer = exoPlayer, bgAudioPlayer = bgAudioPlayer, pipPlayer = pipPlayer,
                onSpeedSet = { speed = it }, onToast = { toast(it) },
                onDismiss = { showSpeedSheet = false }
            )
        }

        // 6. CONTEXTUAL BOTTOM TOOLBAR
        val toolbarContext = when {
            activeTab == StudioTab.OVERLAY && (overlayVideoUri != null || overlayRawBitmap != null) -> NexoraToolbarContext.OVERLAY
            activeTab == StudioTab.AUDIO -> NexoraToolbarContext.AUDIO
            activeTab == StudioTab.EFFECTS -> NexoraToolbarContext.EFFECT
            selectedClipId != null -> NexoraToolbarContext.CLIP
            else -> NexoraToolbarContext.ROOT
        }
        NexoraContextualToolbar(
            context = toolbarContext,
            activeItemId = activeTab.name.lowercase(),
            bgDark = bgDark,
            accentCyan = accentCyan,
            onBack = {
                selectedClipId = null
                activeTab = StudioTab.NONE
            },
            onAction = { actionId ->
                when (actionId) {
                    "speed" -> {
                        showSpeedSheet = !showSpeedSheet
                        if (showSpeedSheet) activeTab = StudioTab.NONE
                    }
                    "split" -> {
                        if (timelineEngine.splitAt(playheadMs, V9TrackType.VIDEO)) {
                            pushHistory("Split")
                            timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                            durationMs = timelineClips.sumOf { (it.endMs - it.startMs).coerceAtLeast(100L) }
                            toast("Clip split")
                        } else {
                            toast("Move playhead inside a clip to split")
                        }
                    }
                    "duplicate" -> {
                        val tid = selectedClipId ?: timelineClips.firstOrNull()?.id
                        if (tid != null) {
                            val dup = timelineEngine.duplicate(tid)
                            if (dup != null) {
                                pushHistory("Duplicate")
                                timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                durationMs = timelineClips.sumOf { (it.endMs - it.startMs).coerceAtLeast(100L) }
                                selectedClipId = dup.id
                                toast("Clip duplicated")
                            }
                        } else {
                            toast("Select a clip first")
                        }
                    }
                    "delete" -> {
                        if (toolbarContext == NexoraToolbarContext.OVERLAY) {
                            overlayVideoUri = null
                            overlayRawBitmap = null
                            activeTab = StudioTab.NONE
                            toast("Overlay deleted")
                        } else {
                            val tid = selectedClipId ?: timelineClips.firstOrNull()?.id
                            if (timelineClips.size <= 1) {
                                pushHistory("Delete")
                                timelineClips = emptyList()
                                selectedClipId = null
                                exoPlayer.stop()
                                exoPlayer.clearMediaItems()
                                selectedVideoUri = null
                                hasVideo = false
                                isPlaying = false
                                durationMs = 0L
                                playheadMs = 0L
                                toast("Clip removed")
                            } else if (tid != null && run { pushHistory("Delete"); timelineEngine.delete(tid) }) {
                                timelineClips = timelineEngine.getClips(V9TrackType.VIDEO)
                                selectedClipId = timelineClips.firstOrNull()?.id
                                durationMs = timelineClips.sumOf { (it.endMs - it.startMs).coerceAtLeast(100L) }
                                syncClipsToPlayer(timelineClips, playheadMs.coerceAtMost(durationMs))
                                toast("Clip deleted (${timelineClips.size} left)")
                            }
                        }
                    }
                    "audio_delete" -> {
                        attachedAudioUri = null
                        activeTab = StudioTab.NONE
                        toast("Audio removed")
                    }
                    "fx_delete" -> {
                        activeEffectTrackType = ""
                        showSpeedSheet = false
                        activeTab = StudioTab.NONE
                        toast("Effect removed")
                    }
                    "audio_volume" -> {
                        mainClipMuted = !mainClipMuted
                        if (!mainClipMuted && volume <= 0.01f) volume = 1f
                        exoPlayer.volume = if (mainClipMuted) 0f else volume.coerceIn(0f, 1f)
                        activeTab = StudioTab.AUDIO
                        toast(if (mainClipMuted) "Main audio muted" else "Volume: ${(volume * 100).toInt()}%")
                    }
                    "audio_fade" -> {
                        audioFadeMs = when (audioFadeMs) {
                            0L -> 500L
                            500L -> 1000L
                            else -> 0L
                        }
                        activeTab = StudioTab.AUDIO
                        toast("Fade: ${audioFadeMs / 1000f}s")
                    }
                    "audio_extract" -> {
                        val src = selectedVideoUri
                        if (src == null) {
                            toast("Import a video first")
                        } else {
                            pushHistory("Extract audio")
                            attachedAudioUri = src
                            attachedAudioName = "Extracted Audio"
                            mainClipMuted = true
                            audioMuted = false
                            exoPlayer.volume = 0f
                            bgAudioPlayer.setMediaItem(MediaItem.fromUri(src))
                            bgAudioPlayer.prepare()
                            bgAudioPlayer.volume = volume.coerceIn(0f, 1f)
                            bgAudioPlayer.setPlaybackSpeed(speed.coerceIn(0.25f, 3.0f))
                            bgAudioPlayer.seekTo(playheadMs)
                            if (isPlaying) bgAudioPlayer.play()
                            activeTab = StudioTab.AUDIO
                            toast("Audio extracted to separate track")
                        }
                    }
                    "audio_sounds" -> {
                        activeTab = StudioTab.AUDIO
                        audioPicker.launch(arrayOf("audio/*"))
                    }
                    "audio_fx" -> {
                        activeTab = StudioTab.AUDIO
                        showVoiceFxPanel = !showVoiceFxPanel
                    }
                    "audio_beats" -> {
                        activeTab = StudioTab.AUDIO
                        showBeatsPanel = !showBeatsPanel
                        toast(if (showBeatsPanel) "Beats panel opened" else "Beats panel closed")
                    }
                    else -> {
                        val mapped = mapCtxActionToTab(actionId)
                        if (mapped != null) {
                            activeTab = if (activeTab == mapped && toolbarContext == NexoraToolbarContext.ROOT) {
                                StudioTab.NONE
                            } else {
                                mapped
                            }
                        } else {
                            toast("Tool: $actionId")
                        }
                    }
                }
            }
        )
    }

        androidx.compose.material3.ProvideTextStyle(androidx.compose.ui.text.TextStyle.Default) {
    NexoraFxAndKfDialogs(
        showKfGraphs = showKfGraphsDialog,
        selectedEasing = selectedEasing,
        onSelectEasing = { e ->
            selectedEasing = e
            val existing = keyframeTrack.getAll().firstOrNull { kotlin.math.abs(it.timeMs - playheadMs) <= 120L }
            if (existing != null) keyframeTrack.addOrUpdate(existing.copy(easing = selectedEasing))
            toast("Curve: ${e.label}")
        },
        onDismissKfGraphs = { showKfGraphsDialog = false },
        showFx50 = showFx50Dialog,
        activeFx50Id = activeFx50Id,
        previewThumb = previewThumbBitmap,
        onApplyFx50 = { fx ->
            pushHistory("FX: ${fx.label}")
            activeFx50Id = fx.id
            proFx = proFx.copy(
                filmGrain = fx.filmGrain, dreamyGlow = fx.dreamyGlow, cinemaBars = fx.cinemaBars,
                beatFlash = fx.beatFlash, proGradeId = fx.proGradeId, filmScratches = fx.filmScratches,
                invertXray = fx.invertXray, pixelate = fx.pixelate, comicMode = fx.comicMode,
                kaleidoscope = fx.kaleidoscope
            )
            rgbSplit = fx.rgbSplit; vhsAmount = fx.vhsAmount; vignette = fx.vignette
            saturation = fx.saturation; contrast = fx.contrast; warmth = fx.warmth
            tint = fx.tint; brightness = fx.brightness; exposure = fx.exposure; sharpness = fx.sharpness
            toast("FX: ${fx.label}")
        },
        onOpenClassicProFx = { showFx50Dialog = false; showProFxDialog = true },
        onDismissFx50 = { showFx50Dialog = false }
    )
    NexoraExtraDialogs(
        showProFx = showProFxDialog,
        proFx = proFx,
        onProFxChange = { proFx = it },
        onDismissProFx = { showProFxDialog = false },
        showVoiceFx = showVoiceFxPanel,
        voiceFxId = voiceFxId,
        voicePitch = voicePitch,
        onVoicePreset = { id, newSp, newPitch, label ->
            voiceFxId = id; voicePitch = newPitch
            if (newSp != null) speed = newSp
            toast("Voice FX: $label")
        },
        onVoicePitch = { p -> voiceFxId = "custom"; voicePitch = p },
        onDismissVoiceFx = { showVoiceFxPanel = false },
        showExportDialog = showExportDialog,
        exportHeight = exportHeight,
        exportCfg = exportCfg,
        durationMs = durationMs,
        onExportHeightChange = { exportHeight = it },
        onExportCfgChange = { exportCfg = it },
        onDismissExportDialog = { showExportDialog = false },
        showMaskTuneDialog = showMaskTuneDialog,
        maskType = maskType,
        maskGrade = maskGrade,
        onMaskGradeChange = { maskGrade = it },
        onDismissMaskTune = { showMaskTuneDialog = false },
        showProTextDialog = showProTextDialog,
        proTextStyle = proTextStyle,
        extraTextLayers = extraTextLayers,
        playheadMs = playheadMs,
        onProTextStyleChange = { proTextStyle = it },
        onAddTextLayer = { txt, stMs, enMs ->
            val newLyr = NexoraTextLayer(
                id = "txt_${System.currentTimeMillis()}",
                text = if (customText.isNotBlank()) customText else txt,
                startMs = stMs,
                endMs = enMs,
                offsetX = 0f,
                offsetY = -90f,
                style = proTextStyle
            )
            extraTextLayers = extraTextLayers + newLyr
            toast("Added layer: ${newLyr.text}")
        },
        onDeleteTextLayer = { id ->
            extraTextLayers = extraTextLayers.filterNot { it.id == id }
            toast("Layer deleted")
        },
        onDismissProText = { showProTextDialog = false },
        showProAudioDialog = showProAudioDialog,
        proAudioInitialTab = proAudioInitialTab,
        audioEq = audioEq,
        sfxClips = sfxClips,
        onAudioEqChange = { audioEq = it },
        onAddSfxClip = { item ->
            val newClip = NexoraSfxClip(
                id = "sfx_${System.currentTimeMillis()}",
                sfxId = item.id,
                label = "${item.icon} ${item.label}",
                startMs = playheadMs,
                durationMs = item.durationMs
            )
            sfxClips = sfxClips + newClip
            NexoraSfxSynthesizer.previewSfx(context, item.id)
            toast("Added ${item.label} at ${fmtTime(playheadMs)}")
        },
        onDeleteSfxClip = { id ->
            sfxClips = sfxClips.filterNot { it.id == id }
            toast("SFX removed")
        },
        onClearAllSfx = {
            sfxClips = emptyList()
            toast("All SFX cleared")
        },
        onDismissProAudio = { showProAudioDialog = false }
    )

    if (showTransitionSheet) {
        NexoraTransitionSheetDialog(
            activeTransitionName = activeTransitionName,
            activeTransitionDurationMs = activeTransitionDurationMs,
            onSelect = { name, id ->
                pushHistory("Transition $name")
                activeTransitionName = name
                activeTransitionId = id
                toast("Transition: $name")
            },
            onDurationChange = { activeTransitionDurationMs = it },
            onApplyAll = {
                pushHistory("Apply transition to all")
                toast("Applied $activeTransitionName (${String.format("%.1f", activeTransitionDurationMs / 1000f)}s) to all cuts")
                showTransitionSheet = false
            },
            onDismiss = { showTransitionSheet = false }
        )
    }
    }
}

@Composable
private fun IconChip(icon: String, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF232632))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(icon, color = Color.White, fontSize = 16.sp)
        Spacer(Modifier.height(2.dp))
        Text(label, color = Color(0xFFE2E8F0), fontSize = 10.sp)
    }
}

@Composable
private fun PillChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Color(0xFF00E5FF) else Color(0xFF232632))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            color = if (selected) Color.Black else Color.White,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun CompactSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, color = Color(0xFFCBD5E1), fontSize = 11.sp, modifier = Modifier.width(74.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = Color(0xFF00E5FF), activeTrackColor = Color(0xFF00E5FF)),
            modifier = Modifier.weight(1f).height(26.dp)
        )
    }
}

private fun fmtTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format("%02d:%02d", m, s)
}


@Composable
private fun NexoraBottomToolbar(
    activeTab: StudioTab,
    bgDark: Color,
    accentCyan: Color,
    onSelect: (StudioTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .background(bgDark)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(
            StudioTab.EDIT, StudioTab.AUDIO, StudioTab.TEXT, StudioTab.EFFECTS,
            StudioTab.STICKERS, StudioTab.OVERLAY, StudioTab.CAPTIONS,
            StudioTab.FILTERS, StudioTab.ADJUST, StudioTab.RATIO, StudioTab.BACKGROUND
        ).forEach { tab ->
            val selected = activeTab == tab
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(tab) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(tab.icon, color = if (selected) accentCyan else Color.White, fontSize = 17.sp)
                Text(tab.label, color = if (selected) accentCyan else Color(0xFF94A3B8), fontSize = 10.sp)
            }
        }
    }
}

@Composable
private fun NexoraTransitionSheetDialog(
    activeTransitionName: String,
    activeTransitionDurationMs: Long,
    onSelect: (String, String) -> Unit,
    onDurationChange: (Long) -> Unit,
    onApplyAll: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141824),
        titleContentColor = Color.White,
        title = { Text("Transitions", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("None", "Fade Black", "Mix", "Slide", "Zoom", "Glitch").forEach { name ->
                        PillChip(name, activeTransitionName == name) {
                            val id = when (name) {
                                "Fade Black" -> "fade"
                                "Mix" -> "dissolve"
                                "Slide" -> "slide_left"
                                "Zoom" -> "zoom_in"
                                "Glitch" -> "glitch"
                                else -> "none"
                            }
                            onSelect(name, id)
                        }
                    }
                }
                CompactSlider(
                    "Duration ${String.format("%.1f", activeTransitionDurationMs / 1000f)}s",
                    (activeTransitionDurationMs / 1000f).coerceIn(0.2f, 2.0f),
                    0.2f..2.0f
                ) { onDurationChange((it * 1000f).toLong()) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF00E5FF))
                        .clickable { onApplyAll() }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Apply to all cuts", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text("Done", color = Color(0xFF00E5FF))
            }
        }
    )
}

@Composable
private fun NexoraWorkspaceBar(
    workspace: com.acf.standalone.v9.engine.V9WorkspaceState,
    surfaceDark: Color,
    accentCyan: Color,
    onUpdate: (com.acf.standalone.v9.engine.V9WorkspaceState) -> Unit,
    onToast: (String) -> Unit
) {
    val isLight = workspace.themeMode == com.acf.standalone.v9.engine.V9ThemeMode.LIGHT
    var showProDrawer by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(surfaceDark)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isLight) "Theme: Light" else "Theme: Dark",
                color = accentCyan,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF22242E))
                    .clickable {
                        val next = if (isLight) com.acf.standalone.v9.engine.V9ThemeMode.DARK else com.acf.standalone.v9.engine.V9ThemeMode.LIGHT
                        onUpdate(workspace.copy(themeMode = next))
                        onToast("Theme: ${next.name}")
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
            Text(
                text = if (workspace.isFullScreenPreview) "Exit Full" else "Full Preview",
                color = Color(0xFFE2E8F0),
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF22242E))
                    .clickable {
                        val next = !workspace.isFullScreenPreview
                        onUpdate(workspace.copy(isFullScreenPreview = next))
                        onToast(if (next) "Full screen preview" else "Normal preview")
                    }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
            Text(
                text = if (workspace.showTooltips) "Tips: ON" else "Tips: OFF",
                color = Color(0xFFE2E8F0),
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF22242E))
                    .clickable { onUpdate(workspace.copy(showTooltips = !workspace.showTooltips)) }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
            Text(
                text = if (showProDrawer) "Pro: ON" else "Pro Tools",
                color = if (showProDrawer) Color.Black else accentCyan,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(if (showProDrawer) accentCyan else Color(0xFF22242E))
                    .clickable { showProDrawer = !showProDrawer }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            com.acf.standalone.v9.engine.V9WorkspacePreset.values().forEach { preset ->
                Text(
                    text = preset.label,
                    color = if (workspace.preset == preset) Color.Black else Color(0xFFE2E8F0),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (workspace.preset == preset) accentCyan else Color(0xFF232632))
                        .clickable {
                            onUpdate(workspace.applyPreset(preset))
                            onToast("Workspace: ${preset.label}")
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        if (workspace.showTooltips) {
            Text(
                text = "Shortcuts: Space Play | Ctrl+B Split | Ctrl+Z/Y Undo/Redo | Ctrl+D Dup | F Full | Ctrl+K Search",
                color = Color(0xFF94A3B8),
                fontSize = 9.sp
            )
        }
        if (showProDrawer) {
            NexoraProModulesDrawer(
                durationMs = 15000L,
                accentCyan = accentCyan,
                surfaceColor = surfaceDark,
                onToast = onToast,
                onClose = { showProDrawer = false }
            )
        }
    }
}


@Composable
private fun NexoraTransportBar(
    playheadMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    hasVideo: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    mainClipMuted: Boolean,
    accentCyan: Color,
    onStepFrame: (Long) -> Unit = {},
    onPlayPause: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleMute: () -> Unit,
    onSaveCover: () -> Unit,
    onImport: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "${fmtTime(playheadMs)} / ${fmtTime(durationMs)}",
            color = Color(0xFF94A3B8),
            fontSize = 11.sp
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (hasVideo) {
                Text(
                    text = "◀1f",
                    color = Color(0xFFCBD5E1),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .clickable { onStepFrame(-33L) }
                        .padding(horizontal = 5.dp, vertical = 4.dp)
                )
            }
            Text(
                text = if (isPlaying) "❚❚" else "▶",
                color = Color.White,
                fontSize = 18.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onPlayPause)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            )
            if (hasVideo) {
                Text(
                    text = "1f▶",
                    color = Color(0xFFCBD5E1),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .clickable { onStepFrame(33L) }
                        .padding(horizontal = 5.dp, vertical = 4.dp)
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "↩",
                color = if (canUndo) Color.White else Color(0xFF475569),
                fontSize = 15.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onUndo).padding(4.dp)
            )
            Text(
                text = "↪",
                color = if (canRedo) Color.White else Color(0xFF475569),
                fontSize = 15.sp,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onRedo).padding(4.dp)
            )
            if (hasVideo) {
                Text(
                    text = if (mainClipMuted) "🔇" else "🔊",
                    color = if (mainClipMuted) Color(0xFFEF4444) else Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleMute).padding(4.dp)
                )
                Text(
                    text = "Cover",
                    color = Color(0xFFE2E8F0),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFF232632))
                        .clickable(onClick = onSaveCover)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
            Text(
                text = if (hasVideo) "+ Clip" else "Import",
                color = accentCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onImport)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}


private fun mapCtxActionToTab(actionId: String): StudioTab? = when (actionId) {
    "edit", "crop", "mask", "freeze", "reverse" -> StudioTab.EDIT
    "animation" -> StudioTab.ANIMATION
    "volume", "audio", "audio_extract", "audio_sounds", "audio_fx",
    "audio_volume", "audio_fade", "audio_beats" -> StudioTab.AUDIO
    "text" -> StudioTab.TEXT
    "effects", "fx_adjust", "fx_replace", "fx_duplicate" -> StudioTab.EFFECTS
    "overlay", "overlay_add", "splice" -> StudioTab.OVERLAY
    "captions" -> StudioTab.CAPTIONS
    "filters" -> StudioTab.FILTERS
    "adjust" -> StudioTab.ADJUST
    "stickers" -> StudioTab.STICKERS
    "ratio" -> StudioTab.RATIO
    "bg" -> StudioTab.BACKGROUND
    else -> null
}


@Composable
private fun NexoraAnimationPanel(
    activeAnimMode: String,
    activeAnimationId: String,
    activeAnimDurationMs: Long,
    onModeChange: (String) -> Unit,
    onSelectAnim: (String, String) -> Unit,
    onDurationChange: (Long) -> Unit
) {
    val accent = Color(0xFF00E5FF)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("In", "Out", "Combo").forEach { mode ->
                val selected = activeAnimMode == mode
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                        .background(if (selected) accent else Color(0xFF232730))
                        .clickable { onModeChange(mode) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = mode,
                        color = if (selected) Color.Black else Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (listOf("none" to "None") + com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog.animationsByMode(activeAnimMode).map { it.id to it.label }).forEach { (id, label) ->
                val selected = activeAnimationId == id
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                        .background(if (selected) accent else Color(0xFF232730))
                        .clickable { onSelectAnim(id, label) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = label,
                        color = if (selected) Color.Black else Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        }
        if (activeAnimationId != "none") {
            Column {
                Text(
                    text = "Duration ${String.format("%.1fs", activeAnimDurationMs / 1000f)}",
                    color = Color.White,
                    fontSize = 11.sp
                )
                androidx.compose.material3.Slider(
                    value = (activeAnimDurationMs / 1000f).coerceIn(0.2f, 2.0f),
                    onValueChange = { sec -> onDurationChange((sec * 1000f).toLong().coerceIn(200L, 2000L)) },
                    valueRange = 0.2f..2.0f
                )
            }
        }
    }
}


@Composable
private fun NexoraVoiceFxDialog(
    voiceFxId: String,
    voicePitch: Float,
    onSelectPreset: (String, Float?, Float, String) -> Unit,
    onPitchChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val accent = Color(0xFF00E5FF)
    val presets = listOf(
        Triple("normal", "Normal", 1.0f to null),
        Triple("chipmunk", "Chipmunk", 1.45f to null),
        Triple("deep", "Deep", 0.72f to null),
        Triple("baby", "Baby", 1.28f to null),
        Triple("slow_mo", "Slow-Mo", 0.85f to 0.85f),
        Triple("fast_high", "Fast High", 1.18f to 1.20f)
    )
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                .background(Color(0xFF141820))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "NEXORA Voice FX",
                color = Color.White,
                fontSize = 15.sp
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (id, label, cfg) ->
                    val selected = voiceFxId == id
                    Box(
                        modifier = Modifier
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                            .background(if (selected) accent else Color(0xFF232730))
                            .clickable { onSelectPreset(id, cfg.second, cfg.first, label) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            Column {
                Text(
                    text = "Pitch: ${String.format("%.2fx", voicePitch)}",
                    color = Color(0xFFB8C0CC),
                    fontSize = 12.sp
                )
                androidx.compose.material3.Slider(
                    value = voicePitch.coerceIn(0.5f, 2.0f),
                    onValueChange = { onPitchChange(it) },
                    valueRange = 0.5f..2.0f
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                        .background(Color(0xFF232730))
                        .clickable { onSelectPreset("normal", 1.0f, 1.0f, "Normal") }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(text = "Reset", color = Color.White, fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
                        .background(accent)
                        .clickable { onDismiss() }
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Text(text = "Done", color = Color.Black, fontSize = 12.sp)
                }
            }
        }
    }
}


@Composable
private fun NexoraProFxDialog(
    filmGrain: Float,
    dreamyGlow: Float,
    videoFadeSec: Float,
    cinemaBars: Boolean,
    beatFlash: Boolean,
    proGradeId: Int,
    filmScratches: Boolean,
    invertXray: Boolean,
    pixelate: Float,
    comicMode: Boolean,
    kaleidoscope: Boolean,
    onFilmGrain: (Float) -> Unit,
    onDreamyGlow: (Float) -> Unit,
    onVideoFade: (Float) -> Unit,
    onCinemaBars: (Boolean) -> Unit,
    onBeatFlash: (Boolean) -> Unit,
    onProGrade: (Int) -> Unit,
    onFilmScratches: (Boolean) -> Unit,
    onInvertXray: (Boolean) -> Unit,
    onPixelate: (Float) -> Unit,
    onComicMode: (Boolean) -> Unit,
    onKaleidoscope: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val grades = listOf(
        0 to "Normal",
        1 to "Noir",
        2 to "Sepia",
        3 to "Cyber",
        4 to "Golden",
        5 to "Vintage",
        6 to "NightVis"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF161822),
        titleContentColor = Color.White,
        title = {
            Text("Pro FX Studio (12 FX)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Cinema Color Grade", color = Color(0xFF9EA5B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    grades.forEach { (id, label) ->
                        PillChip(
                            label = label,
                            selected = proGradeId == id,
                            onClick = { onProGrade(id) }
                        )
                    }
                }

                Text("Film Grain: ${(filmGrain * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                Slider(value = filmGrain, onValueChange = onFilmGrain, valueRange = 0f..1f)

                Text("Dreamy Glow: ${(dreamyGlow * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                Slider(value = dreamyGlow, onValueChange = onDreamyGlow, valueRange = 0f..1f)

                Text("Video Fade In/Out: ${"%.1f".format(videoFadeSec)}s", color = Color.White, fontSize = 12.sp)
                Slider(value = videoFadeSec, onValueChange = onVideoFade, valueRange = 0f..2f)

                Text("Pixelate / Mosaic: ${(pixelate * 100).toInt()}%", color = Color.White, fontSize = 12.sp)
                Slider(value = pixelate, onValueChange = onPixelate, valueRange = 0f..1f)

                Text("Toggle FX", color = Color(0xFF9EA5B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PillChip("2.35:1 Bars", cinemaBars) { onCinemaBars(!cinemaBars) }
                    PillChip("Beat Flash", beatFlash) { onBeatFlash(!beatFlash) }
                    PillChip("Scratches", filmScratches) { onFilmScratches(!filmScratches) }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PillChip("Invert X-Ray", invertXray) { onInvertXray(!invertXray) }
                    PillChip("Comic Dots", comicMode) { onComicMode(!comicMode) }
                    PillChip("Kaleido", kaleidoscope) { onKaleidoscope(!kaleidoscope) }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onReset) {
                Text("Reset", color = Color(0xFFFF6B81))
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black)
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}


private data class ProFxState(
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
    val kaleidoscope: Boolean = false
) {
    val isActive: Boolean
        get() = filmGrain > 0.02f ||
            dreamyGlow > 0.02f ||
            videoFadeSec > 0.05f ||
            cinemaBars ||
            beatFlash ||
            proGradeId > 0 ||
            filmScratches ||
            invertXray ||
            pixelate > 0.01f ||
            comicMode ||
            kaleidoscope
}

@Composable
private fun NexoraExtraDialogs(
    showProFx: Boolean,
    proFx: ProFxState,
    onProFxChange: (ProFxState) -> Unit,
    onDismissProFx: () -> Unit,
    showVoiceFx: Boolean,
    voiceFxId: String,
    voicePitch: Float,
    onVoicePreset: (String, Float?, Float, String) -> Unit,
    onVoicePitch: (Float) -> Unit,
    onDismissVoiceFx: () -> Unit,
    showExportDialog: Boolean = false,
    exportHeight: Int = 1080,
    exportCfg: ProExportConfig = ProExportConfig(),
    durationMs: Long = 0L,
    onExportHeightChange: (Int) -> Unit = {},
    onExportCfgChange: (ProExportConfig) -> Unit = {},
    onDismissExportDialog: () -> Unit = {},
    showMaskTuneDialog: Boolean = false,
    maskType: Int = 0,
    maskGrade: ProMaskGradeState = ProMaskGradeState(),
    onMaskGradeChange: (ProMaskGradeState) -> Unit = {},
    onDismissMaskTune: () -> Unit = {},
    showProTextDialog: Boolean = false,
    proTextStyle: ProTextStyle = ProTextStyle(),
    extraTextLayers: List<NexoraTextLayer> = emptyList(),
    playheadMs: Long = 0L,
    onProTextStyleChange: (ProTextStyle) -> Unit = {},
    onAddTextLayer: (String, Long, Long) -> Unit = { _, _, _ -> },
    onDeleteTextLayer: (String) -> Unit = {},
    onDismissProText: () -> Unit = {},
    showProAudioDialog: Boolean = false,
    proAudioInitialTab: String = "SFX",
    audioEq: NexoraAudioEqState = NexoraAudioEqState(),
    sfxClips: List<NexoraSfxClip> = emptyList(),
    onAudioEqChange: (NexoraAudioEqState) -> Unit = {},
    onAddSfxClip: (SfxCatalogEntry) -> Unit = {},
    onDeleteSfxClip: (String) -> Unit = {},
    onClearAllSfx: () -> Unit = {},
    onDismissProAudio: () -> Unit = {}
) {
    if (showProAudioDialog) {
        NexoraProAudioDialog(
            initialTab = proAudioInitialTab,
            audioEq = audioEq,
            sfxClips = sfxClips,
            playheadMs = playheadMs,
            onAudioEqChange = onAudioEqChange,
            onAddSfxClip = onAddSfxClip,
            onDeleteSfxClip = onDeleteSfxClip,
            onClearAllSfx = onClearAllSfx,
            onDismiss = onDismissProAudio
        )
    }
    if (showProTextDialog) {
        NexoraProTextStyleDialog(
            style = proTextStyle,
            extraLayers = extraTextLayers,
            playheadMs = playheadMs,
            durationMs = durationMs,
            onStyleChange = onProTextStyleChange,
            onAddLayer = onAddTextLayer,
            onDeleteLayer = onDeleteTextLayer,
            onDismiss = onDismissProText
        )
    }
    if (showMaskTuneDialog) {
        NexoraMaskTuneDialog(
            maskType = maskType,
            maskGrade = maskGrade,
            onMaskGradeChange = onMaskGradeChange,
            onDismiss = onDismissMaskTune
        )
    }
    if (showExportDialog) {
        NexoraExportSettingsDialog(
            exportHeight = exportHeight,
            exportCfg = exportCfg,
            durationMs = durationMs,
            onExportHeightChange = onExportHeightChange,
            onExportCfgChange = onExportCfgChange,
            onDismiss = onDismissExportDialog
        )
    }
    if (showProFx) {
        NexoraProFxDialog(
            filmGrain = proFx.filmGrain,
            dreamyGlow = proFx.dreamyGlow,
            videoFadeSec = proFx.videoFadeSec,
            cinemaBars = proFx.cinemaBars,
            beatFlash = proFx.beatFlash,
            proGradeId = proFx.proGradeId,
            filmScratches = proFx.filmScratches,
            invertXray = proFx.invertXray,
            pixelate = proFx.pixelate,
            comicMode = proFx.comicMode,
            kaleidoscope = proFx.kaleidoscope,
            onFilmGrain = { onProFxChange(proFx.copy(filmGrain = it)) },
            onDreamyGlow = { onProFxChange(proFx.copy(dreamyGlow = it)) },
            onVideoFade = { onProFxChange(proFx.copy(videoFadeSec = it)) },
            onCinemaBars = { onProFxChange(proFx.copy(cinemaBars = it)) },
            onBeatFlash = { onProFxChange(proFx.copy(beatFlash = it)) },
            onProGrade = { onProFxChange(proFx.copy(proGradeId = it)) },
            onFilmScratches = { onProFxChange(proFx.copy(filmScratches = it)) },
            onInvertXray = { onProFxChange(proFx.copy(invertXray = it)) },
            onPixelate = { onProFxChange(proFx.copy(pixelate = it)) },
            onComicMode = { onProFxChange(proFx.copy(comicMode = it)) },
            onKaleidoscope = { onProFxChange(proFx.copy(kaleidoscope = it)) },
            onReset = { onProFxChange(ProFxState()) },
            onDismiss = onDismissProFx
        )
    }
    if (showVoiceFx) {
        NexoraVoiceFxDialog(
            voiceFxId = voiceFxId,
            voicePitch = voicePitch,
            onSelectPreset = onVoicePreset,
            onPitchChange = onVoicePitch,
            onDismiss = onDismissVoiceFx
        )
    }
}


@Composable
private fun NexoraMaskAndFxRow(
    sharpness: Float,
    rgbSplit: Float,
    vhsAmount: Float,
    vignette: Float,
    chromaKey: Float,
    maskType: Int,
    proFxActive: Boolean,
    onSharpness: (Float) -> Unit,
    onRgbSplit: (Float) -> Unit,
    onVhsAmount: (Float) -> Unit,
    onVignette: (Float) -> Unit,
    onChromaKey: (Float) -> Unit,
    onMaskType: (Int) -> Unit,
    onOpenProFx: () -> Unit
) {
    val accent = Color(0xFF00E5FF)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(
            Triple("Sharpness", sharpness, onSharpness),
            Triple("RGB Split", rgbSplit, onRgbSplit),
            Triple("VHS FX", vhsAmount, onVhsAmount),
            Triple("Vignette", vignette, onVignette),
            Triple("Chroma Key", chromaKey, onChromaKey)
        ).forEach { (label, value, setter) ->
            Text(text = "$label ${(value * 100).toInt()}%", color = Color(0xFFB8C0CC), fontSize = 11.sp)
            androidx.compose.material3.Slider(value = value, onValueChange = setter, valueRange = 0f..1f)
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                    .background(if (proFxActive) accent else Color(0xFF232730))
                    .clickable { onOpenProFx() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(text = "Pro FX ✦", color = if (proFxActive) Color.Black else Color.White, fontSize = 12.sp)
            }
            listOf("Off" to 0, "Linear" to 1, "Mirror" to 2, "Circle" to 3, "Rect" to 4, "Heart" to 5).forEach { (name, id) ->
                val sel = maskType == id
                Box(
                    modifier = Modifier
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
                        .background(if (sel) accent else Color(0xFF232730))
                        .clickable { onMaskType(id) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(text = name, color = if (sel) Color.Black else Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}


@Composable
private fun NexoraRatioTabRow(canvasRatio: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("Original", "9:16", "16:9", "1:1", "4:5").forEach { r ->
            PillChip(r, canvasRatio == r) { onSelect(r) }
        }
    }
}

@Composable
private fun NexoraBackgroundTabRow(canvasBgName: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexoraCanvasBgCatalog.solids.forEach { bg ->
                PillChip(bg.name, canvasBgName == bg.name) { onSelect(bg.name) }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexoraCanvasBgCatalog.gradients.forEach { bg ->
                PillChip("✦ ${bg.name}", canvasBgName == bg.name) { onSelect(bg.name) }
            }
        }
    }
}

@Composable
private fun NexoraFiltersTabPanel(
    previewThumb: android.graphics.Bitmap? = null,
    onImportLut: () -> Unit,
    onReset: () -> Unit,
    onApply: (V9FilterPreset) -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconChip("🎨", "Import LUT", onImportLut)
        IconChip("↺", "Reset", onReset)
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NexoraV9Catalog.filterPresets.forEach { fp ->
            val cf = buildNexoraPreviewColorFilter(
                brightness = fp.brightness,
                contrast = fp.contrast,
                saturation = fp.saturation,
                warmth = fp.warmth
            )
            NexoraMiniThumbCard(
                thumb = previewThumb,
                label = fp.name,
                selected = false,
                colorFilter = cf,
                modifier = Modifier.width(62.dp),
                onClick = { onApply(fp) }
            )
        }
    }
}


private fun decodeScaledOverlayBitmap(
    context: android.content.Context,
    uri: Uri,
    maxDim: Int = 1280
): android.graphics.Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    }
    var sample = 1
    val w = bounds.outWidth
    val h = bounds.outHeight
    if (w > 0 && h > 0) {
        while ((w / sample) > maxDim || (h / sample) > maxDim) {
            sample *= 2
        }
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, opts)
    }
}


private fun applyProFxToRenderer(
    r: NexoraGlShaderView.NexoraShaderRenderer,
    fx: ProFxState,
    playheadMs: Long,
    durationMs: Long
) {
    r.filmGrain = fx.filmGrain
    r.dreamyGlow = fx.dreamyGlow
    r.videoFadeSec = fx.videoFadeSec
    r.totalDurSec = (durationMs / 1000f).coerceAtLeast(0f)
    r.playheadSec = (playheadMs / 1000f).coerceAtLeast(0f)
    r.cinemaBars = fx.cinemaBars
    r.beatFlash = fx.beatFlash
    r.proGradeId = fx.proGradeId
    r.filmScratches = fx.filmScratches
    r.invertXray = fx.invertXray
    r.pixelate = fx.pixelate
    r.comicMode = fx.comicMode
    r.kaleidoscope = fx.kaleidoscope
}


@Composable
private fun NexoraCleanAdjustPanel(
    previewThumb: android.graphics.Bitmap? = null,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    exposure: Float,
    warmth: Float,
    tint: Float,
    highlights: Float,
    shadows: Float,
    sharpness: Float,
    vignette: Float,
    chromaKey: Float,
    maskType: Int,
    maskGrade: ProMaskGradeState,
    onMaskGradeChange: (ProMaskGradeState) -> Unit,
    onOpenMaskTune: () -> Unit,
    proFxActive: Boolean,
    onBrightness: (Float) -> Unit,
    onContrast: (Float) -> Unit,
    onSaturation: (Float) -> Unit,
    onExposure: (Float) -> Unit,
    onWarmth: (Float) -> Unit,
    onTint: (Float) -> Unit,
    onHighlights: (Float) -> Unit,
    onShadows: (Float) -> Unit,
    onSharpness: (Float) -> Unit,
    onVignette: (Float) -> Unit,
    onChromaKey: (Float) -> Unit,
    onMaskType: (Int) -> Unit,
    onImportLut: () -> Unit,
    filmGrain: Float,
    dreamyGlow: Float,
    onFilmGrain: (Float) -> Unit,
    onDreamyGlow: (Float) -> Unit,
    onApplySmartPreset: (NexoraSmartAdjustPreset) -> Unit,
    onOpenProFx: () -> Unit,
    onResetAll: () -> Unit
) {
    var selectedParam by remember { mutableStateOf("Brightness") }
    var activePresetId by remember { mutableStateOf("") }
    val currentModified = when (selectedParam) {
        "Brightness" -> kotlin.math.abs(brightness) > 0.005f
        "Contrast" -> kotlin.math.abs(contrast - 1f) > 0.005f
        "Saturation" -> kotlin.math.abs(saturation - 1f) > 0.005f
        "Exposure" -> kotlin.math.abs(exposure) > 0.005f
        "Warmth" -> kotlin.math.abs(warmth) > 0.005f
        "Tint" -> kotlin.math.abs(tint) > 0.005f
        "Highlights" -> kotlin.math.abs(highlights) > 0.005f
        "Shadows" -> kotlin.math.abs(shadows) > 0.005f
        "Sharpness" -> sharpness > 0.005f
        "Vignette" -> vignette > 0.005f
        "Whites" -> kotlin.math.abs(maskGrade.whites) > 0.005f
        "Blacks" -> kotlin.math.abs(maskGrade.blacks) > 0.005f
        "Fade" -> maskGrade.fade > 0.005f
        "Grain" -> filmGrain > 0.005f
        "Brilliance" -> dreamyGlow > 0.005f
        "Chroma" -> chromaKey > 0.005f
        else -> false
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NexoraSmartAdjustPresetsRow(activePresetId = activePresetId, previewThumb = previewThumb) { p ->
            activePresetId = p.id
            onApplySmartPreset(p)
        }
        when (selectedParam) {
            "Brightness" -> CompactSlider("Brightness ${(brightness * 100).toInt()}", brightness, -0.5f..0.5f, onBrightness)
            "Contrast" -> CompactSlider("Contrast ${((contrast - 1f) * 100).toInt()}", contrast, 0.5f..1.8f, onContrast)
            "Saturation" -> CompactSlider("Saturation ${((saturation - 1f) * 100).toInt()}", saturation, 0f..2f, onSaturation)
            "Exposure" -> CompactSlider("Exposure ${(exposure * 100).toInt()}", exposure, -0.5f..0.5f, onExposure)
            "Warmth" -> CompactSlider("Warmth ${(warmth * 100).toInt()}", warmth, -0.5f..0.5f, onWarmth)
            "Tint" -> CompactSlider("Tint ${(tint * 100).toInt()}", tint, -0.5f..0.5f, onTint)
            "Highlights" -> CompactSlider("Highlights ${(highlights * 100).toInt()}", highlights, -0.5f..0.5f, onHighlights)
            "Shadows" -> CompactSlider("Shadows ${(shadows * 100).toInt()}", shadows, -0.5f..0.5f, onShadows)
            "Sharpness" -> CompactSlider("Sharpness ${(sharpness * 100).toInt()}%", sharpness, 0f..1f, onSharpness)
            "Vignette" -> CompactSlider("Vignette ${(vignette * 100).toInt()}%", vignette, 0f..1f, onVignette)
            "Whites" -> CompactSlider("Whites ${(maskGrade.whites * 100).toInt()}", maskGrade.whites, -0.5f..0.5f) { onMaskGradeChange(maskGrade.copy(whites = it)) }
            "Blacks" -> CompactSlider("Blacks ${(maskGrade.blacks * 100).toInt()}", maskGrade.blacks, -0.5f..0.5f) { onMaskGradeChange(maskGrade.copy(blacks = it)) }
            "Fade" -> CompactSlider("Matte Fade ${(maskGrade.fade * 100).toInt()}%", maskGrade.fade, 0f..1f) { onMaskGradeChange(maskGrade.copy(fade = it)) }
            "Grain" -> CompactSlider("Film Grain ${(filmGrain * 100).toInt()}%", filmGrain, 0f..1f, onFilmGrain)
            "Brilliance" -> CompactSlider("Brilliance ${(dreamyGlow * 100).toInt()}%", dreamyGlow, 0f..1f, onDreamyGlow)
            "Chroma" -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val cLabel = listOf("Green", "Blue", "Red", "Dark").getOrElse(maskGrade.chromaColorMode) { "Green" }
                CompactSlider("$cLabel Key ${(chromaKey * 100).toInt()}%", chromaKey, 0f..1f, onChromaKey)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0 to "Green", 1 to "Blue", 2 to "Red", 3 to "Dark").forEach { (cid, clbl) ->
                        PillChip(clbl, maskGrade.chromaColorMode == cid) { onMaskGradeChange(maskGrade.copy(chromaColorMode = cid)) }
                    }
                    PillChip("Feather ${(maskGrade.chromaFeather * 100).toInt()}%", false) {
                        val next = if (maskGrade.chromaFeather >= 0.32f) 0.06f else maskGrade.chromaFeather + 0.08f
                        onMaskGradeChange(maskGrade.copy(chromaFeather = next))
                    }
                    PillChip("Spill ${(maskGrade.chromaSpill * 100).toInt()}%", false) {
                        val next = if (maskGrade.chromaSpill >= 0.9f) 0.2f else maskGrade.chromaSpill + 0.25f
                        onMaskGradeChange(maskGrade.copy(chromaSpill = next))
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf(
                "Brightness", "Contrast", "Saturation", "Exposure",
                "Warmth", "Tint", "Highlights", "Shadows",
                "Whites", "Blacks", "Fade",
                "Brilliance", "Grain",
                "Sharpness", "Vignette", "Chroma"
            ).forEach { pName ->
                PillChip(pName, selectedParam == pName) { selectedParam = pName }
            }
            if (currentModified) {
                NexoraSingleParamResetButton(isModified = true) {
                    activePresetId = ""
                    when (selectedParam) {
                        "Brightness" -> onBrightness(0f)
                        "Contrast" -> onContrast(1f)
                        "Saturation" -> onSaturation(1f)
                        "Exposure" -> onExposure(0f)
                        "Warmth" -> onWarmth(0f)
                        "Tint" -> onTint(0f)
                        "Highlights" -> onHighlights(0f)
                        "Shadows" -> onShadows(0f)
                        "Sharpness" -> onSharpness(0f)
                        "Vignette" -> onVignette(0f)
                        "Whites" -> onMaskGradeChange(maskGrade.copy(whites = 0f))
                        "Blacks" -> onMaskGradeChange(maskGrade.copy(blacks = 0f))
                        "Fade" -> onMaskGradeChange(maskGrade.copy(fade = 0f))
                        "Grain" -> onFilmGrain(0f)
                        "Brilliance" -> onDreamyGlow(0f)
                        "Chroma" -> onChromaKey(0f)
                    }
                }
            }
            PillChip("LUT", false, onImportLut)
            PillChip("Reset All", false) { activePresetId = ""; onResetAll() }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            PillChip("✨ Pro FX", proFxActive, onOpenProFx)
            listOf(0 to "No Mask", 1 to "Linear", 2 to "Mirror", 3 to "Circle", 4 to "Rect", 5 to "Heart").forEach { (id, lbl) ->
                PillChip(lbl, maskType == id) { onMaskType(id) }
            }
            if (maskType > 0) {
                PillChip("⚙ Mask Tune", true, onOpenMaskTune)
            }
        }
    }
}

private data class ProExportConfig(
    val fps: Int = 30,
    val useHevc: Boolean = false,
    val bitrateMbps: Int = 10,
    val customFileName: String = ""
)

@Composable
private fun NexoraExportSettingsDialog(
    exportHeight: Int,
    exportCfg: ProExportConfig,
    durationMs: Long,
    onExportHeightChange: (Int) -> Unit,
    onExportCfgChange: (ProExportConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val durSec = (durationMs / 1000.0).coerceAtLeast(1.0)
    val estMb = (durSec * (exportCfg.bitrateMbps + 0.192) / 8.0) * if (exportCfg.useHevc) 0.72 else 1.0
    val estStr = String.format("%.1f MB", estMb)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151822),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("NEXORA Export Settings", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Est. ~$estStr", color = Color(0xFF22D3EE), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Resolution", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(480 to "480p", 720 to "720p", 1080 to "1080p", 1440 to "2K", 2160 to "4K").forEach { (h, lbl) ->
                        val sel = exportHeight == h
                        Text(
                            text = lbl,
                            color = if (sel) Color(0xFF0A0C12) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) Color(0xFF22D3EE) else Color(0xFF232736))
                                .clickable { onExportHeightChange(h) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Text("Frame Rate (FPS)", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        val sel = exportCfg.fps == fps
                        Text(
                            text = "${fps} fps",
                            color = if (sel) Color(0xFF0A0C12) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) Color(0xFF22D3EE) else Color(0xFF232736))
                                .clickable { onExportCfgChange(exportCfg.copy(fps = fps)) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                Text("Video Codec", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "H.264 (AVC)", true to "H.265 (HEVC)").forEach { (hevc, lbl) ->
                        val sel = exportCfg.useHevc == hevc
                        Text(
                            text = lbl,
                            color = if (sel) Color(0xFF0A0C12) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) Color(0xFF22D3EE) else Color(0xFF232736))
                                .clickable { onExportCfgChange(exportCfg.copy(useHevc = hevc)) }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
                Text("Bitrate / Quality", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(4 to "Low 4M", 10 to "Std 10M", 16 to "High 16M", 24 to "Ultra 24M").forEach { (mbps, lbl) ->
                        val sel = exportCfg.bitrateMbps == mbps
                        Text(
                            text = lbl,
                            color = if (sel) Color(0xFF0A0C12) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) Color(0xFF22D3EE) else Color(0xFF232736))
                                .clickable { onExportCfgChange(exportCfg.copy(bitrateMbps = mbps)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Text("Custom Filename (optional, .mp4 auto)", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0E1018))
                        .border(1.dp, Color(0xFF2D3348), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    if (exportCfg.customFileName.isEmpty()) {
                        Text("NEXORA_EXPORT_...", color = Color(0xFF475569), fontSize = 12.sp)
                    }
                    BasicTextField(
                        value = exportCfg.customFileName,
                        onValueChange = { onExportCfgChange(exportCfg.copy(customFileName = it.take(48))) },
                        singleLine = true,
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(0xFF22D3EE)),
                        textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE), contentColor = Color(0xFF0A0C12))
            ) {
                Text("Apply", fontWeight = FontWeight.Bold)
            }
        }
    )
}


private data class ProMaskGradeState(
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
    val fade: Float = 0f
)

private fun applyMaskGradeToRenderer(
    r: NexoraGlShaderView.NexoraShaderRenderer,
    mg: ProMaskGradeState
) {
    r.maskFeather = mg.maskFeather
    r.maskSize = mg.maskSize
    r.maskRotation = mg.maskRotation
    r.maskInvert = mg.maskInvert
    r.maskCenterX = mg.maskCenterX
    r.maskCenterY = mg.maskCenterY
    r.chromaColorMode = mg.chromaColorMode
    r.chromaFeather = mg.chromaFeather
    r.chromaSpill = mg.chromaSpill
    r.whites = mg.whites
    r.blacks = mg.blacks
    r.fade = mg.fade
}

@Composable
private fun NexoraMaskTuneDialog(
    maskType: Int,
    maskGrade: ProMaskGradeState,
    onMaskGradeChange: (ProMaskGradeState) -> Unit,
    onDismiss: () -> Unit
) {
    val shapeName = listOf("Off", "Linear", "Mirror", "Circle", "Rect", "Heart").getOrElse(maskType) { "Mask" }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF151822),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mask Tune ($shapeName)", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (maskGrade.maskInvert) "Inverted ON" else "Invert OFF",
                    color = if (maskGrade.maskInvert) Color(0xFF0A0C12) else Color(0xFF22D3EE),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (maskGrade.maskInvert) Color(0xFF22D3EE) else Color(0xFF232736))
                        .clickable { onMaskGradeChange(maskGrade.copy(maskInvert = !maskGrade.maskInvert)) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactSlider("Size ${(maskGrade.maskSize * 100).toInt()}%", maskGrade.maskSize, 0.08f..0.85f) {
                    onMaskGradeChange(maskGrade.copy(maskSize = it))
                }
                CompactSlider("Feather ${(maskGrade.maskFeather * 100).toInt()}%", maskGrade.maskFeather, 0.005f..0.28f) {
                    onMaskGradeChange(maskGrade.copy(maskFeather = it))
                }
                CompactSlider("Rotate ${maskGrade.maskRotation.toInt()}°", maskGrade.maskRotation, -180f..180f) {
                    onMaskGradeChange(maskGrade.copy(maskRotation = it))
                }
                CompactSlider("Pos X ${(maskGrade.maskCenterX * 100).toInt()}%", maskGrade.maskCenterX, 0.05f..0.95f) {
                    onMaskGradeChange(maskGrade.copy(maskCenterX = it))
                }
                CompactSlider("Pos Y ${(maskGrade.maskCenterY * 100).toInt()}%", maskGrade.maskCenterY, 0.05f..0.95f) {
                    onMaskGradeChange(maskGrade.copy(maskCenterY = it))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onMaskGradeChange(
                    maskGrade.copy(
                        maskFeather = 0.06f,
                        maskSize = 0.36f,
                        maskRotation = 0f,
                        maskInvert = false,
                        maskCenterX = 0.5f,
                        maskCenterY = 0.5f
                    )
                )
            }) {
                Text("Reset", color = Color(0xFF94A3B8))
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE), contentColor = Color(0xFF0A0C12))
            ) {
                Text("Done", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun NexoraAudioTabPanel(
    showBeatsPanel: Boolean,
    beatCount: Int,
    waveformPeaks: List<Float>,
    playheadMs: Long,
    durationMs: Long,
    autoBeatsEnabled: Boolean,
    beatIntensity: Float,
    audioMuted: Boolean,
    hasAttachedAudio: Boolean,
    isRecordingVo: Boolean,
    volume: Float,
    audioFadeMs: Long,
    audioSliderMode: String,
    showVoiceFxPanel: Boolean,
    sfxCount: Int = 0,
    eqActive: Boolean = false,
    onOpenSfx: () -> Unit = {},
    onOpenEq: () -> Unit = {},
    onCloseBeats: () -> Unit,
    onToggleBeatsPanel: () -> Unit,
    onAddBeat: () -> Unit,
    onToggleAutoBeats: () -> Unit,
    onClearBeats: () -> Unit,
    onBeatIntensity: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onDeleteAudio: () -> Unit,
    onToggleVoiceover: () -> Unit,
    onExtractAudio: () -> Unit,
    onAddMusic: () -> Unit,
    onAuto120Bpm: () -> Unit,
    onSliderMode: (String) -> Unit,
    onOpenVoiceFx: () -> Unit,
    onVolume: (Float) -> Unit,
    onAudioFadeSec: (Float) -> Unit
) {
    val accentCyan = Color(0xFF00E5FF)
    if (showBeatsPanel) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF10131C))
                .border(1.dp, Color(0xFF273043), RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Beats ($beatCount)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Close",
                    color = accentCyan,
                    fontSize = 11.sp,
                    modifier = Modifier.clickable(onClick = onCloseBeats).padding(4.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF0A0D14))
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val bars = if (waveformPeaks.isEmpty()) List(48) { 0.25f } else waveformPeaks.take(48)
                    bars.forEach { amp ->
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight(amp.coerceIn(0.15f, 1f))
                                .clip(RoundedCornerShape(1.dp))
                                .background(Color(0xFF00E5FF).copy(alpha = 0.78f))
                        )
                    }
                }
                val pFrac = (playheadMs.toFloat() / durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(2.dp)
                        .align(Alignment.CenterStart)
                        .offset(x = (pFrac * 260f).dp)
                        .background(Color.White)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillChip("+ Add beat", false, onAddBeat)
                PillChip(if (autoBeatsEnabled) "Auto ON" else "Auto OFF", autoBeatsEnabled, onToggleAutoBeats)
                PillChip("Clear", false, onClearBeats)
            }
            CompactSlider(
                if (beatIntensity < 0.35f) "Light" else if (beatIntensity > 0.7f) "Intense" else "Medium",
                beatIntensity,
                0f..1f,
                onBeatIntensity
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconChip("◆", "Beats", onToggleBeatsPanel)
        IconChip(if (audioMuted) "🔇" else "🔊", if (audioMuted) "Unmute" else "Mute", onToggleMute)
        if (hasAttachedAudio) {
            IconChip("🗑", "Del Audio", onDeleteAudio)
        }
        IconChip("🎙", if (isRecordingVo) "Stop VO" else "Voiceover", onToggleVoiceover)
        IconChip("♪", "Extract", onExtractAudio)
        IconChip("♫", "Add Music", onAddMusic)
        IconChip("⚡", "Auto 120 BPM", onAuto120Bpm)
        IconChip("◆", "+ Beat ($beatCount)", onAddBeat)
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PillChip("Volume ${(volume * 100).toInt()}%", audioSliderMode == "Volume") { onSliderMode("Volume") }
        PillChip("Fade ${String.format("%.1f", audioFadeMs / 1000f)}s", audioSliderMode == "Fade") { onSliderMode("Fade") }
        PillChip("Voice FX", showVoiceFxPanel, onOpenVoiceFx)
        PillChip(if (sfxCount > 0) "🎛 SFX ($sfxCount)" else "🎛 SFX", sfxCount > 0, onOpenSfx)
        PillChip(if (eqActive) "🎚 EQ ON" else "🎚 EQ", eqActive, onOpenEq)
    }
    if (audioSliderMode == "Volume") {
        CompactSlider("Volume ${(volume * 100).toInt()}%", volume, 0f..1f, onVolume)
    } else {
        CompactSlider("Fade In/Out ${String.format("%.1f", audioFadeMs / 1000f)}s", (audioFadeMs / 1000f).coerceIn(0f, 5f), 0f..5f, onAudioFadeSec)
    }
}

@Composable
private fun NexoraTextTabPanel(
    customText: String,
    karaokeOn: Boolean,
    karaokePresetId: String,
    srtCount: Int,
    extraLayerCount: Int,
    onOpenProStyle: () -> Unit,
    onImportSrt: () -> Unit,
    onClearSrt: () -> Unit,
    onTextChange: (String) -> Unit,
    onWhisper: () -> Unit,
    onToggleKaraoke: () -> Unit,
    onExportSrt: () -> Unit,
    onSelectPreset: (String) -> Unit
) {
    BasicTextField(
        value = customText,
        onValueChange = onTextChange,
        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF0F1016))
                    .padding(12.dp)
            ) {
                if (customText.isEmpty()) Text("Type text (drag on preview)...", color = Color(0xFF64748B), fontSize = 13.sp)
                inner()
            }
        }
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconChip("Aa", "Style & Anim", onOpenProStyle)
        IconChip("+", "Layers (${extraLayerCount + 1})", onOpenProStyle)
        IconChip("📥", if (srtCount > 0) "SRT ($srtCount)" else "Import SRT", onImportSrt)
        if (srtCount > 0) {
            IconChip("✕", "Clear SRT", onClearSrt)
        }
        IconChip("★", if (karaokeOn) "Karaoke ON" else "Karaoke OFF", onToggleKaraoke)
        IconChip("📄", "Export SRT", onExportSrt)
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NexoraV9KaraokeEngine.stylePresets.forEach { p ->
            PillChip(p.name, karaokePresetId == p.id) { onSelectPreset(p.id) }
        }
    }
}

@Composable
private fun NexoraOverlayTabPanel(
    hasOverlayVideo: Boolean,
    hasAnyOverlay: Boolean,
    overlayMuted: Boolean,
    overlaySpliceName: String,
    overlayOpacity: Float,
    overlayScale: Float,
    onAddVideo: () -> Unit,
    onAddPhoto: () -> Unit,
    onToggleMute: () -> Unit,
    onRemove: () -> Unit,
    onSpliceSelect: (String, Float) -> Unit,
    onOpacity: (Float) -> Unit,
    onScale: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconChip("🎬", "Add Video", onAddVideo)
        IconChip("🖼", "Add Photo", onAddPhoto)
        if (hasOverlayVideo) {
            IconChip(if (overlayMuted) "🔇" else "🔊", if (overlayMuted) "Unmute" else "Mute", onToggleMute)
        }
        if (hasAnyOverlay) {
            IconChip("✕", "Remove", onRemove)
        }
    }
    if (hasAnyOverlay) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            NexoraBlendModeHelper.splicePresets.forEach { (name, op) ->
                PillChip(name, overlaySpliceName == name) { onSpliceSelect(name, op) }
            }
        }
        CompactSlider("Opacity", overlayOpacity, 0.1f..1f, onOpacity)
        CompactSlider("Scale", overlayScale, 0.4f..2.5f, onScale)
    }
}

@Composable
private fun NexoraEffectsTabPanel(
    proFxActive: Boolean,
    shakeEnabled: Boolean,
    rgbSplit: Float,
    vhsAmount: Float,
    vignette: Float,
    activeEffectTrackType: String,
    shakeIntensity: Float,
    onOpenProFx: () -> Unit,
    onToggleShake: () -> Unit,
    onToggleRgb: () -> Unit,
    onToggleVhs: () -> Unit,
    onToggleVignette: () -> Unit,
    onClearFx: () -> Unit,
    onSelectEffectTrack: (String) -> Unit,
    onDuplicateEffect: () -> Unit,
    onDeleteEffect: () -> Unit,
    onShakeIntensity: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PillChip("✨ Pro FX (12)", proFxActive, onOpenProFx)
        PillChip(if (shakeEnabled) "Shake ON" else "Shake", shakeEnabled, onToggleShake)
        PillChip("RGB Split", rgbSplit > 0.05f, onToggleRgb)
        PillChip("VHS", vhsAmount > 0.05f, onToggleVhs)
        PillChip("Vignette", vignette > 0.05f, onToggleVignette)
        PillChip("Clear FX", false, onClearFx)
    }
    if (shakeEnabled) {
        Text("Replace FX:", color = Color(0xFF94A3B8), fontSize = 10.sp)
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Shake", "RGB Split", "VHS").forEach { fxName ->
                PillChip(fxName, activeEffectTrackType == fxName) { onSelectEffectTrack(fxName) }
            }
            IconChip("⧉", "Duplicate", onDuplicateEffect)
            IconChip("🗑", "Delete", onDeleteEffect)
        }
        CompactSlider("Shake ${(shakeIntensity * 100).toInt()}%", shakeIntensity, 0.1f..1f, onShakeIntensity)
    }
}

@Composable
private fun NexoraStickersTabPanel(
    activeSticker: String,
    stickerRotationDeg: Float = 0f,
    stickerStartMs: Long = 0L,
    stickerEndMs: Long = 60000L,
    onSelectSticker: (String) -> Unit,
    onRotationChange: (Float) -> Unit = {},
    onTimingAction: (String) -> Unit = {},
    onRemove: () -> Unit
) {
    val accentCyan = Color(0xFF00E5FF)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NEXORA_EXTENDED_STICKERS.forEach { em ->
                Text(
                    em,
                    fontSize = 26.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (activeSticker == em) accentCyan.copy(alpha = 0.25f) else Color(0xFF1F2430))
                        .clickable { onSelectSticker(em) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            if (activeSticker.isNotBlank()) {
                IconChip("✕", "Remove", onRemove)
            }
        }
        if (activeSticker.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillChip("IN ${String.format("%.1fs", stickerStartMs / 1000f)}", false) { onTimingAction("set_start") }
                PillChip("OUT ${String.format("%.1fs", stickerEndMs / 1000f)}", false) { onTimingAction("set_end") }
                PillChip("Full Clip", false) { onTimingAction("full") }
            }
            CompactSlider("Rotate ${stickerRotationDeg.toInt()}°", stickerRotationDeg, -180f..180f, onRotationChange)
        }
    }
}

@Composable
private fun NexoraCaptionsTabPanel(
    karaokeOn: Boolean,
    karaokePresetId: String,
    srtCount: Int,
    onImportSrt: () -> Unit,
    onClearSrt: () -> Unit,
    onWhisper: () -> Unit,
    onToggleKaraoke: () -> Unit,
    onExportSrt: () -> Unit,
    onSelectPreset: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconChip("📥", if (srtCount > 0) "SRT ($srtCount)" else "Import SRT/VTT", onImportSrt)
        if (srtCount > 0) {
            IconChip("✕", "Clear SRT", onClearSrt)
        }
        IconChip("★", if (karaokeOn) "Karaoke ON" else "Karaoke OFF", onToggleKaraoke)
        IconChip("📄", "Export SRT", onExportSrt)
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NexoraV9KaraokeEngine.stylePresets.forEach { p ->
            PillChip(p.name, karaokePresetId == p.id) { onSelectPreset(p.id) }
        }
    }
}


@Composable
private fun NexoraEditTabPanel(
    magneticSnap: Boolean,
    keyframeCount: Int,
    selectedEasingLabel: String,
    canvasRatio: String,
    activeAnimMode: String,
    activeAnimationId: String,
    activeAnimDurationMs: Long,
    activeTransitionName: String,
    activeTransitionId: String,
    onEditAction: (String) -> Unit,
    onRatioSelect: (String) -> Unit,
    onAnimModeSelect: (String) -> Unit,
    onAnimSelect: (String, String) -> Unit,
    onAnimDurationChange: (Long) -> Unit,
    onTransitionSelect: (String, String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        IconChip("✂", "Split") { onEditAction("split") }
        IconChip("⟸", "Del Left") { onEditAction("del_left") }
        IconChip("⟹", "Del Right") { onEditAction("del_right") }
        IconChip("◀", "Move L") { onEditAction("move_left") }
        IconChip("▶", "Move R") { onEditAction("move_right") }
        IconChip("🚩", "Mark") { onEditAction("toggle_marker") }
        IconChip("⏭", "Next Mk") { onEditAction("next_marker") }
        IconChip("⧉", "Duplicate") { onEditAction("duplicate") }
        IconChip("⟻", "Ripple Del") { onEditAction("ripple_del") }
        IconChip("⎘", "Copy") { onEditAction("copy") }
        IconChip("📋", "Paste") { onEditAction("paste") }
        IconChip("⌫", "Delete") { onEditAction("delete") }
        IconChip("⟳", "Rotate") { onEditAction("rotate") }
        IconChip("⇆", "Mirror") { onEditAction("mirror") }
        IconChip("⇅", "Flip V") { onEditAction("flip_v") }
        IconChip("⊣", "Trim -0.5s") { onEditAction("trim") }
        IconChip("🧲", if (magneticSnap) "Snap ON" else "Snap OFF") { onEditAction("snap") }
        IconChip("◆", "Add KF ($keyframeCount)") { onEditAction("add_kf") }
        IconChip("〰", selectedEasingLabel) { onEditAction("cycle_easing") }
        IconChip("◇", "Clear KF") { onEditAction("clear_kf") }
        IconChip("💾", "Save Draft") { onEditAction("save_draft") }
        IconChip("📂", "Load Draft") { onEditAction("load_draft") }
        IconChip("📷", "Freeze") { onEditAction("freeze") }
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NexoraV9Catalog.canvasRatios.forEach { ratio ->
            PillChip(ratio, canvasRatio == ratio) { onRatioSelect(ratio) }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        listOf("In", "Out").forEach { mode ->
            PillChip(mode, activeAnimMode == mode) { onAnimModeSelect(mode) }
        }
        listOf("None" to "none", "Blur In" to "blur_in", "Fade" to "fade_in", "Zoom" to "zoom_in").forEach { (label, id) ->
            PillChip(label, activeAnimationId == id) { onAnimSelect(label, id) }
        }
    }
    if (activeAnimationId != "none") {
        CompactSlider(
            "Anim ${String.format("%.1f", activeAnimDurationMs / 1000f)}s",
            (activeAnimDurationMs / 1000f).coerceIn(0.3f, 8.0f),
            0.3f..8.0f
        ) { onAnimDurationChange((it * 1000f).toLong()) }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillChip("Transition: $activeTransitionName", activeTransitionName != "None") {
            onEditAction("open_transition")
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NexoraV9Catalog.transitions.forEach { tr ->
            PillChip(tr.name, activeTransitionId == tr.id) { onTransitionSelect(tr.name, tr.id) }
        }
    }
}


@Composable
private fun NexoraStickersSection(
    activeSticker: String,
    pinnedStickers: androidx.compose.runtime.snapshots.SnapshotStateList<NexoraStickerLayerItem>,
    stickerOffsetX: Float, stickerOffsetY: Float, stickerScale: Float,
    stickerRotationDeg: Float, stickerStartMs: Long, stickerEndMs: Long,
    playheadMs: Long, durationMs: Long,
    onSetActive: (String) -> Unit, onSetPos: (Float, Float) -> Unit,
    onSetScale: (Float) -> Unit, onSetRot: (Float) -> Unit,
    onSetRange: (Long, Long) -> Unit, onToast: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        NexoraPinnedStickersBar(
            activeSticker = activeSticker,
            layers = pinnedStickers,
            onPinCurrent = {
                if (activeSticker.isNotBlank()) {
                    pinnedStickers.add(NexoraStickerLayerItem(emoji = activeSticker, offsetX = stickerOffsetX, offsetY = stickerOffsetY, scale = stickerScale, rotationDeg = stickerRotationDeg, startMs = stickerStartMs, endMs = stickerEndMs))
                    onSetActive("")
                    onToast("Pinned sticker (${pinnedStickers.size} layers)")
                }
            },
            onRemoveLayer = { id -> pinnedStickers.removeAll { it.id == id } },
            onClearAll = { pinnedStickers.clear(); onToast("Cleared pinned stickers") }
        )
        NexoraStickersTabPanel(
            activeSticker = activeSticker,
            stickerRotationDeg = stickerRotationDeg,
            stickerStartMs = stickerStartMs,
            stickerEndMs = stickerEndMs,
            onSelectSticker = { em ->
                onSetActive(em); onSetPos(0f, -40f); onSetScale(1f); onSetRot(0f)
                onSetRange(0L, durationMs.coerceAtLeast(10000L))
                onToast("Sticker added — drag, pinch or rotate")
            },
            onRotationChange = onSetRot,
            onTimingAction = { act ->
                when (act) {
                    "set_start" -> { val ns = playheadMs.coerceAtMost((stickerEndMs - 200L).coerceAtLeast(0L)); onSetRange(ns, stickerEndMs); onToast("Sticker IN: ${fmtTime(ns)}") }
                    "set_end" -> { val ne = playheadMs.coerceAtLeast(stickerStartMs + 200L); onSetRange(stickerStartMs, ne); onToast("Sticker OUT: ${fmtTime(ne)}") }
                    "full" -> { onSetRange(0L, durationMs.coerceAtLeast(10000L)); onToast("Sticker: Full video") }
                }
            },
            onRemove = { onSetActive("") }
        )
    }
}

@Composable
private fun NexoraBackgroundSection(
    blurBgLevel: NexoraBlurBgLevel,
    canvasBgName: String,
    onBlurLevel: (NexoraBlurBgLevel) -> Unit,
    onBgName: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        NexoraBlurBgControlsRow(level = blurBgLevel, onSelect = onBlurLevel, onOpenCrop = null)
        NexoraBackgroundTabRow(canvasBgName, onBgName)
    }
}

@Composable
private fun NexoraAdjustSection(
    previewThumb: android.graphics.Bitmap? = null,
    brightness: Float, contrast: Float, saturation: Float, exposure: Float,
    warmth: Float, tint: Float, highlights: Float, shadows: Float,
    sharpness: Float, vignette: Float, chromaKey: Float, maskType: Int,
    maskGrade: ProMaskGradeState, proFx: ProFxState, showProFxDialog: Boolean,
    onMaskGradeChange: (ProMaskGradeState) -> Unit, onOpenMaskTune: () -> Unit,
    onBrightness: (Float) -> Unit, onContrast: (Float) -> Unit, onSaturation: (Float) -> Unit,
    onExposure: (Float) -> Unit, onWarmth: (Float) -> Unit, onTint: (Float) -> Unit,
    onHighlights: (Float) -> Unit, onShadows: (Float) -> Unit, onSharpness: (Float) -> Unit,
    onVignette: (Float) -> Unit, onChromaKey: (Float) -> Unit, onMaskType: (Int) -> Unit,
    onProFxChange: (ProFxState) -> Unit, onImportLut: () -> Unit, onOpenProFx: () -> Unit,
    onApplyPreset: (NexoraSmartAdjustPreset) -> Unit, onResetAll: () -> Unit
) {
    NexoraCleanAdjustPanel(
        previewThumb = previewThumb,
        brightness = brightness, contrast = contrast, saturation = saturation,
        exposure = exposure, warmth = warmth, tint = tint,
        highlights = highlights, shadows = shadows, sharpness = sharpness,
        vignette = vignette, chromaKey = chromaKey, maskType = maskType,
        maskGrade = maskGrade, onMaskGradeChange = onMaskGradeChange,
        onOpenMaskTune = onOpenMaskTune, proFxActive = showProFxDialog || proFx.isActive,
        onBrightness = onBrightness, onContrast = onContrast, onSaturation = onSaturation,
        onExposure = onExposure, onWarmth = onWarmth, onTint = onTint,
        onHighlights = onHighlights, onShadows = onShadows, onSharpness = onSharpness,
        onVignette = onVignette, onChromaKey = onChromaKey, onMaskType = onMaskType,
        filmGrain = proFx.filmGrain, dreamyGlow = proFx.dreamyGlow,
        onFilmGrain = { onProFxChange(proFx.copy(filmGrain = it)) },
        onDreamyGlow = { onProFxChange(proFx.copy(dreamyGlow = it)) },
        onApplySmartPreset = onApplyPreset,
        onImportLut = onImportLut, onOpenProFx = onOpenProFx, onResetAll = onResetAll
    )
}


@Composable
private fun NexoraFxAndKfDialogs(
    showKfGraphs: Boolean,
    selectedEasing: com.acf.standalone.v9.engine.V9EasingType,
    onSelectEasing: (com.acf.standalone.v9.engine.V9EasingType) -> Unit,
    onDismissKfGraphs: () -> Unit,
    showFx50: Boolean,
    activeFx50Id: String,
    previewThumb: android.graphics.Bitmap?,
    onApplyFx50: (com.acf.standalone.v9.engine.V9ProFxPreset50) -> Unit,
    onOpenClassicProFx: () -> Unit,
    onDismissFx50: () -> Unit
) {
    if (showKfGraphs) {
        NexoraKeyframeGraphsDialog(
            selectedEasing = selectedEasing,
            onSelect = onSelectEasing,
            onDismiss = onDismissKfGraphs
        )
    }
    if (showFx50) {
        NexoraEffects50Dialog(
            activeFxId = activeFx50Id,
            previewThumb = previewThumb,
            onApplyPreset = onApplyFx50,
            onOpenClassicProFx = onOpenClassicProFx,
            onDismiss = onDismissFx50
        )
    }
}

@Composable
private fun NexoraEffectsSection(
    proFxActive: Boolean,
    shakeEnabled: Boolean,
    rgbSplit: Float,
    vhsAmount: Float,
    vignette: Float,
    activeEffectTrackType: String,
    shakeIntensity: Float,
    shakeStartMs: Long,
    shakeEndMs: Long,
    durationMs: Long,
    onOpenProFx: () -> Unit,
    onPushHistory: (String) -> Unit,
    onShakeChange: (Boolean) -> Unit,
    onRgbChange: (Float) -> Unit,
    onVhsChange: (Float) -> Unit,
    onVignetteChange: (Float) -> Unit,
    onSelectTrack: (String) -> Unit,
    onShakeEndChange: (Long) -> Unit,
    onShakeIntensity: (Float) -> Unit,
    onToast: (String) -> Unit
) {
    NexoraEffectsTabPanel(
        proFxActive = proFxActive,
        shakeEnabled = shakeEnabled,
        rgbSplit = rgbSplit,
        vhsAmount = vhsAmount,
        vignette = vignette,
        activeEffectTrackType = activeEffectTrackType,
        shakeIntensity = shakeIntensity,
        onOpenProFx = onOpenProFx,
        onToggleShake = {
            onPushHistory("Toggle Shake")
            val next = !shakeEnabled
            onShakeChange(next)
            onToast(if (next) "Shake ON" else "Shake OFF")
        },
        onToggleRgb = {
            onPushHistory("RGB Split")
            onRgbChange(if (rgbSplit > 0.05f) 0f else 0.55f)
        },
        onToggleVhs = {
            onPushHistory("VHS")
            onVhsChange(if (vhsAmount > 0.05f) 0f else 0.5f)
        },
        onToggleVignette = {
            onPushHistory("Vignette")
            onVignetteChange(if (vignette > 0.05f) 0f else 0.55f)
        },
        onClearFx = {
            onPushHistory("Clear FX")
            onShakeChange(false); onRgbChange(0f); onVhsChange(0f); onVignetteChange(0f)
            onToast("Effects cleared")
        },
        onSelectEffectTrack = { fxName ->
            onPushHistory("Effect $fxName")
            onSelectTrack(fxName)
            onToast("Effect track: $fxName")
        },
        onDuplicateEffect = {
            onPushHistory("Duplicate effect")
            val len = (shakeEndMs - shakeStartMs).coerceAtLeast(800L)
            val newEnd = (shakeEndMs + len).coerceAtMost(durationMs.coerceAtLeast(len))
            onShakeEndChange(newEnd)
            onToast("Extended $activeEffectTrackType to ${fmtTime(newEnd)}")
        },
        onDeleteEffect = {
            onPushHistory("Delete effect")
            onShakeChange(false); onRgbChange(0f); onVhsChange(0f)
            onToast("Effect removed")
        },
        onShakeIntensity = onShakeIntensity
    )
}


@Composable
private fun NexoraShakeEffectTrackRow(
    totalTimelineDp: Float,
    pxPerSec: Float,
    durationMs: Long,
    shakeStartMs: Long,
    shakeEndMs: Long,
    shakeSelected: Boolean,
    onToggleSelect: () -> Unit,
    onStartChange: (Long) -> Unit,
    onEndChange: (Long) -> Unit
) {
    val startDp = ((shakeStartMs / 1000f) * pxPerSec).dp
    val widthDp = (((shakeEndMs - shakeStartMs).coerceAtLeast(600L) / 1000f) * pxPerSec).dp
    Box(modifier = Modifier.width(totalTimelineDp.dp).height(26.dp)) {
        Box(
            modifier = Modifier
                .offset(x = startDp)
                .width(widthDp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xFF7C3AED))
                .border(
                    width = if (shakeSelected) 2.dp else 0.dp,
                    color = if (shakeSelected) Color.White else Color.Transparent,
                    shape = RoundedCornerShape(5.dp)
                )
                .clickable(onClick = onToggleSelect),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                "  Shake",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 10.dp)
            )
            if (shakeSelected) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .width(10.dp)
                        .fillMaxHeight()
                        .background(Color.White)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, drag ->
                                change.consume()
                                onStartChange((shakeStartMs + (drag * 20f).toLong()).coerceIn(0L, shakeEndMs - 500L))
                            }
                        }
                )
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(10.dp)
                        .fillMaxHeight()
                        .background(Color.White)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, drag ->
                                change.consume()
                                onEndChange((shakeEndMs + (drag * 20f).toLong()).coerceIn(shakeStartMs + 500L, durationMs.coerceAtLeast(1000L)))
                            }
                        }
                )
            }
        }
    }
}

@Composable
private fun NexoraSpeedCurveSheetHost(
    speed: Float,
    durationMs: Long,
    accentCyan: Color,
    surfaceDark: Color,
    exoPlayer: androidx.media3.exoplayer.ExoPlayer,
    bgAudioPlayer: androidx.media3.exoplayer.ExoPlayer,
    pipPlayer: androidx.media3.exoplayer.ExoPlayer,
    onSpeedSet: (Float) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    NexoraSpeedCurveSheet(
        currentSpeed = speed,
        durationMs = durationMs,
        accentCyan = accentCyan,
        surfaceColor = surfaceDark,
        onSpeedChange = { newSp ->
            onSpeedSet(newSp)
            exoPlayer.setPlaybackSpeed(newSp)
            bgAudioPlayer.setPlaybackSpeed(newSp)
            pipPlayer.setPlaybackSpeed(newSp)
        },
        onToast = onToast,
        onDismiss = onDismiss
    )
}


@Composable
private fun NexoraAudioAndTextTracksRow(
    totalTimelineDp: Float,
    pxPerSec: Float,
    hasVideo: Boolean,
    waveformPeaks: List<Float>,
    keyframeCount: Int,
    keyframeTrack: NexoraV9KeyframeTrack,
    beatCount: Int,
    audioEngine: NexoraV9AudioEngine,
    attachedAudioUri: Uri?,
    attachedAudioName: String,
    audioClips: List<NexoraAudioClip> = emptyList(),
    selectedAudioClipId: String? = null,
    onSelectAudioClip: (String?) -> Unit = {},
    onSplitAudioClip: () -> Unit = {},
    onDeleteAudioClip: () -> Unit = {},
    customText: String,
    onPickAudio: () -> Unit,
    onOpenText: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(totalTimelineDp.dp.coerceAtLeast(180.dp))
            .height(28.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF141824))
            .clickable(onClick = onPickAudio),
        contentAlignment = Alignment.CenterStart
    ) {
        if (waveformPeaks.isNotEmpty() && attachedAudioUri != null) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 2.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                waveformPeaks.forEach { amp ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(amp.coerceIn(0.16f, 1f))
                            .clip(RoundedCornerShape(1.dp))
                            .background(Color(0xFF0EA5E9).copy(alpha = 0.72f))
                    )
                }
            }
        }
        if (keyframeCount > 0 && hasVideo) {
            keyframeTrack.getAll().take(40).forEach { kf ->
                val kfXDp = ((kf.timeMs / 1000f) * pxPerSec).dp
                Text(
                    text = "◆",
                    color = Color(0xFFFF4D6D),
                    fontSize = 10.sp,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(x = (kfXDp - 5.dp).coerceAtLeast(0.dp), y = (-2).dp)
                )
            }
        }
        if (beatCount > 0 && hasVideo) {
            audioEngine.getBeatMarkers().take(60).forEach { beatMs ->
                val xDp = ((beatMs / 1000f) * pxPerSec).dp
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .offset(x = xDp, y = (-2).dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFACC15))
                )
            }
        }
        if (audioClips.isNotEmpty()) {
            audioClips.forEach { clip ->
                val xDp = ((clip.startMs / 1000f) * pxPerSec).dp
                val wDp = (((clip.durationMs / 1000f) * pxPerSec).coerceAtLeast(24f)).dp
                val isSelected = clip.id == selectedAudioClipId
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = xDp)
                        .width(wDp)
                        .fillMaxHeight()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (isSelected) Color(0xFF0284C7).copy(alpha = 0.85f)
                            else Color(0xFF0EA5E9).copy(alpha = 0.48f)
                        )
                        .then(
                            if (isSelected) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
                            else Modifier
                        )
                        .clickable { onSelectAudioClip(if (isSelected) null else clip.id) },
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        "♪ ${clip.name}",
                        color = Color.White,
                        fontSize = 9.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 5.dp)
                    )
                }
            }
        } else {
            Text(
                if (attachedAudioUri != null) "♪ $attachedAudioName" else "+ Add audio",
                color = if (attachedAudioUri != null) Color(0xFF7DD3FC) else Color(0xFFCBD5E1),
                fontSize = 10.sp,
                maxLines = 1,
                modifier = Modifier
                    .padding(horizontal = 6.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }

    if (selectedAudioClipId != null && audioClips.isNotEmpty()) {
        Row(
            modifier = Modifier
                .padding(vertical = 3.dp)
                .background(Color(0xFF0F172A), RoundedCornerShape(6.dp))
                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "✂ Split",
                color = Color(0xFF7DD3FC),
                fontSize = 11.sp,
                modifier = Modifier.clickable { onSplitAudioClip() }
            )
            Text(
                "🗑 Delete",
                color = Color(0xFFF87171),
                fontSize = 11.sp,
                modifier = Modifier.clickable { onDeleteAudioClip() }
            )
            Text(
                "✕",
                color = Color(0xFF94A3B8),
                fontSize = 11.sp,
                modifier = Modifier.clickable { onSelectAudioClip(null) }
            )
        }
    }

    Box(
        modifier = Modifier
            .width(totalTimelineDp.dp.coerceAtLeast(180.dp))
            .height(22.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1D202A))
            .clickable(onClick = onOpenText)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            if (customText.isNotBlank()) "T $customText" else "+ Add text",
            color = if (customText.isNotBlank()) Color(0xFFFDE047) else Color(0xFF94A3B8),
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun NexoraOverlayPipTrackRow(
    totalTimelineDp: Float,
    pxPerSec: Float,
    durationMs: Long,
    isVideoOverlay: Boolean,
    overlayStartMs: Long,
    overlayEndMs: Long,
    overlaySelected: Boolean,
    onToggleSelect: () -> Unit,
    onStartChange: (Long) -> Unit,
    onEndChange: (Long) -> Unit
) {
    val ovStartDp = ((overlayStartMs / 1000f) * pxPerSec).dp
    val ovWidthDp = (((overlayEndMs - overlayStartMs).coerceAtLeast(600L) / 1000f) * pxPerSec).dp
    Box(modifier = Modifier.width(totalTimelineDp.dp).height(24.dp)) {
        Box(
            modifier = Modifier
                .offset(x = ovStartDp)
                .width(ovWidthDp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(5.dp))
                .background(Color(0xFF0284C7))
                .border(
                    width = if (overlaySelected) 2.dp else 0.dp,
                    color = if (overlaySelected) Color.White else Color.Transparent,
                    shape = RoundedCornerShape(5.dp)
                )
                .clickable(onClick = onToggleSelect),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                if (isVideoOverlay) "  ⧉ Video PIP" else "  ⧉ Photo PIP",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp)
            )
            if (overlaySelected) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .width(10.dp)
                        .fillMaxHeight()
                        .background(Color.White)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, drag ->
                                change.consume()
                                onStartChange((overlayStartMs + (drag * 20f).toLong()).coerceIn(0L, overlayEndMs - 500L))
                            }
                        }
                )
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(10.dp)
                        .fillMaxHeight()
                        .background(Color.White)
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, drag ->
                                change.consume()
                                onEndChange((overlayEndMs + (drag * 20f).toLong()).coerceIn(overlayStartMs + 500L, durationMs.coerceAtLeast(1000L)))
                            }
                        }
                )
            }
        }
    }
}
