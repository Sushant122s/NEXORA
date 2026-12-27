package com.acf.standalone.v9.engine

/**
 * Pure-JVM 4x5 RGBA ColorMatrix builder translating ALL 20-channel FX shader parameters
 * (brightness, exposure, contrast, saturation, warmth, tint, invertXray) into a consistent
 * color filter usable by Compose Image, API 31+ TextureView RenderEffect, and preset thumbnails.
 */
object NexoraLiveFxColorMatrix {

    fun identity(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    fun buildMatrix(fx: ResolvedFxShaderParams?): FloatArray {
        if (fx == null || fx.fxId == "fx_reset") return identity()

        val c = fx.contrast.coerceIn(0.2f, 2.5f)
        val s = fx.saturation.coerceIn(0f, 2.5f)
        val expGain = (1f + fx.exposure * 0.65f).coerceIn(0.35f, 1.95f)
        val brightOffset = (fx.brightness * 255f * 0.65f).coerceIn(-160f, 160f)
        val rWarm = (1f + fx.warmth * 0.22f).coerceIn(0.6f, 1.5f)
        val gTint = (1f + fx.tint * 0.20f).coerceIn(0.6f, 1.5f)
        val bWarm = (1f - fx.warmth * 0.22f).coerceIn(0.6f, 1.5f)

        // Saturation matrix (Rec.709 luma weights)
        val lumR = 0.2126f
        val lumG = 0.7152f
        val lumB = 0.0722f
        val invS = 1f - s

        var r0 = (invS * lumR + s) * c * expGain * rWarm
        var r1 = invS * lumG * c * expGain * rWarm
        var r2 = invS * lumB * c * expGain * rWarm
        var g0 = invS * lumR * c * expGain * gTint
        var g1 = (invS * lumG + s) * c * expGain * gTint
        var g2 = invS * lumB * c * expGain * gTint
        var b0 = invS * lumR * c * expGain * bWarm
        var b1 = invS * lumG * c * expGain * bWarm
        var b2 = (invS * lumB + s) * c * expGain * bWarm

        val contrastShift = 127.5f * (1f - c)
        var rOff = contrastShift + brightOffset
        var gOff = contrastShift + brightOffset
        var bOff = contrastShift + brightOffset

        if (fx.invertXray) {
            r0 = -r0; r1 = -r1; r2 = -r2; rOff = 255f - rOff
            g0 = -g0; g1 = -g1; g2 = -g2; gOff = 255f - gOff
            b0 = -b0; b1 = -b1; b2 = -b2; bOff = 255f - bOff
        }

        return floatArrayOf(
            r0, r1, r2, 0f, rOff,
            g0, g1, g2, 0f, gOff,
            b0, b1, b2, 0f, bOff,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun buildMatrixForPresetId(fxId: String): FloatArray =
        buildMatrix(NexoraProCatalogEngineBridge.resolveFxShaderParams(fxId))
}
