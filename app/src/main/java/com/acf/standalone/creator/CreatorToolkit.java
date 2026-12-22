package com.acf.standalone.creator;

import com.acf.standalone.auth.SessionManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class CreatorToolkit {
    public static class ScheduledPost {
        public final String id;
        public final String dateLabel;
        public final String platform;
        public final String topic;
        public final String status;

        public ScheduledPost(String id, String dateLabel, String platform, String topic, String status) {
            this.id = id;
            this.dateLabel = dateLabel;
            this.platform = platform;
            this.topic = topic;
            this.status = status;
        }
    }

    private CreatorToolkit() {}

    public static void schedulePost(SessionManager session, String dateLabel, String platform, String topic) throws Exception {
        if (topic == null || topic.trim().isEmpty()) throw new IllegalArgumentException("Enter topic to schedule.");
        String d = (dateLabel == null || dateLabel.trim().isEmpty()) ? "Tomorrow 7:00 PM" : dateLabel.trim();
        JSONArray arr = new JSONArray(session.getUserPrefs().getString("creator_calendar_v81", "[]"));
        JSONObject item = new JSONObject();
        item.put("id", UUID.randomUUID().toString());
        item.put("date", d);
        item.put("platform", platform != null ? platform : "YouTube Shorts");
        item.put("topic", topic.trim());
        item.put("status", "Scheduled");
        arr.put(item);
        session.getUserPrefs().edit().putString("creator_calendar_v81", arr.toString()).apply();
    }

    public static List<ScheduledPost> listScheduledPosts(SessionManager session) {
        List<ScheduledPost> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(session.getUserPrefs().getString("creator_calendar_v81", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new ScheduledPost(
                        o.optString("id", ""),
                        o.optString("date", ""),
                        o.optString("platform", ""),
                        o.optString("topic", ""),
                        o.optString("status", "Scheduled")
                ));
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static void deleteScheduledPost(SessionManager session, String postId) {
        try {
            JSONArray arr = new JSONArray(session.getUserPrefs().getString("creator_calendar_v81", "[]"));
            JSONArray next = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (!postId.equals(o.optString("id", ""))) next.put(o);
            }
            session.getUserPrefs().edit().putString("creator_calendar_v81", next.toString()).apply();
        } catch (Exception ignored) {}
    }

    public static String generateCreatorPack(String topic, String platform, String tone, String language) {
        String t = (topic != null && !topic.trim().isEmpty()) ? topic.trim() : "Personal Growth & Productivity";
        String plat = (platform != null && !platform.isEmpty()) ? platform : "YouTube Shorts & Reels";
        String tn = (tone != null && !tone.isEmpty()) ? tone : "Engaging";
        boolean hindi = "Hindi / Hinglish".equalsIgnoreCase(language);

        StringBuilder sb = new StringBuilder();
        sb.append("📌 TOPIC: ").append(t).append(" (").append(plat).append(" • ").append(tn).append(")\n\n");

        if (hindi) {
            sb.append("🎯 3 HIGH-RETENTION HOOKS:\n");
            sb.append("1. \"Zyadatar log ").append(t).append(" ke baare mein yeh ek zaroori baat miss kar dete hain...\"\n");
            sb.append("2. \"Agle 30 seconds mein ").append(t).append(" ka practical step-by-step tareeka samajhiye.\"\n");
            sb.append("3. \"Agar aap ").append(t).append(" shuru kar rahe hain, to pehle yeh 3 galtiyan avoid karein.\"\n\n");

            sb.append("🎬 30-SEC SHORT / REEL SCRIPT:\n");
            sb.append("[0-4s | Hook]: Close-up + Bold Title: '").append(t).append(" Guide'\n");
            sb.append("[5-15s | Core Value]: Point 1 & Point 2 ko real example ke saath explain karein.\n");
            sb.append("[16-25s | Action Step]: Ek quick checklist dikhayein jo viewer aaj hi apply kar sake.\n");
            sb.append("[26-30s | CTA]: \"Is video ko save kar lein aur share karein!\"\n\n");
        } else {
            sb.append("🎯 3 HIGH-RETENTION HOOKS:\n");
            sb.append("1. \"Here is the one detail most people overlook about ").append(t).append("...\"\n");
            sb.append("2. \"A practical 30-second breakdown of ").append(t).append(" you can apply today.\"\n");
            sb.append("3. \"Before you start with ").append(t).append(", avoid these 3 common mistakes.\"\n\n");

            sb.append("🎬 30-SEC SHORT / REEL SCRIPT:\n");
            sb.append("[0-4s | Hook]: Direct-to-camera + Title Card: '").append(t).append(" Essentials'\n");
            sb.append("[5-15s | Breakdown]: Walk through the two key principles clearly.\n");
            sb.append("[16-25s | Demo]: Show a real before/after or step-by-step workflow.\n");
            sb.append("[26-30s | CTA]: \"Save this post for reference and follow for more workflows.\"\n\n");
        }

        sb.append("📝 SEO TITLE & TAGS:\n");
        sb.append("Title: ").append(t).append(" — Complete Workflow (2026)\n");
        sb.append("Tags: #nexoraai #contentcreator #youtube #reels #shorts #tutorial");
        return sb.toString();
    }

    public static final class BrandKit {
        public String brandName = "NEXORA Creator";
        public String primaryHex = "#38BDF8";
        public String accentHex = "#7B2FF7";
        public String fontName = "Noto Sans";
        public String watermarkText = "@nexora";

        public String serialize() {
            return String.format(java.util.Locale.US,
                    "{\"brandName\":\"%s\",\"primaryHex\":\"%s\",\"accentHex\":\"%s\",\"fontName\":\"%s\",\"watermarkText\":\"%s\"}",
                    esc(brandName), esc(primaryHex), esc(accentHex), esc(fontName), esc(watermarkText));
        }

        public static BrandKit fromSerialized(String raw) {
            BrandKit bk = new BrandKit();
            if (raw == null || raw.trim().isEmpty()) return bk;
            bk.brandName = extractField(raw, "brandName", bk.brandName);
            bk.primaryHex = extractField(raw, "primaryHex", bk.primaryHex);
            bk.accentHex = extractField(raw, "accentHex", bk.accentHex);
            bk.fontName = extractField(raw, "fontName", bk.fontName);
            bk.watermarkText = extractField(raw, "watermarkText", bk.watermarkText);
            return bk;
        }

        private static String esc(String s) {
            return s == null ? "" : s.replace("\"", "'");
        }

        private static String extractField(String raw, String key, String def) {
            String pat = "\"" + key + "\":\"";
            int i = raw.indexOf(pat);
            if (i < 0) return def;
            int s = i + pat.length();
            int e = raw.indexOf('"', s);
            return e > s ? raw.substring(s, e) : def;
        }
    }

    public static final class ExportTemplate {
        public final String name;
        public final String aspectRatio;
        public final int width;
        public final int height;
        public final int fps;
        public ExportTemplate(String name, String aspectRatio, int width, int height, int fps) {
            this.name = name; this.aspectRatio = aspectRatio; this.width = width; this.height = height; this.fps = fps;
        }
    }

    public static List<ExportTemplate> getPresetTemplates() {
        List<ExportTemplate> list = new ArrayList<>();
        list.add(new ExportTemplate("YouTube 16:9 (1080p 60fps)", "16:9", 1920, 1080, 60));
        list.add(new ExportTemplate("Shorts / Reels 9:16 (1080p 30fps)", "9:16", 1080, 1920, 30));
        list.add(new ExportTemplate("Instagram Feed 4:5 (1080x1350)", "4:5", 1080, 1350, 30));
        return list;
    }
}
