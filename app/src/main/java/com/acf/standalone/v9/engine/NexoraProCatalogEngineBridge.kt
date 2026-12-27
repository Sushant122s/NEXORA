package com.acf.standalone.v9.engine

/**
 * Pure-JVM bridge integrating ALL 450 existing catalog entries (150 FX, 150 Animations, 150 Transitions)
 * directly with preview, persistence, and export WITHOUT lossy enum collapsing or duplicate catalogs.
 */
data class ResolvedFxShaderParams(
    val fxId: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,
    val tint: Float,
    val exposure: Float,
    val sharpness: Float,
    val vignette: Float,
    val rgbSplit: Float,
    val vhsAmount: Float,
    val filmGrain: Float,
    val dreamyGlow: Float,
    val cinemaBars: Boolean,
    val beatFlash: Boolean,
    val proGradeId: Int,
    val filmScratches: Boolean,
    val invertXray: Boolean,
    val pixelate: Float,
    val comicMode: Boolean,
    val kaleidoscope: Boolean
)

data class ABOverlapWindow(
    val outgoingClipId: String,
    val incomingClipId: String,
    val transitionId: String,
    val boundaryMs: Long,
    val overlapStartMs: Long,
    val overlapEndMs: Long,
    val durationMs: Long
)

data class ABTransitionEvaluation(
    val transitionId: String,
    val progress: Float,
    val frame: NexoraTransitionFrame,
    val blendWeightOut: Float,
    val blendWeightIn: Float
)

object NexoraProCatalogEngineBridge {

    private val fxById: Map<String, V9ProFxPreset50> by lazy {
        NexoraV9AnimAndFxCatalog.ALL_FX.associateBy { it.id }
    }
    private val animById: Map<String, V9ClipAnimPreset> by lazy {
        NexoraV9AnimAndFxCatalog.ALL_ANIMATIONS.associateBy { it.id }
    }
    private val transitionById: Map<String, NexoraTransitionPreset> by lazy {
        NexoraV9TransitionCatalog.ALL_PRESETS.associateBy { it.id }
    }

    fun resolveFx(id: String): V9ProFxPreset50? =
        if (id.isBlank()) null else fxById[id]

    fun resolveAnimation(id: String): V9ClipAnimPreset? =
        if (id.isBlank()) null else animById[id]

    fun resolveTransition(id: String): NexoraTransitionPreset? =
        if (id.isBlank()) null else transitionById[id]

    /**
     * Combines base clip color adjustments with an exact 20-channel FX preset without discarding any field.
     */
    fun resolveFxShaderParams(
        fxId: String,
        baseBrightness: Float = 0f,
        baseContrast: Float = 1f,
        baseSaturation: Float = 1f,
        baseWarmth: Float = 0f,
        baseVignette: Float = 0f,
        baseSharpness: Float = 0f
    ): ResolvedFxShaderParams? {
        val fx = resolveFx(fxId) ?: return null
        if (fx.id == "fx_reset") {
            return ResolvedFxShaderParams(
                fxId = fx.id,
                brightness = baseBrightness.coerceIn(-1f, 1f),
                contrast = baseContrast.coerceIn(0.2f, 2.5f),
                saturation = baseSaturation.coerceIn(0f, 2.5f),
                warmth = baseWarmth.coerceIn(-1f, 1f),
                tint = 0f,
                exposure = 0f,
                sharpness = baseSharpness.coerceIn(0f, 1f),
                vignette = baseVignette.coerceIn(0f, 1f),
                rgbSplit = 0f,
                vhsAmount = 0f,
                filmGrain = 0f,
                dreamyGlow = 0f,
                cinemaBars = false,
                beatFlash = false,
                proGradeId = 0,
                filmScratches = false,
                invertXray = false,
                pixelate = 0f,
                comicMode = false,
                kaleidoscope = false
            )
        }
        return ResolvedFxShaderParams(
            fxId = fx.id,
            brightness = (baseBrightness + fx.brightness).coerceIn(-1f, 1f),
            contrast = (baseContrast * fx.contrast).coerceIn(0.2f, 2.5f),
            saturation = (baseSaturation * fx.saturation).coerceIn(0f, 2.5f),
            warmth = (baseWarmth + fx.warmth).coerceIn(-1f, 1f),
            tint = fx.tint.coerceIn(-1f, 1f),
            exposure = fx.exposure.coerceIn(-1f, 1f),
            sharpness = maxOf(baseSharpness, fx.sharpness).coerceIn(0f, 1f),
            vignette = maxOf(baseVignette, fx.vignette).coerceIn(0f, 1f),
            rgbSplit = fx.rgbSplit.coerceIn(0f, 1f),
            vhsAmount = fx.vhsAmount.coerceIn(0f, 1f),
            filmGrain = fx.filmGrain.coerceIn(0f, 1f),
            dreamyGlow = fx.dreamyGlow.coerceIn(0f, 1f),
            cinemaBars = fx.cinemaBars,
            beatFlash = fx.beatFlash,
            proGradeId = fx.proGradeId.coerceIn(0, 6),
            filmScratches = fx.filmScratches,
            invertXray = fx.invertXray,
            pixelate = fx.pixelate.coerceIn(0f, 1f),
            comicMode = fx.comicMode,
            kaleidoscope = fx.kaleidoscope
        )
    }

    /**
     * Evaluates exact In, Out, and Combo animation IDs using NexoraV9AnimAndFxCatalog directly
     * (zero collapsing to legacy 8-enum ClipAnimMode).
     */
    fun evaluateCombinedAnimations(
        inAnimId: String,
        outAnimId: String,
        comboAnimId: String,
        localMs: Long,
        clipDurMs: Long,
        animDurMs: Long = 600L
    ): V9ClipAnimFrame {
        val safeClipDur = clipDurMs.coerceAtLeast(400L)
        val safeAnimDur = animDurMs.coerceIn(200L, safeClipDur)
        val safeLocal = localMs.coerceIn(0L, safeClipDur)

        var alpha = 1f
        var zoom = 1f
        var blur = 0f
        var rotDeg = 0f
        var txPx = 0f
        var tyPx = 0f

        if (inAnimId.isNotBlank() && resolveAnimation(inAnimId) != null && safeLocal <= safeAnimDur) {
            val f = NexoraV9AnimAndFxCatalog.evaluateAnimation(inAnimId, "In", safeLocal, 0L, safeClipDur, safeAnimDur)
            alpha *= f.alpha; zoom *= f.zoom; blur = maxOf(blur, f.blur)
            rotDeg += f.rotDeg; txPx += f.txPx; tyPx += f.tyPx
        }
        if (outAnimId.isNotBlank() && resolveAnimation(outAnimId) != null && safeLocal >= safeClipDur - safeAnimDur) {
            val f = NexoraV9AnimAndFxCatalog.evaluateAnimation(outAnimId, "Out", safeLocal, 0L, safeClipDur, safeAnimDur)
            alpha *= f.alpha; zoom *= f.zoom; blur = maxOf(blur, f.blur)
            rotDeg += f.rotDeg; txPx += f.txPx; tyPx += f.tyPx
        }
        if (comboAnimId.isNotBlank() && resolveAnimation(comboAnimId) != null) {
            val f = NexoraV9AnimAndFxCatalog.evaluateAnimation(comboAnimId, "Combo", safeLocal, 0L, safeClipDur, safeClipDur)
            alpha *= f.alpha; zoom *= f.zoom; blur = maxOf(blur, f.blur)
            rotDeg += f.rotDeg; txPx += f.txPx; tyPx += f.tyPx
        }

        return V9ClipAnimFrame(
            alpha = alpha.coerceIn(0.05f, 1f),
            zoom = zoom.coerceIn(0.1f, 4f),
            blur = blur.coerceIn(0f, 1f),
            rotDeg = rotDeg,
            txPx = txPx,
            tyPx = tyPx
        )
    }

    /**
     * Legacy transition pair sharing the exact same formula inside NexoraV9TransitionCatalog.
     */
    fun isLegacySharedFormulaTransition(id: String): Boolean = id == "fade" || id == "dissolve"
}

/**
 * Pure-JVM A/B Transition Overlap Planner & exact 150-preset evaluator.
 * Computes symmetric A/B overlap windows around clip boundaries without corrupting durations.
 */
object NexoraABTransitionPlanner {

    fun planOverlapWindow(
        outgoingClipId: String,
        incomingClipId: String,
        outgoingStartMs: Long,
        outgoingDurMs: Long,
        incomingDurMs: Long,
        transitionId: String,
        requestedDurationMs: Long
    ): ABOverlapWindow? {
        if (transitionId.isBlank() || transitionId == "none") return null
        if (NexoraProCatalogEngineBridge.resolveTransition(transitionId) == null) return null
        if (outgoingDurMs < 200L || incomingDurMs < 200L || requestedDurationMs <= 0L) return null

        val maxSafeOverlap = minOf(outgoingDurMs / 2L, incomingDurMs / 2L).coerceAtLeast(100L)
        val clampedDur = requestedDurationMs.coerceIn(100L, maxSafeOverlap)
        val boundaryMs = outgoingStartMs.coerceAtLeast(0L) + outgoingDurMs
        val half = clampedDur / 2L
        return ABOverlapWindow(
            outgoingClipId = outgoingClipId,
            incomingClipId = incomingClipId,
            transitionId = transitionId,
            boundaryMs = boundaryMs,
            overlapStartMs = (boundaryMs - half).coerceAtLeast(0L),
            overlapEndMs = boundaryMs + (clampedDur - half),
            durationMs = clampedDur
        )
    }

    fun evaluateOutgoing(
        transitionId: String,
        localMs: Long,
        clipDurMs: Long,
        transitionDurMs: Long
    ): ABTransitionEvaluation? {
        if (transitionId.isBlank() || transitionId == "none") return null
        if (NexoraProCatalogEngineBridge.resolveTransition(transitionId) == null) return null
        val safeDur = transitionDurMs.coerceIn(100L, (clipDurMs / 2L).coerceAtLeast(100L))
        val windowStart = (clipDurMs - safeDur).coerceAtLeast(0L)
        if (localMs < windowStart) return null
        val elapsed = (localMs - windowStart).coerceIn(0L, safeDur)
        // Progress moves 1 -> 0 as outgoing clip exits toward the cut
        val trP = (1f - elapsed.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
        val frame = NexoraV9TransitionCatalog.evaluate(transitionId, trP, elapsed)
        return ABTransitionEvaluation(
            transitionId = transitionId,
            progress = 1f - trP,
            frame = frame,
            blendWeightOut = trP,
            blendWeightIn = 1f - trP
        )
    }

    fun evaluateIncoming(
        transitionId: String,
        localMs: Long,
        clipDurMs: Long,
        transitionDurMs: Long
    ): ABTransitionEvaluation? {
        if (transitionId.isBlank() || transitionId == "none") return null
        if (NexoraProCatalogEngineBridge.resolveTransition(transitionId) == null) return null
        val safeDur = transitionDurMs.coerceIn(100L, (clipDurMs / 2L).coerceAtLeast(100L))
        if (localMs > safeDur) return null
        val trP = (localMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
        val frame = NexoraV9TransitionCatalog.evaluate(transitionId, trP, localMs.coerceAtLeast(0L))
        return ABTransitionEvaluation(
            transitionId = transitionId,
            progress = trP,
            frame = frame,
            blendWeightOut = 1f - trP,
            blendWeightIn = trP
        )
    }
}
