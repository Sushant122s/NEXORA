package com.acf.standalone.media;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;

/**
 * ProAudioFxRecorder
 *
 * Wave 3: Built-in Voiceover Microphone Recorder (3-2-1 countdown, live dB meter,
 * auto-insert onto Voiceover track at playhead) + 7 Voice Changer Presets +
 * Vocal Denoise toggle + Extract Audio trigger.
 */
public final class ProAudioFxRecorder {

    public static final String[] VOICE_PRESETS = {
        "Normal", "Deep Bass", "Chipmunk", "Robot", "Studio Reverb", "Megaphone", "Lo-Fi Radio"
    };

    private static MediaRecorder activeRecorder = null;
    private static File activeOutFile = null;
    private static boolean isRecording = false;
    public static volatile int activeVoiceFxIdx = 0;
    public static volatile boolean vocalDenoise = false;

    private ProAudioFxRecorder() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static String toFfmpegVoiceFilter(int fxIdx, boolean denoise) {
        String base = "";
        switch (fxIdx) {
            case 1: base = "asetrate=44100*0.78,aresample=44100"; break;
            case 2: base = "asetrate=44100*1.35,aresample=44100"; break;
            case 3: base = "afftfilt=real='hypot(re,im)*sin(0)':imag='hypot(re,im)*cos(0)':win_size=512:overlap=0.75"; break;
            case 4: base = "aecho=0.8:0.88:60:0.4"; break;
            case 5: base = "highpass=f=600,lowpass=f=2400,acompressor"; break;
            case 6: base = "highpass=f=450,lowpass=f=1800,acrusher=bits=8:mode=log"; break;
            default: break;
        }
        if (denoise) {
            String dn = "afftdn=nf=-25";
            base = base.isEmpty() ? dn : (dn + "," + base);
        }
        return base;
    }

    public static String buildMasteringAudioFilter(boolean ducking, boolean loudnorm) {
        StringBuilder sb = new StringBuilder();
        if (ducking) {
            sb.append("acompressor=threshold=-20dB:ratio=4:attack=15:release=180");
        }
        if (loudnorm) {
            if (sb.length() > 0) sb.append(",");
            sb.append("loudnorm=I=-14:TP=-1.5:LRA=11");
        }
        return sb.toString();
    }

    public static String buildParametricEqFilter(float[] bands5) {
        if (bands5 == null || bands5.length < 5) return "";
        int[] freqs = {60, 230, 910, 3600, 14000};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) {
            if (Math.abs(bands5[i]) > 0.3f) {
                if (sb.length() > 0) sb.append(",");
                sb.append(String.format(java.util.Locale.US, "equalizer=f=%d:t=q:w=1.2:g=%.1f", freqs[i], bands5[i]));
            }
        }
        return sb.toString();
    }

    public static String buildMasteringRackFilter(boolean comp, boolean limiter, boolean gate, boolean deEsser) {
        StringBuilder sb = new StringBuilder();
        if (gate) {
            sb.append("agate=threshold=-38dB:ratio=3");
        }
        if (deEsser) {
            if (sb.length() > 0) sb.append(",");
            sb.append("equalizer=f=6800:t=q:w=2.0:g=-5.0");
        }
        if (comp) {
            if (sb.length() > 0) sb.append(",");
            sb.append("acompressor=threshold=-18dB:ratio=3.5:attack=10:release=150");
        }
        if (limiter) {
            if (sb.length() > 0) sb.append(",");
            sb.append("alimiter=limit=0.95");
        }
        return sb.toString();
    }

    public static String buildAudioPanVolumeFilter(float volume, float pan) {
        float l = Math.max(0f, Math.min(2f, volume * (pan <= 0f ? 1f : (1f - pan))));
        float r = Math.max(0f, Math.min(2f, volume * (pan >= 0f ? 1f : (1f + pan))));
        return String.format(java.util.Locale.US, "pan=stereo|c0=%.2f*c0|c1=%.2f*c1", l, r);
    }

    public static void openVoiceoverRecorderSheet(
            Context ctx,
            LinearLayout sheet,
            File outputDir,
            ProNleWorkspaceBuilder.StudioDockCallback cb
    ) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(ctx);
        tv.setText("Voiceover Studio • Mic & Voice FX");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        hdr.addView(tv);

        TextView done = new TextView(ctx);
        done.setText("✓");
        done.setTextColor(Color.WHITE);
        done.setTextSize(17f);
        done.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 4), dp(ctx, 2));
        done.setOnClickListener(v -> {
            stopRecordingQuietly(cb);
            sheet.setVisibility(View.GONE);
        });
        hdr.addView(done);
        sheet.addView(hdr);

        final TextView statusTv = new TextView(ctx);
        statusTv.setText("Ready • Tap Record for 3-2-1 countdown");
        statusTv.setTextColor(Color.parseColor("#38BDF8"));
        statusTv.setTextSize(12f);
        statusTv.setPadding(0, dp(ctx, 6), 0, dp(ctx, 4));
        sheet.addView(statusTv);

        final ProgressBar dbMeter = new ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal);
        dbMeter.setMax(100);
        dbMeter.setProgress(0);
        sheet.addView(dbMeter, new LinearLayout.LayoutParams(-1, dp(ctx, 10)));

        LinearLayout btnRow = new LinearLayout(ctx);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        btnRow.setPadding(0, dp(ctx, 8), 0, dp(ctx, 6));

        final TextView recBtn = new TextView(ctx);
        recBtn.setText("● Record Voiceover");
        recBtn.setTextColor(Color.WHITE);
        recBtn.setTextSize(12.5f);
        recBtn.setTypeface(Typeface.DEFAULT_BOLD);
        recBtn.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8));
        GradientDrawable rBg = new GradientDrawable();
        rBg.setColor(Color.parseColor("#DC2626"));
        rBg.setCornerRadius(dp(ctx, 14));
        recBtn.setBackground(rBg);

        final Handler h = new Handler(Looper.getMainLooper());
        final Runnable[] meterTick = new Runnable[1];
        meterTick[0] = () -> {
            if (!isRecording || activeRecorder == null) return;
            try {
                int amp = activeRecorder.getMaxAmplitude();
                int pct = Math.min(100, Math.round((amp / 32767f) * 100f));
                dbMeter.setProgress(pct);
            } catch (Exception ignored) {}
            h.postDelayed(meterTick[0], 90L);
        };

        recBtn.setOnClickListener(v -> {
            if (isRecording) {
                File saved = stopRecordingQuietly(cb);
                recBtn.setText("● Record Voiceover");
                dbMeter.setProgress(0);
                statusTv.setText(saved != null ? ("Saved & added to timeline: " + saved.getName()) : "Recording stopped");
                return;
            }
            if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                if (ctx instanceof Activity) {
                    ((Activity) ctx).requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 3011);
                }
                Toast.makeText(ctx, "Grant Microphone permission to record voiceover", Toast.LENGTH_SHORT).show();
                return;
            }
            recBtn.setEnabled(false);
            final int[] cd = {3};
            Runnable countdown = new Runnable() {
                @Override public void run() {
                    if (cd[0] > 0) {
                        statusTv.setText("Recording starts in " + cd[0] + "...");
                        cd[0]--;
                        h.postDelayed(this, 800L);
                    } else {
                        recBtn.setEnabled(true);
                        startRecording(ctx, outputDir, statusTv, recBtn, meterTick[0]);
                    }
                }
            };
            h.post(countdown);
        });
        btnRow.addView(recBtn);

        TextView extBtn = new TextView(ctx);
        extBtn.setText("Extract Audio");
        extBtn.setTextColor(Color.WHITE);
        extBtn.setTextSize(11.5f);
        extBtn.setTypeface(Typeface.DEFAULT_BOLD);
        extBtn.setPadding(dp(ctx, 12), dp(ctx, 8), dp(ctx, 12), dp(ctx, 8));
        GradientDrawable eBg = new GradientDrawable();
        eBg.setColor(Color.parseColor("#1E222D"));
        eBg.setCornerRadius(dp(ctx, 12));
        eBg.setStroke(1, Color.parseColor("#38BDF8"));
        extBtn.setBackground(eBg);
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(-2, -2);
        eLp.leftMargin = dp(ctx, 8);
        extBtn.setLayoutParams(eLp);
        extBtn.setOnClickListener(v -> { if (cb != null) cb.onExtractAudio(); });
        btnRow.addView(extBtn);
        sheet.addView(btnRow);

        HorizontalScrollView fxHs = new HorizontalScrollView(ctx);
        fxHs.setHorizontalScrollBarEnabled(false);
        final LinearLayout fxRow = new LinearLayout(ctx);
        fxRow.setOrientation(LinearLayout.HORIZONTAL);
        fxRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));
        final Runnable[] renderFx = new Runnable[1];
        renderFx[0] = () -> {
            fxRow.removeAllViews();
            for (int i = 0; i < VOICE_PRESETS.length; i++) {
                final int idx = i;
                TextView chip = new TextView(ctx);
                chip.setText(VOICE_PRESETS[i]);
                chip.setTextColor(Color.WHITE);
                chip.setTextSize(11f);
                chip.setPadding(dp(ctx, 10), dp(ctx, 6), dp(ctx, 10), dp(ctx, 6));
                GradientDrawable bg = new GradientDrawable();
                bg.setColor(Color.parseColor("#1E222D"));
                bg.setCornerRadius(dp(ctx, 12));
                bg.setStroke(activeVoiceFxIdx == idx ? dp(ctx, 2) : 1,
                        Color.parseColor(activeVoiceFxIdx == idx ? "#38BDF8" : "#374151"));
                chip.setBackground(bg);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
                lp.setMargins(0, 0, dp(ctx, 6), 0);
                chip.setLayoutParams(lp);
                chip.setOnClickListener(v -> {
                    activeVoiceFxIdx = idx;
                    RealEditorStateBinder.SHARED_VIDEO_CFG.voiceFxMode = idx;
                    Toast.makeText(ctx, "Voice FX: " + VOICE_PRESETS[idx], Toast.LENGTH_SHORT).show();
                    renderFx[0].run();
                });
                fxRow.addView(chip);
            }
        };
        renderFx[0].run();
        fxHs.addView(fxRow);
        sheet.addView(fxHs);

        Switch dnSw = new Switch(ctx);
        dnSw.setText("Vocal Denoise (FFT Noise Reduction)");
        dnSw.setTextColor(Color.WHITE);
        dnSw.setTextSize(11.5f);
        dnSw.setChecked(vocalDenoise);
        dnSw.setOnCheckedChangeListener((b, c) -> {
            vocalDenoise = c;
            if (c) RealEditorStateBinder.SHARED_VIDEO_CFG.audioEqPreset = 3;
        });
        sheet.addView(dnSw);
    }

    private static void startRecording(Context ctx, File dir, TextView statusTv, TextView recBtn, Runnable meterTick) {
        try {
            if (!dir.exists()) dir.mkdirs();
            activeOutFile = new File(dir, "Voiceover_" + System.currentTimeMillis() + ".m4a");
            activeRecorder = new MediaRecorder();
            activeRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            activeRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            activeRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            activeRecorder.setAudioSamplingRate(44100);
            activeRecorder.setAudioEncodingBitRate(128000);
            activeRecorder.setOutputFile(activeOutFile.getAbsolutePath());
            activeRecorder.prepare();
            activeRecorder.start();
            isRecording = true;
            recBtn.setText("■ Stop & Insert");
            statusTv.setText("Recording live... (dB meter active)");
            new Handler(Looper.getMainLooper()).post(meterTick);
        } catch (Exception e) {
            isRecording = false;
            statusTv.setText("Mic error: " + e.getMessage());
        }
    }

    private static File stopRecordingQuietly(ProNleWorkspaceBuilder.StudioDockCallback cb) {
        if (!isRecording || activeRecorder == null) return null;
        isRecording = false;
        try {
            activeRecorder.stop();
        } catch (Exception ignored) {
        } finally {
            try { activeRecorder.release(); } catch (Exception ignored) {}
            activeRecorder = null;
        }
        File out = activeOutFile;
        activeOutFile = null;
        if (out != null && out.exists() && out.length() > 256) {
            ProNleProjectModel.AudioTrackItem item = new ProNleProjectModel.AudioTrackItem();
            item.audioFile = out;
            item.label = "Voiceover • " + out.getName();
            item.startMs = ProNleWorkspaceBuilder.ACTIVE_PLAYHEAD_MS;
            ProNleProjectModel.INSTANCE.audioTracks.add(item);
            if (cb != null) cb.onAttachSpecificAudio(out);
            return out;
        }
        return null;
    }
}
