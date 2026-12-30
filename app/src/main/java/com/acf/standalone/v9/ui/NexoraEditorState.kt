package com.acf.standalone.v9.ui

import android.net.Uri
import java.util.UUID

enum class TransitionType(val label: String) {
    NONE("None"),
    BLACK_FADE("Black Fade"),
    WHITE_FLASH("White Flash"),
    ZOOM_IN("Zoom In"),
    SLIDE_LEFT("Slide Left"),
    SHAKE("Shake"),
    GLITCH("Glitch")
}

data class ClipTransition(
    val type: TransitionType = TransitionType.NONE,
    val durationMs: Long = 500L
)

enum class KeyframeEasing(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In-Out"),
    BEZIER_SMOOTH("Smooth Bezier"),
    BOUNCE_OUT("Bounce Out")
}

data class ClipKeyframe(
    val timeMs: Long,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val easing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT
)

enum class FilterPreset(val label: String) {
    NONE("None"),
    CINEMA("Cinema"),
    WARM("Warm"),
    COOL("Cool"),
    VIVID("Vivid"),
    NOIR("Noir"),
    FADE("Fade"),
    GOLDEN("Golden"),
    MOODY("Moody"),
    CYBER("Cyber")
}

data class ColorAdjustState(
    val brightness: Float = 0f,   // -1f .. 1f
    val contrast: Float = 0f,     // -1f .. 1f
    val saturation: Float = 0f,   // -1f .. 1f
    val warmth: Float = 0f,       // -1f .. 1f
    val vignette: Float = 0f,     // 0f .. 1f
    val clarity: Float = 0f,      // 0f .. 1f
    val autoEnhance: Boolean = false,
    val lutPath: String = "",
    val lutIntensity: Float = 1f
)

enum class CanvasBgMode(val label: String) {
    BLACK("Black"),
    COLOR("Color"),
    GRADIENT("Gradient"),
    BLUR("Blur")
}

data class CanvasBackgroundState(
    val mode: CanvasBgMode = CanvasBgMode.BLACK,
    val colorArgb: Long = 0xFF000000,
    val gradientIndex: Int = 0,
    val blurIntensity: Float = 0.65f
)

data class EditorClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val label: String,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val muted: Boolean = false,
    val opacity: Float = 1f,
    val rotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val locked: Boolean = false,
    val disabled: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val freezeAtMs: Long = 0L,
    val freezeDurationMs: Long = 3000L,
    val isImage: Boolean = false,
    val mimeType: String = "",
    val keyframes: List<ClipKeyframe> = emptyList(),
    val filter: FilterPreset = FilterPreset.NONE,
    val filterIntensity: Float = 0.7f,
    val adjust: ColorAdjustState = ColorAdjustState(),
    val outTransition: ClipTransition = ClipTransition(),
    val isGap: Boolean = false,
    val groupId: String? = null,
    val colorTag: Int = 0,
    val linkedAudioId: String? = null
) {
    val sourceSpanMs: Long
        get() = if (isFreezeFrame) freezeDurationMs else (trimEndMs - trimStartMs).coerceAtLeast(200L)

    val timelineDurationMs: Long
        get() = if (isFreezeFrame) freezeDurationMs
        else (sourceSpanMs / speed.coerceIn(0.25f, 4f)).toLong().coerceAtLeast(200L)
}

enum class AudioTrackKind(val badge: String) {
    MUSIC("Music"),
    EXTRACTED("Extracted"),
    VOICEOVER("Voice")
}

data class EditorAudioClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val label: String,
    val kind: AudioTrackKind = AudioTrackKind.MUSIC,
    val startTimelineMs: Long = 0L,
    val sourceDurationMs: Long = 10000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val speed: Float = 1f,
    val muted: Boolean = false,
    val loop: Boolean = false,
    val linkedVideoClipId: String? = null,
    val beatMarkersMs: List<Long> = emptyList()
) {
    val sourceSpanMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(200L)

    val timelineDurationMs: Long
        get() = (sourceSpanMs / speed.coerceIn(0.5f, 2f)).toLong().coerceAtLeast(200L)

    val endTimelineMs: Long
        get() = startTimelineMs + timelineDurationMs
}

enum class TextAnimType(val label: String) {
    NONE("None"),
    FADE("Fade"),
    POP("Pop"),
    SLIDE_UP("Slide Up"),
    TYPEWRITER("Typewriter"),
    BOUNCE("Bounce")
}

data class EditorTextItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "NEXORA",
    val startTimelineMs: Long = 0L,
    val durationMs: Long = 3000L,
    val xNorm: Float = 0f,
    val yNorm: Float = 0.25f,
    val fontSizeSp: Float = 22f,
    val colorArgb: Long = 0xFFFFFFFF,
    val bgColorArgb: Long = 0x99000000,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val animation: TextAnimType = TextAnimType.FADE,
    val opacity: Float = 1f,
    val rotationDeg: Float = 0f
) {
    val endTimelineMs: Long get() = startTimelineMs + durationMs
}

enum class EffectPreset(val label: String, val icon: String) {
    SHAKE("Shake", "📳"),
    GLITCH("Glitch", "⚡"),
    VHS_RETRO("VHS Retro", "📼"),
    NEON_GLOW("Neon Glow", "🌈"),
    VIGNETTE("Vignette", "🌑"),
    BLUR_SOFT("Soft Blur", "🌫️"),
    FLASH_PULSE("Flash", "✨"),
    CINEMA_BARS("Cinema", "🎬"),
    SEPIA_FILM("Sepia", "🎞️"),
    COOL_CYBER("Cyber", "💠")
}

data class EditorEffectItem(
    val id: String = UUID.randomUUID().toString(),
    val preset: EffectPreset = EffectPreset.SHAKE,
    val startTimelineMs: Long = 0L,
    val durationMs: Long = 3000L,
    val intensity: Float = 0.65f,
    val targetObject: String = "Main video",
    val layerIndex: Int = 0
) {
    val endTimelineMs: Long get() = startTimelineMs + durationMs
}

enum class OverlayBlendMode(val label: String) {
    NORMAL("Normal"),
    SCREEN("Screen"),
    MULTIPLY("Multiply"),
    OVERLAY("Overlay"),
    LIGHTEN("Lighten"),
    DARKEN("Darken")
}

data class EditorOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val label: String,
    val isImage: Boolean = true,
    val startTimelineMs: Long = 0L,
    val durationMs: Long = 3500L,
    val xNorm: Float = 0f,
    val yNorm: Float = -0.15f,
    val scale: Float = 0.45f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val blendMode: OverlayBlendMode = OverlayBlendMode.NORMAL,
    val rowIndex: Int = 0,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val muted: Boolean = true,
    val volume: Float = 1f,
    val visible: Boolean = true
) {
    val endTimelineMs: Long get() = startTimelineMs + durationMs
}

data class TimelineMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val label: String
)

enum class PreviewAspect(val label: String, val ratio: Float?) {
    ORIGINAL("Original", null),
    PORTRAIT_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    SQUARE_1_1("1:1", 1f),
    SOCIAL_4_5("4:5", 4f / 5f)
}

enum class ToolbarMode {
    MAIN, AUDIO_TOOLS, TEXT_TOOLS, EFFECT_TOOLS, OVERLAY_TOOLS
}

enum class EditorSubSheet {
    NONE,
    VOLUME,
    SPEED,
    OPACITY,
    RATIO,
    EXPORT_RES,
    AUDIO_VOLUME,
    AUDIO_FADE,
    AUDIO_SPEED,
    AUDIO_BEATS,
    VOICEOVER_RECORD,
    MARKERS,
    TEXT_EDITOR,
    TEXT_STYLE,
    TEXT_ANIM,
    EFFECT_PICKER,
    EFFECT_ADJUST,
    OVERLAY_SPLICE,
    OVERLAY_OPACITY,
    TRANSITION_PICKER,
    FILTERS_ADJUST,
    BACKGROUND,
    KEYFRAME_CURVE
}

data class EditorSnapshot(
    val clips: List<EditorClip>,
    val audioClips: List<EditorAudioClip>,
    val textItems: List<EditorTextItem>,
    val effectItems: List<EditorEffectItem>,
    val overlayItems: List<EditorOverlayItem>,
    val markers: List<TimelineMarker>,
    val selectedClipId: String?,
    val selectedAudioClipId: String?,
    val selectedTextId: String?,
    val selectedEffectId: String?,
    val selectedOverlayId: String?,
    val mainTrackMuted: Boolean,
    val audioTrackMuted: Boolean,
    val audioTrackSolo: Boolean,
    val aspect: PreviewAspect,
    val canvasBg: CanvasBackgroundState,
    val proFxByClipId: Map<String, String> = emptyMap()
)

class NexoraEditorHistory(private val maxSteps: Int = 50) {
    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun push(snapshot: EditorSnapshot) {
        undoStack.addLast(snapshot)
        if (undoStack.size > maxSteps) undoStack.removeFirst()
        redoStack.clear()
    }

    fun undo(current: EditorSnapshot): EditorSnapshot? {
        if (undoStack.isEmpty()) return null
        redoStack.addLast(current)
        return undoStack.removeLast()
    }

    fun redo(current: EditorSnapshot): EditorSnapshot? {
        if (redoStack.isEmpty()) return null
        undoStack.addLast(current)
        return redoStack.removeLast()
    }
}

fun formatTimecode(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
}
