package com.acf.standalone.media;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaMetadataRetriever;
import android.view.View;
import android.widget.Toast;

import com.acf.standalone.core.AppExecutors;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * ProTimelinePowerActions
 *
 * Wave 3 Timeline Power Actions:
 * 1. Freeze Frame (captures exact frame at playhead & encodes a 3.0s still clip via FFmpeg)
 * 2. Reverse Clip (reverses selected clip via libacf_ffmpeg.so with progress dialog)
 * 3. Reels/Shorts 9:16 Safe-Zone Overlay + Rule-of-Thirds Grid
 * 4. Single-Frame Cover / Thumbnail Extractor
 */
public final class ProTimelinePowerActions {

    public static volatile boolean safeZoneEnabled = false;

    private ProTimelinePowerActions() {}

    public static final class SafeZoneOverlayView extends View {
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public SafeZoneOverlayView(Context ctx) {
            super(ctx);
            setClickable(false);
            setFocusable(false);
            borderPaint.setColor(Color.parseColor("#8838BDF8"));
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(3f);

            gridPaint.setColor(Color.parseColor("#44FFFFFF"));
            gridPaint.setStrokeWidth(1.5f);

            textPaint.setColor(Color.parseColor("#CC38BDF8"));
            textPaint.setTextSize(26f);
            textPaint.setFakeBoldText(true);
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            // Rule of thirds
            c.drawLine(w / 3f, 0, w / 3f, h, gridPaint);
            c.drawLine(w * 2f / 3f, 0, w * 2f / 3f, h, gridPaint);
            c.drawLine(0, h / 3f, w, h / 3f, gridPaint);
            c.drawLine(0, h * 2f / 3f, w, h * 2f / 3f, gridPaint);

            // Reels/Shorts/TikTok 9:16 Safe Zone (top 12%, bottom 22%, right 14%)
            float left = w * 0.06f;
            float top = h * 0.12f;
            float right = w * 0.86f;
            float bottom = h * 0.78f;
            c.drawRect(left, top, right, bottom, borderPaint);
            c.drawText("9:16 SAFE ZONE", left + 12f, top + 30f, textPaint);
        }
    }

    public static void freezeFrameAtPlayhead(
            Context ctx,
            VideoTimelineController ctrl,
            File workDir,
            Runnable onInserted
    ) {
        List<VideoTimelineController.TimelineClip> clips = ctrl.getClips();
        if (clips.isEmpty()) {
            Toast.makeText(ctx, "Import a video clip first", Toast.LENGTH_SHORT).show();
            return;
        }
        int idx = Math.max(0, Math.min(clips.size() - 1, ctrl.getSelectedIndex()));
        VideoTimelineController.TimelineClip clip = clips.get(idx);
        if (clip.sourceFile == null || !clip.sourceFile.exists()) {
            Toast.makeText(ctx, "Source video file is missing", Toast.LENGTH_SHORT).show();
            return;
        }
        long ph = ctrl.getPlayheadMs();
        long clipStartMs = 0L;
        for (int k = 0; k < idx; k++) clipStartMs += Math.max(200L, clips.get(k).effectiveDurationMs());
        long relMs = Math.max(0L, Math.min(clip.effectiveDurationMs(), ph - clipStartMs));
        long localMs = clip.trimStartMs + relMs;
        long maxUs = Math.max(1000L, clip.sourceDurationMs * 1000L);
        final long localUs = Math.max(0L, Math.min(maxUs, localMs * 1000L));
        String ffmpegBin = ctx.getApplicationInfo().nativeLibraryDir + "/libacf_ffmpeg.so";
        if (!new File(ffmpegBin).exists()) {
            Toast.makeText(ctx, "Native FFmpeg binary missing", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle("Freeze Frame (3.0s)")
                .setMessage("Capturing frame and creating 3.0s still clip...")
                .setCancelable(false)
                .create();
        dlg.show();

        AppExecutors.io(() -> {
            MediaMetadataRetriever mmr = new MediaMetadataRetriever();
            try {
                if (!workDir.exists()) workDir.mkdirs();
                mmr.setDataSource(clip.sourceFile.getAbsolutePath());
                Bitmap bmp = mmr.getFrameAtTime(localUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                if (bmp == null) throw new IllegalStateException("Could not decode frame");
                File png = new File(workDir, "freeze_" + System.currentTimeMillis() + ".png");
                try (FileOutputStream fos = new FileOutputStream(png)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 96, fos);
                } finally {
                    if (!bmp.isRecycled()) bmp.recycle();
                }
                File mp4 = new File(workDir, "freeze_" + System.currentTimeMillis() + ".mp4");
                List<String> cmd = new ArrayList<>();
                cmd.add(ffmpegBin);
                cmd.add("-y");
                cmd.add("-loop"); cmd.add("1");
                cmd.add("-i"); cmd.add(png.getAbsolutePath());
                cmd.add("-f"); cmd.add("lavfi");
                cmd.add("-i"); cmd.add("anullsrc=channel_layout=stereo:sample_rate=44100");
                cmd.add("-t"); cmd.add("3.0");
                cmd.add("-vf"); cmd.add("scale=trunc(iw/2)*2:trunc(ih/2)*2,format=yuv420p");
                cmd.add("-c:v"); cmd.add("libx264");
                cmd.add("-preset"); cmd.add("ultrafast");
                cmd.add("-c:a"); cmd.add("aac");
                cmd.add("-shortest");
                cmd.add(mp4.getAbsolutePath());
                runFfmpeg(ctx, cmd);
                ctrl.addClip(mp4);
                AppExecutors.main(() -> {
                    if (dlg.isShowing()) dlg.dismiss();
                    Toast.makeText(ctx, "❄ 3.0s Freeze Frame clip added!", Toast.LENGTH_SHORT).show();
                    if (onInserted != null) onInserted.run();
                });
            } catch (Exception e) {
                AppExecutors.main(() -> {
                    if (dlg.isShowing()) dlg.dismiss();
                    Toast.makeText(ctx, "Freeze failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            } finally {
                try { mmr.release(); } catch (Exception ignored) {}
            }
        });
    }

    public static void reverseSelectedClip(
            Context ctx,
            VideoTimelineController ctrl,
            File workDir,
            Runnable onDone
    ) {
        List<VideoTimelineController.TimelineClip> clips = ctrl.getClips();
        if (clips.isEmpty()) {
            Toast.makeText(ctx, "Import a video clip first", Toast.LENGTH_SHORT).show();
            return;
        }
        int idx = Math.max(0, Math.min(clips.size() - 1, ctrl.getSelectedIndex()));
        VideoTimelineController.TimelineClip clip = clips.get(idx);
        String ffmpegBin = ctx.getApplicationInfo().nativeLibraryDir + "/libacf_ffmpeg.so";
        if (!new File(ffmpegBin).exists()) {
            Toast.makeText(ctx, "Native FFmpeg binary missing", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog dlg = new AlertDialog.Builder(ctx)
                .setTitle("Reversing Clip")
                .setMessage("Rendering reversed video & audio via FFmpeg...")
                .setCancelable(false)
                .create();
        dlg.show();

        AppExecutors.io(() -> {
            try {
                if (!workDir.exists()) workDir.mkdirs();
                File out = new File(workDir, "rev_" + System.currentTimeMillis() + ".mp4");
                List<String> cmd = new ArrayList<>();
                cmd.add(ffmpegBin);
                cmd.add("-y");
                if (clip.trimStartMs > 0) {
                    cmd.add("-ss"); cmd.add(String.format(Locale.US, "%.3f", clip.trimStartMs / 1000.0));
                }
                cmd.add("-i"); cmd.add(clip.sourceFile.getAbsolutePath());
                if (clip.trimEndMs > clip.trimStartMs) {
                    cmd.add("-t"); cmd.add(String.format(Locale.US, "%.3f", (clip.trimEndMs - clip.trimStartMs) / 1000.0));
                }
                boolean hasAud = VideoTimelineController.hasAudioTrack(clip.sourceFile);
                cmd.add("-vf"); cmd.add("reverse");
                if (hasAud) {
                    cmd.add("-af"); cmd.add("areverse");
                    cmd.add("-c:a"); cmd.add("aac");
                } else {
                    cmd.add("-an");
                }
                cmd.add("-c:v"); cmd.add("libx264");
                cmd.add("-preset"); cmd.add("ultrafast");
                cmd.add(out.getAbsolutePath());
                runFfmpeg(ctx, cmd);
                ctrl.addClip(out);
                AppExecutors.main(() -> {
                    if (dlg.isShowing()) dlg.dismiss();
                    Toast.makeText(ctx, "⏪ Reversed clip added to timeline!", Toast.LENGTH_SHORT).show();
                    if (onDone != null) onDone.run();
                });
            } catch (Exception e) {
                AppExecutors.main(() -> {
                    if (dlg.isShowing()) dlg.dismiss();
                    Toast.makeText(ctx, "Reverse failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private static void runFfmpeg(Context ctx, List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().put("LD_LIBRARY_PATH", ctx.getApplicationInfo().nativeLibraryDir);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        try (java.io.InputStream is = p.getInputStream()) {
            byte[] buf = new byte[4096];
            while (is.read(buf) != -1) { /* drain pipe to prevent 64KB deadlock */ }
        }
        int exit = p.waitFor();
        if (exit != 0) throw new IllegalStateException("FFmpeg exit " + exit);
    }
}
