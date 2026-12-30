package com.acf.standalone.studio.photo

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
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
import com.acf.standalone.v9.engine.NexoraV9LutLoader
import com.acf.standalone.v9.engine.V9ParsedLut
import com.acf.standalone.v9.ui.FilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private const val RECIPE_PREFS = "nexora_v11_photo_recipes"
private const val KEY_RECIPES = "recipes_json"

private fun loadPhotoRecipes(context: Context): List<PhotoRecipe> {
    val raw = context.getSharedPreferences(RECIPE_PREFS, Context.MODE_PRIVATE).getString(KEY_RECIPES, "[]").orEmpty()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val adj = o.optJSONObject("adj") ?: JSONObject()
                add(
                    PhotoRecipe(
                        id = o.optString("id"),
                        name = o.optString("name", "Look"),
                        filterName = o.optString("filterName", FilterPreset.NONE.name),
                        filterIntensity = o.optDouble("filterIntensity", 0.8).toFloat(),
                        creativeFxName = o.optString("creativeFxName", PhotoCreativeFx.NONE.name),
                        adjust = PhotoAdjustState(
                            brightness = adj.optDouble("brightness", 0.0).toFloat(),
                            contrast = adj.optDouble("contrast", 0.0).toFloat(),
                            saturation = adj.optDouble("saturation", 0.0).toFloat(),
                            warmth = adj.optDouble("warmth", 0.0).toFloat(),
                            exposure = adj.optDouble("exposure", 0.0).toFloat(),
                            shadows = adj.optDouble("shadows", 0.0).toFloat(),
                            highlights = adj.optDouble("highlights", 0.0).toFloat(),
                            tint = adj.optDouble("tint", 0.0).toFloat(),
                            hueDeg = adj.optDouble("hueDeg", 0.0).toFloat(),
                            fade = adj.optDouble("fade", 0.0).toFloat(),
                            vignette = adj.optDouble("vignette", 0.0).toFloat(),
                            focusBlur = adj.optDouble("focusBlur", 0.0).toFloat(),
                            grain = adj.optDouble("grain", 0.0).toFloat(),
                            vibrance = adj.optDouble("vibrance", 0.0).toFloat(),
                            clarity = adj.optDouble("clarity", 0.0).toFloat(),
                            straightenDeg = adj.optDouble("straightenDeg", 0.0).toFloat()
                        )
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

private fun savePhotoRecipes(context: Context, list: List<PhotoRecipe>) {
    val arr = JSONArray()
    list.take(20).forEach { r ->
        arr.put(JSONObject().apply {
            put("id", r.id)
            put("name", r.name)
            put("filterName", r.filterName)
            put("filterIntensity", r.filterIntensity.toDouble())
            put("creativeFxName", r.creativeFxName)
            put("adj", JSONObject().apply {
                put("brightness", r.adjust.brightness.toDouble())
                put("contrast", r.adjust.contrast.toDouble())
                put("saturation", r.adjust.saturation.toDouble())
                put("warmth", r.adjust.warmth.toDouble())
                put("exposure", r.adjust.exposure.toDouble())
                put("shadows", r.adjust.shadows.toDouble())
                put("highlights", r.adjust.highlights.toDouble())
                put("tint", r.adjust.tint.toDouble())
                put("hueDeg", r.adjust.hueDeg.toDouble())
                put("fade", r.adjust.fade.toDouble())
                put("vignette", r.adjust.vignette.toDouble())
                put("focusBlur", r.adjust.focusBlur.toDouble())
                put("grain", r.adjust.grain.toDouble())
                put("vibrance", r.adjust.vibrance.toDouble())
                put("clarity", r.adjust.clarity.toDouble())
                put("straightenDeg", r.adjust.straightenDeg.toDouble())
            })
        })
    }
    context.getSharedPreferences(RECIPE_PREFS, Context.MODE_PRIVATE).edit().putString(KEY_RECIPES, arr.toString()).apply()
}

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
    var savedRecipes by remember { mutableStateOf(loadPhotoRecipes(context)) }
    var showSaveRecipeDialog by remember { mutableStateOf(false) }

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

    val cutoutStrokeOpts = remember {
        listOf(
            Triple("None", 0, android.graphics.Color.TRANSPARENT),
            Triple("White", 12, android.graphics.Color.WHITE),
            Triple("Cyan", 12, android.graphics.Color.rgb(34, 211, 238)),
            Triple("Yellow", 12, android.graphics.Color.rgb(250, 204, 21))
        )
    }
    val customBgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { bgUri ->
        val src = workingBitmap
        if (bgUri != null && src != null) {
            val (_, sPx, sCol) = cutoutStrokeOpts[strokeIdx.coerceIn(0, cutoutStrokeOpts.lastIndex)]
            previousBitmap = src.copy(Bitmap.Config.ARGB_8888, false)
            busy = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val bgBmp = StudioPhotoRenderer.decodeSafeBitmap(context, bgUri, 1600)
                            ?: error("Could not read background photo")
                        val cutout = NexoraOfflineBgRemover.removeBackground(
                            src,
                            BgCutoutStyle.TRANSPARENT,
                            strokeWidthPx = sPx,
                            strokeColor = sCol
                        ).getOrThrow()
                        val merged = StudioPhotoRenderer.compositeCutoutOnBackground(cutout, bgBmp)
                        if (cutout !== src) cutout.recycle()
                        bgBmp.recycle()
                        merged
                    }
                }
                busy = false
                res.onSuccess {
                    workingBitmap = it
                    StudioHaptics.heavy(context)
                    Toast.makeText(context, "Custom background applied!", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "BG replace failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    var retouchStrength by remember { mutableFloatStateOf(0.65f) }
    var previewBoxSize by remember { mutableStateOf(IntSize.Zero) }
    var exportFormat by remember { mutableStateOf("PNG") }
    var exportScale by remember { mutableStateOf(PhotoExportScale.ORIGINAL) }
    var exportQuality by remember { mutableIntStateOf(95) }

    LaunchedEffect(imageUri) {
        val loaded = withContext(Dispatchers.IO) { StudioPhotoRenderer.decodeSafeBitmap(context, imageUri, 1600) }
        baseBitmap = loaded
        workingBitmap = loaded
    }

    val renderedPreview by remember(workingBitmap, filter, filterIntensity, creativeFx, activeLut, lutIntensity, adjust, frameConfig, textLayers, shapeLayers, strokes, showOriginal) {
        derivedStateOf {
            val src = workingBitmap ?: return@derivedStateOf null
            if (showOriginal) baseBitmap ?: src
            else StudioPhotoRenderer.renderPhotoComposite(src, filter, filterIntensity, creativeFx, activeLut, lutIntensity, adjust, frameConfig, textLayers, shapeLayers, strokes)
        }
    }

    val rgbHistogram by remember(renderedPreview, showHistogram) {
        derivedStateOf {
            val bmp = renderedPreview
            if (!showHistogram || bmp == null || bmp.isRecycled) null
            else {
                val px = IntArray(bmp.width * bmp.height)
                bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                StudioPhotoMath.computeRgbHistogram(px, 32)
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
                                val updated = StudioPhotoRenderer.applyMaskBrushDab(src, baseBitmap, p, previewBoxSize, maskBrushMode, maskBrushSize)
                                workingBitmap = updated
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val src = workingBitmap ?: return@detectDragGestures
                                workingBitmap = StudioPhotoRenderer.applyMaskBrushDab(src, baseBitmap, change.position, previewBoxSize, maskBrushMode, maskBrushSize)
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
                        StudioPhotoRenderer.renderSplitCompareBitmap(origBmp, bmp, splitFraction)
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
            rgbHistogram?.let { hist ->
                Canvas(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(width = 122.dp, height = 52.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(0.75.dp, StudioColors.Cyan.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(4.dp)
                ) {
                    val channels = listOf(
                        hist.red to Color(0xCCEF4444),
                        hist.green to Color(0xCC22C55E),
                        hist.blue to Color(0xCC3B82F6)
                    )
                    channels.forEach { (bins, col) ->
                        if (bins.size < 2) return@forEach
                        val stepX = size.width / (bins.size - 1).coerceAtLeast(1)
                        val p = Path().apply {
                            moveTo(0f, size.height)
                            bins.forEachIndexed { i, v ->
                                lineTo(i * stepX, size.height - (v * size.height).coerceIn(0f, size.height))
                            }
                            lineTo(size.width, size.height)
                            close()
                        }
                        drawPath(p, col.copy(alpha = 0.28f))
                        val line = Path().apply {
                            bins.forEachIndexed { i, v ->
                                val y = size.height - (v * size.height).coerceIn(0f, size.height)
                                if (i == 0) moveTo(0f, y) else lineTo(i * stepX, y)
                            }
                        }
                        drawPath(line, col, style = Stroke(width = 1.6f))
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
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Looks:", color = StudioColors.TextMuted, fontSize = 10.sp)
                        FilterChip(
                            selected = false,
                            onClick = { StudioHaptics.tap(context); showSaveRecipeDialog = true },
                            label = { Text("+ Save Look", fontSize = 10.sp, color = StudioColors.Cyan) }
                        )
                        savedRecipes.forEach { rec ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(StudioColors.SurfaceElevated)
                                    .border(0.75.dp, StudioColors.BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable {
                                        pushPhotoUndo()
                                        StudioHaptics.tap(context)
                                        filter = runCatching { FilterPreset.valueOf(rec.filterName) }.getOrDefault(FilterPreset.NONE)
                                        filterIntensity = rec.filterIntensity
                                        creativeFx = runCatching { PhotoCreativeFx.valueOf(rec.creativeFxName) }.getOrDefault(PhotoCreativeFx.NONE)
                                        adjust = rec.adjust
                                        Toast.makeText(context, "Applied '${rec.name}'", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(rec.name, color = StudioColors.TextPrimary, fontSize = 10.sp)
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Delete look",
                                    tint = StudioColors.TextMuted,
                                    modifier = Modifier.size(13.dp).clickable {
                                        val next = savedRecipes.filterNot { it.id == rec.id }
                                        savedRecipes = next
                                        savePhotoRecipes(context, next)
                                        StudioHaptics.heavy(context)
                                    }
                                )
                            }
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
                                adjust = adjust.copy(
                                    contrast = 0.16f,
                                    vibrance = 0.22f,
                                    shadows = 0.12f,
                                    clarity = 0.18f
                                )
                                Toast.makeText(context, "Auto Enhance applied", Toast.LENGTH_SHORT).show()
                            },
                            label = { Text("Auto", fontSize = 10.sp, color = StudioColors.Cyan) }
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
                                workingBitmap?.let { workingBitmap = StudioPhotoRenderer.cropCenterRatio(it, ratio) }
                            }) { Text(lbl, fontSize = 11.sp) }
                        }
                        OutlinedButton(onClick = {
                            StudioHaptics.tap(context)
                            workingBitmap?.let { workingBitmap = StudioPhotoRenderer.rotateBitmap(it, -90f) }
                        }) { Text("Rotate -90°", fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            StudioHaptics.tap(context)
                            workingBitmap?.let { workingBitmap = StudioPhotoRenderer.rotateBitmap(it, 90f) }
                        }) { Text("Rotate 90°", fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            StudioHaptics.tap(context)
                            workingBitmap?.let { workingBitmap = StudioPhotoRenderer.flipBitmap(it, horizontal = true) }
                        }) { Text("Flip H", fontSize = 11.sp) }
                        OutlinedButton(onClick = {
                            StudioHaptics.tap(context)
                            workingBitmap?.let { workingBitmap = StudioPhotoRenderer.flipBitmap(it, horizontal = false) }
                        }) { Text("Flip V", fontSize = 11.sp) }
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
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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
                            OutlinedButton(
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                onClick = {
                                    StudioHaptics.tap(context)
                                    textLayers = textLayers.map { if (it.id == sel.id) it.copy(bgEnabled = !it.bgEnabled) else it }
                                }
                            ) { Text(if (sel.bgEnabled) "BG ON" else "BG Pill", fontSize = 11.sp) }
                            TextButton(onClick = {
                                pushPhotoUndo()
                                StudioHaptics.tap(context)
                                val copy = sel.copy(
                                    id = java.util.UUID.randomUUID().toString(),
                                    xNorm = (sel.xNorm + 0.04f).coerceIn(0.05f, 0.95f),
                                    yNorm = (sel.yNorm + 0.04f).coerceIn(0.05f, 0.95f)
                                )
                                textLayers = textLayers + copy
                                selectedTextId = copy.id
                            }) { Text("Dup", color = StudioColors.Cyan, fontSize = 11.sp) }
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Rotate ${sel.rotationDeg.toInt()}°", color = StudioColors.TextSecondary, fontSize = 10.sp, modifier = Modifier.width(68.dp))
                            Slider(
                                value = sel.rotationDeg,
                                onValueChange = { deg -> textLayers = textLayers.map { if (it.id == sel.id) it.copy(rotationDeg = deg) else it } },
                                valueRange = -180f..180f,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "0°",
                                color = StudioColors.Cyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    StudioHaptics.tick(context)
                                    textLayers = textLayers.map { if (it.id == sel.id) it.copy(rotationDeg = 0f) else it }
                                }.padding(horizontal = 6.dp, vertical = 4.dp)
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
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cutoutStrokeOpts.forEachIndexed { idx, (lbl, _, _) ->
                            FilterChip(
                                selected = strokeIdx == idx,
                                onClick = { StudioHaptics.tap(context); strokeIdx = idx },
                                label = { Text("Border: $lbl", fontSize = 10.sp) }
                            )
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !busy && workingBitmap != null,
                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                            onClick = {
                                StudioHaptics.tap(context)
                                customBgPicker.launch(arrayOf("image/*"))
                            }
                        ) {
                            Icon(Icons.Rounded.Image, null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Photo BG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            enabled = !busy && workingBitmap != null,
                            colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Violet, contentColor = Color.White),
                            onClick = {
                                val src = workingBitmap ?: return@Button
                                val (_, sPx, sCol) = cutoutStrokeOpts[strokeIdx.coerceIn(0, cutoutStrokeOpts.lastIndex)]
                                previousBitmap = src.copy(Bitmap.Config.ARGB_8888, false)
                                busy = true
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val bgBlur = StudioPhotoRenderer.blurBitmapForBg(src, 18)
                                            val cutout = NexoraOfflineBgRemover.removeBackground(
                                                src,
                                                BgCutoutStyle.TRANSPARENT,
                                                strokeWidthPx = sPx,
                                                strokeColor = sCol
                                            ).getOrThrow()
                                            val merged = StudioPhotoRenderer.compositeCutoutOnBackground(cutout, bgBlur)
                                            if (cutout !== src) cutout.recycle()
                                            bgBlur.recycle()
                                            merged
                                        }
                                    }
                                    busy = false
                                    res.onSuccess {
                                        workingBitmap = it
                                        StudioHaptics.heavy(context)
                                        Toast.makeText(context, "Portrait Blur BG applied!", Toast.LENGTH_SHORT).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, err.localizedMessage ?: "Blur BG failed", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        ) {
                            Text("Blur BG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        BgCutoutStyle.values().forEach { style ->
                            Button(
                                enabled = !busy && workingBitmap != null,
                                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.SurfaceElevated, contentColor = StudioColors.TextPrimary),
                                onClick = {
                                    val src = workingBitmap ?: return@Button
                                    val (_, sPx, sCol) = cutoutStrokeOpts[strokeIdx]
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
                                    val res = StudioPhotoRenderer.savePhotoToGallery(context, toSave, exportFormat, exportQuality)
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

    if (showSaveRecipeDialog) {
        var nameDraft by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveRecipeDialog = false },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("Save Custom Look", color = StudioColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(18) },
                    singleLine = true,
                    label = { Text("Look Name (e.g. Moody Blue)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = nameDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                    onClick = {
                        val rec = PhotoRecipe(
                            name = nameDraft.trim(),
                            filterName = filter.name,
                            filterIntensity = filterIntensity,
                            creativeFxName = creativeFx.name,
                            adjust = adjust
                        )
                        val next = listOf(rec) + savedRecipes.take(19)
                        savedRecipes = next
                        savePhotoRecipes(context, next)
                        showSaveRecipeDialog = false
                        StudioHaptics.heavy(context)
                        Toast.makeText(context, "Saved look '${rec.name}'", Toast.LENGTH_SHORT).show()
                    }
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveRecipeDialog = false }) { Text("Cancel", color = StudioColors.TextMuted) }
            }
        )
    }
}
