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
import java.nio.ByteBuffer

/**
 * Real per-pixel 3D .cube LUT GLES 2.0 shader effect using a 2D strip atlas
 * with trilinear slice interpolation (compatible with minSdk 24 / OpenGL ES 2.0).
 */
@androidx.annotation.OptIn(UnstableApi::class)
class NexoraCubeLutGlEffect(
    private val lut: V9ParsedLut,
    private val intensity: Float = 1f
) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return NexoraCubeLutShaderProgram(
            useHdr = useHdr,
            atlas = NexoraCubeLutAtlasBuilder.buildAtlas(lut),
            intensity = intensity.coerceIn(0f, 1f)
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
private class NexoraCubeLutShaderProgram(
    useHdr: Boolean,
    private val atlas: LutAtlasData,
    private val intensity: Float
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    private var glProgram: GlProgram? = null
    private var lutTexId: Int = 0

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
            uniform sampler2D uLutTex;
            uniform float uLutSize;
            uniform float uIntensity;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec4 src = texture2D(uTexSampler, vTexSamplingCoord);
                vec3 c = clamp(src.rgb, 0.0, 1.0);
                float maxIdx = uLutSize - 1.0;
                float blueScaled = c.b * maxIdx;
                float z0 = floor(blueScaled);
                float z1 = min(z0 + 1.0, maxIdx);
                float fracZ = blueScaled - z0;
                float invAtlasW = 1.0 / (uLutSize * uLutSize);
                float invAtlasH = 1.0 / uLutSize;
                float u0 = (z0 * uLutSize + c.r * maxIdx + 0.5) * invAtlasW;
                float u1 = (z1 * uLutSize + c.r * maxIdx + 0.5) * invAtlasW;
                float v  = (c.g * maxIdx + 0.5) * invAtlasH;
                vec3 lut0 = texture2D(uLutTex, vec2(u0, v)).rgb;
                vec3 lut1 = texture2D(uLutTex, vec2(u1, v)).rgb;
                vec3 graded = mix(lut0, lut1, fracZ);
                gl_FragColor = vec4(mix(src.rgb, graded, uIntensity), src.a);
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
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            lutTexId = ids[0]
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTexId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            val buf = ByteBuffer.allocateDirect(atlas.rgbaBytes.size).apply {
                put(atlas.rgbaBytes)
                position(0)
            }
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D,
                0,
                GLES20.GL_RGBA,
                atlas.width,
                atlas.height,
                0,
                GLES20.GL_RGBA,
                GLES20.GL_UNSIGNED_BYTE,
                buf
            )
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            GlUtil.checkGlError()
        } catch (e: IOException) {
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size = Size(inputWidth, inputHeight)

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val prog = glProgram ?: return
        try {
            prog.use()
            prog.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            prog.setSamplerTexIdUniform("uLutTex", lutTexId, 1)
            prog.setFloatUniform("uLutSize", atlas.size.toFloat())
            prog.setFloatUniform("uIntensity", intensity)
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
            if (lutTexId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(lutTexId), 0)
                lutTexId = 0
            }
            glProgram?.delete()
            glProgram = null
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }
}
