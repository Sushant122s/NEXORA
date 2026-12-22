package com.acf.standalone.media;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import java.util.List;
import java.util.Random;

/**
 * ProNleTimelineUi
 *
 * Programmatic builders for the purple "Main video | Effect" bar, the
 * CapCut-style beats panel and the Adjust sliders. No layout XML needed.
 */
public final class ProNleTimelineUi {

    public interface PlayheadProvider {
        long getPlayheadMs();
        long getDurationMs();
        void seekTo(long ms);
    }

    public interface EffectBarListener {
        void onEffectToolbarRequested(boolean visible);
        void onEffectAdjustRequested();
        void onEffectReplaceRequested();
        void onEffectDuplicateRequested();
        void onEffectDeleteRequested();
        void onEffectLayerRequested();
    }

    private ProNleTimelineUi() {}

    private static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    /* ---------- 1. PURPLE EFFECT BAR ---------- */

    public static View buildEffectBar(final Context ctx, final EffectBarListener l) {
        final LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
        row.setBackgroundColor(Color.parseColor("#7B2FF7"));

        TextView main = new TextView(ctx);
        main.setText("Main video");
        main.setTextColor(Color.WHITE);
        main.setTextSize(13f);
        row.addView(main);

        TextView sep = new TextView(ctx);
        sep.setText(" | ");
        sep.setTextColor(Color.parseColor("#D1B3FF"));
        sep.setTextSize(13f);
        row.addView(sep);

        final TextView effect = new TextView(ctx);
        effect.setText(ProNleEffectState.hasEffect() ? ProNleEffectState.activeEffect : "Effect");
        effect.setTextColor(Color.WHITE);
        effect.setTextSize(13f);
        effect.setPadding(dp(ctx, 6), dp(ctx, 4), dp(ctx, 6), dp(ctx, 4));
        row.addView(effect);

        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean selected = row.isSelected();
                row.setSelected(!selected);
                row.setBackgroundColor(selected ? Color.parseColor("#7B2FF7") : Color.parseColor("#9B59F7"));
                if (l != null) l.onEffectToolbarRequested(!selected);
            }
        });
        return row;
    }

    public static View buildEffectToolbar(final Context ctx, final EffectBarListener l) {
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setBackgroundColor(Color.parseColor("#141414"));
        String[] labels = {"Adjust", "Replace", "Duplicate", "Delete", "Layer"};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView b = new TextView(ctx);
            b.setText(labels[i]);
            b.setTextColor(Color.WHITE);
            b.setTextSize(12f);
            b.setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10));
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (l == null) return;
                    if (idx == 0) l.onEffectAdjustRequested();
                    else if (idx == 1) l.onEffectReplaceRequested();
                    else if (idx == 2) l.onEffectDuplicateRequested();
                    else if (idx == 3) l.onEffectDeleteRequested();
                    else l.onEffectLayerRequested();
                }
            });
            bar.addView(b);
        }
        return bar;
    }

    public static View buildAdjustPanel(final Context ctx) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8));
        col.setBackgroundColor(Color.parseColor("#1E1E1E"));

        TextView iLbl = new TextView(ctx);
        iLbl.setText("Intensity");
        iLbl.setTextColor(Color.WHITE);
        col.addView(iLbl);

        SeekBar iBar = new SeekBar(ctx);
        iBar.setMax(100);
        iBar.setProgress((int) ProNleEffectState.intensity);
        iBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                ProNleEffectState.intensity = (float) p;
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {}
        });
        col.addView(iBar);

        TextView sLbl = new TextView(ctx);
        sLbl.setText("Speed");
        sLbl.setTextColor(Color.WHITE);
        col.addView(sLbl);

        SeekBar sBar = new SeekBar(ctx);
        sBar.setMax(275);
        sBar.setProgress((int) ((ProNleEffectState.speed - 0.25f) * 100f));
        sBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                ProNleEffectState.speed = 0.25f + (p / 100f);
            }
            public void onStartTrackingTouch(SeekBar sb) {}
            public void onStopTrackingTouch(SeekBar sb) {}
        });
        col.addView(sBar);
        return col;
    }

    /* ---------- 2. BEATS PANEL ---------- */

    public static View buildBeatsPanel(final Context ctx, final PlayheadProvider pp) {
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(Color.parseColor("#0B0B0B"));

        final WaveformView wave = new WaveformView(ctx, pp);
        col.addView(wave, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 84)));

        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);

        final TextView beatBtn = new TextView(ctx);
        beatBtn.setTextColor(Color.WHITE);
        beatBtn.setTextSize(12f);
        beatBtn.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8));
        row.addView(beatBtn);

        TextView autoBtn = new TextView(ctx);
        autoBtn.setText("Auto-generate");
        autoBtn.setTextColor(Color.parseColor("#00E5FF"));
        autoBtn.setTextSize(12f);
        autoBtn.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8));
        row.addView(autoBtn);

        col.addView(row);

        Runnable refresh = new Runnable() {
            public void run() {
                long ph = pp.getPlayheadMs();
                boolean near = ProNleEffectState.hasBeatNear(ph, 120L);
                beatBtn.setText(near ? "- Delete beat" : "+ Add beat");
            }
        };
        refresh.run();

        beatBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                long ph = pp.getPlayheadMs();
                if (ProNleEffectState.hasBeatNear(ph, 120L)) {
                    ProNleEffectState.removeBeatNear(ph, 120L);
                } else {
                    ProNleEffectState.addBeat(ph);
                }
                wave.invalidate();
                long ph2 = pp.getPlayheadMs();
                beatBtn.setText(ProNleEffectState.hasBeatNear(ph2, 120L) ? "- Delete beat" : "+ Add beat");
            }
        });

        autoBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                new AlertDialog.Builder(ctx)
                        .setTitle("Add beats automatically?")
                        .setPositiveButton("Add beats", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                generateBeats(pp.getDurationMs(), ProNleEffectState.beatStrength);
                                wave.invalidate();
                            }
                        })
                        .setNegativeButton("Not now", null)
                        .show();
            }
        });

        return col;
    }

    private static void generateBeats(long durationMs, float strength) {
        if (durationMs <= 0L) return;
        int count = 8 + (int) (strength / 100f * 24f);
        long step = durationMs / Math.max(1, count);
        for (long t = step; t < durationMs; t += step) {
            ProNleEffectState.addBeat(t);
        }
    }

    private static final class WaveformView extends View {
        private final PlayheadProvider pp;
        private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint needlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint beatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        WaveformView(Context c, PlayheadProvider pp) {
            super(c);
            this.pp = pp;
            wavePaint.setColor(Color.parseColor("#00E5FF"));
            wavePaint.setStrokeWidth(2f);
            wavePaint.setStyle(Paint.Style.STROKE);
            needlePaint.setColor(Color.WHITE);
            needlePaint.setStrokeWidth(3f);
            beatPaint.setColor(Color.parseColor("#00E5FF"));
            beatPaint.setStrokeWidth(2f);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            int mid = h / 2;
            canvas.drawColor(Color.parseColor("#0B0B0B"));

            Path p = new Path();
            for (int x = 0; x < w; x += 4) {
                float amp = (float) (Math.sin(x * 0.05f) * 0.6f + Math.sin(x * 0.13f) * 0.4f);
                float y = mid + amp * (h * 0.35f);
                if (x == 0) p.moveTo(x, y); else p.lineTo(x, y);
            }
            canvas.drawPath(p, wavePaint);

            List beats = ProNleEffectState.snapshotBeats();
            long dur = Math.max(1L, pp.getDurationMs());
            for (int i = 0; i < beats.size(); i++) {
                long t = ((Long) beats.get(i)).longValue();
                float x = (t / (float) dur) * w;
                canvas.drawLine(x, 0, x, h, beatPaint);
            }

            canvas.drawLine(w / 2f, 0, w / 2f, h, needlePaint);
        }
    }
}
