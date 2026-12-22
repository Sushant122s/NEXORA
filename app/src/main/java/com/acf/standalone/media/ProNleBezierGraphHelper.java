package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public final class ProNleBezierGraphHelper {

    public static final String[] CURVE_PRESETS = {
        "Linear", "Ease In", "Ease Out", "Ease In-Out", "Bounce", "Elastic"
    };

    public static volatile String activeCurve = "Ease In-Out";

    private ProNleBezierGraphHelper() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Evaluates normalized easing curve for t in [0..1]. */
    public static float evaluateCurve(String preset, float t) {
        float x = Math.max(0f, Math.min(1f, t));
        if ("Ease In".equalsIgnoreCase(preset)) {
            return x * x * x;
        } else if ("Ease Out".equalsIgnoreCase(preset)) {
            float inv = 1f - x;
            return 1f - inv * inv * inv;
        } else if ("Ease In-Out".equalsIgnoreCase(preset)) {
            return x * x * (3f - 2f * x);
        } else if ("Bounce".equalsIgnoreCase(preset)) {
            if (x < 1f / 2.75f) return 7.5625f * x * x;
            if (x < 2f / 2.75f) { x -= 1.5f / 2.75f; return 7.5625f * x * x + 0.75f; }
            if (x < 2.5f / 2.75f) { x -= 2.25f / 2.75f; return 7.5625f * x * x + 0.9375f; }
            x -= 2.625f / 2.75f;
            return 7.5625f * x * x + 0.984375f;
        } else if ("Elastic".equalsIgnoreCase(preset)) {
            if (x == 0f || x == 1f) return x;
            return (float) (Math.pow(2.0, -10.0 * x) * Math.sin((x - 0.075) * (2.0 * Math.PI) / 0.3) + 1.0);
        }
        return x; // Linear
    }

    public static void openBezierSheet(Context ctx, LinearLayout sheet, Runnable onCurveChanged) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(ctx);
        title.setText("Keyframe Graph • " + activeCurve);
        title.setTextColor(Color.WHITE);
        title.setTextSize(14f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(title);

        TextView done = new TextView(ctx);
        done.setText("✓");
        done.setTextColor(Color.WHITE);
        done.setTextSize(17f);
        done.setPadding(dp(ctx, 12), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        done.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(done);
        sheet.addView(hdr);

        final CurvePreviewView preview = new CurvePreviewView(ctx);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 76));
        pLp.topMargin = dp(ctx, 8);
        pLp.bottomMargin = dp(ctx, 8);
        sheet.addView(preview, pLp);

        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);

        for (String name : CURVE_PRESETS) {
            TextView chip = new TextView(ctx);
            chip.setText(name);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(11.5f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding(dp(ctx, 13), dp(ctx, 8), dp(ctx, 13), dp(ctx, 8));
            GradientDrawable bg = new GradientDrawable();
            boolean isSel = name.equalsIgnoreCase(activeCurve);
            bg.setColor(Color.parseColor(isSel ? "#1E3A5F" : "#232734"));
            bg.setCornerRadius(dp(ctx, 10));
            bg.setStroke(isSel ? dp(ctx, 2) : 1, Color.parseColor(isSel ? "#38BDF8" : "#374151"));
            chip.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(ctx, 8), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                activeCurve = name;
                Toast.makeText(ctx, "Graph Curve: " + name, Toast.LENGTH_SHORT).show();
                if (onCurveChanged != null) onCurveChanged.run();
                openBezierSheet(ctx, sheet, onCurveChanged);
            });
            row.addView(chip);
        }
        hs.addView(row);
        sheet.addView(hs);
    }

    private static final class CurvePreviewView extends View {
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint curvePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        CurvePreviewView(Context ctx) {
            super(ctx);
            setBackgroundColor(Color.parseColor("#0F131A"));
            gridPaint.setColor(Color.parseColor("#2A2F3D"));
            gridPaint.setStrokeWidth(2f);
            curvePaint.setColor(Color.parseColor("#38BDF8"));
            curvePaint.setStrokeWidth(5f);
            curvePaint.setStyle(Paint.Style.STROKE);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float pad = 16f;
            canvas.drawLine(pad, h - pad, w - pad, h - pad, gridPaint);
            canvas.drawLine(pad, pad, pad, h - pad, gridPaint);

            path.reset();
            int steps = 40;
            for (int i = 0; i <= steps; i++) {
                float t = i / (float) steps;
                float val = Math.max(-0.15f, Math.min(1.15f, evaluateCurve(activeCurve, t)));
                float x = pad + t * (w - 2f * pad);
                float y = (h - pad) - val * (h - 2f * pad);
                if (i == 0) path.moveTo(x, y);
                else path.lineTo(x, y);
            }
            canvas.drawPath(path, curvePaint);
        }
    }
}
