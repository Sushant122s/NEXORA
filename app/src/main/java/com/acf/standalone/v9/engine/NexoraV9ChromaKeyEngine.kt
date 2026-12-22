package com.acf.standalone.v9.engine

enum class V9ChromaBgMode { TRANSPARENT, COLOR, IMAGE, VIDEO }

data class V9ChromaKeySpec(
    val enabled: Boolean = false,
    val keyColorHex: String = "#00FF00", // Green default; use #0000FF for Blue screen
    val intensity: Float = 0.45f,
    val shadowAdjustment: Float = 0.1f,
    val edgeFeather: Float = 0.15f,
    val spillRemoval: Float = 0.3f,
    val edgeCleanup: Float = 0.2f,
    val backgroundMode: V9ChromaBgMode = V9ChromaBgMode.TRANSPARENT,
    val backgroundColorHex: String = "#000000",
    val backgroundMediaUri: String? = null
) {
    fun sanitized(): V9ChromaKeySpec = copy(
        intensity = intensity.coerceIn(0f, 1f),
        shadowAdjustment = shadowAdjustment.coerceIn(0f, 1f),
        edgeFeather = edgeFeather.coerceIn(0f, 1f),
        spillRemoval = spillRemoval.coerceIn(0f, 1f),
        edgeCleanup = edgeCleanup.coerceIn(0f, 1f)
    )

    companion object {
        fun greenScreenPreset(): V9ChromaKeySpec =
            V9ChromaKeySpec(enabled = true, keyColorHex = "#00FF00", intensity = 0.45f, spillRemoval = 0.35f)

        fun blueScreenPreset(): V9ChromaKeySpec =
            V9ChromaKeySpec(enabled = true, keyColorHex = "#0000FF", intensity = 0.45f, spillRemoval = 0.35f)
    }
}
