package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.media.MediaMetadataRetriever;
import android.view.TextureView;
import android.view.View;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public final class ProNleVisualKit {

    public static class LiveGradeState {
        public float brightness = 0f;    // -80 to +80
        public float contrast = 1.0f;    // 0.5 to 1.8
        public float saturation = 1.0f;  // 0.0 to 2.0
        public float warmth = 0f;      // -40 to +40
        public int filterIndex = 0;      // 0=Natural, 1=Toasty, 2=Subtle, 3=Fresh, 4=Lively, 5=Crisp, 6=Noir
    }

    public static final LiveGradeState LIVE_VIDEO_GRADE = new LiveGradeState();

    public static ColorMatrix buildColorMatrix(LiveGradeState st) {
        ColorMatrix cm = new ColorMatrix();
        cm.setSaturation(st.saturation);

        float c = st.contrast;
        float b = st.brightness;
        float rShift = st.warmth;
        float gShift = 0f;
        float bShift = -st.warmth;

        switch (st.filterIndex) {
            case 1: // Toasty (Warm Golden)
                c *= 1.08f; rShift += 24f; gShift += 8f; bShift -= 16f;
                break;
            case 2: // Subtle (Soft Film)
                c *= 0.94f; b += 10f; rShift += 6f; bShift += 6f;
                break;
            case 3: // Fresh (Cool Cyan/Teal)
                c *= 1.05f; rShift -= 12f; gShift += 10f; bShift += 20f;
                break;
            case 4: // Lively (Vibrant Pop)
                c *= 1.14f;
                ColorMatrix vib = new ColorMatrix();
                vib.setSaturation(st.saturation * 1.32f);
                cm.postConcat(vib);
                break;
            case 5: // Crisp (High Clarity Contrast)
                c *= 1.24f; b -= 6f;
                break;
            case 6: // Noir (B&W Cinema)
                ColorMatrix bw = new ColorMatrix();
                bw.setSaturation(0f);
                cm.postConcat(bw);
                c *= 1.22f;
                break;
            default:
                break;
        }

        ColorMatrix tone = new ColorMatrix(new float[]{
                c, 0, 0, 0, b + rShift,
                0, c, 0, 0, b + gShift,
                0, 0, c, 0, b + bShift,
                0, 0, 0, 1, 0
        });
        cm.postConcat(tone);
        return cm;
    }

    public static void applyLiveGradeToTextureView(TextureView tv, LiveGradeState st) {
        if (tv == null || st == null) return;
        try {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setColorFilter(new ColorMatrixColorFilter(buildColorMatrix(st)));
            tv.setLayerType(View.LAYER_TYPE_HARDWARE, p);
            tv.setLayerPaint(p);
        } catch (Throwable ignored) {}
    }

    public static Bitmap renderFilteredThumbnail(Bitmap src, int filterIdx) {
        if (src == null) return null;
        LiveGradeState tmp = new LiveGradeState();
        tmp.filterIndex = filterIdx;
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColorFilter(new ColorMatrixColorFilter(buildColorMatrix(tmp)));
        canvas.drawBitmap(src, 0, 0, p);
        return out;
    }

    private static final int THUMB_CACHE_KB = (int) Math.max(4096L, Math.min(32768L, (Runtime.getRuntime().maxMemory() / 1024L) / 8L));
    private static final android.util.LruCache<String, List<Bitmap>> THUMB_CACHE = new android.util.LruCache<String, List<Bitmap>>(THUMB_CACHE_KB) {
        @Override
        protected int sizeOf(String key, List<Bitmap> value) {
            int kb = 0;
            if (value != null) {
                for (Bitmap b : value) {
                    if (b != null && !b.isRecycled()) kb += Math.max(1, b.getAllocationByteCount() / 1024);
                }
            }
            return Math.max(1, kb);
        }
    };

    public static void trimMemory(int level) {
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_MODERATE) {
            THUMB_CACHE.evictAll();
        } else if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            THUMB_CACHE.trimToSize(THUMB_CACHE.maxSize() / 2);
        }
    }

    public static List<Bitmap> extractClipThumbnails(File videoFile, int count) {
        List<Bitmap> frames = new ArrayList<>();
        if (videoFile == null || !videoFile.exists()) return frames;
        String cacheKey = videoFile.getAbsolutePath() + "_" + videoFile.lastModified() + "_" + count;
        List<Bitmap> cached = THUMB_CACHE.get(cacheKey);
        if (cached != null && !cached.isEmpty()) {
            boolean allValid = true;
            for (Bitmap b : cached) {
                if (b == null || b.isRecycled()) { allValid = false; break; }
            }
            if (allValid) return cached;
        }
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        try {
            mmr.setDataSource(videoFile.getAbsolutePath());
            String durStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long durMs = durStr != null ? Long.parseLong(durStr) : 3000L;
            long stepUs = Math.max(250_000L, (durMs * 1000L) / Math.max(1, count));
            for (int i = 0; i < count; i++) {
                Bitmap raw = mmr.getFrameAtTime(i * stepUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                if (raw != null) {
                    Bitmap scaled = Bitmap.createScaledBitmap(raw, 96, 144, true);
                    if (scaled != raw) raw.recycle();
                    frames.add(scaled);
                }
            }
        } catch (Exception ignored) {
        } finally {
            try { mmr.release(); } catch (Exception ignored) {}
        }
        if (!frames.isEmpty()) THUMB_CACHE.put(cacheKey, frames);
        return frames;
    }

    // Crisp White Vector Outline Icon View (Instagram Edits / CapCut Style)
    public static final class VectorIconView extends View {
        private final String type;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public VectorIconView(Context ctx, String type, int color) {
            super(ctx);
            this.type = type;
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4.5f);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth();
            float h = getHeight();
            float cx = w / 2f;
            float cy = h / 2f;
            float r = Math.min(w, h) * 0.34f;

            switch (type) {
                case "audio":
                    c.drawLine(cx - r * 0.3f, cy + r * 0.5f, cx - r * 0.3f, cy - r * 0.6f, paint);
                    c.drawLine(cx + r * 0.5f, cy + r * 0.3f, cx + r * 0.5f, cy - r * 0.8f, paint);
                    c.drawLine(cx - r * 0.3f, cy - r * 0.6f, cx + r * 0.5f, cy - r * 0.8f, paint);
                    c.drawCircle(cx - r * 0.55f, cy + r * 0.55f, r * 0.28f, paint);
                    c.drawCircle(cx + r * 0.25f, cy + r * 0.35f, r * 0.28f, paint);
                    break;
                case "text":
                    c.drawLine(cx - r * 0.8f, cy - r * 0.6f, cx + r * 0.8f, cy - r * 0.6f, paint);
                    c.drawLine(cx, cy - r * 0.6f, cx, cy + r * 0.75f, paint);
                    break;
                case "voice":
                    c.drawRoundRect(new RectF(cx - r * 0.32f, cy - r * 0.75f, cx + r * 0.32f, cy + r * 0.15f), r * 0.32f, r * 0.32f, paint);
                    c.drawArc(new RectF(cx - r * 0.65f, cy - r * 0.35f, cx + r * 0.65f, cy + r * 0.55f), 0, 180, false, paint);
                    c.drawLine(cx, cy + r * 0.55f, cx, cy + r * 0.85f, paint);
                    break;
                case "captions":
                    c.drawRoundRect(new RectF(cx - r * 0.85f, cy - r * 0.6f, cx + r * 0.85f, cy + r * 0.6f), 8f, 8f, paint);
                    c.drawLine(cx - r * 0.45f, cy - r * 0.15f, cx - r * 0.1f, cy - r * 0.15f, paint);
                    c.drawLine(cx + r * 0.1f, cy + r * 0.15f, cx + r * 0.45f, cy + r * 0.15f, paint);
                    break;
                case "adjust":
                    c.drawCircle(cx, cy, r * 0.8f, paint);
                    c.drawLine(cx, cy - r * 0.4f, cx, cy + r * 0.1f, paint);
                    c.drawLine(cx - r * 0.25f, cy - r * 0.15f, cx + r * 0.25f, cy - r * 0.15f, paint);
                    c.drawLine(cx - r * 0.25f, cy + r * 0.35f, cx + r * 0.25f, cy + r * 0.35f, paint);
                    break;
                case "filters":
                    c.drawCircle(cx, cy - r * 0.32f, r * 0.48f, paint);
                    c.drawCircle(cx - r * 0.32f, cy + r * 0.26f, r * 0.48f, paint);
                    c.drawCircle(cx + r * 0.32f, cy + r * 0.26f, r * 0.48f, paint);
                    break;
                case "speed":
                    c.drawArc(new RectF(cx - r * 0.85f, cy - r * 0.75f, cx + r * 0.85f, cy + r * 0.95f), 180, 180, false, paint);
                    c.drawLine(cx, cy + r * 0.2f, cx + r * 0.5f, cy - r * 0.35f, paint);
                    break;
                case "effects":
                    c.drawLine(cx, cy - r * 0.85f, cx, cy + r * 0.85f, paint);
                    c.drawLine(cx - r * 0.85f, cy, cx + r * 0.85f, cy, paint);
                    c.drawLine(cx - r * 0.55f, cy - r * 0.55f, cx + r * 0.55f, cy + r * 0.55f, paint);
                    c.drawLine(cx + r * 0.55f, cy - r * 0.55f, cx - r * 0.55f, cy + r * 0.55f, paint);
                    break;
                case "ratio":
                    c.drawRect(cx - r * 0.75f, cy - r * 0.55f, cx + r * 0.75f, cy + r * 0.55f, paint);
                    break;
                case "split":
                    c.drawLine(cx, cy - r * 0.85f, cx, cy + r * 0.85f, paint);
                    c.drawCircle(cx - r * 0.45f, cy + r * 0.45f, r * 0.22f, paint);
                    c.drawCircle(cx + r * 0.45f, cy + r * 0.45f, r * 0.22f, paint);
                    break;
                case "undo":
                    Path up = new Path();
                    up.moveTo(cx - r * 0.2f, cy - r * 0.55f);
                    up.lineTo(cx - r * 0.7f, cy - r * 0.1f);
                    up.lineTo(cx - r * 0.2f, cy + r * 0.35f);
                    c.drawPath(up, paint);
                    c.drawArc(new RectF(cx - r * 0.65f, cy - r * 0.1f, cx + r * 0.65f, cy + r * 0.75f), 180, 160, false, paint);
                    break;
                case "redo":
                    Path rp = new Path();
                    rp.moveTo(cx + r * 0.2f, cy - r * 0.55f);
                    rp.lineTo(cx + r * 0.7f, cy - r * 0.1f);
                    rp.lineTo(cx + r * 0.2f, cy + r * 0.35f);
                    c.drawPath(rp, paint);
                    c.drawArc(new RectF(cx - r * 0.65f, cy - r * 0.1f, cx + r * 0.65f, cy + r * 0.75f), 200, 160, false, paint);
                    break;
                default:
                    c.drawCircle(cx, cy, r * 0.65f, paint);
                    break;
            }
        }
    }

    // Custom Waveform & Multi-Clip Filmstrip Timeline Bar (Instagram Edits Style)
    public static final class AudioWaveformStrip extends View {
        private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint beatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final String trackTitle;
        private float[] peaks = null;
        private List<Long> beatMsList = new ArrayList<>();
        private int pxPerSec = 54;

        public AudioWaveformStrip(Context ctx, String trackTitle) {
            this(ctx, trackTitle, null);
        }

        public AudioWaveformStrip(Context ctx, String trackTitle, File audioFile) {
            super(ctx);
            this.trackTitle = trackTitle;
            barPaint.setColor(Color.parseColor("#38BDF8"));
            barPaint.setStrokeWidth(4f);
            barPaint.setStrokeCap(Paint.Cap.ROUND);
            beatPaint.setColor(Color.parseColor("#FACC15"));
            beatPaint.setStyle(Paint.Style.FILL);
            if (audioFile != null && audioFile.exists()) {
                com.acf.standalone.core.AppExecutors.io(() -> {
                    float[] extracted = extractRealPeaks(audioFile, 96);
                    if (extracted != null) {
                        com.acf.standalone.core.AppExecutors.main(() -> {
                            peaks = extracted;
                            invalidate();
                        });
                    }
                });
            }
        }

        private static float[] extractRealPeaks(File f, int bins) {
            android.media.MediaExtractor extractor = new android.media.MediaExtractor();
            android.media.MediaCodec codec = null;
            try {
                extractor.setDataSource(f.getAbsolutePath());
                int audioTrack = -1;
                android.media.MediaFormat format = null;
                for (int i = 0; i < extractor.getTrackCount(); i++) {
                    android.media.MediaFormat mf = extractor.getTrackFormat(i);
                    String mime = mf.getString(android.media.MediaFormat.KEY_MIME);
                    if (mime != null && mime.startsWith("audio/")) {
                        audioTrack = i;
                        format = mf;
                        break;
                    }
                }
                if (audioTrack >= 0 && format != null) {
                    extractor.selectTrack(audioTrack);
                    long durUs = format.containsKey(android.media.MediaFormat.KEY_DURATION)
                            ? format.getLong(android.media.MediaFormat.KEY_DURATION) : 10_000_000L;
                    String mime = format.getString(android.media.MediaFormat.KEY_MIME);
                    codec = android.media.MediaCodec.createDecoderByType(mime);
                    codec.configure(format, null, null, 0);
                    codec.start();

                    float[] out = new float[bins];
                    float maxVal = 1f;
                    android.media.MediaCodec.BufferInfo info = new android.media.MediaCodec.BufferInfo();
                    long stepUs = Math.max(20_000L, durUs / Math.max(1, bins));
                    for (int b = 0; b < bins; b++) {
                        long targetUs = b * stepUs;
                        extractor.seekTo(targetUs, android.media.MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                        codec.flush();
                        float binAcc = 0f;
                        int binSamples = 0;
                        for (int attempt = 0; attempt < 4; attempt++) {
                            int inIdx = codec.dequeueInputBuffer(5000L);
                            if (inIdx >= 0) {
                                java.nio.ByteBuffer inBuf = codec.getInputBuffer(inIdx);
                                int sampleSize = extractor.readSampleData(inBuf, 0);
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                                    break;
                                }
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.getSampleTime(), 0);
                                extractor.advance();
                            }
                            int outIdx = codec.dequeueOutputBuffer(info, 5000L);
                            if (outIdx >= 0) {
                                java.nio.ByteBuffer outBuf = codec.getOutputBuffer(outIdx);
                                if (outBuf != null && info.size > 1) {
                                    outBuf.position(info.offset);
                                    outBuf.limit(info.offset + info.size);
                                    java.nio.ShortBuffer sb = outBuf.order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer();
                                    while (sb.hasRemaining()) {
                                        binAcc += Math.abs((int) sb.get());
                                        binSamples++;
                                    }
                                }
                                codec.releaseOutputBuffer(outIdx, false);
                                if (binSamples > 0) break;
                            }
                        }
                        float avg = binSamples > 0 ? (binAcc / binSamples) : 0f;
                        out[b] = avg;
                        if (avg > maxVal) maxVal = avg;
                    }
                    for (int i = 0; i < bins; i++) {
                        out[i] = Math.max(0.12f, Math.min(1.0f, out[i] / maxVal));
                    }
                    return out;
                }
            } catch (Exception ignored) {
            } finally {
                try { if (codec != null) { codec.stop(); codec.release(); } } catch (Exception ignored) {}
                try { extractor.release(); } catch (Exception ignored) {}
            }
            // Fallback for raw WAV
            try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r")) {
                long len = raf.length();
                if (len <= 64) return null;
                long start = Math.min(44L, len / 4);
                long usable = len - start;
                long step = Math.max(16L, usable / bins);
                float[] out = new float[bins];
                byte[] buf = new byte[256];
                float maxVal = 1f;
                for (int i = 0; i < bins; i++) {
                    long pos = start + (i * step);
                    if (pos >= len) break;
                    raf.seek(pos);
                    int r = raf.read(buf, 0, (int) Math.min(buf.length, len - pos));
                    long acc = 0;
                    for (int j = 0; j + 1 < r; j += 2) {
                        short sample = (short) ((buf[j] & 0xff) | (buf[j + 1] << 8));
                        acc += Math.abs((int) sample);
                    }
                    float avg = r > 1 ? (acc / (r / 2f)) : 0f;
                    out[i] = avg;
                    if (avg > maxVal) maxVal = avg;
                }
                for (int i = 0; i < bins; i++) {
                    out[i] = Math.max(0.12f, Math.min(1.0f, out[i] / maxVal));
                }
                return out;
            } catch (Exception ignored) {
                return null;
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth();
            float h = getHeight();
            float mid = h * 0.68f;
            int idx = 0;
            for (float x = 20f; x < w - 20f; x += 9f) {
                float norm = (peaks != null && peaks.length > 0)
                        ? peaks[idx % peaks.length]
                        : (float) Math.abs(Math.sin(x * 0.045) * Math.cos(x * 0.019));
                float amp = norm * (h * 0.28f) + 3f;
                c.drawLine(x, mid - amp, x, mid + amp, barPaint);
                idx++;
            }
            if (beatMsList != null && !beatMsList.isEmpty()) {
                for (Long bMs : beatMsList) {
                    float bx = (bMs / 1000f) * pxPerSec;
                    if (bx >= 8f && bx <= w - 8f) {
                        c.drawCircle(bx, h - 10f, 6f, beatPaint);
                    }
                }
            }
            Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
            tp.setColor(Color.WHITE);
            tp.setTextSize(26f);
            tp.setFakeBoldText(true);
            c.drawText(trackTitle, 20f, h * 0.36f, tp);
        }

        public void setBeatMarkers(List<Long> beats, int pxPerSecond) {
            this.beatMsList = beats != null ? new ArrayList<>(beats) : new ArrayList<>();
            this.pxPerSec = Math.max(10, pxPerSecond);
            invalidate();
        }
    }

    public static void applyGpuLiveEffect(android.view.TextureView tv, String fxName, float intensity01) {
        if (tv == null) return;
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            if (fxName == null || "None".equalsIgnoreCase(fxName) || "none".equalsIgnoreCase(fxName)) {
                tv.setRenderEffect(null);
                return;
            }
            float k = Math.max(0.05f, Math.min(1.0f, intensity01));
            if ("Blur".equalsIgnoreCase(fxName)) {
                float r = 2f + (k * 24f);
                tv.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(r, r, android.graphics.Shader.TileMode.CLAMP));
            } else if ("Black Flash 2".equalsIgnoreCase(fxName) || "Black Fade".equalsIgnoreCase(fxName)) {
                android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
                float sVal = 1.0f - (0.55f * k);
                cm.setScale(sVal, sVal, sVal, 1.0f);
                tv.setRenderEffect(android.graphics.RenderEffect.createColorFilterEffect(new android.graphics.ColorMatrixColorFilter(cm)));
            } else if ("Edge Glow".equalsIgnoreCase(fxName) || "Neon Edge".equalsIgnoreCase(fxName)) {
                android.graphics.ColorMatrix cm = new android.graphics.ColorMatrix();
                cm.setSaturation(1.0f + (1.2f * k));
                tv.setRenderEffect(android.graphics.RenderEffect.createColorFilterEffect(new android.graphics.ColorMatrixColorFilter(cm)));
            } else {
                tv.setRenderEffect(null);
            }
        }
    }

}
