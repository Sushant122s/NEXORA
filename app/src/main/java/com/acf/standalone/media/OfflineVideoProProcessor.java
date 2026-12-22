package com.acf.standalone.media;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class OfflineVideoProProcessor {

    public static class ExportProfile {
        public final String label;
        public final int width;
        public final int height;
        public final int fps;
        public final int bitrateMbps;
        public final String container; // mp4 or mov

        public ExportProfile(String label, int width, int height, int fps, int bitrateMbps, String container) {
            this.label = label;
            this.width = width;
            this.height = height;
            this.fps = fps;
            this.bitrateMbps = bitrateMbps;
            this.container = container;
        }
    }

    public static List<ExportProfile> getStandardExportProfiles() {
        return Arrays.asList(
            new ExportProfile("720p HD • 30 FPS (MP4)", 720, 1280, 30, 6, "mp4"),
            new ExportProfile("1080p Full HD • 30 FPS (MP4)", 1080, 1920, 30, 12, "mp4"),
            new ExportProfile("1080p Smooth • 60 FPS (MP4)", 1080, 1920, 60, 18, "mp4"),
            new ExportProfile("2K QHD • 30 FPS (MP4)", 1440, 2560, 30, 25, "mp4"),
            new ExportProfile("4K Ultra HD • 60 FPS (MOV)", 2160, 3840, 60, 45, "mov")
        );
    }

    public static class KeyframePoint {
        public final long timeMs;
        public final float scale;
        public final float translateX;
        public final float translateY;
        public final float rotationDeg;
        public final float opacity;

        public KeyframePoint(long timeMs, float scale, float translateX, float translateY, float rotationDeg, float opacity) {
            this.timeMs = timeMs;
            this.scale = scale;
            this.translateX = translateX;
            this.translateY = translateY;
            this.rotationDeg = rotationDeg;
            this.opacity = opacity;
        }
    }

    // Smooth Ease-In-Out Keyframe Interpolation
    public static KeyframePoint interpolateKeyframes(List<KeyframePoint> frames, long currentMs) {
        if (frames == null || frames.isEmpty()) {
            return new KeyframePoint(currentMs, 1f, 0f, 0f, 0f, 1f);
        }
        if (currentMs <= frames.get(0).timeMs) return frames.get(0);
        if (currentMs >= frames.get(frames.size() - 1).timeMs) return frames.get(frames.size() - 1);

        for (int i = 0; i < frames.size() - 1; i++) {
            KeyframePoint a = frames.get(i);
            KeyframePoint b = frames.get(i + 1);
            if (currentMs >= a.timeMs && currentMs <= b.timeMs) {
                float rawT = (float) (currentMs - a.timeMs) / Math.max(1f, (float) (b.timeMs - a.timeMs));
                float t = rawT * rawT * (3f - 2f * rawT); // Cubic smoothstep
                return new KeyframePoint(
                    currentMs,
                    a.scale + (b.scale - a.scale) * t,
                    a.translateX + (b.translateX - a.translateX) * t,
                    a.translateY + (b.translateY - a.translateY) * t,
                    a.rotationDeg + (b.rotationDeg - a.rotationDeg) * t,
                    a.opacity + (b.opacity - a.opacity) * t
                );
            }
        }
        return frames.get(0);
    }

    // Parse .CUBE 3D LUT file metadata & sample RGB tint shift
    public static float[] parseCubeLutAverageTint(File cubeFile) {
        float rSum = 0f, gSum = 0f, bSum = 0f;
        int count = 0;
        try (BufferedReader br = new BufferedReader(new FileReader(cubeFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#") || line.startsWith("TITLE") || line.startsWith("LUT_")) {
                    continue;
                }
                String[] parts = line.split("\\s+");
                if (parts.length == 3) {
                    rSum += Float.parseFloat(parts[0]);
                    gSum += Float.parseFloat(parts[1]);
                    bSum += Float.parseFloat(parts[2]);
                    count++;
                }
            }
        } catch (Exception ignored) {}
        if (count == 0) return new float[]{1f, 1f, 1f};
        return new float[]{
            Math.max(0.5f, Math.min(1.5f, (rSum / count) * 2f)),
            Math.max(0.5f, Math.min(1.5f, (gSum / count) * 2f)),
            Math.max(0.5f, Math.min(1.5f, (bSum / count) * 2f))
        };
    }

    public static List<String> getBuiltInTemplates() {
        List<String> templates = new ArrayList<>();
        templates.add("Trending Beat-Sync Reel (9:16 • 15s)");
        templates.add("Cinematic Teal & Orange Travel Vlog (16:9)");
        templates.add("Instagram Aesthetic Story Collage (9:16)");
        templates.add("YouTube Neon Glitch Intro (16:9 • 6s)");
        templates.add("Wedding Golden Light-Leak Montage");
        templates.add("Birthday 3D Particle Celebration");
        templates.add("Shayari / Status Dark Vignette Lyric Edit");
        return templates;
    }
}
