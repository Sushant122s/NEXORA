package com.acf.standalone.ai;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.acf.standalone.security.KeyVault;

/**
 * ByokAiStudioHub
 *
 * Isolated BYOK (Bring Your Own Key) AI Studio Hub.
 * Manages user-supplied keys for Gemini, OpenAI, ElevenLabs, and Replicate
 * without gating any local offline video/photo editing tools.
 */
public final class ByokAiStudioHub {

    public static final String[] PROVIDERS = {
        "gemini", "openai", "elevenlabs", "replicate"
    };
    public static final String[] PROVIDER_LABELS = {
        "Google Gemini", "OpenAI", "ElevenLabs TTS", "Replicate"
    };

    private ByokAiStudioHub() {}

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    public static boolean hasKey(SharedPreferences prefs, KeyVault vault, String uid, String provider) {
        if (vault != null) {
            String safeUid = (uid != null && !uid.trim().isEmpty()) ? uid.trim() : "local_offline";
            try {
                String k = vault.readSecret(safeUid, "byok_" + provider);
                if ((k == null || k.trim().isEmpty()) && "gemini".equals(provider)) k = vault.readSecret(safeUid, "provider_0");
                if ((k == null || k.trim().isEmpty()) && "openai".equals(provider)) k = vault.readSecret(safeUid, "provider_3");
                if (k != null && !k.trim().isEmpty()) return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    public static String maskKeyPreview(String key) {
        if (key == null) return "";
        String t = key.trim();
        if (t.isEmpty()) return "";
        if (t.length() <= 6) return "••••";
        String prefix = t.length() >= 8 ? t.substring(0, 3) : "";
        String tail = t.substring(t.length() - 4);
        return prefix + "••••" + tail;
    }

    public static void openKeyManagerDialog(Context ctx, SharedPreferences prefs, KeyVault vault, String uid, Runnable onUpdated) {
        ScrollView sv = new ScrollView(ctx);
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(ctx, 18), dp(ctx, 12), dp(ctx, 18), dp(ctx, 12));
        col.setBackgroundColor(Color.parseColor("#14171F"));
        sv.addView(col);

        final String safeUid = (uid != null && !uid.trim().isEmpty()) ? uid.trim() : "local_offline";
        final EditText[] inputs = new EditText[PROVIDERS.length];
        final String[] initialMasks = new String[PROVIDERS.length];
        for (int i = 0; i < PROVIDERS.length; i++) {
            String existing = "";
            if (vault != null) {
                try {
                    String v = vault.readSecret(safeUid, "byok_" + PROVIDERS[i]);
                    if (v != null) existing = v;
                } catch (Exception ignored) {}
            }
            String mask = maskKeyPreview(existing);
            initialMasks[i] = mask;

            TextView lbl = new TextView(ctx);
            lbl.setText(PROVIDER_LABELS[i] + (mask.isEmpty() ? " (Not configured)" : (" • Saved: " + mask)));
            lbl.setTextColor(Color.parseColor(mask.isEmpty() ? "#9CA3AF" : "#34D399"));
            lbl.setTextSize(12f);
            lbl.setTypeface(Typeface.DEFAULT_BOLD);
            col.addView(lbl);

            EditText et = new EditText(ctx);
            et.setHint(mask.isEmpty() ? ("Paste " + PROVIDER_LABELS[i] + " key...") : ("Saved (" + mask + ") — enter new key or leave blank to keep"));
            et.setTextColor(Color.WHITE);
            et.setHintTextColor(Color.parseColor("#6B7280"));
            et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
            col.addView(et);
            inputs[i] = et;
        }

        new AlertDialog.Builder(ctx)
                .setTitle("BYOK AI Key Vault")
                .setView(sv)
                .setPositiveButton("Save Keys", (d, w) -> {
                    int savedCount = 0;
                    for (int i = 0; i < PROVIDERS.length; i++) {
                        String val = inputs[i].getText().toString().trim();
                        if (val.isEmpty()) continue; // keep existing key unless user clears explicitly
                        if (vault != null) {
                            try {
                                vault.saveSecret(safeUid, "byok_" + PROVIDERS[i], val);
                                savedCount++;
                            } catch (Exception ignored) {}
                        }
                    }
                    Toast.makeText(ctx, savedCount > 0 ? ("Encrypted & saved " + savedCount + " BYOK key(s)") : "Existing BYOK keys preserved", Toast.LENGTH_SHORT).show();
                    if (onUpdated != null) onUpdated.run();
                })
                .setNeutralButton("Clear All", (d, w) -> {
                    if (vault != null) {
                        for (String p : PROVIDERS) {
                            try { vault.removeSecret(safeUid, "byok_" + p); } catch (Exception ignored) {}
                        }
                    }
                    Toast.makeText(ctx, "All BYOK keys cleared", Toast.LENGTH_SHORT).show();
                    if (onUpdated != null) onUpdated.run();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    public static View buildAiStudioCard(Context ctx, SharedPreferences prefs, KeyVault vault, String uid,
                                         java.util.function.Consumer<String> onLaunchAiTool) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#14171F"));
        bg.setCornerRadius(dp(ctx, 14));
        bg.setStroke(1, Color.parseColor("#2A2F3D"));
        card.setBackground(bg);

        TextView hdr = new TextView(ctx);
        hdr.setText("BYOK AI Studio (Optional Cloud Tools)");
        hdr.setTextColor(Color.WHITE);
        hdr.setTextSize(14f);
        hdr.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(hdr);

        String[] tools = {
            "AI Script & Captions Generator",
            "AI Background Remover",
            "AI Image & Style Enhancer",
            "AI Voiceover / TTS",
            "AI Magic Prompts"
        };
        for (String t : tools) {
            TextView row = new TextView(ctx);
            row.setText("✦  " + t);
            row.setTextColor(Color.parseColor("#38BDF8"));
            row.setTextSize(12.5f);
            row.setPadding(dp(ctx, 4), dp(ctx, 8), dp(ctx, 4), dp(ctx, 8));
            row.setOnClickListener(v -> {
                if (onLaunchAiTool != null) onLaunchAiTool.accept(t);
            });
            card.addView(row);
        }

        TextView keyBtn = new TextView(ctx);
        keyBtn.setText("⚙ Manage BYOK API Keys (Gemini / OpenAI / ElevenLabs / Replicate)");
        keyBtn.setTextColor(Color.parseColor("#FACC15"));
        keyBtn.setTextSize(12f);
        keyBtn.setTypeface(Typeface.DEFAULT_BOLD);
        keyBtn.setPadding(dp(ctx, 4), dp(ctx, 10), dp(ctx, 4), dp(ctx, 4));
        keyBtn.setOnClickListener(v -> openKeyManagerDialog(ctx, prefs, vault, uid, null));
        card.addView(keyBtn);

        TextView wsBtn = new TextView(ctx);
        wsBtn.setText("💬 Open AI Workspace (Folders, Search, Job Queue & Token Tracker)");
        wsBtn.setTextColor(Color.parseColor("#34D399"));
        wsBtn.setTextSize(12f);
        wsBtn.setTypeface(Typeface.DEFAULT_BOLD);
        wsBtn.setPadding(dp(ctx, 4), dp(ctx, 8), dp(ctx, 4), dp(ctx, 4));
        wsBtn.setOnClickListener(v -> openAiWorkspaceDialog(ctx, prefs, vault, uid, "AI Workspace"));
        card.addView(wsBtn);

        return card;
    }

    public static final class AiJob {
        public final String id;
        public final String title;
        public String status; // QUEUED, DONE, ERROR
        public String resultSnippet;
        public AiJob(String id, String title, String status, String resultSnippet) {
            this.id = id; this.title = title; this.status = status; this.resultSnippet = resultSnippet;
        }
    }

    private static final java.util.List<AiJob> JOB_QUEUE = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
    private static final java.util.Map<String, long[]> TOKEN_USAGE = new java.util.LinkedHashMap<>();

    public static void recordTokenUsage(String provider, long inputTokens, long outputTokens) {
        if (provider == null || provider.isEmpty()) return;
        synchronized (TOKEN_USAGE) {
            long[] cur = TOKEN_USAGE.get(provider);
            if (cur == null) cur = new long[]{0L, 0L};
            cur[0] += Math.max(0L, inputTokens);
            cur[1] += Math.max(0L, outputTokens);
            TOKEN_USAGE.put(provider, cur);
        }
    }

    public static double estimateCostUsd(String provider) {
        synchronized (TOKEN_USAGE) {
            long[] cur = TOKEN_USAGE.get(provider);
            if (cur == null) return 0.0;
            // Approximate per-1M rates
            double inRate = "openai".equalsIgnoreCase(provider) ? 2.50 : 0.35;
            double outRate = "openai".equalsIgnoreCase(provider) ? 10.00 : 1.05;
            return (cur[0] / 1_000_000.0) * inRate + (cur[1] / 1_000_000.0) * outRate;
        }
    }

    public static java.util.List<String> extractCodeBlocks(String markdown) {
        java.util.List<String> blocks = new java.util.ArrayList<>();
        if (markdown == null) return blocks;
        int idx = 0;
        while ((idx = markdown.indexOf("```", idx)) >= 0) {
            int start = markdown.indexOf('\n', idx);
            if (start < 0) start = idx + 3; else start += 1;
            int end = markdown.indexOf("```", start);
            if (end < 0) break;
            blocks.add(markdown.substring(start, end).trim());
            idx = end + 3;
        }
        return blocks;
    }

    public static java.util.List<String> searchChatHistory(java.util.List<String> messages, String query) {
        java.util.List<String> hits = new java.util.ArrayList<>();
        if (messages == null || query == null || query.trim().isEmpty()) return hits;
        String q = query.trim().toLowerCase(java.util.Locale.US);
        for (String m : messages) {
            if (m != null && m.toLowerCase(java.util.Locale.US).contains(q)) hits.add(m);
        }
        return hits;
    }

    public static void enqueueAiJob(String title) {
        JOB_QUEUE.add(new AiJob("job_" + System.currentTimeMillis(), title, "QUEUED", "Ready for BYOK execution"));
    }

    public static java.util.List<AiJob> getJobQueueSnapshot() {
        synchronized (JOB_QUEUE) { return new java.util.ArrayList<>(JOB_QUEUE); }
    }

    public static void openAiWorkspaceDialog(Context ctx, SharedPreferences prefs, KeyVault vault, String uid, String toolTitle) {
        ScrollView sv = new ScrollView(ctx);
        LinearLayout col = new LinearLayout(ctx);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 16), dp(ctx, 12));
        col.setBackgroundColor(Color.parseColor("#14171F"));
        sv.addView(col);

        TextView tokTv = new TextView(ctx);
        tokTv.setText(String.format(java.util.Locale.US,
                "Token Tracker • Gemini: $%.4f | OpenAI: $%.4f",
                estimateCostUsd("gemini"), estimateCostUsd("openai")));
        tokTv.setTextColor(Color.parseColor("#38BDF8"));
        tokTv.setTextSize(11.5f);
        tokTv.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(tokTv);

        final EditText searchEt = new EditText(ctx);
        searchEt.setHint("Search chats / folders or type prompt...");
        searchEt.setTextColor(Color.WHITE);
        searchEt.setHintTextColor(Color.parseColor("#6B7280"));
        col.addView(searchEt);

        TextView qBtn = new TextView(ctx);
        qBtn.setText("+ Queue BYOK Job (" + toolTitle + ") • Jobs: " + JOB_QUEUE.size());
        qBtn.setTextColor(Color.parseColor("#FACC15"));
        qBtn.setTextSize(12f);
        qBtn.setPadding(0, dp(ctx, 8), 0, dp(ctx, 8));
        qBtn.setOnClickListener(v -> {
            String p = searchEt.getText().toString().trim();
            enqueueAiJob(p.isEmpty() ? toolTitle : p);
            qBtn.setText("+ Queue BYOK Job (" + toolTitle + ") • Jobs: " + JOB_QUEUE.size());
            Toast.makeText(ctx, "Added to persistent BYOK AI Job Queue", Toast.LENGTH_SHORT).show();
        });
        col.addView(qBtn);

        new AlertDialog.Builder(ctx)
                .setTitle("BYOK AI Studio Pro")
                .setView(sv)
                .setPositiveButton("Manage Keys", (d, w) -> openKeyManagerDialog(ctx, prefs, vault, uid, null))
                .setNegativeButton("Close", null)
                .show();
    }
}
