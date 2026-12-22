package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.ExifInterface;
import android.net.Uri;

import com.acf.standalone.auth.SessionManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class PhotoLayerEngine {
    public enum LayerType {
        BASE_PHOTO, TEXT_OVERLAY, STICKER_OVERLAY, ADJUSTMENT_LAYER
    }

    public static class EditorLayer {
        public final String id;
        public final LayerType type;
        public String label;
        public boolean visible = true;
        public float opacity = 1.0f; // 0.0 to 1.0
        public float xFraction = 0.08f;
        public float yFraction = 0.85f;
        public float scale = 1.0f;
        public String blendMode = "Normal";
        public String maskMode = "None"; // None, Gradient, Radial, Brush
        public float maskFeather = 0.15f;
        public String textContent = "";
        public int textColor = Color.WHITE;
        public boolean boldText = true;
        public Bitmap overlayBitmap = null;
        public Bitmap maskBitmap = null;

        public EditorLayer(LayerType type, String label) {
            this.id = UUID.randomUUID().toString();
            this.type = type;
            this.label = label;
        }
    }

    private final Context appContext;
    private final SessionManager session;
    private Bitmap basePhoto;
    private Bitmap composedPreview;
    private final List<EditorLayer> layers = new ArrayList<>();
    private int selectedLayerIdx = 0;

    public PhotoLayerEngine(Context ctx, SessionManager session) {
        this.appContext = ctx.getApplicationContext();
        this.session = session;
        this.session.addCleanupHook(this::clearAll);
    }

    public synchronized void clearAll() {
        if (composedPreview != null && composedPreview != basePhoto && !composedPreview.isRecycled()) {
            composedPreview.recycle();
        }
        composedPreview = null;
        for (EditorLayer l : layers) {
            if (l.overlayBitmap != null && !l.overlayBitmap.isRecycled()) {
                l.overlayBitmap.recycle();
            }
            if (l.maskBitmap != null && !l.maskBitmap.isRecycled()) {
                l.maskBitmap.recycle();
            }
        }
        layers.clear();
        if (basePhoto != null && !basePhoto.isRecycled()) {
            basePhoto.recycle();
        }
        basePhoto = null;
        selectedLayerIdx = 0;
    }

    public static String serializeLayerSummary(List<EditorLayer> list) {
        if (list == null || list.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            EditorLayer l = list.get(i);
            if (i > 0) sb.append(",");
            sb.append(String.format(Locale.US,
                    "{\"label\":\"%s\",\"type\":\"%s\",\"visible\":%s,\"opacity\":%.2f,\"blend\":\"%s\",\"mask\":\"%s\"}",
                    l.label.replace("\"", "'"), l.type.name(), l.visible, l.opacity, l.blendMode, l.maskMode));
        }
        sb.append("]");
        return sb.toString();
    }

    public synchronized boolean hasBasePhoto() {
        return basePhoto != null && !basePhoto.isRecycled();
    }

    public synchronized void loadBasePhoto(Uri uri) throws Exception {
        clearAll();

        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("Cannot read image URI.");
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
        if (decoded == null) throw new IllegalStateException("Failed to decode photo.");

        int deg = 0;
        try (InputStream exifIn = appContext.getContentResolver().openInputStream(uri)) {
            if (exifIn != null) {
                ExifInterface exif = new ExifInterface(exifIn);
                int ori = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                if (ori == ExifInterface.ORIENTATION_ROTATE_90) deg = 90;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_180) deg = 180;
                else if (ori == ExifInterface.ORIENTATION_ROTATE_270) deg = 270;
            }
        } catch (Exception ignored) {}

        if (deg != 0) {
            Matrix m = new Matrix();
            m.postRotate(deg);
            Bitmap rot = Bitmap.createBitmap(decoded, 0, 0, decoded.getWidth(), decoded.getHeight(), m, true);
            if (rot != decoded) decoded.recycle();
            basePhoto = rot;
        } else {
            basePhoto = decoded;
        }

        EditorLayer baseLayer = new EditorLayer(LayerType.BASE_PHOTO, "Base Photo");
        layers.add(baseLayer);
        selectedLayerIdx = 0;
        composeLayers();
    }

    public synchronized List<EditorLayer> getLayers() {
        return new ArrayList<>(layers);
    }

    public synchronized int getSelectedLayerIdx() {
        return selectedLayerIdx;
    }

    public synchronized void selectLayer(int idx) {
        if (idx >= 0 && idx < layers.size()) selectedLayerIdx = idx;
    }

    public synchronized EditorLayer getSelectedLayer() {
        if (selectedLayerIdx >= 0 && selectedLayerIdx < layers.size()) return layers.get(selectedLayerIdx);
        return null;
    }

    public synchronized EditorLayer addTextLayer(String text, float xFrac, float yFrac, int color) {
        if (text == null || text.trim().isEmpty()) throw new IllegalArgumentException("Enter text for layer.");
        EditorLayer tl = new EditorLayer(LayerType.TEXT_OVERLAY, "Text: " + text.trim());
        tl.textContent = text.trim();
        tl.xFraction = Math.max(0.02f, Math.min(0.85f, xFrac));
        tl.yFraction = Math.max(0.08f, Math.min(0.95f, yFrac));
        tl.textColor = color;
        layers.add(tl);
        selectedLayerIdx = layers.size() - 1;
        composeLayers();
        return tl;
    }

    public synchronized void addStickerLayerFromUri(Uri uri, String label) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream bIn = appContext.getContentResolver().openInputStream(uri)) {
            if (bIn == null) throw new IllegalStateException("Cannot open sticker URI.");
            BitmapFactory.decodeStream(bIn, null, bounds);
        }
        int sample = 1;
        while ((bounds.outWidth / sample) > 1024 || (bounds.outHeight / sample) > 1024) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
            Bitmap sticker = BitmapFactory.decodeStream(in, null, opts);
            if (sticker == null) throw new IllegalStateException("Cannot load sticker/overlay image.");
            EditorLayer sl = new EditorLayer(LayerType.STICKER_OVERLAY, label != null ? label : "Overlay Layer");
            sl.overlayBitmap = sticker;
            sl.xFraction = 0.1f;
            sl.yFraction = 0.1f;
            sl.scale = 0.25f;
            layers.add(sl);
            selectedLayerIdx = layers.size() - 1;
            composeLayers();
        }
    }

    public synchronized boolean duplicateSelectedLayer() {
        EditorLayer cur = getSelectedLayer();
        if (cur == null || cur.type == LayerType.BASE_PHOTO) return false;
        EditorLayer dup = new EditorLayer(cur.type, cur.label + " (Copy)");
        dup.visible = cur.visible;
        dup.opacity = cur.opacity;
        dup.xFraction = Math.min(0.85f, cur.xFraction + 0.04f);
        dup.yFraction = Math.min(0.92f, cur.yFraction + 0.04f);
        dup.scale = cur.scale;
        dup.textContent = cur.textContent;
        dup.textColor = cur.textColor;
        dup.boldText = cur.boldText;
        dup.blendMode = cur.blendMode;
        dup.maskMode = cur.maskMode;
        dup.maskFeather = cur.maskFeather;
        if (cur.maskBitmap != null && !cur.maskBitmap.isRecycled()) dup.maskBitmap = cur.maskBitmap.copy(Bitmap.Config.ARGB_8888, false);
        if (cur.overlayBitmap != null && !cur.overlayBitmap.isRecycled()) {
            dup.overlayBitmap = cur.overlayBitmap.copy(Bitmap.Config.ARGB_8888, false);
        }
        layers.add(selectedLayerIdx + 1, dup);
        selectedLayerIdx++;
        composeLayers();
        return true;
    }

    public synchronized boolean moveSelectedLayerUp() {
        if (selectedLayerIdx <= 0 || selectedLayerIdx >= layers.size()) return false;
        Collections.swap(layers, selectedLayerIdx, selectedLayerIdx - 1);
        selectedLayerIdx--;
        composeLayers();
        return true;
    }

    public synchronized boolean toggleSelectedLayerVisibility() {
        EditorLayer cur = getSelectedLayer();
        if (cur == null) return false;
        cur.visible = !cur.visible;
        composeLayers();
        return true;
    }

    public synchronized boolean removeSelectedLayer() {
        EditorLayer cur = getSelectedLayer();
        if (cur == null || cur.type == LayerType.BASE_PHOTO) return false;
        if (cur.overlayBitmap != null && !cur.overlayBitmap.isRecycled()) cur.overlayBitmap.recycle();
        layers.remove(selectedLayerIdx);
        selectedLayerIdx = Math.max(0, Math.min(selectedLayerIdx, layers.size() - 1));
        composeLayers();
        return true;
    }

    public synchronized Bitmap composeLayers() {
        if (!hasBasePhoto()) return null;
        int w = basePhoto.getWidth();
        int h = basePhoto.getHeight();
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);

        for (EditorLayer layer : layers) {
            if (!layer.visible) continue;
            int alpha = Math.max(0, Math.min(255, Math.round(layer.opacity * 255f)));
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setAlpha(alpha);
            if (layer.blendMode != null && !"Normal".equalsIgnoreCase(layer.blendMode)) {
                p.setXfermode(new android.graphics.PorterDuffXfermode(ProNleMaskChromaEngine.toPorterDuffMode(layer.blendMode)));
            }

            if (layer.type == LayerType.BASE_PHOTO) {
                Bitmap drawBase = (layer.maskMode != null && !"None".equals(layer.maskMode))
                        ? ProPhotoStudioPlus.applyLayerMask(basePhoto, layer.maskMode, layer.maskFeather) : basePhoto;
                canvas.drawBitmap(drawBase, 0f, 0f, p);
                if (drawBase != basePhoto && !drawBase.isRecycled()) drawBase.recycle();
            } else if (layer.type == LayerType.ADJUSTMENT_LAYER) {
                ProNleColorGradingSuite.syncToLiveVisualKit();
                Paint adjP = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
                adjP.setAlpha(alpha);
                adjP.setColorFilter(new ColorMatrixColorFilter(ProNleVisualKit.buildColorMatrix(ProNleVisualKit.LIVE_VIDEO_GRADE)));
                Bitmap snap = out.copy(Bitmap.Config.ARGB_8888, false);
                canvas.drawBitmap(snap, 0f, 0f, adjP);
                snap.recycle();
            } else if (layer.type == LayerType.TEXT_OVERLAY && !layer.textContent.isEmpty()) {
                p.setColor(layer.textColor);
                p.setAlpha(alpha);
                p.setTypeface(layer.boldText ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
                p.setTextSize(Math.max(22f, w * 0.045f * layer.scale));
                p.setShadowLayer(6f, 2f, 2f, Color.BLACK);
                canvas.drawText(layer.textContent, w * layer.xFraction, h * layer.yFraction, p);
            } else if (layer.type == LayerType.STICKER_OVERLAY && layer.overlayBitmap != null && !layer.overlayBitmap.isRecycled()) {
                float targetW = Math.max(32f, w * layer.scale);
                float aspect = (float) layer.overlayBitmap.getHeight() / Math.max(1, layer.overlayBitmap.getWidth());
                float targetH = targetW * aspect;
                Bitmap scaled = Bitmap.createScaledBitmap(layer.overlayBitmap, Math.round(targetW), Math.round(targetH), true);
                Bitmap masked = (layer.maskMode != null && !"None".equals(layer.maskMode))
                        ? ProPhotoStudioPlus.applyLayerMask(scaled, layer.maskMode, layer.maskFeather) : scaled;
                canvas.drawBitmap(masked, w * layer.xFraction, h * layer.yFraction, p);
                if (masked != scaled && !masked.isRecycled()) masked.recycle();
                if (scaled != layer.overlayBitmap && !scaled.isRecycled()) scaled.recycle();
            }
        }

        if (composedPreview != null && composedPreview != basePhoto && !composedPreview.isRecycled()) {
            composedPreview.recycle();
        }
        composedPreview = out;
        return composedPreview;
    }

    public synchronized Bitmap getComposedPreview() {
        return composedPreview != null ? composedPreview : basePhoto;
    }

    public synchronized File exportLayeredImage(boolean usePng) throws Exception {
        Bitmap bmp = composeLayers();
        if (bmp == null) throw new IllegalStateException("No photo loaded.");
        String ext = usePng ? "png" : "jpg";
        Bitmap.CompressFormat fmt = usePng ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG;
        String fname = "NEXORA_Layers_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + "." + ext;
        File out = new File(session.getUserDirectory("photos"), fname);
        try (FileOutputStream fos = new FileOutputStream(out)) {
            if (!bmp.compress(fmt, 96, fos)) {
                throw new IllegalStateException("Failed to compress layered image.");
            }
        }
        if (!out.exists() || out.length() == 0) {
            throw new IllegalStateException("Exported image file is empty.");
        }
        return out;
    }
}
