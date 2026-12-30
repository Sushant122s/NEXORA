package com.acf.standalone.v9.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Vignette
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import com.acf.standalone.v9.engine.NexoraV9AnimAndFxCatalog
import com.acf.standalone.v9.engine.V9ProFxPreset50
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Computes a power-of-two BitmapFactory inSampleSize to avoid full-resolution OOM decodes.
 */
internal fun calculateOverlayInSampleSize(rawWidth: Int, rawHeight: Int, maxSide: Int): Int {
    if (rawWidth <= 0 || rawHeight <= 0 || maxSide <= 0) return 1
    var sample = 1
    val largest = maxOf(rawWidth, rawHeight)
    while (largest / sample > maxSide * 2) {
        sample *= 2
    }
    return sample.coerceAtLeast(1)
}

fun loadOverlayBitmap(context: Context, uri: Uri, isImage: Boolean, maxSide: Int = 720): Bitmap? {
    return try {
        if (isImage) {
            // Pass 1: Read bounds only (zero pixel allocation)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return null
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            // Pass 2: Decode downsampled bitmap directly into memory
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateOverlayInSampleSize(bounds.outWidth, bounds.outHeight, maxSide)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val decoded = BitmapFactory.decodeStream(stream, null, decodeOpts) ?: return null
                val ratio = minOf(maxSide.toFloat() / decoded.width, maxSide.toFloat() / decoded.height, 1f)
                if (ratio < 1f) {
                    val scaled = Bitmap.createScaledBitmap(
                        decoded,
                        (decoded.width * ratio).toInt().coerceAtLeast(1),
                        (decoded.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                    if (scaled !== decoded && !decoded.isRecycled) decoded.recycle()
                    scaled
                } else decoded
            }
        } else {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(context, uri)
                r.getFrameAtTime(300_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } finally {
                try { r.release() } catch (_: Exception) {}
            }
        }
    } catch (_: Exception) {
        null
    }
}

private fun OverlayBlendMode.toComposeBlendMode(): BlendMode = when (this) {
    OverlayBlendMode.NORMAL -> BlendMode.SrcOver
    OverlayBlendMode.SCREEN -> BlendMode.Screen
    OverlayBlendMode.MULTIPLY -> BlendMode.Multiply
    OverlayBlendMode.OVERLAY -> BlendMode.Overlay
    OverlayBlendMode.LIGHTEN -> BlendMode.Lighten
    OverlayBlendMode.DARKEN -> BlendMode.Darken
}

/**
 * Live Compositor mounted over the Preview TextureView:
 * Renders active Overlays (PIP + Blend + Drag), live Effects, live Transitions, and animated Text layers.
 */
@Composable
fun NexoraPreviewLayersOverlay(
    playheadMs: Long,
    clips: List<EditorClip>,
    overlays: List<EditorOverlayItem>,
    overlayBitmaps: Map<String, Bitmap?>,
    selectedOverlayId: String?,
    effects: List<EditorEffectItem>,
    texts: List<EditorTextItem>,
    selectedTextId: String?,
    onSelectOverlay: (String?) -> Unit,
    onDragOverlay: (id: String, dxNorm: Float, dyNorm: Float) -> Unit,
    onSelectText: (String?) -> Unit,
    onDragText: (id: String, dxNorm: Float, dyNorm: Float) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // 1. Live Overlays (PIP — respects visibility flag and layer ordering identically to export)
        overlays.filter { it.visible && playheadMs in it.startTimelineMs..it.endTimelineMs }
            .sortedBy { it.rowIndex }
            .forEach { ov ->
                val bmp = overlayBitmaps[ov.uri.toString()]
                val isSel = ov.id == selectedOverlayId
                val wDp = (maxWidth * ov.scale.coerceIn(0.18f, 0.95f))
                val hDp = (maxHeight * ov.scale.coerceIn(0.18f, 0.95f))
                val offX = (maxWidth * ov.xNorm)
                val offY = (maxHeight * ov.yNorm)

                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = offX, y = offY)
                        .size(wDp, hDp)
                        .graphicsLayer {
                            rotationZ = ov.rotationDeg
                            alpha = ov.opacity
                        }
                        .border(
                            width = if (isSel) 1.5.dp else 0.dp,
                            color = if (isSel) Color(0xFF22D3EE) else Color.Transparent,
                            shape = RoundedCornerShape(4.dp)
                        )
                        .clickable { onSelectOverlay(if (isSel) null else ov.id) }
                        .pointerInput(ov.id) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                onDragOverlay(ov.id, dragAmount.x / boxW, dragAmount.y / boxH)
                            }
                        }
                ) {
                    if (bmp != null && !bmp.isRecycled) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
                                alpha = ov.opacity,
                                blendMode = ov.blendMode.toComposeBlendMode()
                            )
                        }
                    } else {
                        Box(Modifier.fillMaxSize().background(Color(0x661E293B)), contentAlignment = Alignment.Center) {
                            Text(ov.label, color = Color.White, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }
            }

        // 2. Live Visual Effects
        val activeEffects = effects.filter { playheadMs in it.startTimelineMs..it.endTimelineMs }
        if (activeEffects.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tSec = playheadMs / 1000f
                activeEffects.forEach { fx ->
                    val k = fx.intensity.coerceIn(0.05f, 1f)
                    when (fx.preset) {
                        EffectPreset.SHAKE -> {
                            val pulse = abs(sin(tSec * 28f)) * k
                            drawRect(
                                color = Color(0xFF22D3EE).copy(alpha = 0.08f * pulse),
                                topLeft = Offset((sin(tSec * 40f) * 8f * k), 0f),
                                size = size
                            )
                        }
                        EffectPreset.GLITCH -> {
                            val tick = (playheadMs / 55L).toInt()
                            val shift = ((tick % 5) - 2) * 14f * k
                            // Chromatic RGB split wash
                            drawRect(
                                Color(0xFF00F0FF).copy(alpha = 0.16f * k),
                                Offset(shift, 0f),
                                size,
                                blendMode = BlendMode.Screen
                            )
                            drawRect(
                                Color(0xFFFF006E).copy(alpha = 0.16f * k),
                                Offset(-shift, 0f),
                                size,
                                blendMode = BlendMode.Screen
                            )
                            // High-contrast horizontal glitch tear bands
                            for (i in 0..4) {
                                val hNorm = (((tick * 37 + i * 73) % 100) / 100f)
                                val bandY = hNorm * size.height
                                val bandH = (8f + ((tick + i * 13) % 24)) * k
                                val bandX = (((tick * 19 + i * 41) % 60) - 30) * k
                                val bandColor = when (i % 3) {
                                    0 -> Color(0xFF06B6D4).copy(alpha = 0.52f * k)
                                    1 -> Color(0xFFEC4899).copy(alpha = 0.48f * k)
                                    else -> Color.White.copy(alpha = 0.30f * k)
                                }
                                drawRect(bandColor, Offset(bandX, bandY), Size(size.width, bandH))
                            }
                            // Crisp scanlines
                            var sy = (tick % 6) * 2f
                            while (sy < size.height) {
                                drawLine(
                                    Color.Black.copy(alpha = 0.24f * k),
                                    Offset(0f, sy),
                                    Offset(size.width, sy),
                                    strokeWidth = 1.5f
                                )
                                sy += 12f
                            }
                        }
                        EffectPreset.VHS_RETRO -> {
                            val step = 10f
                            var y = 0f
                            while (y < size.height) {
                                drawLine(Color.Black.copy(alpha = 0.22f * k), Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
                                y += step
                            }
                            drawRect(Color(0xFF7C3AED).copy(alpha = 0.12f * k))
                        }
                        EffectPreset.NEON_GLOW -> {
                            drawRect(
                                brush = Brush.linearGradient(listOf(Color(0xFF8B5CF6).copy(alpha = 0.32f * k), Color(0xFF22D3EE).copy(alpha = 0.32f * k))),
                                blendMode = BlendMode.Screen
                            )
                        }
                        EffectPreset.VIGNETTE -> {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f * k)),
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    radius = maxOf(size.width, size.height) * 0.72f
                                )
                            )
                        }
                        EffectPreset.BLUR_SOFT -> {
                            drawRect(Color.White.copy(alpha = 0.22f * k))
                        }
                        EffectPreset.FLASH_PULSE -> {
                            val flash = abs(sin(tSec * 12f)) * k
                            drawRect(Color.White.copy(alpha = 0.55f * flash))
                        }
                        EffectPreset.CINEMA_BARS -> {
                            val barH = size.height * 0.14f * k
                            drawRect(Color.Black, Offset.Zero, Size(size.width, barH))
                            drawRect(Color.Black, Offset(0f, size.height - barH), Size(size.width, barH))
                        }
                        EffectPreset.SEPIA_FILM -> {
                            drawRect(Color(0xFF92400E).copy(alpha = 0.34f * k), blendMode = BlendMode.Multiply)
                        }
                        EffectPreset.COOL_CYBER -> {
                            drawRect(Color(0xFF0284C7).copy(alpha = 0.30f * k), blendMode = BlendMode.Screen)
                        }
                    }
                }
            }
        }

        // 3. Live Clip-Junction Transitions (uses shared NexoraTransitionMath for preview/export parity)
        var acc = 0L
        for (i in 0 until clips.lastIndex) {
            val clipDur = clips[i].timelineDurationMs
            val clipStart = acc
            acc += clipDur
            val tr = clips[i].outTransition
            if (tr.type != TransitionType.NONE && tr.durationMs > 0L) {
                val localMs = (playheadMs - clipStart).coerceAtLeast(0L)
                val p = com.acf.standalone.v9.engine.NexoraTransitionMath.calculateTransitionProgress(
                    localTimeMs = localMs,
                    clipDurationMs = clipDur,
                    transitionDurationMs = tr.durationMs
                )
                if (p > 0f && playheadMs <= acc) {
                    val frame = com.acf.standalone.v9.engine.NexoraTransitionMath.evaluateOutTransition(tr.type.name, p)
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = frame.scale
                                scaleY = frame.scale
                                translationX = frame.txNorm * size.width
                                translationY = frame.tyNorm * size.height
                                rotationZ = frame.rotDeg
                            }
                    ) {
                        if (frame.blackAlpha > 0.01f) {
                            drawRect(Color.Black.copy(alpha = frame.blackAlpha.coerceIn(0f, 1f)))
                        }
                        if (frame.whiteAlpha > 0.01f) {
                            drawRect(Color.White.copy(alpha = frame.whiteAlpha.coerceIn(0f, 1f)))
                        }
                        if (tr.type == TransitionType.SLIDE_LEFT) {
                            val w = size.width * p
                            drawRect(Color.Black.copy(alpha = 0.55f), Offset(size.width - w, 0f), Size(w, size.height))
                        }
                        if (tr.type == TransitionType.GLITCH) {
                            drawRect(Color(0xFFEC4899).copy(alpha = 0.30f * p), Offset(0f, size.height * 0.2f), Size(size.width, size.height * 0.12f))
                            drawRect(Color(0xFF22D3EE).copy(alpha = 0.30f * p), Offset(0f, size.height * 0.65f), Size(size.width, size.height * 0.14f))
                        }
                    }
                }
            }
        }

        // 4. Live Animated Draggable Text Layers
        texts.filter { playheadMs in it.startTimelineMs..it.endTimelineMs }.forEach { item ->
            val isSel = item.id == selectedTextId
            val localMs = (playheadMs - item.startTimelineMs).coerceAtLeast(0L)
            val animWindow = 450f
            val progress = (localMs / animWindow).coerceIn(0f, 1f)

            val animAlpha = when (item.animation) {
                TextAnimType.FADE -> progress
                else -> 1f
            } * item.opacity

            val animScale = when (item.animation) {
                TextAnimType.POP -> 0.4f + 0.6f * progress
                TextAnimType.BOUNCE -> 1f + (sin(progress * PI).toFloat() * 0.22f)
                else -> 1f
            }

            val animTranslateY = when (item.animation) {
                TextAnimType.SLIDE_UP -> (1f - progress) * 48f
                else -> 0f
            }

            val displayText = if (item.animation == TextAnimType.TYPEWRITER) {
                val chars = ((item.text.length * progress).roundToInt()).coerceIn(1, item.text.length.coerceAtLeast(1))
                item.text.take(chars)
            } else item.text

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(x = maxWidth * item.xNorm, y = maxHeight * item.yNorm)
                    .graphicsLayer {
                        alpha = animAlpha
                        scaleX = animScale
                        scaleY = animScale
                        translationY = animTranslateY
                        rotationZ = item.rotationDeg
                    }
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(item.bgColorArgb))
                    .border(
                        width = if (isSel) 1.5.dp else 0.dp,
                        color = if (isSel) Color(0xFFF97316) else Color.Transparent,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable { onSelectText(if (isSel) null else item.id) }
                    .pointerInput(item.id) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onDragText(item.id, dragAmount.x / boxW, dragAmount.y / boxH)
                        }
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = displayText,
                    color = Color(item.colorArgb),
                    fontSize = item.fontSizeSp.sp,
                    fontWeight = if (item.bold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (item.italic) FontStyle.Italic else FontStyle.Normal
                )
            }
        }
    }
}

/**
 * Reusable Track Bar Row for Overlay (Teal), Text (Orange), and Effects (Purple).
 */
@Composable
fun NexoraGenericLayerTrackRow(
    icon: String,
    emptyLabel: String,
    barColor: Color,
    borderColor: Color,
    items: List<Triple<String, Pair<Long, Long>, String>>, // id, (startMs, durationMs), label
    selectedId: String?,
    pxPerSec: Float,
    totalTimelineDp: Float,
    onAddClick: () -> Unit,
    onSelect: (String?) -> Unit,
    onDragStart: () -> Unit,
    onMove: (id: String, deltaMs: Long) -> Unit,
    onTrimStart: (id: String, deltaMs: Long) -> Unit,
    onTrimEnd: (id: String, deltaMs: Long) -> Unit
) {
    val density = LocalDensity.current
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnTrimStart by rememberUpdatedState(onTrimStart)
    val latestOnTrimEnd by rememberUpdatedState(onTrimEnd)

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .offset(x = (-62).dp)
                .width(54.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF141824))
                .border(1.dp, Color(0xFF273043), RoundedCornerShape(8.dp))
                .clickable(onClick = onAddClick),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, color = borderColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }

        Box(
            modifier = Modifier
                .offset(x = (-54).dp)
                .width(totalTimelineDp.dp + 120.dp)
                .height(34.dp)
        ) {
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .height(30.dp)
                        .align(Alignment.CenterStart)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF171C28))
                        .border(1.dp, Color(0xFF273043), RoundedCornerShape(8.dp))
                        .clickable(onClick = onAddClick)
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(emptyLabel, color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            } else {
                items.forEach { (id, span, label) ->
                    val startX = ((span.first / 1000f) * pxPerSec).coerceAtLeast(0f)
                    val wDp = ((span.second / 1000f) * pxPerSec).coerceAtLeast(44f)
                    val isSel = id == selectedId

                    Box(
                        modifier = Modifier
                            .offset(x = startX.dp)
                            .width(wDp.dp)
                            .height(32.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(barColor)
                            .border(
                                width = if (isSel) 2.dp else 1.dp,
                                color = if (isSel) Color.White else borderColor,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { onSelect(if (isSel) null else id) }
                            .pointerInput(id, pxPerSec) {
                                var accumPx = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        accumPx = 0f
                                        latestOnDragStart()
                                    },
                                    onHorizontalDrag = { change, drag ->
                                        change.consume()
                                        accumPx += drag
                                        val deltaMs = ((accumPx / density.density) / pxPerSec * 1000f).toLong()
                                        if (deltaMs != 0L) {
                                            accumPx -= (deltaMs / 1000f) * pxPerSec * density.density
                                            latestOnMove(id, deltaMs)
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = label,
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        if (isSel) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart).width(14.dp).fillMaxHeight().background(Color.White)
                                    .pointerInput(id, pxPerSec) {
                                        var accumPx = 0f
                                        detectHorizontalDragGestures(
                                            onDragStart = { accumPx = 0f; latestOnDragStart() },
                                            onHorizontalDrag = { change, drag ->
                                        change.consume()
                                                accumPx += drag
                                                val deltaMs = ((accumPx / density.density) / pxPerSec * 1000f).toLong()
                                                if (deltaMs != 0L) {
                                                    accumPx -= (deltaMs / 1000f) * pxPerSec * density.density
                                                    latestOnTrimStart(id, deltaMs)
                                                }
                                            }
                                        )
                                    }
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd).width(14.dp).fillMaxHeight().background(Color.White)
                                    .pointerInput(id, pxPerSec) {
                                        var accumPx = 0f
                                        detectHorizontalDragGestures(
                                            onDragStart = { accumPx = 0f; latestOnDragStart() },
                                            onHorizontalDrag = { change, drag ->
                                        change.consume()
                                                accumPx += drag
                                                val deltaMs = ((accumPx / density.density) / pxPerSec * 1000f).toLong()
                                                if (deltaMs != 0L) {
                                                    accumPx -= (deltaMs / 1000f) * pxPerSec * density.density
                                                    latestOnTrimEnd(id, deltaMs)
                                                }
                                            }
                                        )
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Step 3 Inline Sub-Sheets: Text Editor/Style/Anim, Effects Picker/Adjust, Overlay Splice/Opacity, Transitions.
 */
@Composable
fun NexoraStep3SubSheets(
    activeSheet: EditorSubSheet,
    selectedText: EditorTextItem?,
    selectedEffect: EditorEffectItem?,
    selectedOverlay: EditorOverlayItem?,
    activeTransitionClip: EditorClip?,
    activeProFxId: String = "",
    onCloseSheet: () -> Unit,
    onUpdateText: (EditorTextItem) -> Unit,
    onAddOrReplaceEffect: (EffectPreset) -> Unit,
    onUpdateEffect: (EditorEffectItem) -> Unit,
    onUpdateOverlay: (EditorOverlayItem) -> Unit,
    onUpdateTransition: (ClipTransition, Boolean) -> Unit,
    onApplyProFx: (V9ProFxPreset50) -> Unit = {},
    onOpenProCatalog: () -> Unit = {},
    onDragStart: () -> Unit = {}
) {
    val cyan = Color(0xFF22D3EE)
    val purple = Color(0xFF8B5CF6)
    val orange = Color(0xFFF97316)

    when (activeSheet) {
        EditorSubSheet.TEXT_EDITOR -> {
            val t = selectedText ?: return
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Edit Text (drag on video to move)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                }
                OutlinedTextField(
                    value = t.text,
                    onValueChange = { onUpdateText(t.copy(text = it)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = orange,
                        unfocusedBorderColor = Color(0xFF334155)
                    )
                )
            }
        }

        EditorSubSheet.TEXT_STYLE -> {
            val t = selectedText ?: return
            val colors = listOf(0xFFFFFFFFL, 0xFFFACC15L, 0xFF22D3EEL, 0xFFF43F5EL, 0xFFA855F7L, 0xFF10B981L)
            val bgs = listOf(0x00000000L, 0x99000000L, 0xCC7C3AEDL, 0xCCDC2626L, 0xCC0284C7L)
            var sizeUndo by remember(t.id) { mutableStateOf(false) }
            var alphaUndo by remember(t.id) { mutableStateOf(false) }
            var rotUndo by remember(t.id) { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Style · Size ${t.fontSizeSp.toInt()}sp", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("B", color = if (t.bold) orange else Color(0xFF94A3B8), fontWeight = FontWeight.ExtraBold, modifier = Modifier.clickable { onDragStart(); onUpdateText(t.copy(bold = !t.bold)) })
                        Text("I", color = if (t.italic) orange else Color(0xFF94A3B8), fontStyle = FontStyle.Italic, modifier = Modifier.clickable { onDragStart(); onUpdateText(t.copy(italic = !t.italic)) })
                        Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                    }
                }
                Slider(
                    value = t.fontSizeSp,
                    onValueChange = { if (!sizeUndo) { onDragStart(); sizeUndo = true }; onUpdateText(t.copy(fontSizeSp = it)) },
                    onValueChangeFinished = { sizeUndo = false },
                    valueRange = 12f..46f
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Alpha ${(t.opacity * 100).toInt()}%", color = Color(0xFF94A3B8), fontSize = 10.sp, modifier = Modifier.width(62.dp))
                    Slider(
                        value = t.opacity,
                        onValueChange = { if (!alphaUndo) { onDragStart(); alphaUndo = true }; onUpdateText(t.copy(opacity = it)) },
                        onValueChangeFinished = { alphaUndo = false },
                        valueRange = 0.1f..1f,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rot ${t.rotationDeg.toInt()}°", color = Color(0xFF94A3B8), fontSize = 10.sp, modifier = Modifier.width(52.dp))
                    Slider(
                        value = t.rotationDeg,
                        onValueChange = { if (!rotUndo) { onDragStart(); rotUndo = true }; onUpdateText(t.copy(rotationDeg = it)) },
                        onValueChangeFinished = { rotUndo = false },
                        valueRange = -180f..180f,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Color:", color = Color(0xFF94A3B8), fontSize = 10.sp)
                    colors.forEach { argb ->
                        Box(
                            modifier = Modifier.size(22.dp).clip(CircleShape).background(Color(argb))
                                .border(if (t.colorArgb == argb) 2.dp else 0.dp, cyan, CircleShape)
                                .clickable { onDragStart(); onUpdateText(t.copy(colorArgb = argb)) }
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("BG:", color = Color(0xFF94A3B8), fontSize = 10.sp)
                    bgs.forEach { bg ->
                        Box(
                            modifier = Modifier.size(20.dp).clip(RoundedCornerShape(4.dp))
                                .background(if (bg == 0L) Color(0xFF1E293B) else Color(bg))
                                .border(1.dp, if (t.bgColorArgb == bg) orange else Color(0xFF475569), RoundedCornerShape(4.dp))
                                .clickable { onDragStart(); onUpdateText(t.copy(bgColorArgb = bg)) },
                            contentAlignment = Alignment.Center
                        ) { if (bg == 0L) Icon(Icons.Rounded.Block, contentDescription = "None", tint = Color.White, modifier = Modifier.size(12.dp)) }
                    }
                }
            }
        }

        EditorSubSheet.TEXT_ANIM -> {
            val t = selectedText ?: return
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Text Animation", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextAnimType.values().forEach { anim ->
                        val sel = t.animation == anim
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (sel) orange else Color(0xFF1E2433))
                                .clickable { onDragStart(); onUpdateText(t.copy(animation = anim)) }.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) { Text(anim.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }

        EditorSubSheet.EFFECT_PICKER -> {
            val allProFx = remember { NexoraV9AnimAndFxCatalog.ALL_FX }
            val categories = remember(allProFx) { listOf("All") + allProFx.map { it.category }.distinct() }
            var selectedCat by remember { mutableStateOf("All") }
            var showSearch by remember { mutableStateOf(false) }
            var fxQuery by remember { mutableStateOf("") }
            val filteredProFx = remember(allProFx, selectedCat, fxQuery) {
                val q = fxQuery.trim().lowercase()
                allProFx.filter { fx ->
                    (selectedCat == "All" || fx.category.equals(selectedCat, true)) &&
                        (q.isEmpty() || fx.label.lowercase().contains(q) || fx.category.lowercase().contains(q))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Video Effects (${allProFx.size + EffectPreset.values().size})", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF281922))
                                .border(0.75.dp, Color(0xFFEF4444).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .clickable {
                                    onApplyProFx(V9ProFxPreset50(id = "fx_reset", label = "Reset", category = "All"))
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("Reset FX", color = Color(0xFFFCA5A5), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Icon(
                            imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search effects",
                            tint = if (showSearch) orange else cyan,
                            modifier = Modifier.size(18.dp).clickable {
                                showSearch = !showSearch
                                if (!showSearch) fxQuery = ""
                            }
                        )
                        Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                    }
                }
                if (showSearch) {
                    OutlinedTextField(
                        value = fxQuery,
                        onValueChange = { fxQuery = it },
                        singleLine = true,
                        placeholder = { Text("Search 150 effects...", fontSize = 11.sp, color = Color(0xFF94A3B8)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = cyan,
                            unfocusedBorderColor = Color(0xFF334155)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                // Live Timeline FX Track Presets (vector icons + tap active to toggle off!)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EffectPreset.values().forEach { preset ->
                        val sel = activeProFxId.isBlank() && selectedEffect?.preset == preset
                        val presetIcon = when (preset) {
                            EffectPreset.SHAKE -> Icons.Rounded.Vibration
                            EffectPreset.GLITCH -> Icons.Rounded.ElectricBolt
                            EffectPreset.VHS_RETRO -> Icons.Rounded.Tv
                            EffectPreset.NEON_GLOW -> Icons.Rounded.AutoAwesome
                            EffectPreset.VIGNETTE -> Icons.Rounded.Vignette
                            EffectPreset.BLUR_SOFT -> Icons.Rounded.BlurOn
                            EffectPreset.FLASH_PULSE -> Icons.Rounded.FlashOn
                            EffectPreset.CINEMA_BARS -> Icons.Rounded.Movie
                            EffectPreset.SEPIA_FILM -> Icons.Rounded.PhotoFilter
                            EffectPreset.COOL_CYBER -> Icons.Rounded.WbTwilight
                        }
                        Column(
                            modifier = Modifier.width(68.dp).clip(RoundedCornerShape(10.dp))
                                .background(if (sel) purple else Color(0xFF1E2433))
                                .border(if (sel) 1.5.dp else 0.75.dp, if (sel) Color.White else Color(0xFF334155), RoundedCornerShape(10.dp))
                                .clickable { onAddOrReplaceEffect(preset) }
                                .padding(vertical = 7.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = presetIcon,
                                contentDescription = preset.label,
                                tint = if (sel) Color.White else cyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(preset.label, color = Color.White, fontSize = 9.sp, lineHeight = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                // Merged 150 Pro FX Category Pills (generous spacing & padding)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    categories.forEach { cat ->
                        val active = selectedCat == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) cyan else Color(0xFF1A202E))
                                .clickable { selectedCat = cat }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(cat, color = if (active) Color.Black else Color(0xFFCBD5E1), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                // Merged 150 Pro FX Unified Strip (1-tap apply / tap active to toggle off + empty state!)
                if (filteredProFx.isEmpty()) {
                    Text(
                        "No effects matching \"$fxQuery\"",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                    )
                } else Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(end = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    filteredProFx.forEach { fx ->
                        val isActive = activeProFxId == fx.id
                        Column(
                            modifier = Modifier
                                .widthIn(min = 74.dp, max = 108.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isActive) Color(0xFF0E3A47) else Color(0xFF192030))
                                .border(if (isActive) 1.5.dp else 0.75.dp, if (isActive) cyan else Color(0xFF334155), RoundedCornerShape(9.dp))
                                .clickable {
                                    if (isActive) {
                                        onApplyProFx(V9ProFxPreset50(id = "fx_reset", label = "Reset", category = "All"))
                                    } else {
                                        onApplyProFx(fx)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                fx.label,
                                color = if (isActive) cyan else Color.White,
                                fontSize = 9.5.sp,
                                lineHeight = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                fx.category,
                                color = Color(0xFF94A3B8),
                                fontSize = 8.sp,
                                lineHeight = 10.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        EditorSubSheet.EFFECT_ADJUST -> {
            val fx = selectedEffect ?: return
            var intUndo by remember(fx.id) { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${fx.preset.label} Intensity: ${(fx.intensity * 100).toInt()}%", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Object: ${fx.targetObject}",
                            color = purple,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable {
                                onDragStart()
                                val next = if (fx.targetObject == "Main video") "All" else "Main video"
                                onUpdateEffect(fx.copy(targetObject = next))
                            }
                        )
                        Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                    }
                }
                Slider(
                    value = fx.intensity,
                    onValueChange = { if (!intUndo) { onDragStart(); intUndo = true }; onUpdateEffect(fx.copy(intensity = it)) },
                    onValueChangeFinished = { intUndo = false },
                    valueRange = 0.1f..1f
                )
            }
        }

        EditorSubSheet.OVERLAY_SPLICE -> {
            val ov = selectedOverlay ?: return
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Overlay Splice (Blend Mode)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OverlayBlendMode.values().forEach { mode ->
                        val sel = ov.blendMode == mode
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (sel) cyan else Color(0xFF1E2433))
                                .clickable { onDragStart(); onUpdateOverlay(ov.copy(blendMode = mode)) }.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) { Text(mode.label, color = if (sel) Color.Black else Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }

        EditorSubSheet.OVERLAY_OPACITY -> {
            val ov = selectedOverlay ?: return
            var opUndo by remember(ov.id) { mutableStateOf(false) }
            var scUndo by remember(ov.id) { mutableStateOf(false) }
            var rotUndo by remember(ov.id) { mutableStateOf(false) }
            var volUndo by remember(ov.id) { mutableStateOf(false) }
            var trimUndo by remember(ov.id) { mutableStateOf(false) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "PIP Controls · ${(ov.opacity * 100).toInt()}% · ${(ov.scale * 100).toInt()}% · ${ov.rotationDeg.toInt()}°",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (ov.visible) Color(0xFF0E7490) else Color(0xFF7F1D1D))
                            .clickable { onDragStart(); onUpdateOverlay(ov.copy(visible = !ov.visible)) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(if (ov.visible) "👁 Visible" else "🚫 Hidden", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (!ov.isImage) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (ov.muted) Color(0xFF7F1D1D) else Color(0xFF1E293B))
                                .clickable { onDragStart(); onUpdateOverlay(ov.copy(muted = !ov.muted)) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(if (ov.muted) "🔇 Muted" else "🔊 Vol ${(ov.volume * 100).toInt()}%", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Text("Opacity / Scale / Rotation", color = Color(0xFF94A3B8), fontSize = 10.sp)
                Slider(
                    value = ov.opacity,
                    onValueChange = { if (!opUndo) { onDragStart(); opUndo = true }; onUpdateOverlay(ov.copy(opacity = it)) },
                    onValueChangeFinished = { opUndo = false },
                    valueRange = 0.1f..1f
                )
                Slider(
                    value = ov.scale,
                    onValueChange = { if (!scUndo) { onDragStart(); scUndo = true }; onUpdateOverlay(ov.copy(scale = it)) },
                    onValueChangeFinished = { scUndo = false },
                    valueRange = 0.2f..0.95f
                )
                Slider(
                    value = ov.rotationDeg,
                    onValueChange = { if (!rotUndo) { onDragStart(); rotUndo = true }; onUpdateOverlay(ov.copy(rotationDeg = it)) },
                    onValueChangeFinished = { rotUndo = false },
                    valueRange = -180f..180f
                )
                if (!ov.isImage) {
                    if (!ov.muted) {
                        Text("PIP Volume: ${(ov.volume * 100).toInt()}%", color = Color(0xFF94A3B8), fontSize = 10.sp)
                        Slider(
                            value = ov.volume,
                            onValueChange = { if (!volUndo) { onDragStart(); volUndo = true }; onUpdateOverlay(ov.copy(volume = it)) },
                            onValueChangeFinished = { volUndo = false },
                            valueRange = 0f..1f
                        )
                    }
                    val curEnd = if (ov.trimEndMs > ov.trimStartMs) ov.trimEndMs else ov.trimStartMs + ov.durationMs
                    val maxTrim = curEnd.coerceAtLeast(1000L).toFloat()
                    Text("PIP Trim In: ${formatTimecode(ov.trimStartMs)} / Out: ${formatTimecode(curEnd)}", color = Color(0xFF94A3B8), fontSize = 10.sp)
                    Slider(
                        value = ov.trimStartMs.toFloat().coerceIn(0f, (maxTrim - 300f).coerceAtLeast(0f)),
                        onValueChange = { v ->
                            if (!trimUndo) { onDragStart(); trimUndo = true }
                            val clamped = v.toLong().coerceIn(0L, (curEnd - 300L).coerceAtLeast(0L))
                            onUpdateOverlay(ov.copy(trimStartMs = clamped))
                        },
                        onValueChangeFinished = { trimUndo = false },
                        valueRange = 0f..maxTrim
                    )
                }
            }
        }

        EditorSubSheet.TRANSITION_PICKER -> {
            val clip = activeTransitionClip ?: return
            val tr = clip.outTransition
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Transition · ${String.format(java.util.Locale.US, "%.1f", tr.durationMs / 1000f)}s", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            "Apply to all",
                            color = Color(0xFFFACC15),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onUpdateTransition(tr, true) }
                        )
                        Text("Done", color = cyan, fontSize = 12.sp, modifier = Modifier.clickable(onClick = onCloseSheet))
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransitionType.values().forEach { type ->
                        val sel = tr.type == type
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(if (sel) purple else Color(0xFF1E2433))
                                .clickable { onUpdateTransition(tr.copy(type = type), false) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) { Text(type.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Slider(
                    value = tr.durationMs.toFloat(),
                    onValueChange = { onUpdateTransition(tr.copy(durationMs = it.toLong()), false) },
                    valueRange = 200f..2000f
                )
            }
        }

        else -> {}
    }
}
