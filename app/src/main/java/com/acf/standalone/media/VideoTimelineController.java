package com.acf.standalone.media;

import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadataRetriever;
import android.speech.RecognizerIntent;

import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.core.AppExecutors;
import com.acf.standalone.core.SafeLog;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public final class VideoTimelineController {
    public enum TransitionType {
        NONE, FADE, DISSOLVE, SLIDE, WIPE, ZOOM
    }

    public static class ClipKeyframe {
        public final long timeOffsetMs;
        public final float scale;
        public final float translateX;
        public final float translateY;
        public final float opacity;
        public final String fxTag;
        public ClipKeyframe(long timeOffsetMs, float scale, float opacity, String fxTag) {
            this(timeOffsetMs, scale, 0f, 0f, opacity, fxTag);
        }
        public ClipKeyframe(long timeOffsetMs, float scale, float translateX, float translateY, float opacity, String fxTag) {
            this.timeOffsetMs = timeOffsetMs;
            this.scale = scale;
            this.translateX = translateX;
            this.translateY = translateY;
            this.opacity = opacity;
            this.fxTag = fxTag;
        }
    }

    public static class TimelineClip {
        public final String id;
        public final File sourceFile;
        public final long sourceDurationMs;
        public long trimStartMs;
        public long trimEndMs;
        public float volume = 1.0f;
        public TransitionType transitionOut = TransitionType.NONE;
        public float transitionDurationSec = 0.5f;
        public float baseZoom = 1.0f;
        public float basePanX = 0f;
        public float basePanY = 0f;
        public float baseRotation = 0f;
        public String inAnimation = "None";
        public String outAnimation = "None";
        public String comboAnimation = "None";
        public float animationDurationSec = 1.0f;
        public String groupId = "";
        public float clipSpeed = 1.0f;
        public final List<ClipKeyframe> keyframes = new ArrayList<>();

        public TimelineClip(File file, long durationMs) {
            this.id = UUID.randomUUID().toString();
            this.sourceFile = file;
            this.sourceDurationMs = Math.max(0L, durationMs);
            this.trimStartMs = 0L;
            this.trimEndMs = this.sourceDurationMs;
        }

        public TimelineClip copy() {
            TimelineClip c = new TimelineClip(this.sourceFile, this.sourceDurationMs);
            c.trimStartMs = this.trimStartMs;
            c.trimEndMs = this.trimEndMs;
            c.volume = this.volume;
            c.transitionOut = this.transitionOut;
            c.transitionDurationSec = this.transitionDurationSec;
            c.baseZoom = this.baseZoom;
            c.basePanX = this.basePanX;
            c.basePanY = this.basePanY;
            c.baseRotation = this.baseRotation;
            c.inAnimation = this.inAnimation;
            c.outAnimation = this.outAnimation;
            c.comboAnimation = this.comboAnimation;
            c.animationDurationSec = this.animationDurationSec;
            c.groupId = this.groupId;
            c.clipSpeed = this.clipSpeed;
            c.keyframes.addAll(this.keyframes);
            return c;
        }

        public long effectiveDurationMs() {
            if (trimEndMs > trimStartMs) return trimEndMs - trimStartMs;
            return sourceDurationMs;
        }
    }

    public static class SubtitleCue {
        public final String id;
        public String text;
        public double startSec;
        public double endSec;
        public int fontSizeSp = 18;
        public String textColor = "white";
        public String position = "bottom";

        public SubtitleCue(String text, double startSec, double endSec) {
            this.id = UUID.randomUUID().toString();
            this.text = text;
            this.startSec = Math.max(0.0, startSec);
            this.endSec = Math.max(this.startSec + 0.5, endSec);
        }

        public SubtitleCue copy() {
            SubtitleCue c = new SubtitleCue(this.text, this.startSec, this.endSec);
            c.fontSizeSp = this.fontSizeSp;
            c.textColor = this.textColor;
            c.position = this.position;
            return c;
        }
    }

    private static class ProjectSnapshot {
        final List<TimelineClip> clips;
        final List<SubtitleCue> subtitles;
        ProjectSnapshot(List<TimelineClip> c, List<SubtitleCue> s) {
            this.clips = c;
            this.subtitles = s;
        }
    }

    public interface ExportListener {
        void onProgress(String status);
        void onSuccess(File outputFile);
        void onError(String error);
    }

    private final Context appContext;
    private final SessionManager session;
    private final List<TimelineClip> clips = new ArrayList<>();
    private final List<SubtitleCue> subtitles = new ArrayList<>();
    private final List<Long> beatMarkers = new ArrayList<>();
    private String activeEffectName = "None";
    private long effectStartMs = 0L;
    private long effectEndMs = 0L;
    private final Deque<ProjectSnapshot> undoHistory = new ArrayDeque<>();
    private final Deque<ProjectSnapshot> redoHistory = new ArrayDeque<>();
    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final AtomicBoolean exporting = new AtomicBoolean(false);

    private int selectedIndex = -1;
    private long playheadMs = 0L;
    private volatile Process runningProcess = null;

    public VideoTimelineController(Context ctx, SessionManager session) {
        this.appContext = ctx.getApplicationContext();
        this.session = session;
        this.session.addCleanupHook(this::resetState);
    }

    public synchronized void resetState() {
        cancelExport();
        clips.clear();
        subtitles.clear();
        undoHistory.clear();
        redoHistory.clear();
        selectedIndex = -1;
        playheadMs = 0L;
    }

    private synchronized ProjectSnapshot captureSnapshot() {
        List<TimelineClip> cSnap = new ArrayList<>();
        for (TimelineClip c : clips) cSnap.add(c.copy());
        List<SubtitleCue> sSnap = new ArrayList<>();
        for (SubtitleCue s : subtitles) sSnap.add(s.copy());
        return new ProjectSnapshot(cSnap, sSnap);
    }

    private synchronized void snapshotUndo() {
        if (undoHistory.size() >= 20) undoHistory.removeFirst();
        undoHistory.addLast(captureSnapshot());
        redoHistory.clear();
    }

    public synchronized boolean canUndo() { return !undoHistory.isEmpty(); }
    public synchronized boolean canRedo() { return !redoHistory.isEmpty(); }

    public synchronized boolean undo() {
        if (undoHistory.isEmpty()) return false;
        redoHistory.addLast(captureSnapshot());
        ProjectSnapshot prev = undoHistory.removeLast();
        clips.clear();
        clips.addAll(prev.clips);
        subtitles.clear();
        subtitles.addAll(prev.subtitles);
        selectedIndex = clips.isEmpty() ? -1 : Math.min(selectedIndex, clips.size() - 1);
        playheadMs = Math.min(playheadMs, getTotalDurationMs());
        return true;
    }

    public synchronized boolean redo() {
        if (redoHistory.isEmpty()) return false;
        undoHistory.addLast(captureSnapshot());
        ProjectSnapshot next = redoHistory.removeLast();
        clips.clear();
        clips.addAll(next.clips);
        subtitles.clear();
        subtitles.addAll(next.subtitles);
        selectedIndex = clips.isEmpty() ? -1 : Math.min(selectedIndex, clips.size() - 1);
        playheadMs = Math.min(playheadMs, getTotalDurationMs());
        return true;
    }

    // BUG-27 Fix: Persistent Project Save & Restore (project.json)
    public synchronized File saveProjectToJson(String projectName) throws Exception {
        String safeName = (projectName == null || projectName.trim().isEmpty())
                ? ("Project_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()))
                : projectName.trim().replaceAll("[^a-zA-Z0-9_-]", "_");
        JSONObject root = new JSONObject();
        root.put("version", "9.0");
        root.put("schemaVersion", 2);
        root.put("name", safeName);
        root.put("savedAt", System.currentTimeMillis());
        root.put("aspectRatio", ProNleProjectModel.INSTANCE.aspectRatio);
        root.put("bgFillMode", ProNleProjectModel.INSTANCE.bgFillMode);
        root.put("activeEffect", ProNleEffectState.activeEffect);
        root.put("effectIntensity", ProNleEffectState.intensity);
        root.put("effectSpeed", ProNleEffectState.speed);
        root.put("effectStartMs", ProNleEffectState.effectStartMs);
        root.put("effectEndMs", ProNleEffectState.effectEndMs);
        root.put("speedPreset", ProNleProjectModel.INSTANCE.speedRamp.preset);
        root.put("constantSpeed", ProNleProjectModel.INSTANCE.speedRamp.constantSpeed);
        root.put("reverse", ProNleProjectModel.INSTANCE.speedRamp.reverse);
        root.put("gradeExposure", ProNleColorGradingSuite.ACTIVE_GRADE.exposure);
        root.put("gradeContrast", ProNleColorGradingSuite.ACTIVE_GRADE.contrast);
        root.put("gradeSaturation", ProNleColorGradingSuite.ACTIVE_GRADE.saturation);
        root.put("gradeTemp", ProNleColorGradingSuite.ACTIVE_GRADE.temp);
        root.put("gradeLutPath", ProNleColorGradingSuite.ACTIVE_GRADE.lutPath);

        JSONArray clipArr = new JSONArray();
        for (TimelineClip c : clips) {
            JSONObject co = new JSONObject();
            co.put("path", c.sourceFile.getAbsolutePath());
            co.put("durationMs", c.sourceDurationMs);
            co.put("trimStartMs", c.trimStartMs);
            co.put("trimEndMs", c.trimEndMs);
            co.put("volume", c.volume);
            co.put("transition", c.transitionOut.name());
            co.put("inAnim", c.inAnimation);
            co.put("outAnim", c.outAnimation);
            co.put("comboAnim", c.comboAnimation);
            co.put("animDur", c.animationDurationSec);
            co.put("groupId", c.groupId);
            co.put("clipSpeed", c.clipSpeed);
            co.put("baseZoom", c.baseZoom);
            co.put("basePanX", c.basePanX);
            co.put("basePanY", c.basePanY);
            co.put("baseRotation", c.baseRotation);
            JSONArray kfArr = new JSONArray();
            for (ClipKeyframe kf : c.keyframes) {
                JSONObject ko = new JSONObject();
                ko.put("t", kf.timeOffsetMs);
                ko.put("s", kf.scale);
                ko.put("tx", kf.translateX);
                ko.put("ty", kf.translateY);
                ko.put("o", kf.opacity);
                kfArr.put(ko);
            }
            co.put("keyframes", kfArr);
            clipArr.put(co);
        }
        root.put("clips", clipArr);

        JSONArray subArr = new JSONArray();
        for (SubtitleCue s : subtitles) {
            JSONObject so = new JSONObject();
            so.put("text", s.text);
            so.put("startSec", s.startSec);
            so.put("endSec", s.endSec);
            so.put("position", s.position);
            so.put("color", s.textColor);
            subArr.put(so);
        }
        root.put("subtitles", subArr);
        JSONArray beatArr = new JSONArray();
        for (Long bm : beatMarkers) beatArr.put(bm);
        root.put("beatMarkers", beatArr);

        // Export settings
        JSONObject expObj = new JSONObject();
        expObj.put("resolutionHeight", ProNleProjectModel.INSTANCE.exportSettings.resolutionHeight);
        expObj.put("fps", ProNleProjectModel.INSTANCE.exportSettings.fps);
        expObj.put("bitrateMbps", ProNleProjectModel.INSTANCE.exportSettings.bitrateMbps);
        expObj.put("codec", ProNleProjectModel.INSTANCE.exportSettings.codec);
        expObj.put("format", ProNleProjectModel.INSTANCE.exportSettings.format);
        root.put("exportSettings", expObj);

        // PIP tracks
        JSONArray pipArr = new JSONArray();
        for (ProNleProjectModel.PipTrackItem p : ProNleProjectModel.INSTANCE.pipTracks) {
            if (p == null) continue;
            JSONObject po = new JSONObject();
            po.put("mediaPath", p.mediaFile != null ? p.mediaFile.getAbsolutePath() : "");
            po.put("isVideo", p.isVideo);
            po.put("xNorm", p.xNorm);
            po.put("yNorm", p.yNorm);
            po.put("scale", p.scale);
            po.put("rotation", p.rotation);
            po.put("opacity", p.opacity);
            po.put("startMs", p.startMs);
            po.put("durationMs", p.durationMs);
            po.put("blendMode", p.blendMode);
            po.put("maskShape", p.maskShape);
            po.put("maskInvert", p.maskInvert);
            po.put("hidden", p.hidden);
            pipArr.put(po);
        }
        root.put("pipTracks", pipArr);

        // Multi-track audio
        JSONArray audArr = new JSONArray();
        for (ProNleProjectModel.AudioTrackItem a : ProNleProjectModel.INSTANCE.audioTracks) {
            if (a == null) continue;
            JSONObject ao = new JSONObject();
            ao.put("label", a.label != null ? a.label : "Audio");
            ao.put("filePath", a.audioFile != null ? a.audioFile.getAbsolutePath() : "");
            ao.put("startMs", a.startMs);
            ao.put("durationMs", a.durationMs);
            ao.put("volume", a.volume);
            ao.put("muted", a.muted);
            ao.put("pan", a.pan);
            ao.put("fadeInSec", a.fadeInSec);
            ao.put("fadeOutSec", a.fadeOutSec);
            audArr.put(ao);
        }
        root.put("audioTracks", audArr);

        File projectsDir = session.getUserDirectory("projects");
        if (!projectsDir.exists()) projectsDir.mkdirs();
        File out = new File(projectsDir, safeName + ".json");
        File tmp = new File(projectsDir, safeName + ".json.tmp");
        File bak = new File(projectsDir, safeName + ".json.bak");
        String jsonStr = root.toString(2);
        new JSONObject(jsonStr); // validate JSON
        try (FileOutputStream fos = new FileOutputStream(tmp)) {
            fos.write(jsonStr.getBytes(StandardCharsets.UTF_8));
            fos.getFD().sync();
        }
        if (out.exists()) {
            if (bak.exists()) bak.delete();
            out.renameTo(bak);
        }
        if (!tmp.renameTo(out)) {
            try (FileOutputStream fos = new FileOutputStream(out)) {
                fos.write(jsonStr.getBytes(StandardCharsets.UTF_8));
            }
            tmp.delete();
        }
        return out;
    }

    public synchronized int loadLatestProject() throws Exception {
        File projDir = session.getUserDirectory("projects");
        File[] files = projDir.listFiles((d, name) -> name.endsWith(".json"));
        if (files == null || files.length == 0) throw new IllegalStateException("No saved projects found.");
        File latest = files[0];
        for (File f : files) {
            if (f.lastModified() > latest.lastModified()) latest = f;
        }
        return loadProjectFromJson(latest);
    }

    private final List<String> lastMissingMediaPaths = new ArrayList<>();

    public synchronized List<String> getLastMissingMediaPaths() {
        return new ArrayList<>(lastMissingMediaPaths);
    }

    public synchronized int loadProjectFromJson(File selectedFile) throws Exception {
        if (selectedFile == null || !selectedFile.exists() || selectedFile.length() == 0L) {
            throw new IllegalStateException("Selected draft file is missing or empty.");
        }
        byte[] rawBytes;
        try (FileInputStream fis = new FileInputStream(selectedFile)) {
            rawBytes = new byte[(int) selectedFile.length()];
            int read = fis.read(rawBytes);
            if (read <= 0) throw new IllegalStateException("Draft file is unreadable.");
        }
        // Parse & validate BEFORE mutating current project state
        JSONObject root = new JSONObject(new String(rawBytes, StandardCharsets.UTF_8));
        List<TimelineClip> parsedClips = new ArrayList<>();
        List<SubtitleCue> parsedSubs = new ArrayList<>();
        List<String> missingPaths = new ArrayList<>();

        JSONArray clipArr = root.optJSONArray("clips");
        if (clipArr != null) {
            for (int i = 0; i < clipArr.length(); i++) {
                JSONObject co = clipArr.getJSONObject(i);
                String path = co.optString("path", "");
                File src = new File(path);
                if (!src.exists()) {
                    missingPaths.add(path);
                    continue;
                }
                TimelineClip tc = new TimelineClip(src, co.optLong("durationMs", 1000L));
                tc.trimStartMs = co.optLong("trimStartMs", 0L);
                tc.trimEndMs = co.optLong("trimEndMs", tc.sourceDurationMs);
                tc.volume = (float) co.optDouble("volume", 1.0);
                try { tc.transitionOut = TransitionType.valueOf(co.optString("transition", "NONE")); } catch (Exception e) { com.acf.standalone.core.SafeLog.error("VideoTimelineController", "bad transition", e); }
                tc.inAnimation = co.optString("inAnim", "None");
                tc.outAnimation = co.optString("outAnim", "None");
                tc.comboAnimation = co.optString("comboAnim", "None");
                tc.animationDurationSec = (float) co.optDouble("animDur", 1.0);
                tc.groupId = co.optString("groupId", "");
                tc.clipSpeed = (float) co.optDouble("clipSpeed", 1.0);
                tc.baseZoom = (float) co.optDouble("baseZoom", 1.0);
                tc.basePanX = (float) co.optDouble("basePanX", 0.0);
                tc.basePanY = (float) co.optDouble("basePanY", 0.0);
                tc.baseRotation = (float) co.optDouble("baseRotation", 0.0);
                JSONArray kfArr = co.optJSONArray("keyframes");
                if (kfArr != null) {
                    for (int k = 0; k < kfArr.length(); k++) {
                        JSONObject ko = kfArr.optJSONObject(k);
                        if (ko != null) {
                            tc.keyframes.add(new ClipKeyframe(
                                    ko.optLong("t", 0L),
                                    (float) ko.optDouble("s", 1.0),
                                    (float) ko.optDouble("tx", 0.0),
                                    (float) ko.optDouble("ty", 0.0),
                                    (float) ko.optDouble("o", 1.0),
                                    "Ease"
                            ));
                        }
                    }
                }
                parsedClips.add(tc);
            }
        }
        JSONArray subArr = root.optJSONArray("subtitles");
        if (subArr != null) {
            for (int i = 0; i < subArr.length(); i++) {
                JSONObject so = subArr.getJSONObject(i);
                SubtitleCue sc = new SubtitleCue(so.getString("text"), so.getDouble("startSec"), so.getDouble("endSec"));
                sc.position = so.optString("position", "bottom");
                sc.textColor = so.optString("color", "white");
                parsedSubs.add(sc);
            }
        }
        if (!missingPaths.isEmpty() && parsedClips.isEmpty() && clipArr != null && clipArr.length() > 0) {
            lastMissingMediaPaths.clear();
            lastMissingMediaPaths.addAll(missingPaths);
            throw new IllegalStateException("All media files referenced by this draft (" + missingPaths.size() + ") were moved or deleted.");
        }

        snapshotUndo();
        clips.clear();
        clips.addAll(parsedClips);
        subtitles.clear();
        subtitles.addAll(parsedSubs);
        lastMissingMediaPaths.clear();
        lastMissingMediaPaths.addAll(missingPaths);

        // Restore v2 project-level state if present (backward-compatible with v1 / 8.1)
        if (root.has("aspectRatio")) ProNleProjectModel.INSTANCE.aspectRatio = root.optString("aspectRatio", "9:16");
        if (root.has("bgFillMode")) ProNleProjectModel.INSTANCE.bgFillMode = root.optString("bgFillMode", "Black");
        if (root.has("activeEffect")) {
            ProNleEffectState.setActiveEffect(root.optString("activeEffect", ProNleEffectState.EFFECT_NONE));
            ProNleEffectState.intensity = (float) root.optDouble("effectIntensity", 60.0);
            ProNleEffectState.speed = (float) root.optDouble("effectSpeed", 1.0);
            ProNleEffectState.effectStartMs = root.optLong("effectStartMs", 0L);
            ProNleEffectState.effectEndMs = root.optLong("effectEndMs", 3000L);
        }
        if (root.has("constantSpeed")) {
            ProNleProjectModel.INSTANCE.speedRamp.preset = root.optString("speedPreset", "Normal");
            ProNleProjectModel.INSTANCE.speedRamp.constantSpeed = (float) root.optDouble("constantSpeed", 1.0);
            ProNleProjectModel.INSTANCE.speedRamp.reverse = root.optBoolean("reverse", false);
        }
        if (root.has("gradeExposure")) {
            ProNleColorGradingSuite.ACTIVE_GRADE.exposure = (float) root.optDouble("gradeExposure", 0.0);
            ProNleColorGradingSuite.ACTIVE_GRADE.contrast = (float) root.optDouble("gradeContrast", 0.0);
            ProNleColorGradingSuite.ACTIVE_GRADE.saturation = (float) root.optDouble("gradeSaturation", 0.0);
            ProNleColorGradingSuite.ACTIVE_GRADE.temp = (float) root.optDouble("gradeTemp", 0.0);
            ProNleColorGradingSuite.ACTIVE_GRADE.lutPath = root.optString("gradeLutPath", "");
            ProNleColorGradingSuite.syncToLiveVisualKit();
        }
        JSONObject expObj = root.optJSONObject("exportSettings");
        if (expObj != null) {
            ProNleProjectModel.INSTANCE.exportSettings.resolutionHeight = expObj.optInt("resolutionHeight", 1080);
            ProNleProjectModel.INSTANCE.exportSettings.fps = expObj.optInt("fps", 30);
            ProNleProjectModel.INSTANCE.exportSettings.bitrateMbps = expObj.optInt("bitrateMbps", 18);
            ProNleProjectModel.INSTANCE.exportSettings.codec = expObj.optString("codec", "H.264");
            ProNleProjectModel.INSTANCE.exportSettings.format = expObj.optString("format", "MP4");
        }
        JSONArray pipArr = root.optJSONArray("pipTracks");
        if (pipArr != null) {
            ProNleProjectModel.INSTANCE.pipTracks.clear();
            for (int i = 0; i < pipArr.length(); i++) {
                JSONObject po = pipArr.optJSONObject(i);
                if (po == null) continue;
                String mp = po.optString("mediaPath", "");
                ProNleProjectModel.PipTrackItem p = new ProNleProjectModel.PipTrackItem();
                p.mediaFile = mp.isEmpty() ? null : new File(mp);
                p.isVideo = po.optBoolean("isVideo", false);
                p.startMs = po.optLong("startMs", 0L);
                p.durationMs = po.optLong("durationMs", 4000L);
                p.xNorm = (float) po.optDouble("xNorm", 0.5);
                p.yNorm = (float) po.optDouble("yNorm", 0.5);
                p.scale = (float) po.optDouble("scale", 0.45);
                p.rotation = (float) po.optDouble("rotation", 0.0);
                p.opacity = (float) po.optDouble("opacity", 1.0);
                p.blendMode = po.optString("blendMode", "Normal");
                p.maskShape = po.optString("maskShape", "None");
                p.maskInvert = po.optBoolean("maskInvert", false);
                p.hidden = po.optBoolean("hidden", false);
                ProNleProjectModel.INSTANCE.pipTracks.add(p);
            }
        }
        JSONArray audArr = root.optJSONArray("audioTracks");
        if (audArr != null) {
            ProNleProjectModel.INSTANCE.audioTracks.clear();
            for (int i = 0; i < audArr.length(); i++) {
                JSONObject ao = audArr.optJSONObject(i);
                if (ao == null) continue;
                String fp = ao.optString("filePath", "");
                ProNleProjectModel.AudioTrackItem a = new ProNleProjectModel.AudioTrackItem();
                a.label = ao.optString("label", "Audio");
                a.audioFile = fp.isEmpty() ? null : new File(fp);
                a.startMs = ao.optLong("startMs", 0L);
                a.durationMs = ao.optLong("durationMs", 10000L);
                a.volume = (float) ao.optDouble("volume", 1.0);
                a.muted = ao.optBoolean("muted", false);
                a.pan = (float) ao.optDouble("pan", 0.0);
                a.fadeInSec = (float) ao.optDouble("fadeInSec", 0.0);
                a.fadeOutSec = (float) ao.optDouble("fadeOutSec", 0.0);
                ProNleProjectModel.INSTANCE.audioTracks.add(a);
            }
        }

        JSONArray bmArr = root.optJSONArray("beatMarkers");
        if (bmArr != null) {
            beatMarkers.clear();
            for (int bi = 0; bi < bmArr.length(); bi++) beatMarkers.add(bmArr.optLong(bi, 0L));
        }
        selectedIndex = clips.isEmpty() ? -1 : 0;
        playheadMs = 0L;
        return clips.size();
    }

    public TimelineClip addClip(File file) throws Exception {
        if (file == null || !file.exists() || file.length() == 0) {
            throw new IllegalArgumentException("Invalid or missing video file.");
        }
        MediaMetadataRetriever mmr = new MediaMetadataRetriever();
        long durMs = 0L;
        try {
            mmr.setDataSource(file.getAbsolutePath());
            String d = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            if (d != null) durMs = Long.parseLong(d);
        } finally {
            try { mmr.release(); } catch (Exception ignored) {}
        }
        snapshotUndo();
        TimelineClip clip = new TimelineClip(file, durMs);
        synchronized (this) {
            clips.add(clip);
            selectedIndex = clips.size() - 1;
        }
        return clip;
    }

    public synchronized List<TimelineClip> getClips() { return new ArrayList<>(clips); }
    public synchronized int getSelectedIndex() { return selectedIndex; }
    public synchronized void selectClip(int idx) { if (idx >= 0 && idx < clips.size()) selectedIndex = idx; }
    public synchronized long getPlayheadMs() { return playheadMs; }
    public synchronized void seekPlayheadMs(long ms) { playheadMs = Math.max(0L, Math.min(ms, getTotalDurationMs())); }

    public synchronized long getTotalDurationMs() {
        long total = 0L;
        for (TimelineClip c : clips) total += c.effectiveDurationMs();
        return total;
    }

    public synchronized boolean moveClipLeft(int idx) {
        if (idx <= 0 || idx >= clips.size()) return false;
        snapshotUndo();
        Collections.swap(clips, idx, idx - 1);
        selectedIndex = idx - 1;
        return true;
    }


    // Move selected clip to the far right end of the timeline so it sits on the right side of the timeline
    public synchronized boolean moveClipToRightEnd(int idx) {
        if (idx < 0 || idx >= clips.size() - 1) return false;
        snapshotUndo();
        TimelineClip target = clips.remove(idx);
        clips.add(target);
        selectedIndex = clips.size() - 1;
        return true;
    }

    public synchronized boolean moveClipRight(int idx) {
        if (idx < 0 || idx >= clips.size() - 1) return false;
        snapshotUndo();
        Collections.swap(clips, idx, idx + 1);
        selectedIndex = idx + 1;
        return true;
    }

    public synchronized boolean duplicateClip(int idx) {
        if (idx < 0 || idx >= clips.size()) return false;
        snapshotUndo();
        clips.add(idx + 1, ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null).copy());
        selectedIndex = idx + 1;
        return true;
    }

    public synchronized boolean deleteClip(int idx) {
        if (idx < 0 || idx >= clips.size()) return false;
        snapshotUndo();
        clips.remove(idx);
        selectedIndex = clips.isEmpty() ? -1 : Math.min(idx, clips.size() - 1);
        return true;
    }


    // FREE SMART AUTO-CLIPPER: Split any long clip into equal N-second chunks (e.g. 5s, 10s, 15s)
    public synchronized int autoSplitClipBySeconds(int idx, int chunkSec) {
        if (idx < 0 || idx >= clips.size() || chunkSec < 1) return 0;
        TimelineClip target = ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null);
        long totalDur = target.effectiveDurationMs();
        long chunkMs = chunkSec * 1000L;
        if (totalDur <= chunkMs) return 1;

        snapshotUndo();
        List<TimelineClip> generated = new ArrayList<>();
        long cursor = target.trimStartMs;
        long endLimit = target.trimStartMs + totalDur;

        while (cursor < endLimit) {
            long nextEnd = Math.min(endLimit, cursor + chunkMs);
            if (nextEnd - cursor < 400L && !generated.isEmpty()) {
                generated.get(generated.size() - 1).trimEndMs = nextEnd;
                break;
            }
            TimelineClip part = target.copy();
            part.trimStartMs = cursor;
            part.trimEndMs = nextEnd;
            generated.add(part);
            cursor = nextEnd;
        }

        clips.remove(idx);
        clips.addAll(idx, generated);
        selectedIndex = idx;
        return generated.size();
    }

    public synchronized void toggleMuteAllClips(boolean mute) {
        snapshotUndo();
        for (TimelineClip c : clips) {
            c.volume = mute ? 0f : 1.0f;
        }
    }


    public synchronized int addKeyframeAtPlayhead(int idx, float scale, float opacity, String fxTag) {
        if (idx < 0 || idx >= clips.size()) return 0;
        snapshotUndo();
        TimelineClip c = ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null);
        long cursor = 0L;
        for (int i = 0; i < idx; i++) cursor += ((clips != null && i >= 0 && i < clips.size()) ? clips.get(i) : null).effectiveDurationMs();
        long relMs = Math.max(0L, Math.min(c.effectiveDurationMs(), playheadMs - cursor));
        c.keyframes.add(new ClipKeyframe(relMs, scale, opacity, fxTag != null ? fxTag : "Ease"));
        return c.keyframes.size();
    }

    public synchronized int getKeyframeCount(int idx) {
        if (idx < 0 || idx >= clips.size()) return 0;
        return ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null).keyframes.size();
    }

    public synchronized boolean splitClipAtPlayhead(int idx) {
        if (clips.isEmpty()) return false;
        // Find whichever clip actually lies under playheadMs first
        int targetIdx = -1;
        long targetClipStart = 0L;
        long acc = 0L;
        for (int i = 0; i < clips.size(); i++) {
            long dur = Math.max(1L, ((clips != null && i >= 0 && i < clips.size()) ? clips.get(i) : null).effectiveDurationMs());
            if (playheadMs >= acc && playheadMs <= acc + dur) {
                targetIdx = i;
                targetClipStart = acc;
                break;
            }
            acc += dur;
        }
        if (targetIdx < 0) {
            if (idx < 0 || idx >= clips.size()) return false;
            targetIdx = idx;
            targetClipStart = 0L;
            for (int i = 0; i < targetIdx; i++) targetClipStart += ((clips != null && i >= 0 && i < clips.size()) ? clips.get(i) : null).effectiveDurationMs();
        }

        TimelineClip orig = ((clips != null && targetIdx >= 0 && targetIdx < clips.size()) ? clips.get(targetIdx) : null);
        long effDur = orig.effectiveDurationMs();
        long relMs = playheadMs - targetClipStart;
        if (effDur < 200L || relMs < 80L || relMs > effDur - 80L) {
            return false;
        }

        snapshotUndo();
        long splitSourceMs = orig.trimStartMs + relMs;
        TimelineClip left = orig.copy();
        left.trimEndMs = splitSourceMs;
        left.transitionOut = TransitionType.NONE;
        left.outAnimation = "None";
        left.keyframes.clear();
        for (ClipKeyframe kf : orig.keyframes) {
            if (kf.timeOffsetMs <= relMs) left.keyframes.add(kf);
        }

        TimelineClip right = orig.copy();
        right.trimStartMs = splitSourceMs;
        right.inAnimation = "None";
        right.keyframes.clear();
        for (ClipKeyframe kf : orig.keyframes) {
            if (kf.timeOffsetMs > relMs) {
                right.keyframes.add(new ClipKeyframe(kf.timeOffsetMs - relMs, kf.scale, kf.translateX, kf.translateY, kf.opacity, kf.fxTag));
            }
        }

        clips.set(targetIdx, left);
        clips.add(targetIdx + 1, right);
        selectedIndex = targetIdx + 1;
        return true;
    }

    public synchronized void setClipVolume(int idx, float vol) {
        if (idx < 0 || idx >= clips.size()) return;
        snapshotUndo();
        ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null).volume = Math.max(0f, Math.min(2f, vol));
    }

    public synchronized void setClipTransitionOut(int idx, TransitionType type) {
        if (idx < 0 || idx >= clips.size()) return;
        snapshotUndo();
        ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null).transitionOut = type != null ? type : TransitionType.NONE;
    }

    public synchronized void addSubtitle(String text, double startSec, double endSec, String position, String color) {
        if (text == null || text.trim().isEmpty()) throw new IllegalArgumentException("Subtitle text cannot be empty.");
        if (startSec < 0 || endSec <= startSec) throw new IllegalArgumentException("Subtitle end time must be greater than start time.");
        snapshotUndo();
        SubtitleCue cue = new SubtitleCue(text.trim(), startSec, endSec);
        cue.position = position != null ? position : "bottom";
        cue.textColor = color != null ? color : "white";
        subtitles.add(cue);
    }

    public synchronized List<SubtitleCue> getSubtitles() { return new ArrayList<>(subtitles); }
    public synchronized void removeSubtitle(int idx) {
        if (idx >= 0 && idx < subtitles.size()) {
            snapshotUndo();
            subtitles.remove(idx);
        }
    }

    public boolean isSpeechRecognitionAvailable() {
        try {
            Intent speechIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            return appContext.getPackageManager().queryIntentActivities(speechIntent, 0).size() > 0;
        } catch (Exception e) {
            return false;
        }
    }

    private static void destroyProcessCompat(Process p) {
        if (p == null) return;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            p.destroyForcibly();
        } else {
            p.destroy();
        }
    }

    private static boolean waitForProcessCompat(Process p, long timeout, java.util.concurrent.TimeUnit unit) throws InterruptedException {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            return p.waitFor(timeout, unit);
        }
        long deadlineMs = System.currentTimeMillis() + unit.toMillis(timeout);
        while (System.currentTimeMillis() < deadlineMs) {
            try {
                p.exitValue();
                return true;
            } catch (IllegalThreadStateException running) {
                Thread.sleep(50L);
            }
        }
        return false;
    }

    public void cancelExport() {
        cancelled.set(true);
        Process p = runningProcess;
        if (p != null) {
            try { destroyProcessCompat(p); } catch (Exception ignored) {}
        }
    }

    public void cancelActiveExport() {
        cancelExport();
    }

    public boolean isExportCancelled() {
        return cancelled.get();
    }

    public static boolean hasSufficientStorage(File dir, long minBytes) {
        try {
            File target = (dir != null && dir.exists()) ? dir : android.os.Environment.getDataDirectory();
            android.os.StatFs sf = new android.os.StatFs(target.getAbsolutePath());
            return sf.getAvailableBytes() >= minBytes;
        } catch (Exception e) {
            return true;
        }
    }

    public static boolean verifyExportedMp4Integrity(File outFile) {
        if (outFile == null || !outFile.exists() || outFile.length() == 0L) return false;
        android.media.MediaExtractor ex = new android.media.MediaExtractor();
        try {
            ex.setDataSource(outFile.getAbsolutePath());
            int count = ex.getTrackCount();
            for (int i = 0; i < count; i++) {
                String mime = ex.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("video/")) return true;
            }
            return count > 0;
        } catch (Exception e) {
            return false;
        } finally {
            try { ex.release(); } catch (Exception ignored) {}
        }
    }

    private final java.util.Set<Integer> multiSelectedIndices = new java.util.HashSet<>();

    public synchronized void toggleMultiSelect(int idx) {
        if (idx < 0 || idx >= clips.size()) return;
        if (!multiSelectedIndices.remove(idx)) multiSelectedIndices.add(idx);
    }

    public synchronized java.util.Set<Integer> getMultiSelectedIndices() {
        return new java.util.HashSet<>(multiSelectedIndices);
    }

    public synchronized int batchDeleteSelected() {
        if (multiSelectedIndices.isEmpty()) return 0;
        snapshotUndo();
        List<Integer> sorted = new ArrayList<>(multiSelectedIndices);
        Collections.sort(sorted, Collections.reverseOrder());
        int removed = 0;
        for (int idx : sorted) {
            if (idx >= 0 && idx < clips.size()) {
                clips.remove(idx);
                removed++;
            }
        }
        multiSelectedIndices.clear();
        selectedIndex = clips.isEmpty() ? -1 : Math.min(selectedIndex, clips.size() - 1);
        return removed;
    }

    public synchronized int batchSetSpeed(float speed) {
        if (multiSelectedIndices.isEmpty()) return 0;
        snapshotUndo();
        float clamped = Math.max(0.1f, Math.min(100.0f, speed));
        int count = 0;
        for (int idx : multiSelectedIndices) {
            if (idx >= 0 && idx < clips.size()) {
                clips.get(idx).clipSpeed = clamped;
                count++;
            }
        }
        return count;
    }

    public synchronized String groupSelectedClips() {
        if (multiSelectedIndices.size() < 2) return "";
        snapshotUndo();
        String gid = "grp_" + UUID.randomUUID().toString().substring(0, 8);
        for (int idx : multiSelectedIndices) {
            if (idx >= 0 && idx < clips.size()) clips.get(idx).groupId = gid;
        }
        return gid;
    }

    public synchronized void ungroupClips(String gid) {
        if (gid == null || gid.isEmpty()) return;
        snapshotUndo();
        for (TimelineClip c : clips) {
            if (gid.equals(c.groupId)) c.groupId = "";
        }
    }

    public void exportTimelineWithTransitionsAndSubtitles(
            File externalAudio,
            boolean replaceAudio,
            double audioSyncOffsetSec,
            int ratioPreset,
            int filterPreset,
            ExportListener listener
    ) {
        if (!session.canVideoEditor()) {
            listener.onError("Video Editor is disabled on your plan.");
            return;
        }
        try {
            if (!hasSufficientStorage(session.getUserDirectory("exports"), 200L * 1024L * 1024L)) {
                listener.onError("Insufficient free storage (< 200 MB). Clean temp files before exporting.");
                return;
            }
        } catch (Exception ignored) {}
        List<TimelineClip> snapshotClips = getClips();
        if (snapshotClips.isEmpty()) {
            listener.onError("Add at least one clip to timeline first.");
            return;
        }

        String ffmpegBin = appContext.getApplicationInfo().nativeLibraryDir + "/libacf_ffmpeg.so";
        if (!new File(ffmpegBin).exists()) {
            listener.onError("Native FFmpeg binary missing.");
            return;
        }

        if (!exporting.compareAndSet(false, true)) {
            listener.onError("An export is already in progress.");
            return;
        }
        cancelled.set(false);
        List<File> tempTrimmedClips = new ArrayList<>();
        File concatListFile = null;
        File tempAssFile = null;
        VideoEditorEngine.EditConfig gCfg = RealEditorStateBinder.SHARED_VIDEO_CFG;
        ProNleProjectModel.ExportSettings expCfg = ProNleProjectModel.INSTANCE.exportSettings;
        if (!"MP4".equalsIgnoreCase(expCfg.format) && !"GIF".equalsIgnoreCase(expCfg.format)) {
            exporting.set(false);
            listener.onError("Unsupported export format: " + expCfg.format);
            return;
        }
        if (!"H.264".equalsIgnoreCase(expCfg.codec) && !"HEVC".equalsIgnoreCase(expCfg.codec)) {
            exporting.set(false);
            listener.onError("Unsupported video codec: " + expCfg.codec);
            return;
        }

        int targetFps = expCfg.fps > 0 ? expCfg.fps : (gCfg.fpsPreset == 1 ? 24 : (gCfg.fpsPreset == 3 ? 60 : 30));
        int[] outDims = computeOutputDimensions(expCfg.resolutionHeight, ProNleProjectModel.INSTANCE.aspectRatio, ratioPreset);
        int outW = outDims[0], outH = outDims[1];

        try {
            // Step 1: Normalize every segment (Resolution, FPS, Pixel Format, Audio 44.1kHz Stereo)
            long runningTimelineMs = 0L;
            for (int i = 0; i < snapshotClips.size(); i++) {
                if (cancelled.get()) throw new IllegalStateException("Export cancelled.");
                TimelineClip c = snapshotClips.get(i);
                long clipStartTlMs = runningTimelineMs;
                long clipEndTlMs = clipStartTlMs + c.effectiveDurationMs();
                runningTimelineMs = clipEndTlMs;
                AppExecutors.main(() -> listener.onProgress("Normalizing clip " + c.sourceFile.getName() + "..."));

                boolean clipHasAudio = hasAudioTrack(c.sourceFile);
                File segOut = new File(session.getUserDirectory("imports"), "seg_" + i + "_" + System.currentTimeMillis() + ".mp4");
                List<String> segCmd = new ArrayList<>();
                segCmd.add(ffmpegBin);
                segCmd.add("-y");
                if (c.trimStartMs > 0) {
                    segCmd.add("-ss");
                    segCmd.add(String.format(Locale.US, "%.3f", c.trimStartMs / 1000.0));
                }
                segCmd.add("-fflags");
                segCmd.add("+genpts");
                segCmd.add("-i");
                segCmd.add(c.sourceFile.getAbsolutePath());
                if (c.trimEndMs > c.trimStartMs) {
                    segCmd.add("-t");
                    segCmd.add(String.format(Locale.US, "%.3f", (c.trimEndMs - c.trimStartMs) / 1000.0));
                }
                if (!clipHasAudio) {
                    segCmd.add("-f"); segCmd.add("lavfi");
                    segCmd.add("-i"); segCmd.add("anullsrc=channel_layout=stereo:sample_rate=44100");
                    segCmd.add("-shortest");
                }

                List<String> vf = new ArrayList<>();
                double durSec = c.effectiveDurationMs() / 1000.0;
                if (c.transitionOut == TransitionType.FADE) {
                    double fadeStart = Math.max(0.0, durSec - c.transitionDurationSec);
                    vf.add(String.format(Locale.US, "fade=t=out:st=%.2f:d=%.2f", fadeStart, c.transitionDurationSec));
                } else if (c.transitionOut == TransitionType.DISSOLVE) {
                    double fadeStart = Math.max(0.0, durSec - 0.75);
                    vf.add("fade=t=in:st=0:d=0.35");
                    vf.add(String.format(Locale.US, "fade=t=out:st=%.2f:d=0.75", fadeStart));
                } else if (c.transitionOut == TransitionType.ZOOM) {
                    vf.add("zoompan=z='min(zoom+0.0015,1.2)':d=1:x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)'");
                } else if (c.transitionOut == TransitionType.SLIDE) {
                    vf.add("crop=iw*0.95:ih*0.95:abs(sin(t*3))*(iw*0.05):0");
                } else if (c.transitionOut == TransitionType.WIPE) {
                    vf.add("crop=iw:ih*(0.7+0.3*cos(t*2)):0:0");
                }

                int w = outW, h = outH;
                vf.add("scale=" + w + ":" + h + ":force_original_aspect_ratio=decrease,pad=" + w + ":" + h + ":(ow-iw)/2:(oh-ih)/2:black");

                int activeFilter = filterPreset != 0 ? filterPreset : gCfg.filterPreset;
                switch (activeFilter) {
                    case 1: vf.add("eq=contrast=1.08:saturation=1.22:brightness=0.03,colorbalance=rs=0.06:bs=-0.05"); break;
                    case 2: vf.add("eq=contrast=1.15:saturation=1.35,colorbalance=bs=0.08:gs=0.03"); break;
                    case 3: vf.add("eq=contrast=1.25:saturation=0.85:brightness=-0.04"); break;
                    case 4: vf.add("hue=s=0,eq=contrast=1.2"); break;
                    case 5: vf.add("eq=saturation=1.4:contrast=1.1"); break;
                    case 6: vf.add("eq=brightness=0.04:saturation=1.25,colorbalance=rs=0.10:gs=0.03:bs=-0.08"); break;
                    default: break;
                }
                if (gCfg.transformPreset == 1) vf.add("hflip");
                else if (gCfg.transformPreset == 2) vf.add("transpose=1");
                if (gCfg.animationPreset == 1) vf.add("fade=t=in:st=0:d=0.6");
                else if (gCfg.animationPreset == 2) vf.add("zoompan=z='min(zoom+0.001,1.15)':d=1:x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)'");
                else if (gCfg.animationPreset == 3) vf.add("crop=iw*0.94:ih*0.94:(iw-ow)/2+(iw*0.025)*sin(t*12):(ih-oh)/2+(ih*0.025)*cos(t*12),scale=" + w + ":" + h);
                if (gCfg.proFxPreset == 1) vf.add("rgbashift=rh=-6:bh=6:rv=2:bv=-2");
                else if (gCfg.proFxPreset == 2) vf.add("edgedetect=low=0.1:high=0.3");
                else if (gCfg.proFxPreset == 3) vf.add("noise=alls=16:allf=t+u,eq=saturation=0.82:contrast=1.18");
                else if (gCfg.proFxPreset == 4) vf.add("drawbox=x=0:y=0:w=iw:h=ih*0.11:color=black@1:t=fill,drawbox=x=0:y=ih*0.89:w=iw:h=ih*0.11:color=black@1:t=fill");
                else if (gCfg.proFxPreset == 5) vf.add("colorkey=0x00FF00:0.28:0.12");

                String proGrade = ProNleColorGradingSuite.buildFfmpegGradeFilter();
                if (!proGrade.isEmpty() && (Math.abs(ProNleColorGradingSuite.ACTIVE_GRADE.exposure) > 1f
                        || Math.abs(ProNleColorGradingSuite.ACTIVE_GRADE.contrast) > 1f
                        || Math.abs(ProNleColorGradingSuite.ACTIVE_GRADE.saturation) > 1f
                        || ProNleColorGradingSuite.ACTIVE_GRADE.vignette > 3f
                        || ProNleColorGradingSuite.ACTIVE_GRADE.sharpen > 5f
                        || ProNleColorGradingSuite.ACTIVE_GRADE.grain > 5f)) {
                    vf.add(proGrade);
                }
                if (ProNleColorGradingSuite.ACTIVE_GRADE.lutPath != null && !ProNleColorGradingSuite.ACTIVE_GRADE.lutPath.isEmpty()) {
                    File lf = new File(ProNleColorGradingSuite.ACTIVE_GRADE.lutPath);
                    if (lf.exists()) {
                        vf.add("lut3d=file='" + lf.getAbsolutePath().replace("'", "\\'") + "'");
                    }
                }
                if (!ProNleProjectModel.INSTANCE.pipTracks.isEmpty()) {
                    String ck = ProNleMaskChromaEngine.buildFfmpegChromaFilter(ProNleProjectModel.INSTANCE.pipTracks.get(0));
                    if (!ck.isEmpty()) vf.add(ck);
                }
                if (ProNleEffectState.hasEffect()) {
                    boolean fxOverlaps = ProNleEffectState.effectEndMs <= ProNleEffectState.effectStartMs
                            || (clipEndTlMs > ProNleEffectState.effectStartMs && clipStartTlMs < ProNleEffectState.effectEndMs);
                    if (fxOverlaps) {
                        String fxFlt = ProEffectsTransitionsCatalog.toFfmpegFilter(
                                ProNleEffectState.activeEffect, ProNleEffectState.intensity / 100f);
                        if (!fxFlt.isEmpty()) vf.add(fxFlt);
                    }
                }
                String kfMotion = buildKeyframeMotionFilter(c, w, h);
                if (!kfMotion.isEmpty()) vf.add(kfMotion);

                double rampSpd = ProNleProjectModel.INSTANCE.speedRamp.constantSpeed;
                double rawSpd = (Math.abs(c.clipSpeed - 1.0f) > 0.01f) ? c.clipSpeed : ((Math.abs(gCfg.speedFactor - 1.0) > 0.01) ? gCfg.speedFactor : rampSpd);
                double spd = Math.max(0.25, Math.min(4.0, rawSpd));
                if (Math.abs(spd - 1.0) > 0.01) {
                    vf.add(String.format(Locale.US, "setpts=%.4f*PTS", 1.0 / spd));
                }
                if (gCfg.reverseVideo || ProNleProjectModel.INSTANCE.speedRamp.reverse) vf.add("reverse");
                if (gCfg.watermarkText != null && !gCfg.watermarkText.trim().isEmpty()) {
                    String safeWm = gCfg.watermarkText.trim().replace(":", "\\:").replace("'", "");
                    vf.add("drawtext=text='" + safeWm + "':fontcolor=white:fontsize=34:box=1:boxcolor=black@0.45:boxborderw=8:x=(w-tw)/2:y=h*0.86");
                }
                vf.add("fps=" + targetFps);
                vf.add("format=yuv420p");

                segCmd.add("-vf");
                segCmd.add(joinComma(vf));

                StringBuilder segAf = new StringBuilder(String.format(Locale.US, "volume=%.2f", c.volume));
                if (Math.abs(spd - 1.0) > 0.01) {
                    if (spd < 0.5) segAf.append(",atempo=0.5,atempo=").append(String.format(Locale.US, "%.2f", spd / 0.5));
                    else if (spd > 2.0) segAf.append(",atempo=2.0,atempo=").append(String.format(Locale.US, "%.2f", spd / 2.0));
                    else segAf.append(",atempo=").append(String.format(Locale.US, "%.2f", spd));
                }
                if (gCfg.audioEqPreset == 1) segAf.append(",highpass=f=100,equalizer=f=3000:t=q:w=1.5:g=4");
                else if (gCfg.audioEqPreset == 2) segAf.append(",equalizer=f=90:t=q:w=1.2:g=6");
                else if (gCfg.audioEqPreset == 3) segAf.append(",highpass=f=110,lowpass=f=11000");
                if (gCfg.voiceFxMode == 1) segAf.append(",asetrate=44100*0.80,aresample=44100");
                else if (gCfg.voiceFxMode == 2) segAf.append(",asetrate=44100*1.30,aresample=44100");
                else if (gCfg.voiceFxMode == 3) segAf.append(",aecho=0.8:0.88:60:0.4");
                else if (ProAudioFxRecorder.activeVoiceFxIdx > 0 || ProAudioFxRecorder.vocalDenoise) {
                    String vfx = ProAudioFxRecorder.toFfmpegVoiceFilter(
                            ProAudioFxRecorder.activeVoiceFxIdx, ProAudioFxRecorder.vocalDenoise);
                    if (!vfx.isEmpty()) segAf.append(",").append(vfx);
                }
                if (gCfg.reverseVideo) segAf.append(",areverse");
                if (gCfg.audioFadeInOut) segAf.append(",afade=t=in:st=0:d=0.6");
                float xfade = ProNleProjectModel.INSTANCE.audioCrossfadeSec;
                if (xfade > 0.05f && snapshotClips.size() > 1 && i < snapshotClips.size() - 1) {
                    segAf.append(String.format(Locale.US, ",afade=t=out:st=%.2f:d=%.2f", Math.max(0.0, durSec - xfade), xfade));
                }
                String masterAf = ProAudioFxRecorder.buildMasteringAudioFilter(
                        ProNleProjectModel.INSTANCE.audioDucking, ProNleProjectModel.INSTANCE.loudnormEnabled);
                if (!masterAf.isEmpty()) segAf.append(",").append(masterAf);
                String eqAf = ProAudioFxRecorder.buildParametricEqFilter(ProNleProjectModel.INSTANCE.eqBands);
                if (!eqAf.isEmpty()) segAf.append(",").append(eqAf);
                String rackAf = ProAudioFxRecorder.buildMasteringRackFilter(
                        ProNleProjectModel.INSTANCE.compressorEnabled,
                        ProNleProjectModel.INSTANCE.limiterEnabled,
                        ProNleProjectModel.INSTANCE.noiseGateEnabled,
                        ProNleProjectModel.INSTANCE.deEsserEnabled);
                if (!rackAf.isEmpty()) segAf.append(",").append(rackAf);

                segCmd.add("-af");
                segCmd.add(segAf.toString());
                segCmd.add("-map"); segCmd.add("0:v:0");
                segCmd.add("-map"); segCmd.add(clipHasAudio ? "0:a:0" : "1:a:0");
                segCmd.add("-c:v");
                segCmd.add("HEVC".equalsIgnoreCase(expCfg.codec) ? "libx265" : "libx264");
                segCmd.add("-preset");
                segCmd.add("ultrafast");
                segCmd.add("-b:v");
                segCmd.add(Math.max(2, expCfg.bitrateMbps) + "M");
                segCmd.add("-pix_fmt");
                segCmd.add("yuv420p");
                segCmd.add("-c:a");
                segCmd.add("aac");
                segCmd.add("-ar");
                segCmd.add("44100");
                segCmd.add("-ac");
                segCmd.add("2");
                segCmd.add(segOut.getAbsolutePath());

                execFfmpeg(segCmd, listener, "Clip " + (i + 1));
                tempTrimmedClips.add(segOut);
            }

            // Step 2: Concat normalized clips
            concatListFile = new File(session.getUserDirectory("imports"), "concat_" + System.currentTimeMillis() + ".txt");
            StringBuilder listContent = new StringBuilder();
            for (File f : tempTrimmedClips) {
                listContent.append("file '").append(f.getAbsolutePath().replace("'", "'\\''")).append("'\n");
            }
            try (FileOutputStream fos = new FileOutputStream(concatListFile)) {
                fos.write(listContent.toString().getBytes(StandardCharsets.UTF_8));
            }

            boolean isGif = "GIF".equalsIgnoreCase(expCfg.format);
            String outName = "NEXORA_V9_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + (isGif ? ".gif" : ".mp4");
            File finalOut = new File(session.getUserDirectory("exports"), outName);

            List<String> finalCmd = new ArrayList<>();
            finalCmd.add(ffmpegBin);
            finalCmd.add("-y");
            finalCmd.add("-fflags");
            finalCmd.add("+genpts");
            finalCmd.add("-f");
            finalCmd.add("concat");
            finalCmd.add("-safe");
            finalCmd.add("0");
            finalCmd.add("-i");
            finalCmd.add(concatListFile.getAbsolutePath());

            if (isGif) {
                finalCmd.add("-filter_complex");
                finalCmd.add("fps=15,scale=480:-1:flags=lanczos,split[s0][s1];[s0]palettegen=stats_mode=diff[p];[s1][p]paletteuse=dither=bayer:bayer_scale=5");
                finalCmd.add("-loop");
                finalCmd.add("0");
                finalCmd.add(finalOut.getAbsolutePath());
                execFfmpeg(finalCmd, listener, "Exporting GIF");
                if (!finalOut.exists() || finalOut.length() == 0L) {
                    throw new IllegalStateException("GIF export failed: output file missing or empty.");
                }
                AppExecutors.main(() -> listener.onSuccess(finalOut));
                return;
            }

            boolean useExtAudio = (externalAudio != null && externalAudio.exists());
            if (useExtAudio) {
                if (audioSyncOffsetSec > 0.0) {
                    finalCmd.add("-itsoffset");
                    finalCmd.add(String.format(Locale.US, "%.2f", audioSyncOffsetSec));
                } else if (audioSyncOffsetSec < 0.0) {
                    // BUG-21 Fix: Negative offset trims start of external audio so it starts earlier
                    finalCmd.add("-ss");
                    finalCmd.add(String.format(Locale.US, "%.2f", Math.abs(audioSyncOffsetSec)));
                }
                finalCmd.add("-i");
                finalCmd.add(externalAudio.getAbsolutePath());
            }

            List<SubtitleCue> cues = getSubtitles();
            List<ProNleProjectModel.PipTrackItem> activePips = new ArrayList<>();
            for (ProNleProjectModel.PipTrackItem p : ProNleProjectModel.INSTANCE.pipTracks) {
                if (p != null && !p.hidden && p.mediaFile != null && p.mediaFile.exists()) {
                    activePips.add(p);
                }
            }
            List<ProNleProjectModel.AudioTrackItem> activeAudioTracks = new ArrayList<>();
            for (ProNleProjectModel.AudioTrackItem a : ProNleProjectModel.INSTANCE.audioTracks) {
                if (a != null && !a.muted && a.audioFile != null && a.audioFile.exists() && a.volume > 0.01f) {
                    activeAudioTracks.add(a);
                }
            }

            int nextInputIdx = useExtAudio ? 2 : 1;
            int pipStartIdx = nextInputIdx;
            for (ProNleProjectModel.PipTrackItem p : activePips) {
                finalCmd.add("-i");
                finalCmd.add(p.mediaFile.getAbsolutePath());
                nextInputIdx++;
            }
            int audioStartIdx = nextInputIdx;
            for (ProNleProjectModel.AudioTrackItem a : activeAudioTracks) {
                finalCmd.add("-i");
                finalCmd.add(a.audioFile.getAbsolutePath());
                nextInputIdx++;
            }

            if (!cues.isEmpty()) {
                boolean anyKaraoke = false;
                for (ProNleProjectModel.TextTrackItem ti : ProNleProjectModel.INSTANCE.textTracks) {
                    if (ti.karaokeHighlight) { anyKaraoke = true; break; }
                }
                tempAssFile = new File(session.getUserDirectory("imports"), "burn_" + System.currentTimeMillis() + ".ass");
                try (FileOutputStream afos = new FileOutputStream(tempAssFile)) {
                    afos.write(ProNleProjectModel.buildAssContent(cues, anyKaraoke).getBytes(StandardCharsets.UTF_8));
                }
            }

            boolean needComplexVideo = !activePips.isEmpty();
            boolean needComplexAudio = (useExtAudio && gCfg.audioMode == 2) || !activeAudioTracks.isEmpty();

            if (needComplexVideo || needComplexAudio) {
                StringBuilder fc = new StringBuilder();
                String videoMap = "0:v:0";
                if (needComplexVideo) {
                    String curV = "[0:v:0]";
                    for (int pi = 0; pi < activePips.size(); pi++) {
                        ProNleProjectModel.PipTrackItem p = activePips.get(pi);
                        int inIdx = pipStartIdx + pi;
                        String scaledTag = "[pip" + pi + "]";
                        boolean lastPip = (pi == activePips.size() - 1);
                        String nextTag = (lastPip && tempAssFile == null) ? "[vout]" : ("[vtmp" + pi + "]");
                        fc.append("[").append(inIdx).append(":v]")
                          .append(buildPipOverlayFilter(p, outW, outH, scaledTag, curV, nextTag));
                        curV = nextTag;
                        if (!lastPip || tempAssFile != null || needComplexAudio) fc.append(";");
                    }
                    if (tempAssFile != null) {
                        fc.append(curV).append("ass='").append(tempAssFile.getAbsolutePath().replace("'", "\\'"))
                          .append("'[vout]");
                        if (needComplexAudio) fc.append(";");
                    }
                    videoMap = "[vout]";
                } else if (tempAssFile != null) {
                    fc.append("[0:v:0]ass='").append(tempAssFile.getAbsolutePath().replace("'", "\\'"))
                      .append("'[vout]");
                    if (needComplexAudio) fc.append(";");
                    videoMap = "[vout]";
                }

                String audioMap = (useExtAudio && replaceAudio) ? "1:a:0" : "0:a?";
                if (needComplexAudio) {
                    List<String> mixTags = new ArrayList<>();
                    if (!(useExtAudio && replaceAudio)) {
                        mixTags.add("[0:a]");
                    }
                    if (useExtAudio && (gCfg.audioMode == 2 || replaceAudio)) {
                        mixTags.add("[1:a]");
                    }
                    for (int ai = 0; ai < activeAudioTracks.size(); ai++) {
                        ProNleProjectModel.AudioTrackItem at = activeAudioTracks.get(ai);
                        int inIdx = audioStartIdx + ai;
                        String atag = "[at" + ai + "]";
                        long delayMs = Math.max(0L, at.startMs);
                        StringBuilder af = new StringBuilder();
                        af.append("[").append(inIdx).append(":a]")
                          .append(String.format(Locale.US, "volume=%.2f", at.volume));
                        if (at.fadeInSec > 0f) {
                            af.append(String.format(Locale.US, ",afade=t=in:st=0:d=%.2f", at.fadeInSec));
                        }
                        if (delayMs > 0) {
                            af.append(",adelay=").append(delayMs).append("|").append(delayMs);
                        }
                        af.append(atag).append(";");
                        fc.append(af);
                        mixTags.add(atag);
                    }
                    for (String mt : mixTags) fc.append(mt);
                    fc.append("amix=inputs=").append(mixTags.size())
                      .append(":duration=first:dropout_transition=2[aout]");
                    audioMap = "[aout]";
                }

                finalCmd.add("-filter_complex");
                finalCmd.add(fc.toString());
                finalCmd.add("-map");
                finalCmd.add(videoMap);
                finalCmd.add("-map");
                finalCmd.add(audioMap);
                if (useExtAudio && replaceAudio && activeAudioTracks.isEmpty()) finalCmd.add("-shortest");
            } else {
                if (tempAssFile != null) {
                    finalCmd.add("-vf");
                    finalCmd.add("ass='" + tempAssFile.getAbsolutePath().replace("'", "\\'") + "'");
                }
                finalCmd.add("-map");
                finalCmd.add("0:v:0");
                finalCmd.add("-map");
                finalCmd.add((useExtAudio && replaceAudio) ? "1:a:0" : "0:a?");
                if (useExtAudio && replaceAudio) finalCmd.add("-shortest");
            }

            finalCmd.add("-r");
            finalCmd.add(String.valueOf(targetFps));
            finalCmd.add("-c:v");
            finalCmd.add("HEVC".equalsIgnoreCase(expCfg.codec) ? "libx265" : "libx264");
            finalCmd.add("-preset");
            finalCmd.add("ultrafast");
            finalCmd.add("-b:v");
            finalCmd.add(Math.max(2, expCfg.bitrateMbps) + "M");
            finalCmd.add("-pix_fmt");
            finalCmd.add("yuv420p");
            finalCmd.add("-c:a");
            finalCmd.add("aac");
            finalCmd.add("-b:a");
            finalCmd.add("192k");
            finalCmd.add(finalOut.getAbsolutePath());

            execFfmpeg(finalCmd, listener, "Final Export (" + targetFps + " FPS)");

            if (!verifyExportedMp4Integrity(finalOut)) {
                throw new IllegalStateException("Export failed: output file missing, empty, or corrupt.");
            }
            AppExecutors.main(() -> listener.onSuccess(finalOut));
        } catch (Exception e) {
            SafeLog.error("VideoTimelineController", "Export failed", e);
            String m = cancelled.get() ? "Export cancelled." : (e.getMessage() != null ? e.getMessage() : "Video export failed");
            AppExecutors.main(() -> listener.onError(m));
        } finally {
            exporting.set(false);
            for (File f : tempTrimmedClips) {
                try { f.delete(); } catch (Exception ignored) {}
            }
            if (concatListFile != null) {
                try { concatListFile.delete(); } catch (Exception ignored) {}
            }
            if (tempAssFile != null) {
                try { tempAssFile.delete(); } catch (Exception ignored) {}
            }
        }
    }

    private void execFfmpeg(List<String> cmd, ExportListener listener, String phase) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.environment().put("LD_LIBRARY_PATH", appContext.getApplicationInfo().nativeLibraryDir);
        pb.redirectErrorStream(true);
        Process proc = pb.start();
        runningProcess = proc;

        StringBuilder logTail = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (cancelled.get()) {
                    destroyProcessCompat(proc);
                    break;
                }
                if (logTail.length() > 2000) logTail.delete(0, 1000);
                logTail.append(line).append("\n");
                if (line.contains("out_time_ms=")) {
                    int i = line.indexOf("out_time_ms=") + 12;
                    String num = line.substring(i).trim().split("\\s+")[0];
                    try {
                        long ms = Long.parseLong(num) / 1000L;
                        AppExecutors.main(() -> listener.onProgress(phase + String.format(Locale.US, " (%.1fs)...", ms / 1000.0)));
                    } catch (Exception ignored) {}
                } else if (line.contains("time=")) {
                    int i = line.indexOf("time=");
                    String tStr = line.substring(i, Math.min(line.length(), i + 16));
                    AppExecutors.main(() -> listener.onProgress(phase + " (" + tStr + ")..."));
                }
            }
        }
        boolean finished = waitForProcessCompat(proc, 10L, java.util.concurrent.TimeUnit.MINUTES);
        if (!finished) {
            destroyProcessCompat(proc);
            runningProcess = null;
            throw new IllegalStateException("FFmpeg timed out after 10 minutes.");
        }
        int exit = proc.exitValue();
        runningProcess = null;
        if (cancelled.get()) throw new IllegalStateException("Export cancelled by user.");
        if (exit != 0) {
            String err = logTail.length() > 180 ? logTail.substring(logTail.length() - 180) : logTail.toString();
            throw new IllegalStateException("FFmpeg code " + exit + ": " + err.trim());
        }
    }

    public static int[] computeOutputDimensions(int resHeight, String aspectRatio, int legacyRatioPreset) {
        int baseH = resHeight > 0 ? resHeight : (legacyRatioPreset == 1 || legacyRatioPreset == 2 ? 2160 : 1080);
        String ar = (aspectRatio != null && !aspectRatio.isEmpty()) ? aspectRatio
                : (legacyRatioPreset == 2 || legacyRatioPreset == 4 ? "16:9"
                : (legacyRatioPreset == 5 ? "1:1"
                : (legacyRatioPreset == 7 ? "3:4" : "9:16")));
        int w, h;
        if ("16:9".equals(ar)) {
            h = baseH;
            w = Math.round(h * (16f / 9f));
        } else if ("1:1".equals(ar)) {
            w = baseH; h = baseH;
        } else if ("4:5".equals(ar)) {
            w = baseH; h = Math.round(w * 1.25f);
        } else if ("3:4".equals(ar)) {
            w = baseH; h = Math.round(w * (4f / 3f));
        } else if ("2.39:1".equals(ar)) {
            h = baseH; w = Math.round(h * 2.39f);
        } else {
            w = baseH;
            h = Math.round(w * (16f / 9f));
        }
        w = Math.max(2, (w / 2) * 2);
        h = Math.max(2, (h / 2) * 2);
        return new int[]{w, h};
    }

    public static boolean hasAudioTrack(File mediaFile) {
        if (mediaFile == null || !mediaFile.exists()) return false;
        android.media.MediaExtractor ex = new android.media.MediaExtractor();
        try {
            ex.setDataSource(mediaFile.getAbsolutePath());
            for (int i = 0; i < ex.getTrackCount(); i++) {
                String mime = ex.getTrackFormat(i).getString(android.media.MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) return true;
            }
        } catch (Exception ignored) {
        } finally {
            try { ex.release(); } catch (Exception ignored) {}
        }
        return false;
    }

    public static String buildKeyframeMotionFilter(TimelineClip clip, int outW, int outH) {
        if (clip == null) return "";
        long dur = Math.max(500L, clip.effectiveDurationMs());
        float[] startTr = evaluateClipTransform(clip, 0L);
        float[] endTr = evaluateClipTransform(clip, dur);
        float maxZoom = Math.max(startTr[0], endTr[0]);
        float avgRot = (startTr[3] + endTr[3]) * 0.5f;
        StringBuilder sb = new StringBuilder();
        if (maxZoom > 1.02f || Math.abs(startTr[0] - endTr[0]) > 0.02f) {
            float z0 = Math.max(1.0f, Math.min(3.5f, startTr[0]));
            float z1 = Math.max(1.0f, Math.min(3.5f, endTr[0]));
            double durSec = dur / 1000.0;
            sb.append(String.format(Locale.US,
                    "crop=iw/(%.3f+(%.3f)*min(1\\,t/%.2f)):ih/(%.3f+(%.3f)*min(1\\,t/%.2f)),scale=%d:%d",
                    z0, (z1 - z0), durSec, z0, (z1 - z0), durSec, outW, outH));
        }
        if (Math.abs(avgRot) > 0.5f) {
            if (sb.length() > 0) sb.append(",");
            sb.append(String.format(Locale.US, "rotate=%.4f:fillcolor=black", Math.toRadians(avgRot)));
        }
        return sb.toString();
    }

    public static String buildPipOverlayFilter(ProNleProjectModel.PipTrackItem pip, int mainW, int mainH,
                                               String scaledTag, String baseTag, String outTag) {
        if (pip == null) return "";
        int pw = Math.max(64, Math.round(mainW * Math.max(0.15f, Math.min(1.0f, pip.scale))));
        int px = Math.max(0, Math.round(pip.xNorm * mainW - pw * 0.5f));
        int py = Math.max(0, Math.round(pip.yNorm * mainH - (pw * 0.5f)));
        double st = Math.max(0.0, pip.startMs / 1000.0);
        double en = Math.max(st + 0.5, (pip.startMs + pip.durationMs) / 1000.0);
        String maskFlt = ProNleMaskChromaEngine.buildFfmpegShapeMaskFilter(pip);
        String ckFlt = ProNleMaskChromaEngine.buildFfmpegChromaFilter(pip);
        StringBuilder pre = new StringBuilder();
        pre.append(String.format(Locale.US, "scale=%d:-2", pw));
        if (!ckFlt.isEmpty()) pre.append(",").append(ckFlt);
        if (!maskFlt.isEmpty()) pre.append(",").append(maskFlt);
        return String.format(Locale.US,
                "%s%s;%s%soverlay=%d:%d:enable='between(t,%.2f,%.2f)'%s",
                pre.toString(), scaledTag, baseTag, scaledTag, px, py, st, en, outTag);
    }

    private String joinComma(List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(items.get(i));
        }
        return sb.toString();
    }

    public synchronized int addOrUpdateKeyframeAtPlayhead(int idx, float scale, float tx, float ty, float opacity, String fxTag) {
        if (idx < 0 || idx >= clips.size()) return 0;
        TimelineClip c = ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null);
        long clipStart = 0L;
        for (int i = 0; i < idx; i++) clipStart += ((clips != null && i >= 0 && i < clips.size()) ? clips.get(i) : null).effectiveDurationMs();
        long relMs = Math.max(0L, Math.min(c.effectiveDurationMs(), playheadMs - clipStart));
        int existingIdx = -1;
        for (int i = 0; i < c.keyframes.size(); i++) {
            if (Math.abs(c.keyframes.get(i).timeOffsetMs - relMs) <= 500L) {
                existingIdx = i;
                break;
            }
        }
        ClipKeyframe kf = new ClipKeyframe(relMs, scale, tx, ty, opacity, fxTag != null ? fxTag : "Ease");
        if (existingIdx >= 0) {
            c.keyframes.set(existingIdx, kf);
        } else {
            snapshotUndo();
            c.keyframes.add(kf);
            java.util.Collections.sort(c.keyframes, (a, b) -> Long.compare(a.timeOffsetMs, b.timeOffsetMs));
        }
        return c.keyframes.size();
    }

    public synchronized void trimClipEdges(int idx, long newStartMs, long newEndMs) {
        if (idx < 0 || idx >= clips.size()) return;
        TimelineClip c = ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null);
        long maxDur = Math.max(500L, c.sourceDurationMs);
        long s = Math.max(0L, Math.min(newStartMs, maxDur - 400L));
        long e = Math.max(s + 400L, Math.min(newEndMs, maxDur));
        if (s != c.trimStartMs || e != c.trimEndMs) {
            snapshotUndo();
            c.trimStartMs = s;
            c.trimEndMs = e;
        }
    }

    public synchronized void setClipAnimation(int idx, String mode, String animName, float durationSec) {
        if (idx < 0 || idx >= clips.size()) return;
        snapshotUndo();
        TimelineClip c = ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null);
        String name = (animName == null || animName.trim().isEmpty()) ? "None" : animName.trim();
        if ("Out".equalsIgnoreCase(mode)) c.outAnimation = name;
        else if ("Combo".equalsIgnoreCase(mode)) c.comboAnimation = name;
        else c.inAnimation = name;
        c.animationDurationSec = Math.max(0.2f, Math.min(15.0f, durationSec));
    }

    public static float[] evaluateClipTransform(TimelineClip clip, long relMs) {
        if (clip == null) return new float[]{1.0f, 0f, 0f, 0f, 1.0f};
        float scale = clip.baseZoom, tx = clip.basePanX, ty = clip.basePanY, rot = clip.baseRotation, alpha = 1.0f;

        if (!clip.keyframes.isEmpty()) {
            List<ClipKeyframe> kfs = clip.keyframes;
            if (relMs <= kfs.get(0).timeOffsetMs) {
                ClipKeyframe k = kfs.get(0);
                scale = k.scale; tx = k.translateX; ty = k.translateY; alpha = k.opacity;
            } else if (relMs >= kfs.get(kfs.size() - 1).timeOffsetMs) {
                ClipKeyframe k = kfs.get(kfs.size() - 1);
                scale = k.scale; tx = k.translateX; ty = k.translateY; alpha = k.opacity;
            } else {
                for (int i = 0; i < kfs.size() - 1; i++) {
                    ClipKeyframe a = kfs.get(i);
                    ClipKeyframe b = kfs.get(i + 1);
                    if (relMs >= a.timeOffsetMs && relMs <= b.timeOffsetMs) {
                        float raw = (float) (relMs - a.timeOffsetMs) / Math.max(1f, (float) (b.timeOffsetMs - a.timeOffsetMs));
                        float t = raw * raw * (3f - 2f * raw);
                        scale = a.scale + (b.scale - a.scale) * t;
                        tx = a.translateX + (b.translateX - a.translateX) * t;
                        ty = a.translateY + (b.translateY - a.translateY) * t;
                        alpha = a.opacity + (b.opacity - a.opacity) * t;
                        break;
                    }
                }
            }
        }

        long animDurMs = Math.max(200L, (long) (clip.animationDurationSec * 1000f));
        long clipDurMs = Math.max(500L, clip.effectiveDurationMs());
        String activeAnim = !"None".equals(clip.inAnimation) ? clip.inAnimation
                : (!"None".equals(clip.comboAnimation) ? clip.comboAnimation
                : (!"None".equals(clip.outAnimation) ? clip.outAnimation : "None"));

        if (!"None".equals(activeAnim)) {
            boolean isOut = "None".equals(clip.inAnimation) && "None".equals(clip.comboAnimation) && !"None".equals(clip.outAnimation);
            long windowPos = isOut ? (clipDurMs - relMs) : relMs;
            if (windowPos >= 0 && windowPos <= animDurMs) {
                float p = Math.max(0f, Math.min(1f, (float) windowPos / animDurMs));
                if ("Shake Away".equals(activeAnim)) {
                    float damp = 1f - p;
                    scale *= (1f + 0.16f * damp * (float) Math.abs(Math.sin(p * 22f)));
                    tx += 24f * damp * (float) Math.sin(p * 34f);
                    ty += 16f * damp * (float) Math.cos(p * 28f);
                    rot += 4.5f * damp * (float) Math.sin(p * 30f);
                } else if ("Zoom In".equals(activeAnim)) {
                    scale *= (0.65f + 0.35f * p);
                } else if ("Fade In".equals(activeAnim)) {
                    alpha *= p;
                } else if ("Slide & Flip".equals(activeAnim)) {
                    tx += (1f - p) * 260f;
                    rot += (1f - p) * 14f;
                } else if ("Swing".equals(activeAnim)) {
                    rot += (1f - p) * 16f * (float) Math.sin(p * 12f);
                } else if ("Focus".equals(activeAnim)) {
                    scale *= (1.35f - 0.35f * p);
                    alpha *= (0.4f + 0.6f * p);
                } else if ("Unfold".equals(activeAnim)) {
                    scale *= (0.3f + 0.7f * p);
                } else if ("Chroma Wave".equals(activeAnim) || "Glowing Carousel".equals(activeAnim)) {
                    scale *= (1f + 0.12f * (float) Math.sin(p * Math.PI));
                    rot += 8f * (float) Math.sin(p * Math.PI * 2f);
                }
            }
        }
        return new float[]{scale, tx, ty, rot, alpha};
    }


    public synchronized boolean removeKeyframeNearPlayhead(int idx) {
        if (idx < 0 || idx >= clips.size()) return false;
        TimelineClip c = ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null);
        long clipStart = 0L;
        for (int i = 0; i < idx; i++) clipStart += ((clips != null && i >= 0 && i < clips.size()) ? clips.get(i) : null).effectiveDurationMs();
        long relMs = Math.max(0L, Math.min(c.effectiveDurationMs(), playheadMs - clipStart));
        for (int i = 0; i < c.keyframes.size(); i++) {
            if (Math.abs(c.keyframes.get(i).timeOffsetMs - relMs) <= 450L) {
                snapshotUndo();
                c.keyframes.remove(i);
                return true;
            }
        }
        return false;
    }

    public synchronized long jumpToNextKeyframeMs(int idx) {
        if (idx < 0 || idx >= clips.size()) return -1L;
        TimelineClip c = ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null);
        if (c.keyframes.isEmpty()) return -1L;
        long clipStart = 0L;
        for (int i = 0; i < idx; i++) clipStart += ((clips != null && i >= 0 && i < clips.size()) ? clips.get(i) : null).effectiveDurationMs();
        long relMs = Math.max(0L, playheadMs - clipStart);
        for (ClipKeyframe kf : c.keyframes) {
            if (kf.timeOffsetMs > relMs + 120L) {
                long target = clipStart + kf.timeOffsetMs;
                seekPlayheadMs(target);
                return target;
            }
        }
        long firstTarget = clipStart + c.keyframes.get(0).timeOffsetMs;
        seekPlayheadMs(firstTarget);
        return firstTarget;
    }


    public synchronized void setClipBaseFraming(int idx, float zoom, float panX, float panY, float rotDeg) {
        if (idx < 0 || idx >= clips.size()) return;
        TimelineClip c = ((clips != null && idx >= 0 && idx < clips.size()) ? clips.get(idx) : null);
        c.baseZoom = Math.max(0.35f, Math.min(4.0f, zoom));
        c.basePanX = Math.max(-500f, Math.min(500f, panX));
        c.basePanY = Math.max(-500f, Math.min(500f, panY));
        c.baseRotation = rotDeg;
    }

    public synchronized List<Long> getBeatMarkers() {
        return new ArrayList<>(beatMarkers);
    }

    public synchronized int addBeatAtPlayhead() {
        for (Long b : beatMarkers) {
            if (Math.abs(b - playheadMs) <= 220L) return beatMarkers.size();
        }
        beatMarkers.add(playheadMs);
        java.util.Collections.sort(beatMarkers);
        return beatMarkers.size();
    }

    public synchronized boolean removeBeatNearPlayhead() {
        for (int i = 0; i < beatMarkers.size(); i++) {
            if (Math.abs(beatMarkers.get(i) - playheadMs) <= 450L) {
                beatMarkers.remove(i);
                return true;
            }
        }
        return false;
    }

    public synchronized int autoGenerateBeats(long intervalMs) {
        beatMarkers.clear();
        long total = getTotalDurationMs();
        long step = Math.max(250L, intervalMs);
        for (long t = step; t < total; t += step) {
            beatMarkers.add(t);
        }
        return beatMarkers.size();
    }

    public synchronized void clearBeatMarkers() {
        beatMarkers.clear();
    }


    public synchronized void setActiveTimelineEffect(String fxName, long startMs, long endMs) {
        this.activeEffectName = (fxName == null || fxName.trim().isEmpty()) ? "None" : fxName.trim();
        this.effectStartMs = Math.max(0L, startMs);
        this.effectEndMs = Math.max(this.effectStartMs + 500L, endMs);
    }

    public synchronized String getActiveEffectName() { return activeEffectName; }
    public synchronized long getEffectStartMs() { return effectStartMs; }
    public synchronized long getEffectEndMs() { return effectEndMs; }

    public synchronized boolean isBeatNearPlayhead(long toleranceMs) {
        for (Long b : beatMarkers) {
            if (Math.abs(b - playheadMs) <= toleranceMs) return true;
        }
        return false;
    }

    public synchronized int autoGenerateBeatsFromAudio(java.io.File audioFile, int intensityPercent) {
        beatMarkers.clear();
        long total = Math.max(2000L, getTotalDurationMs());
        // Intensity 0 (Light -> ~1.6s spacing) to 100 (Intense -> ~0.45s spacing)
        long minGapMs = Math.max(380L, Math.round(1650L - (intensityPercent * 12L)));

        if (audioFile != null && audioFile.exists() && audioFile.length() > 128) {
            try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(audioFile, "r")) {
                long len = raf.length();
                long start = Math.min(44L, len / 4);
                int bins = (int) Math.max(20, Math.min(300, total / 150L));
                long step = Math.max(16L, (len - start) / bins);
                float[] energy = new float[bins];
                byte[] buf = new byte[256];
                float avgAll = 0f;
                for (int i = 0; i < bins; i++) {
                    long pos = start + (i * step);
                    if (pos >= len) break;
                    raf.seek(pos);
                    int r = raf.read(buf, 0, (int) Math.min(buf.length, len - pos));
                    long acc = 0;
                    for (int j = 0; j + 1 < r; j += 2) {
                        short s = (short) ((buf[j] & 0xff) | (buf[j + 1] << 8));
                        acc += Math.abs((int) s);
                    }
                    energy[i] = r > 1 ? (acc / (r / 2f)) : 0f;
                    avgAll += energy[i];
                }
                avgAll /= Math.max(1, bins);
                float threshold = avgAll * (1.35f - (intensityPercent / 100f) * 0.45f);
                long lastBeat = -minGapMs;
                for (int i = 1; i < bins - 1; i++) {
                    long tMs = (i * total) / bins;
                    if (energy[i] >= threshold && energy[i] >= energy[i - 1] && (tMs - lastBeat) >= minGapMs) {
                        beatMarkers.add(tMs);
                        lastBeat = tMs;
                    }
                }
            } catch (Exception ignored) {}
        }

        if (beatMarkers.isEmpty()) {
            for (long t = minGapMs; t < total; t += minGapMs) {
                beatMarkers.add(t);
            }
        }
        return beatMarkers.size();
    }


    public synchronized boolean splitClipAtPlayheadMs(long atMs) {
        if (clips == null || clips.isEmpty()) return false;
        long acc = 0L;
        for (int i = 0; i < clips.size(); i++) {
            TimelineClip c = clips.get(i);
            long eff = Math.max(200L, c.effectiveDurationMs());
            if (atMs >= acc && atMs <= acc + eff) {
                long prevPh = playheadMs;
                playheadMs = Math.max(0L, atMs);
                boolean ok = splitClipAtPlayhead(i);
                if (!ok) playheadMs = prevPh;
                return ok;
            }
            acc += eff;
        }
        return false;
    }

}
