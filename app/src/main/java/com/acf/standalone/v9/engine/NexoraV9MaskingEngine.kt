package com.acf.standalone.v9.engine

import java.util.UUID

enum class V9AdvMaskType {
    LINEAR, CIRCLE, RECTANGLE, MIRROR, HORIZONTAL, VERTICAL, CUSTOM, FREEHAND
}

enum class V9MaskBlendMode {
    ADD, SUBTRACT, INTERSECT, INVERT
}

data class V9MaskLayer(
    val id: String = UUID.randomUUID().toString(),
    val type: V9AdvMaskType = V9AdvMaskType.CIRCLE,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val width: Float = 0.5f,
    val height: Float = 0.5f,
    val rotationDeg: Float = 0f,
    val feather: Float = 0.08f,
    val expansion: Float = 0f,
    val inverted: Boolean = false,
    val blendMode: V9MaskBlendMode = V9MaskBlendMode.ADD,
    val trackingEnabled: Boolean = false,
    val freehandPoints: List<Pair<Float, Float>> = emptyList()
) {
    fun sanitized(): V9MaskLayer = copy(
        centerX = centerX.coerceIn(0f, 1f),
        centerY = centerY.coerceIn(0f, 1f),
        width = width.coerceIn(0.02f, 2f),
        height = height.coerceIn(0.02f, 2f),
        rotationDeg = ((rotationDeg % 360f) + 360f) % 360f,
        feather = feather.coerceIn(0f, 1f),
        expansion = expansion.coerceIn(-0.5f, 0.5f)
    )
}

class NexoraV9MaskStack {
    private val masks = mutableListOf<V9MaskLayer>()

    fun getAll(): List<V9MaskLayer> = masks.toList()

    fun addMask(mask: V9MaskLayer): V9MaskLayer {
        val clean = mask.sanitized()
        masks.add(clean)
        return clean
    }

    fun updateMask(id: String, updater: (V9MaskLayer) -> V9MaskLayer): Boolean {
        val idx = masks.indexOfFirst { it.id == id }
        if (idx < 0) return false
        masks[idx] = updater(masks[idx]).sanitized()
        return true
    }

    fun toggleInvert(id: String): Boolean = updateMask(id) { it.copy(inverted = !it.inverted) }

    fun removeMask(id: String): Boolean = masks.removeAll { it.id == id }

    fun clear() { masks.clear() }
}
