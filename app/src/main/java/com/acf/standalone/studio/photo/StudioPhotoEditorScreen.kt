package com.acf.standalone.studio.photo

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas as AndroidCanvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.core.StudioShare
import com.acf.standalone.studio.theme.StudioColors
import com.acf.standalone.v9.ai.BgCutoutStyle
import com.acf.standalone.v9.ai.NexoraOfflineBgRemover
import com.acf.standalone.v9.engine.NexoraLiveColorFilterEngine
import com.acf.standalone.v9.engine.NexoraV9LutLoader
import com.acf.standalone.v9.engine.V9ParsedLut
import com.acf.standalone.v9.ui.FilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private data class DrawStroke(
    val normPoints: List<Offset>, // normalized 0..1 relative to image bitmap
    val colorArgb: Int,
    val widthNorm: Float,         // relative to min image side
    val style: DrawBrushStyle = DrawBrushStyle.BRUSH
)
private data class PhotoSnapshot(
    val filter: FilterPreset,
    val filterIntensity: Float,
    val creativeFx: PhotoCreativeFx,
    val adjust: PhotoAdjustState,
    val frameConfig: PhotoFrameConfig,
    val textLayers: List<PhotoTextLayer>,
    val shapeLayers: List<PhotoShapeLayer>,
    val strokes: List<DrawStroke>
)

private enum class PhotoTab(val label: String) {
    FILTERS("Filters"), ADJUST("Adjust"), CROP("Crop"), FRAME("Frame"),
    TEXT("Text"), STICKERS("Stickers"), RETOUCH("Retouch"), CUTOUT("Cutout BG"), DRAW("Draw"), EXPORT("Export")
}
private enum class MaskBrushMode(val label: String) { OFF("Off"), ERASE("Erase"), RESTORE("Restore") }

/**
 * NEXORA AI v11.1 Photo Editor Pro — Option A Obsidian + Cyan with REAL 1:1 preview & export:
 * Filters, Brightness/Contrast/Exposure/Saturation/Warmth/Fade/Vignette/Clarity,
 * Crop + Social Presets + Rotate + Flip + Straighten, Frame/Borders/Corners,
 * Multi-layer Text, Offline ML Kit Cutout BG + Subject Stroke, Freehand Draw,
 * Hold Before/After compare, PNG/JPEG/WebP Save & Direct Share.
 */
@Composable
fun StudioPhotoEditorScreen(
    context: Context,
    imageUri: Uri,
    onOpenCollage: () -> Unit = {},
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var workingBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var activeTab by remember { mutableStateOf(PhotoTab.FILTERS) }
    var filter by remember { mutableStateOf(FilterPreset.NONE) }
    var filterIntensity by remember { mutableFloatStateOf(0.8f) }
    var creativeFx by remember { mutableStateOf(PhotoCreativeFx.NONE) }
    var activeLut by remember { mutableStateOf<V9ParsedLut?>(null) }
    var lutIntensity by remember { mutableFloatStateOf(0.85f) }
    var adjust by remember { mutableStateOf(PhotoAdjustState()) }

    val lutPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) { NexoraV9LutLoader.parseCubeLut(context, uri) }
                res.onSuccess { lut ->
                    activeLut = lut
                    StudioHaptics.heavy(context)
                    Toast.makeText(context, "LUT loaded: ${lut.title}", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Invalid .cube LUT", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    var frameConfig by remember { mutableStateOf(PhotoFrameConfig()) }
    var textLayers by remember { mutableStateOf<List<PhotoTextLayer>>(emptyList()) }
    var selectedTextId by remember { mutableStateOf<String?>(null) }
    var shapeLayers by remember { mutableStateOf<List<PhotoShapeLayer>>(emptyList()) }
    var selectedShapeId by remember { mutableStateOf<String?>(null) }
    var showHistogram by remember { mutableStateOf(false) }
    var showOriginal by remember { mutableStateOf(false) }
    var splitCompareMode by remember { mutableStateOf(false) }
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    val photoHistory = remember { StudioHistoryStack<PhotoSnapshot>(maxSteps = 25) }
    var historyTick by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var strokes by remember { mutableStateOf<List<DrawStroke>>(emptyList()) }

    fun currentPhotoSnapshot() = PhotoSnapshot(
        filter = filter,
        filterIntensity = filterIntensity,
        creativeFx = creativeFx,
        adjust = adjust,
        frameConfig = frameConfig,
        textLayers = textLayers,
        shapeLayers = shapeLayers,
        strokes = strokes
    )

    fun pushPhotoUndo() {
        photoHistory.push(currentPhotoSnapshot())
        historyTick++
    }

    fun applyPhotoSnapshot(s: PhotoSnapshot) {
        filter = s.filter
        filterIntensity = s.filterIntensity
        creativeFx = s.creativeFx
        adjust = s.adjust
        frameConfig = s.frameConfig
        textLayers = s.textLayers
        shapeLayers = s.shapeLayers
        strokes = s.strokes
    }
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var brushColor by remember { mutableIntStateOf(StudioColors.Cyan.toArgb()) }
    var brushWidth by remember { mutableFloatStateOf(10f) }
    var brushStyle by remember { mutableStateOf(DrawBrushStyle.BRUSH) }
    var strokeIdx by remember { mutableIntStateOf(0) }
    var maskBrushMode by remember { mutableStateOf(MaskBrushMode.OFF) }
    var maskBrushSize by remember { mutableFloatStateOf(46f) }
    var previousBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var retouchStrength by remember { mutableFloatStateOf(0.65f) }
    var previewBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var exportFormat by remember { mutableStateOf("PNG") }
    var exportScale by remember { mutableStateOf(PhotoExportScale.ORIGINAL) }
    var exportQuality by remember { mutableIntStateOf(95) }

    LaunchedEffect(imageUri) {
        val loaded = withContext(Dispatchers.IO) { decodeSafeBitmap(context, imageUri, 1600) }
        baseBitmap = loaded
        workingBitmap = loaded
    }

    val renderedPreview by remember(workingBitmap, filter, filterIntensity, creativeFx, activeLut, lutIntensity, adjust, frameConfig, textLayers, shapeLayers, strokes, showOriginal) {
        derivedStateOf {
            val src = workingBitmap ?: return@derivedStateOf null
            if (showOriginal) baseBitmap ?: src
            else renderPhotoComposite(src, filter, filterIntensity, creativeFx, activeLut, lutIntensity, adjust, frameConfig, textLayers, shapeLayers, strokes)
        }
    }

    val histogramBins by remember(renderedPreview, showHistogram) {
        derivedStateOf {
            val bmp = renderedPreview
            if (!showHistogram || bmp == null || bmp.isRecycled) FloatArray(0)
            else {
                val px = IntArray(bmp.width * bmp.height)
                bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                StudioPhotoMath.computeHistogramBins(px, 32)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.BgObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val canUndo = remember(historyTick) { photoHistory.canUndo }
        val canRedo = remember(historyTick) { photoHistory.canRedo }
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(StudioColors.SurfaceCard)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { StudioHaptics.tap(context); onBack() }) {
                    Icon(Icons.Rounded.ArrowBack, "Back", tint = StudioColors.TextPrimary)
                }
                Text("Photo", color = StudioColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    enabled = canUndo,
                    onClick = {
                        photoHistory.undo(currentPhotoSnapshot())?.let {
                            applyPhotoSnapshot(it)
                            historyTick++
                            StudioHaptics.tick(context)
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Undo, "Undo", tint = if (canUndo) StudioColors.TextPrimary else StudioColors.TextMuted.copy(alpha = 0.4f))
                }
                IconButton(
                    enabled = canRedo,
                    onClick = {
                        photoHistory.redo(currentPhotoSnapshot())?.let {
                            applyPhotoSnapshot(it)
                            historyTick++
                            StudioHaptics.tick(context)
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Redo, "Redo", tint = if (canRedo) StudioColors.TextPrimary else StudioColors.TextMuted.copy(alpha = 0.4f))
                }
                IconButton(onClick = {
                    StudioHaptics.tap(context)
                    splitCompareMode = !splitCompareMode
                }) {
                    Icon(
                        Icons.Rounded.Compare,
                        "Split Compare",
                        tint = if (splitCompareMode) StudioColors.Cyan else StudioColors.TextSecondary
                    )
                }
                IconButton(onClick = { StudioHaptics.tap(context); onOpenCollage() }) {
                    Icon(Icons.Rounded.GridView, "Collage", tint = StudioColors.Cyan)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioColors.Cyan)
                        .clickable {
                            StudioHaptics.heavy(context)
                            activeTab = PhotoTab.EXPORT
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Save", color = StudioColors.BgObsidian, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Preview Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(StudioColors.BgObsidian)
                .onSizeChanged { previewBoxSize = it }
                .pointerInput(activeTab, selectedTextId, selectedShapeId, maskBrushMode, maskBrushSize, splitCompareMode, workingBitmap) {
                    if (splitCompareMode) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            splitFraction = (change.position.x / w).coerceIn(0.05f, 0.95f)
                        }
                    } else if (activeTab == PhotoTab.CUTOUT && maskBrushMode != MaskBrushMode.OFF && workingBitmap != null) {
                        detectDragGestures(
                            onDragStart = { p ->
                                val src = workingBitmap ?: return@detectDragGestures
                                previousBitmap = src.copy(Bitmap.Config.ARGB_8888, false)
                                val updated = applyMaskBrushDab(src, baseBitmap, p, previewBoxSize, maskBrushMode, maskBrushSize)
                                workingBitmap = updated
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val src = workingBitmap ?: return@detectDragGestures
                                workingBitmap = applyMaskBrushDab(src, baseBitmap, change.position, previewBoxSize, maskBrushMode, maskBrushSize)
                            }
                        )
                    } else if (activeTab == PhotoTab.TEXT && selectedTextId != null) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            textLayers = textLayers.map {
                                if (it.id == selectedTextId) it.copy(
                                    xNorm = (it.xNorm + drag.x / w).coerceIn(0.05f, 0.95f),
                                    yNorm = (it.yNorm + drag.y / h).coerceIn(0.05f, 0.95f)
                                ) else it
                            }
                        }
                    } else if (activeTab == PhotoTab.STICKERS && selectedShapeId != null) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            shapeLayers = shapeLayers.map {
                                if (it.id == selectedShapeId) it.copy(
                                    xNorm = (it.xNorm + drag.x / w).coerceIn(0.05f, 0.95f),
                                    yNorm = (it.yNorm + drag.y / h).coerceIn(0.05f, 0.95f)
                                ) else it
                            }
                        }
                    } else if (activeTab != PhotoTab.DRAW) {
                        detectTapGestures(
                            onPress = {
                                showOriginal = true
                                tryAwaitRelease()
                                showOriginal = false
                            }
                        )
                    }
                }
                .pointerInput(activeTab, brushColor, brushWidth, brushStyle, previewBoxSize, workingBitmap) {
                    if (activeTab == PhotoTab.DRAW) {
                        detectDragGestures(
                            onDragStart = { p -> currentPoints = listOf(p) },
                            onDrag = { change, _ ->
                                change.consume()
                                currentPoints = currentPoints + change.position
                            },
                            onDragEnd = {
                                val bmp = workingBitmap
                                if (currentPoints.size > 1 && bmp != null && previewBoxSize.width > 0 && previewBoxSize.height > 0) {
                                    val fitScale = minOf(previewBoxSize.width.toFloat() / bmp.width, previewBoxSize.height.toFloat() / bmp.height)
                                    val drawW = bmp.width * fitScale
                                    val drawH = bmp.height * fitScale
                                    val offX = (previewBoxSize.width - drawW) / 2f
                                    val offY = (previewBoxSize.height - drawH) / 2f
                                    val norm = currentPoints.map { pt ->
                                        Offset(
                                            ((pt.x - offX) / drawW).coerceIn(0f, 1f),
                                            ((pt.y - offY) / drawH).coerceIn(0f, 1f)
                                        )
                                    }
                                    val minSide = minOf(drawW, drawH).coerceAtLeast(1f)
                                    strokes = strokes + DrawStroke(norm, brushColor, (brushWidth / minSide).coerceIn(0.004f, 0.08f), brushStyle)
                                }
                                currentPoints = emptyList()
                            }
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val bmp = renderedPreview
            val origBmp = baseBitmap
            if (bmp != null) {
                if (splitCompareMode && origBmp != null && !origBmp.isRecycled) {
                    val splitBmp = remember(origBmp, bmp, splitFraction) {
                        renderSplitCompareBitmap(origBmp, bmp, splitFraction)
                    }
                    Image(
                        bitmap = splitBmp.asImageBitmap(),
                        contentDescription = "Split Compare Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(12.dp)
                    )
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val x = size.width * splitFraction
                        drawLine(StudioColors.Cyan, Offset(x, 0f), Offset(x, size.height), strokeWidth = 3f)
                    }
                } else {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Photo Preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(12.dp)
                    )
                }
            } else {
                CircularProgressIndicator(color = StudioColors.Cyan)
            }
            if (currentPoints.size > 1) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val path = Path().apply {
                        currentPoints.forEachIndexed { i, pt -> if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y) }
                    }
                    val previewAlpha = if (brushStyle == DrawBrushStyle.HIGHLIGHTER) 0.38f else 1f
                    drawPath(path, Color(brushColor).copy(alpha = previewAlpha), style = Stroke(width = brushWidth))
                }
            }
            if (busy) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = StudioColors.Cyan) }
            }
            if (showHistogram && histogramBins.isNotEmpty()) {
                Canvas(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(width = 112.dp, height = 46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(0.75.dp, StudioColors.Cyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(4.dp)
                ) {
                    val bw = size.width / histogramBins.size.coerceAtLeast(1)
                    histogramBins.forEachIndexed { i, v ->
                        val bh = (v * size.height).coerceAtLeast(1f)
                        drawRect(
                            color = StudioColors.Cyan.copy(alpha = 0.85f),
                            topLeft = Offset(i * bw, size.height - bh),
                            size = androidx.compose.ui.geometry.Size((bw - 1f).coerceAtLeast(1f), bh)
                        )
                    }
                }
            }
            Text(
                when {
                    showOriginal -> "ORIGINAL"
                    activeTab == PhotoTab.TEXT && selectedTextId != null -> "Drag preview to move text"
                    activeTab == PhotoTab.STICKERS && selectedShapeId != null -> "Drag preview to move sticker"
                    activeTab == PhotoTab.CUTOUT && maskBrushMode != MaskBrushMode.OFF -> "${maskBrushMode.label} brush active — drag on photo"
                    else -> "Hold preview for Before/After"
                },
                color = StudioColors.TextMuted,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        // Contextual Tool Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioColors.SurfaceCard)
                .border(0.5.dp, StudioColors.BorderHairline)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (activeTab) {
                PhotoTab.FILTERS -> {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            onClick = { StudioHaptics.tap(context); lutPicker.launch(arrayOf("*/*")) }
                        ) {
                            Icon(Icons.Rounded.ColorLens, null, modifier = Modifier.size(14.dp), tint = StudioColors.Cyan)
                            Spacer(Modifier.width(4.dp))
                            Text(activeLut?.title?.take(10) ?: "Import .cube", fontSize = 11.sp, color = StudioColors.Cyan)
                        }
                        if (activeLut != null) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear LUT",
                                tint = StudioColors.Danger,
                                modifier = Modifier.size(18.dp).clickable { activeLut = null }.padding(2.dp)
                            )
                        }
                        FilterPreset.values().forEach { fp ->
                            FilterChip(
                                selected = filter == fp,
                                onClick = { pushPhotoUndo(); StudioHaptics.tap(context); filter = fp },
                                label = { Text(fp.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioColors.Cyan,
                                    selectedLabelColor = StudioColors.BgObsidian
                                )
                            )
                        }
                    }
                    if (activeLut != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("LUT ${(lutIntensity * 100).toInt()}%", color = StudioColors.Cyan, fontSize = 10.sp, modifier = Modifier.width(62.dp))
                            Slider(value = lutIntensity, onValueChange = { lutIntensity = it }, valueRange = 0f..1f, modifier = Modifier.weight(1f))
                        }
                    } else if (filter != FilterPreset.NONE) {
                        Slider(value = filterIntensity, onValueChange = { filterIntensity = it }, valueRange = 0f..1f)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("FX:", color = StudioColors.TextMuted, fontSize = 10.sp)
                        PhotoCreativeFx.values().forEach { fx ->
                            FilterChip(
                                selected = creativeFx == fx,
                                onClick = { pushPhotoUndo(); StudioHaptics.tap(context); creativeFx = fx },
                                label = { Text(fx.label, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioColors.Violet,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
                PhotoTab.ADJUST -> {
                    var pIdx by remember { mutableIntStateOf(0) }
                    val labels = listOf("Brightness", "Exposure", "Contrast", "Shadows", "Highlights", "Saturation", "Vibrance", "Warmth", "Tint", "Hue", "Fade", "Vignette", "Focus Blur", "Grain", "Clarity")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = showHistogram,
                            onClick = { StudioHaptics.tap(context); showHistogram = !showHistogram },
                            label = { Text("Histogram", fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioColors.CyanSoftBg,
                                selectedLabelColor = StudioColors.Cyan
                            )
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                pushPhotoUndo()
                                StudioHaptics.heavy(context)
                                adjust = PhotoAdjustState()
                                Toast.makeText(context, "Adjustments reset", Toast.LENGTH_SHORT).show()
                            },
                            label = { Text("Reset", fontSize = 10.sp, color = StudioColors.Danger) }
                        )
                        labels.forEachIndexed { idx, lbl ->
                            FilterChip(
                                selected = pIdx == idx,
                                onClick = { StudioHaptics.tap(context); pIdx = idx },
                                label = { Text(lbl, fontSize = 11.sp) }
                            )
                        }
                    }
                    val v = when (pIdx) {
                        0 -> adjust.brightness
                        1 -> adjust.exposure
                        2 -> adjust.contrast
                        3 -> adjust.shadows
                        4 -> adjust.highlights
                        5 -> adjust.saturation
                        6 -> adjust.vibrance
                        7 -> adjust.warmth
                        8 -> adjust.tint
                        9 -> adjust.hueDeg
                        10 -> adjust.fade
                        11 -> adjust.vignette
                        12 -> adjust.focusBlur
                        13 -> adjust.grain
                        else -> adjust.clarity
                    }
                    val range = when {
                        pIdx == 9 -> -180f..180f
                        pIdx >= 10 -> 0f..1f
                        else -> -1f..1f
                    }
                    Slider(
                        value = v,
                        onValueChange = { nv ->
                            adjust = when (pIdx) {
                                0 -> adjust.copy(brightness = nv)
                                1 -> adjust.copy(exposure = nv)
                                2 -> adjust.copy(contrast = nv)
                                3 -> adjust.copy(shadows = nv)
                                4 -> adjust.copy(highlights = nv)
                                5 -> adjust.copy(saturation = nv)
                                6 -> adjust.copy(vibrance = nv)
                                7 -> adjust.copy(warmth = nv)
                                8 -> adjust.copy(tint = nv)
                                9 -> adjust.copy(hueDeg = nv)
                                10 -> adjust.copy(fade = nv)
                                11 -> adjust.copy(vignette = nv)
                                12 -> adjust.copy(focusBlur = nv)
                                13 -> adjust.copy(grain = nv)
                                else -> adjust.copy(clarity = nv)
                            }
                        },
                        valueRange = range
                    )
                }
                PhotoTab.CROP -> {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("YT 16:9" to (16f / 9f), "IG 1:1" to 1f, "Feed 4:5" to 0.8f, "Reel 9:16" to (9f / 16f)).forEach { (lbl, ratio) ->
                            OutlinedButton(onClick = {
                                StudioHaptics.tap(context)
                                workingBitmap?.let { workingBitmap = cropCenterRatio(it, ratio) }
                            }) { Text(lbl, fontSize = 11.sp) }
                        }
                        OutlinedButton(onClick = {
                            StudioHaptics.tap(context)
                            workingBitmap?.let { workingBitmap = rotateBitmap(it, 90f) }
                        }) { Text("Rotate 90°", fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            StudioHaptics.tap(context)
                            workingBitmap?.let { workingBitmap = flipBitmap(it, horizontal = true) }
                        }) { Text("Flip H", fontSize = 11.sp) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Straighten ${adjust.straightenDeg.toInt()}°", color = StudioColors.TextSecondary, fontSize = 10.sp, modifier = Modifier.width(86.dp))
                        Slider(
                            value = adjust.straightenDeg,
                            onValueChange = { adjust = adjust.copy(straightenDeg = StudioPhotoMath.clampStraighten(it)) },
                            valueRange = -45f..45f,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "0°",
                            color = StudioColors.Cyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable {
                                    pushPhotoUndo()
                                    StudioHaptics.tick(context)
                                    adjust = adjust.copy(straightenDeg = 0f)
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
                PhotoTab.FRAME -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Border", color = StudioColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.width(56.dp))
                        Slider(value = frameConfig.thicknessNorm, onValueChange = { frameConfig = frameConfig.copy(thicknessNorm = it) }, valueRange = 0f..0.08f, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Corners", color = StudioColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.width(56.dp))
                        Slider(value = frameConfig.cornerNorm, onValueChange = { frameConfig = frameConfig.copy(cornerNorm = it) }, valueRange = 0f..0.16f, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Color", color = StudioColors.TextSecondary, fontSize = 11.sp)
                        listOf(Color.White, StudioColors.BgObsidian, StudioColors.Cyan, StudioColors.Amber, StudioColors.Violet).forEach { col ->
                            val argb = col.toArgb()
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .border(if (frameConfig.colorArgb == argb) 2.dp else 1.dp, StudioColors.Cyan, CircleShape)
                                    .clickable { StudioHaptics.tap(context); frameConfig = frameConfig.copy(colorArgb = argb) }
                            )
                        }
                    }
                }
                PhotoTab.TEXT -> {
                    val sel = textLayers.firstOrNull { it.id == selectedTextId }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            onClick = {
                                StudioHaptics.tap(context)
                                val layer = PhotoTextLayer(text = "NEXORA", yNorm = 0.5f)
                                textLayers = textLayers + layer
                                selectedTextId = layer.id
                            }
                        ) { Text("+ Add Text", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        if (sel != null) {
                            OutlinedButton(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = {
                                    StudioHaptics.tap(context)
                                    textLayers = textLayers.map { if (it.id == sel.id) it.copy(bold = !it.bold) else it }
                                }
                            ) { Text(if (sel.bold) "Bold ON" else "Bold", fontSize = 11.sp) }
                            OutlinedButton(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = {
                                    StudioHaptics.tap(context)
                                    textLayers = textLayers.map { if (it.id == sel.id) it.copy(strokeEnabled = !it.strokeEnabled) else it }
                                }
                            ) { Text(if (sel.strokeEnabled) "Stroke ON" else "Stroke", fontSize = 11.sp) }
                            TextButton(onClick = {
                                StudioHaptics.heavy(context)
                                textLayers = textLayers.filterNot { it.id == sel.id }
                                selectedTextId = textLayers.lastOrNull()?.id
                            }) { Text("Delete", color = StudioColors.Danger, fontSize = 11.sp) }
                        }
                    }
                    if (sel != null) {
                        OutlinedTextField(
                            value = sel.text,
                            onValueChange = { txt ->
                                textLayers = textLayers.map { if (it.id == sel.id) it.copy(text = txt) else it }
                            },
                            singleLine = true,
                            label = { Text("Text", fontSize = 11.sp) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(Color.White, StudioColors.Cyan, StudioColors.Amber, Color.Black, StudioColors.Danger, StudioColors.Violet).forEach { col ->
                                val argb = col.toArgb()
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(if (sel.colorArgb == argb) 2.dp else 1.dp, StudioColors.Cyan, CircleShape)
                                        .clickable {
                                            StudioHaptics.tap(context)
                                            textLayers = textLayers.map { if (it.id == sel.id) it.copy(colorArgb = argb) else it }
                                        }
                                )
                            }
                            Slider(
                                value = sel.sizeRatio,
                                onValueChange = { sr -> textLayers = textLayers.map { if (it.id == sel.id) it.copy(sizeRatio = sr) else it } },
                                valueRange = 0.03f..0.18f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                PhotoTab.STICKERS -> {
                    val sel = shapeLayers.firstOrNull { it.id == selectedShapeId }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhotoShapeKind.values().forEach { kind ->
                            FilterChip(
                                selected = sel?.kind == kind,
                                onClick = {
                                    pushPhotoUndo()
                                    StudioHaptics.tap(context)
                                    val layer = PhotoShapeLayer(kind = kind)
                                    shapeLayers = shapeLayers + layer
                                    selectedShapeId = layer.id
                                },
                                label = { Text(kind.label, fontSize = 11.sp) }
                            )
                        }
                    }
                    if (sel != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(StudioColors.Cyan, StudioColors.Danger, StudioColors.Amber, Color.White, StudioColors.Violet, StudioColors.Emerald).forEach { col ->
                                val argb = col.toArgb()
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(if (sel.colorArgb == argb) 2.dp else 1.dp, Color.White, CircleShape)
                                        .clickable {
                                            StudioHaptics.tap(context)
                                            shapeLayers = shapeLayers.map { if (it.id == sel.id) it.copy(colorArgb = argb) else it }
                                        }
                                )
                            }
                            Slider(
                                value = sel.sizeRatio,
                                onValueChange = { sr -> shapeLayers = shapeLayers.map { if (it.id == sel.id) it.copy(sizeRatio = sr) else it } },
                                valueRange = 0.08f..0.42f,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                pushPhotoUndo()
                                StudioHaptics.tap(context)
                                val copy = sel.copy(
                                    id = java.util.UUID.randomUUID().toString(),
                                    xNorm = (sel.xNorm + 0.04f).coerceIn(0.05f, 0.95f),
                                    yNorm = (sel.yNorm + 0.04f).coerceIn(0.05f, 0.95f)
                                )
                                shapeLayers = shapeLayers + copy
                                selectedShapeId = copy.id
                            }) { Text("Dup", color = StudioColors.Cyan, fontSize = 11.sp) }
                            TextButton(onClick = {
                                pushPhotoUndo()
                                StudioHaptics.heavy(context)
                                shapeLayers = shapeLayers.filterNot { it.id == sel.id }
                                selectedShapeId = shapeLayers.lastOrNull()?.id
                            }) { Text("Del", color = StudioColors.Danger, fontSize = 11.sp) }
                        }
                    }
                }
                PhotoTab.RETOUCH -> {
                    Text(
                        "Offline Portrait Retouch (Google ML Kit Face Detection)",
                        color = StudioColors.TextMuted,
                        fontSize = 10.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Strength ${(retouchStrength * 100).toInt()}%", color = StudioColors.TextSecondary, fontSize = 10.sp, modifier = Modifier.width(84.dp))
                        Slider(value = retouchStrength, onValueChange = { retouchStrength = it }, valueRange = 0.1f..1f, modifier = Modifier.weight(1f))
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RetouchMode.values().forEach { mode ->
                            Button(
                                enabled = !busy && workingBitmap != null,
                                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SurfaceElevated, contentColor = StudioColors.TextPrimary),
                                onClick = {
                                    val src = workingBitmap ?: return@Button
                                    previousBitmap = src.copy(Bitmap.Config.ARGB_8888, false)
                                    busy = true
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            StudioFaceRetouch.applyRetouch(src, mode, retouchStrength)
                                        }
                                        busy = false
                                        res.onSuccess { (bmp, faceCount) ->
                                            if (faceCount == 0) {
                                                Toast.makeText(context, "No face detected in photo.", Toast.LENGTH_SHORT).show()
                                            } else {
                                                workingBitmap = bmp
                                                StudioHaptics.heavy(context)
                                                Toast.makeText(context, "${mode.label} applied ($faceCount face${if (faceCount > 1) "s" else ""})", Toast.LENGTH_SHORT).show()
                                            }
                                        }.onFailure { err ->
                                            Toast.makeText(context, err.localizedMessage ?: "Retouch failed", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            ) { Text(mode.label, fontSize = 11.sp) }
                        }
                        if (previousBitmap != null) {
                            TextButton(onClick = {
                                StudioHaptics.tap(context)
                                workingBitmap = previousBitmap
                                previousBitmap = null
                            }) { Text("Undo", color = StudioColors.Cyan, fontSize = 11.sp) }
                        }
                    }
                }
                PhotoTab.CUTOUT -> {
                    // Manual Mask Erase / Restore Brush right on top of ML Kit cutout
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        MaskBrushMode.values().forEach { bm ->
                            FilterChip(
                                selected = maskBrushMode == bm,
                                onClick = { StudioHaptics.tap(context); maskBrushMode = bm },
                                label = { Text("Brush: ${bm.label}", fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioColors.Cyan,
                                    selectedLabelColor = StudioColors.BgObsidian
                                )
                            )
                        }
                        if (previousBitmap != null) {
                            TextButton(onClick = {
                                StudioHaptics.tap(context)
                                workingBitmap = previousBitmap
                                previousBitmap = null
                            }) { Text("Undo", color = StudioColors.Cyan, fontSize = 10.sp) }
                        }
                    }
                    if (maskBrushMode != MaskBrushMode.OFF) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Size ${maskBrushSize.toInt()}", color = StudioColors.TextSecondary, fontSize = 10.sp, modifier = Modifier.width(56.dp))
                            Slider(value = maskBrushSize, onValueChange = { maskBrushSize = it }, valueRange = 18f..110f, modifier = Modifier.weight(1f))
                        }
                    }
                    val strokeOpts = listOf(
                        Triple("None", 0, android.graphics.Color.TRANSPARENT),
                        Triple("White", 12, android.graphics.Color.WHITE),
                        Triple("Cyan", 12, android.graphics.Color.rgb(34, 211, 238)),
                        Triple("Yellow", 12, android.graphics.Color.rgb(250, 204, 21))
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        strokeOpts.forEachIndexed { idx, (lbl, _, _) ->
                            FilterChip(
                                selected = strokeIdx == idx,
                                onClick = { StudioHaptics.tap(context); strokeIdx = idx },
                                label = { Text("Border: $lbl", fontSize = 10.sp) }
                            )
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BgCutoutStyle.values().forEach { style ->
                            Button(
                                enabled = !busy && workingBitmap != null,
                                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SurfaceElevated, contentColor = StudioColors.TextPrimary),
                                onClick = {
                                    val src = workingBitmap ?: return@Button
                                    val (_, sPx, sCol) = strokeOpts[strokeIdx]
                                    busy = true
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            NexoraOfflineBgRemover.removeBackground(src, style, strokeWidthPx = sPx, strokeColor = sCol)
                                        }
                                        busy = false
                                        res.onSuccess {
                                            workingBitmap = it
                                            StudioHaptics.heavy(context)
                                            Toast.makeText(context, "${style.label} applied!", Toast.LENGTH_SHORT).show()
                                        }.onFailure { err ->
                                            Toast.makeText(context, err.localizedMessage ?: "Cutout failed", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            ) { Text(style.label, fontSize = 11.sp) }
                        }
                    }
                }
                PhotoTab.DRAW -> {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DrawBrushStyle.values().forEach { bs ->
                            FilterChip(
                                selected = brushStyle == bs,
                                onClick = { StudioHaptics.tap(context); brushStyle = bs },
                                label = { Text(bs.label, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioColors.Cyan,
                                    selectedLabelColor = StudioColors.BgObsidian
                                )
                            )
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(StudioColors.Cyan, Color.White, StudioColors.Amber, StudioColors.Danger, StudioColors.Violet).forEach { col ->
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(if (brushColor == col.toArgb()) 2.dp else 0.dp, Color.White, CircleShape)
                                        .clickable { StudioHaptics.tap(context); brushColor = col.toArgb() }
                                )
                            }
                        }
                        TextButton(onClick = { if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) }) {
                            Text("Undo", color = StudioColors.Cyan, fontSize = 12.sp)
                        }
                    }
                    Slider(value = brushWidth, onValueChange = { brushWidth = it }, valueRange = 4f..32f)
                }
                PhotoTab.EXPORT -> {
                    val previewBmp = renderedPreview
                    val outDims = previewBmp?.let { StudioPhotoMath.computeExportDimensions(it.width, it.height, exportScale) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PNG", "JPEG", "WEBP").forEach { fmt ->
                            FilterChip(
                                selected = exportFormat == fmt,
                                onClick = { StudioHaptics.tap(context); exportFormat = fmt },
                                label = { Text(fmt, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhotoExportScale.values().forEach { sc ->
                            FilterChip(
                                selected = exportScale == sc,
                                onClick = { StudioHaptics.tap(context); exportScale = sc },
                                label = { Text(sc.label, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = StudioColors.CyanSoftBg,
                                    selectedLabelColor = StudioColors.Cyan
                                )
                            )
                        }
                    }
                    if (outDims != null) {
                        Text("Output: ${outDims.first} × ${outDims.second} px · No watermark", color = StudioColors.TextMuted, fontSize = 10.sp)
                    }
                    if (exportFormat != "PNG") {
                        Text("Quality: $exportQuality%", color = StudioColors.TextMuted, fontSize = 11.sp)
                        Slider(value = exportQuality.toFloat(), onValueChange = { exportQuality = it.toInt() }, valueRange = 50f..100f)
                    }
                    Button(
                        enabled = !busy && previewBmp != null,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                        onClick = {
                            val bmp = previewBmp ?: return@Button
                            busy = true
                            scope.launch {
                                val saved = withContext(Dispatchers.IO) {
                                    val (tw, th) = StudioPhotoMath.computeExportDimensions(bmp.width, bmp.height, exportScale)
                                    val toSave = if (tw == bmp.width && th == bmp.height) bmp else Bitmap.createScaledBitmap(bmp, tw, th, true)
                                    val res = savePhotoToGallery(context, toSave, exportFormat, exportQuality)
                                    if (toSave !== bmp) toSave.recycle()
                                    res
                                }
                                busy = false
                                saved.onSuccess { (uri, mime) ->
                                    StudioHaptics.heavy(context)
                                    Toast.makeText(context, "Saved to Pictures/NEXORA!", Toast.LENGTH_SHORT).show()
                                    StudioShare.shareMedia(context, uri, mime, "Share Edited Photo")
                                }.onFailure { err ->
                                    Toast.makeText(context, err.localizedMessage ?: "Export failed", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save & Share ($exportFormat)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Bottom Vector Tab Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .background(StudioColors.BgObsidian)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                PhotoTab.FILTERS to Icons.Rounded.AutoAwesome,
                PhotoTab.ADJUST to Icons.Rounded.Tune,
                PhotoTab.CROP to Icons.Rounded.CropRotate,
                PhotoTab.FRAME to Icons.Rounded.FilterFrames,
                PhotoTab.TEXT to Icons.Rounded.TextFields,
                PhotoTab.STICKERS to Icons.Rounded.Category,
                PhotoTab.RETOUCH to Icons.Rounded.FaceRetouchingNatural,
                PhotoTab.CUTOUT to Icons.Rounded.ContentCut,
                PhotoTab.DRAW to Icons.Rounded.Brush,
                PhotoTab.EXPORT to Icons.Rounded.SaveAlt
            ).forEach { (tab, icon) ->
                val sel = activeTab == tab
                Column(
                    modifier = Modifier
                        .widthIn(min = 62.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) StudioColors.CyanSoftBg else Color.Transparent)
                        .clickable {
                            StudioHaptics.tap(context)
                            activeTab = tab
                        }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(icon, tab.label, tint = if (sel) StudioColors.Cyan else StudioColors.TextSecondary, modifier = Modifier.size(20.dp))
                    Text(tab.label, color = if (sel) StudioColors.Cyan else StudioColors.TextMuted, fontSize = 10.sp)
                }
            }
        }
    }
}

private fun decodeSafeBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
    var sample = 1
    while (maxOf(opts.outWidth, opts.outHeight) / sample > maxSide * 2) sample *= 2
    val real = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, real) }
}.getOrNull()

private fun renderPhotoComposite(
    raw: Bitmap,
    filter: FilterPreset,
    intensity: Float,
    creativeFx: PhotoCreativeFx,
    activeLut: V9ParsedLut?,
    lutIntensity: Float,
    adjust: PhotoAdjustState,
    frame: PhotoFrameConfig,
    texts: List<PhotoTextLayer>,
    shapes: List<PhotoShapeLayer>,
    strokes: List<DrawStroke>
): Bitmap {
    val src = if (kotlin.math.abs(adjust.straightenDeg) > 0.3f) {
        rotateBitmap(raw, StudioPhotoMath.clampStraighten(adjust.straightenDeg))
    } else raw

    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)

    val minSide = minOf(src.width, src.height).toFloat()
    val borderPx = (frame.thicknessNorm.coerceIn(0f, 0.08f) * minSide)
    val cornerPx = (frame.cornerNorm.coerceIn(0f, 0.16f) * minSide)

    if (borderPx > 0.5f) {
        canvas.drawColor(frame.colorArgb)
    }

    val dstRect = RectF(borderPx, borderPx, src.width - borderPx, src.height - borderPx)
    if (cornerPx > 0.5f) {
        val clip = AndroidPath().apply { addRoundRect(dstRect, cornerPx, cornerPx, AndroidPath.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)
    }

    val baseMatrix = NexoraLiveColorFilterEngine.buildCombinedMatrix(
        filterName = filter.name,
        filterIntensity = intensity,
        brightness = StudioPhotoMath.effectiveBrightness(adjust.brightness, adjust.exposure, adjust.fade),
        contrastDelta = StudioPhotoMath.effectiveContrast(adjust.contrast, adjust.fade, adjust.clarity),
        saturationDelta = adjust.saturation,
        warmthValue = adjust.warmth,
        autoEnhance = false,
        fxPresetId = ""
    )
    val hasTintHue = kotlin.math.abs(adjust.tint) > 0.01f || kotlin.math.abs(adjust.hueDeg) > 0.5f
    val combinedMatrix = when {
        baseMatrix != null && hasTintHue -> NexoraLiveColorFilterEngine.multiply(StudioPhotoMath.tintAndHueMatrix(adjust.tint, adjust.hueDeg), baseMatrix)
        hasTintHue -> StudioPhotoMath.tintAndHueMatrix(adjust.tint, adjust.hueDeg)
        else -> baseMatrix
    }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        if (combinedMatrix != null) colorFilter = ColorMatrixColorFilter(ColorMatrix(combinedMatrix))
    }
    canvas.drawBitmap(src, null, dstRect, paint)

    // Real 3D .cube LUT, Shadow/Highlight, Vibrance & Film Grain pixel pass when active
    val needsPixelPass = (activeLut != null && lutIntensity > 0.02f) ||
        kotlin.math.abs(adjust.shadows) > 0.02f ||
        kotlin.math.abs(adjust.highlights) > 0.02f ||
        kotlin.math.abs(adjust.vibrance) > 0.02f ||
        adjust.grain > 0.02f
    if (needsPixelPass) {
        val w = out.width
        val h = out.height
        val px = IntArray(w * h)
        out.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val c = px[i]
            val a = (c ushr 24) and 0xFF
            if (a == 0) continue
            var r = ((c ushr 16) and 0xFF) / 255f
            var g = ((c ushr 8) and 0xFF) / 255f
            var b = (c and 0xFF) / 255f
            if (activeLut != null && lutIntensity > 0.02f) {
                val mapped = NexoraV9LutLoader.evaluateRgb(activeLut, r, g, b, lutIntensity)
                r = mapped[0]; g = mapped[1]; b = mapped[2]
            }
            if (kotlin.math.abs(adjust.shadows) > 0.02f || kotlin.math.abs(adjust.highlights) > 0.02f) {
                val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0.001f, 1f)
                val targetLuma = StudioPhotoMath.applyShadowHighlight(luma, adjust.shadows, adjust.highlights)
                val gain = (targetLuma / luma).coerceIn(0.3f, 2.2f)
                r = (r * gain).coerceIn(0f, 1f)
                g = (g * gain).coerceIn(0f, 1f)
                b = (b * gain).coerceIn(0f, 1f)
            }
            if (kotlin.math.abs(adjust.vibrance) > 0.02f) {
                val vg = StudioPhotoMath.vibranceGain(r, g, b, adjust.vibrance)
                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                r = (luma + (r - luma) * vg).coerceIn(0f, 1f)
                g = (luma + (g - luma) * vg).coerceIn(0f, 1f)
                b = (luma + (b - luma) * vg).coerceIn(0f, 1f)
            }
            if (adjust.grain > 0.02f) {
                val gn = StudioPhotoMath.deterministicGrain(i, adjust.grain)
                r = (r + gn).coerceIn(0f, 1f)
                g = (g + gn).coerceIn(0f, 1f)
                b = (b + gn).coerceIn(0f, 1f)
            }
            px[i] = (a shl 24) or ((r * 255f).toInt().coerceIn(0, 255) shl 16) or
                ((g * 255f).toInt().coerceIn(0, 255) shl 8) or (b * 255f).toInt().coerceIn(0, 255)
        }
        out.setPixels(px, 0, w, 0, 0, w, h)
    }

    // Real Creative FX (Pixelate / RGB Split / Posterize / Invert)
    if (creativeFx != PhotoCreativeFx.NONE) {
        val w = out.width
        val h = out.height
        when (creativeFx) {
            PhotoCreativeFx.PIXELATE -> {
                val block = (minOf(w, h) / 42).coerceIn(6, 36)
                val sw = (w / block).coerceAtLeast(8)
                val sh = (h / block).coerceAtLeast(8)
                val tiny = Bitmap.createScaledBitmap(out, sw, sh, false)
                val pix = Bitmap.createScaledBitmap(tiny, w, h, false)
                tiny.recycle()
                canvas.drawBitmap(pix, 0f, 0f, null)
                pix.recycle()
            }
            PhotoCreativeFx.RGB_SPLIT -> {
                val srcPx = IntArray(w * h)
                val dstPx = IntArray(w * h)
                out.getPixels(srcPx, 0, w, 0, 0, w, h)
                val shift = (w / 95).coerceIn(4, 18)
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val rx = (x + shift).coerceIn(0, w - 1)
                        val bx = (x - shift).coerceIn(0, w - 1)
                        val c = srcPx[row + x]
                        val a = c and 0xFF000000.toInt()
                        val r = srcPx[row + rx] and 0x00FF0000
                        val g = c and 0x0000FF00
                        val b = srcPx[row + bx] and 0x000000FF
                        dstPx[row + x] = a or r or g or b
                    }
                }
                out.setPixels(dstPx, 0, w, 0, 0, w, h)
            }
            PhotoCreativeFx.POSTERIZE -> {
                val px = IntArray(w * h)
                out.getPixels(px, 0, w, 0, 0, w, h)
                for (i in px.indices) {
                    val c = px[i]
                    val a = c and 0xFF000000.toInt()
                    val r = StudioPhotoMath.posterizeChannel((c ushr 16) and 0xFF, 5)
                    val g = StudioPhotoMath.posterizeChannel((c ushr 8) and 0xFF, 5)
                    val b = StudioPhotoMath.posterizeChannel(c and 0xFF, 5)
                    px[i] = a or (r shl 16) or (g shl 8) or b
                }
                out.setPixels(px, 0, w, 0, 0, w, h)
            }
            PhotoCreativeFx.INVERT -> {
                val px = IntArray(w * h)
                out.getPixels(px, 0, w, 0, 0, w, h)
                for (i in px.indices) {
                    val c = px[i]
                    val a = c and 0xFF000000.toInt()
                    val r = 255 - ((c ushr 16) and 0xFF)
                    val g = 255 - ((c ushr 8) and 0xFF)
                    val b = 255 - (c and 0xFF)
                    px[i] = a or (r shl 16) or (g shl 8) or b
                }
                out.setPixels(px, 0, w, 0, 0, w, h)
            }
            PhotoCreativeFx.NONE -> Unit
        }
    }

    // Real Selective Focus Blur (sharp center circle + soft downscaled background blur)
    if (adjust.focusBlur > 0.04f) {
        val factor = (4 + (adjust.focusBlur * 18f).toInt()).coerceIn(4, 24)
        val sw = (out.width / factor).coerceAtLeast(8)
        val sh = (out.height / factor).coerceAtLeast(8)
        val small = Bitmap.createScaledBitmap(out, sw, sh, true)
        val blurred = Bitmap.createScaledBitmap(small, out.width, out.height, true)
        small.recycle()
        val sharpCopy = out.copy(Bitmap.Config.ARGB_8888, false)
        canvas.drawBitmap(blurred, 0f, 0f, null)
        blurred.recycle()
        val focusRadius = minSide * (0.48f - adjust.focusBlur * 0.16f).coerceIn(0.24f, 0.50f)
        val clipCircle = AndroidPath().apply {
            addCircle(out.width / 2f, out.height / 2f, focusRadius, AndroidPath.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipCircle)
        canvas.drawBitmap(sharpCopy, 0f, 0f, null)
        canvas.restore()
        sharpCopy.recycle()
    }

    // Real Radial Vignette
    if (adjust.vignette > 0.02f) {
        val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                out.width / 2f,
                out.height / 2f,
                maxOf(out.width, out.height) * 0.68f,
                intArrayOf(android.graphics.Color.TRANSPARENT, android.graphics.Color.argb((adjust.vignette * 210f).toInt().coerceIn(0, 220), 0, 0, 0)),
                floatArrayOf(0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(dstRect, vigPaint)
    }

    if (cornerPx > 0.5f) canvas.restore()

    // Baked Drawing Strokes (Brush / Highlighter / Neon) — true 1:1 preview & export parity!
    strokes.forEach { st ->
        if (st.normPoints.size < 2) return@forEach
        val path = AndroidPath().apply {
            st.normPoints.forEachIndexed { idx, pt ->
                val x = pt.x * out.width
                val y = pt.y * out.height
                if (idx == 0) moveTo(x, y) else lineTo(x, y)
            }
        }
        val strokePx = (st.widthNorm * minSide).coerceAtLeast(3f)
        when (st.style) {
            DrawBrushStyle.BRUSH -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.colorArgb
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(path, p)
            }
            DrawBrushStyle.HIGHLIGHTER -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.colorArgb
                    alpha = 96
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx * 1.9f
                    strokeCap = Paint.Cap.SQUARE
                    strokeJoin = Paint.Join.BEVEL
                }
                canvas.drawPath(path, p)
            }
            DrawBrushStyle.NEON -> {
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.colorArgb
                    alpha = 115
                    style = Paint.Style.STROKE
                    strokeWidth = strokePx * 2.2f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = (strokePx * 0.55f).coerceAtLeast(2f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                canvas.drawPath(path, glow)
                canvas.drawPath(path, core)
            }
        }
    }

    // Vector Stickers / Shapes / Creator CTA Badges baked identically into preview & export
    shapes.forEach { sh ->
        val sz = (sh.sizeRatio * minSide).coerceAtLeast(24f)
        val cx = sh.xNorm * out.width
        val cy = sh.yNorm * out.height
        val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sh.colorArgb; style = Paint.Style.FILL }
        when (sh.kind) {
            PhotoShapeKind.CIRCLE -> canvas.drawCircle(cx, cy, sz / 2f, sPaint)
            PhotoShapeKind.BOX -> canvas.drawRoundRect(RectF(cx - sz / 2f, cy - sz / 2f, cx + sz / 2f, cy + sz / 2f), sz * 0.18f, sz * 0.18f, sPaint)
            PhotoShapeKind.STAR -> {
                val starPath = AndroidPath()
                val outer = sz / 2f
                val inner = outer * 0.45f
                for (i in 0 until 10) {
                    val ang = Math.toRadians((i * 36.0) - 90.0)
                    val rad = if (i % 2 == 0) outer else inner
                    val px = cx + (kotlin.math.cos(ang) * rad).toFloat()
                    val py = cy + (kotlin.math.sin(ang) * rad).toFloat()
                    if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                }
                starPath.close()
                canvas.drawPath(starPath, sPaint)
            }
            PhotoShapeKind.BADGE_SUB, PhotoShapeKind.BADGE_NEW, PhotoShapeKind.BADGE_PRO -> {
                val bw = sz * 1.45f
                val bh = sz * 0.62f
                canvas.drawRoundRect(RectF(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f), bh * 0.35f, bh * 0.35f, sPaint)
                val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (sh.colorArgb == android.graphics.Color.WHITE) android.graphics.Color.BLACK else android.graphics.Color.WHITE
                    textSize = bh * 0.48f
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(sh.kind.label, cx, cy + bh * 0.17f, labelPaint)
            }
        }
    }

    // Text Layers baked identically into preview & export (with optional Outline Stroke!)
    texts.forEach { t ->
        val txtSize = (t.sizeRatio * minSide).coerceAtLeast(18f)
        val cx = t.xNorm * out.width
        val cy = t.yNorm * out.height
        canvas.save()
        canvas.rotate(t.rotationDeg, cx, cy)
        if (t.strokeEnabled) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = t.strokeColorArgb
                textSize = txtSize
                textAlign = Paint.Align.CENTER
                typeface = if (t.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                style = Paint.Style.STROKE
                strokeWidth = (txtSize * 0.14f).coerceAtLeast(3f)
                strokeJoin = Paint.Join.ROUND
            }
            canvas.drawText(t.text, cx, cy, strokePaint)
        }
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = t.colorArgb
            textSize = txtSize
            textAlign = Paint.Align.CENTER
            typeface = if (t.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setShadowLayer(6f, 0f, 2f, android.graphics.Color.argb(140, 0, 0, 0))
        }
        canvas.drawText(t.text, cx, cy, txtPaint)
        canvas.restore()
    }
    return out
}

private fun cropCenterRatio(src: Bitmap, targetRatio: Float): Bitmap {
    val curRatio = src.width.toFloat() / src.height.coerceAtLeast(1)
    val (cw, ch) = if (curRatio > targetRatio) {
        (src.height * targetRatio).toInt().coerceIn(1, src.width) to src.height
    } else {
        src.width to (src.width / targetRatio).toInt().coerceIn(1, src.height)
    }
    val x = ((src.width - cw) / 2).coerceAtLeast(0)
    val y = ((src.height - ch) / 2).coerceAtLeast(0)
    return Bitmap.createBitmap(src, x, y, cw, ch)
}

private fun rotateBitmap(src: Bitmap, deg: Float): Bitmap =
    Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postRotate(deg) }, true)

private fun flipBitmap(src: Bitmap, horizontal: Boolean): Bitmap =
    Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply {
        postScale(if (horizontal) -1f else 1f, if (horizontal) 1f else -1f)
    }, true)

/**
 * Applies a pixel-accurate Erase (alpha clear) or Restore (shader copy from original)
 * circular brush dab mapped cleanly from ContentScale.Fit preview coordinates.
 */
private fun applyMaskBrushDab(
    current: Bitmap,
    original: Bitmap?,
    touchPos: Offset,
    boxSize: IntSize,
    mode: MaskBrushMode,
    radiusPx: Float
): Bitmap {
    if (boxSize.width <= 0 || boxSize.height <= 0) return current
    val scale = minOf(boxSize.width.toFloat() / current.width, boxSize.height.toFloat() / current.height)
    val drawW = current.width * scale
    val drawH = current.height * scale
    val offX = (boxSize.width - drawW) / 2f
    val offY = (boxSize.height - drawH) / 2f
    val bx = ((touchPos.x - offX) / scale).coerceIn(0f, current.width.toFloat())
    val by = ((touchPos.y - offY) / scale).coerceIn(0f, current.height.toFloat())

    val mutable = current.copy(Bitmap.Config.ARGB_8888, true)
    val canvas = AndroidCanvas(mutable)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    when (mode) {
        MaskBrushMode.ERASE -> {
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            canvas.drawCircle(bx, by, radiusPx, paint)
        }
        MaskBrushMode.RESTORE -> {
            val orig = original ?: return current
            val scaledOrig = if (orig.width == mutable.width && orig.height == mutable.height) orig
            else Bitmap.createScaledBitmap(orig, mutable.width, mutable.height, true)
            paint.shader = BitmapShader(scaledOrig, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            canvas.drawCircle(bx, by, radiusPx, paint)
            if (scaledOrig !== orig) scaledOrig.recycle()
        }
        MaskBrushMode.OFF -> Unit
    }
    return mutable
}

private fun renderSplitCompareBitmap(original: Bitmap, edited: Bitmap, fraction: Float): Bitmap {
    val w = edited.width.coerceAtLeast(1)
    val h = edited.height.coerceAtLeast(1)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    canvas.drawBitmap(edited, 0f, 0f, null)
    val splitX = (w * fraction.coerceIn(0.05f, 0.95f))
    val scaledOrig = if (original.width == w && original.height == h) original else Bitmap.createScaledBitmap(original, w, h, true)
    canvas.save()
    canvas.clipRect(0f, 0f, splitX, h.toFloat())
    canvas.drawBitmap(scaledOrig, 0f, 0f, null)
    canvas.restore()
    if (scaledOrig !== original) scaledOrig.recycle()
    return out
}

private fun savePhotoToGallery(context: Context, bmp: Bitmap, format: String, quality: Int): Result<Pair<Uri, String>> = runCatching {
    val (ext, mime, comp) = when (format) {
        "JPEG" -> Triple("jpg", "image/jpeg", Bitmap.CompressFormat.JPEG)
        "WEBP" -> Triple("webp", "image/webp", if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP)
        else -> Triple("png", "image/png", Bitmap.CompressFormat.PNG)
    }
    val name = "NEXORA_Photo_${System.currentTimeMillis()}.$ext"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NEXORA")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create image file")
        context.contentResolver.openOutputStream(uri)?.use { out ->
            if (!bmp.compress(comp, quality.coerceIn(50, 100), out)) error("Compression failed")
        }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        uri to mime
    } else {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NEXORA").apply { mkdirs() }
        val file = File(dir, name)
        FileOutputStream(file).use { bmp.compress(comp, quality.coerceIn(50, 100), it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        uri to mime
    }
}
