package com.acf.standalone.v9.engine

enum class V9TransitionCategory {
    BASIC, CAMERA, ZOOM, BLUR, SLIDE, SPIN, GLITCH, FLASH, LIGHT, MASK, THREE_D, DISTORTION, CINEMATIC
}

enum class V9TransitionDirection { LEFT, RIGHT, UP, DOWN, IN, OUT, CLOCKWISE, COUNTER_CLOCKWISE }

data class V9TransitionSpec(
    val id: String = "fade",
    val label: String = "Fade Black",
    val category: V9TransitionCategory = V9TransitionCategory.BASIC,
    val durationMs: Long = 500L,
    val position: Float = 0.5f, // 0f..1f across cut
    val intensity: Float = 1f,
    val speed: Float = 1f,
    val direction: V9TransitionDirection = V9TransitionDirection.LEFT
) {
    fun sanitized(): V9TransitionSpec = copy(
        durationMs = durationMs.coerceIn(100L, 3000L),
        position = position.coerceIn(0f, 1f),
        intensity = intensity.coerceIn(0f, 1f),
        speed = speed.coerceIn(0.2f, 4f)
    )
}

object V9TransitionPresets {
    val ALL: List<V9TransitionSpec> = listOf(
        V9TransitionSpec("none", "None", V9TransitionCategory.BASIC, 0L),
        V9TransitionSpec("fade", "Fade Black", V9TransitionCategory.BASIC, 500L),
        V9TransitionSpec("dissolve", "Mix", V9TransitionCategory.BASIC, 600L),
        V9TransitionSpec("camera_pan", "Camera Pan", V9TransitionCategory.CAMERA, 450L),
        V9TransitionSpec("zoom_in", "Zoom In", V9TransitionCategory.ZOOM, 450L, direction = V9TransitionDirection.IN),
        V9TransitionSpec("blur_wipe", "Blur Wipe", V9TransitionCategory.BLUR, 500L),
        V9TransitionSpec("slide_left", "Slide Left", V9TransitionCategory.SLIDE, 400L, direction = V9TransitionDirection.LEFT),
        V9TransitionSpec("spin", "Spin", V9TransitionCategory.SPIN, 500L, direction = V9TransitionDirection.CLOCKWISE),
        V9TransitionSpec("glitch", "Glitch", V9TransitionCategory.GLITCH, 350L),
        V9TransitionSpec("flash_white", "Flash", V9TransitionCategory.FLASH, 300L),
        V9TransitionSpec("light_sweep", "Light Sweep", V9TransitionCategory.LIGHT, 550L),
        V9TransitionSpec("mask_circle", "Mask Circle", V9TransitionCategory.MASK, 600L),
        V9TransitionSpec("flip_3d", "3D Flip", V9TransitionCategory.THREE_D, 550L),
        V9TransitionSpec("warp_zoom", "Warp Distortion", V9TransitionCategory.DISTORTION, 450L),
        V9TransitionSpec("cinema_wipe", "Cinematic Wipe", V9TransitionCategory.CINEMATIC, 700L)
    )
}

class NexoraV9TransitionManager {
    private val cutTransitions = mutableMapOf<String, V9TransitionSpec>()
    private var clipboard: V9TransitionSpec? = null

    fun setForCut(cutId: String, spec: V9TransitionSpec) {
        cutTransitions[cutId] = spec.sanitized()
    }

    fun getForCut(cutId: String): V9TransitionSpec? = cutTransitions[cutId]

    fun applyToAll(cutIds: List<String>, spec: V9TransitionSpec) {
        val clean = spec.sanitized()
        cutIds.forEach { cutTransitions[it] = clean }
    }

    fun copy(cutId: String): Boolean {
        clipboard = cutTransitions[cutId]
        return clipboard != null
    }

    fun pasteTo(cutId: String): Boolean {
        val c = clipboard ?: return false
        cutTransitions[cutId] = c
        return true
    }
}
