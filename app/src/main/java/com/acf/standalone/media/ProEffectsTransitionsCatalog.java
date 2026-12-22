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

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * ProEffectsTransitionsCatalog
 *
 * Wave 3: 28 Categorized Video Effects + 28 Categorized Transitions
 * with real-time preview math (properly scaled 0..1 intensity) and FFmpeg filter mapping.
 */
public final class ProEffectsTransitionsCatalog {

    public static final Map<String, List<String[]>> EFFECTS_BY_CAT = new LinkedHashMap<>();
    public static final Map<String, List<String[]>> TRANSITIONS_BY_CAT = new LinkedHashMap<>();

    static {
        EFFECTS_BY_CAT.put("Basic", Arrays.asList(
                new String[]{"⊘", "None"},
                new String[]{"🎬", "Cinema Bars"},
                new String[]{"🌗", "Black Fade"},
                new String[]{"🌑", "Vignette Pulse"},
                new String[]{"✨", "Dreamy Glow"}
        ));
        EFFECTS_BY_CAT.put("Party/Shake", Arrays.asList(
                new String[]{"📳", "Camera Shake"},
                new String[]{"↕", "Vertical Shake"},
                new String[]{"💎", "Zoom Pulse"},
                new String[]{"⚡", "Flash/Strobe"},
                new String[]{"💓", "Heartbeat"},
                new String[]{"🌋", "Earthquake"}
        ));
        EFFECTS_BY_CAT.put("Retro/VHS", Arrays.asList(
                new String[]{"📼", "VHS Retro"},
                new String[]{"🎞", "Film Burn"},
                new String[]{"📽", "Retro Flicker"},
                new String[]{"🌅", "Sepia Warm"},
                new String[]{"📺", "Scanlines"}
        ));
        EFFECTS_BY_CAT.put("Glitch", Arrays.asList(
                new String[]{"🌈", "RGB Split"},
                new String[]{"🔮", "Chromatic Aberration"},
                new String[]{"⚡", "Glitch Scan"},
                new String[]{"🔲", "Pixelate"},
                new String[]{"🟢", "Neon Edge"}
        ));
        EFFECTS_BY_CAT.put("Blur/Focus", Arrays.asList(
                new String[]{"🌀", "Radial Blur"},
                new String[]{"💨", "Motion Blur"},
                new String[]{"🌫", "Soft Focus"},
                new String[]{"🎯", "Rack Focus"}
        ));
        EFFECTS_BY_CAT.put("Light/Lens", Arrays.asList(
                new String[]{"☀", "Light Leak"},
                new String[]{"🌟", "Lens Flare"},
                new String[]{"💫", "Prism Sparkle"},
                new String[]{"🌊", "Ripple"}
        ));

        TRANSITIONS_BY_CAT.put("Basic", Arrays.asList(
                new String[]{"None", "NONE"},
                new String[]{"Dissolve", "DISSOLVE"},
                new String[]{"Black Fade", "FADE"},
                new String[]{"White Flash", "FADE"},
                new String[]{"Blur Crossfade", "DISSOLVE"}
        ));
        TRANSITIONS_BY_CAT.put("Whip/Slide", Arrays.asList(
                new String[]{"Whip Pan Left", "SLIDE"},
                new String[]{"Whip Pan Right", "SLIDE"},
                new String[]{"Whip Pan Up", "WIPE"},
                new String[]{"Whip Pan Down", "WIPE"},
                new String[]{"Light Wipe", "WIPE"}
        ));
        TRANSITIONS_BY_CAT.put("Camera", Arrays.asList(
                new String[]{"Spin CW", "ZOOM"},
                new String[]{"Spin CCW", "ZOOM"},
                new String[]{"Cube Rotate", "SLIDE"},
                new String[]{"Page Curl", "WIPE"},
                new String[]{"Camera Shake", "SLIDE"}
        ));
        TRANSITIONS_BY_CAT.put("Zoom", Arrays.asList(
                new String[]{"Zoom In", "ZOOM"},
                new String[]{"Zoom Out", "ZOOM"},
                new String[]{"Pull In", "ZOOM"},
                new String[]{"Crash Zoom", "ZOOM"},
                new String[]{"Hyper Zoom", "ZOOM"}
        ));
        TRANSITIONS_BY_CAT.put("Glitch", Arrays.asList(
                new String[]{"Glitch Cut", "SLIDE"},
                new String[]{"RGB Flash", "FADE"},
                new String[]{"Digital Tear", "WIPE"},
                new String[]{"Static Cut", "DISSOLVE"}
        ));
        TRANSITIONS_BY_CAT.put("Light", Arrays.asList(
                new String[]{"Radial Wipe", "WIPE"},
                new String[]{"Heart Wipe", "WIPE"},
                new String[]{"Lens Burn", "FADE"},
                new String[]{"Golden Leak", "DISSOLVE"}
        ));
    }

    public static volatile String activeTransitionLabel = "Dissolve";
    public static volatile float activeTransitionDurationSec = 0.6f;

    private ProEffectsTransitionsCatalog() {}

    /**
     * Applies real-time preview transform for any of the 28+ effects.
     * @param tr5 [zoom, tx, ty, rotDeg, alpha]
     */
    public static void applyLiveEffectTransform(String fx, long globalPosMs, float intensity01, float speed, float[] tr5) {
        if (fx == null || "None".equalsIgnoreCase(fx)) return;
        float i = Math.max(0.05f, Math.min(1.5f, intensity01));
        float s = Math.max(0.2f, Math.min(4.0f, speed));
        double t = globalPosMs * 0.001 * s;

        switch (fx) {
            case "Shake":
            case "Camera Shake":
            case "Wobbly Flash":
                tr5[1] += (20f * i) * (float) Math.sin(t * 42.0);
                tr5[2] += (15f * i) * (float) Math.cos(t * 36.0);
                tr5[3] += (3.8f * i) * (float) Math.sin(t * 48.0);
                break;
            case "Vertical Shake":
                tr5[2] += (26f * i) * (float) Math.sin(t * 38.0);
                break;
            case "Earthquake":
                tr5[1] += (32f * i) * (float) Math.sin(t * 62.0);
                tr5[2] += (24f * i) * (float) Math.cos(t * 54.0);
                tr5[3] += (5.5f * i) * (float) Math.sin(t * 58.0);
                break;
            case "Zoom Pulse":
            case "Diamond Zoom":
                tr5[0] *= (1f + 0.14f * i * (float) Math.abs(Math.sin(t * 6.0)));
                break;
            case "Heartbeat":
                float beat = (float) Math.pow(Math.max(0.0, Math.sin(t * 5.0)), 4.0);
                tr5[0] *= (1f + 0.18f * i * beat);
                break;
            case "Flash/Strobe":
            case "Black Flash 2":
            case "Retro Flicker":
                if ((Math.round(globalPosMs * s) / 140L) % 2 == 0) {
                    tr5[4] *= Math.max(0.15f, 1f - 0.72f * i);
                }
                break;
            case "Ripple":
            case "Dreamy Glow":
            case "Light Leak":
            case "Lens Flare":
            case "Prism Sparkle":
                tr5[0] *= (1f + 0.05f * i + 0.04f * i * (float) Math.sin(t * 8.0));
                tr5[4] *= (0.85f + 0.15f * (float) Math.cos(t * 5.0));
                break;
            case "RGB Split":
            case "Chromatic Aberration":
            case "Glitch Scan":
                if (((long) (t * 10)) % 4 == 0) {
                    tr5[1] += (14f * i) * (float) Math.sin(t * 95.0);
                }
                break;
            case "Radial Blur":
            case "Motion Blur":
            case "Soft Focus":
            case "Rack Focus":
                tr5[0] *= (1f + 0.06f * i);
                break;
            case "Black Fade":
            case "Vignette Pulse":
            case "Film Burn":
                tr5[4] *= Math.max(0.25f, 1f - 0.45f * i * (float) Math.abs(Math.sin(t * 3.0)));
                break;
            default:
                tr5[0] *= (1f + 0.04f * i);
                break;
        }
    }

    /**
     * Applies real-time transition preview near clip end.
     */
    public static void applyLiveTransitionTransform(VideoTimelineController.TransitionType tt, String label, float tp01, float[] tr5) {
        if (tt == null || tt == VideoTimelineController.TransitionType.NONE) return;
        float tp = Math.max(0f, Math.min(1f, tp01));
        String l = label != null ? label : "";
        if (l.contains("Spin CW")) {
            tr5[3] += tp * 180f;
            tr5[0] *= (1f - tp * 0.45f);
            tr5[4] *= (1f - tp * 0.6f);
        } else if (l.contains("Spin CCW")) {
            tr5[3] -= tp * 180f;
            tr5[0] *= (1f - tp * 0.45f);
            tr5[4] *= (1f - tp * 0.6f);
        } else if (l.contains("Whip Pan Right")) {
            tr5[1] += tp * 260f;
        } else if (l.contains("Whip Pan Up")) {
            tr5[2] -= tp * 220f;
        } else if (l.contains("Whip Pan Down")) {
            tr5[2] += tp * 220f;
        } else if (tt == VideoTimelineController.TransitionType.FADE || tt == VideoTimelineController.TransitionType.DISSOLVE) {
            tr5[4] *= Math.max(0.12f, 1f - tp * 0.88f);
        } else if (tt == VideoTimelineController.TransitionType.ZOOM) {
            tr5[0] *= (1f + tp * 0.42f);
            tr5[4] *= Math.max(0.3f, 1f - tp * 0.5f);
        } else if (tt == VideoTimelineController.TransitionType.SLIDE) {
            tr5[1] -= tp * 220f;
        } else if (tt == VideoTimelineController.TransitionType.WIPE) {
            tr5[2] -= tp * 160f;
            tr5[4] *= Math.max(0.25f, 1f - tp * 0.65f);
        }
    }

    public static String toFfmpegFilter(String fx, float intensity01) {
        if (fx == null || "None".equalsIgnoreCase(fx)) return "";
        float i = Math.max(0.1f, Math.min(1.0f, intensity01));
        if ("VHS Retro".equals(fx) || "Sepia Warm".equals(fx)) {
            return "colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131";
        }
        if ("Neon Edge".equals(fx)) return "edgedetect=low=0.1:high=0.4";
        if ("Pixelate".equals(fx)) return "scale=iw/8:ih/8,scale=iw*8:ih*8:flags=neighbor";
        if ("Cinema Bars".equals(fx)) return "drawbox=x=0:y=0:w=iw:h=ih*0.1:color=black:t=fill,drawbox=x=0:y=ih*0.9:w=iw:h=ih*0.1:color=black:t=fill";
        if ("Radial Blur".equals(fx) || "Motion Blur".equals(fx) || "Soft Focus".equals(fx)) {
            return String.format(Locale.US, "boxblur=%.1f:1", 2f + i * 6f);
        }
        if ("RGB Split".equals(fx) || "Chromatic Aberration".equals(fx)) {
            return "rgbashift=rh=-6:bh=6";
        }
        return String.format(Locale.US, "vignette=angle=%.2f", 0.25f + i * 0.5f);
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static void openExpandedTransitionSheet(Context ctx, LinearLayout sheet, int clipIdx, ProNleWorkspaceBuilder.StudioDockCallback cb) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView applyAllBtn = new TextView(ctx);
        applyAllBtn.setText("⧉ Apply to all");
        applyAllBtn.setTextColor(Color.parseColor("#38BDF8"));
        applyAllBtn.setTextSize(12f);
        applyAllBtn.setTypeface(Typeface.DEFAULT_BOLD);
        applyAllBtn.setPadding(dp(ctx, 4), dp(ctx, 2), dp(ctx, 8), dp(ctx, 2));
        applyAllBtn.setOnClickListener(v -> {
            if (cb != null) cb.onApplyTransitionToAll(ProNleWorkspaceBuilder.ACTIVE_LAST_TRANSITION);
            sheet.setVisibility(View.GONE);
        });
        hdr.addView(applyAllBtn);

        TextView tv = new TextView(ctx);
        tv.setText("Transitions (28) • Clip #" + (clipIdx + 1));
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        hdr.addView(tv);

        TextView done = new TextView(ctx);
        done.setText("✓");
        done.setTextColor(Color.WHITE);
        done.setTextSize(17f);
        done.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2));
        done.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(done);
        sheet.addView(hdr);

        final String[] activeCat = {"Basic"};
        HorizontalScrollView catHs = new HorizontalScrollView(ctx);
        catHs.setHorizontalScrollBarEnabled(false);
        final LinearLayout catRow = new LinearLayout(ctx);
        catRow.setOrientation(LinearLayout.HORIZONTAL);
        catRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 4));

        HorizontalScrollView itemHs = new HorizontalScrollView(ctx);
        itemHs.setHorizontalScrollBarEnabled(false);
        final LinearLayout itemRow = new LinearLayout(ctx);
        itemRow.setOrientation(LinearLayout.HORIZONTAL);
        itemRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 6));

        final Runnable[] renderItems = new Runnable[1];
        renderItems[0] = () -> {
            itemRow.removeAllViews();
            List<String[]> list = TRANSITIONS_BY_CAT.get(activeCat[0]);
            if (list == null) return;
            for (String[] tr : list) {
                boolean sel = tr[0].equals(activeTransitionLabel);
                itemRow.addView(makePill(ctx, tr[0], sel, () -> {
                    activeTransitionLabel = tr[0];
                    ProNleWorkspaceBuilder.ACTIVE_LAST_TRANSITION = tr[1];
                    ProNleEffectState.transitionId = tr[0];
                    if (cb != null) cb.onApplyTransition(tr[1]);
                    renderItems[0].run();
                }));
            }
        };

        for (String cat : TRANSITIONS_BY_CAT.keySet()) {
            catRow.addView(makePill(ctx, cat, cat.equals(activeCat[0]), () -> {
                activeCat[0] = cat;
                renderItems[0].run();
            }));
        }
        catHs.addView(catRow);
        sheet.addView(catHs);
        renderItems[0].run();
        itemHs.addView(itemRow);
        sheet.addView(itemHs);

        LinearLayout durRow = new LinearLayout(ctx);
        durRow.setOrientation(LinearLayout.HORIZONTAL);
        durRow.setGravity(Gravity.CENTER_VERTICAL);
        final TextView durLbl = new TextView(ctx);
        durLbl.setText(String.format(Locale.US, "Duration: %.1fs", activeTransitionDurationSec));
        durLbl.setTextColor(Color.parseColor("#D1D5DB"));
        durLbl.setTextSize(11f);
        durRow.addView(durLbl);

        SeekBar durSb = new SeekBar(ctx);
        durSb.setMax(23);
        durSb.setProgress(Math.round((activeTransitionDurationSec - 0.2f) * 10f));
        durSb.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        durSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                activeTransitionDurationSec = 0.2f + (p / 10f);
                durLbl.setText(String.format(Locale.US, "Duration: %.1fs", activeTransitionDurationSec));
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        durRow.addView(durSb);
        sheet.addView(durRow);
    }

    private static View makePill(Context ctx, String label, boolean selected, Runnable onClick) {
        TextView b = new TextView(ctx);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(11f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#1E222D"));
        bg.setCornerRadius(dp(ctx, 12));
        bg.setStroke(selected ? dp(ctx, 2) : 1, Color.parseColor(selected ? "#38BDF8" : "#374151"));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(ctx, 6), 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> onClick.run());
        return b;
    }
}
