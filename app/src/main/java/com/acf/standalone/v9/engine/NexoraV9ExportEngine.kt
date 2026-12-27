package com.acf.standalone.v9.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaExtractor
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.VideoCompositorSettings
import androidx.media3.common.util.Size
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.SpeedChangeEffect
import java.nio.ByteBuffer
import java.nio.ByteOrder
import androidx.media3.common.MimeTypes
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import androidx.compose.ui.graphics.toArgb
import com.acf.standalone.v9.ai.CaptionSegment
import com.acf.standalone.v9.ai.NexoraV9KaraokeEngine
import com.acf.standalone.v9.ui.V9RenderSnapshot
import com.acf.standalone.v9.ui.NexoraMediaSourceRouter
import java.io.File
import kotlin.math.abs

data class ExportStickerSpec(
    val glyph: String,
    val startMs: Long,
    val endMs: Long,
    val xNorm: Float = 0f,
    val yNorm: Float = 0f,
    val scale: Float = 1f
)

data class V9ExtraAudioSpec(
    val uri: Uri,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L
)

data class V9ClipExportOverrides(
    val snap: V9RenderSnapshot,
    val rotationDeg: Float = 0f,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    val clipOpacity: Float = 1f,
    val proGradeId: Int = 0,
    val maskType: Int = 0,
    val maskFeather: Float = 0.06f,
    val maskSize: Float = 0.36f,
    val maskInvert: Boolean = false,
    val chromaColorMode: Int = 0,
    val audioEq: NexoraAudioEqState = NexoraAudioEqState(),
    val audioPitch: Float = 1f,
    val clipAnimationsJson: String = "",
    val outTransitionType: String = "NONE",
    val outTransitionDurationMs: Long = 0L,
    val lutPath: String = "",
    val lutIntensity: Float = 1f,
    // TASK-0011: Exact 450-catalog IDs & 20-channel FX overrides (per-clip, zero collapsing)
    val proFxId: String = "",
    val proInAnimId: String = "",
    val proOutAnimId: String = "",
    val proComboAnimId: String = "",
    val proAnimDurationMs: Long = 600L,
    val proOutTransitionId: String = "",
    val proInTransitionId: String = "",
    val proInTransitionDurationMs: Long = 0L
)

data class V9VideoOverlaySpec(
    val uri: Uri,
    val startMs: Long,
    val endMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val xNorm: Float = 0f,
    val yNorm: Float = 0f,
    val scale: Float = 0.42f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val muted: Boolean = true,
    val volume: Float = 1f,
    val layerOrder: Int = 0
)

data class V9TimedImageOverlay(
    val bitmap: Bitmap,
    val startMs: Long,
    val endMs: Long,
    val xNorm: Float = 0f,
    val yNorm: Float = 0f,
    val scale: Float = 0.42f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val blendMode: String = "Normal"
)

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
object NexoraV9ExportEngine {

    internal fun sortVideoOverlays(overlays: List<V9VideoOverlaySpec>): List<V9VideoOverlaySpec> =
        overlays.sortedBy { it.layerOrder }

    internal fun isSupportedFrameDropFps(fps: Int): Boolean = fps in NexoraExportPreflight.SUPPORTED_FPS

    internal fun isOverlayVisibleAt(playMs: Long, startMs: Long, endMs: Long): Boolean {
        val safeStart = startMs.coerceAtLeast(0L)
        val safeEnd = endMs.coerceAtLeast(safeStart + 1L)
        return playMs in safeStart..safeEnd
    }

    /**
     * Pure speed-aware timeline duration calculation (prevents SFX/export desync).
     */
    internal fun computeTimelineDurationMs(clips: List<V9TimelineClip>): Long {
        if (clips.isEmpty()) return 0L
        return clips.sumOf { c ->
            val rawSpan = (c.trimOutMs - c.trimInMs).coerceAtLeast(200L)
            val safeSpeed = c.speed.coerceIn(0.25f, 4f)
            (rawSpan / safeSpeed).toLong().coerceAtLeast(200L)
        }
    }

    /**
     * Pure speed-aware AND overlap-aware timeline duration calculation
     * (prevents export progress/audio overestimate when A/B transitions overlap).
     */
    internal fun computeEffectiveDurationMs(
        clips: List<V9TimelineClip>,
        outTransitionIds: Map<String, String>,
        outTransitionDurationsMs: Map<String, Long>
    ): Long {
        if (clips.isEmpty()) return 0L
        val pairs = clips.map { c ->
            val rawSpan = (c.trimOutMs - c.trimInMs).coerceAtLeast(200L)
            val safeSpeed = c.speed.coerceIn(0.25f, 4f)
            c.id to (rawSpan / safeSpeed).toLong().coerceAtLeast(200L)
        }
        return NexoraABCrossDissolvePlanner.buildSchedule(pairs, outTransitionIds, outTransitionDurationsMs).totalDurationMs
    }

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val exportIoExecutor by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }
    @Volatile private var activeTransformer: Transformer? = null
    @Volatile private var progressRunnable: Runnable? = null
    @Volatile private var activeTempFiles: List<File> = emptyList()

    private fun cleanupActiveTempFiles() {
        val files = activeTempFiles
        activeTempFiles = emptyList()
        files.forEach { runCatching { it.delete() } }
    }

    fun cancelExport() {
        activeJobId = 0L
        mainHandler.post {
            progressRunnable?.let { mainHandler.removeCallbacks(it) }
            progressRunnable = null
            runCatching { activeTransformer?.cancel() }
            activeTransformer = null
            cleanupActiveTempFiles()
        }
    }

    fun hasVisualOrAudioEdits(
        snap: V9RenderSnapshot,
        rotationDeg: Float,
        flipX: Boolean,
        flipY: Boolean = false,
        attachedAudioUri: Uri?
    ): Boolean {
        return abs(snap.brightness) > 0.01f ||
            abs(snap.contrast - 1f) > 0.01f ||
            abs(snap.saturation - 1f) > 0.01f ||
            abs(snap.warmth) > 0.01f ||
            abs(snap.tint) > 0.01f ||
            abs(snap.exposure) > 0.01f ||
            abs(snap.sharpness) > 0.05f ||
            abs(snap.vignette) > 0.05f ||
            abs(snap.rgbSplit) > 0.01f ||
            abs(snap.chromaKey) > 0.05f ||
            abs(snap.speed - 1f) > 0.01f ||
            abs(snap.volume - 1f) > 0.01f ||
            ((rotationDeg.toInt() % 360) != 0) ||
            flipX ||
            flipY ||
            attachedAudioUri != null
    }

    private val exportJobCounter = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile private var activeJobId: Long = 0L

    private fun publishToDownloads(context: Context, tempFile: File, displayName: String): String {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, displayName)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, "video/mp4")
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(android.provider.MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore insert failed")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    tempFile.inputStream().use { inp -> inp.copyTo(out) }
                } ?: throw IllegalStateException("Unable to open MediaStore output stream")
                val doneValues = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                return "Download/$displayName"
            } catch (e: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            val outDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!outDir.exists()) outDir.mkdirs()
            val dest = File(outDir, displayName)
            tempFile.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf("video/mp4"), null)
            return "Download/$displayName"
        }
    }

    fun exportAsync(
        context: Context,
        videoUri: Uri,
        snap: V9RenderSnapshot,
        rotationDeg: Float = 0f,
        flipX: Boolean = false,
        flipY: Boolean = false,
        targetFps: Int = 30,
        useHevc: Boolean = false,
        targetBitrateMbps: Int = 10,
        customFileName: String = "",
        attachedAudioUri: Uri? = null,
        clips: List<V9TimelineClip> = emptyList(),
        pipBitmap: Bitmap? = null,
        overlayVideoUri: Uri? = null,
        overlayMuted: Boolean = true,
        overlayStartMs: Long = 0L,
        overlayEndMs: Long = 0L,
        pipOffsetX: Float = 0f,
        pipOffsetY: Float = 0f,
        overlayScale: Float = 0.42f,
        overlayOpacity: Float = 1f,
        karaokeOn: Boolean = false,
        karaokePresetId: String = "shayari_gold",
        textOffsetX: Float = 0f,
        textOffsetY: Float = 0f,
        targetHeight: Int = 1080,
        mainClipMuted: Boolean = false,
        audioMuted: Boolean = false,
        audioPitch: Float = 1f,
        maskType: Int = 0,
        targetAspectRatio: Float = 0f,
        filmGrain: Float = 0f,
        dreamyGlow: Float = 0f,
        videoFadeSec: Float = 0f,
        clipAnimationsJson: String = "",
        clipEffectsJson: String = "",
        cinemaBars: Boolean = false,
        beatFlash: Boolean = false,
        proGradeId: Int = 0,
        filmScratches: Boolean = false,
        invertXray: Boolean = false,
        pixelate: Float = 0f,
        comicMode: Boolean = false,
        kaleidoscope: Boolean = false,
        shakeIntensity: Float = 0f,
        shakeStartMs: Long = 0L,
        shakeEndMs: Long = 0L,
        clipOpacity: Float = 1f,
        activeSticker: String = "",
        stickerOffsetX: Float = 0f,
        stickerOffsetY: Float = -40f,
        stickerScale: Float = 1f,
        audioFadeMs: Long = 0L,
        maskFeather: Float = 0.06f,
        maskSize: Float = 0.36f,
        maskRotation: Float = 0f,
        maskInvert: Boolean = false,
        maskCenterX: Float = 0.5f,
        maskCenterY: Float = 0.5f,
        chromaColorMode: Int = 0,
        chromaFeather: Float = 0.14f,
        chromaSpill: Float = 0.5f,
        whites: Float = 0f,
        blacks: Float = 0f,
        fade: Float = 0f,
        proTextStyle: ProTextStyle = ProTextStyle(),
        extraTextLayers: List<NexoraTextLayer> = emptyList(),
        srtCues: List<SrtCue> = emptyList(),
        audioEq: NexoraAudioEqState = NexoraAudioEqState(),
        sfxClips: List<NexoraSfxClip> = emptyList(),
        canvasBgName: String = "Black",
        stickerRotationDeg: Float = 0f,
        stickerStartMs: Long = 0L,
        stickerEndMs: Long = 60000L,
        overlaySpliceName: String = "Normal",
        extraStickers: List<ExportStickerSpec> = emptyList(),
        drawOverlayBitmap: Bitmap? = null,
        extraAudioUris: List<Uri> = emptyList(),
        extraAudioSpecs: List<V9ExtraAudioSpec> = emptyList(),
        clipOverrides: Map<String, V9ClipExportOverrides> = emptyMap(),
        extraImageOverlays: List<V9TimedImageOverlay> = emptyList(),
        extraVideoOverlays: List<V9VideoOverlaySpec> = emptyList(),
        onProgress: (Int) -> Unit = {},
        onResult: (String) -> Unit
    ) {
        val jobId = exportJobCounter.incrementAndGet()
        activeJobId = jobId
        exportIoExecutor.execute {
            val probedDurationMs = if (clips.isNotEmpty()) {
                computeTimelineDurationMs(clips)
            } else {
                val mmr = android.media.MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, videoUri)
                    mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                } catch (_: Throwable) {
                    0L
                } finally {
                    runCatching { mmr.release() }
                }
            }
            val sfxMixWav = if (sfxClips.isNotEmpty()) {
                runCatching {
                    NexoraSfxSynthesizer.buildTimedSfxMixWav(context, sfxClips, probedDurationMs.coerceAtLeast(1000L))
                }.getOrNull()
            } else null
            // Pre-parse per-clip .cube LUT files on IO thread (zero disk I/O on GL/main thread)
            val preParsedLuts = mutableMapOf<String, V9ParsedLut>()
            clipOverrides.values.map { it.lutPath }.filter { it.isNotBlank() }.distinct().forEach { path ->
                runCatching {
                    val f = File(path)
                    if (f.exists() && f.isFile && f.length() in 1L..(8L * 1024L * 1024L)) {
                        preParsedLuts[path] = NexoraV9LutLoader.parseCubeText(f.readText(Charsets.UTF_8)).getOrThrow()
                    }
                }
            }
            if (activeJobId != jobId) {
                runCatching { sfxMixWav?.delete() }
                return@execute
            }
            mainHandler.post {
                if (activeJobId != jobId) return@post
                progressRunnable?.let { mainHandler.removeCallbacks(it) }
                progressRunnable = null
                runCatching { activeTransformer?.cancel() }
                activeTransformer = null
                try {
                    val totalDurationMs = probedDurationMs
                    val cleanBase = customFileName.trim().replace(Regex("[^A-Za-z0-9_\\-]"), "_").trim('_').take(48)
                    val displayName = if (cleanBase.isNotBlank()) "${cleanBase}.mp4" else "NEXORA_EXPORT_${System.currentTimeMillis()}.mp4"
                    val outMp4 = File(context.cacheDir, "tmp_${jobId}_$displayName")

                // 1. Build per-clip GPU Video Effects matching live preview (avoids primary-only export bug)
                fun buildVideoEffectsFor(
                    effSnap: V9RenderSnapshot,
                    effSpeedRaw: Float,
                    effRotDeg: Float,
                    effFlipX: Boolean,
                    effFlipY: Boolean,
                    effOpacity: Float,
                    effGradeId: Int,
                    effMaskType: Int,
                    effMaskFeather: Float,
                    effMaskSize: Float,
                    effMaskInvert: Boolean,
                    effChromaColor: Int,
                    sharedOverlays: List<TextureOverlay>,
                    effLutPath: String = "",
                    effLutIntensity: Float = 1f,
                    effProFxId: String = ""
                ): MutableList<Effect> {
                    val proFx = com.acf.standalone.v9.engine.NexoraProCatalogEngineBridge.resolveFxShaderParams(
                        fxId = effProFxId,
                        baseBrightness = effSnap.brightness,
                        baseContrast = effSnap.contrast,
                        baseSaturation = effSnap.saturation,
                        baseWarmth = effSnap.warmth,
                        baseVignette = effSnap.vignette,
                        baseSharpness = effSnap.sharpness
                    )
                    val eGrain = maxOf(filmGrain, proFx?.filmGrain ?: 0f)
                    val eGlow = maxOf(dreamyGlow, proFx?.dreamyGlow ?: 0f)
                    val eBars = cinemaBars || (proFx?.cinemaBars == true)
                    val eFlash = beatFlash || (proFx?.beatFlash == true)
                    val eScratches = filmScratches || (proFx?.filmScratches == true)
                    val eInvert = invertXray || (proFx?.invertXray == true)
                    val ePixelate = maxOf(pixelate, proFx?.pixelate ?: 0f)
                    val eComic = comicMode || (proFx?.comicMode == true)
                    val eKaleido = kaleidoscope || (proFx?.kaleidoscope == true)
                    val eGrade = if ((proFx?.proGradeId ?: 0) > 0) proFx!!.proGradeId else effGradeId
                    val eRgb = maxOf(effSnap.rgbSplit, proFx?.rgbSplit ?: 0f)
                    val eVhs = maxOf(effSnap.vhsAmount, proFx?.vhsAmount ?: 0f)
                    val eVig = maxOf(effSnap.vignette, proFx?.vignette ?: 0f)
                    val eSharp = maxOf(effSnap.sharpness, proFx?.sharpness ?: 0f)
                    val eWarmth = proFx?.warmth ?: effSnap.warmth
                    val eTint = proFx?.tint ?: effSnap.tint
                    val eExposure = proFx?.exposure ?: effSnap.exposure
                    val effects = mutableListOf<Effect>()
                    val effBright = effSnap.brightness.coerceIn(-0.9f, 0.9f)
                    if (abs(effBright) > 0.01f) {
                        effects.add(Brightness(effBright))
                    }
                    val effContrast = (effSnap.contrast - 1f).coerceIn(-0.9f, 0.9f)
                    if (abs(effContrast) > 0.01f) {
                        effects.add(Contrast(effContrast))
                    }
                    val effSat = ((effSnap.saturation - 1f) * 100f).coerceIn(-100f, 100f)
                    if (abs(effSat) > 1f) {
                        effects.add(HslAdjustment.Builder().adjustSaturation(effSat).build())
                    }
                    if (abs(effSnap.warmth) > 0.02f || abs(effSnap.tint) > 0.02f) {
                        val rScale = (1f + effSnap.warmth * 0.25f).coerceIn(0.5f, 1.8f)
                        val gScale = (1f + effSnap.tint * 0.25f).coerceIn(0.5f, 1.8f)
                        val bScale = (1f - effSnap.warmth * 0.25f).coerceIn(0.5f, 1.8f)
                        effects.add(
                            RgbAdjustment.Builder()
                                .setRedScale(rScale)
                                .setGreenScale(gScale)
                                .setBlueScale(bScale)
                                .build()
                        )
                    }
                    if (
                        eVig > 0.05f ||
                        eRgb > 0.01f ||
                        eSharp > 0.05f ||
                        effSnap.chromaKey > 0.05f ||
                        abs(effSnap.highlights) > 0.02f ||
                        abs(effSnap.shadows) > 0.02f ||
                        eVhs > 0.02f ||
                        effMaskType > 0 ||
                        eGrain > 0.02f ||
                        eGlow > 0.02f ||
                        videoFadeSec > 0.05f ||
                        eBars ||
                        eFlash ||
                        eGrade > 0 ||
                        eScratches ||
                        eInvert ||
                        ePixelate > 0.01f ||
                        eComic ||
                        eKaleido ||
                        shakeIntensity > 0.01f ||
                        effOpacity < 0.99f ||
                        abs(whites) > 0.01f ||
                        abs(blacks) > 0.01f ||
                        fade > 0.01f ||
                        abs(eWarmth) > 0.01f ||
                        abs(eTint) > 0.01f ||
                        abs(eExposure) > 0.01f
                    ) {
                        effects.add(
                            NexoraV9CompositeGlEffect(
                                vignette = eVig,
                                rgbSplit = eRgb,
                                sharpness = eSharp,
                                chromaKey = effSnap.chromaKey,
                                highlights = effSnap.highlights,
                                shadows = effSnap.shadows,
                                vhsAmount = eVhs,
                                maskType = effMaskType,
                                filmGrain = eGrain,
                                dreamyGlow = eGlow,
                                videoFadeSec = videoFadeSec,
                                totalDurationSec = (totalDurationMs / 1000f).coerceAtLeast(0f),
                                cinemaBars = eBars,
                                beatFlash = eFlash,
                                proGradeId = eGrade,
                                filmScratches = eScratches,
                                invertXray = eInvert,
                                pixelate = ePixelate,
                                comicMode = eComic,
                                kaleidoscope = eKaleido,
                                shakeIntensity = shakeIntensity,
                                shakeStartSec = (shakeStartMs.coerceAtLeast(0L) / 1000f),
                                shakeEndSec = (shakeEndMs.coerceAtLeast(0L) / 1000f),
                                clipOpacity = effOpacity,
                                maskFeather = effMaskFeather,
                                maskSize = effMaskSize,
                                maskRotation = maskRotation,
                                maskInvert = effMaskInvert,
                                maskCenterX = maskCenterX,
                                maskCenterY = maskCenterY,
                                chromaColorMode = effChromaColor,
                                chromaFeather = chromaFeather,
                                chromaSpill = chromaSpill,
                                whites = whites,
                                blacks = blacks,
                                fade = fade,
                                warmth = eWarmth,
                                tint = eTint,
                                exposure = eExposure
                            )
                        )
                    }
                    if (effLutPath.isNotBlank()) {
                        preParsedLuts[effLutPath]?.let { parsedLut ->
                            effects.add(NexoraCubeLutGlEffect(parsedLut, effLutIntensity.coerceIn(0f, 1f)))
                        }
                    }
                    val effSpeed = effSpeedRaw.coerceIn(0.25f, 3.0f)
                    if (abs(effSpeed - 1f) > 0.02f) {
                        effects.add(SpeedChangeEffect(effSpeed))
                    }
                    val normRot = ((effRotDeg % 360f) + 360f) % 360f
                    if (normRot != 0f || effFlipX || effFlipY) {
                        effects.add(
                            ScaleAndRotateTransformation.Builder()
                                .setRotationDegrees(-normRot)
                                .setScale(if (effFlipX) -1f else 1f, if (effFlipY) -1f else 1f)
                                .build()
                        )
                    }
                    if (isSupportedFrameDropFps(targetFps)) {
                        effects.add(FrameDropEffect.createDefaultFrameDropEffect(targetFps.toFloat()))
                    }
                    if (targetHeight in listOf(360, 480, 720, 1080, 1440, 2160)) {
                        if (targetAspectRatio > 0.1f) {
                            val outH = (targetHeight / 2) * 2
                            val outW = (((targetHeight * targetAspectRatio).toInt()) / 2) * 2
                            effects.add(
                                Presentation.createForWidthAndHeight(
                                    outW.coerceAtLeast(360),
                                    outH.coerceAtLeast(360),
                                    Presentation.LAYOUT_SCALE_TO_FIT
                                )
                            )
                        } else {
                            effects.add(Presentation.createForHeight(targetHeight))
                        }
                    }
                    if (sharedOverlays.isNotEmpty()) {
                        effects.add(OverlayEffect(com.google.common.collect.ImmutableList.copyOf(sharedOverlays)))
                    }
                    return effects
                }

                val safeSpeed = snap.speed.coerceIn(0.25f, 3.0f)
                val safePitch = audioPitch.coerceIn(0.5f, 2.0f)
                val needsSonic = abs(safeSpeed - 1f) > 0.02f || abs(safePitch - 1f) > 0.02f

                // 2. Burn-in Timed Karaoke Text & PIP Overlays
                val overlays = mutableListOf<TextureOverlay>()
                val bgMatteBmp = runCatching {
                    NexoraCanvasBgCatalog.renderCanvasBorderMatte(canvasBgName, 720, 1280, 14)
                }.getOrNull()
                if (bgMatteBmp != null) {
                    overlays.add(BitmapOverlay.createStaticBitmapOverlay(bgMatteBmp))
                }
                if (extraImageOverlays.isNotEmpty()) {
                    extraImageOverlays.filter { !it.bitmap.isRecycled }.forEach { ov ->
                        val blended = runCatching {
                            NexoraBlendModeHelper.applyBlendToBitmap(ov.bitmap, ov.blendMode)
                        }.getOrDefault(ov.bitmap)
                        val ox = (ov.xNorm * 1.8f).coerceIn(-0.88f, 0.88f)
                        val oy = (-ov.yNorm * 1.8f).coerceIn(-0.88f, 0.88f)
                        val oScale = ov.scale.coerceIn(0.1f, 2.0f)
                        val oAlpha = ov.opacity.coerceIn(0f, 1f)
                        val oRot = -ov.rotationDeg
                        overlays.add(object : BitmapOverlay() {
                            override fun getBitmap(presentationTimeUs: Long): Bitmap = blended
                            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                                val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                                val visible = isOverlayVisibleAt(playMs, ov.startMs, ov.endMs)
                                return OverlaySettings.Builder()
                                    .setScale(oScale, oScale)
                                    .setBackgroundFrameAnchor(ox, oy)
                                    .setRotationDegrees(oRot)
                                    .setAlphaScale(if (visible) oAlpha else 0f)
                                    .build()
                            }
                        })
                    }
                } else if (pipBitmap != null && !pipBitmap.isRecycled) {
                    val blendedPip = runCatching {
                        NexoraBlendModeHelper.applyBlendToBitmap(pipBitmap, overlaySpliceName)
                    }.getOrDefault(pipBitmap)
                    val normPipX = (pipOffsetX / 300f).coerceIn(-0.85f, 0.85f)
                    val normPipY = (-pipOffsetY / 300f).coerceIn(-0.85f, 0.85f)
                    val safePipScale = overlayScale.coerceIn(0.1f, 1.5f)
                    val safePipAlpha = overlayOpacity.coerceIn(0f, 1f)
                    val pipSettings = OverlaySettings.Builder()
                        .setScale(safePipScale, safePipScale)
                        .setBackgroundFrameAnchor(normPipX, normPipY)
                        .setAlphaScale(safePipAlpha)
                        .build()
                    overlays.add(BitmapOverlay.createStaticBitmapOverlay(blendedPip, pipSettings))
                }
                if (snap.customText.isNotBlank()) {
                    val preset = NexoraV9KaraokeEngine.stylePresets.firstOrNull { it.id == karaokePresetId }
                        ?: NexoraV9KaraokeEngine.stylePresets.first()
                    val baseArgb = preset.baseColor.toArgb()
                    val hiArgb = preset.highlightColor.toArgb()
                    val relSize = (preset.fontSizeSp / 14f).coerceIn(1.1f, 2.0f)
                    val words = if (karaokeOn) {
                        NexoraV9KaraokeEngine.splitToWords(
                            CaptionSegment(0L, totalDurationMs.coerceAtLeast(1000L), snap.customText)
                        )
                    } else {
                        emptyList()
                    }
                    val normTextX = (textOffsetX / 300f).coerceIn(-0.85f, 0.85f)
                    val normTextY = (-textOffsetY / 300f).coerceIn(-0.85f, 0.85f)
                    if (karaokeOn && words.isNotEmpty()) {
                        val textSettings = OverlaySettings.Builder()
                            .setBackgroundFrameAnchor(normTextX, normTextY)
                            .build()
                        overlays.add(object : TextOverlay() {
                            override fun getText(presentationTimeUs: Long): SpannableString {
                                val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                                val activeIdx = NexoraV9KaraokeEngine.activeWordIndex(words, playMs)
                                val joined = words.joinToString(" ") { it.word }
                                val span = SpannableString(joined)
                                span.setSpan(RelativeSizeSpan(relSize), 0, span.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                                var cursor = 0
                                words.forEachIndexed { i, wt ->
                                    val end = (cursor + wt.word.length).coerceAtMost(span.length)
                                    val col = if (i == activeIdx) hiArgb else baseArgb
                                    span.setSpan(ForegroundColorSpan(col), cursor, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    cursor = end + 1
                                }
                                return span
                            }

                            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings = textSettings
                        })
                    } else {
                        val baseBmp = NexoraProTextEngine.renderStyledTextBitmap(snap.customText, proTextStyle)
                        overlays.add(object : BitmapOverlay() {
                            private var lastVisible = snap.customText
                            private var cachedBmp = baseBmp
                            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                                if (proTextStyle.animationId == "typewriter") {
                                    val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                                    val fr = NexoraProTextEngine.evaluateAnimation(snap.customText, playMs, 0L, totalDurationMs, proTextStyle)
                                    if (fr.visibleText != lastVisible) {
                                        lastVisible = fr.visibleText
                                        cachedBmp = NexoraProTextEngine.renderStyledTextBitmap(fr.visibleText, proTextStyle)
                                    }
                                    return cachedBmp
                                }
                                return baseBmp
                            }

                            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                                val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                                val fr = NexoraProTextEngine.evaluateAnimation(snap.customText, playMs, 0L, totalDurationMs, proTextStyle)
                                return OverlaySettings.Builder()
                                    .setBackgroundFrameAnchor(normTextX, (normTextY - fr.offsetYNorm).coerceIn(-0.92f, 0.92f))
                                    .setScale(fr.scale, fr.scale)
                                    .setAlphaScale(fr.alpha)
                                    .build()
                            }
                        })
                    }
                }
                extraTextLayers.filter { it.text.isNotBlank() }.forEach { lyr ->
                    val lx = (lyr.offsetX / 300f).coerceIn(-0.85f, 0.85f)
                    val ly = (-lyr.offsetY / 300f).coerceIn(-0.85f, 0.85f)
                    val lyrBmp = NexoraProTextEngine.renderStyledTextBitmap(lyr.text, lyr.style)
                    overlays.add(object : BitmapOverlay() {
                        override fun getBitmap(presentationTimeUs: Long): Bitmap = lyrBmp
                        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                            val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                            if (playMs < lyr.startMs || playMs > lyr.endMs) {
                                return OverlaySettings.Builder().setAlphaScale(0f).build()
                            }
                            val fr = NexoraProTextEngine.evaluateAnimation(lyr.text, playMs, lyr.startMs, lyr.endMs, lyr.style)
                            return OverlaySettings.Builder()
                                .setBackgroundFrameAnchor(lx, (ly - fr.offsetYNorm).coerceIn(-0.92f, 0.92f))
                                .setScale(fr.scale, fr.scale)
                                .setAlphaScale(fr.alpha)
                                .build()
                        }
                    })
                }
                if (srtCues.isNotEmpty()) {
                    val srtStyle = ProTextStyle(
                        fontId = "sans",
                        fontSizeSp = 18f,
                        textColorArgb = 0xFFFFFFFF.toInt(),
                        bgColorArgb = 0xFF000000.toInt(),
                        bgAlpha = 0.72f,
                        bold = true
                    )
                    val emptyBmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
                    overlays.add(object : BitmapOverlay() {
                        private var lastCueText = ""
                        private var cachedCueBmp = emptyBmp
                        override fun getBitmap(presentationTimeUs: Long): Bitmap {
                            val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                            val cue = NexoraProTextEngine.activeCueAt(srtCues, playMs)
                            val txt = cue?.text ?: ""
                            if (txt != lastCueText) {
                                lastCueText = txt
                                cachedCueBmp = if (txt.isBlank()) emptyBmp else NexoraProTextEngine.renderStyledTextBitmap(txt, srtStyle, 1.8f)
                            }
                            return cachedCueBmp
                        }
                        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                            val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                            val cue = NexoraProTextEngine.activeCueAt(srtCues, playMs)
                            return OverlaySettings.Builder()
                                .setBackgroundFrameAnchor(0f, -0.76f)
                                .setAlphaScale(if (cue != null) 1f else 0f)
                                .build()
                        }
                    })
                }
                if (activeSticker.isNotBlank()) {
                    val normSX = (stickerOffsetX / 300f).coerceIn(-0.85f, 0.85f)
                    val normSY = (-stickerOffsetY / 300f).coerceIn(-0.85f, 0.85f)
                    val safeSScale = stickerScale.coerceIn(0.4f, 3.0f)
                    val stickerBmp = NexoraCanvasBgCatalog.renderStickerBitmap(activeSticker, 200)
                    val sStart = stickerStartMs.coerceAtLeast(0L)
                    val sEnd = stickerEndMs.coerceAtLeast(sStart + 200L)
                    overlays.add(object : BitmapOverlay() {
                        override fun getBitmap(presentationTimeUs: Long): Bitmap = stickerBmp
                        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                            val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                            val visible = playMs in sStart..sEnd
                            return OverlaySettings.Builder()
                                .setBackgroundFrameAnchor(normSX, normSY)
                                .setScale(safeSScale, safeSScale)
                                .setRotationDegrees(-stickerRotationDeg)
                                .setAlphaScale(if (visible) 1f else 0f)
                                .build()
                        }
                    })
                }
                if (extraStickers.isNotEmpty()) {
                    extraStickers.filter { it.glyph.isNotBlank() }.forEach { st ->
                        val stBmp = NexoraCanvasBgCatalog.renderStickerBitmap(st.glyph, 200)
                        val stX = (st.xNorm * 1.8f).coerceIn(-0.88f, 0.88f)
                        val stY = (-st.yNorm * 1.8f).coerceIn(-0.88f, 0.88f)
                        val stScale = (st.scale * 0.65f).coerceIn(0.25f, 2.5f)
                        val sStart = st.startMs.coerceAtLeast(0L)
                        val sEnd = st.endMs.coerceAtLeast(sStart + 200L)
                        overlays.add(object : BitmapOverlay() {
                            override fun getBitmap(presentationTimeUs: Long): Bitmap = stBmp
                            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                                val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                                val visible = playMs in sStart..sEnd
                                return OverlaySettings.Builder()
                                    .setBackgroundFrameAnchor(stX, stY)
                                    .setScale(stScale, stScale)
                                    .setAlphaScale(if (visible) 1f else 0f)
                                    .build()
                            }
                        })
                    }
                }
                if (drawOverlayBitmap != null && !drawOverlayBitmap.isRecycled) {
                    overlays.add(BitmapOverlay.createStaticBitmapOverlay(drawOverlayBitmap))
                }
                fun buildMainAudioProcessors(
                    clipDurMs: Long,
                    fadeInMs: Long,
                    fadeOutMs: Long,
                    clipSpeed: Float = safeSpeed,
                    clipVolume: Float = snap.volume,
                    clipEq: NexoraAudioEqState = audioEq,
                    clipPitch: Float = safePitch
                ): List<AudioProcessor> {
                    val list = mutableListOf<AudioProcessor>()
                    val effSpeed = clipSpeed.coerceIn(0.25f, 4f)
                    val effPitch = clipPitch.coerceIn(0.5f, 2f)
                    val effNeedsSonic = kotlin.math.abs(effSpeed - 1f) > 0.01f || kotlin.math.abs(effPitch - 1f) > 0.01f
                    if (effNeedsSonic) {
                        val sonic = SonicAudioProcessor()
                        sonic.setSpeed(effSpeed)
                        sonic.setPitch(effPitch)
                        list.add(sonic)
                    }
                    val scaledDurMs = (clipDurMs / effSpeed).toLong().coerceAtLeast(200L)
                    if (clipEq.isActive()) {
                        list.add(EqNoiseGateAudioProcessor(clipEq))
                    }
                    val effVol = clipVolume.coerceIn(0f, 1f)
                    if (fadeInMs > 0L || fadeOutMs > 0L || effVol < 0.99f) {
                        list.add(FadeVolumeAudioProcessor(scaledDurMs, fadeInMs, fadeOutMs, effVol))
                    }
                    return list
                }

                // 3. Build EditedMediaItem list with per-clip effects, speed, transforms & audio EQ
                val editedItems = if (clips.isNotEmpty()) {
                    clips.mapIndexed { idx, c ->
                        val ov = clipOverrides[c.id]
                        val clipUri = c.sourceUri?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) } ?: videoUri
                        val rawClipDurMs = (c.trimOutMs - c.trimInMs).coerceAtLeast(200L)
                        val effSpeed = c.speed.coerceIn(0.25f, 4f)
                        val scaledClipDurMs = (rawClipDurMs / effSpeed).toLong().coerceAtLeast(200L)
                        val cFadeIn = if (idx == 0) audioFadeMs else 0L
                        val cFadeOut = if (idx == clips.lastIndex) audioFadeMs else 0L
                        val clipVideoEffects = buildVideoEffectsFor(
                            effSnap = ov?.snap ?: snap,
                            effSpeedRaw = effSpeed,
                            effRotDeg = ov?.rotationDeg ?: rotationDeg,
                            effFlipX = ov?.flipX ?: flipX,
                            effFlipY = ov?.flipY ?: flipY,
                            effOpacity = ov?.clipOpacity ?: clipOpacity,
                            effGradeId = ov?.proGradeId ?: proGradeId,
                            effMaskType = ov?.maskType ?: maskType,
                            effMaskFeather = ov?.maskFeather ?: maskFeather,
                            effMaskSize = ov?.maskSize ?: maskSize,
                            effMaskInvert = ov?.maskInvert ?: maskInvert,
                            effChromaColor = ov?.chromaColorMode ?: chromaColorMode,
                            sharedOverlays = overlays,
                            effLutPath = ov?.lutPath.orEmpty(),
                            effLutIntensity = ov?.lutIntensity ?: 1f,
                            effProFxId = ov?.proFxId.orEmpty()
                        )
                        val exportAnimStack = NexoraAnimationEngine.fromJson(ov?.clipAnimationsJson ?: clipAnimationsJson)
                        val exportFxStack = NexoraEffectsEngine.fromJson(clipEffectsJson)
                        val trType = ov?.outTransitionType ?: "NONE"
                        val trDurMs = (ov?.outTransitionDurationMs ?: 0L).coerceAtLeast(0L)
                        val proOutTrId = ov?.proOutTransitionId.orEmpty()
                        val proInTrId = ov?.proInTransitionId.orEmpty()
                        val proInTrDur = (ov?.proInTransitionDurationMs ?: 0L).coerceAtLeast(0L)
                        val proInAnimId = ov?.proInAnimId.orEmpty()
                        val proOutAnimId = ov?.proOutAnimId.orEmpty()
                        val proComboAnimId = ov?.proComboAnimId.orEmpty()
                        val proAnimDurMs = (ov?.proAnimDurationMs ?: 600L).coerceAtLeast(200L)
                        val hasProAnim = proInAnimId.isNotBlank() || proOutAnimId.isNotBlank() || proComboAnimId.isNotBlank()
                        val hasProTr = (proOutTrId.isNotBlank() && trDurMs > 0L) || (proInTrId.isNotBlank() && proInTrDur > 0L)
                        val willUseABDualSequence = clips.size >= 2 && extraVideoOverlays.isEmpty() && overlayVideoUri == null &&
                            clips.any { cl ->
                                val tid = clipOverrides[cl.id]?.proOutTransitionId.orEmpty()
                                tid.isNotBlank() && tid != "none"
                            }
                        val hasOutTransition = trType != "NONE" && trDurMs > 0L
                        if (exportAnimStack.isNotEmpty() || exportFxStack.isNotEmpty() || hasOutTransition || hasProAnim || hasProTr) {
                            clipVideoEffects.add(object : MatrixTransformation {
                                override fun getMatrix(presentationTimeUs: Long): android.graphics.Matrix {
                                    val tMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                                    val af = NexoraAnimationEngine.evaluateStack(
                                        animations = exportAnimStack,
                                        playheadMs = tMs,
                                        clipStartMs = 0L,
                                        clipEndMs = scaledClipDurMs.coerceAtLeast(100L)
                                    )
                                    val proAf = if (hasProAnim) {
                                        NexoraProCatalogEngineBridge.evaluateCombinedAnimations(
                                            inAnimId = proInAnimId,
                                            outAnimId = proOutAnimId,
                                            comboAnimId = proComboAnimId,
                                            localMs = tMs,
                                            clipDurMs = scaledClipDurMs.coerceAtLeast(400L),
                                            animDurMs = proAnimDurMs
                                        )
                                    } else V9ClipAnimFrame()
                                    val fxu = NexoraEffectsEngine.evaluateStack(exportFxStack, tMs)
                                    val proOutTr = if (proOutTrId.isNotBlank() && trDurMs > 0L) {
                                        NexoraABTransitionPlanner.evaluateOutgoing(proOutTrId, tMs, scaledClipDurMs, trDurMs)?.frame
                                    } else null
                                    val proInTr = if (proInTrId.isNotBlank() && proInTrDur > 0L) {
                                        NexoraABTransitionPlanner.evaluateIncoming(proInTrId, tMs, scaledClipDurMs, proInTrDur)?.frame
                                    } else null
                                    val trProg = if (proOutTr == null && hasOutTransition) {
                                        NexoraTransitionMath.calculateTransitionProgress(tMs, scaledClipDurMs, trDurMs)
                                    } else 0f
                                    val tr = NexoraTransitionMath.evaluateOutTransition(trType, trProg)
                                    val trScale = (proOutTr?.scale ?: 1f) * (proInTr?.scale ?: 1f) * (if (proOutTr == null) tr.scale else 1f)
                                    val trRot = (proOutTr?.rotationDeg ?: 0f) + (proInTr?.rotationDeg ?: 0f) + (if (proOutTr == null) tr.rotDeg else 0f)
                                    val trTx = (proOutTr?.shiftX ?: 0f) + (proInTr?.shiftX ?: 0f) + (if (proOutTr == null) tr.txNorm else 0f)
                                    val flipXMul = (if (proOutTr?.flipX == true || proInTr?.flipX == true) -1f else 1f)
                                    val flipYMul = (if (proOutTr?.flipY == true || proInTr?.flipY == true) -1f else 1f)
                                    return android.graphics.Matrix().apply {
                                        postScale(
                                            (af.scaleX * proAf.zoom * fxu.shakeZoom * trScale).coerceIn(0.1f, 4f) * flipXMul,
                                            (af.scaleY * proAf.zoom * fxu.shakeZoom * trScale).coerceIn(0.1f, 4f) * flipYMul
                                        )
                                        postRotate(af.rotZDeg + proAf.rotDeg + fxu.shakeRot + trRot)
                                        postTranslate(
                                            (((af.txPx + proAf.txPx + fxu.shakeX) / 540f) + trTx).coerceIn(-2f, 2f),
                                            ((-(af.tyPx + proAf.tyPx + fxu.shakeY) / 960f) + (if (proOutTr == null) tr.tyNorm else 0f)).coerceIn(-2f, 2f)
                                        )
                                    }
                                }
                            })
                        }
                        if (hasProTr) {
                            // TASK-0014 P1 fix: suppressAlphaDim=true when dual-sequence Porter-Duff A/B
                            // cross-dissolve drives top-lane alpha so midpoint brightness isn't double-dimmed.
                            clipVideoEffects.add(
                                NexoraTransitionShaderEffect(
                                    clipDurMs = scaledClipDurMs,
                                    outTransitionId = proOutTrId,
                                    outTransitionDurMs = trDurMs,
                                    inTransitionId = proInTrId,
                                    inTransitionDurMs = proInTrDur,
                                    suppressAlphaDim = willUseABDualSequence
                                )
                            )
                        }
                        if (trType == "BLACK_FADE" || trType == "WHITE_FLASH" || trType == "GLITCH") {
                            val flashColor = if (trType == "BLACK_FADE") Color.BLACK else Color.WHITE
                            val flashBmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
                                eraseColor(flashColor)
                            }
                            clipVideoEffects.add(
                                OverlayEffect(
                                    com.google.common.collect.ImmutableList.of(
                                        object : BitmapOverlay() {
                                            override fun getBitmap(presentationTimeUs: Long): Bitmap = flashBmp
                                            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                                                val tMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                                                val trProg = NexoraTransitionMath.calculateTransitionProgress(tMs, scaledClipDurMs, trDurMs)
                                                val tr = NexoraTransitionMath.evaluateOutTransition(trType, trProg)
                                                val alpha = if (trType == "BLACK_FADE") tr.blackAlpha else tr.whiteAlpha
                                                return OverlaySettings.Builder()
                                                    .setScale(4f, 4f)
                                                    .setAlphaScale(alpha.coerceIn(0f, 1f))
                                                    .build()
                                            }
                                        }
                                    )
                                )
                            )
                        }
                        val resolvedMime = NexoraMediaSourceRouter.resolveMimeType(context, clipUri, c.label)
                            .ifBlank { c.mimeType }
                        val isImageClip = NexoraMediaSourceRouter.isImageClipForExport(
                            explicitIsImage = c.isImage,
                            sourceUriString = clipUri.toString(),
                            resolvedMimeType = resolvedMime
                        )
                        if (isImageClip) {
                            val imgMime = NexoraMediaSourceRouter.resolveImageMimeType(
                                c.label,
                                clipUri.toString(),
                                resolvedMime
                            )
                            val imgMi = MediaItem.Builder()
                                .setUri(clipUri)
                                .setMimeType(imgMime)
                                .setImageDurationMs(rawClipDurMs)
                                .build()
                            EditedMediaItem.Builder(imgMi)
                                .setEffects(Effects(emptyList(), clipVideoEffects))
                                .setRemoveAudio(true)
                                .build()
                        } else {
                            val clipEffects = Effects(
                                buildMainAudioProcessors(
                                    clipDurMs = rawClipDurMs,
                                    fadeInMs = cFadeIn,
                                    fadeOutMs = cFadeOut,
                                    clipSpeed = effSpeed,
                                    clipVolume = c.volume,
                                    clipEq = ov?.audioEq ?: audioEq,
                                    clipPitch = ov?.audioPitch ?: safePitch
                                ),
                                clipVideoEffects
                            )
                            val mi = MediaItem.Builder()
                                .setUri(clipUri)
                                .setClippingConfiguration(
                                    MediaItem.ClippingConfiguration.Builder()
                                        .setStartPositionMs(c.trimInMs.coerceAtLeast(0L))
                                        .setEndPositionMs(c.trimOutMs.coerceAtLeast(c.trimInMs + 200L))
                                        .build()
                                )
                                .build()
                            EditedMediaItem.Builder(mi)
                                .setEffects(clipEffects)
                                .setRemoveAudio(mainClipMuted || c.isMuted || c.volume <= 0.01f)
                                .build()
                        }
                    }
                } else {
                    val singleVideoEffects = buildVideoEffectsFor(
                        effSnap = snap,
                        effSpeedRaw = safeSpeed,
                        effRotDeg = rotationDeg,
                        effFlipX = flipX,
                        effFlipY = flipY,
                        effOpacity = clipOpacity,
                        effGradeId = proGradeId,
                        effMaskType = maskType,
                        effMaskFeather = maskFeather,
                        effMaskSize = maskSize,
                        effMaskInvert = maskInvert,
                        effChromaColor = chromaColorMode,
                        sharedOverlays = overlays,
                        effLutPath = (clipOverrides[clips.firstOrNull()?.id] ?: clipOverrides.values.firstOrNull())?.lutPath.orEmpty(),
                        effLutIntensity = (clipOverrides[clips.firstOrNull()?.id] ?: clipOverrides.values.firstOrNull())?.lutIntensity ?: 1f,
                        effProFxId = (clipOverrides[clips.firstOrNull()?.id] ?: clipOverrides.values.firstOrNull())?.proFxId.orEmpty()
                    )
                    val singleMime = NexoraMediaSourceRouter.resolveMimeType(context, videoUri, "")
                    val singleIsImage = NexoraMediaSourceRouter.isImageClipForExport(
                        explicitIsImage = false,
                        sourceUriString = videoUri.toString(),
                        resolvedMimeType = singleMime
                    )
                    if (singleIsImage) {
                        val imgMime = NexoraMediaSourceRouter.resolveImageMimeType("", videoUri.toString(), singleMime)
                        val imgMi = MediaItem.Builder()
                            .setUri(videoUri)
                            .setMimeType(imgMime)
                            .setImageDurationMs(totalDurationMs.coerceAtLeast(1000L))
                            .build()
                        listOf(
                            EditedMediaItem.Builder(imgMi)
                                .setEffects(Effects(emptyList(), singleVideoEffects))
                                .setRemoveAudio(true)
                                .build()
                        )
                    } else {
                        val singleEffects = Effects(buildMainAudioProcessors(totalDurationMs, audioFadeMs, audioFadeMs), singleVideoEffects)
                        listOf(
                            EditedMediaItem.Builder(MediaItem.fromUri(videoUri))
                                .setEffects(singleEffects)
                                .setRemoveAudio(mainClipMuted || snap.volume <= 0.01f)
                                .build()
                        )
                    }
                }

                val sequences = mutableListOf(EditedMediaItemSequence(editedItems))
                val activeVideoPips: List<V9VideoOverlaySpec> = if (extraVideoOverlays.isNotEmpty()) {
                    sortVideoOverlays(extraVideoOverlays)
                } else if (overlayVideoUri != null) {
                    listOf(
                        V9VideoOverlaySpec(
                            uri = overlayVideoUri,
                            startMs = overlayStartMs,
                            endMs = overlayEndMs,
                            xNorm = (pipOffsetX / 240f),
                            yNorm = (pipOffsetY / 240f),
                            scale = overlayScale,
                            opacity = overlayOpacity,
                            muted = overlayMuted || snap.volume <= 0.01f,
                            volume = 1f,
                            layerOrder = 0
                        )
                    )
                } else {
                    emptyList()
                }
                // TASK-0013 Phase A: Real dual-sequence A/B pixel-level cross-dissolve (Porter-Duff SRC_OVER)
                // Activated safely only when no video PIP occupies decoder #2 (<=2 concurrent video decoders).
                val abGapFile = File(context.cacheDir, "nexora_ab_gap_$jobId.png")
                val abTopLanePlacements = mutableListOf<ABLaneClipPlacement>()
                var abTopLaneInputId = -1
                if (clips.size >= 2 && editedItems.size == clips.size && activeVideoPips.isEmpty()) {
                    val abIdsAndDurs = clips.map { c ->
                        val rawDur = (c.trimOutMs - c.trimInMs).coerceAtLeast(200L)
                        val spd = c.speed.coerceIn(0.25f, 4f)
                        c.id to (rawDur / spd).toLong().coerceAtLeast(200L)
                    }
                    val abOutTrIds = clips.associate { c ->
                        c.id to clipOverrides[c.id]?.proOutTransitionId.orEmpty()
                    }
                    val abOutTrDurs = clips.associate { c ->
                        c.id to (clipOverrides[c.id]?.outTransitionDurationMs ?: 500L)
                    }
                    val abSched = NexoraABCrossDissolvePlanner.buildSchedule(abIdsAndDurs, abOutTrIds, abOutTrDurs)
                    if (abSched.overlaps.isNotEmpty()) {
                        val gapReady = runCatching {
                            val bmp = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.TRANSPARENT)
                            java.io.FileOutputStream(abGapFile).use { fos ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                            }
                            bmp.recycle()
                            abGapFile.exists()
                        }.getOrDefault(false)
                        if (gapReady) {
                            fun makeGapItem(durMs: Long): EditedMediaItem {
                                val gm = MediaItem.Builder()
                                    .setUri(Uri.fromFile(abGapFile))
                                    .setMimeType(MimeTypes.IMAGE_PNG)
                                    .setImageDurationMs(durMs.coerceAtLeast(50L))
                                    .build()
                                return EditedMediaItem.Builder(gm)
                                    .setRemoveAudio(true)
                                    .build()
                            }
                            val laneAItems = mutableListOf<EditedMediaItem>()
                            val laneBItems = mutableListOf<EditedMediaItem>()
                            var curA = 0L
                            var curB = 0L
                            abSched.placements.forEachIndexed { idx, p ->
                                if (p.lane == 0) {
                                    if (p.startMs > curA) laneAItems.add(makeGapItem(p.startMs - curA))
                                    laneAItems.add(editedItems[idx])
                                    curA = p.endMs
                                } else {
                                    if (p.startMs > curB) laneBItems.add(makeGapItem(p.startMs - curB))
                                    laneBItems.add(editedItems[idx])
                                    curB = p.endMs
                                    abTopLanePlacements.add(p)
                                }
                            }
                            if (laneAItems.isNotEmpty() && laneBItems.isNotEmpty()) {
                                // TASK-0014 P1 fix: pad shorter lane with trailing transparent gap so BOTH
                                // sequences match totalDurationMs exactly (prevents truncated final clip/audio!).
                                if (curA < abSched.totalDurationMs) laneAItems.add(makeGapItem(abSched.totalDurationMs - curA))
                                if (curB < abSched.totalDurationMs) laneBItems.add(makeGapItem(abSched.totalDurationMs - curB))
                                sequences[0] = EditedMediaItemSequence(laneAItems)
                                abTopLaneInputId = sequences.size
                                sequences.add(EditedMediaItemSequence(laneBItems, false))
                            }
                        }
                    }
                }
                val pipInputMap = mutableMapOf<Int, V9VideoOverlaySpec>()
                activeVideoPips.forEach { pipSpec ->
                    val safeStart = pipSpec.startMs.coerceAtLeast(0L)
                    val safeEnd = pipSpec.endMs.coerceAtLeast(safeStart + 200L)
                    val clipDur = (safeEnd - safeStart).coerceAtLeast(200L)
                    val trimStart = pipSpec.trimStartMs.coerceAtLeast(0L)
                    val trimEnd = if (pipSpec.trimEndMs > trimStart) pipSpec.trimEndMs else trimStart + clipDur
                    val pipItem = MediaItem.Builder()
                        .setUri(pipSpec.uri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(trimStart)
                                .setEndPositionMs(trimEnd)
                                .build()
                        )
                        .build()
                    val pipAudioProcessors = mutableListOf<AudioProcessor>()
                    if (!pipSpec.muted && pipSpec.volume < 0.99f) {
                        pipAudioProcessors.add(FadeVolumeAudioProcessor(clipDur, 0L, 0L, pipSpec.volume.coerceIn(0f, 1f)))
                    }
                    val pipVideoEffects = mutableListOf<Effect>()
                    if (abs(pipSpec.rotationDeg) > 0.1f) {
                        pipVideoEffects.add(
                            ScaleAndRotateTransformation.Builder()
                                .setRotationDegrees(-pipSpec.rotationDeg)
                                .build()
                        )
                    }
                    val pipEdited = EditedMediaItem.Builder(pipItem)
                        .setEffects(Effects(pipAudioProcessors, pipVideoEffects))
                        .setRemoveAudio(pipSpec.muted || pipSpec.volume <= 0.01f)
                        .build()
                    val inputId = sequences.size
                    sequences.add(EditedMediaItemSequence(listOf(pipEdited), false))
                    pipInputMap[inputId] = pipSpec
                }
                if (attachedAudioUri != null && !audioMuted) {
                    val bgAudioProcessors = mutableListOf<AudioProcessor>()
                    if (needsSonic) {
                        val sonicBg = SonicAudioProcessor()
                        sonicBg.setSpeed(safeSpeed)
                        sonicBg.setPitch(safePitch)
                        bgAudioProcessors.add(sonicBg)
                    }
                    if (audioEq.isActive()) {
                        bgAudioProcessors.add(EqNoiseGateAudioProcessor(audioEq))
                    }
                    if (audioFadeMs > 0L || snap.volume < 0.99f) {
                        val bgScaledMs = (totalDurationMs / safeSpeed).toLong().coerceAtLeast(200L)
                        bgAudioProcessors.add(FadeVolumeAudioProcessor(bgScaledMs, audioFadeMs, audioFadeMs, snap.volume.coerceIn(0f, 1f)))
                    }
                    val audioItem = EditedMediaItem.Builder(MediaItem.fromUri(attachedAudioUri))
                        .setRemoveVideo(true)
                        .setEffects(Effects(bgAudioProcessors, emptyList()))
                        .build()
                    sequences.add(EditedMediaItemSequence(listOf(audioItem)))
                }
                if (!audioMuted && (extraAudioSpecs.isNotEmpty() || extraAudioUris.isNotEmpty())) {
                    val specs = if (extraAudioSpecs.isNotEmpty()) {
                        extraAudioSpecs
                    } else {
                        extraAudioUris.map { V9ExtraAudioSpec(uri = it) }
                    }
                    specs.forEach { spec ->
                        val extraProcessors = mutableListOf<AudioProcessor>()
                        val safeExtraSpeed = spec.speed.coerceIn(0.25f, 4f)
                        if (kotlin.math.abs(safeExtraSpeed - 1f) > 0.01f) {
                            val sonicExtra = SonicAudioProcessor()
                            sonicExtra.setSpeed(safeExtraSpeed)
                            extraProcessors.add(sonicExtra)
                        }
                        if (audioEq.isActive()) {
                            extraProcessors.add(EqNoiseGateAudioProcessor(audioEq))
                        }
                        val safeVol = spec.volume.coerceIn(0f, 1f)
                        val safeFadeIn = spec.fadeInMs.coerceAtLeast(0L)
                        val safeFadeOut = spec.fadeOutMs.coerceAtLeast(0L)
                        if (safeFadeIn > 0L || safeFadeOut > 0L || safeVol < 0.99f) {
                            val rawDur = if (spec.trimEndMs > spec.trimStartMs) {
                                spec.trimEndMs - spec.trimStartMs
                            } else if (spec.durationMs > 0L) {
                                spec.durationMs
                            } else {
                                totalDurationMs
                            }
                            val scaledDur = (rawDur / safeExtraSpeed).toLong().coerceAtLeast(200L)
                            extraProcessors.add(FadeVolumeAudioProcessor(scaledDur, safeFadeIn, safeFadeOut, safeVol))
                        }
                        val mediaBuilder = MediaItem.Builder().setUri(spec.uri)
                        if (spec.trimEndMs > spec.trimStartMs) {
                            mediaBuilder.setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(spec.trimStartMs.coerceAtLeast(0L))
                                    .setEndPositionMs(spec.trimEndMs)
                                    .build()
                            )
                        }
                        val extraItem = EditedMediaItem.Builder(mediaBuilder.build())
                            .setRemoveVideo(true)
                            .setEffects(Effects(extraProcessors, emptyList()))
                            .build()
                        sequences.add(EditedMediaItemSequence(listOf(extraItem)))
                    }
                }
                if (sfxMixWav != null && sfxMixWav.exists()) {
                    val sfxItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(sfxMixWav)))
                        .setRemoveVideo(true)
                        .build()
                    sequences.add(EditedMediaItemSequence(listOf(sfxItem)))
                }
                val compBuilder = Composition.Builder(sequences)
                if (pipInputMap.isNotEmpty() || abTopLaneInputId >= 0) {
                    compBuilder.setVideoCompositorSettings(object : VideoCompositorSettings {
                        override fun getOutputSize(inputSizes: List<Size>): Size {
                            return inputSizes.firstOrNull() ?: Size(1080, 1920)
                        }

                        override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long): OverlaySettings {
                            val playMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
                            if (inputId == abTopLaneInputId) {
                                val activePlacement = abTopLanePlacements.firstOrNull { playMs in it.startMs..it.endMs }
                                val alpha = activePlacement?.videoAlphaAt(playMs) ?: 0f
                                return OverlaySettings.Builder()
                                    .setAlphaScale(alpha.coerceIn(0f, 1f))
                                    .build()
                            }
                            val spec = pipInputMap[inputId] ?: return OverlaySettings.Builder().build()
                            val visible = isOverlayVisibleAt(playMs, spec.startMs, spec.endMs)
                            val normX = (spec.xNorm * 1.8f).coerceIn(-0.88f, 0.88f)
                            val normY = (-spec.yNorm * 1.8f).coerceIn(-0.88f, 0.88f)
                            val safeScale = spec.scale.coerceIn(0.1f, 2.0f)
                            val safeAlpha = spec.opacity.coerceIn(0f, 1f)
                            return OverlaySettings.Builder()
                                .setScale(safeScale, safeScale)
                                .setBackgroundFrameAnchor(normX, normY)
                                .setAlphaScale(if (visible) safeAlpha else 0f)
                                .build()
                        }
                    })
                }
                val composition = compBuilder.build()

                val safeBitrateBps = (targetBitrateMbps.coerceIn(2, 40)) * 1_000_000
                val encoderFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder()
                            .setBitrate(safeBitrateBps)
                            .build()
                    )
                    .build()
                NexoraTransitionShaderDiagnostics.resetForExport()
                activeTempFiles = listOfNotNull(outMp4, abGapFile, sfxMixWav)
                val transformer = Transformer.Builder(context)
                    .setEncoderFactory(encoderFactory)
                    .setVideoMimeType(if (useHevc) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            if (activeJobId != jobId) {
                                runCatching { outMp4.delete() }
                                runCatching { abGapFile.delete() }
                                runCatching { sfxMixWav?.delete() }
                                return
                            }
                            progressRunnable?.let { mainHandler.removeCallbacks(it) }
                            progressRunnable = null
                            activeTransformer = null
                            onProgress(99)
                            exportIoExecutor.execute {
                                val valid = validateMp4(outMp4)
                                if (valid) {
                                    val mb = String.format(java.util.Locale.US, "%.1f", outMp4.length() / (1024f * 1024f))
                                    val savedRes = runCatching { publishToDownloads(context, outMp4, displayName) }
                                    cleanupActiveTempFiles()
                                    val fallbackNote = if (NexoraTransitionShaderDiagnostics.fallbackCount > 0) {
                                        " (shader fallback x${NexoraTransitionShaderDiagnostics.fallbackCount})"
                                    } else ""
                                    mainHandler.post {
                                        onProgress(100)
                                        savedRes.onSuccess { rel ->
                                            onResult("Exported ${targetHeight}p (${mb} MB)$fallbackNote: $rel")
                                        }.onFailure { err ->
                                            onResult("Export save error: ${err.message}")
                                        }
                                    }
                                } else {
                                    cleanupActiveTempFiles()
                                    mainHandler.post {
                                        onProgress(0)
                                        onResult("Export failed: invalid output MP4")
                                    }
                                }
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            if (activeJobId != jobId) {
                                runCatching { outMp4.delete() }
                                runCatching { abGapFile.delete() }
                                runCatching { sfxMixWav?.delete() }
                                return
                            }
                            progressRunnable?.let { mainHandler.removeCallbacks(it) }
                            progressRunnable = null
                            activeTransformer = null
                            cleanupActiveTempFiles()
                            onProgress(0)
                            onResult("Export error: ${exportException.errorCodeName} - ${exportException.message}")
                        }
                    })
                    .build()

                activeTransformer = transformer
                onProgress(2)
                transformer.start(composition, outMp4.absolutePath)

                val holder = ProgressHolder()
                val poller = object : Runnable {
                    override fun run() {
                        if (activeJobId != jobId) return
                        val tr = activeTransformer ?: return
                        val state = tr.getProgress(holder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            onProgress(holder.progress.coerceIn(1, 99))
                        }
                        mainHandler.postDelayed(this, 200L)
                    }
                }
                progressRunnable = poller
                mainHandler.postDelayed(poller, 200L)
                } catch (e: Throwable) {
                    activeTransformer = null
                    onProgress(0)
                    onResult("Export init error: ${e.message}")
                }
            }
        }
    }

    fun validateMp4(file: File): Boolean {
        if (!file.exists() || file.length() < 1024L) return false
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.absolutePath)
            var hasVideo = false
            var durationUs = 0L
            var width = 0
            var height = 0
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(android.media.MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    hasVideo = true
                    if (fmt.containsKey(android.media.MediaFormat.KEY_DURATION)) {
                        durationUs = fmt.getLong(android.media.MediaFormat.KEY_DURATION)
                    }
                    if (fmt.containsKey(android.media.MediaFormat.KEY_WIDTH)) {
                        width = fmt.getInteger(android.media.MediaFormat.KEY_WIDTH)
                    }
                    if (fmt.containsKey(android.media.MediaFormat.KEY_HEIGHT)) {
                        height = fmt.getInteger(android.media.MediaFormat.KEY_HEIGHT)
                    }
                    break
                }
            }
            hasVideo && durationUs > 0L && width > 0 && height > 0
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { extractor.release() }
        }
    }

    private class FadeVolumeAudioProcessor(
        private val totalDurationMs: Long,
        private val fadeInMs: Long,
        private val fadeOutMs: Long,
        private val baseVolume: Float
    ) : BaseAudioProcessor() {
        private var processedFrames: Long = 0L

        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
                return AudioProcessor.AudioFormat.NOT_SET
            }
            return inputAudioFormat
        }

        override fun queueInput(inputBuffer: ByteBuffer) {
            val remaining = inputBuffer.remaining()
            if (remaining == 0) return
            val outBuffer = replaceOutputBuffer(remaining).order(ByteOrder.LITTLE_ENDIAN)
            val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
            val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
            val totalFrames = (totalDurationMs * sampleRate) / 1000L
            val fadeInFrames = ((fadeInMs.coerceAtLeast(0L) * sampleRate) / 1000L)
                .coerceAtMost(if (totalFrames > 0L) totalFrames / 2L else 0L)
            val fadeOutFrames = ((fadeOutMs.coerceAtLeast(0L) * sampleRate) / 1000L)
                .coerceAtMost(if (totalFrames > 0L) totalFrames / 2L else 0L)

            val frameCount = remaining / (2 * channels)
            val inLe = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
            for (f in 0 until frameCount) {
                val frameIdx = processedFrames + f
                var env = 1f
                if (fadeInFrames > 0L && frameIdx < fadeInFrames) {
                    env = minOf(env, (frameIdx.toFloat() / fadeInFrames.toFloat()).coerceIn(0f, 1f))
                }
                if (fadeOutFrames > 0L && totalFrames > 0L && frameIdx > totalFrames - fadeOutFrames) {
                    env = minOf(env, ((totalFrames - frameIdx).toFloat() / fadeOutFrames.toFloat()).coerceIn(0f, 1f))
                }
                val gain = (baseVolume * env).coerceIn(0f, 1f)
                for (ch in 0 until channels) {
                    val sample = inLe.short
                    val scaled = (sample * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    outBuffer.putShort(scaled)
                }
            }
            processedFrames += frameCount
            inputBuffer.position(inputBuffer.limit())
            outBuffer.flip()
        }

        override fun onFlush() {
            processedFrames = 0L
        }
    }
}
