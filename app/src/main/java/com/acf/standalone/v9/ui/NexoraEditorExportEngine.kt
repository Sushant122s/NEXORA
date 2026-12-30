package com.acf.standalone.v9.ui

import android.content.Context
import android.net.Uri
import com.acf.standalone.v9.engine.NexoraAnimCategory
import com.acf.standalone.v9.engine.NexoraAnimInstance
import com.acf.standalone.v9.engine.NexoraAnimationEngine
import com.acf.standalone.v9.engine.NexoraAudioEqState
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import com.acf.standalone.v9.engine.ExportStickerSpec
import com.acf.standalone.v9.engine.NexoraExportPreflight
import com.acf.standalone.v9.engine.NexoraReverseClipProcessor
import com.acf.standalone.v9.engine.NexoraTextLayer
import com.acf.standalone.v9.engine.NexoraV9ExportEngine
import com.acf.standalone.v9.engine.ProTextStyle
import com.acf.standalone.v9.engine.V9ClipExportOverrides
import com.acf.standalone.v9.engine.V9TimedImageOverlay
import com.acf.standalone.v9.engine.V9TimelineClip
import com.acf.standalone.v9.engine.V9VideoOverlaySpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.coroutineContext
import java.io.File
import kotlin.coroutines.resume

data class ExportResult(
    val success: Boolean,
    val outputUri: Uri? = null,
    val displayPath: String = "",
    val message: String = ""
)

object NexoraEditorExportEngine {

    suspend fun exportProject(
        context: Context,
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip>,
        textItems: List<EditorTextItem> = emptyList(),
        effectItems: List<EditorEffectItem> = emptyList(),
        overlayItems: List<EditorOverlayItem> = emptyList(),
        mainTrackMuted: Boolean,
        audioTrackMuted: Boolean,
        aspect: PreviewAspect = PreviewAspect.ORIGINAL,
        canvasBg: CanvasBackgroundState = CanvasBackgroundState(),
        exportRes: String = "1080P",
        exportFps: Int = 30,
        bitrateMbps: Int = 19,
        opticalFlow: Boolean = false,
        useHevc: Boolean = false,
        clipExtras: Map<String, ClipProExtras> = emptyMap(),
        stickers: List<NexoraStickerItem> = emptyList(),
        drawStrokes: List<NexoraDrawStroke> = emptyList(),
        clipCombos: Map<String, Pair<ComboAnimPreset, Long>> = emptyMap(),
        onProgress: (percent: Int, status: String) -> Unit
    ): ExportResult {
        val validClips = clips.filter { !it.disabled || it.isGap }
        if (validClips.none { !it.isGap }) {
            return ExportResult(false, message = "Export ke liye kam se kam 1 active video clip chahiye.")
        }

        fun mapAudioEq(ex: ClipProExtras): NexoraAudioEqState = when {
            ex.reduceNoise -> NexoraAudioEqState(bassDb = -2f, midDb = 1.5f, trebleDb = -2.5f, noiseGate = 0.35f, presetId = "denoise")
            ex.enhanceVoice -> NexoraAudioEqState(bassDb = -1.5f, midDb = 4.5f, trebleDb = 2f, noiseGate = 0.2f, presetId = "voice")
            ex.eqPreset == AudioEqPreset.BASS -> NexoraAudioEqState(bassDb = 6f, midDb = 0f, trebleDb = 1f, presetId = "bass")
            ex.eqPreset == AudioEqPreset.VOCAL -> NexoraAudioEqState(bassDb = -3f, midDb = 5f, trebleDb = 3f, presetId = "vocal")
            ex.eqPreset == AudioEqPreset.CINEMA -> NexoraAudioEqState(bassDb = 5f, midDb = 1f, trebleDb = 4f, presetId = "cinema")
            ex.eqPreset == AudioEqPreset.LOFI -> NexoraAudioEqState(bassDb = 3f, midDb = -1f, trebleDb = -5f, presetId = "lofi")
            ex.eqPreset == AudioEqPreset.PODCAST -> NexoraAudioEqState(bassDb = 2f, midDb = 4f, trebleDb = 2f, noiseGate = 0.2f, presetId = "podcast")
            else -> NexoraAudioEqState()
        }
        fun mapMaskType(ex: ClipProExtras): Int = when (ex.mask.shape) {
            NexoraMaskShape.NONE -> 0
            NexoraMaskShape.LINEAR -> 1
            NexoraMaskShape.MIRROR -> 2
            NexoraMaskShape.CIRCLE -> 3
            NexoraMaskShape.RECT -> 4
            NexoraMaskShape.SPLIT -> 5
        }
        fun mapChromaColor(ex: ClipProExtras): Int = when (ex.chromaColor) {
            "Blue" -> 1
            "Black" -> 2
            else -> 0
        }
        fun mapProGradeId(filter: FilterPreset): Int = when (filter) {
            FilterPreset.CINEMA -> 1
            FilterPreset.WARM -> 2
            FilterPreset.COOL -> 3
            FilterPreset.NOIR -> 4
            FilterPreset.VIVID -> 5
            FilterPreset.FADE -> 6
            FilterPreset.GOLDEN -> 7
            FilterPreset.MOODY -> 8
            FilterPreset.CYBER -> 9
            FilterPreset.NONE -> 0
        }

        val primary = validClips.first()
        val primaryExtras = clipExtras[primary.id] ?: ClipProExtras()
        val mappedAudioEq = mapAudioEq(primaryExtras)
        val mappedMaskType = mapMaskType(primaryExtras)
        val mappedChromaColor = mapChromaColor(primaryExtras)
        val adj = primary.adjust
        val proGradeId = mapProGradeId(primary.filter)

        val vhsFx = effectItems.firstOrNull { it.preset == EffectPreset.VHS_RETRO }
        val glitchFx = effectItems.firstOrNull { it.preset == EffectPreset.GLITCH }
        val hasShake = effectItems.firstOrNull { it.preset == EffectPreset.SHAKE }
        val hasCinemaBars = effectItems.any { it.preset == EffectPreset.CINEMA_BARS }
        val hasFlash = effectItems.any { it.preset == EffectPreset.FLASH_PULSE }
        val glowFx = effectItems.firstOrNull { it.preset == EffectPreset.NEON_GLOW }
        val hasVignetteFx = effectItems.firstOrNull { it.preset == EffectPreset.VIGNETTE }

        fun mapTextAnim(anim: TextAnimType): String = when (anim) {
            TextAnimType.FADE -> "fade"
            TextAnimType.POP -> "pop"
            TextAnimType.SLIDE_UP -> "slide_up"
            TextAnimType.TYPEWRITER -> "typewriter"
            TextAnimType.BOUNCE -> "bounce"
            TextAnimType.NONE -> "none"
        }

        fun toProTextStyle(t: EditorTextItem): ProTextStyle = ProTextStyle(
            fontSizeSp = t.fontSizeSp.coerceIn(12f, 52f),
            textColorArgb = t.colorArgb.toInt(),
            bgColorArgb = t.bgColorArgb.toInt(),
            bgAlpha = ((t.bgColorArgb ushr 24) and 0xFF) / 255f,
            bold = t.bold,
            italic = t.italic,
            animationId = mapTextAnim(t.animation),
            opacity = t.opacity.coerceIn(0f, 1f),
            rotationDeg = t.rotationDeg.coerceIn(-360f, 360f)
        )

        val mappedTextLayers = textItems.map { t ->
            NexoraTextLayer(
                id = t.id,
                text = t.text,
                startMs = t.startTimelineMs,
                endMs = t.endTimelineMs,
                offsetX = t.xNorm * 240f,
                offsetY = t.yNorm * 240f,
                style = toProTextStyle(t)
            )
        }
        val primaryText = textItems.firstOrNull()
        val primaryTextStyle = primaryText?.let { toProTextStyle(it) } ?: ProTextStyle()

        val snap = V9RenderSnapshot(
            brightness = (adj.brightness + if (adj.autoEnhance) 0.08f else 0f).coerceIn(-1f, 1f),
            contrast = (1f + adj.contrast + if (adj.autoEnhance) 0.22f else 0f).coerceIn(0.2f, 2.5f),
            saturation = (1f + adj.saturation + if (adj.autoEnhance) 0.15f else 0f).coerceIn(0f, 2.5f),
            warmth = adj.warmth.coerceIn(-1f, 1f),
            rgbSplit = (glitchFx?.intensity ?: 0f).coerceIn(0f, 1f),
            vhsAmount = (vhsFx?.intensity ?: 0f).coerceIn(0f, 1f),
            vignette = maxOf(adj.vignette, hasVignetteFx?.intensity ?: 0f).coerceIn(0f, 1f),
            chromaKey = if (primaryExtras.chromaEnabled) primaryExtras.chromaStrength.coerceIn(0f, 1f) else 0f,
            sharpness = (adj.clarity + if (adj.autoEnhance) 0.2f else 0f).coerceIn(0f, 1f),
            speed = primary.speed.coerceIn(0.25f, 4f),
            volume = if (mainTrackMuted || primary.muted) 0f else primary.volume.coerceIn(0f, 1f),
            customText = primaryText?.text.orEmpty(),
            captionCount = textItems.size
        )

        // Storage & parameter preflight check before starting heavy encoding
        val estimatedTotalMs = validClips.sumOf { if (it.isFreezeFrame) it.freezeDurationMs.coerceAtLeast(300L) else it.timelineDurationMs }
        val preflight = NexoraExportPreflight.checkDeviceStorage(context, estimatedTotalMs, bitrateMbps, exportFps)
        if (preflight.isFailure) {
            return ExportResult(false, message = preflight.exceptionOrNull()?.message ?: "Export preflight check failed.")
        }

        val freezeDir = java.io.File(context.cacheDir, "nexora_freeze").apply { mkdirs() }
        val blackGapPng by lazy {
            java.io.File(freezeDir, "nexora_black_gap.png").also { f ->
                if (!f.exists() || f.length() == 0L) {
                    val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.BLACK)
                    java.io.FileOutputStream(f).use { fos ->
                        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                    }
                    bmp.recycle()
                }
            }
        }
        var cursorMs = 0L
        val v9Clips = mutableListOf<V9TimelineClip>()
        for (c in validClips) {
            val dur = if (c.isFreezeFrame) c.freezeDurationMs.coerceAtLeast(300L) else c.timelineDurationMs
            val freezeFileUri = if (c.isGap) {
                Uri.fromFile(blackGapPng).toString()
            } else if (c.isFreezeFrame && !c.isImage) {
                runCatching {
                    val outPng = java.io.File(freezeDir, "freeze_${c.id}.png")
                    val mmr = android.media.MediaMetadataRetriever()
                    val frame = try {
                        mmr.setDataSource(context, c.uri)
                        mmr.getFrameAtTime(
                            c.freezeAtMs.coerceAtLeast(0L) * 1000L,
                            android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                        )
                    } finally {
                        runCatching { mmr.release() }
                    }
                    if (frame != null) {
                        java.io.FileOutputStream(outPng).use { fos ->
                            frame.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, fos)
                        }
                        frame.recycle()
                        Uri.fromFile(outPng).toString()
                    } else null
                }.getOrNull()
            } else null

            val wantsReverse = !c.isFreezeFrame && !c.isImage && (clipExtras[c.id]?.reversed == true)
            var reversedFileUri: String? = null
            if (wantsReverse) {
                val activeJob = coroutineContext[Job]
                onProgress(3, "Reversing clip '${c.label}' (FFmpeg frame pass)...")
                val revRes = NexoraReverseClipProcessor.reverseClipToCache(
                    context = context,
                    clipId = c.id,
                    sourceUri = c.uri,
                    trimStartMs = c.trimStartMs,
                    trimEndMs = c.trimEndMs,
                    isCancelled = { activeJob?.isActive == false }
                )
                if (revRes.isFailure) {
                    val errMsg = revRes.exceptionOrNull()?.message ?: "Reverse rendering failed."
                    return ExportResult(false, message = "Reverse failed for '${c.label}': $errMsg")
                }
                reversedFileUri = Uri.fromFile(revRes.getOrThrow()).toString()
            }

            val rawSpan = (c.trimEndMs - c.trimStartMs).coerceAtLeast(200L)
            val isStillImage = c.isGap || freezeFileUri != null || c.isImage
            val resolvedMime = if (c.isGap) {
                "image/png"
            } else if (c.isImage) {
                NexoraMediaSourceRouter.resolveImageMimeType(c.label, c.uri.toString(), c.mimeType.ifBlank { null })
            } else c.mimeType
            val mapped = V9TimelineClip(
                id = c.id,
                label = c.label,
                startMs = cursorMs,
                endMs = cursorMs + dur,
                trimInMs = when {
                    isStillImage -> 0L
                    reversedFileUri != null -> 0L
                    else -> c.trimStartMs
                },
                trimOutMs = when {
                    isStillImage -> dur
                    reversedFileUri != null -> rawSpan
                    else -> c.trimEndMs
                },
                sourceUri = freezeFileUri ?: reversedFileUri ?: c.uri.toString(),
                isReversed = reversedFileUri != null,
                isMuted = c.isFreezeFrame || c.isImage || mainTrackMuted || c.muted,
                speed = if (isStillImage) 1f else c.speed.coerceIn(0.25f, 4f),
                volume = if (isStillImage) 0f else c.volume.coerceIn(0f, 1f),
                isFreezeFrame = c.isFreezeFrame,
                isImage = isStillImage,
                mimeType = resolvedMime
            )
            v9Clips.add(mapped)
            cursorMs += dur
        }

        val unmutedAudios = if (audioTrackMuted) emptyList() else audioClips.filter { !it.muted }
        val customAudio = unmutedAudios.firstOrNull()
        val extraAudioUris = unmutedAudios.drop(1).map { it.uri }
        val extraAudioSpecs = unmutedAudios.drop(1).map { clip ->
            com.acf.standalone.v9.engine.V9ExtraAudioSpec(
                uri = clip.uri,
                trimStartMs = clip.trimStartMs.coerceAtLeast(0L),
                trimEndMs = clip.trimEndMs.coerceAtLeast(0L),
                durationMs = clip.sourceDurationMs.coerceAtLeast(0L),
                speed = clip.speed.coerceIn(0.25f, 4f),
                volume = clip.volume.coerceIn(0f, 1f),
                fadeInMs = clip.fadeInMs.coerceAtLeast(0L),
                fadeOutMs = clip.fadeOutMs.coerceAtLeast(0L)
            )
        }
        val visibleOverlays = overlayItems.filter { it.visible }
        val videoOverlays = visibleOverlays.filter { !it.isImage }.sortedBy { it.rowIndex }
        val videoOverlay = videoOverlays.firstOrNull()
        val videoOverlaySpecs = videoOverlays.map { ov ->
            V9VideoOverlaySpec(
                uri = ov.uri,
                startMs = ov.startTimelineMs.coerceAtLeast(0L),
                endMs = ov.endTimelineMs.coerceAtLeast(ov.startTimelineMs + 200L),
                trimStartMs = ov.trimStartMs.coerceAtLeast(0L),
                trimEndMs = ov.trimEndMs.coerceAtLeast(0L),
                xNorm = ov.xNorm,
                yNorm = ov.yNorm,
                scale = ov.scale,
                rotationDeg = ov.rotationDeg,
                opacity = ov.opacity,
                muted = audioTrackMuted || ov.muted,
                volume = ov.volume.coerceIn(0f, 1f),
                layerOrder = ov.rowIndex
            )
        }
        val timedImageOverlays = visibleOverlays.filter { it.isImage }.sortedBy { it.rowIndex }.mapNotNull { ov ->
            val bmp = runCatching { loadOverlayBitmap(context, ov.uri, isImage = true) }.getOrNull()
            if (bmp != null && !bmp.isRecycled) {
                V9TimedImageOverlay(
                    bitmap = bmp,
                    startMs = ov.startTimelineMs.coerceAtLeast(0L),
                    endMs = ov.endTimelineMs.coerceAtLeast(ov.startTimelineMs + 200L),
                    xNorm = ov.xNorm,
                    yNorm = ov.yNorm,
                    scale = ov.scale,
                    rotationDeg = ov.rotationDeg,
                    opacity = ov.opacity,
                    blendMode = ov.blendMode.label
                )
            } else null
        }
        val imagePipBitmap = timedImageOverlays.firstOrNull()?.bitmap
        val primaryPip = videoOverlay ?: visibleOverlays.firstOrNull { it.isImage }

        val targetHeight = when (exportRes.uppercase()) {
            "480P" -> 480
            "720P" -> 720
            "2K", "1440P" -> 1440
            "4K", "2160P" -> 2160
            else -> 1080
        }

        val canvasBgName = when (canvasBg.mode) {
            CanvasBgMode.BLUR -> "Blur"
            CanvasBgMode.COLOR -> "Color"
            CanvasBgMode.GRADIENT -> "Gradient"
            CanvasBgMode.BLACK -> "Black"
        }

        onProgress(5, "Rendering GL effects & exporting...")

        val clipOverrides = validClips.mapIndexed { idx, c ->
            val ex = clipExtras[c.id] ?: ClipProExtras()
            val prevClip = validClips.getOrNull(idx - 1)
            val prevEx = prevClip?.let { clipExtras[it.id] }
            val cAdj = c.adjust
            val proFx = com.acf.standalone.v9.engine.NexoraProCatalogEngineBridge.resolveFxShaderParams(
                fxId = ex.proFxId,
                baseBrightness = (cAdj.brightness + if (cAdj.autoEnhance) 0.08f else 0f).coerceIn(-1f, 1f),
                baseContrast = (1f + cAdj.contrast + if (cAdj.autoEnhance) 0.22f else 0f).coerceIn(0.2f, 2.5f),
                baseSaturation = (1f + cAdj.saturation + if (cAdj.autoEnhance) 0.15f else 0f).coerceIn(0f, 2.5f),
                baseWarmth = cAdj.warmth.coerceIn(-1f, 1f),
                baseVignette = maxOf(cAdj.vignette, hasVignetteFx?.intensity ?: 0f).coerceIn(0f, 1f),
                baseSharpness = (cAdj.clarity + if (cAdj.autoEnhance) 0.2f else 0f).coerceIn(0f, 1f)
            )
            val clipSnap = V9RenderSnapshot(
                brightness = proFx?.brightness ?: (cAdj.brightness + if (cAdj.autoEnhance) 0.08f else 0f).coerceIn(-1f, 1f),
                contrast = proFx?.contrast ?: (1f + cAdj.contrast + if (cAdj.autoEnhance) 0.22f else 0f).coerceIn(0.2f, 2.5f),
                saturation = proFx?.saturation ?: (1f + cAdj.saturation + if (cAdj.autoEnhance) 0.15f else 0f).coerceIn(0f, 2.5f),
                warmth = proFx?.warmth ?: cAdj.warmth.coerceIn(-1f, 1f),
                rgbSplit = maxOf((glitchFx?.intensity ?: 0f).coerceIn(0f, 1f), proFx?.rgbSplit ?: 0f),
                vhsAmount = maxOf((vhsFx?.intensity ?: 0f).coerceIn(0f, 1f), proFx?.vhsAmount ?: 0f),
                vignette = proFx?.vignette ?: maxOf(cAdj.vignette, hasVignetteFx?.intensity ?: 0f).coerceIn(0f, 1f),
                chromaKey = if (ex.chromaEnabled) ex.chromaStrength.coerceIn(0f, 1f) else 0f,
                sharpness = proFx?.sharpness ?: (cAdj.clarity + if (cAdj.autoEnhance) 0.2f else 0f).coerceIn(0f, 1f),
                speed = c.speed.coerceIn(0.25f, 4f),
                volume = if (mainTrackMuted || c.muted) 0f else c.volume.coerceIn(0f, 1f),
                customText = primaryText?.text.orEmpty(),
                captionCount = textItems.size,
                exposure = proFx?.exposure ?: 0f,
                tint = proFx?.tint ?: 0f
            )
            c.id to V9ClipExportOverrides(
                snap = clipSnap,
                rotationDeg = c.rotationDeg,
                flipX = c.flipH,
                clipOpacity = c.opacity.coerceIn(0.05f, 1f),
                proGradeId = if ((proFx?.proGradeId ?: 0) > 0) proFx!!.proGradeId else mapProGradeId(c.filter),
                maskType = mapMaskType(ex),
                maskFeather = ex.mask.feather,
                maskSize = ex.mask.size,
                maskInvert = ex.mask.invert,
                chromaColorMode = mapChromaColor(ex),
                audioEq = mapAudioEq(ex),
                audioPitch = ex.audioPitch.coerceIn(0.5f, 2f),
                clipAnimationsJson = buildExportAnimJson(ex, clipCombos[c.id]),
                outTransitionType = c.outTransition.type.name,
                outTransitionDurationMs = if (ex.proOutTransitionId.isNotBlank()) ex.proTransitionDurationMs.coerceIn(100L, 3000L) else c.outTransition.durationMs.coerceAtLeast(0L),
                lutPath = cAdj.lutPath,
                lutIntensity = cAdj.lutIntensity.coerceIn(0f, 1f),
                proFxId = ex.proFxId,
                proInAnimId = ex.proInAnimId,
                proOutAnimId = ex.proOutAnimId,
                proComboAnimId = ex.proComboAnimId,
                proAnimDurationMs = ex.anim.durationMs.coerceIn(200L, 3000L),
                proOutTransitionId = ex.proOutTransitionId,
                proInTransitionId = prevEx?.proOutTransitionId.orEmpty(),
                proInTransitionDurationMs = if (prevEx?.proOutTransitionId.orEmpty().isNotBlank()) prevEx!!.proTransitionDurationMs.coerceIn(100L, 3000L) else 0L
            )
        }.toMap()

        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation {
                runCatching { NexoraV9ExportEngine.cancelExport() }
            }

            NexoraV9ExportEngine.exportAsync(
                context = context,
                videoUri = primary.uri,
                snap = snap,
                rotationDeg = primary.rotationDeg,
                flipX = primary.flipH,
                targetFps = exportFps,
                useHevc = useHevc,
                targetBitrateMbps = (if (opticalFlow) (bitrateMbps * 1.1f).toInt() else bitrateMbps).coerceIn(4, 40),
                audioEq = mappedAudioEq,
                clipAnimationsJson = buildExportAnimJson(primaryExtras, clipCombos[primary.id]),
                targetHeight = targetHeight,
                attachedAudioUri = customAudio?.uri,
                extraAudioUris = extraAudioUris,
                extraAudioSpecs = extraAudioSpecs,
                clipOverrides = clipOverrides,
                extraImageOverlays = timedImageOverlays,
                extraVideoOverlays = videoOverlaySpecs,
                clips = v9Clips,
                pipBitmap = imagePipBitmap,
                overlayVideoUri = videoOverlay?.uri,
                overlayStartMs = primaryPip?.startTimelineMs ?: 0L,
                overlayEndMs = primaryPip?.endTimelineMs ?: 0L,
                pipOffsetX = (primaryPip?.xNorm ?: 0f) * 240f,
                pipOffsetY = (primaryPip?.yNorm ?: 0f) * 240f,
                overlayScale = primaryPip?.scale ?: 0.42f,
                overlayOpacity = primaryPip?.opacity ?: 1f,
                mainClipMuted = mainTrackMuted,
                audioMuted = audioTrackMuted,
                audioPitch = primaryExtras.audioPitch.coerceIn(0.5f, 2f),
                maskType = mappedMaskType,
                maskFeather = primaryExtras.mask.feather,
                maskSize = primaryExtras.mask.size,
                maskInvert = primaryExtras.mask.invert,
                chromaColorMode = mappedChromaColor,
                targetAspectRatio = when (primaryExtras.cropRatio) {
                    "9:16" -> 9f / 16f
                    "16:9" -> 16f / 9f
                    "1:1" -> 1f
                    "4:5" -> 4f / 5f
                    "3:4" -> 3f / 4f
                    else -> aspect.ratio ?: 0f
                },
                dreamyGlow = (glowFx?.intensity ?: 0f).coerceIn(0f, 1f),
                cinemaBars = hasCinemaBars,
                beatFlash = hasFlash,
                proGradeId = proGradeId,
                shakeIntensity = hasShake?.intensity ?: 0f,
                shakeStartMs = hasShake?.startTimelineMs ?: 0L,
                shakeEndMs = hasShake?.endTimelineMs ?: 0L,
                clipOpacity = primary.opacity.coerceIn(0.05f, 1f),
                audioFadeMs = customAudio?.fadeOutMs ?: 0L,
                proTextStyle = primaryTextStyle,
                extraTextLayers = mappedTextLayers,
                canvasBgName = canvasBgName,
                overlaySpliceName = primaryPip?.blendMode?.label ?: "Normal",
                extraStickers = stickers.map {
                    ExportStickerSpec(
                        glyph = it.glyph,
                        startMs = it.startTimelineMs,
                        endMs = it.startTimelineMs + it.durationMs,
                        xNorm = it.xNorm,
                        yNorm = it.yNorm,
                        scale = it.scale
                    )
                },
                drawOverlayBitmap = renderDrawStrokesBitmap(drawStrokes),
                onProgress = { pct ->
                    onProgress(pct.coerceIn(0, 99), "Rendering $exportRes @ ${exportFps}fps...")
                },
                onResult = { msg ->
                    val ok = !msg.startsWith("ERROR", ignoreCase = true) &&
                        !msg.contains("fail", ignoreCase = true) &&
                        !msg.contains("cancel", ignoreCase = true)
                    val rawPath = msg.substringAfter("Saved: ", "")
                        .ifEmpty { msg.substringAfter("path=", "") }
                        .ifEmpty {
                            val idx = msg.indexOf("Download/")
                            if (idx >= 0) msg.substring(idx) else ""
                        }
                        .substringBefore("\n")
                        .trim()
                    val resolvedFile = if (ok && rawPath.isNotEmpty()) {
                        when {
                            rawPath.startsWith("Download/") -> File(
                                android.os.Environment.getExternalStoragePublicDirectory(
                                    android.os.Environment.DIRECTORY_DOWNLOADS
                                ),
                                rawPath.removePrefix("Download/")
                            )
                            else -> File(rawPath)
                        }
                    } else null
                    val pathCandidate = resolvedFile?.absolutePath ?: rawPath
                    val uri = if (resolvedFile != null && resolvedFile.exists()) {
                        Uri.fromFile(resolvedFile)
                    } else null
                    if (cont.isActive) {
                        cont.resume(
                            ExportResult(
                                success = ok,
                                outputUri = uri,
                                displayPath = pathCandidate.ifEmpty { "Movies/NEXORA" },
                                message = msg
                            )
                        )
                    }
                }
            )
        }
    }

    private fun renderDrawStrokesBitmap(
        strokes: List<NexoraDrawStroke>,
        width: Int = 720,
        height: Int = 1280
    ): Bitmap? {
        if (strokes.isEmpty()) return null
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val maxX = strokes.flatMap { it.points }.maxOfOrNull { it.x }?.coerceAtLeast(width.toFloat()) ?: width.toFloat()
        val maxY = strokes.flatMap { it.points }.maxOfOrNull { it.y }?.coerceAtLeast(height.toFloat()) ?: height.toFloat()
        val sx = width.toFloat() / maxX
        val sy = height.toFloat() / maxY
        strokes.forEach { st ->
            if (st.points.size < 2) return@forEach
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = st.colorArgb.toInt()
                style = Paint.Style.STROKE
                strokeWidth = (st.strokeWidth * ((sx + sy) * 0.5f)).coerceAtLeast(3f)
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val path = Path().apply {
                moveTo(st.points.first().x * sx, st.points.first().y * sy)
                for (i in 1 until st.points.size) {
                    lineTo(st.points[i].x * sx, st.points[i].y * sy)
                }
            }
            canvas.drawPath(path, paint)
        }
        return bmp
    }

    private fun buildExportAnimJson(
        extras: ClipProExtras,
        combo: Pair<ComboAnimPreset, Long>?
    ): String {
        val list = mutableListOf<NexoraAnimInstance>()
        fun mapIn(m: ClipAnimMode): String? = when (m) {
            ClipAnimMode.FADE -> "in_fade"
            ClipAnimMode.ZOOM_IN -> "in_zoom"
            ClipAnimMode.ZOOM_OUT -> "in_zoom_2"
            ClipAnimMode.SLIDE_LEFT -> "in_slide_left"
            ClipAnimMode.SLIDE_RIGHT -> "in_slide_right"
            ClipAnimMode.BOUNCE -> "in_bounce"
            ClipAnimMode.SPIN -> "in_rotate"
            ClipAnimMode.NONE -> null
        }
        fun mapOut(m: ClipAnimMode): String? = when (m) {
            ClipAnimMode.FADE -> "out_fade"
            ClipAnimMode.ZOOM_IN -> "out_zoom_2"
            ClipAnimMode.ZOOM_OUT -> "out_zoom"
            ClipAnimMode.SLIDE_LEFT -> "out_slide_left"
            ClipAnimMode.SLIDE_RIGHT -> "out_slide_right"
            ClipAnimMode.BOUNCE -> "out_bounce"
            ClipAnimMode.SPIN -> "out_rotate"
            ClipAnimMode.NONE -> null
        }
        mapIn(extras.anim.inAnim)?.let {
            list.add(NexoraAnimInstance(presetId = it, category = NexoraAnimCategory.IN, durationMs = extras.anim.durationMs))
        }
        mapOut(extras.anim.outAnim)?.let {
            list.add(NexoraAnimInstance(presetId = it, category = NexoraAnimCategory.OUT, durationMs = extras.anim.durationMs))
        }
        combo?.let { (pr, dur) ->
            val cid = when (pr) {
                ComboAnimPreset.SPIN_LOOP -> "cb_spin"
                ComboAnimPreset.ZOOM_PULSE -> "cb_pulse"
                ComboAnimPreset.SWING -> "cb_swing"
                ComboAnimPreset.PENDULUM -> "cb_pendulum"
                ComboAnimPreset.BOUNCE_LOOP -> "cb_bounce"
                else -> null
            }
            if (cid != null) {
                list.add(NexoraAnimInstance(presetId = cid, category = NexoraAnimCategory.COMBO, durationMs = dur.coerceAtLeast(300L), loopCount = 0))
            }
        }
        return if (list.isEmpty()) "" else NexoraAnimationEngine.toJson(list)
    }
}