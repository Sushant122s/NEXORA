package com.acf.standalone.media;

import java.io.File;
import java.util.Locale;

/**
 * ProNleColorGradingSuite
 *
 * Full Pro Color Grading state: Exposure, Contrast, Highlights, Shadows, Whites, Blacks,
 * Temp, Tint, Vibrance, Saturation, Vignette, Sharpen, Fade, Film Grain,
 * 8-channel HSL (Red, Orange, Yellow, Green, Cyan, Blue, Purple, Magenta),
 * .cube 3D LUT tinting, Copy/Paste adjustments, and FFmpeg filter generation.
 */
public final class ProNleColorGradingSuite {

    public static final String[] HSL_CHANNELS = {
        "Red", "Orange", "Yellow", "Green", "Cyan", "Blue", "Purple", "Magenta"
    };

    public static final class GradeData {
        public float exposure = 0f;     // -100..100
        public float contrast = 0f;     // -100..100
        public float highlights = 0f;   // -100..100
        public float shadows = 0f;      // -100..100
        public float whites = 0f;       // -100..100
        public float blacks = 0f;       // -100..100
        public float temp = 0f;         // -100..100
        public float tint = 0f;         // -100..100
        public float vibrance = 0f;     // -100..100
        public float saturation = 0f;   // -100..100
        public float vignette = 0f;     // 0..100
        public float sharpen = 0f;      // 0..100
        public float fade = 0f;         // 0..100
        public float grain = 0f;        // 0..100
        public String lutName = "None";
        public String lutPath = "";
        public float lutStrength = 1.0f;
        public float[] lutRgb = {1f, 1f, 1f};
        // 8 HSL channels x [H, S, L] (-50..+50)
        public final float[][] hsl = new float[8][3];

        public GradeData copy() {
            GradeData g = new GradeData();
            g.exposure = exposure; g.contrast = contrast;
            g.highlights = highlights; g.shadows = shadows;
            g.whites = whites; g.blacks = blacks;
            g.temp = temp; g.tint = tint;
            g.vibrance = vibrance; g.saturation = saturation;
            g.vignette = vignette; g.sharpen = sharpen;
            g.fade = fade; g.grain = grain;
            g.lutName = lutName; g.lutPath = lutPath; g.lutStrength = lutStrength;
            System.arraycopy(lutRgb, 0, g.lutRgb, 0, 3);
            for (int i = 0; i < 8; i++) System.arraycopy(hsl[i], 0, g.hsl[i], 0, 3);
            return g;
        }
    }

    public static final GradeData ACTIVE_GRADE = new GradeData();
    public static GradeData CLIPBOARD_GRADE = null;

    private ProNleColorGradingSuite() {}

    public static void syncToLiveVisualKit() {
        ProNleVisualKit.LiveGradeState lv = ProNleVisualKit.LIVE_VIDEO_GRADE;
        lv.brightness = (ACTIVE_GRADE.exposure * 0.55f) + (ACTIVE_GRADE.shadows * 0.2f) + (ACTIVE_GRADE.fade * 0.25f);
        lv.contrast = Math.max(0.5f, Math.min(1.8f, 1.0f + (ACTIVE_GRADE.contrast / 130f) + (ACTIVE_GRADE.whites - ACTIVE_GRADE.blacks) / 400f));
        lv.saturation = Math.max(0.0f, Math.min(2.0f, 1.0f + (ACTIVE_GRADE.saturation / 100f) + (ACTIVE_GRADE.vibrance / 180f)));
        lv.warmth = (ACTIVE_GRADE.temp * 0.4f) + ((ACTIVE_GRADE.lutRgb[0] - ACTIVE_GRADE.lutRgb[2]) * 24f);
    }

    public static void loadCubeLut(File cubeFile) {
        if (cubeFile == null || !cubeFile.exists()) return;
        float[] avg = OfflineVideoProProcessor.parseCubeLutAverageTint(cubeFile);
        ACTIVE_GRADE.lutName = cubeFile.getName();
        ACTIVE_GRADE.lutPath = cubeFile.getAbsolutePath();
        ACTIVE_GRADE.lutRgb[0] = avg[0];
        ACTIVE_GRADE.lutRgb[1] = avg[1];
        ACTIVE_GRADE.lutRgb[2] = avg[2];
        syncToLiveVisualKit();
    }

    public static String buildFfmpegGradeFilter() {
        float bri = Math.max(-0.5f, Math.min(0.5f, ACTIVE_GRADE.exposure / 200f));
        float con = Math.max(0.5f, Math.min(1.8f, 1.0f + ACTIVE_GRADE.contrast / 120f));
        float sat = Math.max(0.0f, Math.min(2.5f, 1.0f + ACTIVE_GRADE.saturation / 100f));
        StringBuilder sb = new StringBuilder();
        sb.append(String.format(Locale.US, "eq=brightness=%.2f:contrast=%.2f:saturation=%.2f", bri, con, sat));
        if (ACTIVE_GRADE.vignette > 3f) {
            float angle = 0.2f + (ACTIVE_GRADE.vignette / 100f) * 0.8f;
            sb.append(String.format(Locale.US, ",vignette=angle=%.2f", angle));
        }
        if (ACTIVE_GRADE.sharpen > 5f) {
            float amt = 0.3f + (ACTIVE_GRADE.sharpen / 100f) * 1.4f;
            sb.append(String.format(Locale.US, ",unsharp=5:5:%.2f:5:5:0.0", amt));
        }
        if (ACTIVE_GRADE.grain > 5f) {
            int str = Math.round((ACTIVE_GRADE.grain / 100f) * 28f);
            sb.append(",noise=alls=").append(str).append(":allf=t");
        }
        return sb.toString();
    }
}
