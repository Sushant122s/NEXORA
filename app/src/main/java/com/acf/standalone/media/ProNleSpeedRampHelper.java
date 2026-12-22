package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public final class ProNleSpeedRampHelper {

    public static final String[] PRESETS = {
        "Normal", "Montage", "Hero", "Bullet", "Jump Cut", "Flash In"
    };

    private ProNleSpeedRampHelper() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    /** Returns instantaneous speed multiplier at normalized clip progress t in [0..1]. */
    public static float evaluateCurveSpeed(String preset, float t) {
        float x = Math.max(0f, Math.min(1f, t));
        if ("Montage".equalsIgnoreCase(preset)) {
            if (x < 0.2f) return 0.6f;
            if (x < 0.45f) return 2.8f;
            if (x < 0.7f) return 0.5f;
            return 1.8f;
        } else if ("Hero".equalsIgnoreCase(preset)) {
            if (x < 0.25f) return 2.2f;
            if (x < 0.65f) return 0.45f;
            return 2.0f;
        } else if ("Bullet".equalsIgnoreCase(preset)) {
            if (x < 0.35f) return 3.2f;
            if (x < 0.75f) return 0.35f;
            return 2.8f;
        } else if ("Jump Cut".equalsIgnoreCase(preset)) {
            return (x > 0.3f && x < 0.6f) ? 3.5f : 0.9f;
        } else if ("Flash In".equalsIgnoreCase(preset)) {
            return x < 0.25f ? 3.5f : 0.85f;
        }
        return 1.0f;
    }

    /** Returns a balanced average speed for constant FFmpeg export fallback. */
    public static float averagePresetSpeed(String preset) {
        float sum = 0f;
        int samples = 20;
        for (int i = 0; i < samples; i++) {
            sum += evaluateCurveSpeed(preset, i / (float) (samples - 1));
        }
        return Math.max(0.25f, Math.min(4.0f, sum / samples));
    }

    public static void openSpeedRampSheet(
            Context ctx,
            LinearLayout sheet,
            ProNleWorkspaceBuilder.StudioDockCallback cb
    ) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(ctx);
        title.setText("Speed Ramp Curves");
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

        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(ctx, 10), 0, dp(ctx, 8));

        for (String pName : PRESETS) {
            TextView chip = new TextView(ctx);
            chip.setText(pName);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(12f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding(dp(ctx, 14), dp(ctx, 9), dp(ctx, 14), dp(ctx, 9));
            GradientDrawable bg = new GradientDrawable();
            boolean isActive = pName.equalsIgnoreCase(ProNleProjectModel.INSTANCE.speedRamp.preset);
            bg.setColor(Color.parseColor(isActive ? "#1E3A5F" : "#232734"));
            bg.setCornerRadius(dp(ctx, 10));
            bg.setStroke(isActive ? dp(ctx, 2) : 1, Color.parseColor(isActive ? "#38BDF8" : "#374151"));
            chip.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(ctx, 8), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                ProNleProjectModel.INSTANCE.speedRamp.preset = pName;
                float avg = averagePresetSpeed(pName);
                ProNleProjectModel.INSTANCE.speedRamp.constantSpeed = avg;
                RealEditorStateBinder.SHARED_VIDEO_CFG.speedFactor = avg;
                if (cb != null) cb.onLiveVideoSpeedChanged(avg);
                Toast.makeText(ctx, "Curve: " + pName + String.format(Locale.US, " (avg %.2fx)", avg), Toast.LENGTH_SHORT).show();
                openSpeedRampSheet(ctx, sheet, cb);
            });
            row.addView(chip);
        }
        hs.addView(row);
        sheet.addView(hs);

        TextView baseLbl = new TextView(ctx);
        float curSpd = (float) RealEditorStateBinder.SHARED_VIDEO_CFG.speedFactor;
        baseLbl.setText(String.format(Locale.US, "Manual Speed: %.2fx", curSpd));
        baseLbl.setTextColor(Color.parseColor("#D1D5DB"));
        baseLbl.setTextSize(11.5f);
        sheet.addView(baseLbl);

        SeekBar sb = new SeekBar(ctx);
        sb.setMax(375); // 0.25x .. 4.00x
        sb.setProgress(Math.max(0, Math.min(375, Math.round((curSpd - 0.25f) * 100f))));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                float spd = 0.25f + (p / 100f);
                ProNleProjectModel.INSTANCE.speedRamp.preset = "Normal";
                ProNleProjectModel.INSTANCE.speedRamp.constantSpeed = spd;
                RealEditorStateBinder.SHARED_VIDEO_CFG.speedFactor = spd;
                baseLbl.setText(String.format(Locale.US, "Manual Speed: %.2fx", spd));
                if (cb != null) cb.onLiveVideoSpeedChanged(spd);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        sheet.addView(sb);
    }
}
