package com.acf.standalone.v9.ai

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt

enum class BgCutoutStyle(val label: String) {
    TRANSPARENT("Transparent PNG"),
    SOFT_DARK("Studio Dark"),
    WHITE("Clean White"),
    GREEN_SCREEN("Green Screen")
}

/**
 * 100% offline AI Background Removal powered by Google ML Kit Selfie Segmentation.
 * Runs fully on-device — zero API key, zero internet required, zero fake toggles.
 */
object NexoraOfflineBgRemover {

    suspend fun removeBackground(
        source: Bitmap,
        style: BgCutoutStyle = BgCutoutStyle.TRANSPARENT,
        threshold: Float = 0.52f
    ): Result<Bitmap> = runCatching {
        val safeSrc = if (source.config == Bitmap.Config.ARGB_8888) source
        else source.copy(Bitmap.Config.ARGB_8888, false)

        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        val client = Segmentation.getClient(options)
        try {
            val mask = suspendCancellableCoroutine { cont ->
                val image = InputImage.fromBitmap(safeSrc, 0)
                client.process(image)
                    .addOnSuccessListener { result ->
                        if (cont.isActive) cont.resume(result)
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }

            val maskW = mask.width
            val maskH = mask.height
            val buf = mask.buffer
            buf.rewind()

            val probs = FloatArray(maskW * maskH)
            for (i in probs.indices) {
                probs[i] = if (buf.hasRemaining()) buf.float else 0f
            }

            val outW = safeSrc.width
            val outH = safeSrc.height
            val srcPixels = IntArray(outW * outH)
            safeSrc.getPixels(srcPixels, 0, outW, 0, 0, outW, outH)
            val outPixels = IntArray(outW * outH)

            val bgColor = when (style) {
                BgCutoutStyle.TRANSPARENT -> Color.TRANSPARENT
                BgCutoutStyle.SOFT_DARK -> Color.rgb(12, 16, 24)
                BgCutoutStyle.WHITE -> Color.WHITE
                BgCutoutStyle.GREEN_SCREEN -> Color.rgb(0, 177, 64)
            }
            val feather = 0.14f
            val low = (threshold - feather).coerceIn(0f, 1f)
            val high = (threshold + feather).coerceIn(low + 0.01f, 1f)

            for (y in 0 until outH) {
                val my = ((y.toFloat() / outH) * maskH).toInt().coerceIn(0, maskH - 1)
                val rowOff = y * outW
                val maskRowOff = my * maskW
                for (x in 0 until outW) {
                    val mx = ((x.toFloat() / outW) * maskW).toInt().coerceIn(0, maskW - 1)
                    val fgProb = probs[maskRowOff + mx]
                    val alpha = ((fgProb - low) / (high - low)).coerceIn(0f, 1f)
                    val fg = srcPixels[rowOff + x]
                    if (style == BgCutoutStyle.TRANSPARENT) {
                        val a = (Color.alpha(fg) * alpha).roundToInt().coerceIn(0, 255)
                        outPixels[rowOff + x] = Color.argb(a, Color.red(fg), Color.green(fg), Color.blue(fg))
                    } else {
                        val inv = 1f - alpha
                        val r = (Color.red(fg) * alpha + Color.red(bgColor) * inv).roundToInt().coerceIn(0, 255)
                        val g = (Color.green(fg) * alpha + Color.green(bgColor) * inv).roundToInt().coerceIn(0, 255)
                        val b = (Color.blue(fg) * alpha + Color.blue(bgColor) * inv).roundToInt().coerceIn(0, 255)
                        outPixels[rowOff + x] = Color.argb(255, r, g, b)
                    }
                }
            }

            val resultBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            resultBmp.setPixels(outPixels, 0, outW, 0, 0, outW, outH)
            if (safeSrc !== source) safeSrc.recycle()
            resultBmp
        } finally {
            runCatching { client.close() }
        }
    }

    /**
     * Saves cutout PNG to Pictures/NEXORA/ and returns saved display path/filename.
     */
    fun saveCutoutPng(context: Context, bmp: Bitmap, prefix: String = "NEXORA_Cutout"): Result<File> = runCatching {
        val fileName = "${prefix}_${System.currentTimeMillis()}.png"
        val cacheFile = File(context.cacheDir, "nexora_cutouts").apply { mkdirs() }.let { File(it, fileName) }
        FileOutputStream(cacheFile).use { fos ->
            if (!bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)) {
                error("PNG encoding failed")
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NEXORA")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        cacheFile.inputStream().use { inp -> inp.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            }
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                "NEXORA"
            ).apply { mkdirs() }
            cacheFile.copyTo(File(dir, fileName), overwrite = true)
        }
        cacheFile
    }
}
