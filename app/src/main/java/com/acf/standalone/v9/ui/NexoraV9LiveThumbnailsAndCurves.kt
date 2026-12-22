package com.acf.standalone.v9.ui

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.acf.standalone.v9.engine.NexoraV9KeyframeTrack
import com.acf.standalone.v9.engine.V9EasingType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object NexoraV9ThumbLoader {
    suspend fun loadFrame(context: Context, uri: Uri, maxDim: Int = 180): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, uri)
                    val raw = mmr.getFrameAtTime(250_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: mmr.getFrameAtTime(0L)
                        ?: return@runCatching null
                    val w = raw.width.coerceAtLeast(1)
                    val h = raw.height.coerceAtLeast(1)
                    val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                    if (scale < 1f) {
                        val sw = (w * scale).toInt().coerceAtLeast(1)
                        val sh = (h * scale).toInt().coerceAtLeast(1)
                        val scaled = Bitmap.createScaledBitmap(raw, sw, sh, true)
                        if (scaled != raw) raw.recycle()
                        scaled
                    } else raw
                } finally {
                    runCatching { mmr.release() }
                }
            }.getOrNull()
        }
}

fun buildNexoraPreviewColorFilter(
    brightness: Float = 0f,
    contrast: Float = 1f,
    saturation: Float = 1f,
    warmth: Float = 0f,
    tint: Float = 0f,
    invertXray: Boolean = false
): ColorFilter {
    val sat = ColorMatrix().apply { setToSaturation(saturation.coerceIn(0f, 2.5f)) }
    val c = contrast.coerceIn(0.3f, 2.5f)
    val bOffset = (brightness.coerceIn(-1f, 1f) * 90f) + (-0.5f * c + 0.5f) * 255f
    val rGain = (1f + warmth * 0.24f + tint * 0.08f).coerceIn(0.5f, 1.6f)
    val gGain = (1f - tint * 0.14f).coerceIn(0.5f, 1.6f)
    val bGain = (1f - warmth * 0.24f + tint * 0.08f).coerceIn(0.5f, 1.6f)

    val grade = ColorMatrix(
        floatArrayOf(
            c * rGain, 0f, 0f, 0f, bOffset,
            0f, c * gGain, 0f, 0f, bOffset,
            0f, 0f, c * bGain, 0f, bOffset,
            0f, 0f, 0f, 1f, 0f
        )
    )
    val out = ColorMatrix()
    out.timesAssign(grade)
    out.timesAssign(sat)
    if (invertXray) {
        val inv = ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        out.timesAssign(inv)
    }
    return ColorFilter.colorMatrix(out)
}

@Composable
fun NexoraMiniThumbCard(
    thumb: Bitmap?,
    label: String,
    selected: Boolean,
    colorFilter: ColorFilter,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    accentHex: Color = Color(0xFF00E5FF),
    onClick: () -> Unit
) {
    val imgBitmap = remember(thumb) { thumb?.asImageBitmap() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(RoundedCornerShape(9.dp))
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accentHex else Color(0xFF2B3142),
                    shape = RoundedCornerShape(9.dp)
                )
        ) {
            if (imgBitmap != null) {
                Image(
                    bitmap = imgBitmap,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF334155), Color(0xFF1E293B), Color(0xFF0F172A))
                            )
                        )
                )
            }
            if (!badgeText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xB3000000))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(badgeText, color = Color(0xFFE2E8F0), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            color = if (selected) accentHex else Color(0xFFE2E8F0),
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun NexoraKeyframeGraphsDialog(
    selectedEasing: V9EasingType,
    onSelect: (V9EasingType) -> Unit,
    onDismiss: () -> Unit
) {
    val all = remember { V9EasingType.values().toList() }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF12141B)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "〰 Keyframe Curve (Easing)",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(all, key = { it.name }) { easing ->
                        val sel = easing == selectedEasing
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (sel) Color(0x2800E5FF) else Color(0xFF1B1F2A))
                                .border(
                                    width = if (sel) 1.5.dp else 1.dp,
                                    color = if (sel) Color(0xFF00E5FF) else Color(0xFF2B3142),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelect(easing) }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                        ) {
                            Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
                                val w = size.width
                                val h = size.height
                                val pad = 6f
                                drawLine(
                                    color = Color(0xFF334155),
                                    start = Offset(pad, h - pad),
                                    end = Offset(w - pad, h - pad),
                                    strokeWidth = 1.5f
                                )
                                drawLine(
                                    color = Color(0xFF334155),
                                    start = Offset(pad, pad),
                                    end = Offset(pad, h - pad),
                                    strokeWidth = 1.5f
                                )
                                val path = Path()
                                val steps = 28
                                for (i in 0..steps) {
                                    val t = i.toFloat() / steps.toFloat()
                                    val yVal = NexoraV9KeyframeTrack.applyEasing(t, easing).coerceIn(0f, 1.08f)
                                    val px = pad + t * (w - pad * 2f)
                                    val py = (h - pad) - yVal * (h - pad * 2f)
                                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                                }
                                drawPath(
                                    path = path,
                                    color = if (sel) Color(0xFF00E5FF) else Color(0xFFE2E8F0),
                                    style = Stroke(width = 3.2f, cap = StrokeCap.Round)
                                )
                                drawCircle(
                                    color = Color(0xFFFF4D6D),
                                    radius = 3.5f,
                                    center = Offset(pad, h - pad)
                                )
                                drawCircle(
                                    color = Color(0xFFFF4D6D),
                                    radius = 3.5f,
                                    center = Offset(w - pad, pad)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = easing.label,
                                color = if (sel) Color(0xFF00E5FF) else Color.White,
                                fontSize = 10.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E5FF), contentColor = Color.Black)
                ) {
                    Text("Done", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}
