package com.acf.standalone.media;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Environment;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ProNleLutHelper {

    public static final String[] BUILTIN_LOOKS = {
        "None", "Teal & Orange", "Kodak 2383", "Fuji Eterna", "Moody Matte", "B&W Noir"
    };

    public static volatile String activeLookName = "None";

    private ProNleLutHelper() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static List<File> scanLocalCubeLuts() {
        List<File> out = new ArrayList<>();
        File dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        collectCubeFiles(dl, out, 0);
        collectCubeFiles(new File(dl, "luts"), out, 0);
        return out;
    }

    private static void collectCubeFiles(File dir, List<File> out, int depth) {
        if (dir == null || !dir.exists() || depth > 2 || out.size() >= 40) return;
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (out.size() >= 40) break;
            if (f.isFile() && f.getName().toLowerCase(Locale.US).endsWith(".cube")) {
                out.add(f);
            } else if (f.isDirectory()) {
                collectCubeFiles(f, out, depth + 1);
            }
        }
    }

    public static void applyBuiltinLook(String name) {
        activeLookName = name;
        ProNleColorGradingSuite.ACTIVE_GRADE.lutPath = "";
        if ("Teal & Orange".equals(name)) {
            ProNleColorGradingSuite.ACTIVE_GRADE.contrast = 18f;
            ProNleColorGradingSuite.ACTIVE_GRADE.saturation = 22f;
            ProNleColorGradingSuite.ACTIVE_GRADE.temp = 12f;
        } else if ("Kodak 2383".equals(name)) {
            ProNleColorGradingSuite.ACTIVE_GRADE.exposure = 4f;
            ProNleColorGradingSuite.ACTIVE_GRADE.contrast = 15f;
            ProNleColorGradingSuite.ACTIVE_GRADE.saturation = 18f;
            ProNleColorGradingSuite.ACTIVE_GRADE.temp = 16f;
        } else if ("Fuji Eterna".equals(name)) {
            ProNleColorGradingSuite.ACTIVE_GRADE.contrast = -8f;
            ProNleColorGradingSuite.ACTIVE_GRADE.saturation = -12f;
            ProNleColorGradingSuite.ACTIVE_GRADE.temp = -6f;
        } else if ("Moody Matte".equals(name)) {
            ProNleColorGradingSuite.ACTIVE_GRADE.exposure = -10f;
            ProNleColorGradingSuite.ACTIVE_GRADE.contrast = 20f;
            ProNleColorGradingSuite.ACTIVE_GRADE.saturation = -18f;
        } else if ("B&W Noir".equals(name)) {
            ProNleColorGradingSuite.ACTIVE_GRADE.contrast = 35f;
            ProNleColorGradingSuite.ACTIVE_GRADE.saturation = -100f;
        } else {
            ProNleColorGradingSuite.ACTIVE_GRADE.exposure = 0f;
            ProNleColorGradingSuite.ACTIVE_GRADE.contrast = 0f;
            ProNleColorGradingSuite.ACTIVE_GRADE.saturation = 0f;
            ProNleColorGradingSuite.ACTIVE_GRADE.temp = 0f;
        }
        ProNleColorGradingSuite.syncToLiveVisualKit();
    }

    public static void openLutBrowserSheet(Context ctx, LinearLayout sheet, Runnable onChanged) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(ctx);
        title.setText("3D LUTs (.cube) & Film Looks");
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

        TextView bTitle = new TextView(ctx);
        bTitle.setText("Built-in Cinema Looks");
        bTitle.setTextColor(Color.parseColor("#9CA3AF"));
        bTitle.setTextSize(11f);
        bTitle.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));
        sheet.addView(bTitle);

        HorizontalScrollView hs1 = new HorizontalScrollView(ctx);
        hs1.setHorizontalScrollBarEnabled(false);
        LinearLayout row1 = new LinearLayout(ctx);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        for (String look : BUILTIN_LOOKS) {
            boolean sel = look.equalsIgnoreCase(activeLookName) && ProNleColorGradingSuite.ACTIVE_GRADE.lutPath.isEmpty();
            row1.addView(makeChip(ctx, look, sel, () -> {
                applyBuiltinLook(look);
                Toast.makeText(ctx, "Look: " + look, Toast.LENGTH_SHORT).show();
                if (onChanged != null) onChanged.run();
                openLutBrowserSheet(ctx, sheet, onChanged);
            }));
        }
        hs1.addView(row1);
        sheet.addView(hs1);

        List<File> cubes = scanLocalCubeLuts();
        TextView cTitle = new TextView(ctx);
        cTitle.setText("Custom .cube Files in Download (" + cubes.size() + ")");
        cTitle.setTextColor(Color.parseColor("#9CA3AF"));
        cTitle.setTextSize(11f);
        cTitle.setPadding(0, dp(ctx, 10), 0, dp(ctx, 4));
        sheet.addView(cTitle);

        if (cubes.isEmpty()) {
            TextView empty = new TextView(ctx);
            empty.setText("Download folder mein koi .cube LUT file nahi mili.");
            empty.setTextColor(Color.parseColor("#6B7280"));
            empty.setTextSize(11f);
            sheet.addView(empty);
        } else {
            HorizontalScrollView hs2 = new HorizontalScrollView(ctx);
            hs2.setHorizontalScrollBarEnabled(false);
            LinearLayout row2 = new LinearLayout(ctx);
            row2.setOrientation(LinearLayout.HORIZONTAL);
            for (File f : cubes) {
                boolean sel = f.getAbsolutePath().equals(ProNleColorGradingSuite.ACTIVE_GRADE.lutPath);
                row2.addView(makeChip(ctx, f.getName().replace(".cube", ""), sel, () -> {
                    activeLookName = f.getName();
                    ProNleColorGradingSuite.ACTIVE_GRADE.lutPath = f.getAbsolutePath();
                    Toast.makeText(ctx, "3D LUT Loaded: " + f.getName(), Toast.LENGTH_SHORT).show();
                    if (onChanged != null) onChanged.run();
                    openLutBrowserSheet(ctx, sheet, onChanged);
                }));
            }
            hs2.addView(row2);
            sheet.addView(hs2);
        }
    }

    private static TextView makeChip(Context ctx, String text, boolean selected, Runnable onClick) {
        TextView chip = new TextView(ctx);
        chip.setText(text);
        chip.setTextColor(Color.WHITE);
        chip.setTextSize(11.5f);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setPadding(dp(ctx, 13), dp(ctx, 8), dp(ctx, 13), dp(ctx, 8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(selected ? "#1E3A5F" : "#232734"));
        bg.setCornerRadius(dp(ctx, 10));
        bg.setStroke(selected ? dp(ctx, 2) : 1, Color.parseColor(selected ? "#38BDF8" : "#374151"));
        chip.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(ctx, 8), 0);
        chip.setLayoutParams(lp);
        chip.setOnClickListener(v -> onClick.run());
        return chip;
    }
}
