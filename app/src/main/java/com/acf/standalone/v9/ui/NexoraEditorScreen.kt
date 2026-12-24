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
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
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
import com.acf.standalone.v9.engine.NexoraBugDetector
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun NexoraEditorScreen(
    initialUri: Uri,
    initialLabel: String,
    initialToolId: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val initialDuration = remember(initialUri) { NexoraAudioTrackEngine.probeDurationMs(context, initialUri) }
    var clips by remember {
        mutableStateOf(
            listOf(
                EditorClip(
                    uri = initialUri,
                    label = initialLabel,
                    sourceDurationMs = initialDuration,
                    trimStartMs = 0L,
                    trimEndMs = initialDuration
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
    var isFullscreen by remember { mutableStateOf(false) }
    var aspect by remember { mutableStateOf(PreviewAspect.ORIGINAL) }
    var canvasBg by remember { mutableStateOf(CanvasBackgroundState()) }
    var toolbarMode by remember { mutableStateOf(ToolbarMode.MAIN) }
    var activeSheet by remember { mutableStateOf(EditorSubSheet.NONE) }
    var exportRes by remember { mutableStateOf("1080P") }
    var exportFps by remember { mutableIntStateOf(30) }
    var coverPreview by remember { mutableStateOf<Bitmap?>(null) }
    val clipProExtrasMap = remember { mutableStateMapOf<String, ClipProExtras>() }
    var activeProToolTab by remember { mutableStateOf<String?>(null) }
    var activeBatchBTab by remember { mutableStateOf<String?>(null) }
    var activeParitySheet by remember { mutableStateOf<String?>(null) }
    var exportBitrateMbps by remember { mutableIntStateOf(19) }
    var opticalFlowOn by remember { mutableStateOf(false) }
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
                clips = saved.clips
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
        mainTrackMuted, audioTrackMuted, audioTrackSolo, aspect, canvasBg
    )

    fun pushUndo() {
        history.push(currentSnapshot())
        historyTick++
    }

    LaunchedEffect(clipProExtrasMap.toMap(), trackMetas, stickerItems, drawStrokes) {
        delay(1200L)
        withContext(Dispatchers.IO) {
            NexoraExtrasPersistence.save(
                context,
                projectKey,
                SavedExtrasState(
                    clipExtras = clipProExtrasMap.toMap(),
                    tracks = trackMetas,
                    stickers = stickerItems,
                    strokes = drawStrokes
                )
            )
        }
    }

    val totalVideoMs = remember(clips) { clips.sumOf { it.timelineDurationMs }.coerceAtLeast(500L) }
    val totalAudioMs = remember(audioClips) { audioClips.maxOfOrNull { it.endTimelineMs } ?: 0L }
    val totalTextMs = remember(textItems) { textItems.maxOfOrNull { it.endTimelineMs } ?: 0L }
    val totalFxMs = remember(effectItems) { effectItems.maxOfOrNull { it.endTimelineMs } ?: 0L }
    val totalOvMs = remember(overlayItems) { overlayItems.maxOfOrNull { it.endTimelineMs } ?: 0L }
    val totalDurationMs = maxOf(totalVideoMs, totalAudioMs, totalTextMs, totalFxMs, totalOvMs, 500L)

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

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                if (!playing && activeClip?.isFreezeFrame != true) isPlaying = false
            }
            override fun onPlayerError(error: PlaybackException) {
                NexoraBugDetector.report(
                    context = context,
                    category = "PLAYER",
                    action = "exoPlayer.onPlayerError",
                    reason = "${error.errorCodeName}: ${error.message}",
                    throwable = error,
                    extraState = "clip=${activeClip?.label}, playhead=$playheadMs, total=$totalDurationMs"
                )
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

    LaunchedEffect(activeClip?.id, activeClip?.uri, activeClip?.trimStartMs, activeClip?.trimEndMs, activeClip?.isFreezeFrame) {
        val c = activeClip ?: return@LaunchedEffect
        val key = "${c.id}_${c.uri}_${c.trimStartMs}_${c.trimEndMs}_${c.isFreezeFrame}"
        if (loadedVideoKey != key) {
            loadedVideoKey = key
            exoPlayer.setMediaItem(MediaItem.fromUri(c.uri))
            exoPlayer.prepare()
            val (_, srcPos) = clipAtTimelineMs(playheadMs)
            exoPlayer.seekTo(srcPos)
        }
    }

    LaunchedEffect(activeClip?.volume, activeClip?.muted, activeClip?.speed, mainTrackMuted, audioTrackSolo) {
        val c = activeClip ?: return@LaunchedEffect
        exoPlayer.volume = if (mainTrackMuted || c.muted || audioTrackSolo || c.isFreezeFrame) 0f else c.volume.coerceIn(0f, 1f)
        exoPlayer.setPlaybackSpeed(c.speed.coerceIn(0.25f, 4f))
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
            val key = "${c.id}_${c.uri}_${c.trimStartMs}_${c.trimEndMs}_${c.isFreezeFrame}"
            if (loadedVideoKey != key) {
                loadedVideoKey = key
                exoPlayer.setMediaItem(MediaItem.fromUri(c.uri))
                exoPlayer.prepare()
            }
            exoPlayer.seekTo(srcPos)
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
            audioPlayer.seekTo(audioSrc)
        }
    }

    fun startOrPausePlayback() {
        if (isPlaying) {
            isPlaying = false; exoPlayer.pause(); audioPlayer.pause()
        } else {
            if (playheadMs >= totalDurationMs - 50L) seekTimelineTo(0L)
            isPlaying = true
            if (activeClip?.isFreezeFrame != true) exoPlayer.play()
            if (activeAudioClip != null && !audioTrackMuted) audioPlayer.play()
        }
    }

    LaunchedEffect(isPlaying, clips, audioClips, loopPlayback, audioTrackMuted) {
        while (isPlaying) {
            val c = activeClip
            val a = audioClips.firstOrNull { playheadMs in it.startTimelineMs..it.endTimelineMs }

            if (a != null && !audioTrackMuted && !a.muted) {
                val localA = (playheadMs - a.startTimelineMs).coerceAtLeast(0L)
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
                if (c.isFreezeFrame) {
                    if (exoPlayer.isPlaying) exoPlayer.pause()
                    val nextMs = playheadMs + 33L
                    val clipEnd = clips.take(activeClipIndex + 1).sumOf { it.timelineDurationMs }
                    if (nextMs >= clipEnd) {
                        val nextIdx = activeClipIndex + 1
                        if (nextIdx < clips.size) {
                            seekTimelineTo(clipEnd)
                            if (!clips[nextIdx].isFreezeFrame) exoPlayer.play()
                        } else if (loopPlayback) {
                            seekTimelineTo(0L); exoPlayer.play()
                        } else {
                            isPlaying = false; audioPlayer.pause(); seekTimelineTo(0L)
                        }
                    } else playheadMs = nextMs
                } else {
                    if (!exoPlayer.isPlaying) exoPlayer.play()
                    val srcPos = exoPlayer.currentPosition
                    if (srcPos >= c.trimEndMs - 35L) {
                        val nextIdx = activeClipIndex + 1
                        if (nextIdx < clips.size) {
                            val nextStart = clips.take(nextIdx).sumOf { it.timelineDurationMs }
                            seekTimelineTo(nextStart)
                            if (!clips[nextIdx].isFreezeFrame) exoPlayer.play()
                        } else if (loopPlayback) {
                            seekTimelineTo(0L); exoPlayer.play()
                        } else {
                            exoPlayer.pause(); audioPlayer.pause(); isPlaying = false; seekTimelineTo(0L)
                        }
                    } else {
                        val clipStart = clips.take(activeClipIndex).sumOf { it.timelineDurationMs }
                        val localMs = ((srcPos - c.trimStartMs).coerceAtLeast(0L) / c.speed).toLong()
                        playheadMs = (clipStart + localMs).coerceIn(0L, totalDurationMs)
                    }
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
        if (isPlaying && !isUserScrubbing) {
            val targetPx = with(density) { ((playheadMs / 1000f) * pxPerSec).dp.toPx() }.roundToInt()
            timelineScroll.scrollTo(targetPx.coerceIn(0, timelineScroll.maxValue))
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
            seekTimelineTo(targetMs)
        } else isUserScrubbing = false
    }

    // Caches
    val thumbCache = remember { mutableStateMapOf<String, List<Bitmap>>() }
    LaunchedEffect(clips.map { it.uri.toString() }.distinct()) {
        clips.map { it.uri }.distinct().forEach { uri ->
            val key = uri.toString()
            if (!thumbCache.containsKey(key)) {
                thumbCache[key] = withContext(Dispatchers.IO) { extractFilmstripThumbs(context, uri, 6) }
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
            val dur = NexoraAudioTrackEngine.probeDurationMs(context, uri)
            val name = queryFileName(context, uri)
            pushUndo()
            if (replaceMode && selectedClipId != null) {
                clips = clips.map { if (it.id == selectedClipId) EditorClip(uri = uri, label = name, sourceDurationMs = dur) else it }
            } else {
                val added = EditorClip(uri = uri, label = name, sourceDurationMs = dur)
                clips = clips + added; clearAllSelection(); selectedClipId = added.id
            }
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
                "Video" -> clips = clips.map { if (it.id == entry.id) it.copy(uri = uri) else it }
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
        val left = target.copy(trimEndMs = srcPos)
        val right = target.copy(id = UUID.randomUUID().toString(), trimStartMs = srcPos, keyframes = emptyList())
        val m = clips.toMutableList(); m[idx] = left; m.add(idx + 1, right)
        clips = m; selectedClipId = right.id
    }

    fun freezeCurrentFrame() {
        val (idx, srcPos) = clipAtTimelineMs(playheadMs)
        val target = clips.getOrNull(idx) ?: return
        pushUndo()
        val freezeClip = target.copy(id = UUID.randomUUID().toString(), label = "Freeze", isFreezeFrame = true, freezeAtMs = srcPos, freezeDurationMs = 3000L, muted = true, keyframes = emptyList())
        val m = clips.toMutableList()
        if (!target.isFreezeFrame && srcPos - target.trimStartMs > 250L && target.trimEndMs - srcPos > 250L) {
            m[idx] = target.copy(trimEndMs = srcPos); m.add(idx + 1, freezeClip); m.add(idx + 2, target.copy(id = UUID.randomUUID().toString(), trimStartMs = srcPos))
        } else m.add(idx + 1, freezeClip)
        clips = m; selectedClipId = freezeClip.id
    }

    fun extractAudioFromSelectedVideo(unlink: Boolean) {
        val idx = clips.indexOfFirst { it.id == selectedClipId }.takeIf { it >= 0 } ?: activeClipIndex
        val c = clips.getOrNull(idx) ?: return
        val startMs = clips.take(idx).sumOf { it.timelineDurationMs }
        pushUndo()
        clips = clips.map { if (it.id == c.id) it.copy(muted = true) else it }
        val extracted = EditorAudioClip(uri = c.uri, label = c.label, kind = AudioTrackKind.EXTRACTED, startTimelineMs = startMs, sourceDurationMs = c.sourceDurationMs, trimStartMs = c.trimStartMs, trimEndMs = c.trimEndMs, speed = c.speed.coerceIn(0.5f, 2f), linkedVideoClipId = if (unlink) null else c.id)
        audioClips = audioClips + extracted; clearAllSelection(); selectedAudioClipId = extracted.id
    }

    fun runOfflineAutoCut() {
        val target = selectedClip ?: activeClip ?: return
        if (target.isFreezeFrame) {
            Toast.makeText(context, "Freeze frame pe AutoCut nahi chalega", Toast.LENGTH_SHORT).show()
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
                Toast.makeText(context, "Clear beats nahi mile — clip normal hai", Toast.LENGTH_SHORT).show()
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
        val a = selectedAudio ?: return
        val localMs = playheadMs - a.startTimelineMs
        if (localMs < 250L || a.timelineDurationMs - localMs < 250L) return
        val splitSrc = (a.trimStartMs + (localMs * a.speed).toLong()).coerceIn(a.trimStartMs + 200L, a.trimEndMs - 200L)
        pushUndo()
        val idx = audioClips.indexOfFirst { it.id == a.id }
        val m = audioClips.toMutableList()
        m[idx] = a.copy(trimEndMs = splitSrc)
        val right = a.copy(id = UUID.randomUUID().toString(), startTimelineMs = playheadMs, trimStartMs = splitSrc, beatMarkersMs = emptyList())
        m.add(idx + 1, right); audioClips = m; selectedAudioClipId = right.id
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

    val obsidian = Color(0xFF0A0C12)
    val surface = Color(0xFF141824)
    val cyan = Color(0xFF22D3EE)
    val purple = Color(0xFF8B5CF6)
    val orange = Color(0xFFF97316)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(obsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // === 1. TOP BAR ===
        if (!isFullscreen) {
            Row(
                modifier = Modifier.fillMaxWidth().height(50.dp).background(Color(0xFF0E111A)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF1E2433)).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                        Text("✕", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(initialLabel, color = Color(0xFFCBD5E1), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 115.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF1E2433))
                            .clickable { activeProToolTab = null; activeBatchBTab = null; activeParitySheet = if (activeParitySheet == "ExportSettings") null else "ExportSettings" }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("$exportRes · ${exportFps}fps ▾", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }

                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Brush.linearGradient(listOf(purple, cyan)))
                            .clickable {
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
                                        mainTrackMuted = mainTrackMuted,
                                        audioTrackMuted = audioTrackMuted,
                                        aspect = aspect,
                                        canvasBg = canvasBg,
                                        exportRes = exportRes,
                                        exportFps = exportFps,
                                        clipExtras = clipProExtrasMap.toMap(),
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
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) { Text("Export", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // === 2. LIVE PREVIEW CANVAS + BACKGROUND + KEYFRAME PINCH/DRAG + COLOR GRADING ===
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (isFullscreen) 1f else 0.85f)
                .background(Color.Black)
                .clickable { if (!isFullscreen) clearAllSelection() },
            contentAlignment = Alignment.Center
        ) {
            val previewMod = if (aspect.ratio != null) Modifier.fillMaxHeight(0.94f).aspectRatio(aspect.ratio!!)
            else Modifier.fillMaxSize(0.94f)

            val sampleThumb = activeClip?.let { thumbCache[it.uri.toString()]?.firstOrNull() }

            Box(
                modifier = previewMod
                    .clip(RoundedCornerShape(4.dp))
                    .border(if (selectedClipId != null) 1.5.dp else 0.dp, if (selectedClipId != null) cyan else Color.Transparent, RoundedCornerShape(4.dp))
                    .pointerInput(selectedClipId, activeLocalClipMs) {
                        if (selectedClipId != null) {
                            detectTransformGestures { _, pan, zoom, rotation ->
                                val id = selectedClipId ?: return@detectTransformGestures
                                clips = clips.map { c ->
                                    if (c.id != id) c
                                    else {
                                        val cur = NexoraKeyframeEngine.evaluate(c, activeLocalClipMs)
                                        val ns = (cur.scale * zoom).coerceIn(0.3f, 3.0f)
                                        val nx = (cur.offsetX + pan.x).coerceIn(-450f, 450f)
                                        val ny = (cur.offsetY + pan.y).coerceIn(-450f, 450f)
                                        val nr = (cur.rotationDeg + rotation) % 360f
                                        if (c.keyframes.isNotEmpty()) {
                                            val updatedKfs = NexoraKeyframeEngine.upsertKeyframe(
                                                c, activeLocalClipMs, ns, nx, ny, nr, cur.opacity
                                            )
                                            c.copy(scale = ns, offsetX = nx, offsetY = ny, rotationDeg = nr, keyframes = updatedKfs)
                                        } else {
                                            c.copy(scale = ns, offsetX = nx, offsetY = ny, rotationDeg = nr)
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                // Canvas Background (Black / Solid / Gradient / Blur)
                NexoraCanvasBackgroundLayer(bg = canvasBg, sampleThumb = sampleThumb)

                // Keyframe-Interpolated + Live In/Out/Combo Animated Video Surface
                val liveAnim = activeClip?.let { ac ->
                    val ex = clipProExtrasMap[ac.id] ?: ClipProExtras()
                    val (comboPr, comboDur) = clipComboAnimMap[ac.id] ?: (ComboAnimPreset.NONE to ac.timelineDurationMs)
                    evaluateClipAnimCombined(ex.anim, comboPr, comboDur, activeLocalClipMs, ac.timelineDurationMs)
                } ?: LiveAnimDelta()
                Box(
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = evaluatedTransform.scale * liveAnim.scaleMul * (if (activeClip?.flipH == true) -1f else 1f)
                        scaleY = evaluatedTransform.scale * liveAnim.scaleMul
                        translationX = evaluatedTransform.offsetX + liveAnim.offsetXPx
                        translationY = evaluatedTransform.offsetY
                        rotationZ = evaluatedTransform.rotationDeg + liveAnim.rotationDeg
                        alpha = if (activeClip?.disabled == true) 0.15f else (evaluatedTransform.opacity * liveAnim.alphaMul).coerceIn(0.05f, 1f)
                    }
                ) {
                    AndroidView(
                        factory = { ctx -> TextureView(ctx).also { tv -> exoPlayer.setVideoTextureView(tv) } },
                        modifier = Modifier.fillMaxSize()
                    )
                    // Live Filters + Color Adjust + Auto Enhance
                    NexoraColorAndFilterOverlay(clip = activeClip)
                    activeClip?.let { ac ->
                        clipProExtrasMap[ac.id]?.mask?.let { mk ->
                            NexoraMaskPreviewOverlay(mask = mk)
                        }
                    }
                    activeClip?.let { ac ->
                        NexoraCanvasSnapCrosshairs(
                            offsetX = ac.offsetX,
                            offsetY = ac.offsetY,
                            isSelected = selectedClipId == ac.id
                        )
                    }
                }

                // Live Overlays + Effects + Transitions + Animated Text
                NexoraPreviewLayersOverlay(
                    playheadMs = playheadMs,
                    clips = clips,
                    overlays = overlayItems,
                    overlayBitmaps = overlayBitmapCache,
                    selectedOverlayId = selectedOverlayId,
                    effects = effectItems,
                    texts = textItems,
                    selectedTextId = selectedTextId,
                    onSelectOverlay = { id -> clearAllSelection(); selectedOverlayId = id },
                    onDragOverlay = { id, dx, dy ->
                        overlayItems = overlayItems.map {
                            if (it.id == id) it.copy(xNorm = (it.xNorm + dx).coerceIn(-0.45f, 0.45f), yNorm = (it.yNorm + dy).coerceIn(-0.45f, 0.45f)) else it
                        }
                    },
                    onSelectText = { id -> clearAllSelection(); selectedTextId = id },
                    onDragText = { id, dx, dy ->
                        textItems = textItems.map {
                            if (it.id == id) it.copy(xNorm = (it.xNorm + dx).coerceIn(-0.45f, 0.45f), yNorm = (it.yNorm + dy).coerceIn(-0.45f, 0.45f)) else it
                        }
                    }
                )

                NexoraStickerAndDrawPreviewOverlay(
                    playheadMs = playheadMs,
                    stickers = stickerItems,
                    strokes = drawStrokes,
                    drawModeEnabled = activeBatchBTab == "Draw",
                    activeBrushColor = drawBrushColor,
                    activeBrushWidth = drawBrushWidth,
                    onDragSticker = { id, dx, dy ->
                        stickerItems = stickerItems.map {
                            if (it.id == id) it.copy(xNorm = (it.xNorm + dx).coerceIn(-0.45f, 0.45f), yNorm = (it.yNorm + dy).coerceIn(-0.45f, 0.45f)) else it
                        }
                    },
                    onAddStroke = { st -> drawStrokes = drawStrokes + st }
                )
            }

            if (isFullscreen) {
                Box(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.65f)).clickable { isFullscreen = false }.padding(horizontal = 12.dp, vertical = 8.dp)
                ) { Text("Exit Fullscreen", color = Color.White, fontSize = 12.sp) }
            }
        }

        // === 3. MID TRANSPORT BAR ===
        if (!isFullscreen) {
            Row(
                modifier = Modifier.fillMaxWidth().height(42.dp).background(Color(0xFF0E111A)).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("⛶", color = Color.White, fontSize = 15.sp, modifier = Modifier.clickable { isFullscreen = true }.padding(3.dp))
                    Text("${formatTimecode(playheadMs)} / ${formatTimecode(totalDurationMs)}", color = Color(0xFF94A3B8), fontSize = 11.sp)
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("⏮", color = Color(0xFF94A3B8), fontSize = 13.sp, modifier = Modifier.clickable { jumpEditPoint(false) }.padding(4.dp))
                    Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF1E2433)).clickable { startOrPausePlayback() }, contentAlignment = Alignment.Center) {
                        Text(if (isPlaying) "❚❚" else "▶", color = Color.White, fontSize = 12.sp)
                    }
                    Text("⏭", color = Color(0xFF94A3B8), fontSize = 13.sp, modifier = Modifier.clickable { jumpEditPoint(true) }.padding(4.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (selectedClipId != null) {
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF3B1D38))
                                .border(1.dp, Color(0xFFEC4899), RoundedCornerShape(6.dp))
                                .clickable {
                                    val c = selectedClip ?: return@clickable
                                    val idx = clips.indexOfFirst { it.id == c.id }
                                    val clipStart = clips.take(idx).sumOf { it.timelineDurationMs }
                                    val localMs = (playheadMs - clipStart).coerceIn(0L, c.timelineDurationMs)
                                    pushUndo()
                                    val existing = c.keyframes.find { abs(it.timeMs - localMs) < 120L }
                                    val updatedKfs = if (existing != null) {
                                        c.keyframes - existing
                                    } else {
                                        val ev = NexoraKeyframeEngine.evaluate(c, localMs)
                                        NexoraKeyframeEngine.upsertKeyframe(c, localMs, ev.scale, ev.offsetX, ev.offsetY, ev.rotationDeg, ev.opacity)
                                    }
                                    clips = clips.map { if (it.id == c.id) it.copy(keyframes = updatedKfs) else it }
                                    Toast.makeText(context, if (existing != null) "Keyframe removed" else "Keyframe added ◆ (pinch/drag video)", Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) { Text("+◇", color = Color(0xFFF472B6), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }

                    Text(
                        if (magneticSnap) "🧲" else "○", fontSize = 12.sp,
                        color = if (magneticSnap) cyan else Color(0xFF64748B),
                        modifier = Modifier.clickable { magneticSnap = !magneticSnap }.padding(3.dp)
                    )

                    val canU = remember(historyTick) { history.canUndo }
                    val canR = remember(historyTick) { history.canRedo }
                    Text("↶", color = if (canU) Color.White else Color(0xFF475569), fontSize = 17.sp,
                        modifier = Modifier.clickable(enabled = canU) {
                            history.undo(currentSnapshot())?.let { s ->
                                clips = s.clips; audioClips = s.audioClips; textItems = s.textItems
                                effectItems = s.effectItems; overlayItems = s.overlayItems; markers = s.markers
                                selectedClipId = s.selectedClipId; selectedAudioClipId = s.selectedAudioClipId
                                selectedTextId = s.selectedTextId; selectedEffectId = s.selectedEffectId; selectedOverlayId = s.selectedOverlayId
                                mainTrackMuted = s.mainTrackMuted; audioTrackMuted = s.audioTrackMuted; audioTrackSolo = s.audioTrackSolo
                                aspect = s.aspect; canvasBg = s.canvasBg
                                historyTick++
                            }
                        }.padding(3.dp))
                    Text("↷", color = if (canR) Color.White else Color(0xFF475569), fontSize = 17.sp,
                        modifier = Modifier.clickable(enabled = canR) {
                            history.redo(currentSnapshot())?.let { s ->
                                clips = s.clips; audioClips = s.audioClips; textItems = s.textItems
                                effectItems = s.effectItems; overlayItems = s.overlayItems; markers = s.markers
                                selectedClipId = s.selectedClipId; selectedAudioClipId = s.selectedAudioClipId
                                selectedTextId = s.selectedTextId; selectedEffectId = s.selectedEffectId; selectedOverlayId = s.selectedOverlayId
                                mainTrackMuted = s.mainTrackMuted; audioTrackMuted = s.audioTrackMuted; audioTrackSolo = s.audioTrackSolo
                                aspect = s.aspect; canvasBg = s.canvasBg
                                historyTick++
                            }
                        }.padding(3.dp))
                }
            }

            // === 4. MULTI-TRACK PRO TIMELINE ===
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(Color(0xFF0D1017))
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            do {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                if (event.changes.count { it.pressed } >= 2) {
                                    val z = event.calculateZoom()
                                    if (abs(z - 1f) > 0.006f) timelineZoom = (timelineZoom * z).coerceIn(0.4f, 5.0f)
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
                        .verticalScroll(timelineVScroll)
                        .horizontalScroll(timelineScroll)
                        .padding(horizontal = halfW, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    // 4A. Ruler + Markers
                    Box(modifier = Modifier.width(totalTimelineDp.dp + 120.dp).height(18.dp)) {
                        val totalSecs = (totalDurationMs / 1000L).toInt().coerceAtLeast(1)
                        val showFrames = pxPerSec >= 110f
                        for (s in 0..totalSecs) {
                            val xDp = (s * pxPerSec).dp
                            Text(String.format("%02d:%02d", s / 60, s % 60), color = Color(0xFF64748B), fontSize = 9.sp, modifier = Modifier.offset(x = xDp))
                            if (showFrames && s < totalSecs) {
                                Text("10f", color = Color(0xFF475569), fontSize = 8.sp, modifier = Modifier.offset(x = xDp + (pxPerSec * 0.33f).dp))
                                Text("20f", color = Color(0xFF475569), fontSize = 8.sp, modifier = Modifier.offset(x = xDp + (pxPerSec * 0.66f).dp))
                            }
                        }
                        markers.forEach { m ->
                            val mx = ((m.timeMs / 1000f) * pxPerSec).dp
                            Text("🚩", fontSize = 10.sp, modifier = Modifier.offset(x = mx, y = 6.dp).clickable { seekTimelineTo(m.timeMs) })
                        }
                    }

                    // 4B. Main Video Filmstrip Track
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(modifier = Modifier.offset(x = (-118).dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier.width(52.dp).height(52.dp).clip(RoundedCornerShape(8.dp))
                                    .background(if (mainTrackMuted) Color(0xFF3F1D24) else surface)
                                    .border(1.dp, if (mainTrackMuted) Color(0xFFEF4444) else Color(0xFF273043), RoundedCornerShape(8.dp))
                                    .clickable { pushUndo(); mainTrackMuted = !mainTrackMuted },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(if (mainTrackMuted) "🔇" else "🔊", fontSize = 13.sp)
                                    Text(if (mainTrackMuted) "Muted" else "Mute", color = Color(0xFFCBD5E1), fontSize = 8.sp)
                                }
                            }
                            Box(
                                modifier = Modifier.width(54.dp).height(52.dp).clip(RoundedCornerShape(8.dp))
                                    .background(surface).border(1.dp, Color(0xFF273043), RoundedCornerShape(8.dp))
                                    .clickable {
                                        val c = activeClip ?: return@clickable
                                        val (_, srcPos) = clipAtTimelineMs(playheadMs)
                                        coverPreview = extractSingleFrame(context, c.uri, srcPos)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("🖼️", fontSize = 13.sp)
                                    Text("Cover", color = Color(0xFFCBD5E1), fontSize = 8.sp)
                                }
                            }
                        }

                        Row(modifier = Modifier.offset(x = (-110).dp), verticalAlignment = Alignment.CenterVertically) {
                            clips.forEachIndexed { index, clip ->
                                val clipW = ((clip.timelineDurationMs / 1000f) * pxPerSec).coerceAtLeast(48f)
                                val isSelected = clip.id == selectedClipId
                                val thumbs = thumbCache[clip.uri.toString()].orEmpty()

                                Box(
                                    modifier = Modifier.width(clipW.dp).height(52.dp).clip(RoundedCornerShape(6.dp))
                                        .background(if (clip.isFreezeFrame) Color(0xFF1E3A5F) else Color(0xFF1E293B))
                                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) Color.White else Color(0xFF334155), RoundedCornerShape(6.dp))
                                        .clickable {
                                            val wasSel = isSelected
                                            clearAllSelection()
                                            if (!wasSel) selectedClipId = clip.id
                                        }
                                ) {
                                    if (thumbs.isNotEmpty()) {
                                        Row(modifier = Modifier.fillMaxSize()) {
                                            val tileCount = (clipW / 44f).toInt().coerceIn(1, 16)
                                            for (t in 0 until tileCount) {
                                                Image(bitmap = thumbs[t % thumbs.size].asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
                                            }
                                        }
                                    }
                                    Text(
                                        text = when {
                                            clip.isFreezeFrame -> "❄ Freeze 3s"
                                            clip.speed != 1f -> "${formatTimecode(clip.timelineDurationMs)} · ${clip.speed}x"
                                            else -> formatTimecode(clip.timelineDurationMs)
                                        },
                                        color = Color.White, fontSize = 8.sp,
                                        modifier = Modifier.align(Alignment.TopStart).padding(3.dp).background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(3.dp)).padding(horizontal = 3.dp, vertical = 1.dp)
                                    )
                                    // Live Keyframe Pink Diamonds ◆
                                    clip.keyframes.forEach { kf ->
                                        val kfX = ((kf.timeMs / 1000f) * pxPerSec).coerceIn(4f, clipW - 12f)
                                        Text("◆", color = Color(0xFFF472B6), fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterStart).offset(x = kfX.dp))
                                    }
                                    if (isSelected && !clip.isFreezeFrame) {
                                        Box(modifier = Modifier.align(Alignment.CenterStart).width(11.dp).fillMaxHeight().background(Color.White)
                                            .pointerInput(clip.id, timelineZoom) {
                                                detectHorizontalDragGestures(onDragStart = { pushUndo() }) { _, drag ->
                                                    val d = ((drag / density.density) / pxPerSec * 1000f * clip.speed).toLong()
                                                    clips = clips.map { c -> if (c.id == clip.id) c.copy(trimStartMs = (c.trimStartMs + d).coerceIn(0L, c.trimEndMs - 300L)) else c }
                                                }
                                            })
                                        Box(modifier = Modifier.align(Alignment.CenterEnd).width(11.dp).fillMaxHeight().background(Color.White)
                                            .pointerInput(clip.id, timelineZoom) {
                                                detectHorizontalDragGestures(onDragStart = { pushUndo() }) { _, drag ->
                                                    val d = ((drag / density.density) / pxPerSec * 1000f * clip.speed).toLong()
                                                    clips = clips.map { c -> if (c.id == clip.id) c.copy(trimEndMs = (c.trimEndMs + d).coerceIn(c.trimStartMs + 300L, c.sourceDurationMs)) else c }
                                                }
                                            })
                                    }
                                }

                                if (index < clips.lastIndex) {
                                    val hasTr = clip.outTransition.type != TransitionType.NONE
                                    Box(
                                        modifier = Modifier.padding(horizontal = 2.dp).size(20.dp).clip(RoundedCornerShape(4.dp))
                                            .background(if (hasTr) purple else Color.White)
                                            .clickable { clearAllSelection(); transitionClipIndex = index; activeSheet = EditorSubSheet.TRANSITION_PICKER },
                                        contentAlignment = Alignment.Center
                                    ) { Text(if (hasTr) "✦" else "|", color = if (hasTr) Color.White else Color.Black, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
                                    .clickable { replaceMode = false; videoPicker.launch(arrayOf("video/*")) },
                                contentAlignment = Alignment.Center
                            ) { Text("+", color = Color.Black, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                        }
                    }

                    // 4C. Audio Waveform Track
                    NexoraAudioTrackRow(
                        audioClips = audioClips, selectedAudioClipId = selectedAudioClipId,
                        audioTrackMuted = audioTrackMuted, audioTrackSolo = audioTrackSolo, audioTrackLocked = audioTrackLocked,
                        pxPerSec = pxPerSec, totalTimelineDp = totalTimelineDp, waveforms = waveformCache,
                        onToggleMute = { pushUndo(); audioTrackMuted = !audioTrackMuted },
                        onToggleSolo = { pushUndo(); audioTrackSolo = !audioTrackSolo },
                        onToggleLock = { audioTrackLocked = !audioTrackLocked },
                        onAddAudioClick = { audioPicker.launch(arrayOf("audio/*")) },
                        onSelectAudioClip = { id -> clearAllSelection(); selectedAudioClipId = id },
                        onDragStart = { pushUndo() },
                        onMoveAudioClip = { id, d -> audioClips = audioClips.map { a -> if (a.id == id) a.copy(startTimelineMs = (a.startTimelineMs + d).coerceAtLeast(0L)) else a } },
                        onTrimAudioStart = { id, d -> audioClips = audioClips.map { a -> if (a.id == id) a.copy(trimStartMs = (a.trimStartMs + d).coerceIn(0L, a.trimEndMs - 300L)) else a } },
                        onTrimAudioEnd = { id, d -> audioClips = audioClips.map { a -> if (a.id == id) a.copy(trimEndMs = (a.trimEndMs + d).coerceIn(a.trimStartMs + 300L, a.sourceDurationMs)) else a } }
                    )

                    // 4D. Orange Text Track
                    NexoraGenericLayerTrackRow(
                        icon = "T", emptyLabel = "+ Add text", barColor = Color(0xFF9A3412), borderColor = orange,
                        items = textItems.map { Triple(it.id, it.startTimelineMs to it.durationMs, "T  ${it.text}") },
                        selectedId = selectedTextId, pxPerSec = pxPerSec, totalTimelineDp = totalTimelineDp,
                        onAddClick = { addNewText() }, onSelect = { id -> clearAllSelection(); selectedTextId = id }, onDragStart = { pushUndo() },
                        onMove = { id, d -> textItems = textItems.map { if (it.id == id) it.copy(startTimelineMs = (it.startTimelineMs + d).coerceAtLeast(0L)) else it } },
                        onTrimStart = { id, d -> textItems = textItems.map { if (it.id == id) it.copy(startTimelineMs = (it.startTimelineMs + d).coerceAtLeast(0L), durationMs = (it.durationMs - d).coerceAtLeast(400L)) else it } },
                        onTrimEnd = { id, d -> textItems = textItems.map { if (it.id == id) it.copy(durationMs = (it.durationMs + d).coerceAtLeast(400L)) else it } }
                    )

                    // 4E. Purple Effects Track
                    NexoraGenericLayerTrackRow(
                        icon = "✦", emptyLabel = "+ Add effect", barColor = Color(0xFF4C1D95), borderColor = purple,
                        items = effectItems.map { Triple(it.id, it.startTimelineMs to it.durationMs, "${it.targetObject} | ${it.preset.label}") },
                        selectedId = selectedEffectId, pxPerSec = pxPerSec, totalTimelineDp = totalTimelineDp,
                        onAddClick = { clearAllSelection(); activeSheet = EditorSubSheet.EFFECT_PICKER }, onSelect = { id -> clearAllSelection(); selectedEffectId = id }, onDragStart = { pushUndo() },
                        onMove = { id, d -> effectItems = effectItems.map { if (it.id == id) it.copy(startTimelineMs = (it.startTimelineMs + d).coerceAtLeast(0L)) else it } },
                        onTrimStart = { id, d -> effectItems = effectItems.map { if (it.id == id) it.copy(startTimelineMs = (it.startTimelineMs + d).coerceAtLeast(0L), durationMs = (it.durationMs - d).coerceAtLeast(400L)) else it } },
                        onTrimEnd = { id, d -> effectItems = effectItems.map { if (it.id == id) it.copy(durationMs = (it.durationMs + d).coerceAtLeast(400L)) else it } }
                    )

                    // 4F. Teal Overlay / PIP Track
                    NexoraGenericLayerTrackRow(
                        icon = "⧉", emptyLabel = "+ Add overlay", barColor = Color(0xFF115E59), borderColor = Color(0xFF14B8A6),
                        items = overlayItems.map { Triple(it.id, it.startTimelineMs to it.durationMs, "PIP · ${it.label}") },
                        selectedId = selectedOverlayId, pxPerSec = pxPerSec, totalTimelineDp = totalTimelineDp,
                        onAddClick = { overlayPicker.launch(arrayOf("image/*", "video/*")) }, onSelect = { id -> clearAllSelection(); selectedOverlayId = id }, onDragStart = { pushUndo() },
                        onMove = { id, d -> overlayItems = overlayItems.map { if (it.id == id) it.copy(startTimelineMs = (it.startTimelineMs + d).coerceAtLeast(0L)) else it } },
                        onTrimStart = { id, d -> overlayItems = overlayItems.map { if (it.id == id) it.copy(startTimelineMs = (it.startTimelineMs + d).coerceAtLeast(0L), durationMs = (it.durationMs - d).coerceAtLeast(400L)) else it } },
                        onTrimEnd = { id, d -> overlayItems = overlayItems.map { if (it.id == id) it.copy(durationMs = (it.durationMs + d).coerceAtLeast(400L)) else it } }
                    )
                }

                Box(modifier = Modifier.align(Alignment.Center).width(2.dp).fillMaxHeight().background(Color.White))
            }

            // === 5. INLINE ADJUSTMENT SHEETS ===
            if (activeSheet != EditorSubSheet.NONE) {
                Box(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF141824)).border(0.5.dp, Color(0xFF273043))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    when (activeSheet) {
                        EditorSubSheet.VOLUME -> selectedClip?.let { c ->
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Video Volume: ${(c.volume * 100).toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable { activeSheet = EditorSubSheet.NONE })
                                }
                                Slider(value = c.volume, onValueChange = { v -> clips = clips.map { if (it.id == c.id) it.copy(volume = v, muted = v == 0f) else it } }, valueRange = 0f..1f)
                            }
                        }
                        EditorSubSheet.SPEED -> selectedClip?.let { c ->
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Speed: ${String.format("%.2f", c.speed)}x", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable { activeSheet = EditorSubSheet.NONE })
                                }
                                Slider(value = c.speed, onValueChange = { s -> clips = clips.map { if (it.id == c.id) it.copy(speed = s) else it } }, valueRange = 0.25f..4f)
                            }
                        }
                        EditorSubSheet.OPACITY -> selectedClip?.let { c ->
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Opacity: ${(c.opacity * 100).toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable { activeSheet = EditorSubSheet.NONE })
                                }
                                Slider(value = c.opacity, onValueChange = { o -> clips = clips.map { if (it.id == c.id) it.copy(opacity = o) else it } }, valueRange = 0.05f..1f)
                            }
                        }
                        EditorSubSheet.RATIO -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                            PreviewAspect.values().forEach { r ->
                                Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (r == aspect) cyan else Color(0xFF1E2433))
                                    .clickable { pushUndo(); aspect = r }.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) { Text(r.label, color = if (r == aspect) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                        EditorSubSheet.EXPORT_RES -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Export Quality", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable { activeSheet = EditorSubSheet.NONE })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("720P", "1080P", "2K", "4K").forEach { res ->
                                    Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (res == exportRes) purple else Color(0xFF1E2433))
                                        .clickable { exportRes = res }.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) { Text(res, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(24, 30, 60).forEach { fps ->
                                    Box(modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (fps == exportFps) cyan else Color(0xFF1E2433))
                                        .clickable { exportFps = fps }.padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) { Text("$fps fps", color = if (fps == exportFps) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                                }
                            }
                        }
                        EditorSubSheet.FILTERS_ADJUST, EditorSubSheet.BACKGROUND, EditorSubSheet.KEYFRAME_CURVE -> {
                            val target = selectedClip ?: activeClip
                            NexoraStep4SubSheets(
                                activeSheet = activeSheet,
                                targetClip = target,
                                localClipMs = activeLocalClipMs,
                                canvasBg = canvasBg,
                                onCloseSheet = { activeSheet = EditorSubSheet.NONE },
                                onUpdateClip = { u -> clips = clips.map { if (it.id == u.id) u else it } },
                                onUpdateCanvasBg = { canvasBg = it },
                                onSeekLocalClipMs = { localTarget -> seekTimelineTo(activeClipStartMs + localTarget) }
                            )
                        }
                        EditorSubSheet.AUDIO_VOLUME, EditorSubSheet.AUDIO_FADE, EditorSubSheet.AUDIO_SPEED,
                        EditorSubSheet.AUDIO_BEATS, EditorSubSheet.VOICEOVER_RECORD, EditorSubSheet.MARKERS ->
                            NexoraAudioAndMarkerSubSheets(
                                activeSheet = activeSheet, selectedAudio = selectedAudio, markers = markers,
                                playheadMs = playheadMs, isRecordingVoice = activeRecorder != null, voiceRecordSec = voiceRecordSec,
                                onCloseSheet = { activeSheet = EditorSubSheet.NONE },
                                onUpdateAudio = { u -> audioClips = audioClips.map { if (it.id == u.id) u else it } },
                                onAutoDetectBeats = {
                                    val a = selectedAudio ?: return@NexoraAudioAndMarkerSubSheets
                                    val beats = NexoraAudioTrackEngine.detectBeatsMs(waveformCache[a.uri.toString()].orEmpty(), a.timelineDurationMs)
                                    pushUndo(); audioClips = audioClips.map { if (it.id == a.id) it.copy(beatMarkersMs = beats) else it }
                                    Toast.makeText(context, "${beats.size} beats detected", Toast.LENGTH_SHORT).show()
                                },
                                onToggleManualBeat = {
                                    val a = selectedAudio ?: return@NexoraAudioAndMarkerSubSheets
                                    val local = (playheadMs - a.startTimelineMs).coerceIn(0L, a.timelineDurationMs)
                                    pushUndo()
                                    val ex = a.beatMarkersMs.find { abs(it - local) < 150L }
                                    val next = if (ex != null) a.beatMarkersMs - ex else (a.beatMarkersMs + local).sorted()
                                    audioClips = audioClips.map { if (it.id == a.id) it.copy(beatMarkersMs = next) else it }
                                },
                                onToggleRecordVoice = { toggleVoiceoverRecording() },
                                onAddMarker = { pushUndo(); markers = (markers + TimelineMarker(timeMs = playheadMs, label = "M${markers.size + 1}")).sortedBy { it.timeMs } },
                                onJumpToMarker = { seekTimelineTo(it) },
                                onDeleteMarker = { id -> pushUndo(); markers = markers.filterNot { it.id == id } }
                            )
                        else -> NexoraStep3SubSheets(
                            activeSheet = activeSheet,
                            selectedText = selectedText,
                            selectedEffect = selectedEffect,
                            selectedOverlay = selectedOverlay,
                            activeTransitionClip = clips.getOrNull(transitionClipIndex),
                            onCloseSheet = { activeSheet = EditorSubSheet.NONE },
                            onUpdateText = { u -> textItems = textItems.map { if (it.id == u.id) u else it } },
                            onAddOrReplaceEffect = { preset ->
                                pushUndo()
                                val cur = selectedEffect
                                if (cur != null) effectItems = effectItems.map { if (it.id == cur.id) it.copy(preset = preset) else it }
                                else {
                                    val added = EditorEffectItem(preset = preset, startTimelineMs = playheadMs, durationMs = 3000L)
                                    effectItems = effectItems + added; selectedEffectId = added.id
                                }
                            },
                            onUpdateEffect = { u -> effectItems = effectItems.map { if (it.id == u.id) u else it } },
                            onUpdateOverlay = { u -> overlayItems = overlayItems.map { if (it.id == u.id) u else it } },
                            onUpdateTransition = { tr, applyAll ->
                                pushUndo()
                                clips = if (applyAll) clips.mapIndexed { idx, c -> if (idx < clips.lastIndex) c.copy(outTransition = tr) else c }
                                else clips.mapIndexed { idx, c -> if (idx == transitionClipIndex) c.copy(outTransition = tr) else c }
                                if (applyAll) Toast.makeText(context, "Transition applied to all cuts", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }

            activeProToolTab?.let { tabName ->
                val target = selectedClip ?: activeClip
                if (target != null) {
                    val curExtras = clipProExtrasMap[target.id] ?: ClipProExtras()
                    NexoraProToolsPanel(
                        activeToolTab = tabName,
                        extras = curExtras,
                        onUpdate = { updated -> clipProExtrasMap[target.id] = updated },
                        onApplySpeedCurve = { preset ->
                            pushUndo()
                            clips = clips.map { if (it.id == target.id) it.copy(speed = preset.avgSpeed) else it }
                        },
                        onClose = { activeProToolTab = null }
                    )
                }
            }

            activeBatchBTab?.let { bTab ->
                NexoraBatchBPanel(
                    tab = bTab,
                    tracks = trackMetas,
                    onUpdateTracks = { trackMetas = it },
                    onNleAction = { action ->
                        when (action) {
                            "Ripple Del" -> {
                                val id = selectedClipId ?: activeClip?.id ?: return@NexoraBatchBPanel
                                pushUndo()
                                val (nc, na) = NexoraNleOps.rippleDeleteVideo(clips, audioClips, id)
                                clips = nc; audioClips = na; selectedClipId = null
                                Toast.makeText(context, "Ripple deleted", Toast.LENGTH_SHORT).show()
                            }
                            "Lift" -> {
                                val id = selectedClipId ?: activeClip?.id ?: return@NexoraBatchBPanel
                                pushUndo()
                                clips = clips.map { if (it.id == id) it.copy(disabled = true, muted = true) else it }
                                Toast.makeText(context, "Clip lifted (gap kept)", Toast.LENGTH_SHORT).show()
                            }
                            "Extract" -> extractAudioFromSelectedVideo(unlink = false)
                            "Close Gaps" -> {
                                pushUndo()
                                audioClips = NexoraNleOps.closeAudioGaps(audioClips)
                                Toast.makeText(context, "Audio gaps closed", Toast.LENGTH_SHORT).show()
                            }
                            "Slip -0.5s" -> {
                                val c = selectedClip ?: activeClip ?: return@NexoraBatchBPanel
                                pushUndo()
                                clips = clips.map { if (it.id == c.id) NexoraNleOps.slipClip(it, -500L) else it }
                            }
                            "Slip +0.5s" -> {
                                val c = selectedClip ?: activeClip ?: return@NexoraBatchBPanel
                                pushUndo()
                                clips = clips.map { if (it.id == c.id) NexoraNleOps.slipClip(it, 500L) else it }
                            }
                            "Roll -0.3s" -> {
                                pushUndo()
                                clips = NexoraNleOps.rollEdit(clips, activeClipIndex, -300L)
                            }
                            "Roll +0.3s" -> {
                                pushUndo()
                                clips = NexoraNleOps.rollEdit(clips, activeClipIndex, 300L)
                            }
                        }
                    },
                    onAddSticker = { glyph ->
                        stickerItems = stickerItems + NexoraStickerItem(glyph = glyph, startTimelineMs = playheadMs)
                        Toast.makeText(context, "Sticker added (drag on preview)", Toast.LENGTH_SHORT).show()
                    },
                    brushColor = drawBrushColor,
                    brushWidth = drawBrushWidth,
                    onBrushColor = { drawBrushColor = it },
                    onBrushWidth = { drawBrushWidth = it },
                    onUndoStroke = { if (drawStrokes.isNotEmpty()) drawStrokes = drawStrokes.dropLast(1) },
                    onClearStrokes = { drawStrokes = emptyList() },
                    selectedText = selectedText,
                    onUpdateText = { u -> textItems = textItems.map { if (it.id == u.id) u else it } },
                    onClose = { activeBatchBTab = null }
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
                        onResChange = { exportRes = it },
                        onFpsChange = { exportFps = it },
                        onBitrateChange = { exportBitrateMbps = it },
                        onOpticalFlowChange = { opticalFlowOn = it },
                        onClose = { activeParitySheet = null }
                    )
                    "ProAnim" -> if (target != null) {
                        val curExtras = clipProExtrasMap[target.id] ?: ClipProExtras()
                        val (combo, dur) = clipComboAnimMap[target.id] ?: (ComboAnimPreset.NONE to target.timelineDurationMs)
                        NexoraCapCutAnimSheet(
                            clipDurationMs = target.timelineDurationMs,
                            extras = curExtras,
                            comboPreset = combo,
                            comboDurationMs = dur,
                            onUpdateExtras = { clipProExtrasMap[target.id] = it },
                            onComboChange = { pr, d -> clipComboAnimMap[target.id] = pr to d },
                            onClose = { activeParitySheet = null }
                        )
                    }
                    "ProBeats" -> {
                        val wf = target?.let { waveformCache[it.uri.toString()] }.orEmpty()
                        val dur = target?.timelineDurationMs ?: totalVideoMs
                        NexoraCapCutBeatsSheet(
                            waveform = wf,
                            durationMs = dur,
                            playheadMs = playheadMs,
                            beatsMs = customBeatsMs,
                            autoGenerate = beatsAutoGen,
                            intensity = beatsIntensity,
                            onToggleAuto = { on ->
                                beatsAutoGen = on
                                if (on && target != null) {
                                    scope.launch {
                                        val w = waveformCache[target.uri.toString()] ?: withContext(Dispatchers.IO) {
                                            NexoraAudioTrackEngine.extractWaveform(context, target.uri, 72)
                                        }.also { waveformCache[target.uri.toString()] = it }
                                        val thr = (0.92f - beatsIntensity * 0.45f).coerceIn(0.4f, 0.92f)
                                        customBeatsMs = NexoraAudioTrackEngine.detectBeatsMs(w, dur, thr)
                                    }
                                }
                            },
                            onIntensityChange = { v ->
                                beatsIntensity = v
                                if (beatsAutoGen && wf.isNotEmpty()) {
                                    val thr = (0.92f - v * 0.45f).coerceIn(0.4f, 0.92f)
                                    customBeatsMs = NexoraAudioTrackEngine.detectBeatsMs(wf, dur, thr)
                                }
                            },
                            onAddManualBeat = {
                                customBeatsMs = (customBeatsMs + playheadMs).distinct().sorted()
                            },
                            onClearBeats = { customBeatsMs = emptyList(); beatsAutoGen = false },
                            onClose = { activeParitySheet = null }
                        )
                    }
                    "Stabilize" -> if (target != null) {
                        NexoraStabilizeSheet(
                            current = clipStabilizeMap[target.id] ?: StabilizeLevel.NONE,
                            onSelect = { lvl -> clipStabilizeMap[target.id] = lvl },
                            onClose = { activeParitySheet = null }
                        )
                    }
                }
            }

            // === 6. CONTEXT-SWITCHING BOTTOM TOOLBAR (Extracted to prevent VerifyError) ===
            NexoraBottomToolbar(
                context = context,
                selectedTextId = selectedTextId,
                selectedText = selectedText,
                textItems = textItems,
                selectedEffectId = selectedEffectId,
                selectedEffect = selectedEffect,
                effectItems = effectItems,
                selectedOverlayId = selectedOverlayId,
                selectedOverlay = selectedOverlay,
                overlayItems = overlayItems,
                selectedAudioClipId = selectedAudioClipId,
                selectedAudio = selectedAudio,
                audioClips = audioClips,
                selectedClipId = selectedClipId,
                selectedClip = selectedClip,
                activeClip = activeClip,
                clips = clips,
                copiedVideoClip = copiedVideoClip,
                copiedAudioClip = copiedAudioClip,
                clipProExtrasMap = clipProExtrasMap,
                toolbarMode = toolbarMode,
                activeSheet = activeSheet,
                activeProToolTab = activeProToolTab,
                activeBatchBTab = activeBatchBTab,
                activeParitySheet = activeParitySheet,
                magneticLinked = magneticLinked,
                loopPlayback = loopPlayback,
                isPlaying = isPlaying,
                playheadMs = playheadMs,
                onClearAllSelection = { clearAllSelection() },
                onPushUndo = { pushUndo() },
                onActiveSheet = { activeSheet = it },
                onTextItems = { textItems = it },
                onSelectedTextId = { selectedTextId = it },
                onEffectItems = { effectItems = it },
                onSelectedEffectId = { selectedEffectId = it },
                onOverlayItems = { overlayItems = it },
                onSelectedOverlayId = { selectedOverlayId = it },
                onAudioClips = { audioClips = it },
                onSelectedAudioClipId = { selectedAudioClipId = it },
                onClips = { clips = it },
                onSelectedClipId = { selectedClipId = it },
                onCopiedVideoClip = { copiedVideoClip = it },
                onCopiedAudioClip = { copiedAudioClip = it },
                onToolbarMode = { toolbarMode = it },
                onActiveProToolTab = { activeProToolTab = it },
                onActiveBatchBTab = { activeBatchBTab = it },
                onActiveParitySheet = { activeParitySheet = it },
                onMagneticLinked = { magneticLinked = it },
                onShowProjectManager = { showProjectManagerDialog = true },
                onTimelineZoomFit = { timelineZoom = 1f },
                onToggleLoopPlayback = { loopPlayback = !loopPlayback },
                onStepFrame = { delta ->
                    if (isPlaying) startOrPausePlayback()
                    seekTimelineTo(playheadMs + delta)
                },
                onLaunchOverlayPicker = { overlayPicker.launch(arrayOf("image/*", "video/*")) },
                onLaunchAudioPicker = { audioPicker.launch(arrayOf("audio/*")) },
                onLaunchVideoReplace = { replaceMode = true; videoPicker.launch(arrayOf("video/*")) },
                onLaunchSrtImport = { srtImportLauncher.launch(arrayOf("*/*")) },
                onLaunchSrtExport = { name -> srtExportLauncher.launch(name) },
                onSplitSelectedAudio = { splitSelectedAudio() },
                onSplitVideoClip = { splitVideoClip() },
                onExtractAudio = { unlink -> extractAudioFromSelectedVideo(unlink = unlink) },
                onFreezeCurrentFrame = { freezeCurrentFrame() },
                onAddNewText = { addNewText() },
                onRunOfflineAutoCut = { runOfflineAutoCut() }
            )
        }
    }

    coverPreview?.let { bmp ->
        AlertDialog(
            onDismissRequest = { coverPreview = null },
            containerColor = Color(0xFF141923),
            titleContentColor = Color.White,
            title = { Text("Project Cover @ ${formatTimecode(playheadMs)}") },
            text = {
                Image(bitmap = bmp.asImageBitmap(), contentDescription = "Cover frame", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(10.dp)))
            },
            confirmButton = { TextButton(onClick = { coverPreview = null; Toast.makeText(context, "Cover frame set", Toast.LENGTH_SHORT).show() }) { Text("Set Cover", color = cyan) } },
            dismissButton = { TextButton(onClick = { coverPreview = null }) { Text("Cancel", color = Color(0xFF94A3B8)) } }
        )
    }

    if (showProjectManagerDialog) {
        NexoraProjectManagerDialog(
            context = context,
            clips = clips,
            audioClips = audioClips,
            overlays = overlayItems,
            onRelinkRequest = { entry ->
                pendingRelinkEntry = entry
                val mime = when (entry.kind) {
                    "Audio" -> arrayOf("audio/*")
                    "Overlay" -> arrayOf("image/*", "video/*")
                    else -> arrayOf("video/*")
                }
                relinkPickerLauncher.launch(mime)
            },
            onDismiss = { showProjectManagerDialog = false }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = {
                if (exportResult != null) showExportDialog = false
            },
            containerColor = Color(0xFF141923),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text(if (exportResult?.success == true) "Export Complete" else "Exporting Video ($exportRes · ${exportFps}fps)", fontSize = 15.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(
                        progress = (exportPercent / 100f).coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth(),
                        color = cyan,
                        trackColor = Color(0xFF1E293B)
                    )
                    Text(
                        text = exportResult?.let {
                            if (it.success) "${it.message}\nSaved: ${it.displayPath}"
                            else it.message
                        } ?: "$exportStatus ($exportPercent%)",
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                val res = exportResult
                if (res != null && res.success && res.outputUri != null) {
                    TextButton(onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, res.outputUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(share, "Share NEXORA Video")) }
                    }) { Text("Share", color = cyan) }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (exportResult == null) exportJob?.cancel()
                    showExportDialog = false
                }) { Text(if (exportResult == null) "Cancel" else "Close", color = Color(0xFF94A3B8)) }
            }
        )
    }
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

private fun extractFilmstripThumbs(context: Context, uri: Uri, count: Int): List<Bitmap> {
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

private fun extractSingleFrame(context: Context, uri: Uri, timeMs: Long): Bitmap? {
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


@Composable
private fun NexoraBottomToolbar(
    context: Context,
    selectedTextId: String?,
    selectedText: EditorTextItem?,
    textItems: List<EditorTextItem>,
    selectedEffectId: String?,
    selectedEffect: EditorEffectItem?,
    effectItems: List<EditorEffectItem>,
    selectedOverlayId: String?,
    selectedOverlay: EditorOverlayItem?,
    overlayItems: List<EditorOverlayItem>,
    selectedAudioClipId: String?,
    selectedAudio: EditorAudioClip?,
    audioClips: List<EditorAudioClip>,
    selectedClipId: String?,
    selectedClip: EditorClip?,
    activeClip: EditorClip?,
    clips: List<EditorClip>,
    copiedVideoClip: EditorClip?,
    copiedAudioClip: EditorAudioClip?,
    clipProExtrasMap: MutableMap<String, ClipProExtras>,
    toolbarMode: ToolbarMode,
    activeSheet: EditorSubSheet,
    activeProToolTab: String?,
    activeBatchBTab: String?,
    activeParitySheet: String?,
    magneticLinked: Boolean,
    loopPlayback: Boolean,
    isPlaying: Boolean,
    playheadMs: Long,
    onClearAllSelection: () -> Unit,
    onPushUndo: () -> Unit,
    onActiveSheet: (EditorSubSheet) -> Unit,
    onTextItems: (List<EditorTextItem>) -> Unit,
    onSelectedTextId: (String?) -> Unit,
    onEffectItems: (List<EditorEffectItem>) -> Unit,
    onSelectedEffectId: (String?) -> Unit,
    onOverlayItems: (List<EditorOverlayItem>) -> Unit,
    onSelectedOverlayId: (String?) -> Unit,
    onAudioClips: (List<EditorAudioClip>) -> Unit,
    onSelectedAudioClipId: (String?) -> Unit,
    onClips: (List<EditorClip>) -> Unit,
    onSelectedClipId: (String?) -> Unit,
    onCopiedVideoClip: (EditorClip?) -> Unit,
    onCopiedAudioClip: (EditorAudioClip?) -> Unit,
    onToolbarMode: (ToolbarMode) -> Unit,
    onActiveProToolTab: (String?) -> Unit,
    onActiveBatchBTab: (String?) -> Unit,
    onActiveParitySheet: (String?) -> Unit,
    onMagneticLinked: (Boolean) -> Unit,
    onShowProjectManager: () -> Unit,
    onTimelineZoomFit: () -> Unit,
    onToggleLoopPlayback: () -> Unit,
    onStepFrame: (Long) -> Unit,
    onLaunchOverlayPicker: () -> Unit,
    onLaunchAudioPicker: () -> Unit,
    onLaunchVideoReplace: () -> Unit,
    onLaunchSrtImport: () -> Unit,
    onLaunchSrtExport: (String) -> Unit,
    onSplitSelectedAudio: () -> Unit,
    onSplitVideoClip: () -> Unit,
    onExtractAudio: (Boolean) -> Unit,
    onFreezeCurrentFrame: () -> Unit,
    onAddNewText: () -> Unit,
    onRunOfflineAutoCut: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(60.dp).background(Color(0xFF0E111A)).border(0.5.dp, Color(0xFF1F2937))
            .horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        when {
            selectedTextId != null -> {
                BackToolbarBtn { onClearAllSelection() }
                ToolbarBtn("✏️", "Edit") { onActiveSheet(EditorSubSheet.TEXT_EDITOR) }
                ToolbarBtn("🎨", "Style") { onPushUndo(); onActiveSheet(EditorSubSheet.TEXT_STYLE) }
                ToolbarBtn("✨", "Anim") { onPushUndo(); onActiveSheet(EditorSubSheet.TEXT_ANIM) }
                ToolbarBtn("✂️", "Split") {
                    val t = selectedText ?: return@ToolbarBtn
                    val local = playheadMs - t.startTimelineMs
                    if (local > 300L && t.durationMs - local > 300L) {
                        onPushUndo()
                        val left = t.copy(durationMs = local)
                        val right = t.copy(id = UUID.randomUUID().toString(), startTimelineMs = playheadMs, durationMs = t.durationMs - local)
                        onTextItems(textItems.flatMap { if (it.id == t.id) listOf(left, right) else listOf(it) })
                        onSelectedTextId(right.id)
                    }
                }
                ToolbarBtn("📋", "Duplicate") {
                    val t = selectedText ?: return@ToolbarBtn
                    onPushUndo()
                    val copy = t.copy(id = UUID.randomUUID().toString(), startTimelineMs = t.endTimelineMs)
                    onTextItems(textItems + copy); onSelectedTextId(copy.id)
                }
                ToolbarBtn("🗑️", "Delete") {
                    onPushUndo(); onTextItems(textItems.filterNot { it.id == selectedTextId }); onClearAllSelection()
                }
            }

            selectedEffectId != null -> {
                BackToolbarBtn { onClearAllSelection() }
                ToolbarBtn("🎛️", "Adjust") { onPushUndo(); onActiveSheet(EditorSubSheet.EFFECT_ADJUST) }
                ToolbarBtn("🔁", "Replace") { onActiveSheet(EditorSubSheet.EFFECT_PICKER) }
                ToolbarBtn("🎯", "Object") {
                    val fx = selectedEffect ?: return@ToolbarBtn
                    onPushUndo()
                    val next = if (fx.targetObject == "Main video") "All" else "Main video"
                    onEffectItems(effectItems.map { if (it.id == fx.id) it.copy(targetObject = next) else it })
                }
                ToolbarBtn("📋", "Duplicate") {
                    val fx = selectedEffect ?: return@ToolbarBtn
                    onPushUndo()
                    val copy = fx.copy(id = UUID.randomUUID().toString(), startTimelineMs = fx.endTimelineMs)
                    onEffectItems(effectItems + copy); onSelectedEffectId(copy.id)
                }
                ToolbarBtn("🗑️", "Delete") {
                    onPushUndo(); onEffectItems(effectItems.filterNot { it.id == selectedEffectId }); onClearAllSelection()
                }
            }

            selectedOverlayId != null -> {
                BackToolbarBtn { onClearAllSelection() }
                ToolbarBtn("➕", "Add") { onLaunchOverlayPicker() }
                ToolbarBtn("🔀", "Splice") { onPushUndo(); onActiveSheet(EditorSubSheet.OVERLAY_SPLICE) }
                ToolbarBtn("💧", "Opacity") { onPushUndo(); onActiveSheet(EditorSubSheet.OVERLAY_OPACITY) }
                ToolbarBtn("🔄", "Rotate") {
                    val ov = selectedOverlay ?: return@ToolbarBtn
                    onPushUndo(); onOverlayItems(overlayItems.map { if (it.id == ov.id) it.copy(rotationDeg = (it.rotationDeg + 45f) % 360f) else it })
                }
                ToolbarBtn("✂️", "Split") {
                    val ov = selectedOverlay ?: return@ToolbarBtn
                    val local = playheadMs - ov.startTimelineMs
                    if (local > 300L && ov.durationMs - local > 300L) {
                        onPushUndo()
                        val left = ov.copy(durationMs = local)
                        val right = ov.copy(id = UUID.randomUUID().toString(), startTimelineMs = playheadMs, durationMs = ov.durationMs - local)
                        onOverlayItems(overlayItems.flatMap { if (it.id == ov.id) listOf(left, right) else listOf(it) })
                        onSelectedOverlayId(right.id)
                    }
                }
                ToolbarBtn("📋", "Duplicate") {
                    val ov = selectedOverlay ?: return@ToolbarBtn
                    onPushUndo()
                    val copy = ov.copy(id = UUID.randomUUID().toString(), startTimelineMs = ov.endTimelineMs)
                    onOverlayItems(overlayItems + copy); onSelectedOverlayId(copy.id)
                }
                ToolbarBtn("🗑️", "Delete") {
                    onPushUndo(); onOverlayItems(overlayItems.filterNot { it.id == selectedOverlayId }); onClearAllSelection()
                }
            }

            selectedAudioClipId != null -> {
                BackToolbarBtn { onClearAllSelection() }
                ToolbarBtn("✂️", "Split") { onSplitSelectedAudio() }
                ToolbarBtn("🔊", "Volume") { onPushUndo(); onActiveSheet(EditorSubSheet.AUDIO_VOLUME) }
                ToolbarBtn("📉", "Fade") { onPushUndo(); onActiveSheet(EditorSubSheet.AUDIO_FADE) }
                ToolbarBtn("⚡", "Speed") { onPushUndo(); onActiveSheet(EditorSubSheet.AUDIO_SPEED) }
                ToolbarBtn("🥁", "Beats") { onActiveProToolTab(null); onActiveBatchBTab(null); onActiveParitySheet(if (activeParitySheet == "ProBeats") null else "ProBeats") }
                ToolbarBtn("🎚️", "EQ/Voice") { onActiveProToolTab(if (activeProToolTab == "EQ & Voice") null else "EQ & Voice") }
                ToolbarBtn("🔁", "Loop") {
                    val a = selectedAudio ?: return@ToolbarBtn
                    onPushUndo(); onAudioClips(audioClips.map { if (it.id == a.id) it.copy(loop = !it.loop) else it })
                }
                ToolbarBtn("📋", "Duplicate") {
                    val a = selectedAudio ?: return@ToolbarBtn
                    onPushUndo()
                    val copy = a.copy(id = UUID.randomUUID().toString(), startTimelineMs = a.endTimelineMs)
                    onAudioClips(audioClips + copy); onSelectedAudioClipId(copy.id)
                }
                ToolbarBtn("📄", "Copy") { onCopiedAudioClip(selectedAudio); Toast.makeText(context, "Audio copied", Toast.LENGTH_SHORT).show() }
                ToolbarBtn("🗑️", "Delete") {
                    onPushUndo(); onAudioClips(audioClips.filterNot { it.id == selectedAudioClipId }); onClearAllSelection()
                }
            }

            selectedClipId != null -> {
                BackToolbarBtn { onClearAllSelection() }
                ToolbarBtn("✂️", "Split") { onSplitVideoClip() }
                ToolbarBtn("🔊", "Volume") { onPushUndo(); onActiveSheet(EditorSubSheet.VOLUME) }
                ToolbarBtn("⚡", "Speed") { onPushUndo(); onActiveSheet(EditorSubSheet.SPEED) }
                ToolbarBtn("🎨", "Filters") { onPushUndo(); onActiveSheet(EditorSubSheet.FILTERS_ADJUST) }
                ToolbarBtn("◆", "KF Curve") { onPushUndo(); onActiveSheet(EditorSubSheet.KEYFRAME_CURVE) }
                ToolbarBtn("💧", "Opacity") { onPushUndo(); onActiveSheet(EditorSubSheet.OPACITY) }
                ToolbarBtn("🔄", "Rotate") {
                    onPushUndo(); onClips(clips.map { if (it.id == selectedClipId) it.copy(rotationDeg = (it.rotationDeg + 90f) % 360f) else it })
                }
                ToolbarBtn("⇄", "Flip") {
                    onPushUndo(); onClips(clips.map { if (it.id == selectedClipId) it.copy(flipH = !it.flipH) else it })
                }
                ToolbarBtn("🎵", "Extract") { onExtractAudio(false) }
                ToolbarBtn("🔗", "Unlink") { onExtractAudio(true) }
                ToolbarBtn("❄", "Freeze") { onFreezeCurrentFrame() }
                ToolbarBtn("🎭", "Mask") { onActiveProToolTab(if (activeProToolTab == "Mask") null else "Mask") }
                ToolbarBtn("🟩", "Chroma") { onActiveProToolTab(if (activeProToolTab == "Chroma") null else "Chroma") }
                ToolbarBtn("✨", "Anim") { onActiveProToolTab(null); onActiveBatchBTab(null); onActiveParitySheet(if (activeParitySheet == "ProAnim") null else "ProAnim") }
                ToolbarBtn("📈", "Speed Curve") { onActiveProToolTab(if (activeProToolTab == "Speed Curve") null else "Speed Curve") }
                ToolbarBtn("✂️", "Crop") { onActiveProToolTab(if (activeProToolTab == "Crop") null else "Crop") }
                ToolbarBtn("⏪", "Reverse") {
                    val cur = clipProExtrasMap[selectedClipId] ?: ClipProExtras()
                    clipProExtrasMap[selectedClipId] = cur.copy(reversed = !cur.reversed)
                    Toast.makeText(context, if (!cur.reversed) "Reverse queued (export pass)" else "Reverse OFF", Toast.LENGTH_SHORT).show()
                }
                ToolbarBtn("📄", "Copy") { onCopiedVideoClip(selectedClip); Toast.makeText(context, "Clip copied", Toast.LENGTH_SHORT).show() }
                if (copiedVideoClip != null) {
                    ToolbarBtn("📌", "Paste") {
                        onPushUndo(); val p = copiedVideoClip.copy(id = UUID.randomUUID().toString()); onClips(clips + p); onSelectedClipId(p.id)
                    }
                }
                ToolbarBtn("📋", "Duplicate") {
                    val idx = clips.indexOfFirst { it.id == selectedClipId }
                    if (idx >= 0) {
                        onPushUndo(); val copy = clips[idx].copy(id = UUID.randomUUID().toString())
                        val m = clips.toMutableList(); m.add(idx + 1, copy); onClips(m); onSelectedClipId(copy.id)
                    }
                }
                ToolbarBtn("🔁", "Replace") { onLaunchVideoReplace() }
                ToolbarBtn("🗑️", "Delete") {
                    if (clips.size <= 1) Toast.makeText(context, "Min 1 clip required", Toast.LENGTH_SHORT).show()
                    else { onPushUndo(); onClips(clips.filterNot { it.id == selectedClipId }); onClearAllSelection() }
                }
            }

            toolbarMode == ToolbarMode.AUDIO_TOOLS -> {
                BackToolbarBtn { onToolbarMode(ToolbarMode.MAIN); onActiveSheet(EditorSubSheet.NONE) }
                ToolbarBtn("🎵", "Sounds") { onLaunchAudioPicker() }
                ToolbarBtn("📤", "Extract") { onExtractAudio(false) }
                ToolbarBtn("🎙", "Record") { onActiveSheet(EditorSubSheet.VOICEOVER_RECORD) }
                if (copiedAudioClip != null) {
                    ToolbarBtn("📌", "Paste") {
                        onPushUndo(); val p = copiedAudioClip.copy(id = UUID.randomUUID().toString(), startTimelineMs = playheadMs)
                        onAudioClips(audioClips + p); onSelectedAudioClipId(p.id)
                    }
                }
            }

            toolbarMode == ToolbarMode.TEXT_TOOLS -> {
                BackToolbarBtn { onToolbarMode(ToolbarMode.MAIN); onActiveSheet(EditorSubSheet.NONE) }
                ToolbarBtn("➕", "Add text") { onAddNewText() }
                ToolbarBtn("📥", "SRT In") { onLaunchSrtImport() }
                ToolbarBtn("🎨", "Templates") { onActiveBatchBTab(if (activeBatchBTab == "Text Templates") null else "Text Templates") }
                ToolbarBtn("📤", "SRT Out") {
                    if (textItems.isEmpty()) Toast.makeText(context, "Export ke liye text/captions add karo", Toast.LENGTH_SHORT).show()
                    else onLaunchSrtExport("NEXORA_${System.currentTimeMillis()}.srt")
                }
            }

            toolbarMode == ToolbarMode.EFFECT_TOOLS -> {
                BackToolbarBtn { onToolbarMode(ToolbarMode.MAIN); onActiveSheet(EditorSubSheet.NONE) }
                ToolbarBtn("✦", "Video FX") { onActiveSheet(EditorSubSheet.EFFECT_PICKER) }
            }

            toolbarMode == ToolbarMode.OVERLAY_TOOLS -> {
                BackToolbarBtn { onToolbarMode(ToolbarMode.MAIN); onActiveSheet(EditorSubSheet.NONE) }
                ToolbarBtn("⧉", "Add PIP") { onLaunchOverlayPicker() }
            }

            else -> {
                ToolbarBtn("✂️", "Edit") { onClearAllSelection(); onSelectedClipId(activeClip?.id) }
                ToolbarBtn("⚡", "AutoCut") { onRunOfflineAutoCut() }
                ToolbarBtn("🎵", "Audio") { onToolbarMode(ToolbarMode.AUDIO_TOOLS) }
                ToolbarBtn("T", "Text") { onToolbarMode(ToolbarMode.TEXT_TOOLS) }
                ToolbarBtn("✦", "Effects") { onToolbarMode(ToolbarMode.EFFECT_TOOLS); onActiveSheet(EditorSubSheet.EFFECT_PICKER) }
                ToolbarBtn("⧉", "Overlay") { onToolbarMode(ToolbarMode.OVERLAY_TOOLS) }
                ToolbarBtn("🎨", "Filters") { onPushUndo(); onActiveSheet(EditorSubSheet.FILTERS_ADJUST) }
                ToolbarBtn("🖼️", "Bg") { onPushUndo(); onActiveSheet(EditorSubSheet.BACKGROUND) }
                ToolbarBtn("🗂️", "Tracks") { onActiveProToolTab(null); onActiveBatchBTab(if (activeBatchBTab == "Tracks") null else "Tracks") }
                ToolbarBtn("🛠️", "NLE") { onActiveProToolTab(null); onActiveBatchBTab(if (activeBatchBTab == "NLE") null else "NLE") }
                ToolbarBtn("😄", "Stickers") { onActiveProToolTab(null); onActiveBatchBTab(if (activeBatchBTab == "Stickers") null else "Stickers") }
                ToolbarBtn("✏️", "Draw") { onActiveProToolTab(null); onActiveBatchBTab(if (activeBatchBTab == "Draw") null else "Draw") }
                ToolbarBtn("📁", "Project") { onShowProjectManager() }
                ToolbarBtn(if (magneticLinked) "🔗" else "⛓️‍💥", if (magneticLinked) "Linked" else "Unlinked") {
                    val next = !magneticLinked
                    onMagneticLinked(next)
                    Toast.makeText(
                        context,
                        if (next) "Linked: Text, effects & overlays sync with main track" else "Unlinked: Layers stay fixed",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                ToolbarBtn("⚙️", "Quality") { onActiveProToolTab(null); onActiveBatchBTab(null); onActiveParitySheet(if (activeParitySheet == "ExportSettings") null else "ExportSettings") }
                ToolbarBtn("📐", "Ratio") { onActiveSheet(if (activeSheet == EditorSubSheet.RATIO) EditorSubSheet.NONE else EditorSubSheet.RATIO) }
                ToolbarBtn("🚩", "Markers") { onActiveSheet(if (activeSheet == EditorSubSheet.MARKERS) EditorSubSheet.NONE else EditorSubSheet.MARKERS) }
                ToolbarBtn("↔", "Fit") { onTimelineZoomFit() }
                ToolbarBtn(if (loopPlayback) "🔂" else "🔁", if (loopPlayback) "Loop ON" else "Loop") { onToggleLoopPlayback() }
                ToolbarBtn("◀", "-1f") { onStepFrame(-33L) }
                ToolbarBtn("▶", "+1f") { onStepFrame(33L) }
            }
        }
    }
}
