package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

public final class ProNleSnapAndPresetHelper {

    public static volatile boolean snapEnabled = true;
    public static volatile long snapToleranceMs = 180L;

    public static final class ExportPreset {
        public final String label;
        public final String aspectRatio;
        public final int resHeight;
        public final int fps;
        public final int bitrateMbps;

        ExportPreset(String label, String aspectRatio, int resHeight, int fps, int bitrateMbps) {
            this.label = label;
            this.aspectRatio = aspectRatio;
            this.resHeight = resHeight;
            this.fps = fps;
            this.bitrateMbps = bitrateMbps;
        }
    }

    public static final ExportPreset[] PRESETS = {
        new ExportPreset("Reels 9:16", "9:16", 1080, 30, 12),
        new ExportPreset("Shorts 60fps", "9:16", 1080, 60, 16),
        new ExportPreset("YouTube 16:9", "16:9", 1080, 60, 18),
        new ExportPreset("WhatsApp <16MB", "9:16", 720, 30, 4),
        new ExportPreset("Square 1:1", "1:1", 1080, 30, 12),
        new ExportPreset("4K Cinema", "9:16", 2160, 30, 35)
    };

    private ProNleSnapAndPresetHelper() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Snaps playheadMs to nearest beat marker or clip boundary if within tolerance. */
    public static long snapTimeMs(long targetMs, List<Long> beatMarkers, List<VideoTimelineController.TimelineClip> clips) {
        if (!snapEnabled) return targetMs;
        long best = targetMs;
        long bestDelta = snapToleranceMs + 1L;

        if (beatMarkers != null) {
            for (Long b : beatMarkers) {
                if (b == null) continue;
                long d = Math.abs(b - targetMs);
                if (d < bestDelta) {
                    bestDelta = d;
                    best = b;
                }
            }
        }
        if (clips != null) {
            long acc = 0L;
            for (VideoTimelineController.TimelineClip c : clips) {
                long dStart = Math.abs(acc - targetMs);
                if (dStart < bestDelta) {
                    bestDelta = dStart;
                    best = acc;
                }
                acc += Math.max(0L, c.effectiveDurationMs());
                long dEnd = Math.abs(acc - targetMs);
                if (dEnd < bestDelta) {
                    bestDelta = dEnd;
                    best = acc;
                }
            }
        }
        return best;
    }

    public static void applyPreset(ExportPreset p) {
        if (p == null) return;
        ProNleProjectModel.INSTANCE.aspectRatio = p.aspectRatio;
        ProNleProjectModel.ExportSettings es = ProNleProjectModel.INSTANCE.exportSettings;
        es.resolutionHeight = p.resHeight;
        es.fps = p.fps;
        es.bitrateMbps = p.bitrateMbps;
        es.format = "MP4";
        es.codec = "H.264";
    }

    public static void openSnapAndExportPresetSheet(Context ctx, LinearLayout sheet, Runnable onPresetApplied) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(ctx);
        title.setText("Magnetic Snap & Export Presets");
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

        // Snap toggle row
        LinearLayout snapRow = new LinearLayout(ctx);
        snapRow.setOrientation(LinearLayout.HORIZONTAL);
        snapRow.setGravity(Gravity.CENTER_VERTICAL);
        snapRow.setPadding(0, dp(ctx, 8), 0, dp(ctx, 6));

        TextView sLbl = new TextView(ctx);
        sLbl.setText("Magnetic Beat & Clip Snap");
        sLbl.setTextColor(Color.parseColor("#E5E7EB"));
        sLbl.setTextSize(12f);
        sLbl.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        snapRow.addView(sLbl);

        Switch sSw = new Switch(ctx);
        sSw.setChecked(snapEnabled);
        sSw.setOnCheckedChangeListener((b, checked) -> {
            snapEnabled = checked;
            Toast.makeText(ctx, "Magnetic Snap: " + (checked ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
        });
        snapRow.addView(sSw);
        sheet.addView(snapRow);

        // Export preset chips
        TextView pTitle = new TextView(ctx);
        pTitle.setText("1-Tap Export Presets");
        pTitle.setTextColor(Color.parseColor("#9CA3AF"));
        pTitle.setTextSize(11f);
        pTitle.setPadding(0, dp(ctx, 6), 0, dp(ctx, 6));
        sheet.addView(pTitle);

        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);

        ProNleProjectModel.ExportSettings cur = ProNleProjectModel.INSTANCE.exportSettings;
        for (ExportPreset ep : PRESETS) {
            boolean isSel = ep.aspectRatio.equals(ProNleProjectModel.INSTANCE.aspectRatio)
                    && ep.resHeight == cur.resolutionHeight
                    && ep.fps == cur.fps;
            TextView chip = new TextView(ctx);
            chip.setText(ep.label);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(11.5f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding(dp(ctx, 13), dp(ctx, 9), dp(ctx, 13), dp(ctx, 9));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.parseColor(isSel ? "#1E3A5F" : "#232734"));
            bg.setCornerRadius(dp(ctx, 10));
            bg.setStroke(isSel ? dp(ctx, 2) : 1, Color.parseColor(isSel ? "#38BDF8" : "#374151"));
            chip.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(ctx, 8), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                applyPreset(ep);
                Toast.makeText(ctx, "Preset: " + ep.label, Toast.LENGTH_SHORT).show();
                if (onPresetApplied != null) onPresetApplied.run();
                openSnapAndExportPresetSheet(ctx, sheet, onPresetApplied);
            });
            row.addView(chip);
        }
        hs.addView(row);
        sheet.addView(hs);
    }
}
