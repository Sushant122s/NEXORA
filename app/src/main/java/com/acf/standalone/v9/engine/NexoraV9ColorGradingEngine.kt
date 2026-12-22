package com.acf.standalone.v9.engine

data class V9HslAdjust(val hue: Float = 0f, val saturation: Float = 0f, val luminance: Float = 0f)
data class V9ColorWheel(val r: Float = 0f, val g: Float = 0f, val b: Float = 0f, val master: Float = 0f)
enum class V9ColorStandard { SDR_REC709, HDR_REC2020, DCI_P3 }

data class V9AdvancedColorGradeSpec(
    val hslRed: V9HslAdjust = V9HslAdjust(),
    val hslGreen: V9HslAdjust = V9HslAdjust(),
    val hslBlue: V9HslAdjust = V9HslAdjust(),
    val lift: V9ColorWheel = V9ColorWheel(),
    val gamma: V9ColorWheel = V9ColorWheel(),
    val gain: V9ColorWheel = V9ColorWheel(),
    val masterCurvePoints: List<Pair<Float, Float>> = listOf(0f to 0f, 1f to 1f),
    val redCurvePoints: List<Pair<Float, Float>> = listOf(0f to 0f, 1f to 1f),
    val greenCurvePoints: List<Pair<Float, Float>> = listOf(0f to 0f, 1f to 1f),
    val blueCurvePoints: List<Pair<Float, Float>> = listOf(0f to 0f, 1f to 1f),
    val skinToneProtection: Float = 0f,
    val fade: Float = 0f,
    val sharpen: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f,
    val lutPath: String? = null,
    val lutIntensity: Float = 1f,
    val presetId: String = "none",
    val colorStandard: V9ColorStandard = V9ColorStandard.SDR_REC709,
    val whiteBalanceTemp: Float = 0f
)
