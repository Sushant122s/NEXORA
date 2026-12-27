package com.acf.standalone.v9.engine

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import java.io.IOException

/**
 * Pure-JVM per-frame transition shader uniform values computed directly from
 * NexoraABTransitionPlanner so tests and GLES 2.0 share the exact same math.
 */
data class TransitionShaderUniforms(
    val exposureBoost: Float = 0f,
    val rgbSplitBoost: Float = 0f,
    val vhsBoost: Float = 0f,
    val vignetteBoost: Float = 0f,
    val alpha: Float = 1f,
    val active: Boolean = false
)

/**
 * Tracks honestly when a GLES shader fell back to passthrough on a constrained/quirky GPU
 * so export results never silently claim the original shader rendered successfully.
 */
object NexoraTransitionShaderDiagnostics {
    @Volatile var fallbackCount: Int = 0
        private set
    @Volatile var lastFallbackReason: String = ""
        private set

    fun resetForExport() {
        fallbackCount = 0
        lastFallbackReason = ""
    }

    internal fun recordFallback(reason: String) {
        fallbackCount++
        lastFallbackReason = reason.take(180)
    }
}

object NexoraTransitionShaderMath {
    fun evaluateUniformsAt(
        localMs: Long,
        clipDurMs: Long,
        outTransitionId: String,
        outTransitionDurMs: Long,
        inTransitionId: String,
        inTransitionDurMs: Long,
        suppressAlphaDim: Boolean = false
    ): TransitionShaderUniforms {
        val outFrame = if (outTransitionId.isNotBlank() && outTransitionDurMs > 0L) {
            NexoraABTransitionPlanner.evaluateOutgoing(outTransitionId, localMs, clipDurMs, outTransitionDurMs)?.frame
        } else null
        val inFrame = if (inTransitionId.isNotBlank() && inTransitionDurMs > 0L) {
            NexoraABTransitionPlanner.evaluateIncoming(inTransitionId, localMs, clipDurMs, inTransitionDurMs)?.frame
        } else null
        if (outFrame == null && inFrame == null) return TransitionShaderUniforms()

        val exp = ((outFrame?.exposureBoost ?: 0f) + (inFrame?.exposureBoost ?: 0f)).coerceIn(-1.5f, 2.0f)
        val rgb = maxOf(outFrame?.rgbSplitBoost ?: 0f, inFrame?.rgbSplitBoost ?: 0f).coerceIn(0f, 1.5f)
        val vhs = maxOf(outFrame?.vhsBoost ?: 0f, inFrame?.vhsBoost ?: 0f).coerceIn(0f, 1.5f)
        val vig = maxOf(outFrame?.vignetteBoost ?: 0f, inFrame?.vignetteBoost ?: 0f).coerceIn(0f, 1.5f)
        // TASK-0014 P1 fix: when dual-sequence Porter-Duff A/B cross-dissolve drives top-lane alpha,
        // do NOT double-dim uAlpha on both lanes (prevents muddy dark midpoint frames).
        val alpha = if (suppressAlphaDim) 1f else ((outFrame?.alpha ?: 1f) * (inFrame?.alpha ?: 1f)).coerceIn(0f, 1f)
        val isActive = kotlin.math.abs(exp) > 0.005f || rgb > 0.005f || vhs > 0.005f || vig > 0.005f || alpha < 0.995f
        return TransitionShaderUniforms(exp, rgb, vhs, vig, alpha, isActive)
    }
}

/**
 * Real GLES 2.0 per-frame transition shader animating exposure, RGB chromatic split,
 * VHS scanlines/jitter, radial iris vignette, and alpha across all 150 catalog transitions.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class NexoraTransitionShaderEffect(
    private val clipDurMs: Long,
    private val outTransitionId: String,
    private val outTransitionDurMs: Long,
    private val inTransitionId: String,
    private val inTransitionDurMs: Long,
    private val suppressAlphaDim: Boolean = false
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram =
        NexoraTransitionShaderProgram(
            useHdr = useHdr,
            clipDurMs = clipDurMs.coerceAtLeast(200L),
            outTransitionId = outTransitionId,
            outTransitionDurMs = outTransitionDurMs.coerceAtLeast(0L),
            inTransitionId = inTransitionId,
            inTransitionDurMs = inTransitionDurMs.coerceAtLeast(0L),
            suppressAlphaDim = suppressAlphaDim
        )
}

@androidx.annotation.OptIn(UnstableApi::class)
private class NexoraTransitionShaderProgram(
    useHdr: Boolean,
    private val clipDurMs: Long,
    private val outTransitionId: String,
    private val outTransitionDurMs: Long,
    private val inTransitionId: String,
    private val inTransitionDurMs: Long,
    private val suppressAlphaDim: Boolean
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    private var glProgram: GlProgram? = null
    private var shaderInitFailed: Boolean = false

    init {
        val vertexShader = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = aFramePosition.xy * 0.5 + 0.5;
            }
        """.trimIndent()

        val fragmentShader = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uExposureBoost;
            uniform float uRgbSplitBoost;
            uniform float uVhsBoost;
            uniform float uVignetteBoost;
            uniform float uAlpha;
            uniform float uTimeSec;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec2 uv = vTexSamplingCoord;
                if (uVhsBoost > 0.01) {
                    float band = sin(uv.y * 120.0 + uTimeSec * 28.0);
                    uv.x = clamp(uv.x + band * 0.010 * uVhsBoost, 0.0, 1.0);
                }
                vec4 baseCol = texture2D(uTexSampler, uv);
                vec3 col = baseCol.rgb;
                if (uRgbSplitBoost > 0.01) {
                    float off = 0.018 * uRgbSplitBoost;
                    float r = texture2D(uTexSampler, vec2(clamp(uv.x + off, 0.0, 1.0), uv.y)).r;
                    float b = texture2D(uTexSampler, vec2(clamp(uv.x - off, 0.0, 1.0), uv.y)).b;
                    col = vec3(r, col.g, b);
                }
                if (uVhsBoost > 0.01) {
                    float scan = 0.90 + 0.10 * sin(uv.y * 420.0 + uTimeSec * 12.0);
                    col *= mix(1.0, scan, clamp(uVhsBoost, 0.0, 1.0));
                }
                if (abs(uExposureBoost) > 0.005) {
                    if (uExposureBoost >= 0.0) {
                        col = mix(col, vec3(1.0), clamp(uExposureBoost * 0.55, 0.0, 1.0));
                    } else {
                        col *= clamp(1.0 + uExposureBoost * 0.85, 0.0, 1.0);
                    }
                }
                if (uVignetteBoost > 0.01) {
                    vec2 d = uv - vec2(0.5, 0.5);
                    float vig = smoothstep(0.25, 0.82, length(d));
                    col *= mix(1.0, 1.0 - vig * 0.92, clamp(uVignetteBoost, 0.0, 1.0));
                }
                col *= clamp(uAlpha, 0.0, 1.0);
                gl_FragColor = vec4(clamp(col, 0.0, 1.0), baseCol.a);
            }
        """.trimIndent()

        try {
            glProgram = GlProgram(vertexShader, fragmentShader).apply {
                setBufferAttribute(
                    "aFramePosition",
                    GlUtil.getNormalizedCoordinateBounds(),
                    GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
                )
            }
        } catch (e: IOException) {
            android.util.Log.w("NexoraTrShader", "Shader IO init failed; using safe passthrough fallback", e)
            NexoraTransitionShaderDiagnostics.recordFallback("IO: ${e.message ?: "unknown"}")
            shaderInitFailed = true
            glProgram = runCatching {
                GlProgram(
                    vertexShader,
                    "precision mediump float; uniform sampler2D uTexSampler; varying vec2 vTexSamplingCoord; void main() { gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord); }"
                ).apply {
                    setBufferAttribute(
                        "aFramePosition",
                        GlUtil.getNormalizedCoordinateBounds(),
                        GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
                    )
                }
            }.getOrNull() ?: throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            android.util.Log.w("NexoraTrShader", "GLES shader compile failed; using safe passthrough fallback", e)
            NexoraTransitionShaderDiagnostics.recordFallback("GL: ${e.message ?: "compile_error"}")
            shaderInitFailed = true
            glProgram = runCatching {
                GlProgram(
                    vertexShader,
                    "precision mediump float; uniform sampler2D uTexSampler; varying vec2 vTexSamplingCoord; void main() { gl_FragColor = texture2D(uTexSampler, vTexSamplingCoord); }"
                ).apply {
                    setBufferAttribute(
                        "aFramePosition",
                        GlUtil.getNormalizedCoordinateBounds(),
                        GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
                    )
                }
            }.getOrNull() ?: throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val prog = glProgram ?: return
        val localMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
        try {
            prog.use()
            prog.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            if (!shaderInitFailed) {
                val u = NexoraTransitionShaderMath.evaluateUniformsAt(
                    localMs = localMs,
                    clipDurMs = clipDurMs,
                    outTransitionId = outTransitionId,
                    outTransitionDurMs = outTransitionDurMs,
                    inTransitionId = inTransitionId,
                    inTransitionDurMs = inTransitionDurMs,
                    suppressAlphaDim = suppressAlphaDim
                )
                prog.setFloatUniform("uExposureBoost", u.exposureBoost)
                prog.setFloatUniform("uRgbSplitBoost", u.rgbSplitBoost)
                prog.setFloatUniform("uVhsBoost", u.vhsBoost)
                prog.setFloatUniform("uVignetteBoost", u.vignetteBoost)
                prog.setFloatUniform("uAlpha", u.alpha)
                prog.setFloatUniform("uTimeSec", localMs / 1000f)
            }
            prog.bindAttributesAndUniforms()
            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram?.delete()
            glProgram = null
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }
}
