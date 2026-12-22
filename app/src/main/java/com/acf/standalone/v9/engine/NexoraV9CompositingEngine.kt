package com.acf.standalone.v9.engine

import java.util.UUID

enum class V9AdvBlendMode {
    NORMAL, MULTIPLY, SCREEN, OVERLAY, SOFT_LIGHT, HARD_LIGHT, DARKEN, LIGHTEN, DIFFERENCE, ADD
}

enum class V9StickerKind { STATIC, ANIMATED, EMOJI, GIF, AI, CUSTOM_PNG }

data class V9StickerOverlay(
    val id: String = UUID.randomUUID().toString(),
    val kind: V9StickerKind,
    val sourceUri: String,
    val startMs: Long = 0L,
    val durationMs: Long = 2000L,
    val positionX: Float = 0f,
    val positionY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val trackingEnabled: Boolean = false
)

data class V9PipLayerSpec(
    val id: String = UUID.randomUUID().toString(),
    val sourceUri: String,
    val isVideo: Boolean = true,
    val startMs: Long = 0L,
    val endMs: Long = 5000L,
    val positionX: Float = 0f,
    val positionY: Float = 0f,
    val scale: Float = 0.42f,
    val rotationDeg: Float = 0f,
    val cornerRadiusDp: Float = 8f,
    val borderWidthDp: Float = 0f,
    val shadowEnabled: Boolean = false,
    val opacity: Float = 1f,
    val muted: Boolean = true,
    val blendMode: V9AdvBlendMode = V9AdvBlendMode.NORMAL,
    val chromaKey: V9ChromaKeySpec = V9ChromaKeySpec(),
    val layerOrder: Int = 0
)
