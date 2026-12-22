package com.acf.standalone.v9.ui

/**
 * NEXORA V9 — Modular CapCut-style tools catalog
 * Keeps all Filter presets, Transitions, Animations, Canvas Ratios, and FX clean.
 */
enum class CapCutTool(val label: String) {
    EDIT("Edit"),
    AUDIO("Audio"),
    TEXT("Text"),
    EFFECTS("Effects"),
    FILTERS("Filters"),
    ADJUST("Adjust"),
    TRANSITION("Transition"),
    ANIMATION("Animation"),
    SPEED("Speed"),
    OVERLAY("Overlay"),
    KEYING("Keying"),
    CANVAS("Canvas")
}

data class V9FilterPreset(
    val name: String,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val rgbSplit: Float = 0f,
    val vhsAmount: Float = 0f,
    val vignette: Float = 0f
)

data class V9TransitionItem(
    val id: String,
    val name: String,
    val defaultDurationMs: Long = 500L
)

data class V9AnimationItem(
    val id: String,
    val name: String,
    val category: String // IN, OUT, COMBO
)

object NexoraV9Catalog {
    val filterPresets = listOf(
        V9FilterPreset("Original", 0f, 1f, 1f, 0f, 0f, 0f, 0f),
        V9FilterPreset("Teal & Orange", 0.02f, 1.25f, 1.2f, 0.35f, 0f, 0f, 0.2f),
        V9FilterPreset("B&W Noir", -0.04f, 1.45f, 0f, 0f, 0f, 0f, 0.45f),
        V9FilterPreset("Kodak Warm", 0.03f, 1.15f, 1.12f, 0.5f, 0f, 0.08f, 0.22f),
        V9FilterPreset("Cyber Glitch", 0f, 1.2f, 1.35f, -0.25f, 0.022f, 0.45f, 0.3f),
        V9FilterPreset("Midnight Blue", -0.05f, 1.2f, 1.1f, -0.55f, 0f, 0f, 0.35f),
        V9FilterPreset("Vintage VHS", 0.02f, 1.05f, 0.8f, 0.2f, 0.008f, 0.7f, 0.4f),
        V9FilterPreset("Vivid Pop", 0.04f, 1.3f, 1.45f, 0.05f, 0f, 0f, 0.1f)
    )

    val transitions = listOf(
        V9TransitionItem("none", "None", 0L),
        V9TransitionItem("fade", "Fade Black", 500L),
        V9TransitionItem("dissolve", "Mix / Dissolve", 600L),
        V9TransitionItem("slide_left", "Slide Left", 450L),
        V9TransitionItem("slide_right", "Slide Right", 450L),
        V9TransitionItem("zoom_in", "Zoom In", 400L),
        V9TransitionItem("flash", "White Flash", 300L),
        V9TransitionItem("glitch", "RGB Glitch", 350L)
    )

    val animations = listOf(
        V9AnimationItem("none", "None", "COMBO"),
        V9AnimationItem("fade_in", "Fade In", "IN"),
        V9AnimationItem("pop_in", "Pop In", "IN"),
        V9AnimationItem("slide_up", "Slide Up", "IN"),
        V9AnimationItem("fade_out", "Fade Out", "OUT"),
        V9AnimationItem("zoom_out", "Zoom Out", "OUT"),
        V9AnimationItem("ken_burns", "Slow Zoom", "COMBO"),
        V9AnimationItem("shake", "Beat Shake", "COMBO")
    )

    val canvasRatios = listOf("Original", "9:16", "16:9", "1:1", "4:5")
}
