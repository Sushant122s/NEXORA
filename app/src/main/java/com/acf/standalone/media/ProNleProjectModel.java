package com.acf.standalone.media;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * ProNleProjectModel
 *
 * Modular multi-track NLE state: PIP overlays, multi-layer audio/SFX,
 * kinetic text/lyrics (with SRT/LRC parsing), adjustment layers,
 * parent-child layer linking, motion blur, track lock/mute/hide,
 * ripple delete, magnetic snap, and auto-save drafts.
 */
public final class ProNleProjectModel {

    public static final class PipTrackItem {
        public final String id = UUID.randomUUID().toString();
        public File mediaFile;
        public boolean isVideo;
        public long startMs = 0L;
        public long durationMs = 4000L;
        public float xNorm = 0.5f;
        public float yNorm = 0.5f;
        public float scale = 0.45f;
        public float rotation = 0f;
        public float opacity = 1.0f;
        public String blendMode = "Normal";
        public String maskShape = "None";
        public float maskFeather = 0.1f;
        public boolean maskInvert = false;
        public boolean chromaEnabled = false;
        public int chromaColor = 0xFF00FF00;
        public float chromaTolerance = 0.28f;
        public float chromaSpill = 0.20f;
        public String parentLayerId = null;
        public boolean motionBlur = false;
        public boolean locked = false;
        public boolean hidden = false;
    }

    public static final class AudioKeyframe {
        public final long timeMs;
        public final float volume;
        public final float pan; // -1.0 (Left) .. +1.0 (Right)
        public AudioKeyframe(long timeMs, float volume, float pan) {
            this.timeMs = Math.max(0L, timeMs);
            this.volume = Math.max(0f, Math.min(2f, volume));
            this.pan = Math.max(-1f, Math.min(1f, pan));
        }
    }

    public static final class AudioTrackItem {
        public final String id = UUID.randomUUID().toString();
        public File audioFile;
        public String label;
        public long startMs = 0L;
        public long durationMs = 10000L;
        public float volume = 1.0f;
        public float pan = 0.0f;
        public float fadeInSec = 0f;
        public float fadeOutSec = 0f;
        public boolean pitchLock = true;
        public int eqPreset = 0; // 0=Flat, 1=Voice, 2=Bass, 3=Denoise
        public int voiceFx = 0;  // 0=None, 1=Deep, 2=Chipmunk, 3=Echo
        public boolean muted = false;
        public boolean locked = false;
        public final List<AudioKeyframe> audioKeyframes = new ArrayList<>();
    }

    public static float[] interpolateAudioKeyframe(List<AudioKeyframe> kfs, long ms) {
        if (kfs == null || kfs.isEmpty()) return new float[]{1.0f, 0.0f};
        if (ms <= kfs.get(0).timeMs) return new float[]{kfs.get(0).volume, kfs.get(0).pan};
        AudioKeyframe last = kfs.get(kfs.size() - 1);
        if (ms >= last.timeMs) return new float[]{last.volume, last.pan};
        for (int i = 0; i < kfs.size() - 1; i++) {
            AudioKeyframe a = kfs.get(i), b = kfs.get(i + 1);
            if (ms >= a.timeMs && ms <= b.timeMs) {
                float t = (float) (ms - a.timeMs) / Math.max(1f, (float) (b.timeMs - a.timeMs));
                return new float[]{a.volume + (b.volume - a.volume) * t, a.pan + (b.pan - a.pan) * t};
            }
        }
        return new float[]{1.0f, 0.0f};
    }

    public static final class TextTrackItem {
        public final String id = UUID.randomUUID().toString();
        public String text = "";
        public long startMs = 0L;
        public long endMs = 3000L;
        public float xNorm = 0.5f;
        public float yNorm = 0.78f;
        public float sizeSp = 20f;
        public int textColor = 0xFFFFFFFF;
        public int strokeColor = 0xFF000000;
        public float strokeWidth = 2f;
        public boolean shadowEnabled = true;
        public boolean glowEnabled = false;
        public boolean bgPill = true;
        public float letterSpacing = 0f;
        public float lineSpacing = 1.0f;
        public float curveAmount = 0f; // -1..1
        public String fontPath = ""; // custom .ttf/.otf (supports Devanagari/Urdu/Latin)
        public String animIn = "None";
        public String animOut = "None";
        public String animLoop = "None";
        public float animDurSec = 0.6f;
        public boolean karaokeHighlight = false;
        public String speakerTag = "";
        public boolean locked = false;
        public boolean hidden = false;
    }

    public static final class SpeedRampState {
        public String preset = "Normal";
        public float constantSpeed = 1.0f; // 0.1..100.0
        public boolean pitchLock = true;
        public boolean reverse = false;
        public boolean freezeFrame = false;
        public long freezeAtMs = 0L;
        public final float[] curvePoints = {1.0f, 1.0f, 1.0f, 1.0f, 1.0f}; // 5 control points (0.1x..10x)
    }

    public static final class ExportSettings {
        public int resolutionHeight = 1080; // 480, 720, 1080, 1440, 2160
        public int fps = 30;                // 24, 25, 30, 50, 60
        public int bitrateMbps = 12;        // 4..50
        public String codec = "H.264";      // H.264 or HEVC
        public String format = "MP4";       // MP4 or GIF
    }

    public final List<PipTrackItem> pipTracks = Collections.synchronizedList(new ArrayList<>());
    public final List<AudioTrackItem> audioTracks = Collections.synchronizedList(new ArrayList<>());
    public final List<TextTrackItem> textTracks = Collections.synchronizedList(new ArrayList<>());
    public final SpeedRampState speedRamp = new SpeedRampState();
    public final ExportSettings exportSettings = new ExportSettings();

    public boolean mainTrackLocked = false;
    public boolean mainTrackHidden = false;
    public boolean rippleDelete = true;
    public boolean magneticSnap = true;
    public boolean motionBlurGlobal = false;
    public boolean audioDucking = false;
    public boolean loudnormEnabled = true;
    public float audioCrossfadeSec = 0.5f;
    public final float[] eqBands = {0f, 0f, 0f, 0f, 0f}; // 60Hz, 230Hz, 910Hz, 3600Hz, 14000Hz (-12..+12dB)
    public boolean compressorEnabled = false;
    public boolean limiterEnabled = false;
    public boolean noiseGateEnabled = false;
    public boolean deEsserEnabled = false;

    public String aspectRatio = "9:16"; // 9:16, 16:9, 1:1, 4:5, 3:4, 2.39:1
    public String bgFillMode = "Black"; // Black, Blur, Solid, Gradient, Image
    public int bgSolidColor = 0xFF0B0D12;
    public int bgGradientEnd = 0xFF1E293B;
    public File bgImageFile = null;

    // Active Bezier Easing Curve (P1x, P1y, P2x, P2y)
    public float bezierP1x = 0.25f;
    public float bezierP1y = 0.10f;
    public float bezierP2x = 0.25f;
    public float bezierP2y = 1.00f;
    public String bezierPreset = "Ease In-Out";

    public static final ProNleProjectModel INSTANCE = new ProNleProjectModel();

    private ProNleProjectModel() {}

    public synchronized void resetForAccountSwitch() {
        pipTracks.clear();
        audioTracks.clear();
        textTracks.clear();
        speedRamp.preset = "Normal";
        speedRamp.constantSpeed = 1.0f;
        speedRamp.reverse = false;
        speedRamp.freezeFrame = false;
        for (int i = 0; i < eqBands.length; i++) eqBands[i] = 0f;
        compressorEnabled = false;
        limiterEnabled = false;
        noiseGateEnabled = false;
        deEsserEnabled = false;
        audioDucking = false;
        mainTrackLocked = false;
        mainTrackHidden = false;
        aspectRatio = "9:16";
    }

    public long estimateExportBytes(long durationMs) {
        if ("GIF".equalsIgnoreCase(exportSettings.format)) {
            return Math.max(250_000L, (durationMs / 1000L) * 420_000L);
        }
        double sec = Math.max(1.0, durationMs / 1000.0);
        double videoBytes = (exportSettings.bitrateMbps * 1_000_000.0 / 8.0) * sec;
        double audioBytes = (192_000.0 / 8.0) * sec;
        if ("HEVC".equalsIgnoreCase(exportSettings.codec)) videoBytes *= 0.72;
        return Math.round(videoBytes + audioBytes);
    }

    public static String formatBytes(long bytes) {
        if (bytes < 1024L * 1024L) return String.format(Locale.US, "%.1f KB", bytes / 1024.0);
        return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    public int importSrtOrLrc(File file) {
        if (file == null || !file.exists()) return 0;
        int added = 0;
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
            String name = file.getName().toLowerCase(Locale.US);
            String line;
            if (name.endsWith(".lrc")) {
                List<TextTrackItem> lrcItems = new ArrayList<>();
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.startsWith("[") && line.contains("]")) {
                        int close = line.indexOf(']');
                        String tag = line.substring(1, close);
                        String txt = line.substring(close + 1).trim();
                        String[] parts = tag.split(":");
                        if (parts.length == 2 && !txt.isEmpty()) {
                            try {
                                long ms = (long) (Integer.parseInt(parts[0]) * 60_000L + Float.parseFloat(parts[1]) * 1000L);
                                TextTrackItem ti = new TextTrackItem();
                                ti.text = txt;
                                ti.startMs = ms;
                                ti.endMs = ms + 3000L;
                                lrcItems.add(ti);
                            } catch (Exception ignored) {}
                        }
                    }
                }
                for (int i = 0; i < lrcItems.size(); i++) {
                    if (i + 1 < lrcItems.size()) lrcItems.get(i).endMs = Math.max(lrcItems.get(i).startMs + 500L, lrcItems.get(i + 1).startMs);
                    textTracks.add(lrcItems.get(i));
                    added++;
                }
            } else {
                // SRT
                long curStart = -1L, curEnd = -1L;
                StringBuilder sb = new StringBuilder();
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.contains("-->")) {
                        String[] sp = line.split("-->");
                        curStart = parseSrtTime(sp[0].trim());
                        curEnd = parseSrtTime(sp[1].trim());
                    } else if (line.isEmpty()) {
                        if (curStart >= 0 && sb.length() > 0) {
                            TextTrackItem ti = new TextTrackItem();
                            ti.text = sb.toString().trim();
                            ti.startMs = curStart;
                            ti.endMs = Math.max(curStart + 500L, curEnd);
                            textTracks.add(ti);
                            added++;
                        }
                        curStart = -1L;
                        sb.setLength(0);
                    } else if (curStart >= 0) {
                        if (sb.length() > 0) sb.append("\n");
                        sb.append(line);
                    }
                }
                if (curStart >= 0 && sb.length() > 0) {
                    TextTrackItem ti = new TextTrackItem();
                    ti.text = sb.toString().trim();
                    ti.startMs = curStart;
                    ti.endMs = Math.max(curStart + 500L, curEnd);
                    textTracks.add(ti);
                    added++;
                }
            }
        } catch (Exception ignored) {}
        return added;
    }

    private static long parseSrtTime(String s) {
        try {
            String clean = s.replace(',', '.');
            String[] hms = clean.split(":");
            long h = Long.parseLong(hms[0]);
            long m = Long.parseLong(hms[1]);
            double sec = Double.parseDouble(hms[2]);
            return Math.round((h * 3600.0 + m * 60.0 + sec) * 1000.0);
        } catch (Exception e) {
            return 0L;
        }
    }

    public void autoSaveDraft(File draftsDir) {
        if (draftsDir == null) return;
        try {
            if (!draftsDir.exists()) draftsDir.mkdirs();
            JSONObject root = new JSONObject();
            root.put("savedAt", System.currentTimeMillis());
            root.put("aspectRatio", aspectRatio);
            root.put("bgFillMode", bgFillMode);
            root.put("rippleDelete", rippleDelete);
            root.put("magneticSnap", magneticSnap);
            root.put("speedPreset", speedRamp.preset);
            root.put("constantSpeed", speedRamp.constantSpeed);
            root.put("reverse", speedRamp.reverse);
            root.put("pipCount", pipTracks.size());
            root.put("audioCount", audioTracks.size());
            root.put("textCount", textTracks.size());
            JSONArray pArr = new JSONArray();
            for (PipTrackItem p : pipTracks) {
                JSONObject o = new JSONObject();
                o.put("path", p.mediaFile != null ? p.mediaFile.getAbsolutePath() : "");
                o.put("startMs", p.startMs);
                o.put("durationMs", p.durationMs);
                o.put("blendMode", p.blendMode);
                o.put("maskShape", p.maskShape);
                pArr.put(o);
            }
            root.put("pips", pArr);
            File out = new File(draftsDir, "autosave_draft.json");
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    public static String buildSrtContent(List<VideoTimelineController.SubtitleCue> cues) {
        if (cues == null || cues.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cues.size(); i++) {
            VideoTimelineController.SubtitleCue c = cues.get(i);
            sb.append(i + 1).append("\n")
              .append(fmtSrtTimestamp(c.startSec)).append(" --> ").append(fmtSrtTimestamp(c.endSec)).append("\n")
              .append(c.text).append("\n\n");
        }
        return sb.toString();
    }

    private static String fmtSrtTimestamp(double sec) {
        long msTotal = Math.max(0L, Math.round(sec * 1000.0));
        long h = msTotal / 3_600_000L;
        long m = (msTotal % 3_600_000L) / 60_000L;
        long s = (msTotal % 60_000L) / 1000L;
        long ms = msTotal % 1000L;
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", h, m, s, ms);
    }

    public static String buildAssContent(List<VideoTimelineController.SubtitleCue> cues, boolean karaoke) {
        StringBuilder sb = new StringBuilder();
        sb.append("[Script Info]\nScriptType: v4.00+\nPlayResX: 1080\nPlayResY: 1920\n\n");
        sb.append("[V4+ Styles]\nFormat: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding\n");
        sb.append("Style: Default,Noto Sans,54,&H00FFFFFF,&H0000E5FF,&H00000000,&H80000000,-1,0,0,0,100,100,0,0,1,3,1,2,40,40,160,1\n\n");
        sb.append("[Events]\nFormat: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n");
        if (cues != null) {
            for (VideoTimelineController.SubtitleCue c : cues) {
                String txt = c.text.replace("\n", "\\N");
                if (karaoke) {
                    String[] words = txt.split("\\s+");
                    int durCs = Math.max(10, (int) Math.round(((c.endSec - c.startSec) * 100.0) / Math.max(1, words.length)));
                    StringBuilder k = new StringBuilder();
                    for (String w : words) k.append("{\\k").append(durCs).append("}").append(w).append(" ");
                    txt = k.toString().trim();
                }
                sb.append("Dialogue: 0,").append(fmtAssTime(c.startSec)).append(",").append(fmtAssTime(c.endSec))
                  .append(",Default,,0,0,0,,").append(txt).append("\n");
            }
        }
        return sb.toString();
    }

    private static String fmtAssTime(double sec) {
        long csTotal = Math.max(0L, Math.round(sec * 100.0));
        long h = csTotal / 360_000L;
        long m = (csTotal % 360_000L) / 6000L;
        long s = (csTotal % 6000L) / 100L;
        long cs = csTotal % 100L;
        return String.format(Locale.US, "%d:%02d:%02d.%02d", h, m, s, cs);
    }

    public static List<TextTrackItem> parseSrtOrAssContent(String raw, boolean isAss) {
        List<TextTrackItem> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;
        String[] lines = raw.split("\\r?\\n");
        if (isAss) {
            for (String line : lines) {
                if (line.startsWith("Dialogue:")) {
                    String[] parts = line.substring(9).split(",", 10);
                    if (parts.length >= 10) {
                        long st = parseAssTimeMs(parts[1].trim());
                        long en = parseAssTimeMs(parts[2].trim());
                        String txt = parts[9].replaceAll("\\{[^}]*\\}", "").replace("\\N", "\n").trim();
                        if (!txt.isEmpty()) {
                            TextTrackItem ti = new TextTrackItem();
                            ti.startMs = st;
                            ti.endMs = Math.max(st + 400L, en);
                            ti.text = txt;
                            out.add(ti);
                        }
                    }
                }
            }
        } else {
            long curS = -1L, curE = -1L;
            StringBuilder sb = new StringBuilder();
            for (String l : lines) {
                String t = l.trim();
                if (t.contains("-->")) {
                    String[] sp = t.split("-->");
                    curS = parseSrtTime(sp[0].trim());
                    curE = parseSrtTime(sp[1].trim());
                } else if (t.isEmpty()) {
                    if (curS >= 0 && sb.length() > 0) {
                        TextTrackItem ti = new TextTrackItem();
                        ti.startMs = curS;
                        ti.endMs = Math.max(curS + 400L, curE);
                        ti.text = sb.toString().trim();
                        out.add(ti);
                    }
                    curS = -1L;
                    sb.setLength(0);
                } else if (curS >= 0) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(t);
                }
            }
            if (curS >= 0 && sb.length() > 0) {
                TextTrackItem ti = new TextTrackItem();
                ti.startMs = curS;
                ti.endMs = Math.max(curS + 400L, curE);
                ti.text = sb.toString().trim();
                out.add(ti);
            }
        }
        return out;
    }

    private static long parseAssTimeMs(String s) {
        try {
            String[] p = s.split(":");
            long h = Long.parseLong(p[0]);
            long m = Long.parseLong(p[1]);
            double sec = Double.parseDouble(p[2]);
            return Math.round((h * 3600.0 + m * 60.0 + sec) * 1000.0);
        } catch (Exception e) {
            return 0L;
        }
    }

    public static String formatHinglishCaption(String raw) {
        if (raw == null) return "";
        String clean = raw.trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) return "";
        String first = clean.substring(0, 1).toUpperCase(Locale.US) + clean.substring(1);
        if (!first.endsWith(".") && !first.endsWith("!") && !first.endsWith("?")) {
            first = first + "!";
        }
        return first;
    }
}
