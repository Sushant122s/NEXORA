package com.acf.standalone.studio.photo

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.LinearGradient
import android.graphics.Paint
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

enum class TemplatePreset(val label: String, val widthPx: Int, val heightPx: Int) {
    YT_THUMB("YT Thumb", 1280, 720),
    REEL_COVER("Reel 9:16", 1080, 1920),
    IG_POST("IG Post", 1080, 1080),
    FEED_4_5("Feed 4:5", 1080, 1350),
    BANNER("Banner", 1600, 500)
}

data class TemplateTheme(val name: String, val startColor: Int, val endColor: Int, val accentColor: Int)

val studioTemplateThemes = listOf(
    TemplateTheme("Obsidian Cyan", 0xFF090C11.toInt(), 0xFF0E3A47.toInt(), 0xFF22D3EE.toInt()),
    TemplateTheme("Midnight Violet", 0xFF140D26.toInt(), 0xFF4C1D95.toInt(), 0xFFC084FC.toInt()),
    TemplateTheme("Solar Amber", 0xFF1C1006.toInt(), 0xFF92400E.toInt(), 0xFFFACC15.toInt()),
    TemplateTheme("Emerald Dark", 0xFF041A13.toInt(), 0xFF065F46.toInt(), 0xFF34D399.toInt()),
    TemplateTheme("Crimson Pro", 0xFF1E080C.toInt(), 0xFF881337.toInt(), 0xFFFB7185.toInt())
)

/**
 * NEXORA AI v11.5 Creator Design Templates Studio.
 * Ready-made YouTube Thumbnail, Reel Cover, IG Post, Feed 4:5 & Banner canvases
 * with live editable Title, Subtitle, Badge, gradient themes & optional background photo.
 */
@Composable
fun StudioTemplatesScreen(
    context: Context,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var preset by remember { mutableStateOf(TemplatePreset.YT_THUMB) }
    var themeIdx by remember { mutableIntStateOf(0) }
    var titleText by remember { mutableStateOf("PRO EDITING GUIDE") }
    var subtitleText by remember { mutableStateOf("Step by step in Hindi") }
    var badgeText by remember { mutableStateOf("NEW") }
    var bgBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }

    val bgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                bgBitmap = withContext(Dispatchers.IO) { loadTemplateBg(context, uri, 1280) }
            }
        }
    }

    val previewBitmap by remember(preset, themeIdx, titleText, subtitleText, badgeText, bgBitmap) {
        derivedStateOf {
            renderTemplateBitmap(
                preset = preset,
                theme = studioTemplateThemes[themeIdx.coerceIn(0, studioTemplateThemes.lastIndex)],
                title = titleText,
                subtitle = subtitleText,
                badge = badgeText,
                bgPhoto = bgBitmap,
                scale = 0.5f
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.BgObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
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
            Text("Templates Studio", color = StudioColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!busy) StudioColors.Cyan else StudioColors.SurfaceElevated)
                    .clickable(enabled = !busy) {
                        StudioHaptics.heavy(context)
                        busy = true
                        scope.launch {
                            val hiRes = withContext(Dispatchers.IO) {
                                renderTemplateBitmap(
                                    preset = preset,
                                    theme = studioTemplateThemes[themeIdx.coerceIn(0, studioTemplateThemes.lastIndex)],
                                    title = titleText,
                                    subtitle = subtitleText,
                                    badge = badgeText,
                                    bgPhoto = bgBitmap,
                                    scale = 1.0f
                                )
                            }
                            val saved = withContext(Dispatchers.IO) { saveTemplatePng(context, hiRes) }
                            busy = false
                            saved.onSuccess { uri ->
                                Toast.makeText(context, "Template saved to Pictures/NEXORA!", Toast.LENGTH_SHORT).show()
                                StudioShare.shareMedia(context, uri, "image/png", "Share Design")
                            }.onFailure { err ->
                                Toast.makeText(context, err.localizedMessage ?: "Export failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(if (busy) "Saving..." else "Export", color = StudioColors.BgObsidian, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = previewBitmap.asImageBitmap(),
                contentDescription = "Template Preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .aspectRatio(preset.widthPx.toFloat() / preset.heightPx.toFloat())
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(12.dp))
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioColors.SurfaceCard)
                .border(0.5.dp, StudioColors.BorderHairline)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(end = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TemplatePreset.values().forEach { p ->
                    FilterChip(
                        selected = preset == p,
                        onClick = { StudioHaptics.tap(context); preset = p },
                        label = { Text(p.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioColors.Cyan,
                            selectedLabelColor = StudioColors.BgObsidian
                        )
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                studioTemplateThemes.forEachIndexed { idx, th ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(th.endColor))
                            .border(if (themeIdx == idx) 2.dp else 1.dp, Color(th.accentColor), CircleShape)
                            .clickable { StudioHaptics.tap(context); themeIdx = idx }
                    )
                }
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    onClick = { StudioHaptics.tap(context); bgPicker.launch(arrayOf("image/*")) }
                ) {
                    Icon(Icons.Rounded.Image, null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (bgBitmap != null) "Change BG" else "BG Photo", fontSize = 11.sp)
                }
                if (bgBitmap != null) {
                    Icon(Icons.Rounded.Close, "Clear BG", tint = StudioColors.Danger, modifier = Modifier.size(18.dp).clickable { bgBitmap = null })
                }
            }
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                singleLine = true,
                label = { Text("Main Headline", fontSize = 11.sp) },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = subtitleText,
                    onValueChange = { subtitleText = it },
                    singleLine = true,
                    label = { Text("Subtitle", fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = badgeText,
                    onValueChange = { badgeText = it.take(10) },
                    singleLine = true,
                    label = { Text("Badge", fontSize = 11.sp) },
                    modifier = Modifier.width(104.dp)
                )
            }
        }
    }
}

private fun loadTemplateBg(context: Context, uri: Uri, maxSide: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide * 2) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
}.getOrNull()

private fun renderTemplateBitmap(
    preset: TemplatePreset,
    theme: TemplateTheme,
    title: String,
    subtitle: String,
    badge: String,
    bgPhoto: Bitmap?,
    scale: Float
): Bitmap {
    val w = (preset.widthPx * scale).toInt().coerceAtLeast(100)
    val h = (preset.heightPx * scale).toInt().coerceAtLeast(100)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(out)

    val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), theme.startColor, theme.endColor, Shader.TileMode.CLAMP)
    }
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), gradPaint)

    if (bgPhoto != null && !bgPhoto.isRecycled) {
        val ratioC = w.toFloat() / h
        val ratioB = bgPhoto.width.toFloat() / bgPhoto.height.coerceAtLeast(1)
        val (sw, sh) = if (ratioB > ratioC) (bgPhoto.height * ratioC).toInt() to bgPhoto.height else bgPhoto.width to (bgPhoto.width / ratioC).toInt()
        val sx = ((bgPhoto.width - sw) / 2).coerceAtLeast(0)
        val sy = ((bgPhoto.height - sh) / 2).coerceAtLeast(0)
        canvas.drawBitmap(bgPhoto, android.graphics.Rect(sx, sy, (sx + sw).coerceAtMost(bgPhoto.width), (sy + sh).coerceAtMost(bgPhoto.height)), RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        // Clean dark scrim so text stays razor readable
        canvas.drawColor(android.graphics.Color.argb(135, 9, 12, 17))
    }

    // Accent border frame
    val strokeW = (minOf(w, h) * 0.012f).coerceAtLeast(3f)
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = strokeW
        color = theme.accentColor
        alpha = 180
    }
    val pad = minOf(w, h) * 0.045f
    canvas.drawRoundRect(RectF(pad, pad, w - pad, h - pad), pad * 0.5f, pad * 0.5f, borderPaint)

    val cx = w / 2f
    val cy = h / 2f
    val baseSize = minOf(w, h).toFloat()

    if (badge.isNotBlank()) {
        val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentColor }
        val btPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF090C11.toInt()
            textSize = baseSize * 0.055f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val bw = btPaint.measureText(badge.uppercase()) + baseSize * 0.08f
        val bh = baseSize * 0.1f
        val bTop = cy - baseSize * 0.27f
        canvas.drawRoundRect(RectF(cx - bw / 2f, bTop, cx + bw / 2f, bTop + bh), bh * 0.35f, bh * 0.35f, bPaint)
        canvas.drawText(badge.uppercase(), cx, bTop + bh * 0.68f, btPaint)
    }

    if (title.isNotBlank()) {
        val tPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = baseSize * 0.115f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            setShadowLayer(10f * scale, 0f, 4f * scale, android.graphics.Color.argb(170, 0, 0, 0))
        }
        canvas.drawText(title, cx, cy + baseSize * 0.04f, tPaint)
    }

    if (subtitle.isNotBlank()) {
        val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentColor
            textSize = baseSize * 0.058f
            typeface = Typeface.DEFAULT
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(subtitle, cx, cy + baseSize * 0.15f, sPaint)
    }
    return out
}

private fun saveTemplatePng(context: Context, bmp: Bitmap): Result<Uri> = runCatching {
    val name = "NEXORA_Template_${System.currentTimeMillis()}.png"
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NEXORA")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Unable to save template")
        context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        context.contentResolver.update(uri, values, null, null)
        uri
    } else {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NEXORA").apply { mkdirs() }
        val file = File(dir, name)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
