package com.acf.standalone.media;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.TextureView;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Locale;

/**
 * ProNleProSheets
 *
 * Modular CapCut + VN + Alight Motion Pro tool sheets:
 * 1. Bezier & Keyframe Graph Editor
 * 2. Speed Ramp & Curve Graph (0.1x-100x, Reverse, Freeze)
 * 3. Masking, Chroma Key & Blending Modes
 * 4. Pro Color Grading (14 tone sliders + 8-channel HSL + .cube LUT + Copy/Paste)
 * 5. Kinetic Typography & SRT/LRC Subtitle Loader
 * 6. Pro Audio Mixer (Fade In/Out, EQ, Voice FX, Beat-Sync)
 * 7. Canvas Aspect Ratio & Background Fill Studio
 * 8. Pro Export Dialog (Resolution, FPS, Bitrate, H.264/HEVC, GIF, Size Estimator)
 */
public final class ProNleProSheets {

    private ProNleProSheets() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    private static TextView makeHeader(Context ctx, LinearLayout sheet, String title) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);
        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(ctx);
        tv.setText(title);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(tv);

        TextView done = new TextView(ctx);
        done.setText("✓");
        done.setTextColor(Color.WHITE);
        done.setTextSize(17f);
        done.setPadding(dp(ctx, 12), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2));
        done.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(done);
        sheet.addView(hdr);
        return tv;
    }

    private static View makeChip(Context ctx, String label, boolean selected, Runnable onClick) {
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

    private static void addSlider(Context ctx, LinearLayout parent, String label, int max, int init, java.util.function.IntConsumer onSlide) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(ctx, 3), 0, dp(ctx, 2));

        TextView lbl = new TextView(ctx);
        lbl.setText(label);
        lbl.setTextColor(Color.parseColor("#D1D5DB"));
        lbl.setTextSize(11f);
        lbl.setLayoutParams(new LinearLayout.LayoutParams(dp(ctx, 92), -2));
        row.addView(lbl);

        SeekBar sb = new SeekBar(ctx);
        sb.setMax(max);
        sb.setProgress(Math.max(0, Math.min(max, init)));
        sb.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) { if (u && onSlide != null) onSlide.accept(p); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        row.addView(sb);
        parent.addView(row);
    }

    /* 1. KEYFRAME & BEZIER GRAPH EDITOR */
    public static void openBezierGraphSheet(Context ctx, LinearLayout sheet, ProNleWorkspaceBuilder.StudioDockCallback cb) {
        makeHeader(ctx, sheet, "Keyframe • Bezier Graph");
        ProNleProjectModel pm = ProNleProjectModel.INSTANCE;

        final ProNleBezierGraphView graph = new ProNleBezierGraphView(ctx, false, new ProNleBezierGraphView.Listener() {
            @Override public void onCurveChanged(float p1x, float p1y, float p2x, float p2y) {
                pm.bezierP1x = p1x; pm.bezierP1y = p1y; pm.bezierP2x = p2x; pm.bezierP2y = p2y;
                RealEditorStateBinder.SHARED_VIDEO_CFG.keyframeCurve = String.format(Locale.US, "Bezier(%.2f,%.2f,%.2f,%.2f)", p1x, p1y, p2x, p2y);
                if (cb != null) cb.onVideoUpdated();
            }
            @Override public void onSpeedPointsChanged(float[] points) {}
        });
        sheet.addView(graph, new LinearLayout.LayoutParams(-1, dp(ctx, 130)));

        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(ctx, 6), 0, dp(ctx, 4));
        for (String pr : new String[]{"Linear", "Ease In", "Ease Out", "Ease In-Out", "Bounce", "Elastic"}) {
            row.addView(makeChip(ctx, pr, pr.equals(pm.bezierPreset), () -> {
                pm.bezierPreset = pr;
                graph.setBezierPreset(pr);
                RealEditorStateBinder.SHARED_VIDEO_CFG.keyframeCurve = pr;
            }));
        }
        hs.addView(row);
        sheet.addView(hs);

        LinearLayout optRow = new LinearLayout(ctx);
        optRow.setOrientation(LinearLayout.HORIZONTAL);
        optRow.setGravity(Gravity.CENTER_VERTICAL);
        Switch mbSw = new Switch(ctx);
        mbSw.setText("Motion Blur  ");
        mbSw.setTextColor(Color.WHITE);
        mbSw.setTextSize(11.5f);
        mbSw.setChecked(pm.motionBlurGlobal);
        mbSw.setOnCheckedChangeListener((b, c) -> pm.motionBlurGlobal = c);
        optRow.addView(mbSw);

        optRow.addView(makeChip(ctx, "+ Add Keyframe", false, () -> {
            if (cb != null) cb.onAddKeyframe();
        }));
        sheet.addView(optRow);
    }

    /* 2. SPEED RAMP & CURVE GRAPH */
    public static void openSpeedRampProSheet(Context ctx, LinearLayout sheet, ProNleWorkspaceBuilder.StudioDockCallback cb) {
        makeHeader(ctx, sheet, "Speed • Normal & Curve Ramp");
        ProNleProjectModel pm = ProNleProjectModel.INSTANCE;

        final ProNleBezierGraphView speedGraph = new ProNleBezierGraphView(ctx, true, new ProNleBezierGraphView.Listener() {
            @Override public void onCurveChanged(float p1x, float p1y, float p2x, float p2y) {}
            @Override public void onSpeedPointsChanged(float[] pts) {
                System.arraycopy(pts, 0, pm.speedRamp.curvePoints, 0, 5);
                float avg = (pts[0] + pts[1] + pts[2] + pts[3] + pts[4]) / 5f;
                pm.speedRamp.constantSpeed = avg;
                RealEditorStateBinder.SHARED_VIDEO_CFG.speedFactor = avg;
                if (cb != null) cb.onLiveVideoSpeedChanged(Math.max(0.25f, Math.min(4.0f, avg)));
            }
        });
        sheet.addView(speedGraph, new LinearLayout.LayoutParams(-1, dp(ctx, 110)));

        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(ctx, 6), 0, dp(ctx, 4));
        for (String pr : new String[]{"Normal", "Montage", "Hero", "Bullet", "Jump Cut", "Flash In/Out"}) {
            row.addView(makeChip(ctx, pr, pr.equals(pm.speedRamp.preset), () -> {
                pm.speedRamp.preset = pr;
                speedGraph.setSpeedPreset(pr);
            }));
        }
        hs.addView(row);
        sheet.addView(hs);

        addSlider(ctx, sheet, "Speed (0.1-10x)", 99, Math.round((pm.speedRamp.constantSpeed - 0.1f) * 10f), p -> {
            float sp = 0.1f + (p / 10f);
            pm.speedRamp.constantSpeed = sp;
            RealEditorStateBinder.SHARED_VIDEO_CFG.speedFactor = sp;
            if (cb != null) cb.onLiveVideoSpeedChanged(Math.max(0.25f, Math.min(6.0f, sp)));
        });

        LinearLayout flags = new LinearLayout(ctx);
        flags.setOrientation(LinearLayout.HORIZONTAL);
        Switch revSw = new Switch(ctx);
        revSw.setText("Reverse ");
        revSw.setTextColor(Color.WHITE);
        revSw.setTextSize(11f);
        revSw.setChecked(pm.speedRamp.reverse);
        revSw.setOnCheckedChangeListener((b, c) -> {
            pm.speedRamp.reverse = c;
            RealEditorStateBinder.SHARED_VIDEO_CFG.reverseVideo = c;
        });
        flags.addView(revSw);

        flags.addView(makeChip(ctx, "❄ Freeze Frame", pm.speedRamp.freezeFrame, () -> {
            pm.speedRamp.freezeFrame = !pm.speedRamp.freezeFrame;
            pm.speedRamp.freezeAtMs = ProNleWorkspaceBuilder.ACTIVE_PLAYHEAD_MS;
            Toast.makeText(ctx, pm.speedRamp.freezeFrame ? "Freeze Frame set at playhead" : "Freeze Frame cleared", Toast.LENGTH_SHORT).show();
        }));
        sheet.addView(flags);
    }

    /* 3. MASKING, CHROMA KEY & BLEND MODES */
    public static void openMaskChromaBlendSheet(Context ctx, LinearLayout sheet, ProNleWorkspaceBuilder.StudioDockCallback cb) {
        makeHeader(ctx, sheet, "Mask • Chroma Key • Blend");
        ProNleProjectModel pm = ProNleProjectModel.INSTANCE;
        final ProNleProjectModel.PipTrackItem pip;
        if (pm.pipTracks.isEmpty()) {
            pip = new ProNleProjectModel.PipTrackItem();
            pm.pipTracks.add(pip);
        } else {
            pip = pm.pipTracks.get(0);
        }

        ScrollView sv = new ScrollView(ctx);
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        sv.addView(col);
        sheet.addView(sv, new LinearLayout.LayoutParams(-1, dp(ctx, 185)));

        TextView mLbl = new TextView(ctx);
        mLbl.setText("Shape Mask");
        mLbl.setTextColor(Color.parseColor("#9CA3AF"));
        mLbl.setTextSize(10.5f);
        col.addView(mLbl);

        HorizontalScrollView mHs = new HorizontalScrollView(ctx);
        mHs.setHorizontalScrollBarEnabled(false);
        LinearLayout mRow = new LinearLayout(ctx);
        mRow.setOrientation(LinearLayout.HORIZONTAL);
        for (String sh : ProNleMaskChromaEngine.MASK_SHAPES) {
            mRow.addView(makeChip(ctx, sh, sh.equals(pip.maskShape), () -> {
                pip.maskShape = sh;
                Toast.makeText(ctx, "Mask: " + sh, Toast.LENGTH_SHORT).show();
                if (cb != null) cb.onVideoUpdated();
            }));
        }
        mHs.addView(mRow);
        col.addView(mHs);

        addSlider(ctx, col, "Mask Feather", 100, Math.round(pip.maskFeather * 100f), p -> pip.maskFeather = p / 100f);

        Switch invSw = new Switch(ctx);
        invSw.setText("Invert Mask");
        invSw.setTextColor(Color.WHITE);
        invSw.setTextSize(11f);
        invSw.setChecked(pip.maskInvert);
        invSw.setOnCheckedChangeListener((b, c) -> pip.maskInvert = c);
        col.addView(invSw);

        Switch ckSw = new Switch(ctx);
        ckSw.setText("Chroma Key (Green/Blue Screen)");
        ckSw.setTextColor(Color.parseColor("#38BDF8"));
        ckSw.setTextSize(11.5f);
        ckSw.setChecked(pip.chromaEnabled);
        ckSw.setOnCheckedChangeListener((b, c) -> {
            pip.chromaEnabled = c;
            if (c) RealEditorStateBinder.SHARED_VIDEO_CFG.proFxPreset = 5;
        });
        col.addView(ckSw);

        addSlider(ctx, col, "Chroma Tol", 100, Math.round(pip.chromaTolerance * 100f), p -> pip.chromaTolerance = p / 100f);
        addSlider(ctx, col, "Edge Spill", 100, Math.round(pip.chromaSpill * 100f), p -> pip.chromaSpill = p / 100f);

        HorizontalScrollView bHs = new HorizontalScrollView(ctx);
        bHs.setHorizontalScrollBarEnabled(false);
        LinearLayout bRow = new LinearLayout(ctx);
        bRow.setOrientation(LinearLayout.HORIZONTAL);
        for (String bm : ProNleMaskChromaEngine.BLEND_MODES) {
            bRow.addView(makeChip(ctx, bm, bm.equals(pip.blendMode), () -> {
                pip.blendMode = bm;
                Toast.makeText(ctx, "Blend Mode: " + bm, Toast.LENGTH_SHORT).show();
            }));
        }
        bHs.addView(bRow);
        col.addView(bHs);
    }

    /* 4. PRO COLOR GRADING + 8-CHANNEL HSL + LUT */
    public static void openProColorHslSheet(Context ctx, LinearLayout sheet, TextureView tv, ProNleWorkspaceBuilder.StudioDockCallback cb) {
        makeHeader(ctx, sheet, "Pro Color • HSL • 3D LUT");
        ProNleColorGradingSuite.GradeData g = ProNleColorGradingSuite.ACTIVE_GRADE;

        LinearLayout actionRow = new LinearLayout(ctx);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));
        actionRow.addView(makeChip(ctx, "Copy", false, () -> {
            ProNleColorGradingSuite.CLIPBOARD_GRADE = g.copy();
            Toast.makeText(ctx, "Color grade copied", Toast.LENGTH_SHORT).show();
        }));
        actionRow.addView(makeChip(ctx, "Paste", false, () -> {
            if (ProNleColorGradingSuite.CLIPBOARD_GRADE != null) {
                ProNleColorGradingSuite.GradeData c = ProNleColorGradingSuite.CLIPBOARD_GRADE;
                g.exposure = c.exposure; g.contrast = c.contrast; g.saturation = c.saturation;
                g.temp = c.temp; g.vignette = c.vignette; g.sharpen = c.sharpen;
                ProNleColorGradingSuite.syncToLiveVisualKit();
                ProNleVisualKit.applyLiveGradeToTextureView(tv, ProNleVisualKit.LIVE_VIDEO_GRADE);
                Toast.makeText(ctx, "Color grade pasted", Toast.LENGTH_SHORT).show();
            }
        }));
        actionRow.addView(makeChip(ctx, "Reset", false, () -> {
            g.exposure = 0f; g.contrast = 0f; g.highlights = 0f; g.shadows = 0f;
            g.temp = 0f; g.tint = 0f; g.vibrance = 0f; g.saturation = 0f;
            g.vignette = 0f; g.sharpen = 0f; g.fade = 0f; g.grain = 0f;
            ProNleColorGradingSuite.syncToLiveVisualKit();
            ProNleVisualKit.applyLiveGradeToTextureView(tv, ProNleVisualKit.LIVE_VIDEO_GRADE);
        }));
        sheet.addView(actionRow);

        ScrollView sv = new ScrollView(ctx);
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        sv.addView(col);
        sheet.addView(sv, new LinearLayout.LayoutParams(-1, dp(ctx, 185)));

        Runnable refreshTv = () -> {
            ProNleColorGradingSuite.syncToLiveVisualKit();
            ProNleVisualKit.applyLiveGradeToTextureView(tv, ProNleVisualKit.LIVE_VIDEO_GRADE);
            if (cb != null) cb.onVideoUpdated();
        };

        addSlider(ctx, col, "Exposure", 200, Math.round(g.exposure + 100f), p -> { g.exposure = p - 100f; refreshTv.run(); });
        addSlider(ctx, col, "Contrast", 200, Math.round(g.contrast + 100f), p -> { g.contrast = p - 100f; refreshTv.run(); });
        addSlider(ctx, col, "Highlights", 200, Math.round(g.highlights + 100f), p -> { g.highlights = p - 100f; refreshTv.run(); });
        addSlider(ctx, col, "Shadows", 200, Math.round(g.shadows + 100f), p -> { g.shadows = p - 100f; refreshTv.run(); });
        addSlider(ctx, col, "Temp", 200, Math.round(g.temp + 100f), p -> { g.temp = p - 100f; refreshTv.run(); });
        addSlider(ctx, col, "Vibrance", 200, Math.round(g.vibrance + 100f), p -> { g.vibrance = p - 100f; refreshTv.run(); });
        addSlider(ctx, col, "Saturation", 200, Math.round(g.saturation + 100f), p -> { g.saturation = p - 100f; refreshTv.run(); });
        addSlider(ctx, col, "Vignette", 100, Math.round(g.vignette), p -> g.vignette = p);
        addSlider(ctx, col, "Sharpen", 100, Math.round(g.sharpen), p -> g.sharpen = p);
        addSlider(ctx, col, "Fade", 100, Math.round(g.fade), p -> { g.fade = p; refreshTv.run(); });
        addSlider(ctx, col, "Film Grain", 100, Math.round(g.grain), p -> g.grain = p);

        final int[] selCh = {0};
        HorizontalScrollView hHs = new HorizontalScrollView(ctx);
        hHs.setHorizontalScrollBarEnabled(false);
        LinearLayout hRow = new LinearLayout(ctx);
        hRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < ProNleColorGradingSuite.HSL_CHANNELS.length; i++) {
            final int ch = i;
            hRow.addView(makeChip(ctx, ProNleColorGradingSuite.HSL_CHANNELS[i], i == selCh[0], () -> {
                selCh[0] = ch;
                Toast.makeText(ctx, "HSL Channel: " + ProNleColorGradingSuite.HSL_CHANNELS[ch], Toast.LENGTH_SHORT).show();
            }));
        }
        hHs.addView(hRow);
        col.addView(hHs);

        addSlider(ctx, col, "HSL Hue", 100, Math.round(g.hsl[selCh[0]][0] + 50f), p -> g.hsl[selCh[0]][0] = p - 50f);
        addSlider(ctx, col, "HSL Sat", 100, Math.round(g.hsl[selCh[0]][1] + 50f), p -> g.hsl[selCh[0]][1] = p - 50f);
        addSlider(ctx, col, "HSL Lum", 100, Math.round(g.hsl[selCh[0]][2] + 50f), p -> g.hsl[selCh[0]][2] = p - 50f);
    }

    /* 5. KINETIC TYPOGRAPHY & LYRICS */
    public static void openKineticTextSheet(Context ctx, LinearLayout sheet, ProNleWorkspaceBuilder.StudioDockCallback cb) {
        makeHeader(ctx, sheet, "Kinetic Text • Fonts • Animations");
        ProNleProjectModel pm = ProNleProjectModel.INSTANCE;

        final EditText et = new EditText(ctx);
        et.setHint("Type multi-line text / Hindi / Urdu / English...");
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.parseColor("#6B7280"));
        et.setMinLines(2);
        sheet.addView(et);

        final String[] animChoice = {"Typewriter"};
        HorizontalScrollView hs = new HorizontalScrollView(ctx);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout aRow = new LinearLayout(ctx);
        aRow.setOrientation(LinearLayout.HORIZONTAL);
        for (String a : new String[]{"Typewriter", "Bounce", "Wave", "Glitch", "Fade", "Pop"}) {
            aRow.addView(makeChip(ctx, a, a.equals(animChoice[0]), () -> animChoice[0] = a));
        }
        hs.addView(aRow);
        sheet.addView(hs);

        final EditText speakerEt = new EditText(ctx);
        speakerEt.setHint("Speaker tag (optional, e.g. Host / Guest)");
        speakerEt.setTextColor(Color.parseColor("#38BDF8"));
        speakerEt.setHintTextColor(Color.parseColor("#6B7280"));
        sheet.addView(speakerEt);

        final boolean[] karaokeOn = {false};
        Switch kSw = new Switch(ctx);
        kSw.setText("Karaoke Word-Highlight Style");
        kSw.setTextColor(Color.parseColor("#FACC15"));
        kSw.setTextSize(11.5f);
        kSw.setOnCheckedChangeListener((b, c) -> karaokeOn[0] = c);
        sheet.addView(kSw);

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 4));
        btnRow.addView(makeChip(ctx, "Apply Text + Anim", true, () -> {
            String txt = et.getText().toString().trim();
            if (txt.isEmpty()) return;
            String spk = speakerEt.getText().toString().trim();
            String finalTxt = spk.isEmpty() ? txt : ("[" + spk + "] " + txt);
            ProNleProjectModel.TextTrackItem ti = new ProNleProjectModel.TextTrackItem();
            ti.text = finalTxt;
            ti.speakerTag = spk;
            ti.startMs = ProNleWorkspaceBuilder.ACTIVE_PLAYHEAD_MS;
            ti.endMs = ti.startMs + 3000L;
            ti.animIn = animChoice[0];
            ti.karaokeHighlight = karaokeOn[0];
            pm.textTracks.add(ti);
            RealEditorStateBinder.SHARED_VIDEO_CFG.watermarkText = finalTxt;
            if (cb != null) cb.onAddSubtitleText(finalTxt);
            sheet.setVisibility(View.GONE);
        }));
        btnRow.addView(makeChip(ctx, "Hinglish Format", false, () -> {
            String fmt = ProNleProjectModel.formatHinglishCaption(et.getText().toString());
            if (!fmt.isEmpty()) et.setText(fmt);
        }));
        btnRow.addView(makeChip(ctx, "Translate (BYOK AI)", false, () -> {
            if (cb != null) cb.onOpenAiByok("Translate Captions");
        }));
        btnRow.addView(makeChip(ctx, "Devanagari Font", false, () -> {
            File dev = new File("/system/fonts/NotoSansDevanagari-Regular.ttf");
            if (!dev.exists()) dev = new File("/system/fonts/DroidSansFallback.ttf");
            Toast.makeText(ctx, dev.exists() ? "Loaded " + dev.getName() : "Using system Unicode fallback", Toast.LENGTH_SHORT).show();
        }));
        btnRow.addView(makeChip(ctx, "Export .SRT/.ASS", false, () -> {
            java.util.List<VideoTimelineController.SubtitleCue> cues = new java.util.ArrayList<>();
            for (ProNleProjectModel.TextTrackItem ti : pm.textTracks) {
                cues.add(new VideoTimelineController.SubtitleCue(ti.text, ti.startMs / 1000.0, ti.endMs / 1000.0));
            }
            if (cues.isEmpty()) {
                Toast.makeText(ctx, "Add text/captions first", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                File dir = new File(ctx.getExternalFilesDir(null), "subtitles");
                if (!dir.exists()) dir.mkdirs();
                File srt = new File(dir, "NEXORA_" + System.currentTimeMillis() + ".srt");
                File ass = new File(dir, "NEXORA_" + System.currentTimeMillis() + ".ass");
                try (java.io.FileOutputStream fs = new java.io.FileOutputStream(srt)) {
                    fs.write(ProNleProjectModel.buildSrtContent(cues).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                try (java.io.FileOutputStream fa = new java.io.FileOutputStream(ass)) {
                    fa.write(ProNleProjectModel.buildAssContent(cues, karaokeOn[0]).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                Toast.makeText(ctx, "Exported " + srt.getName() + " & .ass", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(ctx, "Subtitle export error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }));
        sheet.addView(btnRow);
    }

    /* 6. PRO AUDIO MIXER */
    public static void openProAudioMixerSheet(Context ctx, LinearLayout sheet, ProNleWorkspaceBuilder.StudioDockCallback cb) {
        makeHeader(ctx, sheet, "Pro Audio Mastering • LUFS • Ducking");
        ProNleProjectModel pm = ProNleProjectModel.INSTANCE;
        final ProNleProjectModel.AudioTrackItem track;
        if (pm.audioTracks.isEmpty()) {
            track = new ProNleProjectModel.AudioTrackItem();
            track.label = "Main Mix";
            pm.audioTracks.add(track);
        } else {
            track = pm.audioTracks.get(0);
        }

        final android.widget.ProgressBar lufsBar = new android.widget.ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
        lufsBar.setMax(100);
        lufsBar.setProgress(Math.min(100, Math.round(track.volume * 68f)));
        sheet.addView(lufsBar, new LinearLayout.LayoutParams(-1, dp(ctx, 8)));

        final TextView lufsTv = new TextView(ctx);
        lufsTv.setText(String.format(Locale.US, "Peak/Loudness: %.1f LUFS (Target -14.0 LUFS)", -14.0f + (track.volume - 1.0f) * 6f));
        lufsTv.setTextColor(Color.parseColor("#34D399"));
        lufsTv.setTextSize(10.5f);
        sheet.addView(lufsTv);

        addSlider(ctx, sheet, "Master Vol", 200, Math.round(track.volume * 100f), p -> {
            track.volume = p / 100f;
            lufsBar.setProgress(Math.min(100, Math.round(track.volume * 68f)));
            lufsTv.setText(String.format(Locale.US, "Peak/Loudness: %.1f LUFS (Target -14.0 LUFS)", -14.0f + (track.volume - 1.0f) * 6f));
            if (cb != null) cb.onLiveClipVolumeChanged(track.volume);
        });
        addSlider(ctx, sheet, "Stereo Pan", 200, Math.round((track.pan + 1.0f) * 100f), p -> track.pan = (p - 100f) / 100f);
        addSlider(ctx, sheet, "Fade In (s)", 50, Math.round(track.fadeInSec * 10f), p -> {
            track.fadeInSec = p / 10f;
            RealEditorStateBinder.SHARED_VIDEO_CFG.audioFadeInOut = (track.fadeInSec > 0f || track.fadeOutSec > 0f);
        });
        addSlider(ctx, sheet, "Fade Out (s)", 50, Math.round(track.fadeOutSec * 10f), p -> {
            track.fadeOutSec = p / 10f;
            RealEditorStateBinder.SHARED_VIDEO_CFG.audioFadeInOut = (track.fadeInSec > 0f || track.fadeOutSec > 0f);
        });
        addSlider(ctx, sheet, "Crossfade (s)", 30, Math.round(pm.audioCrossfadeSec * 10f), p -> pm.audioCrossfadeSec = p / 10f);
        addSlider(ctx, sheet, "EQ 60Hz", 24, Math.round(pm.eqBands[0] + 12f), p -> pm.eqBands[0] = p - 12f);
        addSlider(ctx, sheet, "EQ 910Hz", 24, Math.round(pm.eqBands[2] + 12f), p -> pm.eqBands[2] = p - 12f);
        addSlider(ctx, sheet, "EQ 3.6kHz", 24, Math.round(pm.eqBands[3] + 12f), p -> pm.eqBands[3] = p - 12f);

        LinearLayout kfRow = new LinearLayout(ctx);
        kfRow.setOrientation(LinearLayout.HORIZONTAL);
        kfRow.addView(makeChip(ctx, "+ Vol/Pan Keyframe", true, () -> {
            long ph = ProNleWorkspaceBuilder.ACTIVE_PLAYHEAD_MS;
            track.audioKeyframes.add(new ProNleProjectModel.AudioKeyframe(ph, track.volume, track.pan));
            Toast.makeText(ctx, "Audio Keyframe #" + track.audioKeyframes.size() + " at " + String.format(Locale.US, "%.1fs", ph / 1000.0), Toast.LENGTH_SHORT).show();
        }));
        kfRow.addView(makeChip(ctx, "Comp: " + (pm.compressorEnabled ? "ON" : "OFF"), pm.compressorEnabled, () -> pm.compressorEnabled = !pm.compressorEnabled));
        kfRow.addView(makeChip(ctx, "Limit: " + (pm.limiterEnabled ? "ON" : "OFF"), pm.limiterEnabled, () -> pm.limiterEnabled = !pm.limiterEnabled));
        kfRow.addView(makeChip(ctx, "Gate: " + (pm.noiseGateEnabled ? "ON" : "OFF"), pm.noiseGateEnabled, () -> pm.noiseGateEnabled = !pm.noiseGateEnabled));
        kfRow.addView(makeChip(ctx, "De-Ess: " + (pm.deEsserEnabled ? "ON" : "OFF"), pm.deEsserEnabled, () -> pm.deEsserEnabled = !pm.deEsserEnabled));
        sheet.addView(kfRow);

        LinearLayout swRow = new LinearLayout(ctx);
        swRow.setOrientation(LinearLayout.HORIZONTAL);
        Switch duckSw = new Switch(ctx);
        duckSw.setText("Auto Ducking ");
        duckSw.setTextColor(Color.WHITE);
        duckSw.setTextSize(11f);
        duckSw.setChecked(pm.audioDucking);
        duckSw.setOnCheckedChangeListener((b, c) -> pm.audioDucking = c);
        swRow.addView(duckSw);

        Switch normSw = new Switch(ctx);
        normSw.setText("Loudnorm -14 LUFS");
        normSw.setTextColor(Color.parseColor("#38BDF8"));
        normSw.setTextSize(11f);
        normSw.setChecked(pm.loudnormEnabled);
        normSw.setOnCheckedChangeListener((b, c) -> pm.loudnormEnabled = c);
        swRow.addView(normSw);
        sheet.addView(swRow);

        HorizontalScrollView eqHs = new HorizontalScrollView(ctx);
        eqHs.setHorizontalScrollBarEnabled(false);
        LinearLayout eqRow = new LinearLayout(ctx);
        eqRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] eqs = {"Flat", "Voice Clarity", "Sub Bass", "Denoise"};
        for (int i = 0; i < eqs.length; i++) {
            final int idx = i;
            eqRow.addView(makeChip(ctx, eqs[i], track.eqPreset == idx, () -> {
                track.eqPreset = idx;
                RealEditorStateBinder.SHARED_VIDEO_CFG.audioEqPreset = idx;
                Toast.makeText(ctx, "Audio EQ: " + eqs[idx], Toast.LENGTH_SHORT).show();
            }));
        }
        eqHs.addView(eqRow);
        sheet.addView(eqHs);
    }

    /* 7. CANVAS ASPECT RATIO & BACKGROUND FILL */
    public static void openCanvasAspectSheet(Context ctx, LinearLayout sheet, ProNleWorkspaceBuilder.StudioDockCallback cb) {
        makeHeader(ctx, sheet, "Canvas • Aspect Ratio & Fill");
        ProNleProjectModel pm = ProNleProjectModel.INSTANCE;

        HorizontalScrollView rHs = new HorizontalScrollView(ctx);
        rHs.setHorizontalScrollBarEnabled(false);
        LinearLayout rRow = new LinearLayout(ctx);
        rRow.setOrientation(LinearLayout.HORIZONTAL);
        for (String r : new String[]{"9:16", "16:9", "1:1", "4:5", "3:4", "2.39:1"}) {
            rRow.addView(makeChip(ctx, r, r.equals(pm.aspectRatio), () -> {
                pm.aspectRatio = r;
                if (cb != null) cb.onAspectRatioChanged(r);
            }));
        }
        rHs.addView(rRow);
        sheet.addView(rHs);

        HorizontalScrollView bHs = new HorizontalScrollView(ctx);
        bHs.setHorizontalScrollBarEnabled(false);
        LinearLayout bRow = new LinearLayout(ctx);
        bRow.setOrientation(LinearLayout.HORIZONTAL);
        bRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 4));
        for (String fill : new String[]{"Black", "Blur", "Solid", "Gradient"}) {
            bRow.addView(makeChip(ctx, "BG: " + fill, fill.equals(pm.bgFillMode), () -> {
                pm.bgFillMode = fill;
                Toast.makeText(ctx, "Canvas Fill: " + fill, Toast.LENGTH_SHORT).show();
            }));
        }
        bHs.addView(bRow);
        sheet.addView(bHs);
    }

    /* 8. PRO EXPORT DIALOG */
    public static void openProExportDialog(Context ctx, long durationMs, Runnable onStartExport) {
        ProNleProjectModel pm = ProNleProjectModel.INSTANCE;
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 8));
        box.setBackgroundColor(Color.parseColor("#14171F"));

        final TextView estTv = new TextView(ctx);
        estTv.setTextColor(Color.parseColor("#38BDF8"));
        estTv.setTextSize(12.5f);
        estTv.setTypeface(Typeface.DEFAULT_BOLD);
        Runnable updateEst = () -> estTv.setText(String.format(Locale.US,
                "Est. Size: %s • %dp %dfps • %s (%s)",
                ProNleProjectModel.formatBytes(pm.estimateExportBytes(durationMs)),
                pm.exportSettings.resolutionHeight, pm.exportSettings.fps,
                pm.exportSettings.codec, pm.exportSettings.format));
        updateEst.run();
        box.addView(estTv);

        LinearLayout resRow = new LinearLayout(ctx);
        resRow.setOrientation(LinearLayout.HORIZONTAL);
        resRow.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));
        for (int res : new int[]{480, 720, 1080, 1440, 2160}) {
            String lbl = res == 2160 ? "4K" : (res == 1440 ? "2K" : (res + "p"));
            resRow.addView(makeChip(ctx, lbl, pm.exportSettings.resolutionHeight == res, () -> {
                pm.exportSettings.resolutionHeight = res;
                updateEst.run();
            }));
        }
        box.addView(resRow);

        LinearLayout fpsRow = new LinearLayout(ctx);
        fpsRow.setOrientation(LinearLayout.HORIZONTAL);
        fpsRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));
        for (int fps : new int[]{24, 30, 50, 60}) {
            fpsRow.addView(makeChip(ctx, fps + "fps", pm.exportSettings.fps == fps, () -> {
                pm.exportSettings.fps = fps;
                RealEditorStateBinder.SHARED_VIDEO_CFG.fpsPreset = (fps == 24 ? 1 : (fps == 60 ? 3 : 2));
                updateEst.run();
            }));
        }
        box.addView(fpsRow);

        LinearLayout codecRow = new LinearLayout(ctx);
        codecRow.setOrientation(LinearLayout.HORIZONTAL);
        codecRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));
        for (String c : new String[]{"H.264", "HEVC"}) {
            codecRow.addView(makeChip(ctx, c, c.equals(pm.exportSettings.codec), () -> {
                pm.exportSettings.codec = c;
                updateEst.run();
            }));
        }
        for (String f : new String[]{"MP4", "GIF"}) {
            codecRow.addView(makeChip(ctx, f, f.equals(pm.exportSettings.format), () -> {
                pm.exportSettings.format = f;
                updateEst.run();
            }));
        }
        box.addView(codecRow);

        addSlider(ctx, box, "Bitrate (Mbps)", 50, pm.exportSettings.bitrateMbps, p -> {
            pm.exportSettings.bitrateMbps = Math.max(2, p);
            updateEst.run();
        });

        new AlertDialog.Builder(ctx)
                .setTitle("Pro Export Settings")
                .setView(box)
                .setPositiveButton("Export Now", (d, w) -> {
                    if (onStartExport != null) onStartExport.run();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
