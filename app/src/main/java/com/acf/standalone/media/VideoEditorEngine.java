package com.acf.standalone.media;

import android.content.Context;
import android.media.MediaMetadataRetriever;

import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.core.AppExecutors;
import com.acf.standalone.core.SafeLog;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

public final class VideoEditorEngine {
    public static class VideoClip {
        public final File file;
        public final long durationMs;
        public final int width;
        public final int height;

        public VideoClip(File file, long durationMs, int width, int height) {
            this.file = file;
            this.durationMs = durationMs;
            this.width = width;
            this.height = height;
        }
    }

    public static class EditConfig {
        public double trimStartSec = 0.0;
        public double trimDurationSec = 0.0; // 0 = full
        public double speedFactor = 1.0;
        public int ratioPreset = 0; // 0=Orig, 1=4K 9:16, 2=4K 16:9, 3=1080p 9:16, 4=1080p 16:9, 5=1:1, 6=4:3, 7=3:4
        public int fpsPreset = 0;   // 0=Orig, 1=24fps, 2=30fps, 3=60fps
        public int filterPreset = 0;
        public int animationPreset = 0; // 0=None, 1=FadeIn/Out, 2=KenBurnsZoom, 3=BeatPulse, 4=Vignette
        public int transformPreset = 0; // 0=None, 1=MirrorH, 2=Rotate90, 3=Rotate180
        public String watermarkText = "";
        public File externalAudioFile = null;
        public int audioMode = 0; // 0=KeepOriginal, 1=ReplaceWithExternal, 2=MixBoth
        public float originalVolume = 1.0f;
        public float externalVolume = 1.0f;
        public double audioSyncOffsetSec = 0.0;
        public boolean audioFadeInOut = false;
        public boolean reverseVideo = false;
        public int voiceFxMode = 0; // 0=None, 1=DeepBass, 2=Chipmunk, 3=EchoHall
        public int proFxPreset = 0; // 0=None, 1=RGBGlitch, 2=NeonEdge, 3=VHS1998, 4=CinemaLetterbox, 5=ChromaGreenKey
        public int audioEqPreset = 0; // 0=Flat, 1=PodcastClarity, 2=SubBass, 3=NoiseGateCleaner
        public String keyframeCurve = "Linear";
    }

    public interface RenderCallback {
        void onProgress(String statusLine);
        void onSuccess(File outputMp4);
        void onError(String errorMessage);
    }

    private final Context appContext;
    private final SessionManager session;
    private final List<VideoClip> timelineClips = new ArrayList<>();
    private final AtomicBoolean cancelFlag = new AtomicBoolean(false);
    private volatile Process activeProcess = null;

    public VideoEditorEngine(Context ctx, SessionManager session) {
        this.appContext = ctx.getApplicationContext();
        this.session = session;
        this.session.addCleanupHook(this::clearProject);
    }

    public synchronized void clearProject() {
        cancelRender();
        timelineClips.clear();
    }

    private static void destroyProcessCompat(Process p) {
        if (p == null) return;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            p.destroyForcibly();
        } else {
            p.destroy();
        }
    }

    public void cancelRender() {
        cancelFlag.set(true);
        Process p = activeProcess;
        if (p != null) {
            try { destroyProcessCompat(p); } catch (Exception ignored) {}
        }
    }

    public VideoClip inspectAndAddClip(File videoFile) throws Exception {
        if (videoFile == null || !videoFile.exists() || videoFile.length() == 0) {
            throw new IllegalArgumentException("Video file does not exist or is empty.");
        }
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        long durMs = 0L;
        int w = 0, h = 0;
        try {
            mmr.setDataSource(videoFile.getAbsolutePath());
            String dStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            String wStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
            String hStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
            if (dStr != null) durMs = Long.parseLong(dStr);
            if (wStr != null) w = Integer.parseInt(wStr);
            if (hStr != null) h = Integer.parseInt(hStr);
        } finally {
            try { mmr.release(); } catch (Exception ignored) {}
        }
        VideoClip clip = new VideoClip(videoFile, durMs, w, h);
        synchronized (this) {
            timelineClips.add(clip);
        }
        return clip;
    }

    public synchronized List<VideoClip> getTimelineClips() {
        return new ArrayList<>(timelineClips);
    }

    public synchronized void moveClipUp(int index) {
        if (index > 0 && index < timelineClips.size()) {
            Collections.swap(timelineClips, index, index - 1);
        }
    }

    public synchronized void removeClip(int index) {
        if (index >= 0 && index < timelineClips.size()) {
            timelineClips.remove(index);
        }
    }

    public void renderTimeline(EditConfig cfg, RenderCallback callback) {
        if (!session.canVideoEditor()) {
            callback.onError("Video Editor is disabled on your plan.");
            return;
        }
        List<VideoClip> clips = getTimelineClips();
        if (clips.isEmpty()) {
            callback.onError("Import or shoot at least one video clip first.");
            return;
        }

        String ffmpegBin = appContext.getApplicationInfo().nativeLibraryDir + "/libacf_ffmpeg.so";
        if (!new File(ffmpegBin).exists()) {
            callback.onError("Native FFmpeg engine binary not found.");
            return;
        }

        cancelFlag.set(false);
        File tempConcatFile = null;
        File tempNormalizedInput = null;

        try {
            File inputSource;
            if (clips.size() == 1) {
                inputSource = clips.get(0).file;
            } else {
                // Multi-clip timeline merge via FFmpeg concat demuxer
                AppExecutors.main(() -> callback.onProgress("Merging " + clips.size() + " timeline clips..."));
                tempConcatFile = new File(session.getUserDirectory("imports"), "concat_" + System.currentTimeMillis() + ".txt");
                StringBuilder listTxt = new StringBuilder();
                for (VideoClip c : clips) {
                    String safePath = c.file.getAbsolutePath().replace("'", "'\\''");
                    listTxt.append("file '").append(safePath).append("'\n");
                }
                try (FileOutputStream fos = new FileOutputStream(tempConcatFile)) {
                    fos.write(listTxt.toString().getBytes(StandardCharsets.UTF_8));
                }

                tempNormalizedInput = new File(session.getUserDirectory("imports"), "merged_base_" + System.currentTimeMillis() + ".mp4");
                List<String> mergeCmd = new ArrayList<>();
                mergeCmd.add(ffmpegBin);
                mergeCmd.add("-y");
                mergeCmd.add("-f");
                mergeCmd.add("concat");
                mergeCmd.add("-safe");
                mergeCmd.add("0");
                mergeCmd.add("-i");
                mergeCmd.add(tempConcatFile.getAbsolutePath());
                mergeCmd.add("-vf");
                mergeCmd.add("scale=1080:1920:force_original_aspect_ratio=decrease,pad=1080:1920:(ow-iw)/2:(oh-ih)/2:black,format=yuv420p");
                mergeCmd.add("-c:v");
                mergeCmd.add("libx264");
                mergeCmd.add("-preset");
                mergeCmd.add("ultrafast");
                mergeCmd.add("-c:a");
                mergeCmd.add("aac");
                mergeCmd.add("-ar");
                mergeCmd.add("44100");
                mergeCmd.add("-ac");
                mergeCmd.add("2");
                mergeCmd.add(tempNormalizedInput.getAbsolutePath());

                runFfmpegProcess(mergeCmd, callback, "Merging clips");
                inputSource = tempNormalizedInput;
            }

            if (cancelFlag.get()) {
                callback.onError("Export cancelled.");
                return;
            }

            String outName = "NEXORA_Pro_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
            File outFile = new File(session.getUserDirectory("exports"), outName);

            List<String> cmd = new ArrayList<>();
            cmd.add(ffmpegBin);
            cmd.add("-y");

            if (cfg.trimStartSec > 0.0) {
                cmd.add("-ss");
                cmd.add(String.format(Locale.US, "%.2f", cfg.trimStartSec));
            }
            cmd.add("-i");
            cmd.add(inputSource.getAbsolutePath());

            boolean hasExtAudio = (cfg.externalAudioFile != null && cfg.externalAudioFile.exists() && cfg.audioMode != 0);
            if (hasExtAudio) {
                if (cfg.audioSyncOffsetSec > 0.0) {
                    cmd.add("-itsoffset");
                    cmd.add(String.format(Locale.US, "%.2f", cfg.audioSyncOffsetSec));
                }
                cmd.add("-i");
                cmd.add(cfg.externalAudioFile.getAbsolutePath());
            }

            if (cfg.trimDurationSec > 0.0) {
                cmd.add("-t");
                cmd.add(String.format(Locale.US, "%.2f", cfg.trimDurationSec));
            }

            // Video filtergraph
            List<String> vf = new ArrayList<>();
            double spd = Math.max(0.25, Math.min(4.0, cfg.speedFactor));
            if (Math.abs(spd - 1.0) > 0.01) {
                vf.add(String.format(Locale.US, "setpts=%.4f*PTS", 1.0 / spd));
            }

            if (cfg.transformPreset == 1) vf.add("hflip");
            else if (cfg.transformPreset == 2) vf.add("transpose=1");
            else if (cfg.transformPreset == 3) vf.add("transpose=1,transpose=1");

            int targetW = 0, targetH = 0;
            switch (cfg.ratioPreset) {
                case 1: targetW = 2160; targetH = 3840; break;
                case 2: targetW = 3840; targetH = 2160; break;
                case 3: targetW = 1080; targetH = 1920; break;
                case 4: targetW = 1920; targetH = 1080; break;
                case 5: targetW = 1080; targetH = 1080; break;
                case 6: targetW = 1440; targetH = 1080; break;
                case 7: targetW = 1080; targetH = 1440; break;
                default: break;
            }
            if (targetW > 0 && targetH > 0) {
                vf.add("scale=" + targetW + ":" + targetH + ":force_original_aspect_ratio=decrease,pad="
                        + targetW + ":" + targetH + ":(ow-iw)/2:(oh-ih)/2:black");
            } else {
                vf.add("scale=trunc(iw/2)*2:trunc(ih/2)*2");
            }

            if (cfg.animationPreset == 1) {
                vf.add("fade=t=in:st=0:d=0.7");
            } else if (cfg.animationPreset == 2) {
                vf.add("zoompan=z='min(zoom+0.001,1.15)':d=1:x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)'");
            } else if (cfg.animationPreset == 3) {
                vf.add("crop=iw*0.94:ih*0.94:(iw-ow)/2+(iw*0.025)*sin(t*12):(ih-oh)/2+(ih*0.025)*cos(t*12),scale=trunc(iw/2)*2:trunc(ih/2)*2");
            } else if (cfg.animationPreset == 4) {
                vf.add("vignette=PI/4");
            }

            switch (cfg.filterPreset) {
                case 1: vf.add("eq=contrast=1.08:saturation=1.22:brightness=0.03,colorbalance=rs=0.06:bs=-0.05"); break;
                case 2: vf.add("eq=contrast=1.15:saturation=1.35,colorbalance=bs=0.08:gs=0.03"); break;
                case 3: vf.add("eq=contrast=1.25:saturation=0.85:brightness=-0.04"); break;
                case 4: vf.add("hue=s=0,eq=contrast=1.2"); break;
                case 5: vf.add("eq=saturation=1.4:contrast=1.1"); break;
                case 6: vf.add("eq=brightness=0.04:saturation=1.25,colorbalance=rs=0.10:gs=0.03:bs=-0.08"); break;
                case 7: vf.add("eq=contrast=1.14:saturation=1.28,colorbalance=rs=0.07:gs=0.02:bs=0.09"); break;
                default: break;
            }

            if (cfg.proFxPreset == 1) {
                vf.add("rgbashift=rh=-6:bh=6:rv=2:bv=-2");
            } else if (cfg.proFxPreset == 2) {
                vf.add("edgedetect=low=0.1:high=0.3");
            } else if (cfg.proFxPreset == 3) {
                vf.add("noise=alls=16:allf=t+u,eq=saturation=0.82:contrast=1.18");
            } else if (cfg.proFxPreset == 4) {
                vf.add("drawbox=x=0:y=0:w=iw:h=ih*0.11:color=black@1:t=fill,drawbox=x=0:y=ih*0.89:w=iw:h=ih*0.11:color=black@1:t=fill");
            } else if (cfg.proFxPreset == 5) {
                vf.add("colorkey=0x00FF00:0.28:0.12");
            }
            if (cfg.reverseVideo) {
                vf.add("reverse");
            }
            if (cfg.watermarkText != null && !cfg.watermarkText.trim().isEmpty()) {
                String safeWm = cfg.watermarkText.trim()
                        .replace("\\", "\\\\")
                        .replace(":", "\\:")
                        .replace(",", "\\,")
                        .replace(";", "\\;")
                        .replace("[", "\\[")
                        .replace("]", "\\]")
                        .replace("%", "\\%")
                        .replace("'", "")
                        .replace("\r", " ")
                        .replace("\n", " ");
                vf.add("drawtext=text='" + safeWm + "':fontcolor=white:fontsize=34:box=1:boxcolor=black@0.45:boxborderw=8:x=(w-tw)/2:y=h*0.86");
            }
            // Force standard 8-bit yuv420p so 10-bit HDR camera clips never render black
            vf.add("format=yuv420p");

            StringBuilder vfs = new StringBuilder();
            for (int i = 0; i < vf.size(); i++) {
                if (i > 0) vfs.append(",");
                vfs.append(vf.get(i));
            }
            cmd.add("-vf");
            cmd.add(vfs.toString());

            if (cfg.fpsPreset == 1) { cmd.add("-r"); cmd.add("24"); }
            else if (cfg.fpsPreset == 2) { cmd.add("-r"); cmd.add("30"); }
            else if (cfg.fpsPreset == 3) { cmd.add("-r"); cmd.add("60"); }

            // Audio Mixing / Replacement / Volume / Fade
            if (hasExtAudio && cfg.audioMode == 2) {
                // Mix Original + External Audio
                String fc = String.format(Locale.US,
                        "[0:a]volume=%.2f[a0];[1:a]volume=%.2f[a1];[a0][a1]amix=inputs=2:duration=first:dropout_transition=2[aout]",
                        cfg.originalVolume, cfg.externalVolume);
                cmd.add("-filter_complex");
                cmd.add(fc);
                cmd.add("-map");
                cmd.add("0:v:0");
                cmd.add("-map");
                cmd.add("[aout]");
            } else if (hasExtAudio && cfg.audioMode == 1) {
                cmd.add("-map");
                cmd.add("0:v:0");
                cmd.add("-map");
                cmd.add("1:a:0");
                String af = String.format(Locale.US, "volume=%.2f", cfg.externalVolume);
                if (cfg.audioFadeInOut) af += ",afade=t=in:st=0:d=0.6";
                cmd.add("-af");
                cmd.add(af);
                cmd.add("-shortest");
            } else {
                cmd.add("-map");
                cmd.add("0:v:0");
                cmd.add("-map");
                cmd.add("0:a?");
                List<String> afList = new ArrayList<>();
                if (Math.abs(spd - 1.0) > 0.01) {
                    if (spd < 0.5) {
                        afList.add("atempo=0.5");
                        afList.add(String.format(Locale.US, "atempo=%.2f", spd / 0.5));
                    } else if (spd > 2.0) {
                        afList.add("atempo=2.0");
                        afList.add(String.format(Locale.US, "atempo=%.2f", spd / 2.0));
                    } else {
                        afList.add(String.format(Locale.US, "atempo=%.2f", spd));
                    }
                }
                if (Math.abs(cfg.originalVolume - 1.0f) > 0.05f) {
                    afList.add(String.format(Locale.US, "volume=%.2f", cfg.originalVolume));
                }
                if (cfg.reverseVideo) {
                    afList.add("areverse");
                }
                if (cfg.voiceFxMode == 1) {
                    afList.add("asetrate=44100*0.80,aresample=44100");
                } else if (cfg.voiceFxMode == 2) {
                    afList.add("asetrate=44100*1.30,aresample=44100");
                } else if (cfg.voiceFxMode == 3) {
                    afList.add("aecho=0.8:0.88:60:0.4");
                }
                if (cfg.audioFadeInOut) {
                    afList.add("afade=t=in:st=0:d=0.6");
                }
                if (!afList.isEmpty()) {
                    StringBuilder afb = new StringBuilder();
                    for (int i = 0; i < afList.size(); i++) {
                        if (i > 0) afb.append(",");
                        afb.append(afList.get(i));
                    }
                    cmd.add("-af");
                    cmd.add(afb.toString());
                }
            }

            cmd.add("-c:v");
            cmd.add("libx264");
            cmd.add("-preset");
            cmd.add("ultrafast");
            cmd.add("-crf");
            cmd.add((cfg.ratioPreset == 1 || cfg.ratioPreset == 2) ? "18" : "22");
            cmd.add("-pix_fmt");
            cmd.add("yuv420p");
            cmd.add("-c:a");
            cmd.add("aac");
            cmd.add("-b:a");
            cmd.add("192k");
            cmd.add(outFile.getAbsolutePath());

            runFfmpegProcess(cmd, callback, "Rendering MP4");

            if (!outFile.exists() || outFile.length() == 0) {
                throw new IllegalStateException("Rendered output file is empty.");
            }
            AppExecutors.main(() -> callback.onSuccess(outFile));

        } catch (Exception e) {
            SafeLog.error("VideoEditorEngine", "Render failed", e);
            String msg = cancelFlag.get() ? "Export cancelled." : (e.getMessage() != null ? e.getMessage() : "Video render failed");
            AppExecutors.main(() -> callback.onError(msg));
        } finally {
            if (tempConcatFile != null) tempConcatFile.delete();
            if (tempNormalizedInput != null) tempNormalizedInput.delete();
        }
    }

    private void runFfmpegProcess(List<String> cmd, RenderCallback callback, String stageLabel) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().put("LD_LIBRARY_PATH", appContext.getApplicationInfo().nativeLibraryDir);
        pb.redirectErrorStream(true);
        Process proc = pb.start();
        activeProcess = proc;

        StringBuilder tailLog = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (cancelFlag.get()) {
                    destroyProcessCompat(proc);
                    break;
                }
                if (tailLog.length() > 2000) tailLog.delete(0, 1000);
                tailLog.append(line).append("\n");

                if (line.contains("time=")) {
                    int idx = line.indexOf("time=");
                    String timePart = line.substring(idx, Math.min(line.length(), idx + 16));
                    AppExecutors.main(() -> callback.onProgress(stageLabel + " (" + timePart + ")..."));
                }
            }
        }
        int exit = proc.waitFor();
        activeProcess = null;
        if (cancelFlag.get()) {
            throw new IllegalStateException("Export cancelled by user.");
        }
        if (exit != 0) {
            String err = tailLog.length() > 180 ? tailLog.substring(tailLog.length() - 180) : tailLog.toString();
            throw new IllegalStateException("FFmpeg exit " + exit + ": " + err.trim());
        }
    }

    public File extractAudioToM4a() throws Exception {
        List<VideoClip> clips = getTimelineClips();
        if (clips.isEmpty()) throw new IllegalStateException("Add a video clip first.");
        String ffmpegBin = appContext.getApplicationInfo().nativeLibraryDir + "/libacf_ffmpeg.so";
        File outAudio = new File(session.getUserDirectory("voice"), "Extracted_Audio_" + System.currentTimeMillis() + ".m4a");
        List<String> cmd = new ArrayList<>();
        cmd.add(ffmpegBin);
        cmd.add("-y");
        cmd.add("-i");
        cmd.add(clips.get(0).file.getAbsolutePath());
        cmd.add("-vn");
        cmd.add("-c:a");
        cmd.add("aac");
        cmd.add("-b:a");
        cmd.add("192k");
        cmd.add(outAudio.getAbsolutePath());
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().put("LD_LIBRARY_PATH", appContext.getApplicationInfo().nativeLibraryDir);
        pb.redirectErrorStream(true);
        Process p = pb.start();
        try (java.io.InputStream is = p.getInputStream()) {
            byte[] buf = new byte[4096];
            while (is.read(buf) != -1) { /* drain pipe to prevent 64KB deadlock */ }
        }
        int exit = p.waitFor();
        if (exit != 0 || !outAudio.exists() || outAudio.length() == 0) {
            throw new IllegalStateException("Audio extraction failed (clip may have no audio track).");
        }
        return outAudio;
    }
}