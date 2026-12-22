package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

/**
 * ProNleBezierGraphView
 *
 * Interactive Alight Motion-style Cubic-Bezier & Speed Curve Graph Editor.
 * Supports draggable control handles (P1/P2) for easing or 5-point speed curves.
 */
public final class ProNleBezierGraphView extends View {

    public interface Listener {
        void onCurveChanged(float p1x, float p1y, float p2x, float p2y);
        void onSpeedPointsChanged(float[] points);
    }

    private final boolean speedMode;
    private final Listener listener;

    private float p1x = 0.25f, p1y = 0.1f, p2x = 0.25f, p2y = 1.0f;
    private final float[] speedPts = {1.0f, 1.0f, 1.0f, 1.0f, 1.0f}; // 0.1x..10x
    private int activeHandle = -1;

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint curvePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handleDotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public ProNleBezierGraphView(Context ctx, boolean speedMode, Listener listener) {
        super(ctx);
        this.speedMode = speedMode;
        this.listener = listener;

        gridPaint.setColor(Color.parseColor("#2A2F3D"));
        gridPaint.setStrokeWidth(2f);

        curvePaint.setColor(Color.parseColor(speedMode ? "#38BDF8" : "#F43F5E"));
        curvePaint.setStyle(Paint.Style.STROKE);
        curvePaint.setStrokeWidth(6f);

        handleLinePaint.setColor(Color.parseColor("#9CA3AF"));
        handleLinePaint.setStrokeWidth(3f);

        handleDotPaint.setColor(Color.WHITE);
        handleDotPaint.setStyle(Paint.Style.FILL);
    }

    public void setBezierPreset(String name) {
        if ("Linear".equals(name)) { p1x = 0.0f; p1y = 0.0f; p2x = 1.0f; p2y = 1.0f; }
        else if ("Ease In".equals(name)) { p1x = 0.42f; p1y = 0.0f; p2x = 1.0f; p2y = 1.0f; }
        else if ("Ease Out".equals(name)) { p1x = 0.0f; p1y = 0.0f; p2x = 0.58f; p2y = 1.0f; }
        else if ("Bounce".equals(name)) { p1x = 0.34f; p1y = 1.35f; p2x = 0.64f; p2y = 1.0f; }
        else if ("Elastic".equals(name)) { p1x = 0.50f; p1y = -0.35f; p2x = 0.35f; p2y = 1.35f; }
        else { p1x = 0.25f; p1y = 0.10f; p2x = 0.25f; p2y = 1.0f; }
        invalidate();
        if (listener != null) listener.onCurveChanged(p1x, p1y, p2x, p2y);
    }

    public void setSpeedPreset(String preset) {
        float[] src;
        if ("Montage".equals(preset)) src = new float[]{0.6f, 2.8f, 0.5f, 3.2f, 0.8f};
        else if ("Hero".equals(preset)) src = new float[]{1.0f, 3.8f, 0.35f, 3.5f, 1.0f};
        else if ("Bullet".equals(preset)) src = new float[]{4.5f, 0.35f, 0.35f, 0.4f, 4.5f};
        else if ("Jump Cut".equals(preset)) src = new float[]{1.0f, 5.0f, 0.5f, 5.0f, 1.0f};
        else if ("Flash In/Out".equals(preset)) src = new float[]{5.5f, 1.0f, 1.0f, 1.0f, 5.5f};
        else src = new float[]{1.0f, 1.0f, 1.0f, 1.0f, 1.0f};
        System.arraycopy(src, 0, speedPts, 0, 5);
        invalidate();
        if (listener != null) listener.onSpeedPointsChanged(speedPts.clone());
    }

    public static float evalCubicBezier(float t, float p1y, float p2y) {
        float u = 1f - t;
        return 3f * u * u * t * p1y + 3f * u * t * t * p2y + t * t * t;
    }

    @Override
    protected void onDraw(Canvas c) {
        super.onDraw(c);
        float w = getWidth(), h = getHeight();
        float pad = 28f;
        float gw = Math.max(1f, w - pad * 2f);
        float gh = Math.max(1f, h - pad * 2f);

        c.drawColor(Color.parseColor("#0F131A"));
        for (int i = 0; i <= 4; i++) {
            float gx = pad + gw * (i / 4f);
            float gy = pad + gh * (i / 4f);
            c.drawLine(gx, pad, gx, h - pad, gridPaint);
            c.drawLine(pad, gy, w - pad, gy, gridPaint);
        }

        if (!speedMode) {
            float x0 = pad, y0 = h - pad;
            float x3 = w - pad, y3 = pad;
            float x1 = pad + p1x * gw, y1 = h - pad - p1y * gh;
            float x2 = pad + p2x * gw, y2 = h - pad - p2y * gh;

            c.drawLine(x0, y0, x1, y1, handleLinePaint);
            c.drawLine(x3, y3, x2, y2, handleLinePaint);

            Path path = new Path();
            path.moveTo(x0, y0);
            path.cubicTo(x1, y1, x2, y2, x3, y3);
            c.drawPath(path, curvePaint);

            handleDotPaint.setColor(Color.parseColor("#F43F5E"));
            c.drawCircle(x1, y1, 14f, handleDotPaint);
            handleDotPaint.setColor(Color.parseColor("#38BDF8"));
            c.drawCircle(x2, y2, 14f, handleDotPaint);
        } else {
            Path path = new Path();
            for (int i = 0; i < 5; i++) {
                float px = pad + (i / 4f) * gw;
                float norm = Math.max(0f, Math.min(1f, (speedPts[i] - 0.1f) / 6.0f));
                float py = h - pad - norm * gh;
                if (i == 0) path.moveTo(px, py);
                else path.lineTo(px, py);
            }
            c.drawPath(path, curvePaint);
            handleDotPaint.setColor(Color.WHITE);
            for (int i = 0; i < 5; i++) {
                float px = pad + (i / 4f) * gw;
                float norm = Math.max(0f, Math.min(1f, (speedPts[i] - 0.1f) / 6.0f));
                float py = h - pad - norm * gh;
                c.drawCircle(px, py, 13f, handleDotPaint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        float w = Math.max(1f, getWidth()), h = Math.max(1f, getHeight());
        float pad = 28f;
        float gw = Math.max(1f, w - pad * 2f);
        float gh = Math.max(1f, h - pad * 2f);
        int act = ev.getActionMasked();

        if (act == MotionEvent.ACTION_DOWN) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float tx = ev.getX(), ty = ev.getY();
            if (!speedMode) {
                float d1 = (float) Math.hypot(tx - (pad + p1x * gw), ty - (h - pad - p1y * gh));
                float d2 = (float) Math.hypot(tx - (pad + p2x * gw), ty - (h - pad - p2y * gh));
                activeHandle = d1 <= d2 ? 0 : 1;
            } else {
                float best = Float.MAX_VALUE;
                for (int i = 0; i < 5; i++) {
                    float px = pad + (i / 4f) * gw;
                    float d = Math.abs(tx - px);
                    if (d < best) { best = d; activeHandle = i; }
                }
            }
            return true;
        } else if (act == MotionEvent.ACTION_MOVE && activeHandle >= 0) {
            if (!speedMode) {
                float nx = Math.max(0f, Math.min(1f, (ev.getX() - pad) / gw));
                float ny = Math.max(-0.4f, Math.min(1.4f, (h - pad - ev.getY()) / gh));
                if (activeHandle == 0) { p1x = nx; p1y = ny; }
                else { p2x = nx; p2y = ny; }
                invalidate();
                if (listener != null) listener.onCurveChanged(p1x, p1y, p2x, p2y);
            } else {
                float norm = Math.max(0f, Math.min(1f, (h - pad - ev.getY()) / gh));
                speedPts[activeHandle] = 0.1f + norm * 6.0f;
                invalidate();
                if (listener != null) listener.onSpeedPointsChanged(speedPts.clone());
            }
            return true;
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            getParent().requestDisallowInterceptTouchEvent(false);
            activeHandle = -1;
            return true;
        }
        return super.onTouchEvent(ev);
    }
}
