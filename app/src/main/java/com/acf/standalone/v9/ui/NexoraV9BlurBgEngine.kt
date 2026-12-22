package com.acf.standalone.v9.ui

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class NexoraBlurBgLevel(val label: String, val passes: Int, val dimAlpha: Float) {
    OFF("Off", 0, 0f),
    SOFT("Soft", 2, 0.16f),
    MED("Med", 4, 0.24f),
    STRONG("Strong", 6, 0.34f)
}

object NexoraV9BlurBgEngine {
    suspend fun buildBlurredFrame(
        context: Context,
        videoUri: Uri,
        passes: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (passes <= 0) return@withContext null
        runCatching {
            val r = MediaMetadataRetriever()
            r.setDataSource(context, videoUri)
            val raw = r.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            r.release()
            if (raw == null) return@runCatching null
            val smallW = 72
            val smallH = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * smallW).toInt().coerceIn(48, 128)
            val scaled = Bitmap.createScaledBitmap(raw, smallW, smallH, true)
            if (raw != scaled) raw.recycle()
            var work = scaled.copy(Bitmap.Config.ARGB_8888, true)
            repeat(passes.coerceIn(1, 8)) { work = boxBlurOnce(work) }
            work
        }.getOrNull()
    }

    private fun boxBlurOnce(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val inp = IntArray(w * h)
        val out = IntArray(w * h)
        src.getPixels(inp, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0; var g = 0; var b = 0; var c = 0
                for (dy in -2..2) {
                    val ny = (y + dy).coerceIn(0, h - 1)
                    for (dx in -2..2) {
                        val nx = (x + dx).coerceIn(0, w - 1)
                        val p = inp[ny * w + nx]
                        r += (p shr 16) and 0xFF
                        g += (p shr 8) and 0xFF
                        b += p and 0xFF
                        c++
                    }
                }
                out[y * w + x] = (0xFF shl 24) or ((r / c) shl 16) or ((g / c) shl 8) or (b / c)
            }
        }
        val res = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        res.setPixels(out, 0, w, 0, 0, w, h)
        return res
    }
}

@Composable
fun NexoraBlurBgPreviewLayer(blurredBitmap: Bitmap?, dimAlpha: Float, modifier: Modifier = Modifier) {
    if (blurredBitmap == null) return
    Box(modifier = modifier.fillMaxSize()) {
        Image(bitmap = blurredBitmap.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = dimAlpha)))
    }
}

@Composable
fun NexoraBlurBgControlsRow(level: NexoraBlurBgLevel, onSelect: (NexoraBlurBgLevel) -> Unit, onOpenCrop: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Blur BG", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        NexoraBlurBgLevel.values().forEach { opt ->
            val sel = opt == level
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) Color(0xFF00E5FF) else Color(0xFF1F2430))
                    .border(1.dp, if (sel) Color(0xFF00E5FF) else Color(0xFF334155), RoundedCornerShape(12.dp))
                    .clickable { onSelect(opt) }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(opt.label, color = if (sel) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (onOpenCrop != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF1E293B))
                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clickable { onOpenCrop() }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text("⊡ Crop", color = Color(0xFF00E5FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
