package com.acf.standalone.media;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.BlurMaskFilter;

import java.util.Locale;

/**
 * ProNleMaskChromaEngine
 *
 * Shape Masks (Linear, Mirror, Circle, Rectangle, Heart, Star) with feather & invert,
 * Chroma Key (color + tolerance + spill suppression), and Layer Blending Modes.
 */
public final class ProNleMaskChromaEngine {

    public static final String[] MASK_SHAPES = {
        "None", "Linear", "Mirror", "Circle", "Rectangle", "Heart", "Star"
    };

    public static final String[] BLEND_MODES = {
        "Normal", "Overlay", "Screen", "Multiply", "Soft Light",
        "Hard Light", "Color Dodge", "Difference", "Lighten", "Darken"
    };

    private ProNleMaskChromaEngine() {}

    public static Path buildMaskPath(String shape, float w, float h) {
        Path p = new Path();
        float cx = w * 0.5f, cy = h * 0.5f;
        float r = Math.min(w, h) * 0.38f;
        if ("Linear".equals(shape)) {
            p.addRect(0, 0, w, cy, Path.Direction.CW);
        } else if ("Mirror".equals(shape)) {
            p.addRect(0, cy - r * 0.55f, w, cy + r * 0.55f, Path.Direction.CW);
        } else if ("Circle".equals(shape)) {
            p.addCircle(cx, cy, r, Path.Direction.CW);
        } else if ("Rectangle".equals(shape)) {
            p.addRoundRect(new RectF(cx - r, cy - r * 0.75f, cx + r, cy + r * 0.75f), r * 0.12f, r * 0.12f, Path.Direction.CW);
        } else if ("Heart".equals(shape)) {
            p.moveTo(cx, cy + r * 0.75f);
            p.cubicTo(cx - r * 1.4f, cy - r * 0.1f, cx - r * 0.65f, cy - r * 1.05f, cx, cy - r * 0.35f);
            p.cubicTo(cx + r * 0.65f, cy - r * 1.05f, cx + r * 1.4f, cy - r * 0.1f, cx, cy + r * 0.75f);
            p.close();
        } else if ("Star".equals(shape)) {
            for (int i = 0; i < 10; i++) {
                double ang = Math.toRadians(-90 + i * 36);
                float rad = (i % 2 == 0) ? r : (r * 0.44f);
                float px = cx + (float) (Math.cos(ang) * rad);
                float py = cy + (float) (Math.sin(ang) * rad);
                if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
            }
            p.close();
        } else {
            p.addRect(0, 0, w, h, Path.Direction.CW);
        }
        return p;
    }

    public static Bitmap applyMaskAndChroma(Bitmap src, ProNleProjectModel.PipTrackItem item) {
        if (src == null || item == null) return src;
        int w = src.getWidth(), h = src.getHeight();
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        c.drawBitmap(src, 0, 0, null);

        if (item.chromaEnabled) {
            int[] px = new int[w * h];
            out.getPixels(px, 0, w, 0, 0, w, h);
            int tr = Color.red(item.chromaColor);
            int tg = Color.green(item.chromaColor);
            int tb = Color.blue(item.chromaColor);
            float maxDist = Math.max(20f, item.chromaTolerance * 255f);
            for (int i = 0; i < px.length; i++) {
                int col = px[i];
                int r = Color.red(col), g = Color.green(col), b = Color.blue(col);
                float dist = (float) Math.sqrt((r - tr) * (r - tr) + (g - tg) * (g - tg) + (b - tb) * (b - tb));
                if (dist < maxDist) {
                    px[i] = Color.TRANSPARENT;
                } else if (dist < maxDist * (1f + item.chromaSpill)) {
                    float alpha = (dist - maxDist) / Math.max(1f, maxDist * item.chromaSpill);
                    px[i] = Color.argb(Math.round(Color.alpha(col) * alpha), r, g, b);
                }
            }
            out.setPixels(px, 0, w, 0, 0, w, h);
        }

        if (item.maskShape != null && !"None".equals(item.maskShape)) {
            Bitmap maskBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas mc = new Canvas(maskBmp);
            Paint mp = new Paint(Paint.ANTI_ALIAS_FLAG);
            mp.setColor(Color.WHITE);
            if (item.maskFeather > 0.02f) {
                mp.setMaskFilter(new BlurMaskFilter(Math.max(1f, item.maskFeather * 40f), BlurMaskFilter.Blur.NORMAL));
            }
            Path path = buildMaskPath(item.maskShape, w, h);
            if (item.maskInvert) {
                mc.drawColor(Color.WHITE);
                mp.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            }
            mc.drawPath(path, mp);

            Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
            cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
            c.drawBitmap(maskBmp, 0, 0, cut);
            maskBmp.recycle();
        }
        return out;
    }

    public static PorterDuff.Mode toPorterDuffMode(String blendName) {
        if ("Screen".equals(blendName)) return PorterDuff.Mode.SCREEN;
        if ("Multiply".equals(blendName)) return PorterDuff.Mode.MULTIPLY;
        if ("Overlay".equals(blendName) || "Hard Light".equals(blendName) || "Soft Light".equals(blendName)) return PorterDuff.Mode.OVERLAY;
        if ("Lighten".equals(blendName) || "Color Dodge".equals(blendName)) return PorterDuff.Mode.LIGHTEN;
        if ("Darken".equals(blendName)) return PorterDuff.Mode.DARKEN;
        if ("Difference".equals(blendName)) return PorterDuff.Mode.XOR;
        return PorterDuff.Mode.SRC_OVER;
    }

    public static String buildFfmpegChromaFilter(ProNleProjectModel.PipTrackItem item) {
        if (item == null || !item.chromaEnabled) return "";
        String hex = String.format(Locale.US, "0x%06X", (0xFFFFFF & item.chromaColor));
        float sim = Math.max(0.05f, Math.min(0.65f, item.chromaTolerance));
        float blend = Math.max(0.02f, Math.min(0.45f, item.chromaSpill));
        return String.format(Locale.US, "chromakey=%s:%.2f:%.2f", hex, sim, blend);
    }

    public static String buildFfmpegBlendModeFilter(String blendName) {
        if (blendName == null || "Normal".equalsIgnoreCase(blendName)) return "";
        String n = blendName.trim().toLowerCase(Locale.US);
        String mode;
        if ("overlay".equals(n)) mode = "overlay";
        else if ("screen".equals(n)) mode = "screen";
        else if ("multiply".equals(n)) mode = "multiply";
        else if ("soft light".equals(n)) mode = "softlight";
        else if ("hard light".equals(n)) mode = "hardlight";
        else if ("color dodge".equals(n)) mode = "dodge";
        else if ("difference".equals(n)) mode = "difference";
        else if ("lighten".equals(n)) mode = "lighten";
        else if ("darken".equals(n)) mode = "darken";
        else return "";
        return "blend=all_mode=" + mode;
    }

    public static String buildFfmpegShapeMaskFilter(ProNleProjectModel.PipTrackItem item) {
        if (item == null || item.maskShape == null || "None".equalsIgnoreCase(item.maskShape)) return "";
        String sh = item.maskShape;
        String alphaExpr;
        if ("Circle".equals(sh)) {
            alphaExpr = "if(lte(pow(X-W/2,2)+pow(Y-H/2,2),pow(min(W,H)*0.38,2)),255,0)";
        } else if ("Rectangle".equals(sh)) {
            alphaExpr = "if(between(X,W*0.15,W*0.85)*between(Y,H*0.2,H*0.8),255,0)";
        } else if ("Linear".equals(sh)) {
            alphaExpr = "if(lte(Y,H*0.5),255,0)";
        } else if ("Mirror".equals(sh)) {
            alphaExpr = "if(between(Y,H*0.25,H*0.75),255,0)";
        } else {
            alphaExpr = "if(lte(pow(X-W/2,2)+pow(Y-H/2,2),pow(min(W,H)*0.4,2)),255,0)";
        }
        if (item.maskInvert) {
            alphaExpr = "255-(" + alphaExpr + ")";
        }
        return "format=yuva420p,geq=lum='p(X,Y)':a='" + alphaExpr + "'";
    }
}
