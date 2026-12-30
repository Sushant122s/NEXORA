package com.acf.standalone.studio.photo

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.core.content.FileProvider
import com.acf.standalone.v9.engine.NexoraLiveColorFilterEngine
import com.acf.standalone.v9.engine.NexoraV9LutLoader
import com.acf.standalone.v9.engine.V9ParsedLut
import com.acf.standalone.v9.ui.FilterPreset
import java.io.File
import java.io.FileOutputStream

internal data class DrawStroke(
    val normPoints: List<Offset>,
    val colorArgb: Int,
    val widthNorm: Float,
    val style: DrawBrushStyle = DrawBrushStyle.BRUSH
)

internal enum class MaskBrushMode(val label: String) {
    OFF("Off"), ERASE("Erase"), RESTORE("Restore")
}

/**
 * Pure Bitmap Rendering & Gallery Export Engine extracted from StudioPhotoEditorScreen
 * so UI state and heavy pixel/canvas compositing stay cleanly decoupled.
 */
internal object StudioPhotoRenderer {

    fun decodeSafeBitmap(context: Context, uri: Uri, maxSide: Int): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / sample > maxSide * 2) sample *= 2
        val real = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, real) }
    }.getOrNull()

    fun renderPhotoComposite(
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
        val canvas = Canvas(out)
        val minSide = minOf(src.width, src.height).toFloat()
        val borderPx = (frame.thicknessNorm.coerceIn(0f, 0.08f) * minSide)
        val cornerPx = (frame.cornerNorm.coerceIn(0f, 0.16f) * minSide)

        if (borderPx > 0.5f) canvas.drawColor(frame.colorArgb)
        val dstRect = RectF(borderPx, borderPx, src.width - borderPx, src.height - borderPx)
        if (cornerPx > 0.5f) {
            val clip = Path().apply { addRoundRect(dstRect, cornerPx, cornerPx, Path.Direction.CW) }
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

        val needsPixelPass = (activeLut != null && lutIntensity > 0.02f) ||
            kotlin.math.abs(adjust.shadows) > 0.02f ||
            kotlin.math.abs(adjust.highlights) > 0.02f ||
            kotlin.math.abs(adjust.vibrance) > 0.02f ||
            adjust.grain > 0.02f
        if (needsPixelPass) {
            val w = out.width; val h = out.height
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
                    r = (r * gain).coerceIn(0f, 1f); g = (g * gain).coerceIn(0f, 1f); b = (b * gain).coerceIn(0f, 1f)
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
                    r = (r + gn).coerceIn(0f, 1f); g = (g + gn).coerceIn(0f, 1f); b = (b + gn).coerceIn(0f, 1f)
                }
                px[i] = (a shl 24) or ((r * 255f).toInt().coerceIn(0, 255) shl 16) or
                    ((g * 255f).toInt().coerceIn(0, 255) shl 8) or (b * 255f).toInt().coerceIn(0, 255)
            }
            out.setPixels(px, 0, w, 0, 0, w, h)
        }

        if (creativeFx != PhotoCreativeFx.NONE) {
            val w = out.width; val h = out.height
            when (creativeFx) {
                PhotoCreativeFx.PIXELATE -> {
                    val block = (minOf(w, h) / 42).coerceIn(6, 36)
                    val tiny = Bitmap.createScaledBitmap(out, (w / block).coerceAtLeast(8), (h / block).coerceAtLeast(8), false)
                    val pix = Bitmap.createScaledBitmap(tiny, w, h, false)
                    tiny.recycle(); canvas.drawBitmap(pix, 0f, 0f, null); pix.recycle()
                }
                PhotoCreativeFx.RGB_SPLIT -> {
                    val srcPx = IntArray(w * h); val dstPx = IntArray(w * h)
                    out.getPixels(srcPx, 0, w, 0, 0, w, h)
                    val shift = (w / 95).coerceIn(4, 18)
                    for (y in 0 until h) {
                        val row = y * w
                        for (x in 0 until w) {
                            val c = srcPx[row + x]
                            dstPx[row + x] = (c and 0xFF000000.toInt()) or
                                (srcPx[row + (x + shift).coerceIn(0, w - 1)] and 0x00FF0000) or
                                (c and 0x0000FF00) or
                                (srcPx[row + (x - shift).coerceIn(0, w - 1)] and 0x000000FF)
                        }
                    }
                    out.setPixels(dstPx, 0, w, 0, 0, w, h)
                }
                PhotoCreativeFx.POSTERIZE -> {
                    val px = IntArray(w * h)
                    out.getPixels(px, 0, w, 0, 0, w, h)
                    for (i in px.indices) {
                        val c = px[i]
                        px[i] = (c and 0xFF000000.toInt()) or
                            (StudioPhotoMath.posterizeChannel((c ushr 16) and 0xFF, 5) shl 16) or
                            (StudioPhotoMath.posterizeChannel((c ushr 8) and 0xFF, 5) shl 8) or
                            StudioPhotoMath.posterizeChannel(c and 0xFF, 5)
                    }
                    out.setPixels(px, 0, w, 0, 0, w, h)
                }
                PhotoCreativeFx.INVERT -> {
                    val px = IntArray(w * h)
                    out.getPixels(px, 0, w, 0, 0, w, h)
                    for (i in px.indices) {
                        val c = px[i]
                        px[i] = (c and 0xFF000000.toInt()) or
                            ((255 - ((c ushr 16) and 0xFF)) shl 16) or
                            ((255 - ((c ushr 8) and 0xFF)) shl 8) or
                            (255 - (c and 0xFF))
                    }
                    out.setPixels(px, 0, w, 0, 0, w, h)
                }
                PhotoCreativeFx.NONE -> Unit
            }
        }

        if (adjust.focusBlur > 0.04f) {
            val factor = (4 + (adjust.focusBlur * 18f).toInt()).coerceIn(4, 24)
            val small = Bitmap.createScaledBitmap(out, (out.width / factor).coerceAtLeast(8), (out.height / factor).coerceAtLeast(8), true)
            val blurred = Bitmap.createScaledBitmap(small, out.width, out.height, true)
            small.recycle()
            val sharpCopy = out.copy(Bitmap.Config.ARGB_8888, false)
            canvas.drawBitmap(blurred, 0f, 0f, null); blurred.recycle()
            val clipCircle = Path().apply {
                addCircle(out.width / 2f, out.height / 2f, minSide * (0.48f - adjust.focusBlur * 0.16f).coerceIn(0.24f, 0.50f), Path.Direction.CW)
            }
            canvas.save(); canvas.clipPath(clipCircle); canvas.drawBitmap(sharpCopy, 0f, 0f, null); canvas.restore()
            sharpCopy.recycle()
        }

        if (adjust.vignette > 0.02f) {
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    out.width / 2f, out.height / 2f, maxOf(out.width, out.height) * 0.68f,
                    intArrayOf(Color.TRANSPARENT, Color.argb((adjust.vignette * 210f).toInt().coerceIn(0, 220), 0, 0, 0)),
                    floatArrayOf(0.45f, 1f), Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(dstRect, vigPaint)
        }
        if (cornerPx > 0.5f) canvas.restore()

        strokes.forEach { st ->
            if (st.normPoints.size < 2) return@forEach
            val path = Path().apply {
                st.normPoints.forEachIndexed { idx, pt ->
                    if (idx == 0) moveTo(pt.x * out.width, pt.y * out.height) else lineTo(pt.x * out.width, pt.y * out.height)
                }
            }
            val strokePx = (st.widthNorm * minSide).coerceAtLeast(3f)
            when (st.style) {
                DrawBrushStyle.BRUSH -> canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.colorArgb; style = Paint.Style.STROKE; strokeWidth = strokePx; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                })
                DrawBrushStyle.HIGHLIGHTER -> canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = st.colorArgb; alpha = 96; style = Paint.Style.STROKE; strokeWidth = strokePx * 1.9f; strokeCap = Paint.Cap.SQUARE; strokeJoin = Paint.Join.BEVEL
                })
                DrawBrushStyle.NEON -> {
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = st.colorArgb; alpha = 115; style = Paint.Style.STROKE; strokeWidth = strokePx * 2.2f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                    })
                    canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = (strokePx * 0.55f).coerceAtLeast(2f); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
                    })
                }
            }
        }

        shapes.forEach { sh ->
            val sz = (sh.sizeRatio * minSide).coerceAtLeast(24f)
            val cx = sh.xNorm * out.width; val cy = sh.yNorm * out.height
            val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = sh.colorArgb; style = Paint.Style.FILL }
            when (sh.kind) {
                PhotoShapeKind.CIRCLE -> canvas.drawCircle(cx, cy, sz / 2f, sPaint)
                PhotoShapeKind.BOX -> canvas.drawRoundRect(RectF(cx - sz / 2f, cy - sz / 2f, cx + sz / 2f, cy + sz / 2f), sz * 0.18f, sz * 0.18f, sPaint)
                PhotoShapeKind.STAR -> {
                    val starPath = Path()
                    val outer = sz / 2f; val inner = outer * 0.45f
                    for (i in 0 until 10) {
                        val ang = Math.toRadians((i * 36.0) - 90.0)
                        val rad = if (i % 2 == 0) outer else inner
                        val px = cx + (kotlin.math.cos(ang) * rad).toFloat()
                        val py = cy + (kotlin.math.sin(ang) * rad).toFloat()
                        if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
                    }
                    starPath.close(); canvas.drawPath(starPath, sPaint)
                }
                PhotoShapeKind.BADGE_SUB, PhotoShapeKind.BADGE_NEW, PhotoShapeKind.BADGE_PRO -> {
                    val bw = sz * 1.45f; val bh = sz * 0.62f
                    canvas.drawRoundRect(RectF(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f), bh * 0.35f, bh * 0.35f, sPaint)
                    canvas.drawText(sh.kind.label, cx, cy + bh * 0.17f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (sh.colorArgb == Color.WHITE) Color.BLACK else Color.WHITE
                        textSize = bh * 0.48f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER
                    })
                }
            }
        }

        texts.forEach { t ->
            val txtSize = (t.sizeRatio * minSide).coerceAtLeast(18f)
            val cx = t.xNorm * out.width; val cy = t.yNorm * out.height
            canvas.save(); canvas.rotate(t.rotationDeg, cx, cy)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = t.colorArgb; textSize = txtSize; textAlign = Paint.Align.CENTER
                typeface = if (t.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setShadowLayer(6f, 0f, 2f, Color.argb(140, 0, 0, 0))
            }
            if (t.bgEnabled && t.text.isNotBlank()) {
                val tw = textPaint.measureText(t.text)
                val padX = txtSize * 0.42f
                val fm = textPaint.fontMetrics
                val pillRect = RectF(
                    cx - tw / 2f - padX,
                    cy + fm.ascent - txtSize * 0.16f,
                    cx + tw / 2f + padX,
                    cy + fm.descent + txtSize * 0.16f
                )
                canvas.drawRoundRect(
                    pillRect,
                    txtSize * 0.28f,
                    txtSize * 0.28f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = t.bgColorArgb }
                )
            }
            if (t.strokeEnabled) {
                canvas.drawText(t.text, cx, cy, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = t.strokeColorArgb; textSize = txtSize; textAlign = Paint.Align.CENTER
                    typeface = if (t.bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    style = Paint.Style.STROKE; strokeWidth = (txtSize * 0.14f).coerceAtLeast(3f); strokeJoin = Paint.Join.ROUND
                })
            }
            canvas.drawText(t.text, cx, cy, textPaint)
            canvas.restore()
        }
        return out
    }

    fun cropCenterRatio(src: Bitmap, targetRatio: Float): Bitmap {
        val curRatio = src.width.toFloat() / src.height.coerceAtLeast(1)
        val (cw, ch) = if (curRatio > targetRatio) (src.height * targetRatio).toInt().coerceIn(1, src.width) to src.height
        else src.width to (src.width / targetRatio).toInt().coerceIn(1, src.height)
        return Bitmap.createBitmap(src, ((src.width - cw) / 2).coerceAtLeast(0), ((src.height - ch) / 2).coerceAtLeast(0), cw, ch)
    }

    fun rotateBitmap(src: Bitmap, deg: Float): Bitmap =
        Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply { postRotate(deg) }, true)

    fun flipBitmap(src: Bitmap, horizontal: Boolean): Bitmap =
        Bitmap.createBitmap(src, 0, 0, src.width, src.height, Matrix().apply {
            postScale(if (horizontal) -1f else 1f, if (horizontal) 1f else -1f)
        }, true)

    fun applyMaskBrushDab(current: Bitmap, original: Bitmap?, touchPos: Offset, boxSize: IntSize, mode: MaskBrushMode, radiusPx: Float): Bitmap {
        if (boxSize.width <= 0 || boxSize.height <= 0) return current
        val scale = minOf(boxSize.width.toFloat() / current.width, boxSize.height.toFloat() / current.height)
        val drawW = current.width * scale; val drawH = current.height * scale
        val bx = ((touchPos.x - (boxSize.width - drawW) / 2f) / scale).coerceIn(0f, current.width.toFloat())
        val by = ((touchPos.y - (boxSize.height - drawH) / 2f) / scale).coerceIn(0f, current.height.toFloat())
        val mutable = current.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)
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

    fun renderSplitCompareBitmap(original: Bitmap, edited: Bitmap, fraction: Float): Bitmap {
        val w = edited.width.coerceAtLeast(1); val h = edited.height.coerceAtLeast(1)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(edited, 0f, 0f, null)
        val scaledOrig = if (original.width == w && original.height == h) original else Bitmap.createScaledBitmap(original, w, h, true)
        canvas.save(); canvas.clipRect(0f, 0f, w * fraction.coerceIn(0.05f, 0.95f), h.toFloat())
        canvas.drawBitmap(scaledOrig, 0f, 0f, null); canvas.restore()
        if (scaledOrig !== original) scaledOrig.recycle()
        return out
    }

    /** Composites a transparent-background cutout subject cleanly over a center-cropped background photo. */
    fun compositeCutoutOnBackground(foreground: Bitmap, background: Bitmap): Bitmap {
        val w = foreground.width.coerceAtLeast(1)
        val h = foreground.height.coerceAtLeast(1)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val targetRatio = w.toFloat() / h.toFloat()
        val bgRatio = background.width.toFloat() / background.height.coerceAtLeast(1)
        val (sw, sh) = if (bgRatio > targetRatio) {
            (background.height * targetRatio).toInt().coerceIn(1, background.width) to background.height
        } else {
            background.width to (background.width / targetRatio).toInt().coerceIn(1, background.height)
        }
        val sx = ((background.width - sw) / 2).coerceAtLeast(0)
        val sy = ((background.height - sh) / 2).coerceAtLeast(0)
        val srcRect = android.graphics.Rect(sx, sy, (sx + sw).coerceAtMost(background.width), (sy + sh).coerceAtMost(background.height))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(background, srcRect, RectF(0f, 0f, w.toFloat(), h.toFloat()), paint)
        canvas.drawBitmap(foreground, 0f, 0f, paint)
        return out
    }

    /** Creates a smooth portrait-bokeh blurred copy of [src] using fast bilinear down/upscaling. */
    fun blurBitmapForBg(src: Bitmap, factor: Int = 18): Bitmap {
        val f = factor.coerceIn(6, 36)
        val sw = (src.width / f).coerceAtLeast(8)
        val sh = (src.height / f).coerceAtLeast(8)
        val tiny = Bitmap.createScaledBitmap(src, sw, sh, true)
        val blurred = Bitmap.createScaledBitmap(tiny, src.width, src.height, true)
        tiny.recycle()
        return blurred
    }

    fun savePhotoToGallery(context: Context, bmp: Bitmap, format: String, quality: Int): Result<Pair<Uri, String>> = runCatching {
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
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("Could not create image file")
            context.contentResolver.openOutputStream(uri)?.use { out ->
                if (!bmp.compress(comp, quality.coerceIn(50, 100), out)) error("Compression failed")
            }
            values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, values, null, null)
            uri to mime
        } else {
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "NEXORA").apply { mkdirs() }
            val file = File(dir, name)
            FileOutputStream(file).use { bmp.compress(comp, quality.coerceIn(50, 100), it) }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file) to mime
        }
    }
}
