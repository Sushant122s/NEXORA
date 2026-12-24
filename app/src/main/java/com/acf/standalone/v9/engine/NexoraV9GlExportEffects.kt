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

@UnstableApi
class NexoraV9CompositeGlEffect(
    private val vignette: Float = 0f,
    private val rgbSplit: Float = 0f,
    private val sharpness: Float = 0f,
    private val chromaKey: Float = 0f,
    private val highlights: Float = 0f,
    private val shadows: Float = 0f,
    private val vhsAmount: Float = 0f,
    private val maskType: Int = 0,
    private val filmGrain: Float = 0f,
    private val dreamyGlow: Float = 0f,
    private val videoFadeSec: Float = 0f,
    private val totalDurationSec: Float = 0f,
    private val cinemaBars: Boolean = false,
    private val beatFlash: Boolean = false,
    private val proGradeId: Int = 0,
    private val filmScratches: Boolean = false,
    private val invertXray: Boolean = false,
    private val pixelate: Float = 0f,
    private val comicMode: Boolean = false,
    private val kaleidoscope: Boolean = false,
    private val shakeIntensity: Float = 0f,
    private val shakeStartSec: Float = 0f,
    private val shakeEndSec: Float = 0f,
    private val clipOpacity: Float = 1f,
    private val maskFeather: Float = 0.06f,
    private val maskSize: Float = 0.36f,
    private val maskRotation: Float = 0f,
    private val maskInvert: Boolean = false,
    private val maskCenterX: Float = 0.5f,
    private val maskCenterY: Float = 0.5f,
    private val chromaColorMode: Int = 0,
    private val chromaFeather: Float = 0.14f,
    private val chromaSpill: Float = 0.5f,
    private val whites: Float = 0f,
    private val blacks: Float = 0f,
    private val fade: Float = 0f,
    private val warmth: Float = 0f,
    private val tint: Float = 0f,
    private val exposure: Float = 0f
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return NexoraV9CompositeShaderProgram(
            useHdr = useHdr,
            vignette = vignette.coerceIn(0f, 1f),
            rgbSplit = rgbSplit.coerceIn(0f, 1f),
            sharpness = sharpness.coerceIn(0f, 1f),
            chromaKey = chromaKey.coerceIn(0f, 1f),
            highlights = highlights.coerceIn(-1f, 1f),
            shadows = shadows.coerceIn(-1f, 1f),
            vhsAmount = vhsAmount.coerceIn(0f, 1f),
            maskType = maskType.coerceIn(0, 5),
            filmGrain = filmGrain.coerceIn(0f, 1f),
            dreamyGlow = dreamyGlow.coerceIn(0f, 1f),
            videoFadeSec = videoFadeSec.coerceIn(0f, 3f),
            totalDurationSec = totalDurationSec.coerceAtLeast(0f),
            cinemaBars = cinemaBars,
            beatFlash = beatFlash,
            proGradeId = proGradeId.coerceIn(0, 6),
            filmScratches = filmScratches,
            invertXray = invertXray,
            pixelate = pixelate.coerceIn(0f, 1f),
            comicMode = comicMode,
            kaleidoscope = kaleidoscope,
            shakeIntensity = shakeIntensity.coerceIn(0f, 1.5f),
            shakeStartSec = shakeStartSec.coerceAtLeast(0f),
            shakeEndSec = shakeEndSec.coerceAtLeast(0f),
            clipOpacity = clipOpacity.coerceIn(0f, 1f),
            maskFeather = maskFeather.coerceIn(0.005f, 0.30f),
            maskSize = maskSize.coerceIn(0.08f, 0.90f),
            maskRotation = maskRotation,
            maskInvert = maskInvert,
            maskCenterX = maskCenterX.coerceIn(0f, 1f),
            maskCenterY = maskCenterY.coerceIn(0f, 1f),
            chromaColorMode = chromaColorMode.coerceIn(0, 3),
            chromaFeather = chromaFeather.coerceIn(0.02f, 0.45f),
            chromaSpill = chromaSpill.coerceIn(0f, 1f),
            whites = whites.coerceIn(-0.5f, 0.5f),
            blacks = blacks.coerceIn(-0.5f, 0.5f),
            fade = fade.coerceIn(0f, 1f),
            warmth = warmth.coerceIn(-1f, 1f),
            tint = tint.coerceIn(-1f, 1f),
            exposure = exposure.coerceIn(-2f, 2f)
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return vignette < 0.01f &&
            rgbSplit < 0.01f &&
            sharpness < 0.01f &&
            chromaKey < 0.01f &&
            kotlin.math.abs(highlights) < 0.01f &&
            kotlin.math.abs(shadows) < 0.01f &&
            vhsAmount < 0.01f &&
            maskType == 0 &&
            filmGrain < 0.01f &&
            dreamyGlow < 0.01f &&
            videoFadeSec < 0.01f &&
            !cinemaBars &&
            !beatFlash &&
            proGradeId == 0 &&
            !filmScratches &&
            !invertXray &&
            pixelate < 0.01f &&
            !comicMode &&
            !kaleidoscope &&
            shakeIntensity < 0.01f &&
            clipOpacity > 0.99f &&
            kotlin.math.abs(whites) < 0.01f &&
            kotlin.math.abs(blacks) < 0.01f &&
            fade < 0.01f &&
            kotlin.math.abs(warmth) < 0.01f &&
            kotlin.math.abs(tint) < 0.01f &&
            kotlin.math.abs(exposure) < 0.01f
    }
}

@UnstableApi
private class NexoraV9CompositeShaderProgram(
    useHdr: Boolean,
    private val vignette: Float,
    private val rgbSplit: Float,
    private val sharpness: Float,
    private val chromaKey: Float,
    private val highlights: Float,
    private val shadows: Float,
    private val vhsAmount: Float,
    private val maskType: Int,
    private val filmGrain: Float,
    private val dreamyGlow: Float,
    private val videoFadeSec: Float,
    private val totalDurationSec: Float,
    private val cinemaBars: Boolean,
    private val beatFlash: Boolean,
    private val proGradeId: Int,
    private val filmScratches: Boolean,
    private val invertXray: Boolean,
    private val pixelate: Float,
    private val comicMode: Boolean,
    private val kaleidoscope: Boolean,
    private val shakeIntensity: Float,
    private val shakeStartSec: Float,
    private val shakeEndSec: Float,
    private val clipOpacity: Float,
    private val maskFeather: Float,
    private val maskSize: Float,
    private val maskRotation: Float,
    private val maskInvert: Boolean,
    private val maskCenterX: Float,
    private val maskCenterY: Float,
    private val chromaColorMode: Int,
    private val chromaFeather: Float,
    private val chromaSpill: Float,
    private val whites: Float,
    private val blacks: Float,
    private val fade: Float,
    private val warmth: Float,
    private val tint: Float,
    private val exposure: Float
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    private var glProgram: GlProgram? = null
    private var texelW = 1f / 1080f
    private var texelH = 1f / 1920f

    init {
        val vertexShader = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vec2 ndc = aFramePosition.xy;
                vTexSamplingCoord = ndc * 0.5 + 0.5;
            }
        """.trimIndent()

        val fragmentShader = """
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexelSize;
            uniform float uVignette;
            uniform float uRgbSplit;
            uniform float uSharpness;
            uniform float uChromaKey;
            uniform float uHighlights;
            uniform float uShadows;
            uniform float uVhsAmount;
            uniform float uTimeSec;
            uniform float uMaskType;
            uniform float uFilmGrain;
            uniform float uDreamyGlow;
            uniform float uVideoFadeSec;
            uniform float uTotalDurSec;
            uniform float uCinemaBars;
            uniform float uBeatFlash;
            uniform float uProGradeId;
            uniform float uFilmScratches;
            uniform float uInvertXray;
            uniform float uPixelate;
            uniform float uComicMode;
            uniform float uKaleidoscope;
            uniform float uShakeIntensity;
            uniform float uShakeStartSec;
            uniform float uShakeEndSec;
            uniform float uClipOpacity;
            uniform float uMaskFeather;
            uniform float uMaskSize;
            uniform float uMaskRotation;
            uniform float uMaskInvert;
            uniform float uMaskCenterX;
            uniform float uMaskCenterY;
            uniform float uChromaColorMode;
            uniform float uChromaFeather;
            uniform float uChromaSpill;
            uniform float uWhites;
            uniform float uBlacks;
            uniform float uFade;
            uniform float uWarmth;
            uniform float uTint;
            uniform float uExposure;
            varying vec2 vTexSamplingCoord;

            void main() {
                vec2 rawUv = vTexSamplingCoord;
                vec2 uv = rawUv;
                // 0a. Timed Camera Shake FX
                if (uShakeIntensity > 0.01 && uTimeSec >= uShakeStartSec && uTimeSec <= uShakeEndSec) {
                    uv.x = clamp(uv.x + sin(uTimeSec * 55.0) * 0.022 * uShakeIntensity, 0.0, 1.0);
                    uv.y = clamp(uv.y + cos(uTimeSec * 48.0) * 0.016 * uShakeIntensity, 0.0, 1.0);
                }
                // 0. Kaleidoscope Mirror (Left-Right Symmetry)
                if (uKaleidoscope > 0.5) {
                    uv.x = 0.5 - abs(uv.x - 0.5);
                }
                // 0b. Pixelate / Mosaic Censorship
                if (uPixelate > 0.01) {
                    float cells = mix(240.0, 18.0, uPixelate);
                    uv = (floor(uv * cells) + 0.5) / cells;
                }
                vec4 col;

                // 1. RGB Split / Chromatic Aberration
                if (uRgbSplit > 0.005) {
                    float shift = uRgbSplit * 0.012;
                    float r = texture2D(uTexSampler, clamp(uv + vec2(shift, 0.0), 0.0, 1.0)).r;
                    vec4 c = texture2D(uTexSampler, uv);
                    float b = texture2D(uTexSampler, clamp(uv - vec2(shift, 0.0), 0.0, 1.0)).b;
                    col = vec4(r, c.g, b, c.a);
                } else {
                    col = texture2D(uTexSampler, uv);
                }

                // 2. Unsharp mask (Sharpness)
                if (uSharpness > 0.005) {
                    vec3 top = texture2D(uTexSampler, clamp(uv + vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 bot = texture2D(uTexSampler, clamp(uv - vec2(0.0, uTexelSize.y), 0.0, 1.0)).rgb;
                    vec3 lft = texture2D(uTexSampler, clamp(uv - vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
                    vec3 rgt = texture2D(uTexSampler, clamp(uv + vec2(uTexelSize.x, 0.0), 0.0, 1.0)).rgb;
                    vec3 sharp = col.rgb * (1.0 + 4.0 * uSharpness * 0.4) - (top + bot + lft + rgt) * (uSharpness * 0.4);
                    col.rgb = clamp(sharp, 0.0, 1.0);
                }

                // 3. Pro Chroma Key (0=Green, 1=Blue, 2=Red, 3=Dark)
                if (uChromaKey > 0.005) {
                    float keyDiff = 0.0;
                    if (uChromaColorMode < 0.5) {
                        keyDiff = col.g - max(col.r, col.b);
                    } else if (uChromaColorMode < 1.5) {
                        keyDiff = col.b - max(col.r, col.g);
                    } else if (uChromaColorMode < 2.5) {
                        keyDiff = col.r - max(col.g, col.b);
                    } else {
                        keyDiff = 1.0 - max(col.r, max(col.g, col.b));
                    }
                    float thresh = max(0.04, 0.45 - uChromaKey * 0.36);
                    float mask = smoothstep(thresh, thresh + max(0.02, uChromaFeather), keyDiff);
                    if (uChromaColorMode < 0.5) {
                        col.g = min(col.g, mix(col.g, max(col.r, col.b), mask * uChromaSpill));
                    } else if (uChromaColorMode < 1.5) {
                        col.b = min(col.b, mix(col.b, max(col.r, col.g), mask * uChromaSpill));
                    } else if (uChromaColorMode < 2.5) {
                        col.r = min(col.r, mix(col.r, max(col.g, col.b), mask * uChromaSpill));
                    }
                    col.rgb = mix(col.rgb, vec3(0.0), mask);
                }

                // 3B. Highlights, Shadows, Whites, Blacks & Matte Fade
                if (abs(uHighlights) > 0.01 || abs(uShadows) > 0.01 || abs(uWhites) > 0.01 || abs(uBlacks) > 0.01) {
                    float luma = dot(col.rgb, vec3(0.299, 0.587, 0.114));
                    float hiMask = smoothstep(0.45, 1.0, luma);
                    float shMask = 1.0 - smoothstep(0.0, 0.55, luma);
                    float wMask = smoothstep(0.65, 1.0, luma);
                    float bMask = 1.0 - smoothstep(0.0, 0.35, luma);
                    col.rgb += (uHighlights * 0.28 * hiMask) + (uShadows * 0.28 * shMask)
                             + (uWhites * 0.35 * wMask) + (uBlacks * 0.35 * bMask);
                    col.rgb = clamp(col.rgb, 0.0, 1.0);
                }
                if (abs(uExposure) > 0.005) {
                    col.rgb *= pow(2.0, uExposure);
                }
                if (abs(uWarmth) > 0.005 || abs(uTint) > 0.005) {
                    col.r += uWarmth * 0.15;
                    col.b -= uWarmth * 0.15;
                    col.g += uTint * 0.14;
                }
                col.rgb = clamp(col.rgb, 0.0, 1.0);
                if (uFade > 0.01) {
                    col.rgb = mix(col.rgb, vec3(0.16, 0.16, 0.18) + col.rgb * 0.80, clamp(uFade, 0.0, 1.0));
                }

                // 3C. VHS Scanlines & subtle chroma bleed
                if (uVhsAmount > 0.005) {
                    float scan = sin((uv.y * 420.0) + (uTimeSec * 12.0)) * 0.06 * uVhsAmount;
                    float shiftV = uVhsAmount * 0.004 * sin(uv.y * 80.0 + uTimeSec * 6.0);
                    float rV = texture2D(uTexSampler, clamp(uv + vec2(shiftV, 0.0), 0.0, 1.0)).r;
                    float bV = texture2D(uTexSampler, clamp(uv - vec2(shiftV, 0.0), 0.0, 1.0)).b;
                    col.r = mix(col.r, rV, 0.55 * uVhsAmount);
                    col.b = mix(col.b, bV, 0.55 * uVhsAmount);
                    col.rgb = clamp(col.rgb - scan, 0.0, 1.0);
                }

                // 4. Vignette
                if (uVignette > 0.005) {
                    vec2 centered = uv - 0.5;
                    float dist = length(centered);
                    float vig = smoothstep(0.85, 0.25, dist * (1.0 + uVignette * 0.9));
                    col.rgb *= mix(1.0, vig, uVignette);
                }

                // 5. NEXORA Pro Masking (0=Off, 1=Linear, 2=Mirror, 3=Circle, 4=Rect, 5=Heart)
                if (uMaskType > 0.5) {
                    vec2 mc = uv - vec2(uMaskCenterX, uMaskCenterY);
                    float mca = cos(uMaskRotation);
                    float msa = sin(uMaskRotation);
                    vec2 mr = vec2(mc.x * mca - mc.y * msa, mc.x * msa + mc.y * mca);
                    float mf = max(0.005, uMaskFeather);
                    float ms = clamp(uMaskSize, 0.08, 0.90);
                    float m = 1.0;
                    if (uMaskType < 1.5) {
                        m = smoothstep(-mf, mf, mr.y);
                    } else if (uMaskType < 2.5) {
                        m = 1.0 - smoothstep(ms * 0.5 - mf, ms * 0.5 + mf, abs(mr.y));
                    } else if (uMaskType < 3.5) {
                        m = 1.0 - smoothstep(ms - mf, ms + mf, length(mr));
                    } else if (uMaskType < 4.5) {
                        vec2 mq = abs(mr) - vec2(ms, ms);
                        float mrd = length(max(mq, 0.0)) + min(max(mq.x, mq.y), 0.0);
                        m = 1.0 - smoothstep(-mf, mf, mrd);
                    } else {
                        float sc = 1.0 / max(ms * 2.2, 0.25);
                        vec2 hp = vec2(mr.x, -mr.y) * sc;
                        float h = pow(hp.x * hp.x + hp.y * hp.y - 1.0, 3.0) - hp.x * hp.x * hp.y * hp.y * hp.y;
                        m = 1.0 - smoothstep(-mf * 2.0, mf * 2.0, h);
                    }
                    if (uMaskInvert > 0.5) {
                        m = 1.0 - m;
                    }
                    col.rgb *= m;
                }

                // 6. Pro Color Grade Presets (0=Normal, 1=Noir, 2=Sepia, 3=Cyberpunk, 4=Golden, 5=Vintage, 6=NightVision)
                if (uProGradeId > 0.5 && uProGradeId < 1.5) {
                    float g = dot(col.rgb, vec3(0.299, 0.587, 0.114));
                    g = clamp((g - 0.5) * 1.28 + 0.5, 0.0, 1.0);
                    col.rgb = vec3(g);
                } else if (uProGradeId >= 1.5 && uProGradeId < 2.5) {
                    float r = dot(col.rgb, vec3(0.393, 0.769, 0.189));
                    float g = dot(col.rgb, vec3(0.349, 0.686, 0.168));
                    float b = dot(col.rgb, vec3(0.272, 0.534, 0.131));
                    col.rgb = clamp(vec3(r, g, b), 0.0, 1.0);
                } else if (uProGradeId >= 2.5 && uProGradeId < 3.5) {
                    col.r = clamp(col.r * 1.15 + 0.04, 0.0, 1.0);
                    col.g = clamp(col.g * 0.92, 0.0, 1.0);
                    col.b = clamp(col.b * 1.32 + 0.06, 0.0, 1.0);
                } else if (uProGradeId >= 3.5 && uProGradeId < 4.5) {
                    col.r = clamp(col.r * 1.18 + 0.05, 0.0, 1.0);
                    col.g = clamp(col.g * 1.06 + 0.02, 0.0, 1.0);
                    col.b = clamp(col.b * 0.84, 0.0, 1.0);
                } else if (uProGradeId >= 4.5 && uProGradeId < 5.5) {
                    col.rgb = clamp(mix(col.rgb, vec3(0.55, 0.52, 0.46), 0.22) * 1.02 + 0.03, 0.0, 1.0);
                } else if (uProGradeId >= 5.5) {
                    float nv = dot(col.rgb, vec3(0.299, 0.587, 0.114));
                    nv = clamp(nv * 1.35 + 0.04, 0.0, 1.0);
                    float scan = 0.90 + 0.10 * sin(rawUv.y * 620.0);
                    col.rgb = clamp(vec3(nv * 0.22, nv * 1.15, nv * 0.36) * scan, 0.0, 1.0);
                }

                // 7. Dreamy Glow / Soft Bloom
                if (uDreamyGlow > 0.005) {
                    float l = dot(col.rgb, vec3(0.299, 0.587, 0.114));
                    float bloom = smoothstep(0.55, 1.0, l) * uDreamyGlow * 0.35;
                    col.rgb = clamp(col.rgb + bloom, 0.0, 1.0);
                }

                // 8. Animated Film Grain
                if (uFilmGrain > 0.005) {
                    float n = fract(sin(dot(uv * 320.0 + uTimeSec * 17.0, vec2(12.9898, 78.233))) * 43758.5453);
                    col.rgb = clamp(col.rgb + (n - 0.5) * 0.16 * uFilmGrain, 0.0, 1.0);
                }

                // 9. Beat Flash Pulse (every 1.0s)
                if (uBeatFlash > 0.5) {
                    float p = mod(uTimeSec, 1.0);
                    float flash = (1.0 - smoothstep(0.0, 0.14, p)) * 0.24;
                    col.rgb = clamp(col.rgb + flash, 0.0, 1.0);
                }

                // 9b. Halftone / Comic Contrast Boost
                if (uComicMode > 0.5) {
                    col.rgb = floor(col.rgb * 5.0 + 0.5) / 5.0;
                    float lumaC = dot(col.rgb, vec3(0.299, 0.587, 0.114));
                    vec2 grid = fract(rawUv * 110.0) - 0.5;
                    float dotMask = smoothstep(0.45, 0.15, length(grid));
                    float dotStrength = (1.0 - lumaC) * 0.28;
                    col.rgb *= (1.0 - dotStrength * dotMask);
                }

                // 9c. Invert / X-Ray Effect
                if (uInvertXray > 0.5) {
                    vec3 inv = vec3(1.0) - col.rgb;
                    float xL = dot(inv, vec3(0.299, 0.587, 0.114));
                    col.rgb = clamp(mix(inv, vec3(xL * 0.72, xL * 0.98, xL * 1.25), 0.35), 0.0, 1.0);
                }

                // 9d. Old Film Scratches & Dust
                if (uFilmScratches > 0.5) {
                    float tSeed = floor(uTimeSec * 12.0);
                    float sx = fract(sin(tSeed * 12.9898) * 43758.5453);
                    float scratch = smoothstep(0.0025, 0.0, abs(rawUv.x - sx)) * 0.55;
                    float sx2 = fract(sin((tSeed + 7.1) * 78.233) * 19341.123);
                    float scratch2 = smoothstep(0.0018, 0.0, abs(rawUv.x - sx2)) * 0.35;
                    float dustN = fract(sin(dot(floor(rawUv * 180.0) + tSeed, vec2(12.9898, 78.233))) * 43758.5453);
                    float dust = step(0.9965, dustN) * 0.65;
                    col.rgb = clamp(col.rgb + vec3(scratch + scratch2 - dust * 0.5), 0.0, 1.0);
                }

                // 10. Cinema 2.35:1 Letterbox Bars (use rawUv so bars stay crisp)
                if (uCinemaBars > 0.5) {
                    if (rawUv.y < 0.11 || rawUv.y > 0.89) {
                        col.rgb = vec3(0.0);
                    }
                }

                // 11. Video Fade In / Fade Out
                if (uVideoFadeSec > 0.01 && uTotalDurSec > 0.5) {
                    float fadeIn = clamp(uTimeSec / uVideoFadeSec, 0.0, 1.0);
                    float fadeOut = clamp((uTotalDurSec - uTimeSec) / uVideoFadeSec, 0.0, 1.0);
                    col.rgb *= min(fadeIn, fadeOut);
                }

                if (uClipOpacity < 0.99) {
                    col.rgb *= clamp(uClipOpacity, 0.0, 1.0);
                }
                gl_FragColor = col;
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
            throw VideoFrameProcessingException(e)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texelW = 1f / inputWidth.coerceAtLeast(1)
        texelH = 1f / inputHeight.coerceAtLeast(1)
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        val program = glProgram ?: return
        try {
            program.use()
            program.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            program.setFloatsUniform("uTexelSize", floatArrayOf(texelW, texelH))
            program.setFloatUniform("uVignette", vignette)
            program.setFloatUniform("uRgbSplit", rgbSplit)
            program.setFloatUniform("uSharpness", sharpness)
            program.setFloatUniform("uChromaKey", chromaKey)
            program.setFloatUniform("uHighlights", highlights)
            program.setFloatUniform("uShadows", shadows)
            program.setFloatUniform("uVhsAmount", vhsAmount)
            program.setFloatUniform("uTimeSec", (presentationTimeUs / 1_000_000f))
            program.setFloatUniform("uMaskType", maskType.toFloat())
            program.setFloatUniform("uFilmGrain", filmGrain)
            program.setFloatUniform("uDreamyGlow", dreamyGlow)
            program.setFloatUniform("uVideoFadeSec", videoFadeSec)
            program.setFloatUniform("uTotalDurSec", totalDurationSec)
            program.setFloatUniform("uCinemaBars", if (cinemaBars) 1f else 0f)
            program.setFloatUniform("uBeatFlash", if (beatFlash) 1f else 0f)
            program.setFloatUniform("uProGradeId", proGradeId.toFloat())
            program.setFloatUniform("uFilmScratches", if (filmScratches) 1f else 0f)
            program.setFloatUniform("uInvertXray", if (invertXray) 1f else 0f)
            program.setFloatUniform("uPixelate", pixelate)
            program.setFloatUniform("uComicMode", if (comicMode) 1f else 0f)
            program.setFloatUniform("uKaleidoscope", if (kaleidoscope) 1f else 0f)
            program.setFloatUniform("uShakeIntensity", shakeIntensity)
            program.setFloatUniform("uShakeStartSec", shakeStartSec)
            program.setFloatUniform("uShakeEndSec", shakeEndSec)
            program.setFloatUniform("uClipOpacity", clipOpacity)
            program.setFloatUniform("uMaskFeather", maskFeather)
            program.setFloatUniform("uMaskSize", maskSize)
            program.setFloatUniform("uMaskRotation", maskRotation * 0.017453292f)
            program.setFloatUniform("uMaskInvert", if (maskInvert) 1f else 0f)
            program.setFloatUniform("uMaskCenterX", maskCenterX)
            program.setFloatUniform("uMaskCenterY", maskCenterY)
            program.setFloatUniform("uChromaColorMode", chromaColorMode.toFloat())
            program.setFloatUniform("uChromaFeather", chromaFeather)
            program.setFloatUniform("uChromaSpill", chromaSpill)
            program.setFloatUniform("uWhites", whites)
            program.setFloatUniform("uBlacks", blacks)
            program.setFloatUniform("uFade", fade)
            program.setFloatUniform("uWarmth", warmth)
            program.setFloatUniform("uTint", tint)
            program.setFloatUniform("uExposure", exposure)
            program.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram?.delete()
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        glProgram = null
    }
}
