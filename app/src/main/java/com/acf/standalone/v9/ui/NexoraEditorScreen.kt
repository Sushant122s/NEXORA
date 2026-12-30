package com.acf.standalone.v9.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.net.Uri
import android.provider.OpenableColumns
import android.view.TextureView
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import java.util.Locale
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.theme.StudioColors
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import com.acf.standalone.v9.engine.NexoraAudioEqState
import com.acf.standalone.v9.engine.NexoraBugDetector
import com.acf.standalone.v9.engine.NexoraV9EqPresets
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun NexoraEditorScreen(
    initialUri: Uri,
    initialLabel: String,
    initialToolId: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val initialMime = remember(initialUri, initialLabel) {
        NexoraMediaSourceRouter.resolveMimeType(context, initialUri, initialLabel)
    }
    val initialIsImage = remember(initialUri, initialLabel, initialMime) {
        NexoraMediaSourceRouter.isImageMedia(initialLabel, initialUri.toString(), initialMime.ifBlank { null })
    }
    val initialDuration = remember(initialUri, initialIsImage) {
        if (initialIsImage) {
            NexoraMediaSourceRouter.DEFAULT_IMAGE_CLIP_DURATION_MS
        } else {
            NexoraMediaSourceRouter.defaultDurationForMediaMs(
                isImage = false,
                probedDurationMs = NexoraAudioTrackEngine.probeDurationMs(context, initialUri)
            )
        }
    }
    var clips by remember {
        mutableStateOf(
            listOf(
                EditorClip(
                    uri = initialUri,
                    label = initialLabel,
                    sourceDurationMs = initialDuration,
                    trimStartMs = 0L,
                    trimEndMs = initialDuration,
                    isImage = initialIsImage,
                    mimeType = initialMime
                )
            )
        )
    }
    var audioClips by remember { mutableStateOf<List<EditorAudioClip>>(emptyList()) }
    var textItems by remember { mutableStateOf<List<EditorTextItem>>(emptyList()) }
    var effectItems by remember { mutableStateOf<List<EditorEffectItem>>(emptyList()) }
    var overlayItems by remember { mutableStateOf<List<EditorOverlayItem>>(emptyList()) }
    var markers by remember { mutableStateOf<List<TimelineMarker>>(emptyList()) }

    var selectedClipId by remember { mutableStateOf<String?>(null) }
    var selectedAudioClipId by remember { mutableStateOf<String?>(null) }
    var selectedTextId by remember { mutableStateOf<String?>(null) }
    var selectedEffectId by remember { mutableStateOf<String?>(null) }
    var selectedOverlayId by remember { mutableStateOf<String?>(null) }
    var transitionClipIndex by remember { mutableIntStateOf(-1) }

    var copiedVideoClip by remember { mutableStateOf<EditorClip?>(null) }
    var copiedAudioClip by remember { mutableStateOf<EditorAudioClip?>(null) }

    var mainTrackMuted by remember { mutableStateOf(false) }
    var audioTrackMuted by remember { mutableStateOf(false) }
    var audioTrackSolo by remember { mutableStateOf(false) }
    var audioTrackLocked by remember { mutableStateOf(false) }

    var magneticSnap by remember { mutableStateOf(true) }
    var loopPlayback by remember { mutableStateOf(false) }
    var loopRangeEnabled by remember { mutableStateOf(false) }
    var inPointMs by remember { mutableStateOf<Long?>(null) }
    var outPointMs by remember { mutableStateOf<Long?>(null) }
    var isFullscreen by remember { mutableStateOf(false) }
    var aspect by remember { mutableStateOf(PreviewAspect.ORIGINAL) }
    var canvasBg by remember { mutableStateOf(CanvasBackgroundState()) }
    var toolbarMode by remember { mutableStateOf(ToolbarMode.MAIN) }
    var activeSheet by remember { mutableStateOf(EditorSubSheet.NONE) }
    val initialAppPrefs = remember { com.acf.standalone.v9.engine.NexoraV9AppSettings.load(context) }
    var exportRes by remember { mutableStateOf(com.acf.standalone.v9.engine.NexoraV9AppSettings.exportResolutionLabel(initialAppPrefs.defaultExportHeight)) }
    var exportFps by remember { mutableIntStateOf(initialAppPrefs.defaultExportFps) }
    var coverPreview by remember { mutableStateOf<Bitmap?>(null) }
    val clipProExtrasMap = remember { mutableStateMapOf<String, ClipProExtras>() }
    var activeProToolTab by remember { mutableStateOf<String?>(null) }
    var activeBatchBTab by remember { mutableStateOf<String?>(null) }
    var activeParitySheet by remember { mutableStateOf<String?>(null) }
    var manualToolbarTab by remember { mutableStateOf<CapCutToolbarTab?>(null) }
    var adjustInitialTab by remember { mutableStateOf("Adjust") }
    var exportBitrateMbps by remember { mutableIntStateOf(19) }
    var opticalFlowOn by remember { mutableStateOf(false) }
    var useHevcExport by remember { mutableStateOf(initialAppPrefs.defaultExportHevc) }
    var magneticLinked by remember { mutableStateOf(true) }
    var beatsAutoGen by remember { mutableStateOf(false) }
    var beatsIntensity by remember { mutableFloatStateOf(0.55f) }
    var customBeatsMs by remember { mutableStateOf<List<Long>>(emptyList()) }
    val clipComboAnimMap = remember { mutableStateMapOf<String, Pair<ComboAnimPreset, Long>>() }
    val clipStabilizeMap = remember { mutableStateMapOf<String, StabilizeLevel>() }
    var showProjectManagerDialog by remember { mutableStateOf(false) }
    var pendingRelinkEntry by remember { mutableStateOf<MissingMediaEntry?>(null) }
    var trackMetas by remember { mutableStateOf(defaultTrackMetas()) }
    var stickerItems by remember { mutableStateOf<List<NexoraStickerItem>>(emptyList()) }
    var drawStrokes by remember { mutableStateOf<List<NexoraDrawStroke>>(emptyList()) }
    var drawBrushColor by remember { mutableLongStateOf(0xFF22D3EEL) }
    var drawBrushWidth by remember { mutableFloatStateOf(8f) }

    // Step 5: Export Dialog + Autosave/Restore State
    val scope = rememberCoroutineScope()
    var showExportDialog by remember { mutableStateOf(false) }
    var showGeminiChatDialog by remember { mutableStateOf(false) }
    var showProCatalogDialog by remember { mutableStateOf(false) }
    var activeToast by remember { mutableStateOf<Toast?>(null) }
    fun showInstantToast(msg: String) {
        activeToast?.cancel()
        val t = Toast.makeText(context, msg, Toast.LENGTH_SHORT)
        activeToast = t
        t.show()
    }
    var showCutoutStyleDialog by remember { mutableStateOf(false) }
    var cutoutStrokeIdx by remember { mutableIntStateOf(0) } // 0=None, 1=White, 2=Cyan, 3=Yellow, 4=Black
    var exportPercent by remember { mutableIntStateOf(0) }
    var exportStatus by remember { mutableStateOf("") }
    var exportResult by remember { mutableStateOf<ExportResult?>(null) }
    var exportJob by remember { mutableStateOf<Job?>(null) }
    var restoredOnce by remember { mutableStateOf(false) }
    val projectKey = remember(initialUri) { initialUri.toString() }

    LaunchedEffect(projectKey) {
        if (!restoredOnce) {
            restoredOnce = true
            val saved = withContext(Dispatchers.IO) { NexoraProjectPersistence.load(context, projectKey) }
            if (saved != null && saved.clips.isNotEmpty()) {
                // Sanitize any leftover accidental tilt from interrupted gestures/Combo spins (preserve exact 0/90/-90/180°)
                clips = saved.clips.map { c ->
                    val r = c.rotationDeg
                    val isRightAngle = listOf(-180f, -90f, 0f, 90f, 180f).any { kotlin.math.abs(r - it) < 0.8f }
                    if (c.keyframes.isEmpty() && (!r.isFinite() || !isRightAngle)) c.copy(rotationDeg = 0f, offsetX = 0f, offsetY = 0f, scale = c.scale.coerceIn(0.8f, 1.5f))
                    else c
                }
                clipComboAnimMap.clear()
                selectedClipId = null
                selectedEffectId = null
                audioClips = saved.audioClips
                textItems = saved.textItems
                effectItems = saved.effectItems
                overlayItems = saved.overlayItems
                markers = saved.markers
                mainTrackMuted = saved.mainTrackMuted
                audioTrackMuted = saved.audioTrackMuted
                audioTrackSolo = saved.audioTrackSolo
                aspect = saved.aspect
                canvasBg = saved.canvasBg
                Toast.makeText(context, "Project draft restored", Toast.LENGTH_SHORT).show()
            }
            val savedExtras = withContext(Dispatchers.IO) { NexoraExtrasPersistence.load(context, projectKey) }
            if (savedExtras != null) {
                clipProExtrasMap.clear()
                clipProExtrasMap.putAll(savedExtras.clipExtras)
                clipComboAnimMap.clear()
                clipComboAnimMap.putAll(savedExtras.clipCombos)
                clipStabilizeMap.clear()
                clipStabilizeMap.putAll(savedExtras.clipStabilize)
                trackMetas = savedExtras.tracks
                stickerItems = savedExtras.stickers
                drawStrokes = savedExtras.strokes
            }
        }
    }

    LaunchedEffect(clips, audioClips, textItems, effectItems, overlayItems, markers, mainTrackMuted, audioTrackMuted, audioTrackSolo, aspect, canvasBg) {
        delay(1200L)
        withContext(Dispatchers.IO) {
            NexoraProjectPersistence.save(
                context,
                projectKey,
                SavedProjectState(
                    clips, audioClips, textItems, effectItems, overlayItems, markers,
                    mainTrackMuted, audioTrackMuted, audioTrackSolo, aspect, canvasBg
                )
            )
        }
    }

    var activeRecorder by remember { mutableStateOf<Pair<MediaRecorder, File>?>(null) }
    var voiceRecordStartPlayhead by remember { mutableLongStateOf(0L) }
    var voiceRecordSec by remember { mutableIntStateOf(0) }

    fun clearAllSelection() {
        selectedClipId = null
        selectedAudioClipId = null
        selectedTextId = null
        selectedEffectId = null
        selectedOverlayId = null
        transitionClipIndex = -1
        activeSheet = EditorSubSheet.NONE
    }

    val history = remember { NexoraEditorHistory() }
    var historyTick by remember { mutableIntStateOf(0) }

    fun currentSnapshot() = EditorSnapshot(
        clips, audioClips, textItems, effectItems, overlayItems, markers,
        selectedClipId, selectedAudioClipId, selectedTextId, selectedEffectId, selectedOverlayId,
        mainTrackMuted, audioTrackMuted, audioTrackSolo, aspect, canvasBg,
        proFxByClipId = clipProExtrasMap.mapValues { it.value.proFxId }
    )

    fun restoreProFxSnapshot(map: Map<String, String>) {
        val allIds = (clipProExtrasMap.keys + map.keys).toSet()
        allIds.forEach { cid ->
            val targetFx = map[cid].orEmpty()
            val cur = clipProExtrasMap[cid] ?: ClipProExtras()
            if (cur.proFxId != targetFx) {
                clipProExtrasMap[cid] = cur.copy(proFxId = targetFx)
            }
        }
    }

    fun pushUndo() {
        history.push(currentSnapshot())
        historyTick++
    }

    LaunchedEffect(clipProExtrasMap.toMap(), clipComboAnimMap.toMap(), clipStabilizeMap.toMap(), trackMetas, stickerItems, drawStrokes) {
        delay(1200L)
        withContext(Dispatchers.IO) {
            NexoraExtrasPersistence.save(
                context,
                projectKey,
                SavedExtrasState(
                    clipExtras = clipProExtrasMap.toMap(),
                    tracks = trackMetas,
                    stickers = stickerItems,
                    strokes = drawStrokes,
                    clipCombos = clipComboAnimMap.toMap(),
                    clipStabilize = clipStabilizeMap.toMap()
                )
            )
        }
    }

    DisposableEffect(projectKey) {
        onDispose {
            runCatching {
                NexoraProjectPersistence.save(
                    context,
                    projectKey,
                    SavedProjectState(
                        clips, audioClips, textItems, effectItems, overlayItems, markers,
                        mainTrackMuted, audioTrackMuted, audioTrackSolo, aspect, canvasBg
                    )
                )
                NexoraExtrasPersistence.save(
                    context,
                    projectKey,
                    SavedExtrasState(
                        clipExtras = clipProExtrasMap.toMap(),
                        tracks = trackMetas,
                        stickers = stickerItems,
                        strokes = drawStrokes,
                        clipCombos = clipComboAnimMap.toMap(),
                        clipStabilize = clipStabilizeMap.toMap()
                    )
                )
            }
        }
    }

    val clipTimingKey = remember(clips) {
        clips.map { listOf(it.id, it.trimStartMs, it.trimEndMs, it.speed, it.isFreezeFrame, it.freezeDurationMs) }
    }
    val totalVideoMs = remember(clipTimingKey) { clips.sumOf { it.timelineDurationMs }.coerceAtLeast(500L) }
    val totalAudioMs = remember(audioClips) { audioClips.maxOfOrNull { it.endTimelineMs } ?: 0L }
    val totalTextMs = remember(textItems) { textItems.maxOfOrNull { it.endTimelineMs } ?: 0L }
    val totalOvMs = remember(overlayItems) { overlayItems.maxOfOrNull { it.endTimelineMs } ?: 0L }
    // Keep total duration stable across filter/FX switches (effects never inflate timeline past actual media)
    val totalDurationMs = maxOf(totalVideoMs, totalAudioMs, totalTextMs, totalOvMs, 500L)

    var playheadMs by remember { mutableLongStateOf(0L) }
    var isPlaying by remember { mutableStateOf(false) }
    var timelineZoom by remember { mutableFloatStateOf(1f) }
    val timelineScroll = rememberScrollState()
    val timelineVScroll = rememberScrollState()
    var isUserScrubbing by remember { mutableStateOf(false) }

    val pxPerSec = 56f * timelineZoom
    val totalTimelineDp = ((totalDurationMs / 1000f) * pxPerSec).coerceAtLeast(160f)

    fun clipAtTimelineMs(ms: Long): Pair<Int, Long> {
        var acc = 0L
        for (i in clips.indices) {
            val dur = clips[i].timelineDurationMs
            if (ms < acc + dur || i == clips.lastIndex) {
                val localTimeline = (ms - acc).coerceIn(0L, dur)
                val c = clips[i]
                val sourcePos = if (c.isFreezeFrame) c.freezeAtMs
                else c.trimStartMs + (localTimeline * c.speed).toLong()
                return i to sourcePos.coerceIn(0L, c.sourceDurationMs)
            }
            acc += dur
        }
        return 0 to 0L
    }

    val activeClipIndex = remember(clips, playheadMs) { clipAtTimelineMs(playheadMs).first }
    val activeClip = clips.getOrNull(activeClipIndex)
    val activeClipStartMs = remember(clips, activeClipIndex) { clips.take(activeClipIndex).sumOf { it.timelineDurationMs } }
    val activeLocalClipMs = (playheadMs - activeClipStartMs).coerceAtLeast(0L)
    val primaryClipForAspect = clips.firstOrNull()
    var primaryMediaAspect by remember(primaryClipForAspect?.uri, primaryClipForAspect?.isImage) {
        mutableStateOf(Triple(0, 0, 0))
    }
    LaunchedEffect(primaryClipForAspect?.uri, primaryClipForAspect?.isImage) {
        val pc = primaryClipForAspect ?: return@LaunchedEffect
        val dims = withContext(Dispatchers.IO) {
            if (pc.isImage) {
                runCatching {
                    val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(pc.uri)?.use {
                        android.graphics.BitmapFactory.decodeStream(it, null, opts)
                    }
                    Triple(opts.outWidth, opts.outHeight, 0)
                }.getOrDefault(Triple(0, 0, 0))
            } else {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, pc.uri)
                    val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val rot = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    Triple(w, h, rot)
                } catch (_: Exception) {
                    Triple(0, 0, 0)
                } finally {
                    runCatching { mmr.release() }
                }
            }
        }
        primaryMediaAspect = dims
    }
    val evaluatedTransform = remember(activeClip, activeLocalClipMs) {
        activeClip?.let { NexoraKeyframeEngine.evaluate(it, activeLocalClipMs) }
            ?: EvaluatedTransform(1f, 0f, 0f, 0f, 1f)
    }

    val selectedClip = clips.find { it.id == selectedClipId }
    val selectedAudio = audioClips.find { it.id == selectedAudioClipId }
    val selectedText = textItems.find { it.id == selectedTextId }
    val selectedEffect = effectItems.find { it.id == selectedEffectId }
    val selectedOverlay = overlayItems.find { it.id == selectedOverlayId }
    val activeAudioClip = remember(audioClips, playheadMs) {
        audioClips.firstOrNull { playheadMs in it.startTimelineMs..it.endTimelineMs }
    }

    val exoPlayer = remember { ExoPlayer.Builder(context).build() }
    val audioPlayer = remember { ExoPlayer.Builder(context).build() }
    var loadedVideoKey by remember { mutableStateOf("") }
    var loadedAudioKey by remember { mutableStateOf("") }
    var playerErrorBanner by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                if (!playing && activeClip?.let { !NexoraMediaSourceRouter.shouldRouteToExoPlayer(it.isImage, it.isFreezeFrame) } != true) {
                    isPlaying = false
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                val c = activeClip
                val isImg = c?.isImage == true
                val isFrz = c?.isFreezeFrame == true
                val renderer = NexoraMediaSourceRouter.resolveMainClipRenderer(isImg, isFrz)
                val mime = c?.mimeType?.ifBlank { null }
                    ?: c?.let { runCatching { context.contentResolver.getType(it.uri) }.getOrNull() }
                val readable = c?.let { NexoraMediaSourceRouter.canReadStream(context, it.uri) }
                val causeSummary = error.cause?.let { "${it.javaClass.simpleName}: ${it.message}" }
                val diag = NexoraMediaSourceRouter.formatPlayerDiagnosticContext(
                    rendererType = renderer,
                    uriScheme = c?.uri?.scheme,
                    mimeType = mime,
                    isImage = isImg,
                    isFreezeFrame = isFrz,
                    playheadMs = playheadMs,
                    totalDurationMs = totalDurationMs,
                    clipCount = clips.size,
                    streamReadable = readable,
                    causeSummary = causeSummary
                )
                NexoraBugDetector.crumb("PLAYER_ERR:${error.errorCodeName} renderer=${renderer.name}")
                NexoraBugDetector.report(
                    context = context,
                    category = "PLAYER",
                    action = "exoPlayer.onPlayerError",
                    reason = "${error.errorCodeName}: ${error.message}",
                    throwable = error,
                    extraState = diag
                )
                isPlaying = false
                playerErrorBanner = "Clip play nahi hua (${error.errorCodeName}) — Replace ya Remove karo"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            activeRecorder?.first?.let { try { it.stop(); it.release() } catch (_: Exception) {} }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
            audioPlayer.release()
        }
    }

    LaunchedEffect(activeClip?.id, activeClip?.uri, activeClip?.trimStartMs, activeClip?.trimEndMs, activeClip?.isFreezeFrame, activeClip?.isImage) {
        val c = activeClip ?: return@LaunchedEffect
        val renderer = NexoraMediaSourceRouter.resolveMainClipRenderer(c.isImage, c.isFreezeFrame)
        val useExo = NexoraMediaSourceRouter.shouldRouteToExoPlayer(c.isImage, c.isFreezeFrame)
        if (!useExo) {
            if (loadedVideoKey.isNotEmpty()) {
                exoPlayer.playWhenReady = false
                exoPlayer.pause()
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                loadedVideoKey = ""
            }
            playerErrorBanner = null
            NexoraBugDetector.crumb("CLIP:route=${renderer.name} ${NexoraMediaSourceRouter.safeUriBreadcrumb(c.uri, c.mimeType)}")
            return@LaunchedEffect
        }
        val key = "${c.uri}_${c.isFreezeFrame}_${c.isImage}"
        if (loadedVideoKey != key) {
            loadedVideoKey = key
            playerErrorBanner = null
            NexoraBugDetector.crumb("CLIP:route=EXO_PLAYER_VIDEO ${NexoraMediaSourceRouter.safeUriBreadcrumb(c.uri, c.mimeType)}")
            exoPlayer.setMediaItem(MediaItem.fromUri(c.uri))
            exoPlayer.prepare()
            val (_, srcPos) = clipAtTimelineMs(playheadMs)
            exoPlayer.seekTo(srcPos)
        }
    }

    val hideVideoTrack = trackMetas.find { it.id == "video_main" }?.hidden == true
    val hideAudioTrack = trackMetas.find { it.id == "audio_main" }?.hidden == true
    val hideTextTrack = trackMetas.find { it.id == "text_main" }?.hidden == true
    val hideFxTrack = trackMetas.find { it.id == "fx_main" }?.hidden == true
    val hideOverlayTrack = trackMetas.find { it.id == "overlay_main" }?.hidden == true
    val lockVideoTrack = trackMetas.find { it.id == "video_main" }?.locked == true
    val lockAudioTrack = trackMetas.find { it.id == "audio_main" }?.locked == true
    val lockTextTrack = trackMetas.find { it.id == "text_main" }?.locked == true
    val lockFxTrack = trackMetas.find { it.id == "fx_main" }?.locked == true
    val lockOverlayTrack = trackMetas.find { it.id == "overlay_main" }?.locked == true
    val activeExtras = activeClip?.let { clipProExtrasMap[it.id] } ?: ClipProExtras()

    LaunchedEffect(activeClip?.volume, activeClip?.muted, activeClip?.speed, mainTrackMuted, audioTrackSolo, hideVideoTrack, activeExtras.audioPitch, activeExtras.speedCurve, (activeLocalClipMs / 120L)) {
        val c = activeClip ?: return@LaunchedEffect
        exoPlayer.volume = if (mainTrackMuted || c.muted || audioTrackSolo || hideVideoTrack || c.isFreezeFrame || c.isImage) 0f else c.volume.coerceIn(0f, 1f)
        val normT = (activeLocalClipMs.toFloat() / c.timelineDurationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val liveSpeed = if (activeExtras.speedCurve != SpeedCurvePreset.NORMAL) {
            evaluateSpeedCurveAt(activeExtras.speedCurve, normT)
        } else {
            c.speed.coerceIn(0.25f, 4f)
        }
        exoPlayer.playbackParameters = PlaybackParameters(
            liveSpeed,
            activeExtras.audioPitch.coerceIn(0.5f, 2f)
        )
    }

    NexoraLiveAudioEqEffect(exoPlayer, audioPlayer, activeExtras, activeClip?.id)

    LaunchedEffect(activeAudioClip?.id, activeAudioClip?.speed, activeExtras.audioPitch) {
        val a = activeAudioClip ?: return@LaunchedEffect
        audioPlayer.playbackParameters = PlaybackParameters(
            a.speed.coerceIn(0.25f, 4f),
            activeExtras.audioPitch.coerceIn(0.5f, 2f)
        )
    }

    LaunchedEffect(activeAudioClip?.id, activeAudioClip?.uri, activeAudioClip?.speed, activeAudioClip?.loop) {
        val a = activeAudioClip
        if (a == null) {
            if (audioPlayer.isPlaying) audioPlayer.pause()
            return@LaunchedEffect
        }
        val key = "${a.id}_${a.uri}"
        if (loadedAudioKey != key) {
            loadedAudioKey = key
            audioPlayer.setMediaItem(MediaItem.fromUri(a.uri))
            audioPlayer.prepare()
        }
        audioPlayer.setPlaybackSpeed(a.speed.coerceIn(0.5f, 2f))
        audioPlayer.repeatMode = if (a.loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    fun seekTimelineTo(targetMs: Long) {
        val clamped = targetMs.coerceIn(0L, totalDurationMs)
        playheadMs = clamped
        val (idx, srcPos) = clipAtTimelineMs(clamped)
        val c = clips.getOrNull(idx)
        if (c != null) {
            val useExo = NexoraMediaSourceRouter.shouldRouteToExoPlayer(c.isImage, c.isFreezeFrame)
            if (!useExo) {
                exoPlayer.playWhenReady = false
                if (exoPlayer.isPlaying) exoPlayer.pause()
            } else {
                val key = "${c.uri}_${c.isFreezeFrame}_${c.isImage}"
                if (loadedVideoKey != key) {
                    loadedVideoKey = key
                    playerErrorBanner = null
                    exoPlayer.setMediaItem(MediaItem.fromUri(c.uri))
                    exoPlayer.prepare()
                }
                exoPlayer.playWhenReady = isPlaying
                if (!isPlaying) exoPlayer.pause()
                exoPlayer.seekTo(srcPos)
            }
        }
        val a = audioClips.firstOrNull { clamped in it.startTimelineMs..it.endTimelineMs }
        if (a != null) {
            val aKey = "${a.id}_${a.uri}"
            if (loadedAudioKey != aKey) {
                loadedAudioKey = aKey
                audioPlayer.setMediaItem(MediaItem.fromUri(a.uri))
                audioPlayer.prepare()
            }
            val localMs = (clamped - a.startTimelineMs).coerceAtLeast(0L)
            val audioSrc = (a.trimStartMs + (localMs * a.speed).toLong()).coerceIn(a.trimStartMs, a.trimEndMs)
            audioPlayer.playWhenReady = isPlaying && !audioTrackMuted
            if (!isPlaying || audioTrackMuted) audioPlayer.pause()
            audioPlayer.seekTo(audioSrc)
        } else {
            audioPlayer.playWhenReady = false
            if (audioPlayer.isPlaying) audioPlayer.pause()
        }
    }

    fun startOrPausePlayback() {
        if (isPlaying) {
            isPlaying = false
            exoPlayer.pause()
            audioPlayer.pause()
            val c = activeClip
            if (c != null && NexoraMediaSourceRouter.shouldRouteToExoPlayer(c.isImage, c.isFreezeFrame)) {
                val curSrc = exoPlayer.currentPosition.coerceIn(c.trimStartMs, c.trimEndMs)
                val exactLocal = ((curSrc - c.trimStartMs) / c.speed.coerceAtLeast(0.1f)).toLong()
                playheadMs = (activeClipStartMs + exactLocal).coerceIn(0L, totalDurationMs)
                exoPlayer.setSeekParameters(SeekParameters.EXACT)
                exoPlayer.seekTo(curSrc)
            }
        } else {
            if (playheadMs >= totalDurationMs - 50L) seekTimelineTo(0L)
            isPlaying = true
            if (activeClip?.let { NexoraMediaSourceRouter.shouldRouteToExoPlayer(it.isImage, it.isFreezeFrame) } == true) exoPlayer.play()
            if (activeAudioClip != null && !audioTrackMuted) audioPlayer.play()
        }
    }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) {
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
            audioPlayer.playWhenReady = false
            audioPlayer.pause()
        }
    }

    val latestClipsForPlay by rememberUpdatedState(clips)
    val latestAudioForPlay by rememberUpdatedState(audioClips)
    val latestActiveClipForPlay by rememberUpdatedState(activeClip)
    val latestActiveIdxForPlay by rememberUpdatedState(activeClipIndex)
    val latestPlayheadForPlay by rememberUpdatedState(playheadMs)
    val latestTotalDurForPlay by rememberUpdatedState(totalDurationMs)
    val latestAudioMutedForPlay by rememberUpdatedState(audioTrackMuted)
    val latestHideAudioForPlay by rememberUpdatedState(hideAudioTrack)
    val latestLoopPlay by rememberUpdatedState(loopPlayback)
    val latestLoopRange by rememberUpdatedState(loopRangeEnabled)
    val latestInMs by rememberUpdatedState(inPointMs)
    val latestOutMs by rememberUpdatedState(outPointMs)

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val curClips = latestClipsForPlay
            val curAudio = latestAudioForPlay
            val curPlayhead = latestPlayheadForPlay
            val curIdx = latestActiveIdxForPlay
            val c = latestActiveClipForPlay
            val curTotal = latestTotalDurForPlay
            val a = curAudio.firstOrNull { curPlayhead in it.startTimelineMs..it.endTimelineMs }
            val inP = latestInMs
            val outP = latestOutMs
            if (latestLoopRange && inP != null && outP != null && outP > inP && curPlayhead >= outP) {
                seekTimelineTo(inP)
                delay(33L)
                continue
            }

            if (a != null && !latestAudioMutedForPlay && !latestHideAudioForPlay && !a.muted) {
                val localA = (curPlayhead - a.startTimelineMs).coerceAtLeast(0L)
                audioPlayer.volume = NexoraAudioTrackEngine.computeEnvelopeVolume(a, localA)
                if (!audioPlayer.isPlaying) {
                    val srcA = (a.trimStartMs + (localA * a.speed).toLong()).coerceIn(a.trimStartMs, a.trimEndMs)
                    audioPlayer.seekTo(srcA)
                    audioPlayer.play()
                }
            } else if (audioPlayer.isPlaying) {
                audioPlayer.pause()
            }

            if (c != null) {
                if (c.isGap || !NexoraMediaSourceRouter.shouldRouteToExoPlayer(c.isImage, c.isFreezeFrame)) {
                    if (exoPlayer.isPlaying) exoPlayer.pause()
                    val nextMs = curPlayhead + 33L
                    val clipEnd = curClips.take(curIdx + 1).sumOf { it.timelineDurationMs }
                    if (nextMs >= clipEnd) {
                        val nextIdx = curIdx + 1
                        if (nextIdx < curClips.size) {
                            seekTimelineTo(clipEnd)
                            if (NexoraMediaSourceRouter.shouldRouteToExoPlayer(curClips[nextIdx].isImage, curClips[nextIdx].isFreezeFrame)) exoPlayer.play()
                        } else if (latestLoopPlay) {
                            seekTimelineTo(0L)
                            if (NexoraMediaSourceRouter.shouldRouteToExoPlayer(curClips.first().isImage, curClips.first().isFreezeFrame)) exoPlayer.play()
                        } else {
                            isPlaying = false; audioPlayer.pause(); seekTimelineTo(0L)
                        }
                    } else playheadMs = nextMs
                } else {
                    if (!exoPlayer.isPlaying) exoPlayer.play()
                    val srcPos = exoPlayer.currentPosition
                    if (srcPos >= c.trimEndMs - 35L && srcPos > 200L) {
                        val nextIdx = curIdx + 1
                        if (nextIdx < curClips.size) {
                            val nextStart = curClips.take(nextIdx).sumOf { it.timelineDurationMs }
                            // If next clip shares the exact same source URI & starts where we already are (e.g. post-Split), glide seamlessly!
                            val nextClip = curClips[nextIdx]
                            val seamlessSplit = nextClip.uri == c.uri &&
                                !nextClip.isImage && !nextClip.isFreezeFrame &&
                                kotlin.math.abs(nextClip.trimStartMs - srcPos) <= 120L &&
                                kotlin.math.abs(nextClip.speed - c.speed) < 0.01f
                            if (seamlessSplit) {
                                playheadMs = (nextStart + 1L).coerceIn(0L, curTotal)
                            } else {
                                seekTimelineTo(nextStart)
                                if (NexoraMediaSourceRouter.shouldRouteToExoPlayer(nextClip.isImage, nextClip.isFreezeFrame)) exoPlayer.play()
                            }
                        } else if (curPlayhead >= curTotal - 250L) {
                            // Only wrap/stop at TRUE end-of-timeline (never spuriously jump to 00:00 mid-playback!)
                            if (latestLoopPlay) {
                                seekTimelineTo(0L)
                                if (NexoraMediaSourceRouter.shouldRouteToExoPlayer(curClips.first().isImage, curClips.first().isFreezeFrame)) exoPlayer.play()
                            } else {
                                exoPlayer.pause(); audioPlayer.pause(); isPlaying = false; seekTimelineTo(0L)
                            }
                        }
                    } else {
                        val clipStart = curClips.take(curIdx).sumOf { it.timelineDurationMs }
                        val localMs = ((srcPos - c.trimStartMs).coerceAtLeast(0L) / c.speed).toLong()
                        playheadMs = (clipStart + localMs).coerceIn(0L, curTotal)
                    }
                }
            } else {
                if (exoPlayer.isPlaying) exoPlayer.pause()
                val nextMs = curPlayhead + 33L
                if (nextMs >= curTotal) {
                    if (latestLoopPlay) {
                        seekTimelineTo(0L)
                    } else {
                        isPlaying = false
                        audioPlayer.pause()
                        seekTimelineTo(0L)
                    }
                } else {
                    playheadMs = nextMs
                }
            }
            delay(33L)
        }
    }

    LaunchedEffect(activeRecorder != null) {
        if (activeRecorder != null) {
            voiceRecordSec = 0
            while (activeRecorder != null) { delay(1000L); voiceRecordSec++ }
        }
    }

    LaunchedEffect(playheadMs, isPlaying, timelineZoom) {
        if (!isUserScrubbing) {
            val targetPx = with(density) { ((playheadMs / 1000f) * pxPerSec).dp.toPx() }.roundToInt()
            if (isPlaying || kotlin.math.abs(timelineScroll.value - targetPx) > 1) {
                timelineScroll.scrollTo(targetPx.coerceIn(0, timelineScroll.maxValue))
            }
        }
    }

    LaunchedEffect(timelineScroll.isScrollInProgress, timelineScroll.value) {
        if (timelineScroll.isScrollInProgress) {
            isUserScrubbing = true
            if (isPlaying) { isPlaying = false; exoPlayer.pause(); audioPlayer.pause() }
            val dpVal = with(density) { timelineScroll.value.toDp().value }
            var targetMs = ((dpVal / pxPerSec) * 1000f).toLong().coerceIn(0L, totalDurationMs)
            if (magneticSnap) {
                val snapPoints = mutableListOf<Long>()
                var acc = 0L
                clips.forEach { snapPoints.add(acc); acc += it.timelineDurationMs; snapPoints.add(acc) }
                markers.forEach { snapPoints.add(it.timeMs) }
                audioClips.forEach { snapPoints.add(it.startTimelineMs); snapPoints.add(it.endTimelineMs) }
                textItems.forEach { snapPoints.add(it.startTimelineMs); snapPoints.add(it.endTimelineMs) }
                snapPoints.firstOrNull { abs(targetMs - it) < 90L }?.let { targetMs = it }
            }
            if (kotlin.math.abs(targetMs - playheadMs) >= 16L) {
                seekTimelineTo(targetMs)
            }
        } else isUserScrubbing = false
    }

    // Caches
    val thumbCache = remember { mutableStateMapOf<String, List<Bitmap>>() }
    LaunchedEffect(clips.map { "${it.uri}_${it.isImage}" }.distinct()) {
        clips.distinctBy { it.uri.toString() }.forEach { clip ->
            val key = clip.uri.toString()
            if (!thumbCache.containsKey(key)) {
                thumbCache[key] = withContext(Dispatchers.IO) { extractFilmstripThumbs(context, clip.uri, 6, clip.isImage) }
            }
        }
    }

    val mainImageBitmapCache = remember { mutableStateMapOf<String, Bitmap?>() }
    LaunchedEffect(clips.filter { it.isImage }.map { it.uri.toString() }.distinct()) {
        clips.filter { it.isImage }.distinctBy { it.uri.toString() }.forEach { clip ->
            val key = clip.uri.toString()
            if (!mainImageBitmapCache.containsKey(key)) {
                mainImageBitmapCache[key] = withContext(Dispatchers.IO) {
                    loadOverlayBitmap(context, clip.uri, isImage = true, maxSide = 1280)
                }
            }
        }
    }

    val waveformCache = remember { mutableStateMapOf<String, List<Float>>() }
    LaunchedEffect(audioClips.map { it.uri.toString() }.distinct()) {
        audioClips.map { it.uri }.distinct().forEach { uri ->
            val key = uri.toString()
            if (!waveformCache.containsKey(key)) {
                waveformCache[key] = withContext(Dispatchers.IO) { NexoraAudioTrackEngine.extractWaveform(context, uri, 72) }
            }
        }
    }

    val overlayBitmapCache = remember { mutableStateMapOf<String, Bitmap?>() }
    LaunchedEffect(overlayItems.map { "${it.uri}_${it.isImage}" }.distinct()) {
        overlayItems.distinctBy { it.uri.toString() }.forEach { ov ->
            val key = ov.uri.toString()
            if (!overlayBitmapCache.containsKey(key)) {
                overlayBitmapCache[key] = withContext(Dispatchers.IO) { loadOverlayBitmap(context, ov.uri, ov.isImage) }
            }
        }
    }

    // Pickers
    var replaceMode by remember { mutableStateOf(false) }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            val name = queryFileName(context, uri)
            val mime = NexoraMediaSourceRouter.resolveMimeType(context, uri, name)
            val isImg = NexoraMediaSourceRouter.isImageMedia(name, uri.toString(), mime.ifBlank { null })
            val dur = if (isImg) {
                NexoraMediaSourceRouter.DEFAULT_IMAGE_CLIP_DURATION_MS
            } else {
                NexoraMediaSourceRouter.defaultDurationForMediaMs(false, NexoraAudioTrackEngine.probeDurationMs(context, uri))
            }
            NexoraBugDetector.crumb("EDITOR:pickMain replace=$replaceMode isImage=$isImg ${NexoraMediaSourceRouter.safeUriBreadcrumb(uri, mime)}")
            pushUndo()
            if (replaceMode && selectedClipId != null) {
                clips = clips.map { prev ->
                    if (prev.id == selectedClipId) {
                        prev.copy(
                            uri = uri,
                            label = name,
                            sourceDurationMs = dur,
                            trimStartMs = 0L,
                            trimEndMs = dur,
                            isImage = isImg,
                            isFreezeFrame = false,
                            mimeType = mime,
                            keyframes = emptyList()
                        )
                    } else prev
                }
            } else {
                val added = EditorClip(uri = uri, label = name, sourceDurationMs = dur, isImage = isImg, mimeType = mime)
                clips = clips + added; clearAllSelection(); selectedClipId = added.id
            }
            playerErrorBanner = null
            replaceMode = false
        }
    }

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            val dur = NexoraAudioTrackEngine.probeDurationMs(context, uri)
            val name = queryFileName(context, uri)
            pushUndo()
            val added = EditorAudioClip(uri = uri, label = name, kind = AudioTrackKind.MUSIC, startTimelineMs = playheadMs, sourceDurationMs = dur)
            audioClips = audioClips + added; clearAllSelection(); selectedAudioClipId = added.id
        }
    }

    val overlayPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isImg = !mime.startsWith("video/")
            val name = queryFileName(context, uri)
            val dur = if (isImg) 3500L else NexoraAudioTrackEngine.probeDurationMs(context, uri).coerceAtMost(15000L)
            pushUndo()
            val added = EditorOverlayItem(uri = uri, label = name, isImage = isImg, startTimelineMs = playheadMs, durationMs = dur, rowIndex = overlayItems.size)
            overlayItems = overlayItems + added; clearAllSelection(); selectedOverlayId = added.id
        }
    }

    val srtImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val imported = NexoraSrtHelper.parseSrt(raw)
                if (imported.isEmpty()) {
                    Toast.makeText(context, "SRT file khali ya invalid hai", Toast.LENGTH_SHORT).show()
                } else {
                    pushUndo()
                    textItems = textItems + imported
                    Toast.makeText(context, "${imported.size} captions imported", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "SRT import error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val voiceCaptionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
        val spoken = matches?.firstOrNull()?.trim().orEmpty()
        if (spoken.isNotEmpty()) {
            val words = spoken.split(Regex("\\s+")).filter { it.isNotBlank() }
            val chunks = words.chunked(5).map { it.joinToString(" ") }
            pushUndo()
            var cursor = playheadMs.coerceAtLeast(0L)
            val added = chunks.map { line ->
                val dur = (line.length * 95L).coerceIn(1500L, 4200L)
                EditorTextItem(
                    text = line,
                    startTimelineMs = cursor,
                    durationMs = dur,
                    yNorm = 0.34f,
                    fontSizeSp = 20f
                ).also { cursor += dur }
            }
            textItems = textItems + added
            selectedTextId = added.firstOrNull()?.id
            Toast.makeText(context, "Added ${added.size} caption(s) from voice", Toast.LENGTH_SHORT).show()
        }
    }

    val srtExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        if (uri != null) {
            try {
                val srtText = NexoraSrtHelper.formatSrt(textItems)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(srtText) }
                Toast.makeText(context, "SRT exported (${textItems.size} captions)", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "SRT export error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val relinkPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val entry = pendingRelinkEntry
        if (uri != null && entry != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            pushUndo()
            when (entry.kind) {
                "Video" -> {
                    val relinkName = queryFileName(context, uri)
                    val relinkMime = NexoraMediaSourceRouter.resolveMimeType(context, uri, relinkName)
                    val relinkIsImg = NexoraMediaSourceRouter.isImageMedia(relinkName, uri.toString(), relinkMime.ifBlank { null })
                    clips = clips.map { if (it.id == entry.id) it.copy(uri = uri, label = relinkName, isImage = relinkIsImg, mimeType = relinkMime) else it }
                    playerErrorBanner = null
                }
                "Audio" -> audioClips = audioClips.map { if (it.id == entry.id) it.copy(uri = uri) else it }
                "Overlay" -> overlayItems = overlayItems.map { if (it.id == entry.id) it.copy(uri = uri) else it }
            }
            Toast.makeText(context, "${entry.kind} relinked!", Toast.LENGTH_SHORT).show()
        }
        pendingRelinkEntry = null
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            NexoraAudioTrackEngine.startVoiceoverRecorder(context)?.let { activeRecorder = it; voiceRecordStartPlayhead = playheadMs }
        } else Toast.makeText(context, "Mic permission required", Toast.LENGTH_SHORT).show()
    }

    fun toggleVoiceoverRecording() {
        val currentRec = activeRecorder
        if (currentRec != null) {
            try { currentRec.first.stop() } catch (_: Exception) {}
            try { currentRec.first.release() } catch (_: Exception) {}
            activeRecorder = null
            val outFile = currentRec.second
            if (outFile.exists() && outFile.length() > 512L) {
                val uri = Uri.fromFile(outFile)
                val dur = NexoraAudioTrackEngine.probeDurationMs(context, uri)
                pushUndo()
                val vo = EditorAudioClip(uri = uri, label = "Voiceover", kind = AudioTrackKind.VOICEOVER, startTimelineMs = voiceRecordStartPlayhead, sourceDurationMs = dur)
                audioClips = audioClips + vo; clearAllSelection(); selectedAudioClipId = vo.id
            }
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) NexoraAudioTrackEngine.startVoiceoverRecorder(context)?.let { activeRecorder = it; voiceRecordStartPlayhead = playheadMs }
            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun addNewText() {
        pushUndo()
        val item = EditorTextItem(text = "NEXORA", startTimelineMs = playheadMs, durationMs = 3000L)
        textItems = textItems + item; clearAllSelection(); selectedTextId = item.id; activeSheet = EditorSubSheet.TEXT_EDITOR
    }

    fun splitVideoClip() = NexoraBugDetector.guard(
        context = context,
        category = "SPLIT",
        action = "splitVideoClip",
        extraState = "clips=${clips.size}, playhead=$playheadMs"
    ) {
        val (idx, srcPos) = clipAtTimelineMs(playheadMs)
        val target = clips.getOrNull(idx) ?: return@guard
        if (target.isFreezeFrame || srcPos - target.trimStartMs < 250L || target.trimEndMs - srcPos < 250L) {
            Toast.makeText(context, "Playhead ko clip ke beech mein rakho", Toast.LENGTH_SHORT).show()
            return@guard
        }
        pushUndo()
        val wasPlaying = isPlaying
        val clipStart = clips.take(idx).sumOf { it.timelineDurationMs }
        val exactSrc = if (!wasPlaying && NexoraMediaSourceRouter.shouldRouteToExoPlayer(target.isImage, target.isFreezeFrame) &&
            exoPlayer.currentPosition in (target.trimStartMs + 250L)..(target.trimEndMs - 250L)
        ) {
            exoPlayer.currentPosition
        } else {
            srcPos
        }
        val left = target.copy(trimEndMs = exactSrc)
        val right = target.copy(id = UUID.randomUUID().toString(), trimStartMs = exactSrc, keyframes = emptyList())
        clipProExtrasMap[target.id]?.let { clipProExtrasMap[right.id] = it }
        clipComboAnimMap[target.id]?.let { clipComboAnimMap[right.id] = it }
        clipStabilizeMap[target.id]?.let { clipStabilizeMap[right.id] = it }
        val m = clips.toMutableList(); m[idx] = left; m.add(idx + 1, right)
        val totalAfter = m.sumOf { it.timelineDurationMs }
        val rawBoundary = clipStart + ((exactSrc - target.trimStartMs) / target.speed.coerceAtLeast(0.1f)).toLong()
        val newPlayhead = (if (wasPlaying) rawBoundary + 2L else rawBoundary).coerceIn(0L, totalAfter)
        clips = m; selectedClipId = right.id; playheadMs = newPlayhead
        if (NexoraMediaSourceRouter.shouldRouteToExoPlayer(target.isImage, target.isFreezeFrame)) {
            if (wasPlaying) {
                // Keep playing seamlessly across the split point without flushing ExoPlayer
                isPlaying = true
                exoPlayer.playWhenReady = true
                if (!exoPlayer.isPlaying) exoPlayer.play()
            } else {
                exoPlayer.setSeekParameters(SeekParameters.EXACT)
                exoPlayer.seekTo(exactSrc)
            }
        }
    }

    fun freezeCurrentFrame() {
        val (idx, srcPos) = clipAtTimelineMs(playheadMs)
        val target = clips.getOrNull(idx) ?: return
        if (target.isImage) {
            Toast.makeText(context, "Image clip is already a still frame", Toast.LENGTH_SHORT).show()
            return
        }
        pushUndo()
        val freezeClip = target.copy(id = UUID.randomUUID().toString(), label = "Freeze", isFreezeFrame = true, freezeAtMs = srcPos, freezeDurationMs = 3000L, muted = true, keyframes = emptyList())
        val m = clips.toMutableList()
        if (!target.isFreezeFrame && srcPos - target.trimStartMs > 250L && target.trimEndMs - srcPos > 250L) {
            val rightClip = target.copy(id = UUID.randomUUID().toString(), trimStartMs = srcPos, keyframes = emptyList())
            clipProExtrasMap[target.id]?.let { clipProExtrasMap[rightClip.id] = it }
            clipComboAnimMap[target.id]?.let { clipComboAnimMap[rightClip.id] = it }
            clipStabilizeMap[target.id]?.let { clipStabilizeMap[rightClip.id] = it }
            m[idx] = target.copy(trimEndMs = srcPos); m.add(idx + 1, freezeClip); m.add(idx + 2, rightClip)
        } else m.add(idx + 1, freezeClip)
        clips = m; selectedClipId = freezeClip.id
    }

    fun extractAudioFromSelectedVideo(unlink: Boolean) {
        val idx = clips.indexOfFirst { it.id == selectedClipId }.takeIf { it >= 0 } ?: activeClipIndex
        val c = clips.getOrNull(idx) ?: return
        if (c.isImage || c.isFreezeFrame) {
            Toast.makeText(context, "Image/freeze clip me audio track nahi hota", Toast.LENGTH_SHORT).show()
            return
        }
        val existingLinked = audioClips.filter { it.linkedVideoClipId == c.id }
        if (unlink) {
            if (existingLinked.isNotEmpty()) {
                pushUndo()
                audioClips = audioClips.map { if (it.linkedVideoClipId == c.id) it.copy(linkedVideoClipId = null) else it }
                Toast.makeText(context, "Audio unlinked from video clip", Toast.LENGTH_SHORT).show()
                return
            }
        } else if (existingLinked.isNotEmpty()) {
            clearAllSelection()
            selectedAudioClipId = existingLinked.first().id
            Toast.makeText(context, "Audio already extracted — selected existing track", Toast.LENGTH_SHORT).show()
            return
        }
        val startMs = clips.take(idx).sumOf { it.timelineDurationMs }
        pushUndo()
        clips = clips.map { if (it.id == c.id) it.copy(muted = true) else it }
        val extracted = EditorAudioClip(uri = c.uri, label = c.label, kind = AudioTrackKind.EXTRACTED, startTimelineMs = startMs, sourceDurationMs = c.sourceDurationMs, trimStartMs = c.trimStartMs, trimEndMs = c.trimEndMs, speed = c.speed.coerceIn(0.5f, 2f), linkedVideoClipId = if (unlink) null else c.id)
        audioClips = audioClips + extracted; clearAllSelection(); selectedAudioClipId = extracted.id
    }

    fun runOfflineAutoCut() {
        val target = selectedClip ?: activeClip ?: return
        if (target.isFreezeFrame || target.isImage) {
            Toast.makeText(context, "Image/freeze frame pe AutoCut nahi chalega", Toast.LENGTH_SHORT).show()
            return
        }
        scope.launch {
            val wf = waveformCache[target.uri.toString()] ?: withContext(Dispatchers.IO) {
                NexoraAudioTrackEngine.extractWaveform(context, target.uri, 96)
            }.also { waveformCache[target.uri.toString()] = it }

            val cuts = NexoraOfflineAutoCut.computeSplitPointsMs(
                waveform = wf,
                clipDurationMs = target.timelineDurationMs,
                threshold = 0.68f,
                minSegmentMs = 1000L
            )
            if (cuts.isEmpty()) {
                Toast.makeText(
                    context,
                    if (wf.isEmpty()) "Waveform unavailable — audio track unreadable" else "Clear beats nahi mile — clip normal hai",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                pushUndo()
                val replaced = NexoraOfflineAutoCut.splitClipAtPoints(target, cuts)
                clips = clips.flatMap { if (it.id == target.id) replaced else listOf(it) }
                selectedClipId = replaced.firstOrNull()?.id
                Toast.makeText(context, "AutoCut done: ${replaced.size} clips", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun splitSelectedAudio() {
        if (audioTrackLocked || lockAudioTrack) {
            showInstantToast("Audio track locked")
            return
        }
        val a = selectedAudio ?: return
        val localMs = playheadMs - a.startTimelineMs
        if (localMs < 250L || a.timelineDurationMs - localMs < 250L) {
            showInstantToast("Move playhead inside audio clip to split")
            return
        }
        val splitSrc = (a.trimStartMs + (localMs * a.speed).toLong()).coerceIn(a.trimStartMs + 200L, a.trimEndMs - 200L)
        val leftBeats = a.beatMarkersMs.filter { it < localMs }
        val rightBeats = a.beatMarkersMs.filter { it >= localMs }.map { it - localMs }
        pushUndo()
        val idx = audioClips.indexOfFirst { it.id == a.id }
        val m = audioClips.toMutableList()
        m[idx] = a.copy(trimEndMs = splitSrc, beatMarkersMs = leftBeats)
        val right = a.copy(
            id = UUID.randomUUID().toString(),
            startTimelineMs = playheadMs,
            trimStartMs = splitSrc,
            linkedVideoClipId = null,
            beatMarkersMs = rightBeats
        )
        m.add(idx + 1, right)
        audioClips = m
        selectedAudioClipId = right.id
        showInstantToast("Audio split")
    }

    fun jumpEditPoint(next: Boolean) {
        val pts = mutableListOf(0L)
        var acc = 0L
        clips.forEach { acc += it.timelineDurationMs; pts.add(acc) }
        markers.forEach { pts.add(it.timeMs) }
        val sorted = pts.distinct().sorted()
        val target = if (next) sorted.firstOrNull { it > playheadMs + 50L } ?: totalDurationMs
        else sorted.lastOrNull { it < playheadMs - 50L } ?: 0L
        seekTimelineTo(target)
    }

    val obsidian = NexoraTheme.BgObsidian
    val surface = NexoraTheme.SurfaceCard
    val cyan = NexoraTheme.AccentCyan
    val purple = Color(0xFF8B5CF6)
    val orange = Color(0xFFF97316)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(obsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // === 1. TOP BAR (Extracted for 64KB limit) ===
        if (!isFullscreen) {
            NexoraEditorTopBar(
                initialLabel = initialLabel,
                exportRes = exportRes,
                exportFps = exportFps,
                purple = purple,
                cyan = cyan,
                onClose = onClose,
                onToggleExportSettings = {
                    activeProToolTab = null
                    activeBatchBTab = null
                    activeParitySheet = if (activeParitySheet == "ExportSettings") null else "ExportSettings"
                },
                onOpenGemini = { showGeminiChatDialog = true },
                onOpenCatalog = { showProCatalogDialog = true },
                onExportClick = {
                    if (isPlaying) startOrPausePlayback()
                    showExportDialog = true
                    exportPercent = 0
                    exportStatus = "Starting export..."
                    exportResult = null
                    exportJob?.cancel()
                    exportJob = scope.launch {
                        val res = NexoraEditorExportEngine.exportProject(
                            context = context,
                            clips = clips,
                            audioClips = audioClips,
                            textItems = textItems,
                            effectItems = effectItems,
                            overlayItems = overlayItems,
                            mainTrackMuted = mainTrackMuted || audioTrackSolo,
                            audioTrackMuted = audioTrackMuted,
                            aspect = aspect,
                            canvasBg = canvasBg,
                            exportRes = exportRes,
                            exportFps = exportFps,
                            bitrateMbps = exportBitrateMbps,
                            opticalFlow = opticalFlowOn,
                            useHevc = useHevcExport,
                            clipExtras = clipProExtrasMap.toMap(),
                            stickers = stickerItems,
                            drawStrokes = drawStrokes,
                            clipCombos = clipComboAnimMap.toMap(),
                            onProgress = { pct, msg ->
                                exportPercent = pct
                                exportStatus = msg
                            }
                        )
                        exportResult = res
                        if (!res.success) {
                            NexoraBugDetector.report(
                                context = context,
                                category = "EXPORT",
                                action = "exportProject",
                                reason = res.message,
                                extraState = "clips=${clips.size}, res=$exportRes, fps=$exportFps, audio=${audioClips.size}, fx=${effectItems.size}"
                            )
                        }
                    }
                }
            )
        }

        // === 2. LIVE PREVIEW CANVAS (Extracted for 64KB limit) ===
        NexoraPreviewSection(
            isFullscreen = isFullscreen,
            aspect = aspect,
            cyan = cyan,
            selectedClipId = selectedClipId,
            activeLocalClipMs = activeLocalClipMs,
            playheadMs = playheadMs,
            clips = clips,
            activeClip = activeClip,
            evaluatedTransform = evaluatedTransform,
            thumbCache = thumbCache,
            canvasBg = canvasBg,
            exoPlayer = exoPlayer,
            activeMainImageBitmap = activeClip?.takeIf { it.isImage }?.let { mainImageBitmapCache[it.uri.toString()] },
            mainImageLoaded = activeClip?.let { !it.isImage || mainImageBitmapCache.containsKey(it.uri.toString()) } ?: true,
            playerErrorBanner = playerErrorBanner,
            onDismissPlayerError = { playerErrorBanner = null },
            clipProExtrasMap = clipProExtrasMap,
            clipComboAnimMap = clipComboAnimMap,
            clipStabilizeMap = clipStabilizeMap,
            primaryMediaWidth = primaryMediaAspect.first,
            primaryMediaHeight = primaryMediaAspect.second,
            primaryMediaRotationDeg = primaryMediaAspect.third,
            hideVideoTrack = hideVideoTrack,
            hideOverlayTrack = hideOverlayTrack,
            hideFxTrack = hideFxTrack,
            hideTextTrack = hideTextTrack,
            overlayItems = overlayItems,
            overlayBitmapCache = overlayBitmapCache,
            selectedOverlayId = selectedOverlayId,
            effectItems = effectItems,
            textItems = textItems,
            selectedTextId = selectedTextId,
            stickerItems = stickerItems,
            drawStrokes = drawStrokes,
            drawModeEnabled = activeBatchBTab == "Draw",
            drawBrushColor = drawBrushColor,
            drawBrushWidth = drawBrushWidth,
            showMaskGuide = activeProToolTab == "Mask",
            onExitFullscreen = { isFullscreen = false },
            onClearAllSelection = { clearAllSelection() },
            onClips = { clips = it },
            onSelectOverlay = { id -> clearAllSelection(); selectedOverlayId = id },
            onOverlayItems = { overlayItems = it },
            onSelectText = { id -> clearAllSelection(); selectedTextId = id },
            onTextItems = { textItems = it },
            onStickerItems = { stickerItems = it },
            onAddStroke = { st -> drawStrokes = drawStrokes + st }
        )

        // === 3. MID TRANSPORT BAR ===
        if (!isFullscreen) {
            NexoraEditorTransportBar(
                context = context,
                cyan = cyan,
                playheadMs = playheadMs,
                totalDurationMs = totalDurationMs,
                isPlaying = isPlaying,
                selectedClipId = selectedClipId,
                selectedClip = selectedClip,
                clips = clips,
                magneticSnap = magneticSnap,
                canUndo = remember(historyTick) { history.canUndo },
                canRedo = remember(historyTick) { history.canRedo },
                onFullscreen = { isFullscreen = true },
                onJumpPrev = { jumpEditPoint(false) },
                onJumpNext = { jumpEditPoint(true) },
                onStepFramePrev = { seekTimelineTo(NexoraFrameTimebase.stepFrameMs(playheadMs, exportFps, -1, totalDurationMs)) },
                onStepFrameNext = { seekTimelineTo(NexoraFrameTimebase.stepFrameMs(playheadMs, exportFps, 1, totalDurationMs)) },
                onPlayPause = { startOrPausePlayback() },
                onToggleSnap = { magneticSnap = !magneticSnap },
                onPushUndo = { pushUndo() },
                onClips = { clips = it },
                onUndo = {
                    history.undo(currentSnapshot())?.let { st ->
                        clips = st.clips; audioClips = st.audioClips; textItems = st.textItems
                        effectItems = st.effectItems; overlayItems = st.overlayItems; markers = st.markers
                        selectedClipId = st.selectedClipId; selectedAudioClipId = st.selectedAudioClipId
                        selectedTextId = st.selectedTextId; selectedEffectId = st.selectedEffectId; selectedOverlayId = st.selectedOverlayId
                        mainTrackMuted = st.mainTrackMuted; audioTrackMuted = st.audioTrackMuted; audioTrackSolo = st.audioTrackSolo
                        aspect = st.aspect; canvasBg = st.canvasBg
                        restoreProFxSnapshot(st.proFxByClipId)
                        historyTick++
                    }
                },
                onRedo = {
                    history.redo(currentSnapshot())?.let { st ->
                        clips = st.clips; audioClips = st.audioClips; textItems = st.textItems
                        effectItems = st.effectItems; overlayItems = st.overlayItems; markers = st.markers
                        selectedClipId = st.selectedClipId; selectedAudioClipId = st.selectedAudioClipId
                        selectedTextId = st.selectedTextId; selectedEffectId = st.selectedEffectId; selectedOverlayId = st.selectedOverlayId
                        mainTrackMuted = st.mainTrackMuted; audioTrackMuted = st.audioTrackMuted; audioTrackSolo = st.audioTrackSolo
                        aspect = st.aspect; canvasBg = st.canvasBg
                        restoreProFxSnapshot(st.proFxByClipId)
                        historyTick++
                    }
                }
            )

            // === 4. CANONICAL MULTI-TRACK PRO NLE TIMELINE (TASK-0016) ===
            com.acf.standalone.v9.timeline.NexoraProTimelineWorkspace(
                context = context,
                surface = surface,
                purple = purple,
                orange = orange,
                projectFps = exportFps,
                timelineZoom = timelineZoom,
                timelineScroll = timelineScroll,
                timelineVScroll = timelineVScroll,
                pxPerSec = pxPerSec,
                totalTimelineDp = totalTimelineDp,
                totalDurationMs = totalDurationMs,
                playheadMs = playheadMs,
                mainTrackMuted = mainTrackMuted,
                audioTrackMuted = audioTrackMuted,
                audioTrackSolo = audioTrackSolo,
                audioTrackLocked = audioTrackLocked,
                loopRangeEnabled = loopRangeEnabled,
                inPointMs = inPointMs,
                outPointMs = outPointMs,
                clips = clips,
                activeClip = activeClip,
                selectedClipId = selectedClipId,
                audioClips = audioClips,
                selectedAudioClipId = selectedAudioClipId,
                textItems = textItems,
                selectedTextId = selectedTextId,
                effectItems = effectItems,
                selectedEffectId = selectedEffectId,
                overlayItems = overlayItems,
                selectedOverlayId = selectedOverlayId,
                markers = markers,
                thumbCache = thumbCache,
                waveformCache = waveformCache,
                onTimelineZoom = { timelineZoom = it },
                onSeekTimelineTo = { seekTimelineTo(it) },
                onPushUndo = { pushUndo() },
                onClearAllSelection = { clearAllSelection() },
                onToggleMainMute = { pushUndo(); mainTrackMuted = !mainTrackMuted },
                onCaptureCover = {
                    val c = activeClip ?: return@NexoraProTimelineWorkspace
                    val (_, srcPos) = clipAtTimelineMs(playheadMs)
                    coverPreview = extractSingleFrame(context, c.uri, srcPos, c.isImage)
                },
                onClips = { if (!lockVideoTrack) clips = it else Toast.makeText(context, "Video track locked 🔒", Toast.LENGTH_SHORT).show() },
                onSelectedClipId = { selectedClipId = it },
                onOpenTransition = { idx -> clearAllSelection(); transitionClipIndex = idx; activeSheet = EditorSubSheet.TRANSITION_PICKER },
                onAddVideo = { replaceMode = false; videoPicker.launch(arrayOf("video/*")) },
                onToggleAudioMute = { pushUndo(); audioTrackMuted = !audioTrackMuted },
                onToggleAudioSolo = { pushUndo(); audioTrackSolo = !audioTrackSolo },
                onToggleAudioLock = {
                    val next = !(audioTrackLocked || lockAudioTrack)
                    audioTrackLocked = next
                    trackMetas = trackMetas.map { if (it.id == "audio_main") it.copy(locked = next) else it }
                },
                onAddAudio = { audioPicker.launch(arrayOf("audio/*")) },
                onAudioClips = { audioClips = it },
                onSelectedAudioClipId = { selectedAudioClipId = it },
                onAddText = { addNewText() },
                onTextItems = { if (!lockTextTrack) textItems = it else Toast.makeText(context, "Text track locked 🔒", Toast.LENGTH_SHORT).show() },
                onSelectedTextId = { selectedTextId = it },
                onAddEffect = { clearAllSelection(); activeSheet = EditorSubSheet.EFFECT_PICKER },
                onEffectItems = { if (!lockFxTrack) effectItems = it else Toast.makeText(context, "Effects track locked 🔒", Toast.LENGTH_SHORT).show() },
                onSelectedEffectId = { selectedEffectId = it },
                onAddOverlay = { overlayPicker.launch(arrayOf("image/*", "video/*")) },
                onOverlayItems = { if (!lockOverlayTrack) overlayItems = it else Toast.makeText(context, "Overlay track locked 🔒", Toast.LENGTH_SHORT).show() },
                onSelectedOverlayId = { selectedOverlayId = it },
                onInPointChange = { inPointMs = it },
                onOutPointChange = { outPointMs = it },
                onToggleLoopRange = {
                    if (inPointMs == null || outPointMs == null || outPointMs!! <= inPointMs!!) {
                        Toast.makeText(context, "Set valid [I and O] points first", Toast.LENGTH_SHORT).show()
                    } else {
                        loopRangeEnabled = !loopRangeEnabled
                        Toast.makeText(context, if (loopRangeEnabled) "Range Loop ON" else "Range Loop OFF", Toast.LENGTH_SHORT).show()
                    }
                }
            )

            // === 5. INLINE ADJUSTMENT SHEETS (Extracted for 64KB bytecode limit) ===
            NexoraEditorInlineSheets(
                context = context,
                cyan = cyan,
                purple = purple,
                activeSheet = activeSheet,
                adjustInitialTab = adjustInitialTab,
                activeProToolTab = activeProToolTab,
                activeBatchBTab = activeBatchBTab,
                activeParitySheet = activeParitySheet,
                clips = clips,
                audioClips = audioClips,
                textItems = textItems,
                effectItems = effectItems,
                overlayItems = overlayItems,
                markers = markers,
                selectedClip = selectedClip,
                selectedClipId = selectedClipId,
                activeClip = activeClip,
                activeClipIndex = activeClipIndex,
                activeClipStartMs = activeClipStartMs,
                activeLocalClipMs = activeLocalClipMs,
                selectedAudio = selectedAudio,
                selectedText = selectedText,
                selectedEffect = selectedEffect,
                selectedOverlay = selectedOverlay,
                transitionClipIndex = transitionClipIndex,
                playheadMs = playheadMs,
                totalVideoMs = totalVideoMs,
                aspect = aspect,
                canvasBg = canvasBg,
                exportRes = exportRes,
                exportFps = exportFps,
                exportBitrateMbps = exportBitrateMbps,
                opticalFlowOn = opticalFlowOn,
                useHevcExport = useHevcExport,
                beatsAutoGen = beatsAutoGen,
                beatsIntensity = beatsIntensity,
                customBeatsMs = customBeatsMs,
                isRecordingVoice = activeRecorder != null,
                voiceRecordSec = voiceRecordSec,
                trackMetas = trackMetas,
                drawBrushColor = drawBrushColor,
                drawBrushWidth = drawBrushWidth,
                waveformCache = waveformCache,
                clipProExtrasMap = clipProExtrasMap,
                clipComboAnimMap = clipComboAnimMap,
                clipStabilizeMap = clipStabilizeMap,
                onPushUndo = { pushUndo() },
                onActiveSheet = {
                    activeSheet = it
                    if (it != EditorSubSheet.NONE) {
                        activeProToolTab = null
                        activeBatchBTab = null
                        activeParitySheet = null
                    }
                },
                onActiveProToolTab = {
                    activeProToolTab = it
                    if (it != null) {
                        activeSheet = EditorSubSheet.NONE
                        activeBatchBTab = null
                        activeParitySheet = null
                    }
                },
                onActiveBatchBTab = {
                    activeBatchBTab = it
                    if (it != null) {
                        activeSheet = EditorSubSheet.NONE
                        activeProToolTab = null
                        activeParitySheet = null
                    }
                },
                onActiveParitySheet = {
                    activeParitySheet = it
                    if (it != null) {
                        activeSheet = EditorSubSheet.NONE
                        activeProToolTab = null
                        activeBatchBTab = null
                    }
                },
                onClips = { clips = it },
                onAudioClips = { audioClips = it },
                onTextItems = { textItems = it },
                onEffectItems = { effectItems = it },
                onOverlayItems = { overlayItems = it },
                onMarkers = { markers = it },
                onSelectedClipId = { selectedClipId = it },
                onSelectedEffectId = { selectedEffectId = it },
                onAspect = { aspect = it },
                onCanvasBg = { canvasBg = it },
                onExportRes = { exportRes = it },
                onExportFps = { exportFps = it },
                onExportBitrateMbps = { exportBitrateMbps = it },
                onOpticalFlowOn = { opticalFlowOn = it },
                onUseHevcExport = { useHevcExport = it },
                onBeatsAutoGen = { beatsAutoGen = it },
                onBeatsIntensity = { beatsIntensity = it },
                onCustomBeatsMs = { customBeatsMs = it },
                onTrackMetas = { trackMetas = it },
                onAddSticker = { glyph ->
                    stickerItems = stickerItems + NexoraStickerItem(glyph = glyph, startTimelineMs = playheadMs)
                    Toast.makeText(context, "Sticker added (drag on preview)", Toast.LENGTH_SHORT).show()
                },
                onDrawBrushColor = { drawBrushColor = it },
                onDrawBrushWidth = { drawBrushWidth = it },
                onUndoStroke = { if (drawStrokes.isNotEmpty()) drawStrokes = drawStrokes.dropLast(1) },
                onClearStrokes = { drawStrokes = emptyList() },
                onSeekTimelineTo = { seekTimelineTo(it) },
                onToggleRecordVoice = { toggleVoiceoverRecording() },
                onExtractAudio = { unlink -> extractAudioFromSelectedVideo(unlink = unlink) },
                onRunAutoBeats = { target, wDur ->
                    scope.launch {
                        val w = waveformCache[target.uri.toString()] ?: withContext(Dispatchers.IO) {
                            NexoraAudioTrackEngine.extractWaveform(context, target.uri, 72)
                        }.also { waveformCache[target.uri.toString()] = it }
                        if (w.isEmpty()) {
                            Toast.makeText(context, "Waveform unavailable for beat detection", Toast.LENGTH_SHORT).show()
                        } else {
                            val thr = (0.92f - beatsIntensity * 0.45f).coerceIn(0.4f, 0.92f)
                            customBeatsMs = NexoraAudioTrackEngine.detectBeatsMs(w, wDur, thr)
                        }
                    }
                },
                activeProFxId = (selectedClip ?: activeClip)?.let { clipProExtrasMap[it.id]?.proFxId }.orEmpty(),
                onApplyProFx = { fx ->
                    val idx = clips.indexOfFirst { it.id == selectedClipId }.takeIf { it >= 0 } ?: activeClipIndex
                    val target = clips.getOrNull(idx)
                    if (target != null) {
                        pushUndo()
                        val cur = clipProExtrasMap[target.id] ?: ClipProExtras()
                        // Mutual exclusion: clear timeline FX selection so only ONE effect is highlighted/active at a time
                        if (fx.id == "fx_clear_silent") {
                            clipProExtrasMap[target.id] = cur.copy(proFxId = "")
                        } else if (fx.id == "fx_reset") {
                            selectedEffectId = null
                            clipProExtrasMap[target.id] = cur.copy(proFxId = "")
                            effectItems = effectItems.filterNot { playheadMs in it.startTimelineMs..it.endTimelineMs }
                            clips = clips.map { if (it.id == target.id) it.copy(scale = 1f, offsetX = 0f, offsetY = 0f, rotationDeg = 0f) else it }
                            showInstantToast("FX & Transform reset")
                        } else {
                            selectedEffectId = null
                            clipProExtrasMap[target.id] = cur.copy(proFxId = fx.id)
                            effectItems = effectItems.filterNot { playheadMs in it.startTimelineMs..it.endTimelineMs }
                            showInstantToast("FX: ${fx.label}")
                        }
                    } else {
                        showInstantToast("Select a clip first")
                    }
                },
                onOpenProCatalog = { showProCatalogDialog = true }
            )

            // === 6. CAPCUT-EXACT CONTEXT-SWITCHING TOOLBAR ===
            val toolbarMode = when {
                activeSheet == EditorSubSheet.EFFECT_PICKER -> CapCutToolbarTab.ROOT
                selectedEffectId != null -> CapCutToolbarTab.EFFECT_SELECTED
                selectedOverlayId != null -> CapCutToolbarTab.OVERLAY
                selectedAudioClipId != null -> CapCutToolbarTab.AUDIO
                selectedTextId != null -> CapCutToolbarTab.TEXT
                selectedClipId != null -> CapCutToolbarTab.VIDEO
                manualToolbarTab != null -> manualToolbarTab!!
                else -> CapCutToolbarTab.ROOT
            }
            NexoraCapCutToolbar(
                mode = toolbarMode,
                onBack = {
                    manualToolbarTab = null
                    clearAllSelection()
                },
                onAction = { label ->
                    when (label) {
                        "Edit" -> {
                            if (selectedClipId == null && activeClip != null) selectedClipId = activeClip.id
                            manualToolbarTab = CapCutToolbarTab.VIDEO
                        }
                        "Audio", "Sounds" -> audioPicker.launch(arrayOf("audio/*"))
                        "Text" -> manualToolbarTab = CapCutToolbarTab.TEXT
                        "Add text" -> addNewText()
                        "Edit text" -> {
                            if (selectedTextId != null) activeSheet = EditorSubSheet.TEXT_EDITOR
                            else addNewText()
                        }
                        "Style" -> {
                            if (selectedTextId != null) activeSheet = EditorSubSheet.TEXT_STYLE
                            else Toast.makeText(context, "Select a text layer first", Toast.LENGTH_SHORT).show()
                        }
                        "Text Anim" -> {
                            if (selectedTextId != null) activeSheet = EditorSubSheet.TEXT_ANIM
                            else Toast.makeText(context, "Select a text layer first", Toast.LENGTH_SHORT).show()
                        }
                        "Markers" -> activeSheet = EditorSubSheet.MARKERS
                        "Graphs" -> {
                            if (selectedClipId == null && activeClip != null) selectedClipId = activeClip.id
                            if (selectedClipId != null || activeClip != null) {
                                activeSheet = EditorSubSheet.KEYFRAME_CURVE
                            } else {
                                Toast.makeText(context, "Select a video clip first", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "Effects", "Video effects" -> {
                            activeSheet = EditorSubSheet.EFFECT_PICKER
                        }
                        "Overlay", "Add overlay" -> overlayPicker.launch(arrayOf("image/*", "video/*"))
                        "Captions", "Transcript" -> manualToolbarTab = CapCutToolbarTab.CAPTIONS
                        "Import" -> srtImportLauncher.launch(arrayOf("*/*"))
                        "Enter captions" -> {
                            addNewText()
                            Toast.makeText(context, "Caption layer added — edit text", Toast.LENGTH_SHORT).show()
                        }
                        "Voice Caption" -> {
                            try {
                                val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                    putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speak caption (Hindi / English)...")
                                }
                                voiceCaptionLauncher.launch(intent)
                            } catch (_: Exception) {
                                Toast.makeText(context, "Voice recognition unavailable — use Enter captions or Import SRT", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "Cutout BG", "Remove BG" -> {
                            val target = selectedClip ?: activeClip
                            if (target == null || target.isGap) {
                                Toast.makeText(context, "Select a video or photo clip first", Toast.LENGTH_SHORT).show()
                            } else {
                                showCutoutStyleDialog = true
                            }
                        }
                        "AI Helper", "AI emojis", "AI writer" -> {
                            showGeminiChatDialog = true
                        }
                        "Trim" -> {
                            val target = selectedClip ?: activeClip
                            if (target != null && !target.isFreezeFrame && !target.locked) {
                                selectedClipId = target.id
                                Toast.makeText(context, "Drag white clip edges to trim", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Select an unlocked clip to trim", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "Video quality" -> { pushUndo(); adjustInitialTab = "Video quality"; activeSheet = EditorSubSheet.FILTERS_ADJUST }
                        "Isolate voice", "Enhance voice", "Reduce noise" -> {
                            val tid = selectedClipId ?: activeClip?.id
                            if (tid != null) {
                                pushUndo()
                                val cur = clipProExtrasMap[tid] ?: ClipProExtras()
                                val updated = if (label == "Reduce noise") cur.copy(reduceNoise = !cur.reduceNoise)
                                              else cur.copy(enhanceVoice = !cur.enhanceVoice)
                                clipProExtrasMap[tid] = updated
                                val stateTxt = if (label == "Reduce noise") updated.reduceNoise else updated.enhanceVoice
                                Toast.makeText(context, "$label: ${if (stateTxt) "ON" else "OFF"}", Toast.LENGTH_SHORT).show()
                            } else {
                                activeBatchBTab = null; activeParitySheet = null
                                activeProToolTab = if (activeProToolTab == "EQ & Voice") null else "EQ & Voice"
                            }
                        }
                        "Maintrack" -> {
                            val ov = selectedOverlay
                            if (ov == null) {
                                showInstantToast("Select an overlay first")
                            } else if (lockVideoTrack || lockOverlayTrack) {
                                showInstantToast("Unlock Video & Overlay tracks first")
                            } else {
                                pushUndo()
                                val ovMime = if (ov.isImage) NexoraMediaSourceRouter.resolveImageMimeType(ov.label, ov.uri.toString(), null)
                                else NexoraMediaSourceRouter.resolveMimeType(context, ov.uri, ov.label)
                                val srcDur = if (ov.isImage) {
                                    ov.durationMs.coerceAtLeast(1000L)
                                } else {
                                    val probed = NexoraAudioTrackEngine.probeDurationMs(context, ov.uri)
                                    maxOf(probed, ov.trimStartMs + ov.durationMs, 1000L)
                                }
                                val endTrim = if (ov.isImage) {
                                    ov.durationMs.coerceAtLeast(1000L)
                                } else {
                                    val rawEnd = if (ov.trimEndMs > ov.trimStartMs) ov.trimEndMs else ov.trimStartMs + ov.durationMs
                                    rawEnd.coerceIn(ov.trimStartMs + 200L, srcDur)
                                }
                                val newClip = EditorClip(
                                    uri = ov.uri,
                                    label = ov.label,
                                    sourceDurationMs = srcDur,
                                    trimStartMs = if (ov.isImage) 0L else ov.trimStartMs.coerceIn(0L, (endTrim - 200L).coerceAtLeast(0L)),
                                    trimEndMs = endTrim,
                                    opacity = ov.opacity,
                                    volume = ov.volume,
                                    muted = ov.muted,
                                    rotationDeg = ov.rotationDeg,
                                    isImage = ov.isImage,
                                    mimeType = ovMime
                                )
                                clips = clips + newClip
                                overlayItems = overlayItems.filterNot { it.id == ov.id }
                                selectedOverlayId = null
                                selectedClipId = newClip.id
                                activeSheet = EditorSubSheet.NONE
                                showInstantToast("Moved overlay to main track")
                            }
                        }
                        "Text to audio" -> {
                            val selectedTxt = textItems.firstOrNull { it.id == selectedTextId }?.text?.trim().orEmpty()
                            if (selectedTxt.isEmpty()) {
                                addNewText()
                                Toast.makeText(context, "Text added — select it and tap Text to audio again", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Generating TTS audio...", Toast.LENGTH_SHORT).show()
                                val ttsDir = java.io.File(context.filesDir, "nexora_tts").apply { mkdirs() }
                                val outWav = java.io.File(ttsDir, "tts_${System.currentTimeMillis()}.wav")
                                val startAt = playheadMs.coerceAtLeast(0L)
                                var ttsRef: TextToSpeech? = null
                                ttsRef = TextToSpeech(context.applicationContext) { status ->
                                    val engine = ttsRef
                                    if (status != TextToSpeech.SUCCESS || engine == null) {
                                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                                            Toast.makeText(context, "Device TTS unavailable", Toast.LENGTH_SHORT).show()
                                        }
                                        return@TextToSpeech
                                    }
                                    engine.language = Locale.getDefault()
                                    val uttId = "nexora_tts_${System.currentTimeMillis()}"
                                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                                        override fun onStart(utteranceId: String?) {}
                                        override fun onDone(utteranceId: String?) {
                                            val durMs = runCatching {
                                                val mmr = android.media.MediaMetadataRetriever()
                                                try {
                                                    mmr.setDataSource(outWav.absolutePath)
                                                    mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 2000L
                                                } finally {
                                                    runCatching { mmr.release() }
                                                }
                                            }.getOrDefault(2000L).coerceAtLeast(500L)
                                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                if (outWav.exists() && outWav.length() > 100L) {
                                                    pushUndo()
                                                    audioClips = audioClips + EditorAudioClip(
                                                        uri = Uri.fromFile(outWav),
                                                        label = "TTS: ${selectedTxt.take(16)}",
                                                        kind = AudioTrackKind.VOICEOVER,
                                                        startTimelineMs = startAt,
                                                        sourceDurationMs = durMs,
                                                        trimStartMs = 0L,
                                                        trimEndMs = durMs
                                                    )
                                                    Toast.makeText(context, "TTS audio added to timeline", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    Toast.makeText(context, "TTS output file empty", Toast.LENGTH_SHORT).show()
                                                }
                                                engine.shutdown()
                                            }
                                        }
                                        override fun onError(utteranceId: String?) {
                                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                                Toast.makeText(context, "TTS synthesis failed", Toast.LENGTH_SHORT).show()
                                                engine.shutdown()
                                            }
                                        }
                                    })
                                    engine.synthesizeToFile(selectedTxt, android.os.Bundle(), outWav, uttId)
                                }
                            }
                        }
                        "Filters" -> { pushUndo(); adjustInitialTab = "Filters"; activeSheet = EditorSubSheet.FILTERS_ADJUST }
                        "Adjust" -> {
                            pushUndo()
                            if (selectedEffectId != null) activeSheet = EditorSubSheet.EFFECT_ADJUST
                            else { adjustInitialTab = "Adjust"; activeSheet = EditorSubSheet.FILTERS_ADJUST }
                        }
                        "Stickers" -> { activeProToolTab = null; activeParitySheet = null; activeBatchBTab = if (activeBatchBTab == "Stickers") null else "Stickers" }
                        "Draw" -> { activeProToolTab = null; activeParitySheet = null; activeBatchBTab = if (activeBatchBTab == "Draw") null else "Draw" }
                        "Ratio" -> activeSheet = EditorSubSheet.RATIO
                        "Background" -> activeSheet = EditorSubSheet.BACKGROUND
                        "Tracks" -> { activeProToolTab = null; activeParitySheet = null; activeBatchBTab = if (activeBatchBTab == "Tracks") null else "Tracks" }
                        "Split" -> {
                            if (selectedAudioClipId != null) splitSelectedAudio()
                            else if (selectedOverlayId != null) {
                                if (lockOverlayTrack) {
                                    showInstantToast("Overlay track locked")
                                } else {
                                    val ov = selectedOverlay
                                    if (ov != null) {
                                        val local = playheadMs - ov.startTimelineMs
                                        if (local > 300L && ov.durationMs - local > 300L) {
                                            pushUndo()
                                            val origEnd = if (ov.trimEndMs > ov.trimStartMs) ov.trimEndMs else ov.trimStartMs + ov.durationMs
                                            val left = if (ov.isImage) {
                                                ov.copy(durationMs = local)
                                            } else {
                                                ov.copy(durationMs = local, trimEndMs = ov.trimStartMs + local)
                                            }
                                            val right = if (ov.isImage) {
                                                ov.copy(
                                                    id = java.util.UUID.randomUUID().toString(),
                                                    startTimelineMs = playheadMs,
                                                    durationMs = ov.durationMs - local
                                                )
                                            } else {
                                                ov.copy(
                                                    id = java.util.UUID.randomUUID().toString(),
                                                    startTimelineMs = playheadMs,
                                                    durationMs = ov.durationMs - local,
                                                    trimStartMs = ov.trimStartMs + local,
                                                    trimEndMs = origEnd
                                                )
                                            }
                                            overlayItems = overlayItems.flatMap { if (it.id == ov.id) listOf(left, right) else listOf(it) }
                                            selectedOverlayId = right.id
                                            showInstantToast("Overlay split")
                                        } else {
                                            showInstantToast("Move playhead inside overlay to split")
                                        }
                                    }
                                }
                            }
                            else splitVideoClip()
                        }
                        "Volume" -> activeSheet = if (selectedAudioClipId != null) EditorSubSheet.AUDIO_VOLUME else EditorSubSheet.VOLUME
                        "Fade" -> activeSheet = EditorSubSheet.AUDIO_FADE
                        "Speed" -> activeSheet = if (selectedAudioClipId != null) EditorSubSheet.AUDIO_SPEED else EditorSubSheet.SPEED
                        "Opacity" -> activeSheet = if (selectedOverlayId != null) EditorSubSheet.OVERLAY_OPACITY else EditorSubSheet.OPACITY
                        "Delete" -> {
                            when {
                                selectedEffectId != null -> { pushUndo(); effectItems = effectItems.filterNot { it.id == selectedEffectId }; selectedEffectId = null; activeSheet = EditorSubSheet.NONE }
                                selectedOverlayId != null -> { pushUndo(); overlayItems = overlayItems.filterNot { it.id == selectedOverlayId }; selectedOverlayId = null; activeSheet = EditorSubSheet.NONE }
                                selectedAudioClipId != null -> { pushUndo(); audioClips = audioClips.filterNot { it.id == selectedAudioClipId }; selectedAudioClipId = null; activeSheet = EditorSubSheet.NONE }
                                selectedTextId != null -> { pushUndo(); textItems = textItems.filterNot { it.id == selectedTextId }; selectedTextId = null; activeSheet = EditorSubSheet.NONE }
                                else -> {
                                    if (selectedClipId != null) {
                                        val delId = selectedClipId!!
                                        pushUndo()
                                        clips = clips.filterNot { it.id == delId }
                                        clipProExtrasMap.remove(delId)
                                        clipComboAnimMap.remove(delId)
                                        clipStabilizeMap.remove(delId)
                                        activeSheet = EditorSubSheet.NONE
                                        activeProToolTab = null
                                        activeParitySheet = null
                                        selectedClipId = clips.firstOrNull()?.id
                                        if (clips.isEmpty()) {
                                            exoPlayer.stop()
                                            exoPlayer.clearMediaItems()
                                            playheadMs = 0L
                                        }
                                    } else {
                                        Toast.makeText(context, "Select a clip or layer to delete", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                        "Object" -> {
                            selectedEffect?.let { fx ->
                                pushUndo()
                                val next = if (fx.targetObject == "Main video") "All" else "Main video"
                                effectItems = effectItems.map { if (it.id == fx.id) it.copy(targetObject = next) else it }
                                Toast.makeText(context, "Object: $next", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "Duplicate" -> {
                            when {
                                selectedEffectId != null -> selectedEffect?.let { fx ->
                                    pushUndo()
                                    val copy = fx.copy(id = java.util.UUID.randomUUID().toString(), startTimelineMs = fx.endTimelineMs)
                                    effectItems = effectItems + copy
                                    selectedEffectId = copy.id
                                    showInstantToast("Effect duplicated")
                                }
                                selectedOverlayId != null -> selectedOverlay?.let { ov ->
                                    pushUndo()
                                    val copy = ov.copy(id = java.util.UUID.randomUUID().toString(), startTimelineMs = ov.endTimelineMs)
                                    overlayItems = overlayItems + copy
                                    selectedOverlayId = copy.id
                                    showInstantToast("Overlay duplicated")
                                }
                                selectedAudioClipId != null -> selectedAudio?.let { ac ->
                                    pushUndo()
                                    val copy = ac.copy(
                                        id = java.util.UUID.randomUUID().toString(),
                                        startTimelineMs = ac.startTimelineMs + ac.timelineDurationMs,
                                        linkedVideoClipId = null
                                    )
                                    audioClips = audioClips + copy
                                    selectedAudioClipId = copy.id
                                    showInstantToast("Audio duplicated")
                                }
                                selectedTextId != null -> selectedText?.let { tx ->
                                    pushUndo()
                                    val copy = tx.copy(
                                        id = java.util.UUID.randomUUID().toString(),
                                        startTimelineMs = tx.endTimelineMs
                                    )
                                    textItems = textItems + copy
                                    selectedTextId = copy.id
                                    showInstantToast("Text duplicated")
                                }
                                else -> (selectedClip ?: activeClip)?.let { c ->
                                    pushUndo()
                                    val copy = c.copy(id = java.util.UUID.randomUUID().toString())
                                    clipProExtrasMap[c.id]?.let { clipProExtrasMap[copy.id] = it }
                                    clipComboAnimMap[c.id]?.let { clipComboAnimMap[copy.id] = it }
                                    clipStabilizeMap[c.id]?.let { clipStabilizeMap[copy.id] = it }
                                    val idx = clips.indexOfFirst { it.id == c.id }
                                    val m = clips.toMutableList()
                                    if (idx >= 0) m.add(idx + 1, copy) else m.add(copy)
                                    clips = m
                                    selectedClipId = copy.id
                                    showInstantToast("Clip duplicated")
                                }
                            }
                        }
                        "Replace" -> {
                            if (selectedEffectId != null) activeSheet = EditorSubSheet.EFFECT_PICKER
                            else { replaceMode = true; videoPicker.launch(arrayOf("video/*")) }
                        }
                        "Freeze" -> freezeCurrentFrame()
                        "Reverse" -> {
                            val targetId = selectedClipId ?: activeClip?.id
                            if (targetId != null) {
                                pushUndo()
                                val cur = clipProExtrasMap[targetId] ?: ClipProExtras()
                                val nextRev = !cur.reversed
                                clipProExtrasMap[targetId] = cur.copy(reversed = nextRev)
                                showInstantToast(if (nextRev) "Reverse ON (applies on export)" else "Reverse OFF")
                            } else {
                                showInstantToast("Select a video clip first")
                            }
                        }
                        "Extract", "Unlink" -> extractAudioFromSelectedVideo(unlink = label == "Unlink")
                        "Animations" -> {
                            if (selectedClipId == null && activeClip != null) selectedClipId = activeClip.id
                            if (selectedClipId != null || activeClip != null) {
                                activeProToolTab = null; activeBatchBTab = null
                                activeParitySheet = if (activeParitySheet == "ProAnim") null else "ProAnim"
                            } else {
                                Toast.makeText(context, "Add/select a video clip first", Toast.LENGTH_SHORT).show()
                            }
                        }
                        "Beats" -> { activeProToolTab = null; activeBatchBTab = null; activeParitySheet = if (activeParitySheet == "ProBeats") null else "ProBeats" }
                        "Stabilize" -> { activeProToolTab = null; activeBatchBTab = null; activeParitySheet = if (activeParitySheet == "Stabilize") null else "Stabilize" }
                        "Splice" -> { activeSheet = EditorSubSheet.OVERLAY_SPLICE }
                        "Crop", "Mask", "Transform", "Layer", "Chroma", "Audio fx" -> {
                            val mapped = when (label) {
                                "Audio fx" -> "EQ & Voice"
                                else -> label
                            }
                            activeBatchBTab = null; activeParitySheet = null
                            activeProToolTab = if (activeProToolTab == mapped) null else mapped
                        }
                        else -> {
                            NexoraBugDetector.report(
                                context = context,
                                category = "UNWIRED_TOOL",
                                action = label,
                                reason = "Toolbar button has no wired handler yet",
                                extraState = "clipSelected=${selectedClipId != null}, fxSelected=${selectedEffectId != null}, textSelected=${selectedTextId != null}"
                            )
                            Toast.makeText(context, "$label not wired yet (logged)", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }
    }

    if (showGeminiChatDialog) {
        NexoraGeminiEditorChatDialog(
            context = context,
            onRunAction = { rawCmd ->
                val cmd = rawCmd.substringBefore(":").uppercase()
                val tid = selectedClipId ?: activeClip?.id
                when (cmd) {
                    "ADD_TEXT" -> { addNewText(); "Text layer added" }
                    "ENHANCE" -> {
                        val c = selectedClip ?: activeClip
                        if (c != null) {
                            pushUndo()
                            val adj = c.adjust
                            clips = clips.map {
                                if (it.id == c.id) it.copy(adjust = adj.copy(brightness = 0.08f, contrast = 0.14f, saturation = 0.12f, clarity = 0.30f))
                                else it
                            }
                            "Clip auto-enhanced"
                        } else "No clip selected"
                    }
                    "REVERSE" -> {
                        if (tid != null) {
                            pushUndo()
                            val cur = clipProExtrasMap[tid] ?: ClipProExtras()
                            clipProExtrasMap[tid] = cur.copy(reversed = !cur.reversed)
                            if (!cur.reversed) "Reverse ON" else "Reverse OFF"
                        } else "No clip selected"
                    }
                    "NOISE" -> {
                        if (tid != null) {
                            pushUndo()
                            val cur = clipProExtrasMap[tid] ?: ClipProExtras()
                            clipProExtrasMap[tid] = cur.copy(reduceNoise = !cur.reduceNoise)
                            if (!cur.reduceNoise) "Reduce noise ON" else "Reduce noise OFF"
                        } else "No clip selected"
                    }
                    "VOICE" -> {
                        if (tid != null) {
                            pushUndo()
                            val cur = clipProExtrasMap[tid] ?: ClipProExtras()
                            clipProExtrasMap[tid] = cur.copy(enhanceVoice = !cur.enhanceVoice)
                            if (!cur.enhanceVoice) "Enhance voice ON" else "Enhance voice OFF"
                        } else "No clip selected"
                    }
                    "FREEZE" -> {
                        val c = selectedClip ?: activeClip
                        if (c != null && !c.isImage) {
                            pushUndo()
                            clips = clips.map { if (it.id == c.id) it.copy(isFreezeFrame = !it.isFreezeFrame) else it }
                            "Freeze toggled"
                        } else if (c?.isImage == true) "Image clip is already a still frame" else "No clip selected"
                    }
                    "SPEED_SLOW", "SPEED_FAST", "SPEED_NORMAL" -> {
                        val c = selectedClip ?: activeClip
                        val spd = when (cmd) { "SPEED_SLOW" -> 0.5f; "SPEED_FAST" -> 1.5f; else -> 1f }
                        if (c != null) {
                            pushUndo()
                            clips = clips.map { if (it.id == c.id) it.copy(speed = spd) else it }
                            "Speed set to ${spd}x"
                        } else "No clip selected"
                    }
                    "DUPLICATE" -> {
                        val c = selectedClip ?: activeClip
                        if (c != null) {
                            pushUndo()
                            clips = clips + c.copy(id = java.util.UUID.randomUUID().toString())
                            "Clip duplicated"
                        } else "No clip selected"
                    }
                    else -> "Unknown action: $cmd"
                }
            },
            onDismiss = { showGeminiChatDialog = false }
        )
    }

    if (showCutoutStyleDialog) {
        val target = selectedClip ?: activeClip
        val strokeChoices = listOf(
            Triple("None", 0, android.graphics.Color.TRANSPARENT),
            Triple("White", 10, android.graphics.Color.WHITE),
            Triple("Cyan", 10, android.graphics.Color.rgb(34, 211, 238)),
            Triple("Yellow", 10, android.graphics.Color.rgb(250, 204, 21)),
            Triple("Black", 10, android.graphics.Color.BLACK)
        )
        val (strokeLabel, strokePx, strokeColor) = strokeChoices[cutoutStrokeIdx.coerceIn(0, strokeChoices.lastIndex)]
        AlertDialog(
            onDismissRequest = { showCutoutStyleDialog = false },
            containerColor = Color(0xFF141923),
            titleContentColor = Color.White,
            title = { Text("Offline AI Background Removal", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Outline stroke: $strokeLabel (tap to toggle border around cutout)",
                        color = Color(0xFFCBD5E1),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        strokeChoices.forEachIndexed { idx, (sName, _, _) ->
                            val sel = cutoutStrokeIdx == idx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) cyan else Color(0xFF1E293B))
                                    .clickable { cutoutStrokeIdx = idx }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            ) {
                                Text(sName, color = if (sel) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Text(
                        "Choose cutout style (runs 100% offline on-device with ML Kit):",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                    com.acf.standalone.v9.ai.BgCutoutStyle.values().forEach { style ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E293B))
                                .border(0.75.dp, cyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                .clickable {
                                    showCutoutStyleDialog = false
                                    if (target == null || target.isGap) return@clickable
                                    Toast.makeText(context, "Removing BG (${style.label})...", Toast.LENGTH_SHORT).show()
                                    val (_, srcPos) = clipAtTimelineMs(playheadMs)
                                    val startAt = playheadMs.coerceAtLeast(0L)
                                    scope.launch {
                                        val frame = withContext(Dispatchers.IO) {
                                            extractSingleFrame(context, target.uri, srcPos, target.isImage)
                                        }
                                        if (frame == null) {
                                            Toast.makeText(context, "Could not decode frame for cutout", Toast.LENGTH_SHORT).show()
                                            return@launch
                                        }
                                        val res = withContext(Dispatchers.IO) {
                                            com.acf.standalone.v9.ai.NexoraOfflineBgRemover.removeBackground(
                                                source = frame,
                                                style = style,
                                                strokeWidthPx = strokePx,
                                                strokeColor = strokeColor
                                            )
                                        }
                                        res.onSuccess { cutoutBmp ->
                                            val saved = withContext(Dispatchers.IO) {
                                                com.acf.standalone.v9.ai.NexoraOfflineBgRemover.saveCutoutPng(context, cutoutBmp)
                                            }
                                            saved.onSuccess { outFile ->
                                                pushUndo()
                                                val ov = EditorOverlayItem(
                                                    uri = Uri.fromFile(outFile),
                                                    label = "${style.label.take(8)}_${target.label.take(10)}",
                                                    isImage = true,
                                                    startTimelineMs = startAt,
                                                    durationMs = 3000L,
                                                    scale = 0.72f
                                                )
                                                overlayItems = overlayItems + ov
                                                selectedOverlayId = ov.id
                                                Toast.makeText(context, "${style.label} saved & added as overlay", Toast.LENGTH_LONG).show()
                                            }.onFailure { err ->
                                                Toast.makeText(context, "Save failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                        }.onFailure { err ->
                                            Toast.makeText(context, "BG removal failed: ${err.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(style.label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showCutoutStyleDialog = false }) {
                    Text("Cancel", color = Color(0xFF94A3B8))
                }
            }
        )
    }

    if (showProCatalogDialog) {
        NexoraProCatalogBrowserDialog(
            onApplyFx = { fx ->
                val idx = clips.indexOfFirst { it.id == selectedClipId }.takeIf { it >= 0 } ?: activeClipIndex
                val target = clips.getOrNull(idx)
                if (target != null) {
                    pushUndo()
                    val cur = clipProExtrasMap[target.id] ?: ClipProExtras()
                    if (fx.id == "fx_reset") {
                        clipProExtrasMap[target.id] = cur.copy(proFxId = "")
                        clips = clips.map { if (it.id == target.id) it.copy(adjust = ColorAdjustState(lutPath = it.adjust.lutPath, lutIntensity = it.adjust.lutIntensity)) else it }
                        Toast.makeText(context, "FX reset", Toast.LENGTH_SHORT).show()
                    } else {
                        // Store exact preset ID (zero lossy collapsing, zero double-grading with ColorAdjust)
                        clipProExtrasMap[target.id] = cur.copy(proFxId = fx.id)
                        Toast.makeText(context, "Applied FX: ${fx.label} (${fx.id})", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Select a clip first", Toast.LENGTH_SHORT).show()
                }
            },
            onApplyAnimation = { anim ->
                val target = selectedClip ?: activeClip
                if (target != null) {
                    pushUndo()
                    val cur = clipProExtrasMap[target.id] ?: ClipProExtras()
                    val nextExtras = when {
                        anim.mode.equals("In", true) -> cur.copy(proInAnimId = anim.id)
                        anim.mode.equals("Out", true) -> cur.copy(proOutAnimId = anim.id)
                        else -> cur.copy(proComboAnimId = anim.id)
                    }
                    clipProExtrasMap[target.id] = nextExtras
                    Toast.makeText(context, "Applied ${anim.mode} anim: ${anim.label} (${anim.id})", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Select a clip first", Toast.LENGTH_SHORT).show()
                }
            },
            onApplyTransition = { tr ->
                val idx = clips.indexOfFirst { it.id == selectedClipId }.takeIf { it >= 0 } ?: activeClipIndex
                val target = clips.getOrNull(idx)
                if (target != null) {
                    pushUndo()
                    val cur = clipProExtrasMap[target.id] ?: ClipProExtras()
                    val cleanId = if (tr.id == "none") "" else tr.id
                    clipProExtrasMap[target.id] = cur.copy(
                        proOutTransitionId = cleanId,
                        proTransitionDurationMs = 500L
                    )
                    // Clear legacy enum override when exact 150-preset ID is active (no double-transition)
                    clips = clips.mapIndexed { i, c ->
                        if (i == idx) c.copy(outTransition = ClipTransition(type = TransitionType.NONE, durationMs = 500L)) else c
                    }
                    val msg = if (cleanId.isEmpty()) "Transition cleared" else "Applied transition: ${tr.name} (${tr.id})"
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Select a clip first", Toast.LENGTH_SHORT).show()
                }
            },
            onApplyLutFile = { cachedPath, lut ->
                val target = selectedClip ?: activeClip
                if (target != null) {
                    pushUndo()
                    // Save exact cached .cube path for real GLES 2.0 3D LUT shader export (no double-grading)
                    val nextAdj = target.adjust.copy(lutPath = cachedPath, lutIntensity = 1f)
                    clips = clips.map { if (it.id == target.id) it.copy(adjust = nextAdj) else it }
                } else {
                    Toast.makeText(context, "Select a clip first", Toast.LENGTH_SHORT).show()
                }
            },
            onApplyLut = { lut ->
                val target = selectedClip ?: activeClip
                if (target != null) {
                    pushUndo()
                    val nextAdj = NexoraProCatalogMapper.applyLutToColorAdjust(lut, target.adjust)
                    clips = clips.map { if (it.id == target.id) it.copy(adjust = nextAdj) else it }
                } else {
                    Toast.makeText(context, "Select a clip first", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { showProCatalogDialog = false }
        )
    }

    NexoraEditorDialogs(
        context = context,
        projectKey = projectKey,
        cyan = cyan,
        playheadMs = playheadMs,
        coverPreview = coverPreview,
        onDismissCover = { coverPreview = null },
        showProjectManagerDialog = showProjectManagerDialog,
        clips = clips,
        audioClips = audioClips,
        overlayItems = overlayItems,
        onRelinkRequest = { entry ->
            pendingRelinkEntry = entry
            val mime = when (entry.kind) {
                "Audio" -> arrayOf("audio/*")
                "Overlay" -> arrayOf("image/*", "video/*")
                else -> arrayOf("video/*")
            }
            relinkPickerLauncher.launch(mime)
        },
        onDismissProjectManager = { showProjectManagerDialog = false },
        showExportDialog = showExportDialog,
        exportRes = exportRes,
        exportFps = exportFps,
        exportPercent = exportPercent,
        exportStatus = exportStatus,
        exportResult = exportResult,
        onCancelExport = { exportJob?.cancel() },
        onDismissExport = { showExportDialog = false }
    )
}

@Composable
private fun BackToolbarBtn(onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(width = 36.dp, height = 44.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF1E2433)).clickable { NexoraBugDetector.crumb("TAP:Back"); onClick() },
        contentAlignment = Alignment.Center
    ) { Text("«", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun ToolbarBtn(icon: String, label: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.widthIn(min = 52.dp).clip(RoundedCornerShape(8.dp)).clickable { NexoraBugDetector.crumb("TAP:$label"); onClick() }.padding(horizontal = 7.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(icon, fontSize = 14.sp)
        Text(label, color = Color(0xFFE2E8F0), fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

private fun extractFilmstripThumbs(context: Context, uri: Uri, count: Int, isImage: Boolean = false): List<Bitmap> {
    if (isImage) {
        val bmp = loadOverlayBitmap(context, uri, isImage = true, maxSide = 256) ?: return emptyList()
        val thumb = Bitmap.createScaledBitmap(bmp, 96, 96, true)
        if (thumb !== bmp && !bmp.isRecycled) bmp.recycle()
        return listOf(thumb)
    }
    val retriever = MediaMetadataRetriever()
    val out = mutableListOf<Bitmap>()
    try {
        retriever.setDataSource(context, uri)
        val durUs = (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 3000L) * 1000L
        val step = (durUs / count.coerceAtLeast(1)).coerceAtLeast(200_000L)
        for (i in 0 until count) {
            val bmp = retriever.getFrameAtTime(i * step, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (bmp != null) {
                out.add(Bitmap.createScaledBitmap(bmp, 96, 96, true))
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
    } catch (_: Exception) {
    } finally {
        try { retriever.release() } catch (_: Exception) {}
    }
    return out
}

private fun extractSingleFrame(context: Context, uri: Uri, timeMs: Long, isImage: Boolean = false): Bitmap? {
    if (isImage) {
        return loadOverlayBitmap(context, uri, isImage = true, maxSide = 1280)
    }
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    } catch (_: Exception) {
        null
    } finally {
        try { retriever.release() } catch (_: Exception) {}
    }
}

private fun queryFileName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        } ?: uri.lastPathSegment ?: "clip"
    } catch (_: Exception) {
        uri.lastPathSegment ?: "clip"
    }
}


@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun NexoraLiveAudioEqEffect(
    exoPlayer: ExoPlayer,
    audioPlayer: ExoPlayer,
    extras: ClipProExtras,
    clipId: String?
) {
    LaunchedEffect(extras.eqPreset, extras.reduceNoise, extras.enhanceVoice, clipId) {
        val eqState = when {
            extras.reduceNoise -> NexoraAudioEqState(bassDb = -2f, midDb = 1.5f, trebleDb = -2.5f, noiseGate = 0.35f, presetId = "denoise")
            extras.enhanceVoice -> NexoraAudioEqState(bassDb = -1.5f, midDb = 4.5f, trebleDb = 2f, noiseGate = 0.2f, presetId = "voice")
            extras.eqPreset == AudioEqPreset.BASS -> NexoraAudioEqState(bassDb = 6f, midDb = 0f, trebleDb = 1f, presetId = "bass")
            extras.eqPreset == AudioEqPreset.VOCAL -> NexoraAudioEqState(bassDb = -3f, midDb = 5f, trebleDb = 3f, presetId = "vocal")
            extras.eqPreset == AudioEqPreset.CINEMA -> NexoraAudioEqState(bassDb = 5f, midDb = 1f, trebleDb = 4f, presetId = "cinema")
            extras.eqPreset == AudioEqPreset.LOFI -> NexoraAudioEqState(bassDb = 3f, midDb = -1f, trebleDb = -5f, presetId = "lofi")
            extras.eqPreset == AudioEqPreset.PODCAST -> NexoraAudioEqState(bassDb = 2f, midDb = 4f, trebleDb = 2f, noiseGate = 0.2f, presetId = "podcast")
            else -> NexoraAudioEqState()
        }
        runCatching { NexoraV9EqPresets.applyToSession(exoPlayer.audioSessionId, eqState) }
        runCatching { NexoraV9EqPresets.applyToSession(audioPlayer.audioSessionId, eqState) }
    }
}


@Composable
private fun NexoraEditorInlineSheets(
    context: Context,
    cyan: Color,
    purple: Color,
    activeSheet: EditorSubSheet,
    adjustInitialTab: String = "Adjust",
    activeProToolTab: String?,
    activeBatchBTab: String?,
    activeParitySheet: String?,
    clips: List<EditorClip>,
    audioClips: List<EditorAudioClip>,
    textItems: List<EditorTextItem>,
    effectItems: List<EditorEffectItem>,
    overlayItems: List<EditorOverlayItem>,
    markers: List<TimelineMarker>,
    selectedClip: EditorClip?,
    selectedClipId: String?,
    activeClip: EditorClip?,
    activeClipIndex: Int,
    activeClipStartMs: Long,
    activeLocalClipMs: Long,
    selectedAudio: EditorAudioClip?,
    selectedText: EditorTextItem?,
    selectedEffect: EditorEffectItem?,
    selectedOverlay: EditorOverlayItem?,
    transitionClipIndex: Int,
    playheadMs: Long,
    totalVideoMs: Long,
    aspect: PreviewAspect,
    canvasBg: CanvasBackgroundState,
    exportRes: String,
    exportFps: Int,
    exportBitrateMbps: Int,
    opticalFlowOn: Boolean,
    useHevcExport: Boolean,
    beatsAutoGen: Boolean,
    beatsIntensity: Float,
    customBeatsMs: List<Long>,
    isRecordingVoice: Boolean,
    voiceRecordSec: Int,
    trackMetas: List<NexoraTrackMeta>,
    drawBrushColor: Long,
    drawBrushWidth: Float,
    waveformCache: Map<String, List<Float>>,
    clipProExtrasMap: MutableMap<String, ClipProExtras>,
    clipComboAnimMap: MutableMap<String, Pair<ComboAnimPreset, Long>>,
    clipStabilizeMap: MutableMap<String, StabilizeLevel>,
    onPushUndo: () -> Unit,
    onActiveSheet: (EditorSubSheet) -> Unit,
    onActiveProToolTab: (String?) -> Unit,
    onActiveBatchBTab: (String?) -> Unit,
    onActiveParitySheet: (String?) -> Unit,
    onClips: (List<EditorClip>) -> Unit,
    onAudioClips: (List<EditorAudioClip>) -> Unit,
    onTextItems: (List<EditorTextItem>) -> Unit,
    onEffectItems: (List<EditorEffectItem>) -> Unit,
    onOverlayItems: (List<EditorOverlayItem>) -> Unit,
    onMarkers: (List<TimelineMarker>) -> Unit,
    onSelectedClipId: (String?) -> Unit,
    onSelectedEffectId: (String?) -> Unit,
    onAspect: (PreviewAspect) -> Unit,
    onCanvasBg: (CanvasBackgroundState) -> Unit,
    onExportRes: (String) -> Unit,
    onExportFps: (Int) -> Unit,
    onExportBitrateMbps: (Int) -> Unit,
    onOpticalFlowOn: (Boolean) -> Unit,
    onUseHevcExport: (Boolean) -> Unit,
    onBeatsAutoGen: (Boolean) -> Unit,
    onBeatsIntensity: (Float) -> Unit,
    onCustomBeatsMs: (List<Long>) -> Unit,
    onTrackMetas: (List<NexoraTrackMeta>) -> Unit,
    onAddSticker: (String) -> Unit,
    onDrawBrushColor: (Long) -> Unit,
    onDrawBrushWidth: (Float) -> Unit,
    onUndoStroke: () -> Unit,
    onClearStrokes: () -> Unit,
    onSeekTimelineTo: (Long) -> Unit,
    onToggleRecordVoice: () -> Unit,
    onExtractAudio: (Boolean) -> Unit,
    onRunAutoBeats: (EditorClip, Long) -> Unit,
    activeProFxId: String = "",
    onApplyProFx: (com.acf.standalone.v9.engine.V9ProFxPreset50) -> Unit = {},
    onOpenProCatalog: () -> Unit = {}
) {
    if (activeSheet != EditorSubSheet.NONE) {
        Box(
            modifier = Modifier.fillMaxWidth().background(Color(0xFF141824)).border(0.5.dp, NexoraTheme.BorderHairline)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            when (activeSheet) {
                EditorSubSheet.VOLUME -> selectedClip?.let { c ->
                    val volExtras = clipProExtrasMap[c.id] ?: ClipProExtras()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Volume: ${(c.volume * 100).toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Reset", color = Color(0xFF94A3B8), fontSize = 11.sp, modifier = Modifier.clickable {
                                    onPushUndo()
                                    onClips(clips.map { if (it.id == c.id) it.copy(volume = 1f, muted = false) else it })
                                })
                                Text("Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onActiveSheet(EditorSubSheet.NONE) })
                            }
                        }
                        var volUndoPushed by remember(c.id) { mutableStateOf(false) }
                        Slider(
                            value = c.volume,
                            onValueChange = { v ->
                                if (!volUndoPushed) { onPushUndo(); volUndoPushed = true }
                                onClips(clips.map { if (it.id == c.id) it.copy(volume = v, muted = v == 0f) else it })
                            },
                            onValueChangeFinished = { volUndoPushed = false },
                            valueRange = 0f..1f
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Reduce noise", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                Text("Suppress background noise in this clip", color = Color(0xFF94A3B8), fontSize = 9.sp)
                            }
                            Switch(
                                checked = volExtras.reduceNoise,
                                onCheckedChange = { on -> clipProExtrasMap[c.id] = volExtras.copy(reduceNoise = on) }
                            )
                        }
                    }
                }
                EditorSubSheet.SPEED -> selectedClip?.let { c ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Speed: ${String.format(java.util.Locale.US, "%.2f", c.speed)}x", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Curve ›", color = purple, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                                    onActiveSheet(EditorSubSheet.NONE)
                                    onActiveProToolTab("Speed Curve")
                                })
                                Text("Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onActiveSheet(EditorSubSheet.NONE) })
                            }
                        }
                        var speedUndoPushed by remember(c.id) { mutableStateOf(false) }
                        Slider(
                            value = c.speed,
                            onValueChange = { sp ->
                                if (!speedUndoPushed) { onPushUndo(); speedUndoPushed = true }
                                // Reset Speed Curve preset to NORMAL when setting a manual constant speed
                                val curEx = clipProExtrasMap[c.id]
                                if (curEx != null && curEx.speedCurve != SpeedCurvePreset.NORMAL) {
                                    clipProExtrasMap[c.id] = curEx.copy(speedCurve = SpeedCurvePreset.NORMAL)
                                }
                                onClips(clips.map { if (it.id == c.id) it.copy(speed = sp) else it })
                            },
                            onValueChangeFinished = { speedUndoPushed = false },
                            valueRange = 0.25f..4f
                        )
                    }
                }
                EditorSubSheet.OPACITY -> selectedClip?.let { c ->
                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Opacity: ${(c.opacity * 100).toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable { onActiveSheet(EditorSubSheet.NONE) })
                        }
                        var opUndoPushed by remember(c.id) { mutableStateOf(false) }
                        Slider(
                            value = c.opacity,
                            onValueChange = { o ->
                                if (!opUndoPushed) { onPushUndo(); opUndoPushed = true }
                                onClips(clips.map {
                                    if (it.id != c.id) it
                                    else if (it.keyframes.isNotEmpty()) {
                                        val cur = NexoraKeyframeEngine.evaluate(it, activeLocalClipMs)
                                        val kfs = NexoraKeyframeEngine.upsertKeyframe(it, activeLocalClipMs, cur.scale, cur.offsetX, cur.offsetY, cur.rotationDeg, o)
                                        it.copy(opacity = o, keyframes = kfs)
                                    } else it.copy(opacity = o)
                                })
                            },
                            onValueChangeFinished = { opUndoPushed = false },
                            valueRange = 0.05f..1f
                        )
                    }
                }
                EditorSubSheet.RATIO -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                    PreviewAspect.values().forEach { r ->
                        Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (r == aspect) cyan else Color(0xFF1E2433))
                            .clickable { onPushUndo(); onAspect(r) }.padding(horizontal = 10.dp, vertical = 6.dp)
                        ) { Text(r.label, color = if (r == aspect) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                EditorSubSheet.EXPORT_RES -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Export Quality", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable { onActiveSheet(EditorSubSheet.NONE) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("480P", "720P", "1080P", "2K", "4K").forEach { res ->
                            Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (res == exportRes) purple else Color(0xFF1E2433))
                                .clickable { onExportRes(res) }.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text(res, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(24, 25, 30, 50, 60).forEach { fps ->
                            Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (fps == exportFps) cyan else Color(0xFF1E2433))
                                .clickable { onExportFps(fps) }.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text("${fps}fps", color = if (fps == exportFps) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to "H.264 (Compatible)", true to "HEVC (H.265)").forEach { (isHevc, label) ->
                            Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (useHevcExport == isHevc) cyan else Color(0xFF1E2433))
                                .clickable { onUseHevcExport(isHevc) }.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) { Text(label, color = if (useHevcExport == isHevc) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(8, 12, 19, 30, 40).forEach { mbps ->
                            Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (mbps == exportBitrateMbps) purple else Color(0xFF1E2433))
                                .clickable { onExportBitrateMbps(mbps) }.padding(horizontal = 9.dp, vertical = 5.dp)
                            ) { Text("${mbps}M", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
                EditorSubSheet.FILTERS_ADJUST -> {
                    val target = selectedClip ?: activeClip
                    if (target != null) {
                        NexoraCapCutAdjustSheet(
                            clip = target,
                            initialTab = adjustInitialTab,
                            opticalFlowOn = opticalFlowOn,
                            onToggleOpticalFlow = onOpticalFlowOn,
                            onUpdateClip = { u -> onClips(clips.map { if (it.id == u.id) u else it }) },
                            onSelectStabilize = {
                                onActiveSheet(EditorSubSheet.NONE)
                                onActiveParitySheet("Stabilize")
                            },
                            onClose = { onActiveSheet(EditorSubSheet.NONE) }
                        )
                    }
                }
                EditorSubSheet.BACKGROUND, EditorSubSheet.KEYFRAME_CURVE -> {
                    val target = selectedClip ?: activeClip
                    NexoraStep4SubSheets(
                        activeSheet = activeSheet,
                        targetClip = target,
                        localClipMs = activeLocalClipMs,
                        canvasBg = canvasBg,
                        onCloseSheet = { onActiveSheet(EditorSubSheet.NONE) },
                        onUpdateClip = { u -> onClips(clips.map { if (it.id == u.id) u else it }) },
                        onUpdateCanvasBg = onCanvasBg,
                        onSeekLocalClipMs = { localTarget -> onSeekTimelineTo(activeClipStartMs + localTarget) }
                    )
                }
                EditorSubSheet.AUDIO_VOLUME, EditorSubSheet.AUDIO_FADE, EditorSubSheet.AUDIO_SPEED,
                EditorSubSheet.AUDIO_BEATS, EditorSubSheet.VOICEOVER_RECORD, EditorSubSheet.MARKERS ->
                    NexoraAudioAndMarkerSubSheets(
                        activeSheet = activeSheet, selectedAudio = selectedAudio, markers = markers,
                        playheadMs = playheadMs, isRecordingVoice = isRecordingVoice, voiceRecordSec = voiceRecordSec,
                        onCloseSheet = { onActiveSheet(EditorSubSheet.NONE) },
                        onUpdateAudio = { u -> onAudioClips(audioClips.map { if (it.id == u.id) u else it }) },
                        onAutoDetectBeats = {
                            val a = selectedAudio ?: return@NexoraAudioAndMarkerSubSheets
                            val beats = NexoraAudioTrackEngine.detectBeatsMs(waveformCache[a.uri.toString()].orEmpty(), a.timelineDurationMs)
                            onPushUndo(); onAudioClips(audioClips.map { if (it.id == a.id) it.copy(beatMarkersMs = beats) else it })
                            Toast.makeText(context, "${beats.size} beats detected", Toast.LENGTH_SHORT).show()
                        },
                        onToggleManualBeat = {
                            val a = selectedAudio ?: return@NexoraAudioAndMarkerSubSheets
                            val local = (playheadMs - a.startTimelineMs).coerceIn(0L, a.timelineDurationMs)
                            onPushUndo()
                            val ex = a.beatMarkersMs.find { abs(it - local) < 150L }
                            val next = if (ex != null) a.beatMarkersMs - ex else (a.beatMarkersMs + local).sorted()
                            onAudioClips(audioClips.map { if (it.id == a.id) it.copy(beatMarkersMs = next) else it })
                        },
                        onToggleRecordVoice = onToggleRecordVoice,
                        onAddMarker = { onPushUndo(); onMarkers((markers + TimelineMarker(timeMs = playheadMs, label = "M${markers.size + 1}")).sortedBy { it.timeMs }) },
                        onJumpToMarker = onSeekTimelineTo,
                        onDeleteMarker = { id -> onPushUndo(); onMarkers(markers.filterNot { it.id == id }) },
                        onDetectSilence = {
                            val a = selectedAudio ?: return@NexoraAudioAndMarkerSubSheets
                            val wf = waveformCache[a.uri.toString()].orEmpty()
                            val analysis = NexoraAudioSilenceHelper.analyzeWaveform(wf, a.timelineDurationMs)
                            if (analysis.silentRanges.isNotEmpty()) {
                                onPushUndo()
                                val newMarks = analysis.silentRanges.mapIndexed { idx, r ->
                                    TimelineMarker(timeMs = a.startTimelineMs + r.startMs, label = "Sil${idx + 1}")
                                }
                                onMarkers((markers + newMarks).sortedBy { it.timeMs })
                            }
                            Toast.makeText(context, analysis.formatSummary(), Toast.LENGTH_SHORT).show()
                        },
                        onDragStart = onPushUndo
                    )
                else -> NexoraStep3SubSheets(
                    activeSheet = activeSheet,
                    selectedText = selectedText,
                    selectedEffect = selectedEffect,
                    selectedOverlay = selectedOverlay,
                    activeTransitionClip = clips.getOrNull(transitionClipIndex),
                    activeProFxId = activeProFxId,
                    onCloseSheet = {
                        // Return cleanly to ROOT toolbar when closing the unified Video Effects sheet
                        if (activeSheet == EditorSubSheet.EFFECT_PICKER) onSelectedEffectId(null)
                        onActiveSheet(EditorSubSheet.NONE)
                    },
                    onUpdateText = { u -> onTextItems(textItems.map { if (it.id == u.id) u else it }) },
                    onAddOrReplaceEffect = { preset ->
                        onPushUndo()
                        // Mutual exclusion: clear any 150 Pro FX when selecting a timeline EffectPreset
                        val target = selectedClip ?: activeClip
                        if (target != null) {
                            onApplyProFx(com.acf.standalone.v9.engine.V9ProFxPreset50(id = "fx_clear_silent", label = "", category = ""))
                        }
                        val existingAtPlayhead = effectItems.firstOrNull { playheadMs in it.startTimelineMs..it.endTimelineMs }
                        val cur = selectedEffect ?: existingAtPlayhead
                        if (cur != null && cur.preset == preset) {
                            // Tapping the already-active preset cleanly toggles it off!
                            onEffectItems(effectItems.filterNot { it.id == cur.id })
                            onSelectedEffectId(null)
                        } else if (cur != null) {
                            onEffectItems(effectItems.map { if (it.id == cur.id) it.copy(preset = preset) else it })
                            onSelectedEffectId(cur.id)
                        } else {
                            val added = EditorEffectItem(preset = preset, startTimelineMs = playheadMs, durationMs = 3000L)
                            onEffectItems(effectItems + added); onSelectedEffectId(added.id)
                        }
                    },
                    onUpdateEffect = { u -> onEffectItems(effectItems.map { if (it.id == u.id) u else it }) },
                    onUpdateOverlay = { u -> onOverlayItems(overlayItems.map { if (it.id == u.id) u else it }) },
                    onUpdateTransition = { tr, applyAll ->
                        onPushUndo()
                        onClips(
                            if (applyAll) clips.mapIndexed { idx, c -> if (idx < clips.lastIndex) c.copy(outTransition = tr) else c }
                            else clips.mapIndexed { idx, c -> if (idx == transitionClipIndex) c.copy(outTransition = tr) else c }
                        )
                        if (applyAll) Toast.makeText(context, "Transition applied to all cuts", Toast.LENGTH_SHORT).show()
                    },
                    onApplyProFx = onApplyProFx,
                    onOpenProCatalog = onOpenProCatalog,
                    onDragStart = onPushUndo
                )
            }
        }
    }

    activeProToolTab?.let { tabName ->
        val target = selectedClip ?: activeClip
        if (tabName == "Transform" && target != null) {
            // Precision Transform Panel (Position X/Y, Zoom %, Rotate °, Flip H, Reset)
            val cur = NexoraKeyframeEngine.evaluate(target, activeLocalClipMs)
            fun updateTransform(
                scale: Float = cur.scale,
                ox: Float = cur.offsetX,
                oy: Float = cur.offsetY,
                rot: Float = cur.rotationDeg,
                flipH: Boolean = target.flipH
            ) {
                val updated = if (target.keyframes.isNotEmpty()) {
                    val kfs = NexoraKeyframeEngine.upsertKeyframe(target, activeLocalClipMs, scale, ox, oy, rot, cur.opacity)
                    target.copy(scale = scale, offsetX = ox, offsetY = oy, rotationDeg = rot, flipH = flipH, keyframes = kfs)
                } else {
                    target.copy(scale = scale, offsetX = ox, offsetY = oy, rotationDeg = rot, flipH = flipH)
                }
                onClips(clips.map { if (it.id == target.id) updated else it })
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141824))
                    .border(0.5.dp, NexoraTheme.BorderHairline)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Transform (Exact Precision)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (target.flipH) "Flip H: ON" else "Flip H", color = if (target.flipH) cyan else Color(0xFF94A3B8), fontSize = 11.sp, modifier = Modifier.clickable { onPushUndo(); updateTransform(flipH = !target.flipH) })
                        Text("Reset", color = Color(0xFF94A3B8), fontSize = 11.sp, modifier = Modifier.clickable { onPushUndo(); updateTransform(1f, 0f, 0f, 0f, false) })
                        Text("✓ Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onActiveProToolTab(null) })
                    }
                }
                var transformUndoPushed by remember(target.id) { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("X ${cur.offsetX.toInt()}", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(52.dp))
                    Slider(value = cur.offsetX, onValueChange = { if (!transformUndoPushed) { onPushUndo(); transformUndoPushed = true }; updateTransform(ox = it) }, onValueChangeFinished = { transformUndoPushed = false }, valueRange = -400f..400f, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Y ${cur.offsetY.toInt()}", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(52.dp))
                    Slider(value = cur.offsetY, onValueChange = { if (!transformUndoPushed) { onPushUndo(); transformUndoPushed = true }; updateTransform(oy = it) }, onValueChangeFinished = { transformUndoPushed = false }, valueRange = -400f..400f, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Zoom ${(cur.scale * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(68.dp))
                    Slider(value = cur.scale, onValueChange = { if (!transformUndoPushed) { onPushUndo(); transformUndoPushed = true }; updateTransform(scale = it) }, onValueChangeFinished = { transformUndoPushed = false }, valueRange = 0.25f..3.5f, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rot ${cur.rotationDeg.toInt()}°", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.width(56.dp))
                    Slider(value = cur.rotationDeg, onValueChange = { if (!transformUndoPushed) { onPushUndo(); transformUndoPushed = true }; updateTransform(rot = it) }, onValueChangeFinished = { transformUndoPushed = false }, valueRange = -180f..180f, modifier = Modifier.weight(1f))
                }
            }
        } else if (tabName == "Layer") {
            // Overlay Z-Order Layer Panel (Bring Forward / Send Backward / Hide / Delete)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141824))
                    .border(0.5.dp, NexoraTheme.BorderHairline)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Overlay Layers (Z-Order · Top = Front)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("✓ Done", color = cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onActiveProToolTab(null) })
                }
                if (overlayItems.isEmpty()) {
                    Text("No overlays yet — add a photo/video overlay first.", color = Color(0xFF94A3B8), fontSize = 11.sp)
                } else {
                    overlayItems.sortedByDescending { it.rowIndex }.forEach { ov ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E293B))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${if (ov.visible) "👁" else "🚫"}  L${ov.rowIndex} · ${ov.label}",
                                color = if (ov.visible) Color.White else Color(0xFF64748B),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("▲", color = cyan, fontSize = 13.sp, modifier = Modifier.clickable {
                                    onPushUndo()
                                    onOverlayItems(overlayItems.map { if (it.id == ov.id) it.copy(rowIndex = (it.rowIndex + 1).coerceAtMost(20)) else it })
                                })
                                Text("▼", color = cyan, fontSize = 13.sp, modifier = Modifier.clickable {
                                    onPushUndo()
                                    onOverlayItems(overlayItems.map { if (it.id == ov.id) it.copy(rowIndex = (it.rowIndex - 1).coerceAtLeast(0)) else it })
                                })
                                Text(if (ov.visible) "Hide" else "Show", color = Color(0xFFCBD5E1), fontSize = 10.sp, modifier = Modifier.clickable {
                                    onPushUndo()
                                    onOverlayItems(overlayItems.map { if (it.id == ov.id) it.copy(visible = !it.visible) else it })
                                })
                            }
                        }
                    }
                }
            }
        } else if (target != null) {
            val curExtras = clipProExtrasMap[target.id] ?: ClipProExtras()
            NexoraProToolsPanel(
                activeToolTab = tabName,
                extras = curExtras,
                onUpdate = { updated -> clipProExtrasMap[target.id] = updated },
                onApplySpeedCurve = { preset ->
                    onPushUndo()
                    onClips(clips.map { if (it.id == target.id) it.copy(speed = preset.avgSpeed) else it })
                },
                onClose = { onActiveProToolTab(null) }
            )
        }
    }

    activeBatchBTab?.let { bTab ->
        NexoraBatchBPanel(
            tab = bTab,
            tracks = trackMetas,
            onUpdateTracks = onTrackMetas,
            onNleAction = { action ->
                when (action) {
                    "Ripple Del" -> {
                        val id = selectedClipId ?: activeClip?.id ?: return@NexoraBatchBPanel
                        onPushUndo()
                        val (nc, na) = NexoraNleOps.rippleDeleteVideo(clips, audioClips, id)
                        onClips(nc); onAudioClips(na); onSelectedClipId(null)
                        Toast.makeText(context, "Ripple deleted", Toast.LENGTH_SHORT).show()
                    }
                    "Lift" -> {
                        val id = selectedClipId ?: activeClip?.id ?: return@NexoraBatchBPanel
                        onPushUndo()
                        onClips(com.acf.standalone.v9.timeline.NexoraCanonicalTimelineBridge.liftClip(clips, id))
                        onSelectedClipId(null)
                        Toast.makeText(context, "Clip lifted (gap preserved)", Toast.LENGTH_SHORT).show()
                    }
                    "Extract" -> {
                        val id = selectedClipId ?: activeClip?.id ?: return@NexoraBatchBPanel
                        val (nc, na) = com.acf.standalone.v9.timeline.NexoraCanonicalTimelineBridge.extractClip(clips, audioClips, id, true)
                        if (nc.size != clips.size) {
                            onPushUndo()
                            onClips(nc); onAudioClips(na); onSelectedClipId(null)
                            Toast.makeText(context, "Clip extracted & gap closed", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(context, "Cannot extract last or locked clip", Toast.LENGTH_SHORT).show()
                        }
                    }
                    "Close Gaps" -> {
                        onPushUndo()
                        onClips(com.acf.standalone.v9.timeline.NexoraCanonicalTimelineBridge.closeAllVideoGaps(clips))
                        onAudioClips(com.acf.standalone.v9.timeline.NexoraCanonicalTimelineBridge.closeAllAudioGaps(audioClips))
                        Toast.makeText(context, "All video & audio gaps closed", Toast.LENGTH_SHORT).show()
                    }
                    "Slip -0.5s" -> {
                        val c = selectedClip ?: activeClip ?: return@NexoraBatchBPanel
                        onPushUndo()
                        onClips(com.acf.standalone.v9.timeline.NexoraCanonicalTimelineBridge.slipClip(clips, c.id, -500L))
                    }
                    "Slip +0.5s" -> {
                        val c = selectedClip ?: activeClip ?: return@NexoraBatchBPanel
                        onPushUndo()
                        onClips(com.acf.standalone.v9.timeline.NexoraCanonicalTimelineBridge.slipClip(clips, c.id, 500L))
                    }
                    "Roll -0.3s" -> {
                        onPushUndo()
                        onClips(com.acf.standalone.v9.timeline.NexoraCanonicalTimelineBridge.rollCut(clips, activeClipIndex, -300L))
                    }
                    "Roll +0.3s" -> {
                        onPushUndo()
                        onClips(com.acf.standalone.v9.timeline.NexoraCanonicalTimelineBridge.rollCut(clips, activeClipIndex, 300L))
                    }
                }
            },
            onAddSticker = onAddSticker,
            brushColor = drawBrushColor,
            brushWidth = drawBrushWidth,
            onBrushColor = onDrawBrushColor,
            onBrushWidth = onDrawBrushWidth,
            onUndoStroke = onUndoStroke,
            onClearStrokes = onClearStrokes,
            selectedText = selectedText,
            onUpdateText = { u -> onTextItems(textItems.map { if (it.id == u.id) u else it }) },
            onClose = { onActiveBatchBTab(null) }
        )
    }

    activeParitySheet?.let { pSheet ->
        val target = selectedClip ?: activeClip
        when (pSheet) {
            "ExportSettings" -> NexoraProExportSettingsSheet(
                totalDurationMs = totalVideoMs,
                exportRes = exportRes,
                exportFps = exportFps,
                bitrateMbps = exportBitrateMbps,
                opticalFlow = opticalFlowOn,
                onResChange = onExportRes,
                onFpsChange = onExportFps,
                onBitrateChange = onExportBitrateMbps,
                onOpticalFlowChange = onOpticalFlowOn,
                onClose = { onActiveParitySheet(null) }
            )
            "ProAnim" -> if (target != null) {
                val curExtras = clipProExtrasMap[target.id] ?: ClipProExtras()
                val defaultComboDur = 2500L.coerceIn(300L, target.timelineDurationMs.coerceAtLeast(500L))
                val (combo, dur) = clipComboAnimMap[target.id] ?: (ComboAnimPreset.NONE to defaultComboDur)
                NexoraCapCutAnimSheet(
                    clipDurationMs = target.timelineDurationMs,
                    extras = curExtras,
                    comboPreset = combo,
                    comboDurationMs = dur,
                    onUpdateExtras = { clipProExtrasMap[target.id] = it },
                    onComboChange = { pr, d ->
                        val prevCombo = clipComboAnimMap[target.id]?.first ?: ComboAnimPreset.NONE
                        clipComboAnimMap[target.id] = pr to d
                        // Clear competing catalog anim IDs & reset accidental residual tilt when switching Combo presets
                        if (pr != prevCombo) {
                            clipProExtrasMap[target.id] = (clipProExtrasMap[target.id] ?: ClipProExtras()).copy(
                                proComboAnimId = "",
                                proInAnimId = ""
                            )
                            val r = target.rotationDeg
                            val isRightAngle = listOf(-180f, -90f, 0f, 90f, 180f).any { kotlin.math.abs(r - it) < 0.8f }
                            if (!isRightAngle) {
                                onClips(clips.map { if (it.id == target.id) it.copy(rotationDeg = 0f) else it })
                            }
                        }
                    },
                    onClose = { onActiveParitySheet(null) }
                )
            }
            "ProBeats" -> {
                val beatAudio = selectedAudio
                val wf = beatAudio?.let { waveformCache[it.uri.toString()] }?.takeIf { it.isNotEmpty() }
                    ?: target?.let { waveformCache[it.uri.toString()] }.orEmpty()
                val dur = (beatAudio?.timelineDurationMs ?: target?.timelineDurationMs ?: totalVideoMs).coerceAtLeast(500L)
                NexoraCapCutBeatsSheet(
                    waveform = wf,
                    durationMs = dur,
                    playheadMs = playheadMs,
                    beatsMs = customBeatsMs,
                    autoGenerate = beatsAutoGen,
                    intensity = beatsIntensity,
                    onToggleAuto = { on ->
                        onBeatsAutoGen(on)
                        if (on) {
                            if (wf.isNotEmpty()) {
                                val thr = (0.92f - beatsIntensity * 0.45f).coerceIn(0.4f, 0.92f)
                                onCustomBeatsMs(NexoraAudioTrackEngine.detectBeatsMs(wf, dur, thr))
                            } else if (target != null) {
                                onRunAutoBeats(target, dur)
                            }
                        }
                    },
                    onIntensityChange = { v ->
                        onBeatsIntensity(v)
                        if (beatsAutoGen && wf.isNotEmpty()) {
                            val thr = (0.92f - v * 0.45f).coerceIn(0.4f, 0.92f)
                            onCustomBeatsMs(NexoraAudioTrackEngine.detectBeatsMs(wf, dur, thr))
                        }
                    },
                    onAddManualBeat = {
                        onCustomBeatsMs((customBeatsMs + playheadMs).distinct().sorted())
                    },
                    onClearBeats = { onCustomBeatsMs(emptyList()); onBeatsAutoGen(false) },
                    onClose = { onActiveParitySheet(null) }
                )
            }
            "Stabilize" -> if (target != null) {
                NexoraStabilizeSheet(
                    current = clipStabilizeMap[target.id] ?: StabilizeLevel.NONE,
                    onSelect = { lvl -> clipStabilizeMap[target.id] = lvl },
                    onClose = { onActiveParitySheet(null) }
                )
            }
        }
    }
}


@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun ColumnScope.NexoraPreviewSection(
    isFullscreen: Boolean,
    aspect: PreviewAspect,
    cyan: Color,
    selectedClipId: String?,
    activeLocalClipMs: Long,
    playheadMs: Long,
    clips: List<EditorClip>,
    activeClip: EditorClip?,
    evaluatedTransform: EvaluatedTransform,
    thumbCache: Map<String, List<Bitmap>>,
    canvasBg: CanvasBackgroundState,
    exoPlayer: ExoPlayer,
    activeMainImageBitmap: Bitmap? = null,
    mainImageLoaded: Boolean = true,
    playerErrorBanner: String? = null,
    onDismissPlayerError: () -> Unit = {},
    clipProExtrasMap: Map<String, ClipProExtras>,
    clipComboAnimMap: Map<String, Pair<ComboAnimPreset, Long>>,
    clipStabilizeMap: Map<String, StabilizeLevel> = emptyMap(),
    primaryMediaWidth: Int = 0,
    primaryMediaHeight: Int = 0,
    primaryMediaRotationDeg: Int = 0,
    hideVideoTrack: Boolean,
    hideOverlayTrack: Boolean,
    hideFxTrack: Boolean,
    hideTextTrack: Boolean,
    overlayItems: List<EditorOverlayItem>,
    overlayBitmapCache: Map<String, Bitmap?>,
    selectedOverlayId: String?,
    effectItems: List<EditorEffectItem>,
    textItems: List<EditorTextItem>,
    selectedTextId: String?,
    stickerItems: List<NexoraStickerItem>,
    drawStrokes: List<NexoraDrawStroke>,
    drawModeEnabled: Boolean,
    drawBrushColor: Long,
    drawBrushWidth: Float,
    showMaskGuide: Boolean = false,
    onExitFullscreen: () -> Unit,
    onClearAllSelection: () -> Unit,
    onClips: (List<EditorClip>) -> Unit,
    onSelectOverlay: (String?) -> Unit,
    onOverlayItems: (List<EditorOverlayItem>) -> Unit,
    onSelectText: (String?) -> Unit,
    onTextItems: (List<EditorTextItem>) -> Unit,
    onStickerItems: (List<NexoraStickerItem>) -> Unit,
    onAddStroke: (NexoraDrawStroke) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .background(Color.Black)
            .clickable { if (!isFullscreen) onClearAllSelection() },
        contentAlignment = Alignment.Center
    ) {
        val primaryClip = clips.firstOrNull()
        val lockedRatio = NexoraPreviewGeometry.resolveCanvasAspectRatio(
            selectedAspectRatio = aspect.ratio,
            primaryClipCropRatio = primaryClip?.let { clipProExtrasMap[it.id]?.cropRatio },
            primaryMediaWidth = primaryMediaWidth,
            primaryMediaHeight = primaryMediaHeight,
            rotationDeg = primaryMediaRotationDeg
        )
        val (fitW, fitH) = NexoraPreviewGeometry.fitWithinBounds(
            containerWidth = maxWidth.value,
            containerHeight = maxHeight.value,
            targetRatio = lockedRatio,
            paddingScale = 0.94f
        )
        val previewMod = Modifier.size(width = fitW.dp, height = fitH.dp)
        val sampleThumb = activeClip?.let { thumbCache[it.uri.toString()]?.firstOrNull() }

        val latestClips by rememberUpdatedState(clips)
        val latestActiveClip by rememberUpdatedState(activeClip)
        val latestActiveLocalMs by rememberUpdatedState(activeLocalClipMs)
        var isTransformingPreview by remember { mutableStateOf(false) }
        var liveScaleMul by remember { mutableFloatStateOf(1f) }
        var livePanX by remember { mutableFloatStateOf(0f) }
        var livePanY by remember { mutableFloatStateOf(0f) }
        var liveRotDelta by remember { mutableFloatStateOf(0f) }
        var liveRotationLabel by remember { mutableStateOf("0°") }
        val activeTargetId = selectedClipId ?: activeClip?.id
        Box(
            modifier = previewMod
                .clip(RoundedCornerShape(4.dp))
                .border(if (selectedClipId != null) 1.5.dp else 0.dp, if (selectedClipId != null) cyan else Color.Transparent, RoundedCornerShape(4.dp))
                .pointerInput(activeTargetId) {
                    val targetId = activeTargetId ?: return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var didTransform = false
                        var accZoom = 1f
                        var accPanX = 0f
                        var accPanY = 0f
                        var accRot = 0f
                        val baseClip = latestClips.firstOrNull { it.id == targetId } ?: latestActiveClip
                        val baseEval = baseClip?.let { NexoraKeyframeEngine.evaluate(it, latestActiveLocalMs) }
                        do {
                            val event = awaitPointerEvent()
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val rotChange = event.calculateRotation()
                            if (zoomChange != 1f || panChange.x != 0f || panChange.y != 0f || rotChange != 0f) {
                                // Only hijack gesture when multi-touching or panning while already zoomed in
                                val pointerCount = event.changes.count { it.pressed }
                                val allowDrag = pointerCount >= 2 || ((baseEval?.scale ?: 1f) * accZoom) > 1.03f
                                if (allowDrag) {
                                    didTransform = true
                                    isTransformingPreview = true
                                    accZoom = (accZoom * zoomChange).coerceIn(0.3f, 4.0f)
                                    accPanX = (accPanX + panChange.x).coerceIn(-600f, 600f)
                                    accPanY = (accPanY + panChange.y).coerceIn(-600f, 600f)
                                    // Require intentional 2-finger twist (> 5 deg) so pinch-zoom never accidentally tilts the video!
                                    if (pointerCount >= 2 && (kotlin.math.abs(rotChange) >= 1.5f || kotlin.math.abs(accRot) >= 5f)) {
                                        accRot += rotChange
                                    }
                                    liveScaleMul = accZoom
                                    livePanX = accPanX
                                    livePanY = accPanY
                                    liveRotDelta = if (kotlin.math.abs(accRot) >= 5f) accRot else 0f
                                    var nr = (((baseEval?.rotationDeg ?: 0f) + liveRotDelta) % 360f)
                                    if (nr > 180f) nr -= 360f
                                    if (nr < -180f) nr += 360f
                                    liveRotationLabel = "${nr.toInt()}°"
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })

                        // Commit final transform cleanly ONCE on finger lift (zero 60fps list reallocation!)
                        if (didTransform) {
                            val curClips = latestClips
                            val curLocalMs = latestActiveLocalMs
                            onClips(curClips.map { c ->
                                if (c.id != targetId) c
                                else {
                                    val cur = NexoraKeyframeEngine.evaluate(c, curLocalMs)
                                    val ns = (cur.scale * accZoom).coerceIn(0.3f, 3.5f)
                                    val rawX = (cur.offsetX + accPanX).coerceIn(-450f, 450f)
                                    val rawY = (cur.offsetY + accPanY).coerceIn(-450f, 450f)
                                    val nx = if (kotlin.math.abs(rawX) < 10f) 0f else rawX
                                    val ny = if (kotlin.math.abs(rawY) < 10f) 0f else rawY
                                    val rawRot = if (kotlin.math.abs(accRot) >= 5f) accRot else 0f
                                    var nr = (cur.rotationDeg + rawRot) % 360f
                                    if (nr > 180f) nr -= 360f
                                    if (nr < -180f) nr += 360f
                                    val snappedR = listOf(-180f, -90f, 0f, 90f, 180f).firstOrNull { kotlin.math.abs(nr - it) < 4f } ?: nr
                                    if (c.keyframes.isNotEmpty()) {
                                        val updatedKfs = NexoraKeyframeEngine.upsertKeyframe(
                                            c, curLocalMs, ns, nx, ny, snappedR, cur.opacity
                                        )
                                        c.copy(scale = ns, offsetX = nx, offsetY = ny, rotationDeg = snappedR, keyframes = updatedKfs)
                                    } else {
                                        c.copy(scale = ns, offsetX = nx, offsetY = ny, rotationDeg = snappedR)
                                    }
                                }
                            })
                        }
                        liveScaleMul = 1f
                        livePanX = 0f
                        livePanY = 0f
                        liveRotDelta = 0f
                        isTransformingPreview = false
                    }
                }
        ) {
            NexoraCanvasBackgroundLayer(bg = canvasBg, sampleThumb = sampleThumb)

            val liveAnim = activeClip?.let { ac ->
                val ex = clipProExtrasMap[ac.id] ?: ClipProExtras()
                val defaultComboDur = 2500L.coerceIn(300L, ac.timelineDurationMs.coerceAtLeast(500L))
                val (comboPr, comboDur) = clipComboAnimMap[ac.id] ?: (ComboAnimPreset.NONE to defaultComboDur)
                evaluateClipAnimCombined(ex.anim, comboPr, comboDur, activeLocalClipMs, ac.timelineDurationMs)
            } ?: LiveAnimDelta()

            val proAnimFrame = activeClip?.let { ac ->
                val ex = clipProExtrasMap[ac.id] ?: ClipProExtras()
                if (ex.proInAnimId.isNotBlank() || ex.proOutAnimId.isNotBlank() || ex.proComboAnimId.isNotBlank()) {
                    com.acf.standalone.v9.engine.NexoraProCatalogEngineBridge.evaluateCombinedAnimations(
                        inAnimId = ex.proInAnimId,
                        outAnimId = ex.proOutAnimId,
                        comboAnimId = ex.proComboAnimId,
                        localMs = activeLocalClipMs,
                        clipDurMs = ac.timelineDurationMs,
                        animDurMs = ex.anim.durationMs
                    )
                } else null
            }

            val proTransitionFrame = activeClip?.let { ac ->
                val idx = clips.indexOfFirst { it.id == ac.id }
                val ex = clipProExtrasMap[ac.id] ?: ClipProExtras()
                val prevEx = if (idx > 0) clipProExtrasMap[clips[idx - 1].id] else null
                val outEval = if (ex.proOutTransitionId.isNotBlank()) {
                    com.acf.standalone.v9.engine.NexoraABTransitionPlanner.evaluateOutgoing(
                        ex.proOutTransitionId, activeLocalClipMs, ac.timelineDurationMs, ex.proTransitionDurationMs
                    )
                } else null
                val inEval = if (prevEx != null && prevEx.proOutTransitionId.isNotBlank()) {
                    com.acf.standalone.v9.engine.NexoraABTransitionPlanner.evaluateIncoming(
                        prevEx.proOutTransitionId, activeLocalClipMs, ac.timelineDurationMs, prevEx.proTransitionDurationMs
                    )
                } else null
                outEval?.frame ?: inEval?.frame
            }

            val activeFxItemsOuter = if (hideFxTrack || activeClip?.isGap == true) emptyList()
            else effectItems.filter { playheadMs in it.startTimelineMs..it.endTimelineMs }
            val shakeFxIntensity = activeFxItemsOuter.firstOrNull { it.preset == EffectPreset.SHAKE }?.intensity ?: 0f
            val blurFxIntensity = activeFxItemsOuter.firstOrNull { it.preset == EffectPreset.BLUR_SOFT }?.intensity ?: 0f
            val shakeSec = playheadMs / 1000f
            val shakeOffsetX = if (shakeFxIntensity > 0.02f) kotlin.math.sin(shakeSec * 48f) * 14f * shakeFxIntensity else 0f
            val shakeOffsetY = if (shakeFxIntensity > 0.02f) kotlin.math.cos(shakeSec * 41f) * 9f * shakeFxIntensity else 0f
            val shakeZoom = if (shakeFxIntensity > 0.02f) 1f + 0.05f * shakeFxIntensity else 1f

            Box(
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).graphicsLayer {
                    clip = true
                    val stabZoom = when (activeClip?.let { clipStabilizeMap[it.id] }) {
                        StabilizeLevel.MINIMAL -> 1.04f
                        StabilizeLevel.RECOMMENDED -> 1.08f
                        StabilizeLevel.MOST_STABLE -> 1.14f
                        else -> 1f
                    }
                    val pZoom = proAnimFrame?.zoom ?: 1f
                    val pTx = proAnimFrame?.txPx ?: 0f
                    val pTy = proAnimFrame?.tyPx ?: 0f
                    val pRot = proAnimFrame?.rotDeg ?: 0f
                    val pAlpha = proAnimFrame?.alpha ?: 1f
                    val tScale = proTransitionFrame?.scale ?: 1f
                    val tRot = proTransitionFrame?.rotationDeg ?: 0f
                    val tShiftPx = (proTransitionFrame?.shiftX ?: 0f) * size.width
                    val tAlpha = proTransitionFrame?.alpha ?: 1f
                    val tFlipX = if (proTransitionFrame?.flipX == true) -1f else 1f
                    val tFlipY = if (proTransitionFrame?.flipY == true) -1f else 1f
                    val finalScale = (evaluatedTransform.scale * liveScaleMul).coerceIn(0.3f, 3.5f)
                    // Cap combined auto zoom (Shake + Stabilize + Combo + Transition) to avoid extreme over-zoom & cropped lyrics
                    val autoZoom = (liveAnim.scaleMul * pZoom * tScale * stabZoom * shakeZoom).coerceIn(0.85f, 1.18f)
                    scaleX = finalScale * autoZoom * (if (activeClip?.flipH == true) -1f else 1f) * tFlipX
                    scaleY = finalScale * autoZoom * tFlipY
                    translationX = evaluatedTransform.offsetX + livePanX + liveAnim.offsetXPx + pTx + tShiftPx + shakeOffsetX
                    translationY = evaluatedTransform.offsetY + livePanY + pTy + shakeOffsetY
                    rotationZ = evaluatedTransform.rotationDeg + liveRotDelta + liveAnim.rotationDeg + pRot + tRot
                    alpha = if (hideVideoTrack || activeClip == null || activeClip?.isGap == true) 0f else if (activeClip?.disabled == true) 0.15f else (evaluatedTransform.opacity * liveAnim.alphaMul * pAlpha * tAlpha).coerceIn(0.05f, 1f)
                }
            ) {
                val activeFxId = if (hideFxTrack) "" else activeClip?.let { clipProExtrasMap[it.id]?.proFxId }.orEmpty()
                val activeFilterName = activeClip?.filter?.name ?: "NONE"
                val activeFilterInt = activeClip?.filterIntensity ?: 0.7f
                val activeAdj = activeClip?.adjust ?: ColorAdjustState()
                val activeFxMatrix = remember(
                    activeFxId,
                    activeFilterName,
                    activeFilterInt,
                    activeAdj.brightness,
                    activeAdj.contrast,
                    activeAdj.saturation,
                    activeAdj.warmth,
                    activeAdj.autoEnhance
                ) {
                    com.acf.standalone.v9.engine.NexoraLiveColorFilterEngine.buildCombinedMatrix(
                        filterName = activeFilterName,
                        filterIntensity = activeFilterInt,
                        brightness = activeAdj.brightness,
                        contrastDelta = activeAdj.contrast,
                        saturationDelta = activeAdj.saturation,
                        warmthValue = activeAdj.warmth,
                        autoEnhance = activeAdj.autoEnhance,
                        fxPresetId = activeFxId
                    )
                }
                AndroidView(
                    factory = { ctx -> TextureView(ctx).also { tv -> exoPlayer.setVideoTextureView(tv) } },
                    update = { tv ->
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                            val colorEff = activeFxMatrix?.let { m ->
                                android.graphics.RenderEffect.createColorFilterEffect(
                                    android.graphics.ColorMatrixColorFilter(m)
                                )
                            }
                            val blurPx = (blurFxIntensity * 24f).coerceIn(0f, 28f)
                            val blurEff = if (blurPx > 0.5f) {
                                android.graphics.RenderEffect.createBlurEffect(
                                    blurPx, blurPx, android.graphics.Shader.TileMode.CLAMP
                                )
                            } else null
                            val finalEff = when {
                                blurEff != null && colorEff != null -> android.graphics.RenderEffect.createChainEffect(blurEff, colorEff)
                                blurEff != null -> blurEff
                                else -> colorEff
                            }
                            tv.setRenderEffect(finalEff)
                        }
                    },
                    onRelease = { tv -> exoPlayer.clearVideoTextureView(tv) },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = if (activeClip?.isImage == true) 0f else 1f }
                )
                if (activeClip?.isImage == true) {
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                        if (activeMainImageBitmap != null && !activeMainImageBitmap.isRecycled) {
                            Image(
                                bitmap = activeMainImageBitmap.asImageBitmap(),
                                contentDescription = activeClip.label,
                                contentScale = ContentScale.Fit,
                                colorFilter = activeFxMatrix?.let { m ->
                                    androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                                        androidx.compose.ui.graphics.ColorMatrix(m)
                                    )
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (mainImageLoaded) {
                            Box(
                                modifier = Modifier.fillMaxSize().background(Color(0xFF111827)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Image load nahi ho saka — Replace ya Remove karo",
                                    color = Color(0xFFFCA5A5),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
                // Render adjustment Vignette once here; timeline FX overlays (Cinema Bars, Sepia, Cyber, Flash, Neon, Glitch, VHS, Vignette FX)
                // render exclusively inside NexoraPreviewLayersOverlay to eliminate double-rendered stacked alpha/scanlines!
                if (activeAdj.vignette > 0.01f && activeClip?.isGap != true) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = (activeAdj.vignette * 0.85f).coerceIn(0f, 0.85f))
                                    )
                                )
                            )
                    )
                }
                // Software blur haze fallback for Image clips & pre-API 31 devices (API 31+ Video uses real GPU RenderEffect.createBlurEffect)
                if (blurFxIntensity > 0.02f && (activeClip?.isImage == true || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = (blurFxIntensity * 0.28f).coerceIn(0.06f, 0.30f)))
                    )
                }
                if (playerErrorBanner != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC7F1D1D))
                            .clickable(onClick = onDismissPlayerError)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("$playerErrorBanner  ✕", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                NexoraColorAndFilterOverlay(clip = activeClip)
                activeClip?.let { ac ->
                    clipProExtrasMap[ac.id]?.let { ex ->
                        if (!hideFxTrack && ex.proFxId.isNotBlank()) {
                            NexoraLiveFxPreviewOverlay(fxId = ex.proFxId, playheadMs = playheadMs)
                        }
                        NexoraMaskPreviewOverlay(mask = ex.mask, showGuide = showMaskGuide)
                        NexoraChromaPreviewOverlay(
                            enabled = ex.chromaEnabled,
                            chromaColor = ex.chromaColor,
                            strength = ex.chromaStrength
                        )
                    }
                    NexoraTransitionPreviewOverlay(
                        transition = ac.outTransition,
                        localClipMs = activeLocalClipMs,
                        clipDurationMs = ac.timelineDurationMs
                    )
                }
                activeClip?.let { ac ->
                    NexoraCanvasSnapCrosshairs(
                        offsetX = ac.offsetX,
                        offsetY = ac.offsetY,
                        isSelected = isTransformingPreview
                    )
                    if (isTransformingPreview) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp)
                                .background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(liveRotationLabel, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            NexoraPreviewLayersOverlay(
                playheadMs = playheadMs,
                clips = clips,
                overlays = if (hideOverlayTrack) emptyList() else overlayItems,
                overlayBitmaps = overlayBitmapCache,
                selectedOverlayId = selectedOverlayId,
                effects = if (hideFxTrack) emptyList() else effectItems,
                texts = if (hideTextTrack) emptyList() else textItems,
                selectedTextId = selectedTextId,
                onSelectOverlay = onSelectOverlay,
                onDragOverlay = { id, dx, dy ->
                    onOverlayItems(overlayItems.map {
                        if (it.id == id) it.copy(xNorm = (it.xNorm + dx).coerceIn(-0.45f, 0.45f), yNorm = (it.yNorm + dy).coerceIn(-0.45f, 0.45f)) else it
                    })
                },
                onSelectText = onSelectText,
                onDragText = { id, dx, dy ->
                    onTextItems(textItems.map {
                        if (it.id == id) it.copy(xNorm = (it.xNorm + dx).coerceIn(-0.45f, 0.45f), yNorm = (it.yNorm + dy).coerceIn(-0.45f, 0.45f)) else it
                    })
                }
            )

            NexoraStickerAndDrawPreviewOverlay(
                playheadMs = playheadMs,
                stickers = stickerItems,
                strokes = drawStrokes,
                drawModeEnabled = drawModeEnabled,
                activeBrushColor = drawBrushColor,
                activeBrushWidth = drawBrushWidth,
                onDragSticker = { id, dx, dy ->
                    onStickerItems(stickerItems.map {
                        if (it.id == id) it.copy(xNorm = (it.xNorm + dx).coerceIn(-0.45f, 0.45f), yNorm = (it.yNorm + dy).coerceIn(-0.45f, 0.45f)) else it
                    })
                },
                onAddStroke = onAddStroke
            )
        }

        if (isFullscreen) {
            Box(
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).clip(RoundedCornerShape(10.dp))
                    .background(Color.Black.copy(alpha = 0.65f)).clickable(onClick = onExitFullscreen).padding(horizontal = 12.dp, vertical = 8.dp)
            ) { Text("Exit Fullscreen", color = Color.White, fontSize = 12.sp) }
        }
    }
}


@Composable
private fun NexoraEditorTopBar(
    initialLabel: String,
    exportRes: String,
    exportFps: Int,
    purple: Color,
    cyan: Color,
    onClose: () -> Unit,
    onToggleExportSettings: () -> Unit,
    onOpenGemini: () -> Unit = {},
    onOpenCatalog: () -> Unit = {},
    onExportClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(StudioColors.BgObsidian)
            .border(0.5.dp, StudioColors.BorderHairline)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val context = LocalContext.current
        Row(
            modifier = Modifier.weight(1f).padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(StudioColors.SurfaceCard)
                    .border(1.dp, StudioColors.BorderHairline, CircleShape)
                    .clickable {
                        StudioHaptics.tap(context)
                        onClose()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StudioColors.TextPrimary, modifier = Modifier.size(18.dp))
            }
            Text(initialLabel, color = StudioColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioColors.Violet.copy(alpha = 0.16f))
                    .border(1.dp, StudioColors.Violet.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .clickable {
                        StudioHaptics.tap(context)
                        onOpenGemini()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = "AI SUSHANT", tint = StudioColors.Violet, modifier = Modifier.size(17.dp))
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioColors.SurfaceCard)
                    .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(10.dp))
                    .clickable {
                        StudioHaptics.tap(context)
                        onToggleExportSettings()
                    }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("$exportRes · ${exportFps}fps", color = StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = StudioColors.TextMuted, modifier = Modifier.size(14.dp))
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioColors.Cyan)
                    .clickable {
                        StudioHaptics.heavy(context)
                        onExportClick()
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) { Text("Export", color = StudioColors.BgObsidian, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
    }
}


@Composable
private fun NexoraEditorTransportBar(
    context: Context,
    cyan: Color,
    playheadMs: Long,
    totalDurationMs: Long,
    isPlaying: Boolean,
    selectedClipId: String?,
    selectedClip: EditorClip?,
    clips: List<EditorClip>,
    magneticSnap: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    onFullscreen: () -> Unit,
    onJumpPrev: () -> Unit,
    onJumpNext: () -> Unit,
    onStepFramePrev: () -> Unit = {},
    onStepFrameNext: () -> Unit = {},
    onPlayPause: () -> Unit,
    onToggleSnap: () -> Unit,
    onPushUndo: () -> Unit,
    onClips: (List<EditorClip>) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(StudioColors.BgObsidian)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                imageVector = Icons.Rounded.Fullscreen,
                contentDescription = "Fullscreen",
                tint = StudioColors.TextPrimary,
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { StudioHaptics.tap(context); onFullscreen() }
                    .padding(2.dp)
            )
            Text(
                "${formatTimecode(playheadMs)} / ${formatTimecode(totalDurationMs)}",
                color = StudioColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                Icons.Rounded.SkipPrevious, contentDescription = "Prev cut",
                tint = StudioColors.TextSecondary,
                modifier = Modifier.size(24.dp).clip(CircleShape).clickable { StudioHaptics.tick(context); onJumpPrev() }.padding(2.dp)
            )
            Text("1f", color = StudioColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { StudioHaptics.tick(context); onStepFramePrev() }.padding(horizontal = 3.dp, vertical = 2.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(StudioColors.SurfaceElevated)
                    .border(1.dp, StudioColors.BorderHairline, CircleShape)
                    .clickable { StudioHaptics.tap(context); onPlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = StudioColors.Cyan,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text("1f", color = StudioColors.TextMuted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(4.dp)).clickable { StudioHaptics.tick(context); onStepFrameNext() }.padding(horizontal = 3.dp, vertical = 2.dp))
            Icon(
                Icons.Rounded.SkipNext, contentDescription = "Next cut",
                tint = StudioColors.TextSecondary,
                modifier = Modifier.size(24.dp).clip(CircleShape).clickable { StudioHaptics.tick(context); onJumpNext() }.padding(2.dp)
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (selectedClipId != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF3B1D38))
                        .border(1.dp, Color(0xFFEC4899), RoundedCornerShape(8.dp))
                        .clickable {
                            StudioHaptics.tick(context)
                            val c = selectedClip ?: return@clickable
                            val idx = clips.indexOfFirst { it.id == c.id }
                            val clipStart = clips.take(idx).sumOf { it.timelineDurationMs }
                            val localMs = (playheadMs - clipStart).coerceIn(0L, c.timelineDurationMs)
                            onPushUndo()
                            val existing = c.keyframes.find { abs(it.timeMs - localMs) < 120L }
                            val updatedKfs = if (existing != null) c.keyframes - existing else {
                                val ev = NexoraKeyframeEngine.evaluate(c, localMs)
                                NexoraKeyframeEngine.upsertKeyframe(c, localMs, ev.scale, ev.offsetX, ev.offsetY, ev.rotationDeg, ev.opacity)
                            }
                            onClips(clips.map { if (it.id == c.id) it.copy(keyframes = updatedKfs) else it })
                            Toast.makeText(context, if (existing != null) "Keyframe removed" else "Keyframe added (pinch/drag video)", Toast.LENGTH_SHORT).show()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Diamond, contentDescription = "Keyframe", tint = Color(0xFFF472B6), modifier = Modifier.size(16.dp))
                }
            }
            Icon(
                imageVector = Icons.Rounded.GridOn,
                contentDescription = "Snap",
                tint = if (magneticSnap) StudioColors.Cyan else StudioColors.TextMuted,
                modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).clickable { StudioHaptics.tick(context); onToggleSnap() }.padding(2.dp)
            )
            Icon(
                imageVector = Icons.Rounded.Undo,
                contentDescription = "Undo",
                tint = if (canUndo) StudioColors.TextPrimary else Color(0xFF334155),
                modifier = Modifier.size(22.dp).clip(CircleShape).clickable(enabled = canUndo) { StudioHaptics.tap(context); onUndo() }.padding(2.dp)
            )
            Icon(
                imageVector = Icons.Rounded.Redo,
                contentDescription = "Redo",
                tint = if (canRedo) StudioColors.TextPrimary else Color(0xFF334155),
                modifier = Modifier.size(22.dp).clip(CircleShape).clickable(enabled = canRedo) { StudioHaptics.tap(context); onRedo() }.padding(2.dp)
            )
        }
    }
}
