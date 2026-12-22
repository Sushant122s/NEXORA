package com.acf.standalone.v9.engine

import java.util.Locale
import java.util.UUID

enum class V9FxCategory {
    VIDEO, BODY, FACE, LENS, TRENDING, NATURE, CINEMATIC, BASIC, CREATIVE
}

data class V9FxDefinition(
    val id: String,
    val label: String,
    val category: V9FxCategory
)

data class V9AppliedEffect(
    val instanceId: String = UUID.randomUUID().toString(),
    val effectId: String,
    val label: String,
    val startMs: Long = 0L,
    val durationMs: Long = 2000L,
    val intensity: Float = 0.6f,
    val favorite: Boolean = false
)

object V9EffectsCatalog {
    val ALL: List<V9FxDefinition> = listOf(
        // 10.1 Basic
        V9FxDefinition("blur", "Blur", V9FxCategory.BASIC),
        V9FxDefinition("gaussian_blur", "Gaussian Blur", V9FxCategory.BASIC),
        V9FxDefinition("motion_blur", "Motion Blur", V9FxCategory.BASIC),
        V9FxDefinition("directional_blur", "Directional Blur", V9FxCategory.BASIC),
        V9FxDefinition("zoom_blur", "Zoom Blur", V9FxCategory.LENS),
        V9FxDefinition("radial_blur", "Radial Blur", V9FxCategory.LENS),
        V9FxDefinition("glow", "Glow", V9FxCategory.CINEMATIC),
        V9FxDefinition("shadow", "Shadow", V9FxCategory.BASIC),
        V9FxDefinition("light_leak", "Light Leak", V9FxCategory.CINEMATIC),
        V9FxDefinition("lens_flare", "Lens Flare", V9FxCategory.LENS),
        V9FxDefinition("grain", "Grain", V9FxCategory.CINEMATIC),
        V9FxDefinition("noise", "Noise", V9FxCategory.BASIC),
        V9FxDefinition("sharpen", "Sharpen", V9FxCategory.BASIC),
        V9FxDefinition("vignette", "Vignette", V9FxCategory.CINEMATIC),
        V9FxDefinition("distortion", "Distortion", V9FxCategory.LENS),
        // 10.2 Creative
        V9FxDefinition("glitch", "Glitch", V9FxCategory.TRENDING),
        V9FxDefinition("rgb_split", "RGB Split", V9FxCategory.TRENDING),
        V9FxDefinition("chromatic_aberration", "Chromatic Aberration", V9FxCategory.LENS),
        V9FxDefinition("vhs", "VHS", V9FxCategory.CREATIVE),
        V9FxDefinition("retro", "Retro", V9FxCategory.CREATIVE),
        V9FxDefinition("film_burn", "Film Burn", V9FxCategory.CINEMATIC),
        V9FxDefinition("flash", "Flash", V9FxCategory.TRENDING),
        V9FxDefinition("shake", "Shake", V9FxCategory.TRENDING),
        V9FxDefinition("camera_shake", "Camera Shake", V9FxCategory.VIDEO),
        V9FxDefinition("shake_zoom", "Shake Zoom", V9FxCategory.TRENDING),
        V9FxDefinition("pulse", "Pulse", V9FxCategory.CREATIVE),
        V9FxDefinition("strobe", "Strobe", V9FxCategory.CREATIVE),
        V9FxDefinition("neon", "Neon", V9FxCategory.BODY),
        V9FxDefinition("outline", "Outline", V9FxCategory.BODY),
        V9FxDefinition("cartoon", "Cartoon", V9FxCategory.FACE),
        V9FxDefinition("sketch", "Sketch", V9FxCategory.CREATIVE),
        V9FxDefinition("pixelation", "Pixelation", V9FxCategory.CREATIVE),
        V9FxDefinition("mosaic", "Mosaic", V9FxCategory.CREATIVE),
        V9FxDefinition("halftone", "Halftone", V9FxCategory.CREATIVE)
    )

    fun search(query: String = "", category: V9FxCategory? = null): List<V9FxDefinition> {
        val q = query.trim().lowercase(Locale.US)
        return ALL.filter { fx ->
            (category == null || fx.category == category) &&
                (q.isEmpty() || fx.label.lowercase(Locale.US).contains(q) || fx.id.contains(q))
        }
    }
}

class NexoraV9EffectsStack {
    private val stack = mutableListOf<V9AppliedEffect>()
    private val favorites = mutableSetOf<String>()
    private var copiedEffect: V9AppliedEffect? = null

    fun getAll(): List<V9AppliedEffect> = stack.toList()
    fun add(effect: V9AppliedEffect): V9AppliedEffect {
        val clean = effect.copy(intensity = effect.intensity.coerceIn(0f, 1f))
        stack.add(clean)
        return clean
    }
    fun updateIntensity(instanceId: String, intensity: Float): Boolean {
        val idx = stack.indexOfFirst { it.instanceId == instanceId }
        if (idx < 0) return false
        stack[idx] = stack[idx].copy(intensity = intensity.coerceIn(0f, 1f))
        return true
    }
    fun updateDuration(instanceId: String, startMs: Long, durationMs: Long): Boolean {
        val idx = stack.indexOfFirst { it.instanceId == instanceId }
        if (idx < 0) return false
        stack[idx] = stack[idx].copy(startMs = startMs.coerceAtLeast(0L), durationMs = durationMs.coerceAtLeast(100L))
        return true
    }
    fun remove(instanceId: String): Boolean = stack.removeAll { it.instanceId == instanceId }
    fun copyEffect(instanceId: String): Boolean {
        copiedEffect = stack.firstOrNull { it.instanceId == instanceId }
        return copiedEffect != null
    }
    fun pasteAt(startMs: Long): V9AppliedEffect? {
        val src = copiedEffect ?: return null
        return add(src.copy(instanceId = UUID.randomUUID().toString(), startMs = startMs.coerceAtLeast(0L)))
    }
    fun toggleFavorite(effectId: String): Boolean {
        return if (effectId in favorites) { favorites.remove(effectId); false } else { favorites.add(effectId); true }
    }
    fun isFavorite(effectId: String): Boolean = effectId in favorites
}
