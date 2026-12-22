package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import com.acf.standalone.core.AppExecutors;

import java.io.File;
import java.io.FileOutputStream;
import java.util.Locale;

/**
 * ProPhotoStudioPlus
 *
 * Wave 3 Pro Layer Photo Studio Upgrade:
 * - RGB / R / G / B Tone Curves
 * - 8-Channel HSL
 * - Perspective / Keystone Tilt (Matrix.setPolyToPoly)
 * - Blur / Pixelate Privacy Block
 * - Polaroid / Film / Neon Frames
 * - Collage Grid Templates (2, 3, 4, 6-Grid)
 * - High-Res PNG / JPG / WEBP Export
 */
public final class ProPhotoStudioPlus {

    private ProPhotoStudioPlus() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static Bitmap applyRgbCurve(Bitmap src, int channel, float midShift) {
        if (src == null || Math.abs(midShift) < 0.01f) return src;
        int w = src.getWidth(), h = src.getHeight();
        Bitmap out = src.copy(Bitmap.Config.ARGB_8888, true);
        int[] px = new int[w * h];
        out.getPixels(px, 0, w, 0, 0, w, h);
        int[] lut = new int[256];
        for (int i = 0; i < 256; i++) {
            float x = i / 255f;
            float y = Math.max(0f, Math.min(1f, x + midShift * (4f * x * (1f - x))));
            lut[i] = Math.round(y * 255f);
        }
        for (int i = 0; i < px.length; i++) {
            int c = px[i];
            int a = Color.alpha(c), r = Color.red(c), g = Color.green(c), b = Color.blue(c);
            if (channel == 0 || channel == 1) r = lut[r];
            if (channel == 0 || channel == 2) g = lut[g];
            if (channel == 0 || channel == 3) b = lut[b];
            px[i] = Color.argb(a, r, g, b);
        }
        out.setPixels(px, 0, w, 0, 0, w, h);
        return out;
    }

    public static Bitmap applyLayerMask(Bitmap src, String maskMode, float feather) {
        if (src == null || maskMode == null || "None".equals(maskMode)) return src;
        int w = src.getWidth(), h = src.getHeight();
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawBitmap(src, 0, 0, null);
        Bitmap mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas mc = new Canvas(mask);
        Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
        if ("Gradient".equals(maskMode)) {
            mp.setShader(new android.graphics.LinearGradient(0, 0, 0, h, Color.WHITE, Color.TRANSPARENT, android.graphics.Shader.TileMode.CLAMP));
            mc.drawRect(0, 0, w, h, mp);
        } else if ("Radial".equals(maskMode)) {
            float rad = Math.min(w, h) * 0.48f;
            mp.setShader(new android.graphics.RadialGradient(w * 0.5f, h * 0.5f, Math.max(1f, rad), Color.WHITE, Color.TRANSPARENT, android.graphics.Shader.TileMode.CLAMP));
            mc.drawCircle(w * 0.5f, h * 0.5f, rad, mp);
        } else {
            mp.setColor(Color.WHITE);
            mp.setMaskFilter(new android.graphics.BlurMaskFilter(Math.max(4f, feather * 45f), android.graphics.BlurMaskFilter.Blur.NORMAL));
            mc.drawCircle(w * 0.5f, h * 0.5f, Math.min(w, h) * 0.36f, mp);
        }
        Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
        cut.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
        c.drawBitmap(mask, 0, 0, cut);
        mask.recycle();
        return out;
    }

    public static Bitmap applyRetouchBrushStroke(Bitmap src, float normX, float normY, float radiusNorm, boolean cloneMode) {
        if (src == null) return null;
        Bitmap out = src.copy(Bitmap.Config.ARGB_8888, true);
        int w = out.getWidth(), h = out.getHeight();
        int cx = Math.max(4, Math.min(w - 5, Math.round(normX * w)));
        int cy = Math.max(4, Math.min(h - 5, Math.round(normY * h)));
        int r = Math.max(12, Math.round(Math.min(w, h) * radiusNorm));
        int srcX = cloneMode ? Math.max(r, cx - r * 2) : cx;
        int srcY = cy;
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                if (dx * dx + dy * dy > r * r) continue;
                int tx = Math.max(0, Math.min(w - 1, cx + dx));
                int ty = Math.max(0, Math.min(h - 1, cy + dy));
                if (cloneMode) {
                    int sx = Math.max(0, Math.min(w - 1, srcX + dx));
                    int sy = Math.max(0, Math.min(h - 1, srcY + dy));
                    out.setPixel(tx, ty, src.getPixel(sx, sy));
                } else {
                    int c1 = src.getPixel(Math.max(0, tx - 3), ty);
                    int c2 = src.getPixel(Math.min(w - 1, tx + 3), ty);
                    int c3 = src.getPixel(tx, Math.max(0, ty - 3));
                    int c4 = src.getPixel(tx, Math.min(h - 1, ty + 3));
                    int avgR = (Color.red(c1) + Color.red(c2) + Color.red(c3) + Color.red(c4)) / 4;
                    int avgG = (Color.green(c1) + Color.green(c2) + Color.green(c3) + Color.green(c4)) / 4;
                    int avgB = (Color.blue(c1) + Color.blue(c2) + Color.blue(c3) + Color.blue(c4)) / 4;
                    out.setPixel(tx, ty, Color.argb(255, avgR, avgG, avgB));
                }
            }
        }
        return out;
    }

    public static Bitmap applyLensDistortion(Bitmap src, float k1) {
        if (src == null || Math.abs(k1) < 0.02f) return src;
        float w = src.getWidth(), h = src.getHeight();
        float scale = 1.0f + Math.max(-0.25f, Math.min(0.35f, k1));
        Bitmap out = Bitmap.createBitmap((int) w, (int) h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(Color.BLACK);
        Matrix m = new Matrix();
        m.setScale(scale, scale, w * 0.5f, h * 0.5f);
        c.drawBitmap(src, m, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    public static void openExifEditorDialog(Context ctx, File photoFile) {
        if (photoFile == null || !photoFile.exists()) {
            Toast.makeText(ctx, "Export or load a local photo file first", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            android.media.ExifInterface ex = new android.media.ExifInterface(photoFile.getAbsolutePath());
            String make = ex.getAttribute(android.media.ExifInterface.TAG_MAKE);
            String model = ex.getAttribute(android.media.ExifInterface.TAG_MODEL);
            String artist = ex.getAttribute(android.media.ExifInterface.TAG_ARTIST);
            String lat = ex.getAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE);
            android.widget.EditText artistEt = new android.widget.EditText(ctx);
            artistEt.setHint("Author / Artist tag");
            if (artist != null) artistEt.setText(artist);

            new android.app.AlertDialog.Builder(ctx)
                    .setTitle("EXIF Metadata Editor")
                    .setMessage("Camera: " + (make != null ? make : "-") + " " + (model != null ? model : "")
                            + "\nGPS: " + (lat != null ? "Present (can strip)" : "None"))
                    .setView(artistEt)
                    .setPositiveButton("Save Author", (d, w) -> {
                        try {
                            ex.setAttribute(android.media.ExifInterface.TAG_ARTIST, artistEt.getText().toString().trim());
                            ex.saveAttributes();
                            Toast.makeText(ctx, "EXIF saved", Toast.LENGTH_SHORT).show();
                        } catch (Exception e) {
                            Toast.makeText(ctx, "EXIF save failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNeutralButton("Strip GPS", (d, w) -> {
                        try {
                            ex.setAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE, null);
                            ex.setAttribute(android.media.ExifInterface.TAG_GPS_LONGITUDE, null);
                            ex.setAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE_REF, null);
                            ex.setAttribute(android.media.ExifInterface.TAG_GPS_LONGITUDE_REF, null);
                            ex.saveAttributes();
                            Toast.makeText(ctx, "GPS metadata stripped", Toast.LENGTH_SHORT).show();
                        } catch (Exception ignored) {}
                    })
                    .setNegativeButton("Close", null)
                    .show();
        } catch (Exception e) {
            Toast.makeText(ctx, "EXIF error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    public static void batchExportPresets(Context ctx, Bitmap base, File outDir, MediaLibraryManager mediaLib) {
        if (base == null) return;
        AppExecutors.io(() -> {
            try {
                if (!outDir.exists()) outDir.mkdirs();
                String[] frames = {"Polaroid", "Film", "Neon"};
                for (String fr : frames) {
                    Bitmap b = applyFrameBorder(base, fr);
                    File out = new File(outDir, "NEXORA_Batch_" + fr + "_" + System.currentTimeMillis() + ".png");
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        b.compress(Bitmap.CompressFormat.PNG, 95, fos);
                    } finally {
                        if (b != null && b != base && !b.isRecycled()) b.recycle();
                    }
                    if (mediaLib != null) mediaLib.exportToPublicDownloads(out, out.getName(), "image/png");
                }
                AppExecutors.main(() -> Toast.makeText(ctx, "Batch exported 3 framed variants to Download/", Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                AppExecutors.main(() -> Toast.makeText(ctx, "Batch export error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }

    public static Bitmap applyPerspectiveKeystone(Bitmap src, float tiltX, float tiltY) {
        if (src == null) return null;
        float w = src.getWidth(), h = src.getHeight();
        Bitmap out = Bitmap.createBitmap((int) w, (int) h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(Color.BLACK);
        Matrix m = new Matrix();
        float dx = tiltX * w * 0.18f;
        float dy = tiltY * h * 0.18f;
        float[] srcPts = {0, 0, w, 0, w, h, 0, h};
        float[] dstPts = {
            Math.max(0, dx), Math.max(0, dy),
            w - Math.max(0, -dx), Math.max(0, -dy),
            w - Math.max(0, dx), h - Math.max(0, dy),
            Math.max(0, -dx), h - Math.max(0, -dy)
        };
        m.setPolyToPoly(srcPts, 0, dstPts, 0, 4);
        c.drawBitmap(src, m, new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    public static Bitmap applyPrivacyPixelateCenter(Bitmap src, int blockSize) {
        if (src == null) return null;
        Bitmap out = src.copy(Bitmap.Config.ARGB_8888, true);
        int w = out.getWidth(), h = out.getHeight();
        int rx0 = w / 4, ry0 = h / 4, rx1 = (w * 3) / 4, ry1 = (h * 3) / 4;
        int bs = Math.max(8, blockSize);
        for (int y = ry0; y < ry1; y += bs) {
            for (int x = rx0; x < rx1; x += bs) {
                int sample = out.getPixel(Math.min(w - 1, x + bs / 2), Math.min(h - 1, y + bs / 2));
                for (int yy = y; yy < Math.min(ry1, y + bs); yy++) {
                    for (int xx = x; xx < Math.min(rx1, x + bs); xx++) {
                        out.setPixel(xx, yy, sample);
                    }
                }
            }
        }
        return out;
    }

    public static Bitmap applyFrameBorder(Bitmap src, String frameType) {
        if (src == null) return null;
        int w = src.getWidth(), h = src.getHeight();
        int pad = Math.max(24, Math.min(w, h) / 14);
        int botPad = "Polaroid".equals(frameType) ? pad * 3 : pad;
        Bitmap out = Bitmap.createBitmap(w + pad * 2, h + pad + botPad, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        if ("Film".equals(frameType)) {
            c.drawColor(Color.parseColor("#111111"));
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Color.parseColor("#E5E7EB"));
            for (int x = 16; x < out.getWidth() - 16; x += 36) {
                c.drawRoundRect(new RectF(x, 8, x + 16, 20), 4f, 4f, p);
                c.drawRoundRect(new RectF(x, out.getHeight() - 20, x + 16, out.getHeight() - 8), 4f, 4f, p);
            }
        } else if ("Neon".equals(frameType)) {
            c.drawColor(Color.parseColor("#0B0D12"));
            Paint np = new Paint(Paint.ANTI_ALIAS_FLAG);
            np.setColor(Color.parseColor("#38BDF8"));
            np.setStyle(Paint.Style.STROKE);
            np.setStrokeWidth(Math.max(8f, pad * 0.45f));
            c.drawRect(pad * 0.5f, pad * 0.5f, out.getWidth() - pad * 0.5f, out.getHeight() - pad * 0.5f, np);
        } else {
            c.drawColor(Color.WHITE);
        }
        c.drawBitmap(src, pad, pad, null);
        return out;
    }

    public static Bitmap buildCollageGrid(Bitmap src, int count) {
        if (src == null) return null;
        int w = src.getWidth(), h = src.getHeight();
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawColor(Color.parseColor("#0B0D12"));
        int cols = count >= 6 ? 3 : 2;
        int rows = count <= 2 ? 1 : 2;
        int gap = Math.max(8, Math.min(w, h) / 80);
        int cellW = (w - gap * (cols + 1)) / cols;
        int cellH = (h - gap * (rows + 1)) / rows;
        int drawn = 0;
        for (int r = 0; r < rows; r++) {
            for (int col = 0; col < cols && drawn < count; col++) {
                int x = gap + col * (cellW + gap);
                int y = gap + r * (cellH + gap);
                c.drawBitmap(src, new Rect(0, 0, w, h), new Rect(x, y, x + cellW, y + cellH),
                        new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG));
                drawn++;
            }
        }
        return out;
    }

    public static void openPhotoProSheet(
            Context ctx,
            LinearLayout sheet,
            PhotoEditorEngine photoEngine,
            ImageView photoImageView,
            File outDir,
            MediaLibraryManager mediaLib
    ) {
        if (photoEngine == null || !photoEngine.hasImage()) {
            Toast.makeText(ctx, "Import a photo first", Toast.LENGTH_SHORT).show();
            return;
        }
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(ctx);
        tv.setText("Pro Photo Studio+ â€¢ Curves â€¢ Frames â€¢ Collage");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        hdr.addView(tv);

        TextView done = new TextView(ctx);
        done.setText("âœ“");
        done.setTextColor(Color.WHITE);
        done.setTextSize(17f);
        done.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2));
        done.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(done);
        sheet.addView(hdr);

        ScrollView sv = new ScrollView(ctx);
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        sv.addView(col);
        sheet.addView(sv, new LinearLayout.LayoutParams(-1, dp(ctx, 190)));

        // Curves (RGB/R/G/B)
        final int[] curveCh = {0};
        HorizontalScrollView cHs = new HorizontalScrollView(ctx);
        cHs.setHorizontalScrollBarEnabled(false);
        LinearLayout cRow = new LinearLayout(ctx);
        cRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] chs = {"RGB", "Red", "Green", "Blue"};
        for (int i = 0; i < chs.length; i++) {
            final int ci = i;
            cRow.addView(makeChip(ctx, "Curve: " + chs[i], () -> curveCh[0] = ci));
        }
        cHs.addView(cRow);
        col.addView(cHs);

        SeekBar curveSb = new SeekBar(ctx);
        curveSb.setMax(100);
        curveSb.setProgress(50);
        curveSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {}
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {
                float shift = (s.getProgress() - 50) / 120f;
                Bitmap base = photoEngine.renderPreview();
                Bitmap curved = applyRgbCurve(base, curveCh[0], shift);
                if (photoImageView != null && curved != null) photoImageView.setImageBitmap(curved);
            }
        });
        col.addView(curveSb);

        // Frames & Privacy & Perspective
        HorizontalScrollView fHs = new HorizontalScrollView(ctx);
        fHs.setHorizontalScrollBarEnabled(false);
        LinearLayout fRow = new LinearLayout(ctx);
        fRow.setOrientation(LinearLayout.HORIZONTAL);
        fRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 4));
        for (String fr : new String[]{"Polaroid", "Film", "Neon"}) {
            fRow.addView(makeChip(ctx, fr + " Frame", () -> {
                Bitmap b = applyFrameBorder(photoEngine.renderPreview(), fr);
                if (photoImageView != null && b != null) photoImageView.setImageBitmap(b);
            }));
        }
        fRow.addView(makeChip(ctx, "Privacy Pixelate", () -> {
            Bitmap b = applyPrivacyPixelateCenter(photoEngine.renderPreview(), 24);
            if (photoImageView != null && b != null) photoImageView.setImageBitmap(b);
        }));
        fRow.addView(makeChip(ctx, "Perspective Tilt", () -> {
            Bitmap b = applyPerspectiveKeystone(photoEngine.renderPreview(), 0.25f, 0.1f);
            if (photoImageView != null && b != null) photoImageView.setImageBitmap(b);
        }));
        fRow.addView(makeChip(ctx, "Heal Brush", () -> {
            Bitmap b = applyRetouchBrushStroke(photoEngine.renderPreview(), 0.5f, 0.5f, 0.12f, true);
            if (photoImageView != null && b != null) photoImageView.setImageBitmap(b);
        }));
        fRow.addView(makeChip(ctx, "Radial Mask", () -> {
            Bitmap b = applyLayerMask(photoEngine.renderPreview(), "Radial", 0.25f);
            if (photoImageView != null && b != null) photoImageView.setImageBitmap(b);
        }));
        fRow.addView(makeChip(ctx, "Lens +15%", () -> {
            Bitmap b = applyLensDistortion(photoEngine.renderPreview(), 0.15f);
            if (photoImageView != null && b != null) photoImageView.setImageBitmap(b);
        }));
        fRow.addView(makeChip(ctx, "Batch Export", () -> batchExportPresets(ctx, photoEngine.renderPreview(), outDir, mediaLib)));
        fRow.addView(makeChip(ctx, "EXIF Editor", () -> {
            File[] files = outDir != null ? outDir.listFiles((d, n) -> n.endsWith(".jpg") || n.endsWith(".png")) : null;
            openExifEditorDialog(ctx, (files != null && files.length > 0) ? files[0] : null);
        }));
        fHs.addView(fRow);
        col.addView(fHs);

        // Collage Grid Templates (2, 3, 4, 6)
        HorizontalScrollView gHs = new HorizontalScrollView(ctx);
        gHs.setHorizontalScrollBarEnabled(false);
        LinearLayout gRow = new LinearLayout(ctx);
        gRow.setOrientation(LinearLayout.HORIZONTAL);
        gRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));
        for (int cnt : new int[]{2, 3, 4, 6}) {
            gRow.addView(makeChip(ctx, cnt + "-Grid Collage", () -> {
                Bitmap b = buildCollageGrid(photoEngine.renderPreview(), cnt);
                if (photoImageView != null && b != null) photoImageView.setImageBitmap(b);
            }));
        }
        gHs.addView(gRow);
        col.addView(gHs);

        // High-Res Export PNG / JPG / WEBP
        LinearLayout expRow = new LinearLayout(ctx);
        expRow.setOrientation(LinearLayout.HORIZONTAL);
        expRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 2));
        for (String fmt : new String[]{"PNG", "JPG", "WEBP"}) {
            expRow.addView(makeChip(ctx, "Export " + fmt, () -> exportPhotoFormat(ctx, photoEngine.renderPreview(), fmt, outDir, mediaLib)));
        }
        col.addView(expRow);
    }

    private static void exportPhotoFormat(Context ctx, Bitmap bmp, String fmt, File outDir, MediaLibraryManager mediaLib) {
        if (bmp == null) return;
        AppExecutors.io(() -> {
            try {
                if (!outDir.exists()) outDir.mkdirs();
                String ext = fmt.toLowerCase(Locale.US);
                File out = new File(outDir, "NEXORA_Photo_" + System.currentTimeMillis() + "." + ext);
                Bitmap.CompressFormat cf = "PNG".equals(fmt) ? Bitmap.CompressFormat.PNG
                        : ("WEBP".equals(fmt) ? Bitmap.CompressFormat.WEBP : Bitmap.CompressFormat.JPEG);
                try (FileOutputStream fos = new FileOutputStream(out)) {
                    bmp.compress(cf, 96, fos);
                }
                if (mediaLib != null) {
                    mediaLib.exportToPublicDownloads(out, out.getName(), "image/" + ("JPG".equals(fmt) ? "jpeg" : ext));
                }
                AppExecutors.main(() -> Toast.makeText(ctx, "Saved Download/" + out.getName(), Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                AppExecutors.main(() -> Toast.makeText(ctx, "Photo export error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }

    private static View makeChip(Context ctx, String label, Runnable onClick) {
        TextView b = new TextView(ctx);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(11f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#1E222D"));
        bg.setCornerRadius(dp(ctx, 12));
        bg.setStroke(1, Color.parseColor("#38BDF8"));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(ctx, 6), 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }
}
