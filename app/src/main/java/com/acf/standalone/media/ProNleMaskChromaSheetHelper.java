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

public final class ProNleMaskChromaSheetHelper {

    public static final String[] MASK_SHAPES = {
        "None", "Circle", "Rectangle", "Split", "Mirror", "Heart", "Star"
    };

    private ProNleMaskChromaSheetHelper() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static void openMaskAndChromaSheet(
            Context ctx,
            LinearLayout sheet,
            ProNleProjectModel.PipTrackItem targetPip,
            Runnable onUpdated
    ) {
        if (targetPip == null) {
            Toast.makeText(ctx, "Pehle ek Overlay (PIP) layer add karo", Toast.LENGTH_SHORT).show();
            return;
        }
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(ctx);
        title.setText("Mask & Chroma Key");
        title.setTextColor(Color.WHITE);
        title.setTextSize(14f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(title);

        TextView invBtn = new TextView(ctx);
        invBtn.setText(targetPip.maskInvert ? "⇄ Inverted" : "⇄ Invert");
        invBtn.setTextColor(Color.parseColor("#38BDF8"));
        invBtn.setTextSize(12f);
        invBtn.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        invBtn.setOnClickListener(v -> {
            targetPip.maskInvert = !targetPip.maskInvert;
            invBtn.setText(targetPip.maskInvert ? "⇄ Inverted" : "⇄ Invert");
            if (onUpdated != null) onUpdated.run();
        });
        hdr.addView(invBtn);

        TextView done = new TextView(ctx);
        done.setText("✓");
        done.setTextColor(Color.WHITE);
        done.setTextSize(17f);
        done.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        done.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(done);
        sheet.addView(hdr);

        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(ctx, 10), 0, dp(ctx, 8));

        for (String shape : MASK_SHAPES) {
            TextView chip = new TextView(ctx);
            chip.setText(shape);
            chip.setTextColor(Color.WHITE);
            chip.setTextSize(11.5f);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setPadding(dp(ctx, 13), dp(ctx, 8), dp(ctx, 13), dp(ctx, 8));
            GradientDrawable bg = new GradientDrawable();
            boolean isSel = shape.equalsIgnoreCase(targetPip.maskShape);
            bg.setColor(Color.parseColor(isSel ? "#1E3A5F" : "#232734"));
            bg.setCornerRadius(dp(ctx, 10));
            bg.setStroke(isSel ? dp(ctx, 2) : 1, Color.parseColor(isSel ? "#38BDF8" : "#374151"));
            chip.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, dp(ctx, 8), 0);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                targetPip.maskShape = shape;
                Toast.makeText(ctx, "Mask: " + shape, Toast.LENGTH_SHORT).show();
                if (onUpdated != null) onUpdated.run();
                openMaskAndChromaSheet(ctx, sheet, targetPip, onUpdated);
            });
            row.addView(chip);
        }
        hs.addView(row);
        sheet.addView(hs);

        TextView chromaLbl = new TextView(ctx);
        chromaLbl.setText("Chroma Key Intensity (Green Screen #00FF00): " + Math.round(targetPip.opacity * 100) + "%");
        chromaLbl.setTextColor(Color.parseColor("#D1D5DB"));
        chromaLbl.setTextSize(11.5f);
        sheet.addView(chromaLbl);

        SeekBar chromaBar = new SeekBar(ctx);
        chromaBar.setMax(100);
        chromaBar.setProgress(Math.round(targetPip.opacity * 100));
        chromaBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (!u) return;
                chromaLbl.setText(String.format(Locale.US, "Chroma Key Intensity (Green Screen #00FF00): %d%%", p));
                targetPip.opacity = Math.max(0.05f, p / 100f);
                if (onUpdated != null) onUpdated.run();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        sheet.addView(chromaBar);
    }
}
