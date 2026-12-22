package com.acf.standalone.v9.engine

data class V9BasicColorSpec(
    val exposure: Float = 0f,     // -2f..2f
    val brightness: Float = 0f,   // -1f..1f
    val contrast: Float = 1f,     // 0.1f..2f
    val saturation: Float = 1f,   // 0f..2f
    val temperature: Float = 0f,  // -1f..1f
    val tint: Float = 0f,         // -1f..1f
    val highlights: Float = 0f,   // -1f..1f
    val whites: Float = 0f,       // -1f..1f
    val blacks: Float = 0f        // -1f..1f
) {
    fun sanitized(): V9BasicColorSpec = copy(
        exposure = exposure.coerceIn(-2f, 2f),
        brightness = brightness.coerceIn(-1f, 1f),
        contrast = contrast.coerceIn(0.1f, 2f),
        saturation = saturation.coerceIn(0f, 2f),
        temperature = temperature.coerceIn(-1f, 1f),
        tint = tint.coerceIn(-1f, 1f),
        highlights = highlights.coerceIn(-1f, 1f),
        whites = whites.coerceIn(-1f, 1f),
        blacks = blacks.coerceIn(-1f, 1f)
    )

    fun isNeutral(): Boolean =
        exposure == 0f && brightness == 0f && contrast == 1f && saturation == 1f &&
            temperature == 0f && tint == 0f && highlights == 0f && whites == 0f && blacks == 0f
}
