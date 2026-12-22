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
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public final class ProNleAudioDuckingHelper {

    public static final String[] VOICE_FX_PRESETS = {
        "Normal", "Deep Bass", "Chipmunk", "Echo Hall", "Podcast EQ", "Noise Clean"
    };

    public static volatile boolean duckingEnabled = false;
    public static volatile float duckMusicVolume = 0.25f;
    public static volatile String activeVoiceFx = "Normal";

    private ProNleAudioDuckingHelper() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static String buildDuckingFilterSuffix() {
        if (!duckingEnabled) return "";
        float vol = Math.max(0.05f, Math.min(0.8f, duckMusicVolume));
        return String.format(Locale.US, "volume=%.2f", vol);
    }

    public static void openAudioDuckingAndFxSheet(Context ctx, LinearLayout sheet, Runnable onChanged) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(ctx);
        title.setText("Audio Ducking & Voice FX");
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

        LinearLayout duckRow = new LinearLayout(ctx);
        duckRow.setOrientation(LinearLayout.HORIZONTAL);
        duckRow.setGravity(Gravity.CENTER_VERTICAL);
        duckRow.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));

        TextView dLbl = new TextView(ctx);
        dLbl.setText("Auto-Duck BG Music under Voice");
        dLbl.setTextColor(Color.parseColor("#E5E7EB"));
        dLbl.setTextSize(12f);
        dLbl.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        duckRow.addView(dLbl);

        Switch duckSw = new Switch(ctx);
        duckSw.setChecked(duckingEnabled);
        duckSw.setOnCheckedChangeListener((btn, checked) -> {
            duckingEnabled = checked;
            ProNleProjectModel.INSTANCE.audioDucking = checked;
            Toast.makeText(ctx, "Audio Ducking: " + (checked ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
            if (onChanged != null) onChanged.run();
        });
        duckRow.addView(duckSw);
        sheet.addView(duckRow);

        final TextView volLbl = new TextView(ctx);
        volLbl.setText(String.format(Locale.US, "Ducked Music Level: %d%%", Math.round(duckMusicVolume * 100f)));
        volLbl.setTextColor(Color.parseColor("#9CA3AF"));
        volLbl.setTextSize(11f);
        sheet.addView(volLbl);

        SeekBar volBar = new SeekBar(ctx);
        volBar.setMax(80);
        volBar.setProgress(Math.max(5, Math.round(duckMusicVolume * 100f)));
        volBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                duckMusicVolume = Math.max(0.05f, p / 100f);
                volLbl.setText(String.format(Locale.US, "Ducked Music Level: %d%%", Math.round(duckMusicVolume * 100f)));
                if (onChanged != null) onChanged.run();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        sheet.addView(volBar);

        TextView fxTitle = new TextView(ctx);
        fxTitle.setText("Voice FX & EQ Presets");
        fxTitle.setTextColor(Color.parseColor("#D1D5DB"));
        fxTitle.setTextSize(11.5f);
        fxTitle.setPadding(0, dp(ctx, 8), 0, dp(ctx, 6));
        sheet.addView(fxTitle);

        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);

        for (String fx : VOICE_FX_PRESETS) {
            TextView chip = new TextView(ctx);
            chip.setText(fx);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(11.5f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding(dp(ctx, 13), dp(ctx, 8), dp(ctx, 13), dp(ctx, 8));
            GradientDrawable bg = new GradientDrawable();
            boolean isSel = fx.equalsIgnoreCase(activeVoiceFx);
            bg.setColor(Color.parseColor(isSel ? "#1E3A5F" : "#232734"));
            bg.setCornerRadius(dp(ctx, 10));
            bg.setStroke(isSel ? dp(ctx, 2) : 1, Color.parseColor(isSel ? "#38BDF8" : "#374151"));
            chip.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(ctx, 8), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                activeVoiceFx = fx;
                VideoEditorEngine.EditConfig cfg = RealEditorStateBinder.SHARED_VIDEO_CFG;
                if ("Deep Bass".equals(fx)) { cfg.voiceFxMode = 1; cfg.audioEqPreset = 2; }
                else if ("Chipmunk".equals(fx)) { cfg.voiceFxMode = 2; cfg.audioEqPreset = 0; }
                else if ("Echo Hall".equals(fx)) { cfg.voiceFxMode = 3; cfg.audioEqPreset = 0; }
                else if ("Podcast EQ".equals(fx)) { cfg.voiceFxMode = 0; cfg.audioEqPreset = 1; }
                else if ("Noise Clean".equals(fx)) { cfg.voiceFxMode = 0; cfg.audioEqPreset = 3; }
                else { cfg.voiceFxMode = 0; cfg.audioEqPreset = 0; }
                Toast.makeText(ctx, "Voice FX: " + fx, Toast.LENGTH_SHORT).show();
                if (onChanged != null) onChanged.run();
                openAudioDuckingAndFxSheet(ctx, sheet, onChanged);
            });
            row.addView(chip);
        }
        hs.addView(row);
        sheet.addView(hs);
    }
}
