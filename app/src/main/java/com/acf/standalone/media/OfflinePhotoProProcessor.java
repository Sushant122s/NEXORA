package com.acf.standalone.media;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

public class OfflinePhotoProProcessor {

    public static class PhotoGradeParams {
        public float brightness = 0f;     // -100 to +100
        public float contrast = 1f;       // 0.5 to 2.0
        public float saturation = 1f;     // 0.0 to 2.0
        public float exposure = 0f;       // -1.0 to +1.0
        public float temperature = 0f;    // -50 (cool) to +50 (warm)
        public float tint = 0f;           // -50 (green) to +50 (magenta)
        public float vignette = 0f;       // 0.0 to 1.0
        public float hdrBoost = 0f;       // 0.0 to 1.0
    }

    public static Bitmap applyFullGrade(Bitmap src, PhotoGradeParams p) {
        if (src == null) return null;
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        ColorMatrix combined = new ColorMatrix();

        // 1. Saturation
        ColorMatrix satMatrix = new ColorMatrix();
        satMatrix.setSaturation(p.saturation + (p.hdrBoost * 0.25f));
        combined.postConcat(satMatrix);

        // 2. Contrast + Exposure + Brightness + Temp/Tint
        float c = p.contrast + (p.hdrBoost * 0.2f);
        float expScale = (float) Math.pow(2.0, p.exposure);
        float scale = c * expScale;
        float translate = (-0.5f * scale + 0.5f) * 255f + (p.brightness * 1.28f);

        float rBoost = 1f + (p.temperature * 0.004f) + (p.tint * 0.002f);
        float gBoost = 1f - (p.tint * 0.003f);
        float bBoost = 1f - (p.temperature * 0.004f) + (p.tint * 0.002f);

        ColorMatrix toneMatrix = new ColorMatrix(new float[]{
            scale * rBoost, 0, 0, 0, translate,
            0, scale * gBoost, 0, 0, translate,
            0, 0, scale * bBoost, 0, translate,
            0, 0, 0, 1, 0
        });
        combined.postConcat(toneMatrix);

        paint.setColorFilter(new ColorMatrixColorFilter(combined));
        canvas.drawBitmap(src, 0, 0, paint);

        // 3. Vignette Overlay
        if (p.vignette > 0.01f) {
            float cx = out.getWidth() / 2f;
            float cy = out.getHeight() / 2f;
            float radius = (float) Math.hypot(cx, cy);
            int edgeAlpha = Math.min(230, (int) (p.vignette * 210));
            RadialGradient grad = new RadialGradient(
                cx, cy, radius,
                new int[]{Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(edgeAlpha, 0, 0, 0)},
                new float[]{0.0f, 0.55f, 1.0f},
                Shader.TileMode.CLAMP
            );
            Paint vigPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            vigPaint.setShader(grad);
            canvas.drawRect(0, 0, out.getWidth(), out.getHeight(), vigPaint);
        }

        return out;
    }

    public static Bitmap transformBitmap(Bitmap src, float degrees, boolean flipH, boolean flipV) {
        Matrix m = new Matrix();
        m.postRotate(degrees);
        m.postScale(flipH ? -1f : 1f, flipV ? -1f : 1f);
        return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
    }

    public static Bitmap applyFastBlur(Bitmap src, int radius) {
        if (src == null || radius < 1) return src;
        int r = Math.min(40, Math.max(1, radius));
        int w = src.getWidth();
        int h = src.getHeight();
        int[] pix = new int[w * h];
        src.getPixels(pix, 0, w, 0, 0, w, h);
        int[] tmp = new int[w * h];
        int div = 2 * r + 1;

        // 2-pass separable box blur (3 iterations approximates Gaussian blur)
        for (int pass = 0; pass < 3; pass++) {
            for (int y = 0; y < h; y++) {
                int rowOff = y * w;
                int rSum = 0, gSum = 0, bSum = 0, aSum = 0;
                for (int k = -r; k <= r; k++) {
                    int c = pix[rowOff + Math.max(0, Math.min(w - 1, k))];
                    aSum += (c >>> 24) & 0xff;
                    rSum += (c >>> 16) & 0xff;
                    gSum += (c >>> 8) & 0xff;
                    bSum += c & 0xff;
                }
                for (int x = 0; x < w; x++) {
                    tmp[rowOff + x] = ((aSum / div) << 24) | ((rSum / div) << 16) | ((gSum / div) << 8) | (bSum / div);
                    int addX = Math.min(w - 1, x + r + 1);
                    int remX = Math.max(0, x - r);
                    int cAdd = pix[rowOff + addX];
                    int cRem = pix[rowOff + remX];
                    aSum += ((cAdd >>> 24) & 0xff) - ((cRem >>> 24) & 0xff);
                    rSum += ((cAdd >>> 16) & 0xff) - ((cRem >>> 16) & 0xff);
                    gSum += ((cAdd >>> 8) & 0xff) - ((cRem >>> 8) & 0xff);
                    bSum += (cAdd & 0xff) - (cRem & 0xff);
                }
            }
            for (int x = 0; x < w; x++) {
                int rSum = 0, gSum = 0, bSum = 0, aSum = 0;
                for (int k = -r; k <= r; k++) {
                    int c = tmp[Math.max(0, Math.min(h - 1, k)) * w + x];
                    aSum += (c >>> 24) & 0xff;
                    rSum += (c >>> 16) & 0xff;
                    gSum += (c >>> 8) & 0xff;
                    bSum += c & 0xff;
                }
                for (int y = 0; y < h; y++) {
                    pix[y * w + x] = ((aSum / div) << 24) | ((rSum / div) << 16) | ((gSum / div) << 8) | (bSum / div);
                    int addY = Math.min(h - 1, y + r + 1);
                    int remY = Math.max(0, y - r);
                    int cAdd = tmp[addY * w + x];
                    int cRem = tmp[remY * w + x];
                    aSum += ((cAdd >>> 24) & 0xff) - ((cRem >>> 24) & 0xff);
                    rSum += ((cAdd >>> 16) & 0xff) - ((cRem >>> 16) & 0xff);
                    gSum += ((cAdd >>> 8) & 0xff) - ((cRem >>> 8) & 0xff);
                    bSum += (cAdd & 0xff) - (cRem & 0xff);
                }
            }
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pix, 0, w, 0, 0, w, h);
        return out;
    }

    public static Bitmap applyBackgroundBokeh(Bitmap src, int blurStrength) {
        Bitmap blurred = applyFastBlur(src, Math.max(6, blurStrength));
        Bitmap result = blurred.copy(Bitmap.Config.ARGB_8888, true);
        if (blurred != src && !blurred.isRecycled()) blurred.recycle();
        Canvas canvas = new Canvas(result);

        Bitmap sharpMask = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas maskCanvas = new Canvas(sharpMask);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float cx = src.getWidth() / 2f;
        float cy = src.getHeight() / 2f;
        float r = Math.min(cx, cy) * 0.78f;
        p.setShader(new RadialGradient(cx, cy, r,
            new int[]{Color.BLACK, Color.BLACK, Color.TRANSPARENT},
            new float[]{0f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        maskCanvas.drawCircle(cx, cy, r, p);

        Paint xfer = new Paint(Paint.ANTI_ALIAS_FLAG);
        xfer.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        maskCanvas.drawBitmap(src, 0, 0, xfer);

        canvas.drawBitmap(sharpMask, 0, 0, null);
        if (!sharpMask.isRecycled()) sharpMask.recycle();
        return result;
    }

    public static Bitmap drawStyledTextWatermark(Bitmap src, String text, float xNorm, float yNorm, float textSizeSp, int color, Typeface tf, boolean gradient) {
        Bitmap out = src.copy(Bitmap.Config.ARGB_8888, true);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(textSizeSp * (out.getWidth() / 360f));
        paint.setTypeface(tf != null ? tf : Typeface.DEFAULT_BOLD);
        paint.setShadowLayer(8f, 3f, 3f, Color.argb(180, 0, 0, 0));

        float x = xNorm * out.getWidth();
        float y = yNorm * out.getHeight();
        if (gradient) {
            paint.setShader(new LinearGradient(x, y - 40, x + 300, y + 20,
                new int[]{Color.parseColor("#FF6CAB"), Color.parseColor("#7366FF")},
                null, Shader.TileMode.CLAMP));
        } else {
            paint.setColor(color);
        }
        canvas.drawText(text, x, y, paint);
        return out;
    }

    public static Bitmap createTwoPhotoCollage(Bitmap topOrLeft, Bitmap bottomOrRight, boolean verticalSplit, int gapPx, int bgColor) {
        int w = 1080;
        int h = 1080;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(bgColor);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        if (verticalSplit) {
            int halfH = (h - gapPx) / 2;
            canvas.drawBitmap(topOrLeft, null, new Rect(0, 0, w, halfH), p);
            canvas.drawBitmap(bottomOrRight, null, new Rect(0, halfH + gapPx, w, h), p);
        } else {
            int halfW = (w - gapPx) / 2;
            canvas.drawBitmap(topOrLeft, null, new Rect(0, 0, halfW, h), p);
            canvas.drawBitmap(bottomOrRight, null, new Rect(halfW + gapPx, 0, w, h), p);
        }
        return out;
    }
}
