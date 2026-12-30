package com.acf.standalone.studio.photo

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.core.StudioShare
import com.acf.standalone.studio.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * NEXORA AI v11 Multi-Photo Collage Maker.
 * Supports 2/3/4 photo layouts, gap spacing, rounded corners, background colors,
 * high-res PNG export to Pictures/NEXORA, and direct Share Sheet.
 */
@Composable
fun StudioCollageScreen(
    context: Context,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var layout by remember { mutableStateOf(CollageLayout.GRID_4) }
    var aspect by remember { mutableStateOf(CollageAspect.SQUARE) }
    var gapNorm by remember { mutableFloatStateOf(0.018f) }
    var cornerNorm by remember { mutableFloatStateOf(0.03f) }
    var bgColorArgb by remember { mutableIntStateOf(0xFF090C11.toInt()) }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var slotBitmaps by remember { mutableStateOf<List<Bitmap?>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            pickedUris = uris.take(4)
            scope.launch {
                slotBitmaps = withContext(Dispatchers.IO) {
                    pickedUris.map { loadCollageBitmap(context, it, 900) }
                }
            }
        }
    }

    val previewBitmap by remember(layout, aspect, gapNorm, cornerNorm, bgColorArgb, slotBitmaps) {
        derivedStateOf {
            renderCollage(layout, slotBitmaps, gapNorm, cornerNorm, bgColorArgb, (aspect.outW * 0.65f).toInt(), (aspect.outH * 0.65f).toInt())
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.BgObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(StudioColors.SurfaceCard)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { StudioHaptics.tap(context); onBack() }) {
                Icon(Icons.Rounded.ArrowBack, "Back", tint = StudioColors.TextPrimary)
            }
            Text("Collage Maker", color = StudioColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (pickedUris.isNotEmpty() && !busy) StudioColors.Cyan else StudioColors.SurfaceElevated)
                    .clickable(enabled = pickedUris.isNotEmpty() && !busy) {
                        StudioHaptics.heavy(context)
                        busy = true
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                val full = pickedUris.map { loadCollageBitmap(context, it, 1400) }
                                val hiRes = renderCollage(layout, full, gapNorm, cornerNorm, bgColorArgb, aspect.outW, aspect.outH)
                                try {
                                    saveCollagePng(context, hiRes)
                                } finally {
                                    full.forEach { if (it != null && !it.isRecycled) runCatching { it.recycle() } }
                                    if (!hiRes.isRecycled) runCatching { hiRes.recycle() }
                                }
                            }
                            busy = false
                            saved.onSuccess { uri ->
                                Toast.makeText(context, "Collage saved to Pictures/NEXORA!", Toast.LENGTH_SHORT).show()
                                StudioShare.shareMedia(context, uri, "image/png", "Share Collage")
                            }.onFailure { err ->
                                Toast.makeText(context, err.localizedMessage ?: "Export failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    if (busy) "Saving..." else "Save",
                    color = if (pickedUris.isNotEmpty() && !busy) StudioColors.BgObsidian else StudioColors.TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Preview Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "Collage Preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .aspectRatio(aspect.outW.toFloat() / aspect.outH.toFloat())
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(12.dp))
            )
            if (pickedUris.isEmpty()) {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                    shape = RoundedCornerShape(14.dp),
                    onClick = {
                        StudioHaptics.tap(context)
                        multiPicker.launch("image/*")
                    }
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pick 2–4 Photos", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioColors.SurfaceCard)
                .border(0.5.dp, StudioColors.BorderHairline)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CollageLayout.values().forEach { l ->
                        FilterChip(
                            selected = layout == l,
                            onClick = { StudioHaptics.tap(context); layout = l },
                            label = { Text(l.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = StudioColors.Cyan,
                                selectedLabelColor = StudioColors.BgObsidian
                            )
                        )
                    }
                }
                Row {
                    if (pickedUris.size >= 2) {
                        IconButton(onClick = {
                            StudioHaptics.tap(context)
                            pickedUris = pickedUris.drop(1) + pickedUris.first()
                            slotBitmaps = slotBitmaps.drop(1) + slotBitmaps.first()
                        }) {
                            Icon(Icons.Rounded.SwapHoriz, "Swap slots", tint = StudioColors.TextPrimary)
                        }
                    }
                    IconButton(onClick = { StudioHaptics.tap(context); multiPicker.launch("image/*") }) {
                        Icon(Icons.Rounded.AddPhotoAlternate, "Change photos", tint = StudioColors.Cyan)
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CollageAspect.values().forEach { asp ->
                    FilterChip(
                        selected = aspect == asp,
                        onClick = { StudioHaptics.tap(context); aspect = asp },
                        label = { Text(asp.label, fontSize = 10.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioColors.CyanSoftBg,
                            selectedLabelColor = StudioColors.Cyan
                        )
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Spacing", color = StudioColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.width(64.dp))
                Slider(value = gapNorm, onValueChange = { gapNorm = it }, valueRange = 0f..0.05f, modifier = Modifier.weight(1f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Corners", color = StudioColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.width(64.dp))
                Slider(value = cornerNorm, onValueChange = { cornerNorm = it }, valueRange = 0f..0.12f, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("BG", color = StudioColors.TextSecondary, fontSize = 11.sp)
                listOf(
                    StudioColors.BgObsidian,
                    Color.White,
                    StudioColors.Cyan,
                    Color(0xFF1E293B),
                    StudioColors.Violet,
                    StudioColors.Amber
                ).forEach { col ->
                    val argb = col.toArgb()
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(col)
                            .border(if (bgColorArgb == argb) 2.dp else 1.dp, StudioColors.Cyan, CircleShape)
                            .clickable { StudioHaptics.tap(context); bgColorArgb = argb }
                    )
                }
            }
        }
    }
}

private fun loadCollageBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}.getOrNull()

private fun renderCollage(
    layout: CollageLayout,
    bitmaps: List<Bitmap?>,
    gapNorm: Float,
    cornerNorm: Float,
    bgColorArgb: Int,
    outW: Int,
    outH: Int
): Bitmap {
    val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)
    canvas.drawColor(bgColorArgb)
    val cells = StudioPhotoMath.computeCollageCells(layout, gapNorm)
    val radius = cornerNorm * minOf(outW, outH)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val placeholderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF18202E.toInt() }

    cells.forEachIndexed { idx, cell ->
        val rect = RectF(cell.left * outW, cell.top * outH, cell.right * outW, cell.bottom * outH)
        val path = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(path)
        val bmp = bitmaps.getOrNull(idx)
        if (bmp != null && !bmp.isRecycled) {
            // Center-crop fill into cell
            val cellRatio = rect.width() / rect.height().coerceAtLeast(1f)
            val bmpRatio = bmp.width.toFloat() / bmp.height.coerceAtLeast(1)
            val (sw, sh) = if (bmpRatio > cellRatio) {
                (bmp.height * cellRatio).toInt() to bmp.height
            } else {
                bmp.width to (bmp.width / cellRatio).toInt()
            }
            val sx = ((bmp.width - sw) / 2).coerceAtLeast(0)
            val sy = ((bmp.height - sh) / 2).coerceAtLeast(0)
            val srcRect = android.graphics.Rect(sx, sy, (sx + sw).coerceAtMost(bmp.width), (sy + sh).coerceAtMost(bmp.height))
            canvas.drawBitmap(bmp, srcRect, rect, paint)
        } else {
            canvas.drawRect(rect, placeholderPaint)
        }
        canvas.restore()
    }
    return out
}

private fun saveCollagePng(context: Context, bmp: Bitmap): Result<Uri> = runCatching {
    val name = "NEXORA_Collage_${System.currentTimeMillis()}.png"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NEXORA")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Unable to save collage")
        try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, out)) error("PNG compression failed")
            } ?: error("OutputStream null")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
        } catch (t: Throwable) {
            runCatching { context.contentResolver.delete(uri, null, null) }
            throw t
        }
        uri
    } else {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NEXORA").apply { mkdirs() }
        val file = File(dir, name)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
