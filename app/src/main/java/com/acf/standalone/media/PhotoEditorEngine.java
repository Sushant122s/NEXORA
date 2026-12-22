package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.graphics.Shader;
import android.graphics.Typeface;
import android.media.ExifInterface;
import android.net.Uri;

import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.core.SafeLog;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Deque;
import java.util.Locale;

public final class PhotoEditorEngine {
    public static class PhotoState {
        public float brightness = 0f;
        public float contrast = 1.0f;
        public float exposure = 1.0f;
        public float warmth = 0f;
        public float tint = 0f;
        public float saturation = 1.0f;
        public int rotationDeg = 0;
        public boolean flipH = false;
        public boolean flipV = false;
        public int filterIndex = 0;     // 0=Natural, 1=Kodak Warm, 2=Cyber Neon, 3=B&W Noir, 4=High Contrast, 5=Vintage Sepia
        public int cropIndex = 0;       // 0=Original, 1=1:1, 2=9:16, 3=16:9, 4=4:3
        public float vignette = 0f;
        public float hdrBoost = 0f;
        public int blurRadius = 0;
        public int bokehStrength = 0;
        public float sharpenBoost = 0f;
        public int frameStyle = 0;      // 0=None, 1=Polaroid White, 2=Cinema 2.35:1 Bars, 3=Neon Cyan
        public int hslPreset = 0;       // 0=Off, 1=Warm Reds, 2=Emerald Greens, 3=Cyber Blues, 4=Golden Skin
        public int duotonePreset = 0;   // 0=Off, 1=Cyber Pink-Cyan, 2=Sunset Gold-Purple, 3=Matrix Emerald
        public boolean pixelatePrivacy = false;
        public String watermarkText = "";

        public PhotoState copy() {
            PhotoState c = new PhotoState();
            c.brightness = this.brightness;
            c.contrast = this.contrast;
            c.exposure = this.exposure;
            c.warmth = this.warmth;
            c.tint = this.tint;
            c.saturation = this.saturation;
            c.rotationDeg = this.rotationDeg;
            c.flipH = this.flipH;
            c.flipV = this.flipV;
            c.filterIndex = this.filterIndex;
            c.cropIndex = this.cropIndex;
            c.vignette = this.vignette;
            c.hdrBoost = this.hdrBoost;
            c.blurRadius = this.blurRadius;
            c.bokehStrength = this.bokehStrength;
            c.sharpenBoost = this.sharpenBoost;
            c.frameStyle = this.frameStyle;
            c.hslPreset = this.hslPreset;
            c.duotonePreset = this.duotonePreset;
            c.pixelatePrivacy = this.pixelatePrivacy;
            c.watermarkText = this.watermarkText;
            return c;
        }
    }

    private final Context appContext;
    private final SessionManager session;
    private Uri sourceUri;
    private Bitmap baseBitmap;
    private Bitmap currentPreview;
    private PhotoState currentState = new PhotoState();
    private PhotoState copiedPreset = null;
    private final Deque<PhotoState> undoStack = new ArrayDeque<>();
    private final Deque<PhotoState> redoStack = new ArrayDeque<>();

    public PhotoEditorEngine(Context ctx, SessionManager session) {
        this.appContext = ctx.getApplicationContext();
        this.session = session;
        this.session.addCleanupHook(this::releaseBitmaps);
    }

    public synchronized void releaseBitmaps() {
        if (currentPreview != null && currentPreview != baseBitmap && !currentPreview.isRecycled()) {
            currentPreview.recycle();
        }
        currentPreview = null;
        if (baseBitmap != null && !baseBitmap.isRecycled()) {
            baseBitmap.recycle();
        }
        baseBitmap = null;
        sourceUri = null;
        undoStack.clear();
        redoStack.clear();
        currentState = new PhotoState();
    }

    public synchronized boolean hasImage() {
        return baseBitmap != null && !baseBitmap.isRecycled();
    }

    public synchronized Bitmap getOriginalBitmap() { return baseBitmap; }
    public synchronized Bitmap getPreviewBitmap() { return currentPreview != null ? currentPreview : baseBitmap; }
    public synchronized PhotoState getState() { return currentState; }

    public synchronized void copyCurrentGradePreset() {
        copiedPreset = currentState.copy();
    }

    public synchronized boolean pasteGradePreset() {
        if (copiedPreset == null || !hasImage()) return false;
        pushUndoSnapshot();
        currentState = copiedPreset.copy();
        renderPreview();
        return true;
    }

    public synchronized void applyMagicAutoEnhance() {
        if (!hasImage()) return;
        pushUndoSnapshot();
        currentState.brightness = 10f;
        currentState.contrast = 1.16f;
        currentState.saturation = 1.18f;
        currentState.hdrBoost = 0.45f;
        currentState.vignette = 0.28f;
        currentState.warmth = 6f;
        renderPreview();
    }

    public synchronized void loadSampledFromUri(Uri uri) throws Exception {
        releaseBitmaps();
        this.sourceUri = uri;
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("Cannot open selected image URI.");
            BitmapFactory.decodeStream(in, null, bounds);
        }

        int maxDim = 2048;
        int sample = 1;
        while ((bounds.outWidth / sample) > maxDim || (bounds.outHeight / sample) > maxDim) {
            sample *= 2;
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
        Bitmap decoded;
        try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
            decoded = BitmapFactory.decodeStream(in, null, opts);
        }
        if (decoded == null) throw new IllegalStateException("Unable to decode image file.");

        int exifDeg = 0;
        try (InputStream exifIn = appContext.getContentResolver().openInputStream(uri)) {
            if (exifIn != null) {
                ExifInterface exif = new ExifInterface(exifIn);
                int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (orientation == ExifInterface.ORIENTATION_ROTATE_90) exifDeg = 90;
                else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) exifDeg = 180;
                else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) exifDeg = 270;
            }
        } catch (Exception ignored) {}

        if (exifDeg != 0) {
            Matrix m = new Matrix();
            m.postRotate(exifDeg);
            Bitmap rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), m, true);
            if (rotated != decoded) decoded.recycle();
            baseBitmap = rotated;
        } else {
            baseBitmap = decoded;
        }

        currentState = new PhotoState();
        renderPreview();
    }

    public synchronized void pushUndoSnapshot() {
        if (undoStack.size() >= 15) undoStack.removeFirst();
        undoStack.addLast(currentState.copy());
        redoStack.clear();
    }

    public synchronized boolean canUndo() { return !undoStack.isEmpty(); }
    public synchronized boolean canRedo() { return !redoStack.isEmpty(); }

    public synchronized Bitmap undo() {
        if (undoStack.isEmpty()) return getPreviewBitmap();
        redoStack.addLast(currentState.copy());
        currentState = undoStack.removeLast();
        return renderPreview();
    }

    public synchronized Bitmap redo() {
        if (redoStack.isEmpty()) return getPreviewBitmap();
        undoStack.addLast(currentState.copy());
        currentState = redoStack.removeLast();
        return renderPreview();
    }

    public synchronized Bitmap resetAll() {
        pushUndoSnapshot();
        currentState = new PhotoState();
        return renderPreview();
    }

    public synchronized Bitmap renderPreview() {
        if (!hasImage()) return null;
        Bitmap out = renderOnSource(baseBitmap);
        return out;
    }

    private Bitmap renderOnSource(Bitmap sourceBmp) {
        Matrix m = new Matrix();
        m.postRotate(currentState.rotationDeg);
        m.postScale(currentState.flipH ? -1f : 1f, currentState.flipV ? -1f : 1f);
        Bitmap transformed = Bitmap.createBitmap(sourceBmp, 0, 0, sourceBmp.getWidth(), sourceBmp.getHeight(), m, true);

        if (currentState.cropIndex > 0) {
            int w = transformed.getWidth();
            int h = transformed.getHeight();
            int tw = w, th = h;
            if (currentState.cropIndex == 1) {
                int s = Math.min(w, h);
                tw = s; th = s;
            } else if (currentState.cropIndex == 2) {
                if (w * 16 > h * 9) { th = h; tw = (h * 9) / 16; }
                else { tw = w; th = (w * 16) / 9; }
            } else if (currentState.cropIndex == 3) {
                if (w * 9 > h * 16) { th = h; tw = (h * 16) / 9; }
                else { tw = w; th = (w * 9) / 16; }
            } else if (currentState.cropIndex == 4) {
                if (w * 3 > h * 4) { th = h; tw = (h * 4) / 3; }
                else { tw = w; th = (w * 3) / 4; }
            } else if (currentState.cropIndex == 5) {
                if (w * 5 > h * 4) { th = h; tw = (h * 4) / 5; }
                else { tw = w; th = (w * 5) / 4; }
            }
            int x = Math.max(0, (w - tw) / 2);
            int y = Math.max(0, (h - th) / 2);
            Bitmap cropped = Bitmap.createBitmap(transformed, x, y, Math.max(1, tw), Math.max(1, th));
            if (cropped != transformed && transformed != sourceBmp) transformed.recycle();
            transformed = cropped;
        }

        if (currentState.pixelatePrivacy) {
            int pw = Math.max(16, transformed.getWidth() / 28);
            int ph = Math.max(16, transformed.getHeight() / 28);
            Bitmap tiny = Bitmap.createScaledBitmap(transformed, pw, ph, false);
            Bitmap pix = Bitmap.createScaledBitmap(tiny, transformed.getWidth(), transformed.getHeight(), false);
            tiny.recycle();
            if (transformed != sourceBmp) transformed.recycle();
            transformed = pix;
        } else if (currentState.blurRadius > 0) {
            Bitmap blurred = OfflinePhotoProProcessor.applyFastBlur(transformed, currentState.blurRadius);
            if (blurred != transformed && transformed != sourceBmp) transformed.recycle();
            transformed = blurred;
        } else if (currentState.bokehStrength > 0) {
            Bitmap bokeh = OfflinePhotoProProcessor.applyBackgroundBokeh(transformed, currentState.bokehStrength);
            if (bokeh != transformed && transformed != sourceBmp) transformed.recycle();
            transformed = bokeh;
        }

        Bitmap out = Bitmap.createBitmap(transformed.getWidth(), transformed.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(currentState.saturation);

        float c = (currentState.contrast + currentState.hdrBoost * 0.35f + currentState.sharpenBoost * 0.25f) * currentState.exposure;
        if (currentState.filterIndex == 4) c *= 1.25f;
        float b = currentState.brightness;
        float rShift = currentState.warmth + (currentState.filterIndex == 1 ? 18f : (currentState.filterIndex == 5 ? 24f : 0f));
        float gShift = currentState.tint;
        float bShift = -currentState.warmth + (currentState.filterIndex == 2 ? 24f : (currentState.filterIndex == 5 ? -18f : 0f));

        if (currentState.hslPreset == 1) rShift += 28f;
        else if (currentState.hslPreset == 2) gShift += 26f;
        else if (currentState.hslPreset == 3) bShift += 30f;
        else if (currentState.hslPreset == 4) { rShift += 16f; gShift += 8f; }

        ColorMatrix colorAdjust = new ColorMatrix(new float[]{
                c, 0, 0, 0, b + rShift,
                0, c, 0, 0, b + gShift,
                0, 0, c, 0, b + bShift,
                0, 0, 0, 1, 0
        });
        cm.postConcat(colorAdjust);

        if (currentState.filterIndex == 3 || currentState.duotonePreset > 0) {
            ColorMatrix bw = new ColorMatrix();
            bw.setSaturation(0f);
            cm.postConcat(bw);
        }

        paint.setColorFilter(new ColorMatrixColorFilter(cm));
        canvas.drawBitmap(transformed, 0, 0, paint);

        if (transformed != sourceBmp && !transformed.isRecycled()) {
            transformed.recycle();
        }

        // Duotone Gradient Map Overlay
        if (currentState.duotonePreset > 0) {
            int c1 = currentState.duotonePreset == 1 ? 0x66EC4899 : (currentState.duotonePreset == 2 ? 0x66F59E0B : 0x6610B981);
            int c2 = currentState.duotonePreset == 1 ? 0x6606B6D4 : (currentState.duotonePreset == 2 ? 0x667C3AED : 0x66064E3B);
            Paint dp = new Paint(Paint.ANTI_ALIAS_FLAG);
            dp.setShader(new LinearGradient(0, 0, out.getWidth(), out.getHeight(), c1, c2, Shader.TileMode.CLAMP));
            dp.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SCREEN));
            canvas.drawRect(0, 0, out.getWidth(), out.getHeight(), dp);
        }

        if (currentState.vignette > 0.01f) {
            float rad = Math.max(out.getWidth(), out.getHeight()) * 0.75f;
            RadialGradient rg = new RadialGradient(
                out.getWidth() / 2f, out.getHeight() / 2f, rad,
                new int[]{Color.TRANSPARENT, Color.argb((int)(185 * Math.min(1f, currentState.vignette)), 0, 0, 0)},
                new float[]{0.45f, 1.0f}, Shader.TileMode.CLAMP
            );
            Paint vp = new Paint(Paint.ANTI_ALIAS_FLAG);
            vp.setShader(rg);
            canvas.drawRect(0, 0, out.getWidth(), out.getHeight(), vp);
        }

        if (currentState.frameStyle > 0) {
            Paint fp = new Paint(Paint.ANTI_ALIAS_FLAG);
            if (currentState.frameStyle == 1) {
                fp.setStyle(Paint.Style.STROKE);
                fp.setColor(Color.WHITE);
                fp.setStrokeWidth(out.getWidth() * 0.05f);
                canvas.drawRect(0, 0, out.getWidth(), out.getHeight(), fp);
            } else if (currentState.frameStyle == 2) {
                fp.setStyle(Paint.Style.FILL);
                fp.setColor(Color.BLACK);
                float bar = out.getHeight() * 0.11f;
                canvas.drawRect(0, 0, out.getWidth(), bar, fp);
                canvas.drawRect(0, out.getHeight() - bar, out.getWidth(), out.getHeight(), fp);
            } else if (currentState.frameStyle == 3) {
                fp.setStyle(Paint.Style.STROKE);
                fp.setColor(Color.parseColor("#38BDF8"));
                fp.setStrokeWidth(out.getWidth() * 0.025f);
                canvas.drawRect(12, 12, out.getWidth() - 12, out.getHeight() - 12, fp);
            }
        }

        if (currentState.watermarkText != null && !currentState.watermarkText.trim().isEmpty()) {
            Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            textPaint.setColor(Color.WHITE);
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            textPaint.setTextSize(Math.max(24f, out.getWidth() * 0.045f));
            textPaint.setShadowLayer(6f, 2f, 2f, Color.BLACK);
            canvas.drawText(currentState.watermarkText.trim(), out.getWidth() * 0.05f, out.getHeight() * 0.93f, textPaint);
        }

        if (currentPreview != null && currentPreview != baseBitmap && !currentPreview.isRecycled()) {
            currentPreview.recycle();
        }
        currentPreview = out;
        return currentPreview;
    }

    private String lastExportWarning = "";

    public synchronized String getLastExportWarning() {
        return lastExportWarning;
    }

    public synchronized File exportPhoto(int formatIdx, int qualityPercent) throws Exception {
        if (!hasImage()) throw new IllegalStateException("No photo loaded to export.");
        lastExportWarning = "";
        Bitmap bmp = null;
        boolean recycleAfter = false;
        if (sourceUri != null) {
            Bitmap fullSrc = null;
            try {
                BitmapFactory.Options fullOpts = new BitmapFactory.Options();
                fullOpts.inSampleSize = 1;
                fullOpts.inPreferredConfig = Bitmap.Config.ARGB_8888;
                try (InputStream in = appContext.getContentResolver().openInputStream(sourceUri)) {
                    fullSrc = BitmapFactory.decodeStream(in, null, fullOpts);
                }
                if (fullSrc != null) {
                    int exifDeg = 0;
                    try (InputStream exifIn = appContext.getContentResolver().openInputStream(sourceUri)) {
                        if (exifIn != null) {
                            ExifInterface exif = new ExifInterface(exifIn);
                            int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                            if (ori == ExifInterface.ORIENTATION_ROTATE_90) exifDeg = 90;
                            else if (ori == ExifInterface.ORIENTATION_ROTATE_180) exifDeg = 180;
                            else if (ori == ExifInterface.ORIENTATION_ROTATE_270) exifDeg = 270;
                        }
                    } catch (Exception ignored) {}
                    if (exifDeg != 0) {
                        Matrix em = new Matrix();
                        em.postRotate(exifDeg);
                        Bitmap rotFull = Bitmap.createBitmap(fullSrc, 0, 0, fullSrc.getWidth(), fullSrc.getHeight(), em, true);
                        if (rotFull != fullSrc) fullSrc.recycle();
                        fullSrc = rotFull;
                    }
                    bmp = renderOnSource(fullSrc);
                    if (bmp != fullSrc && !fullSrc.isRecycled()) fullSrc.recycle();
                    fullSrc = null;
                    recycleAfter = true;
                }
            } catch (OutOfMemoryError oom) {
                lastExportWarning = "Full-resolution export exceeded device memory; exported at preview resolution.";
                SafeLog.error("PhotoEditorEngine", lastExportWarning, oom);
            } catch (Exception ex) {
                lastExportWarning = "Full-resolution decode failed (" + ex.getMessage() + "); exported at preview resolution.";
                SafeLog.error("PhotoEditorEngine", lastExportWarning, ex);
            } finally {
                if (fullSrc != null && fullSrc != bmp && !fullSrc.isRecycled()) fullSrc.recycle();
            }
        }
        if (bmp == null) {
            bmp = renderPreview();
            recycleAfter = false;
        }

        String ext = formatIdx == 1 ? "jpg" : (formatIdx == 2 ? "webp" : "png");
        Bitmap.CompressFormat fmt = formatIdx == 1 ? Bitmap.CompressFormat.JPEG
                : (formatIdx == 2 ? Bitmap.CompressFormat.WEBP : Bitmap.CompressFormat.PNG);

        String fname = "NEXORA_Photo_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + "." + ext;
        File out = new File(session.getUserDirectory("photos"), fname);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            if (!bmp.compress(fmt, Math.max(50, Math.min(100, qualityPercent)), fos)) {
                throw new IllegalStateException("Bitmap compression failed.");
            }
        } finally {
            if (recycleAfter && bmp != null && bmp != currentPreview && bmp != baseBitmap && !bmp.isRecycled()) {
                bmp.recycle();
            }
        }
        if (!out.exists() || out.length() == 0) {
            throw new IllegalStateException("Exported image file is empty.");
        }
        return out;
    }
}
