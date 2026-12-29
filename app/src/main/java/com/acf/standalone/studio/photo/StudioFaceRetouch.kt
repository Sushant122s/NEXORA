package com.acf.standalone.studio.photo

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class RetouchMode(val label: String) {
    SKIN_SMOOTH("Skin Smooth"),
    FACE_BLUR("Face Blur"),
    EYE_BRIGHTEN("Eye Brighten")
}

/**
 * Pure-Kotlin geometry helpers for portrait retouching (JVM unit-testable).
 */
object StudioRetouchMath {
    fun clampStrength(s: Float): Float = s.coerceIn(0f, 1f)

    fun expandRect(left: Int, top: Int, right: Int, bottom: Int, padRatio: Float, maxW: Int, maxH: Int): IntArray {
        val w = (right - left).coerceAtLeast(1)
        val h = (bottom - top).coerceAtLeast(1)
        val px = (w * padRatio).toInt()
        val py = (h * padRatio).toInt()
        return intArrayOf(
            (left - px).coerceIn(0, maxW),
            (top - py).coerceIn(0, maxH),
            (right + px).coerceIn(0, maxW),
            (bottom + py).coerceIn(0, maxH)
        )
    }

    fun eyeGlowRadius(faceWidthPx: Float, strength: Float): Float =
        (faceWidthPx * (0.08f + clampStrength(strength) * 0.05f)).coerceAtLeast(6f)
}

/**
 * 100% Offline Portrait Retouching powered by Google ML Kit Face Detection (16.1.7).
 * Supports Skin Smooth, Privacy Face Blur, and Eye Brighten directly on-device.
 */
object StudioFaceRetouch {

    suspend fun applyRetouch(
        source: Bitmap,
        mode: RetouchMode,
        strength: Float = 0.65f
    ): Result<Pair<Bitmap, Int>> = runCatching {
        val k = StudioRetouchMath.clampStrength(strength)
        val safeSrc = if (source.config == Bitmap.Config.ARGB_8888) source
        else source.copy(Bitmap.Config.ARGB_8888, false)

        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .build()
        val detector = FaceDetection.getClient(options)
        try {
            val faces = suspendCancellableCoroutine { cont ->
                detector.process(InputImage.fromBitmap(safeSrc, 0))
                    .addOnSuccessListener { list -> if (cont.isActive) cont.resume(list) }
                    .addOnFailureListener { err -> if (cont.isActive) cont.resumeWithException(err) }
            }
            if (faces.isEmpty()) {
                return@runCatching safeSrc to 0
            }

            val out = safeSrc.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(out)

            faces.forEach { face ->
                val box = face.boundingBox
                val expanded = StudioRetouchMath.expandRect(
                    box.left, box.top, box.right, box.bottom,
                    padRatio = if (mode == RetouchMode.FACE_BLUR) 0.14f else 0.04f,
                    maxW = out.width,
                    maxH = out.height
                )
                val rect = Rect(expanded[0], expanded[1], expanded[2], expanded[3])
                if (rect.width() < 8 || rect.height() < 8) return@forEach

                when (mode) {
                    RetouchMode.FACE_BLUR -> {
                        val factor = (10 + (k * 18f).toInt()).coerceIn(10, 28)
                        val crop = Bitmap.createBitmap(safeSrc, rect.left, rect.top, rect.width(), rect.height())
                        val tiny = Bitmap.createScaledBitmap(crop, (crop.width / factor).coerceAtLeast(4), (crop.height / factor).coerceAtLeast(4), true)
                        val blurred = Bitmap.createScaledBitmap(tiny, rect.width(), rect.height(), false)
                        crop.recycle(); tiny.recycle()
                        val oval = Path().apply { addOval(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat(), Path.Direction.CW) }
                        canvas.save()
                        canvas.clipPath(oval)
                        canvas.drawBitmap(blurred, rect.left.toFloat(), rect.top.toFloat(), null)
                        canvas.restore()
                        blurred.recycle()
                    }
                    RetouchMode.SKIN_SMOOTH -> {
                        val factor = (5 + (k * 7f).toInt()).coerceIn(5, 12)
                        val crop = Bitmap.createBitmap(safeSrc, rect.left, rect.top, rect.width(), rect.height())
                        val tiny = Bitmap.createScaledBitmap(crop, (crop.width / factor).coerceAtLeast(6), (crop.height / factor).coerceAtLeast(6), true)
                        val soft = Bitmap.createScaledBitmap(tiny, rect.width(), rect.height(), true)
                        crop.recycle(); tiny.recycle()
                        val oval = Path().apply { addOval(rect.left.toFloat(), rect.top.toFloat(), rect.right.toFloat(), rect.bottom.toFloat(), Path.Direction.CW) }
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            alpha = (110 + k * 95f).toInt().coerceIn(80, 210)
                        }
                        canvas.save()
                        canvas.clipPath(oval)
                        canvas.drawBitmap(soft, rect.left.toFloat(), rect.top.toFloat(), paint)
                        canvas.restore()
                        soft.recycle()
                    }
                    RetouchMode.EYE_BRIGHTEN -> {
                        val eyes = listOfNotNull(
                            face.getLandmark(FaceLandmark.LEFT_EYE)?.position,
                            face.getLandmark(FaceLandmark.RIGHT_EYE)?.position
                        )
                        val rad = StudioRetouchMath.eyeGlowRadius(box.width().toFloat(), k)
                        val alpha = (40 + k * 90f).toInt().coerceIn(30, 130)
                        eyes.forEach { pos ->
                            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                                shader = RadialGradient(
                                    pos.x, pos.y, rad,
                                    intArrayOf(Color.argb(alpha, 255, 255, 255), Color.TRANSPARENT),
                                    floatArrayOf(0f, 1f),
                                    Shader.TileMode.CLAMP
                                )
                            }
                            canvas.drawCircle(pos.x, pos.y, rad, paint)
                        }
                    }
                }
            }
            if (safeSrc !== source) safeSrc.recycle()
            out to faces.size
        } finally {
            runCatching { detector.close() }
        }
    }
}
