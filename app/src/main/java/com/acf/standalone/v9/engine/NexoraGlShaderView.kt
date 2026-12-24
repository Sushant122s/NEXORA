package com.acf.standalone.v9.engine

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class NexoraGlShaderView(context: Context) : GLSurfaceView(context) {
    val renderer = NexoraShaderRenderer()

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setOnSurfaceReady(callback: (Surface) -> Unit) {
        renderer.onSurfaceReady = callback
    }

    fun releaseExternalSurface() {
        queueEvent { renderer.releaseSurface() }
    }

    class NexoraShaderRenderer : Renderer, SurfaceTexture.OnFrameAvailableListener {
        @Volatile var brightness: Float = 0f
        @Volatile var contrast: Float = 1f
        @Volatile var saturation: Float = 1f
        @Volatile var warmth: Float = 0f
        @Volatile var tint: Float = 0f
        @Volatile var exposure: Float = 0f
        @Volatile var highlights: Float = 0f
        @Volatile var shadows: Float = 0f
        @Volatile var sharpness: Float = 0f
        @Volatile var rgbSplit: Float = 0f
        @Volatile var vignette: Float = 0f
        @Volatile var vhsAmount: Float = 0f
        @Volatile var chromaKey: Float = 0f
        @Volatile var maskType: Int = 0
        @Volatile var rotationDeg: Float = 0f
        @Volatile var flipX: Float = 1f
        @Volatile var flipY: Float = 1f
        @Volatile var maskFeather: Float = 0.06f
        @Volatile var maskSize: Float = 0.36f
        @Volatile var maskRotation: Float = 0f
        @Volatile var maskInvert: Boolean = false
        @Volatile var maskCenterX: Float = 0.5f
        @Volatile var maskCenterY: Float = 0.5f
        @Volatile var chromaColorMode: Int = 0
        @Volatile var chromaFeather: Float = 0.14f
        @Volatile var chromaSpill: Float = 0.5f
        @Volatile var whites: Float = 0f
        @Volatile var blacks: Float = 0f
        @Volatile var fade: Float = 0f
        @Volatile var zoomScale: Float = 1f
        @Volatile var frameAlpha: Float = 1f
        @Volatile var shiftX: Float = 0f
        @Volatile var shakeAmount: Float = 0f
        @Volatile var blurAmount: Float = 0f // 0=NONE, 1=LINEAR, 2=MIRROR, 3=CIRCLE, 4=RECT, 5=HEART
        @Volatile var filmGrain: Float = 0f
        @Volatile var dreamyGlow: Float = 0f
        @Volatile var videoFadeSec: Float = 0f
        @Volatile var totalDurSec: Float = 0f
        @Volatile var playheadSec: Float = 0f
        @Volatile var cinemaBars: Boolean = false
        @Volatile var beatFlash: Boolean = false
        @Volatile var proGradeId: Int = 0
        @Volatile var filmScratches: Boolean = false
        @Volatile var invertXray: Boolean = false
        @Volatile var pixelate: Float = 0f
        @Volatile var comicMode: Boolean = false
        @Volatile var kaleidoscope: Boolean = false

        @Volatile var hasVideoFrame: Boolean = false
        @Volatile var onSurfaceReady: ((Surface) -> Unit)? = null

        private var plasmaProgram = 0
        private var videoProgram = 0
        private var oesTexId = 0
        private var surfaceTexture: SurfaceTexture? = null
        private var videoSurface: Surface? = null
        private var frameAvailable = false
        private val frameLock = Any()
        private var startTimeMs = 0L

        private val texMatrix = FloatArray(16).apply {
            this[0] = 1f; this[5] = 1f; this[10] = 1f; this[15] = 1f
        }

        private val quadVertices = floatArrayOf(
            -1f, -1f, 0f, 0f,
             1f, -1f, 1f, 0f,
            -1f,  1f, 0f, 1f,
             1f,  1f, 1f, 1f
        )
        private val vertexBuffer: FloatBuffer = ByteBuffer
            .allocateDirect(quadVertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(quadVertices)
                position(0)
            }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            startTimeMs = System.currentTimeMillis()
            plasmaProgram = linkProgram(VERTEX_SHADER, FRAGMENT_PLASMA)
            videoProgram = linkProgram(VERTEX_SHADER_TEX, FRAGMENT_VIDEO_OES)

            val texIds = IntArray(1)
            GLES20.glGenTextures(1, texIds, 0)
            oesTexId = texIds[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR.toFloat())
            GLES20.glTexParameterf(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR.toFloat())
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)

            surfaceTexture = SurfaceTexture(oesTexId).also { st ->
                st.setOnFrameAvailableListener(this)
                videoSurface = Surface(st).also { surf ->
                    onSurfaceReady?.invoke(surf)
                }
            }
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
        }

        override fun onFrameAvailable(st: SurfaceTexture?) {
            synchronized(frameLock) { frameAvailable = true }
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            var doUpdate = false
            synchronized(frameLock) {
                if (frameAvailable) {
                    doUpdate = true
                    frameAvailable = false
                }
            }
            if (doUpdate) {
                try {
                    surfaceTexture?.updateTexImage()
                    surfaceTexture?.getTransformMatrix(texMatrix)
                    hasVideoFrame = true
                } catch (e: Throwable) {
                    Log.e("NexoraGlShaderView", "updateTexImage failed", e)
                }
            }

            if (hasVideoFrame && videoProgram != 0) {
                drawVideoFrame()
            } else if (plasmaProgram != 0) {
                drawPlasmaBackground()
            }
        }

        private fun applyCommonUniforms(program: Int) {
            val t = (System.currentTimeMillis() - startTimeMs) / 1000f
            fun u1f(name: String, v: Float) {
                val loc = GLES20.glGetUniformLocation(program, name)
                if (loc >= 0) GLES20.glUniform1f(loc, v)
            }
            fun u1i(name: String, v: Int) {
                val loc = GLES20.glGetUniformLocation(program, name)
                if (loc >= 0) GLES20.glUniform1i(loc, v)
            }
            u1f("uTime", t)
            u1f("uBrightness", brightness)
            u1f("uContrast", contrast)
            u1f("uSaturation", saturation)
            u1f("uWarmth", warmth)
            u1f("uTint", tint)
            u1f("uExposure", exposure)
            u1f("uHighlights", highlights)
            u1f("uShadows", shadows)
            u1f("uSharpness", sharpness)
            u1f("uRgbSplit", rgbSplit)
            u1f("uVignette", vignette)
            u1f("uVhs", vhsAmount)
            u1f("uChromaKey", chromaKey)
            u1i("uMaskType", maskType)
            u1f("uRotation", rotationDeg * 0.017453292f)
            u1f("uFlipX", flipX)
            u1f("uFlipY", flipY)
            u1f("uMaskFeather", maskFeather)
            u1f("uMaskSize", maskSize)
            u1f("uMaskRotation", maskRotation * 0.017453292f)
            u1f("uMaskInvert", if (maskInvert) 1f else 0f)
            u1f("uMaskCenterX", maskCenterX)
            u1f("uMaskCenterY", maskCenterY)
            u1i("uChromaColorMode", chromaColorMode)
            u1f("uChromaFeather", chromaFeather)
            u1f("uChromaSpill", chromaSpill)
            u1f("uWhites", whites)
            u1f("uBlacks", blacks)
            u1f("uFade", fade)
            u1f("uZoom", zoomScale)
            u1f("uAlpha", frameAlpha)
            u1f("uShiftX", shiftX)
            u1f("uShake", shakeAmount)
            u1f("uBlur", blurAmount)
            u1f("uFilmGrain", filmGrain)
            u1f("uDreamyGlow", dreamyGlow)
            u1f("uVideoFadeSec", videoFadeSec)
            u1f("uTotalDurSec", totalDurSec)
            u1f("uPlayheadSec", playheadSec)
            u1f("uCinemaBars", if (cinemaBars) 1f else 0f)
            u1f("uBeatFlash", if (beatFlash) 1f else 0f)
            u1f("uProGradeId", proGradeId.toFloat())
            u1f("uFilmScratches", if (filmScratches) 1f else 0f)
            u1f("uInvertXray", if (invertXray) 1f else 0f)
            u1f("uPixelate", pixelate)
            u1f("uComicMode", if (comicMode) 1f else 0f)
            u1f("uKaleidoscope", if (kaleidoscope) 1f else 0f)
        }

        private fun drawVideoFrame() {
            GLES20.glUseProgram(videoProgram)
            val posHandle = GLES20.glGetAttribLocation(videoProgram, "aPosition")
            val texHandle = GLES20.glGetAttribLocation(videoProgram, "aTexCoord")

            vertexBuffer.position(0)
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

            vertexBuffer.position(2)
            GLES20.glEnableVertexAttribArray(texHandle)
            GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTexId)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(videoProgram, "uTexture"), 0)
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(videoProgram, "uTexMatrix"), 1, false, texMatrix, 0)
            applyCommonUniforms(videoProgram)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(posHandle)
            GLES20.glDisableVertexAttribArray(texHandle)
        }

        private fun drawPlasmaBackground() {
            GLES20.glUseProgram(plasmaProgram)
            val posHandle = GLES20.glGetAttribLocation(plasmaProgram, "aPosition")
            val texHandle = GLES20.glGetAttribLocation(plasmaProgram, "aTexCoord")

            vertexBuffer.position(0)
            GLES20.glEnableVertexAttribArray(posHandle)
            GLES20.glVertexAttribPointer(posHandle, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

            vertexBuffer.position(2)
            GLES20.glEnableVertexAttribArray(texHandle)
            GLES20.glVertexAttribPointer(texHandle, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

            applyCommonUniforms(plasmaProgram)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(posHandle)
            GLES20.glDisableVertexAttribArray(texHandle)
        }

        fun releaseSurface() {
            runCatching { videoSurface?.release() }
            videoSurface = null
            runCatching { surfaceTexture?.release() }
            surfaceTexture = null
            if (oesTexId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(oesTexId), 0)
                oesTexId = 0
            }
            if (videoProgram != 0) {
                GLES20.glDeleteProgram(videoProgram)
                videoProgram = 0
            }
            if (plasmaProgram != 0) {
                GLES20.glDeleteProgram(plasmaProgram)
                plasmaProgram = 0
            }
            hasVideoFrame = false
        }

        private fun linkProgram(vCode: String, fCode: String): Int {
            val v = compileShader(GLES20.GL_VERTEX_SHADER, vCode)
            val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fCode)
            if (v == 0 || f == 0) return 0
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, v)
            GLES20.glAttachShader(p, f)
            GLES20.glLinkProgram(p)
            val status = IntArray(1)
            GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e("NexoraGlShaderView", "Program link failed: ${GLES20.glGetProgramInfoLog(p)}")
                GLES20.glDeleteProgram(p)
                return 0
            }
            GLES20.glDeleteShader(v)
            GLES20.glDeleteShader(f)
            return p
        }

        private fun compileShader(type: Int, code: String): Int {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, code)
            GLES20.glCompileShader(s)
            val status = IntArray(1)
            GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e("NexoraGlShaderView", "Shader compile failed: ${GLES20.glGetShaderInfoLog(s)}")
                GLES20.glDeleteShader(s)
                return 0
            }
            return s
        }

        companion object {
            const val VERTEX_SHADER = """
                attribute vec4 aPosition;
                attribute vec2 aTexCoord;
                varying vec2 vTexCoord;
                void main() {
                    gl_Position = aPosition;
                    vTexCoord = aTexCoord;
                }
            """

            const val VERTEX_SHADER_TEX = """
                attribute vec4 aPosition;
                attribute vec2 aTexCoord;
                uniform mat4 uTexMatrix;
                varying vec2 vTexCoord;
                void main() {
                    gl_Position = aPosition;
                    vTexCoord = (uTexMatrix * vec4(aTexCoord, 0.0, 1.0)).xy;
                }
            """

            const val FRAGMENT_VIDEO_OES = """
                #extension GL_OES_EGL_image_external : require
                precision mediump float;
                varying vec2 vTexCoord;
                uniform samplerExternalOES uTexture;
                uniform float uTime;
                uniform float uBrightness;
                uniform float uContrast;
                uniform float uSaturation;
                uniform float uWarmth;
                uniform float uTint;
                uniform float uExposure;
                uniform float uHighlights;
                uniform float uShadows;
                uniform float uSharpness;
                uniform float uRgbSplit;
                uniform float uVignette;
                uniform float uVhs;
                uniform float uChromaKey;
                uniform int uMaskType;
                uniform float uRotation;
                uniform float uFlipX;
                uniform float uFlipY;
                uniform float uMaskFeather;
                uniform float uMaskSize;
                uniform float uMaskRotation;
                uniform float uMaskInvert;
                uniform float uMaskCenterX;
                uniform float uMaskCenterY;
                uniform int uChromaColorMode;
                uniform float uChromaFeather;
                uniform float uChromaSpill;
                uniform float uWhites;
                uniform float uBlacks;
                uniform float uFade;
                uniform float uZoom;
                uniform float uAlpha;
                uniform float uShiftX;
                uniform float uShake;
                uniform float uBlur;
                uniform float uFilmGrain;
                uniform float uDreamyGlow;
                uniform float uVideoFadeSec;
                uniform float uTotalDurSec;
                uniform float uPlayheadSec;
                uniform float uCinemaBars;
                uniform float uBeatFlash;
                uniform float uProGradeId;
                uniform float uFilmScratches;
                uniform float uInvertXray;
                uniform float uPixelate;
                uniform float uComicMode;
                uniform float uKaleidoscope;

                void main() {
                    vec2 rawUv = vTexCoord;
                    vec2 uv = vTexCoord - 0.5;
                    uv.x -= uShiftX;
                    if (uShake > 0.01) {
                        uv.x += sin(uTime * 55.0) * 0.022 * uShake;
                        uv.y += cos(uTime * 48.0) * 0.016 * uShake;
                    }
                    float ca = cos(uRotation);
                    float sa = sin(uRotation);
                    uv = vec2(uv.x * ca - uv.y * sa, uv.x * sa + uv.y * ca);
                    uv.x *= uFlipX;
                    uv.y *= uFlipY;
                    uv /= max(uZoom, 0.2);
                    uv += 0.5;
                    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {
                        gl_FragColor = vec4(0.0, 0.0, 0.0, 1.0);
                        return;
                    }
                    if (uKaleidoscope > 0.5) {
                        uv.x = 0.5 - abs(uv.x - 0.5);
                    }
                    if (uPixelate > 0.01) {
                        float cells = mix(240.0, 18.0, uPixelate);
                        uv = (floor(uv * cells) + 0.5) / cells;
                    }
                    float r = texture2D(uTexture, uv + vec2(uRgbSplit * 0.03, 0.0)).r;
                    float g = texture2D(uTexture, uv).g;
                    float b = texture2D(uTexture, uv - vec2(uRgbSplit * 0.03, 0.0)).b;
                    vec3 col = vec3(r, g, b);
                    if (uBlur > 0.01) {
                        float bo = uBlur * 0.018;
                        vec3 bsum = col;
                        bsum += texture2D(uTexture, clamp(uv + vec2(bo, 0.0), 0.0, 1.0)).rgb;
                        bsum += texture2D(uTexture, clamp(uv - vec2(bo, 0.0), 0.0, 1.0)).rgb;
                        bsum += texture2D(uTexture, clamp(uv + vec2(0.0, bo), 0.0, 1.0)).rgb;
                        bsum += texture2D(uTexture, clamp(uv - vec2(0.0, bo), 0.0, 1.0)).rgb;
                        bsum += texture2D(uTexture, clamp(uv + vec2(bo, bo), 0.0, 1.0)).rgb;
                        bsum += texture2D(uTexture, clamp(uv + vec2(-bo, bo), 0.0, 1.0)).rgb;
                        bsum += texture2D(uTexture, clamp(uv + vec2(bo, -bo), 0.0, 1.0)).rgb;
                        bsum += texture2D(uTexture, clamp(uv + vec2(-bo, -bo), 0.0, 1.0)).rgb;
                        col = bsum / 9.0;
                    }

                    if (uSharpness > 0.01) {
                        vec3 blur = (
                            texture2D(uTexture, uv + vec2(0.002, 0.0)).rgb +
                            texture2D(uTexture, uv - vec2(0.002, 0.0)).rgb +
                            texture2D(uTexture, uv + vec2(0.0, 0.002)).rgb +
                            texture2D(uTexture, uv - vec2(0.0, 0.002)).rgb
                        ) * 0.25;
                        col += (col - blur) * uSharpness * 1.6;
                    }

                    float keyAlpha = 1.0;
                    if (uChromaKey > 0.01) {
                        float keyDiff = 0.0;
                        if (uChromaColorMode == 0) {
                            keyDiff = col.g - max(col.r, col.b);
                        } else if (uChromaColorMode == 1) {
                            keyDiff = col.b - max(col.r, col.g);
                        } else if (uChromaColorMode == 2) {
                            keyDiff = col.r - max(col.g, col.b);
                        } else {
                            keyDiff = 1.0 - max(col.r, max(col.g, col.b));
                        }
                        float thresh = max(0.04, 0.45 - uChromaKey * 0.36);
                        float keyed = smoothstep(thresh, thresh + max(0.02, uChromaFeather), keyDiff);
                        keyAlpha *= (1.0 - keyed);
                        if (uChromaColorMode == 0) {
                            col.g = min(col.g, mix(col.g, max(col.r, col.b), keyed * uChromaSpill));
                        } else if (uChromaColorMode == 1) {
                            col.b = min(col.b, mix(col.b, max(col.r, col.g), keyed * uChromaSpill));
                        } else if (uChromaColorMode == 2) {
                            col.r = min(col.r, mix(col.r, max(col.g, col.b), keyed * uChromaSpill));
                        }
                    }

                    col *= pow(2.0, uExposure);
                    col = (col - 0.5) * uContrast + 0.5 + uBrightness;
                    float luma = dot(col, vec3(0.299, 0.587, 0.114));
                    col = mix(vec3(luma), col, uSaturation);
                    col.r += uWarmth * 0.15;
                    col.b -= uWarmth * 0.15;
                    col.g += uTint * 0.14;

                    float hi = smoothstep(0.5, 1.0, luma);
                    float sh = 1.0 - smoothstep(0.0, 0.5, luma);
                    col += uHighlights * hi * 0.28;
                    col += uShadows * sh * 0.28;
                    if (abs(uWhites) > 0.01 || abs(uBlacks) > 0.01) {
                        float wMask = smoothstep(0.65, 1.0, luma);
                        float bMask = 1.0 - smoothstep(0.0, 0.35, luma);
                        col += uWhites * wMask * 0.35 + uBlacks * bMask * 0.35;
                    }
                    if (uFade > 0.01) {
                        col = mix(col, vec3(0.16, 0.16, 0.18) + col * 0.80, clamp(uFade, 0.0, 1.0));
                    }

                    if (uVhs > 0.01) {
                        float scan = sin(uv.y * 280.0 + uTime * 8.0) * 0.06 * uVhs;
                        col -= scan;
                    }

                    if (uVignette > 0.01) {
                        float d = distance(uv, vec2(0.5));
                        col *= (1.0 - smoothstep(0.28, 0.95, d * (1.0 + uVignette)));
                    }

                    float maskAlpha = 1.0;
                    if (uMaskType > 0) {
                        vec2 mc = uv - vec2(uMaskCenterX, uMaskCenterY);
                        float mca = cos(uMaskRotation);
                        float msa = sin(uMaskRotation);
                        vec2 mr = vec2(mc.x * mca - mc.y * msa, mc.x * msa + mc.y * mca);
                        float mf = max(0.005, uMaskFeather);
                        float ms = clamp(uMaskSize, 0.08, 0.90);
                        if (uMaskType == 1) {
                            maskAlpha = smoothstep(-mf, mf, mr.y);
                        } else if (uMaskType == 2) {
                            maskAlpha = 1.0 - smoothstep(ms * 0.5 - mf, ms * 0.5 + mf, abs(mr.y));
                        } else if (uMaskType == 3) {
                            maskAlpha = 1.0 - smoothstep(ms - mf, ms + mf, length(mr));
                        } else if (uMaskType == 4) {
                            vec2 mq = abs(mr) - vec2(ms, ms);
                            float mrd = length(max(mq, 0.0)) + min(max(mq.x, mq.y), 0.0);
                            maskAlpha = 1.0 - smoothstep(-mf, mf, mrd);
                        } else if (uMaskType == 5) {
                            float sc = 1.0 / max(ms * 2.2, 0.25);
                            vec2 hp = mr * sc;
                            float h = pow(hp.x * hp.x + hp.y * hp.y - 1.0, 3.0) - hp.x * hp.x * hp.y * hp.y * hp.y;
                            maskAlpha = 1.0 - smoothstep(-mf * 2.0, mf * 2.0, h);
                        }
                        if (uMaskInvert > 0.5) {
                            maskAlpha = 1.0 - maskAlpha;
                        }
                    }

                    // Pro Color Grade Presets (0=Normal, 1=Noir, 2=Sepia, 3=Cyber, 4=Golden, 5=Vintage, 6=NightVis)
                    if (uProGradeId > 0.5 && uProGradeId < 1.5) {
                        float gg = dot(col, vec3(0.299, 0.587, 0.114));
                        gg = clamp((gg - 0.5) * 1.28 + 0.5, 0.0, 1.0);
                        col = vec3(gg);
                    } else if (uProGradeId >= 1.5 && uProGradeId < 2.5) {
                        float sr = dot(col, vec3(0.393, 0.769, 0.189));
                        float sg = dot(col, vec3(0.349, 0.686, 0.168));
                        float sb = dot(col, vec3(0.272, 0.534, 0.131));
                        col = clamp(vec3(sr, sg, sb), 0.0, 1.0);
                    } else if (uProGradeId >= 2.5 && uProGradeId < 3.5) {
                        col = clamp(vec3(col.r * 1.15 + 0.04, col.g * 0.92, col.b * 1.32 + 0.06), 0.0, 1.0);
                    } else if (uProGradeId >= 3.5 && uProGradeId < 4.5) {
                        col = clamp(vec3(col.r * 1.18 + 0.05, col.g * 1.06 + 0.02, col.b * 0.84), 0.0, 1.0);
                    } else if (uProGradeId >= 4.5 && uProGradeId < 5.5) {
                        col = clamp(mix(col, vec3(0.55, 0.52, 0.46), 0.22) * 1.02 + 0.03, 0.0, 1.0);
                    } else if (uProGradeId >= 5.5) {
                        float nv = clamp(dot(col, vec3(0.299, 0.587, 0.114)) * 1.35 + 0.04, 0.0, 1.0);
                        float scanNv = 0.90 + 0.10 * sin(rawUv.y * 620.0);
                        col = clamp(vec3(nv * 0.22, nv * 1.15, nv * 0.36) * scanNv, 0.0, 1.0);
                    }

                    // Dreamy Glow
                    if (uDreamyGlow > 0.01) {
                        vec3 glw = (
                            texture2D(uTexture, clamp(uv + vec2(0.008, 0.0), 0.0, 1.0)).rgb +
                            texture2D(uTexture, clamp(uv - vec2(0.008, 0.0), 0.0, 1.0)).rgb +
                            texture2D(uTexture, clamp(uv + vec2(0.0, 0.008), 0.0, 1.0)).rgb +
                            texture2D(uTexture, clamp(uv - vec2(0.0, 0.008), 0.0, 1.0)).rgb
                        ) * 0.25;
                        col = clamp(col + glw * uDreamyGlow * 0.55, 0.0, 1.0);
                    }

                    // Film Grain
                    if (uFilmGrain > 0.01) {
                        float gn = fract(sin(dot(rawUv * 420.0 + vec2(uTime * 17.0, uTime * 31.0), vec2(12.9898, 78.233))) * 43758.5453);
                        col = clamp(col + (gn - 0.5) * uFilmGrain * 0.26, 0.0, 1.0);
                    }

                    // Beat Flash
                    if (uBeatFlash > 0.5) {
                        float bf = exp(-fract(uTime) * 6.5) * 0.32;
                        col = clamp(col + vec3(bf), 0.0, 1.0);
                    }

                    // Comic Dots
                    if (uComicMode > 0.5) {
                        col = floor(col * 5.0 + 0.5) / 5.0;
                        float lc = dot(col, vec3(0.299, 0.587, 0.114));
                        vec2 gr = fract(rawUv * 110.0) - 0.5;
                        float dm = smoothstep(0.45, 0.15, length(gr));
                        col *= (1.0 - (1.0 - lc) * 0.28 * dm);
                    }

                    // Invert X-Ray
                    if (uInvertXray > 0.5) {
                        vec3 inv = vec3(1.0) - col;
                        float xl = dot(inv, vec3(0.299, 0.587, 0.114));
                        col = clamp(mix(inv, vec3(xl * 0.72, xl * 0.98, xl * 1.25), 0.35), 0.0, 1.0);
                    }

                    // Old Film Scratches & Dust
                    if (uFilmScratches > 0.5) {
                        float ts = floor(uTime * 12.0);
                        float sx1 = fract(sin(ts * 12.9898) * 43758.5453);
                        float sc1 = smoothstep(0.0025, 0.0, abs(rawUv.x - sx1)) * 0.55;
                        float sx2 = fract(sin((ts + 7.1) * 78.233) * 19341.123);
                        float sc2 = smoothstep(0.0018, 0.0, abs(rawUv.x - sx2)) * 0.35;
                        float dn = fract(sin(dot(floor(rawUv * 180.0) + ts, vec2(12.9898, 78.233))) * 43758.5453);
                        float dst = step(0.9965, dn) * 0.65;
                        col = clamp(col + vec3(sc1 + sc2 - dst * 0.5), 0.0, 1.0);
                    }

                    // Cinema 2.35:1 Bars
                    if (uCinemaBars > 0.5 && (rawUv.y < 0.11 || rawUv.y > 0.89)) {
                        col = vec3(0.0);
                    }

                    // Video Fade In/Out
                    if (uVideoFadeSec > 0.05 && uTotalDurSec > 0.2) {
                        float fIn = clamp(uPlayheadSec / uVideoFadeSec, 0.0, 1.0);
                        float fOut = clamp((uTotalDurSec - uPlayheadSec) / uVideoFadeSec, 0.0, 1.0);
                        col *= min(fIn, fOut);
                    }

                    float outAlpha = clamp(uAlpha * keyAlpha * maskAlpha, 0.0, 1.0);
                    gl_FragColor = vec4(clamp(col, 0.0, 1.0) * outAlpha, outAlpha);
                }
            """

            const val FRAGMENT_PLASMA = """
                precision mediump float;
                varying vec2 vTexCoord;
                uniform float uTime;
                uniform float uBrightness;
                uniform float uContrast;
                uniform float uSaturation;
                uniform float uWarmth;
                uniform float uTint;
                uniform float uExposure;
                uniform float uRgbSplit;
                uniform float uVignette;
                uniform float uVhs;
                uniform float uAlpha;

                vec3 palette(vec2 uv, float shift) {
                    vec2 p = uv + vec2(shift, 0.0);
                    float w1 = sin(p.x * 4.0 + uTime * 0.8) * 0.5 + 0.5;
                    float w2 = cos(p.y * 3.5 - uTime * 0.6) * 0.5 + 0.5;
                    vec3 c1 = vec3(0.05, 0.14, 0.28);
                    vec3 c2 = vec3(0.10, 0.45, 0.72);
                    vec3 c3 = vec3(0.32, 0.18, 0.55);
                    return mix(mix(c1, c2, w1), c3, w2 * 0.6);
                }

                void main() {
                    vec2 uv = vTexCoord;
                    float r = palette(uv, uRgbSplit * 0.03).r;
                    float g = palette(uv, 0.0).g;
                    float b = palette(uv, -uRgbSplit * 0.03).b;
                    vec3 col = vec3(r, g, b);
                    col *= pow(2.0, uExposure);
                    col = (col - 0.5) * uContrast + 0.5 + uBrightness;
                    float luma = dot(col, vec3(0.299, 0.587, 0.114));
                    col = mix(vec3(luma), col, uSaturation);
                    col.r += uWarmth * 0.15;
                    col.b -= uWarmth * 0.15;
                    col.g += uTint * 0.14;
                    if (uVhs > 0.01) {
                        col -= sin(uv.y * 280.0 + uTime * 8.0) * 0.06 * uVhs;
                    }
                    if (uVignette > 0.01) {
                        col *= smoothstep(0.95, 0.28, distance(uv, vec2(0.5)) * (1.0 + uVignette));
                    }
                    gl_FragColor = vec4(clamp(col * uAlpha, 0.0, 1.0), 1.0);
                }
            """
        }
    }
}
