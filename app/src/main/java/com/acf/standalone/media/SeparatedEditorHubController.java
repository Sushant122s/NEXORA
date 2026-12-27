package com.acf.standalone.media;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.acf.standalone.security.KeyVault;

import java.util.List;
import java.util.Map;

/**
 * NEXORA High-Speed Cached 3-Zone Editor Controller:
 * Zone 1: Photo Studio (100% Free & Offline)
 * Zone 2: Video & Audio Studio (100% Free & Offline)
 * Zone 3: BYOK AI Studio (Requires User API Key in KeyVault)
 */
public class SeparatedEditorHubController {

    public static final class PendingToolCommand {
        public final String featureId;
        public final String paramValue;
        public final long createdAtMs;

        public PendingToolCommand(String featureId, String paramValue, long createdAtMs) {
            this.featureId = featureId != null ? featureId : "";
            this.paramValue = paramValue != null ? paramValue : "";
            this.createdAtMs = createdAtMs;
        }
    }

    private static PendingToolCommand sPendingCommand = null;

    public static void setPendingCommand(String featureId, String paramValue) {
        sPendingCommand = new PendingToolCommand(featureId, paramValue, System.currentTimeMillis());
    }

    public static PendingToolCommand consumePendingCommand(String expectedFeatureId) {
        PendingToolCommand cmd = sPendingCommand;
        if (cmd == null) return null;
        if (expectedFeatureId == null || expectedFeatureId.isEmpty() || expectedFeatureId.equals(cmd.featureId)) {
            sPendingCommand = null;
            return cmd;
        }
        return null;
    }

    public interface StudioActionListener {
        void onOpenPhotoTool(AllInOneEditorCatalog.FeatureSpec feature);
        void onOpenVideoTool(AllInOneEditorCatalog.FeatureSpec feature);
        void onOpenAiTool(AllInOneEditorCatalog.FeatureSpec feature);
        void onNavigateToApiVault();

        default void onOpenPhotoTool(AllInOneEditorCatalog.FeatureSpec feature, String paramValue) {
            onOpenPhotoTool(feature);
        }

        default void onOpenVideoTool(AllInOneEditorCatalog.FeatureSpec feature, String paramValue) {
            onOpenVideoTool(feature);
        }

        default void onOpenAiTool(AllInOneEditorCatalog.FeatureSpec feature, String promptOrPreset) {
            onOpenAiTool(feature);
        }
    }

    public static boolean hasAnyAiApiKey(SharedPreferences globalPrefs, KeyVault vault, String uid) {
        try {
            if (vault != null) {
                String safeUid = (uid != null && !uid.isEmpty()) ? uid : "local_offline";
                String[] slots = {
                    "provider_0", "provider_1", "provider_2", "provider_3", "provider_4",
                    "fal_api_key", "byok_gemini", "byok_openai", "byok_elevenlabs", "byok_replicate",
                    "gemini", "openai", "fal", "replicate", "stability", "elevenlabs", "groq"
                };
                for (String slot : slots) {
                    String sec = vault.readSecret(safeUid, slot);
                    if (sec != null && sec.trim().length() > 8) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    public static View buildSeparatedStudioView(Context ctx, SharedPreferences globalPrefs, KeyVault vault, String uid, StudioActionListener listener) {
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));
        root.setPadding(20, 20, 20, 24);

        TextView header = new TextView(ctx);
        header.setText("ALL-IN-ONE CREATIVE SUITE");
        header.setTextColor(Color.WHITE);
        header.setTextSize(16f);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(header);

        TextView subHeader = new TextView(ctx);
        subHeader.setText("Photo & Video Editors are 100% Free Offline • AI Tools unlock with your own API Key");
        subHeader.setTextColor(Color.parseColor("#8B949E"));
        subHeader.setTextSize(11f);
        subHeader.setPadding(0, 4, 0, 14);
        root.addView(subHeader);

        LinearLayout tabRow = new LinearLayout(ctx);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setWeightSum(3f);

        Button btnPhoto = makeTabButton(ctx, "Photo (Free)", true);
        Button btnVideo = makeTabButton(ctx, "Video (Free)", false);
        Button btnAi = makeTabButton(ctx, "AI (BYOK)", false);

        tabRow.addView(btnPhoto);
        tabRow.addView(btnVideo);
        tabRow.addView(btnAi);
        root.addView(tabRow);

        // Pre-cached FrameLayout for 0ms instant tab switching
        FrameLayout tabContainer = new FrameLayout(ctx);
        tabContainer.setPadding(0, 14, 0, 16);
        root.addView(tabContainer);

        final View[] cachedTabs = new View[3];
        cachedTabs[0] = buildZoneList(ctx, AllInOneEditorCatalog.Zone.FREE_PHOTO_STUDIO,
                AllInOneEditorCatalog.getPhotoStudioFeatures(), globalPrefs, vault, uid, listener);
        tabContainer.addView(cachedTabs[0]);

        Runnable showPhoto = () -> {
            styleTabs(btnPhoto, btnVideo, btnAi, 0);
            switchCachedTab(tabContainer, cachedTabs, 0);
        };

        Runnable showVideo = () -> {
            styleTabs(btnPhoto, btnVideo, btnAi, 1);
            if (cachedTabs[1] == null) {
                cachedTabs[1] = buildZoneList(ctx, AllInOneEditorCatalog.Zone.FREE_VIDEO_AUDIO_STUDIO,
                        AllInOneEditorCatalog.getVideoStudioFeatures(), globalPrefs, vault, uid, listener);
                tabContainer.addView(cachedTabs[1]);
            }
            switchCachedTab(tabContainer, cachedTabs, 1);
        };

        Runnable showAi = () -> {
            styleTabs(btnPhoto, btnVideo, btnAi, 2);
            if (cachedTabs[2] == null) {
                cachedTabs[2] = buildZoneList(ctx, AllInOneEditorCatalog.Zone.BYOK_AI_STUDIO,
                        AllInOneEditorCatalog.getByokAiFeatures(), globalPrefs, vault, uid, listener);
                tabContainer.addView(cachedTabs[2]);
            }
            switchCachedTab(tabContainer, cachedTabs, 2);
        };

        btnPhoto.setOnClickListener(v -> showPhoto.run());
        btnVideo.setOnClickListener(v -> showVideo.run());
        btnAi.setOnClickListener(v -> showAi.run());

        return root;
    }

    private static void switchCachedTab(FrameLayout container, View[] tabs, int activeIdx) {
        for (int i = 0; i < tabs.length; i++) {
            if (tabs[i] != null) {
                tabs[i].setVisibility(i == activeIdx ? View.VISIBLE : View.GONE);
            }
        }
    }

    private static Button makeTabButton(Context ctx, String label, boolean active) {
        Button b = new Button(ctx);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(5, 0, 5, 0);
        b.setLayoutParams(lp);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(12f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(active ? Color.parseColor("#238636") : Color.parseColor("#161B22"));
        return b;
    }

    private static void styleTabs(Button b0, Button b1, Button b2, int selected) {
        b0.setBackgroundColor(selected == 0 ? Color.parseColor("#238636") : Color.parseColor("#161B22"));
        b1.setBackgroundColor(selected == 1 ? Color.parseColor("#1F6FEB") : Color.parseColor("#161B22"));
        b2.setBackgroundColor(selected == 2 ? Color.parseColor("#8957E5") : Color.parseColor("#161B22"));
    }

    private static View buildZoneList(Context ctx, AllInOneEditorCatalog.Zone zone,
                                      List<AllInOneEditorCatalog.FeatureSpec> features,
                                      SharedPreferences globalPrefs, KeyVault vault, String uid,
                                      StudioActionListener listener) {
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);

        TextView banner = new TextView(ctx);
        banner.setPadding(18, 14, 18, 14);
        banner.setTextSize(11.5f);
        if (zone == AllInOneEditorCatalog.Zone.BYOK_AI_STUDIO) {
            boolean connected = hasAnyAiApiKey(globalPrefs, vault, uid);
            banner.setText(connected
                    ? "API Vault: Connected (BYOK Active) — All Cloud AI Tools Unlocked"
                    : "API Vault: No Key Found — Add your own API Key in Profile Vault to unlock AI Tools (Free Editors need no key)");
            banner.setTextColor(connected ? Color.parseColor("#3FB950") : Color.parseColor("#D29922"));
            banner.setBackgroundColor(Color.parseColor("#161B22"));
        } else {
            banner.setText("FREE OFFLINE STUDIO — Works without API key, internet, or credits.");
            banner.setTextColor(Color.parseColor("#58A6FF"));
            banner.setBackgroundColor(Color.parseColor("#161B22"));
        }
        container.addView(banner);

        Map<String, List<AllInOneEditorCatalog.FeatureSpec>> grouped = AllInOneEditorCatalog.groupByCategory(features);
        for (Map.Entry<String, List<AllInOneEditorCatalog.FeatureSpec>> entry : grouped.entrySet()) {
            TextView groupTitle = new TextView(ctx);
            groupTitle.setText(entry.getKey().toUpperCase(java.util.Locale.US));
            groupTitle.setTextColor(Color.parseColor("#8B949E"));
            groupTitle.setTextSize(10.5f);
            groupTitle.setTypeface(Typeface.DEFAULT_BOLD);
            groupTitle.setPadding(4, 20, 4, 6);
            container.addView(groupTitle);

            for (AllInOneEditorCatalog.FeatureSpec spec : entry.getValue()) {
                LinearLayout card = new LinearLayout(ctx);
                card.setOrientation(LinearLayout.HORIZONTAL);
                card.setGravity(Gravity.CENTER_VERTICAL);
                card.setBackgroundColor(Color.parseColor("#161B22"));
                card.setPadding(20, 16, 20, 16);
                LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                cardLp.setMargins(0, 0, 0, 8);
                card.setLayoutParams(cardLp);

                TextView title = new TextView(ctx);
                title.setText(spec.name);
                title.setTextColor(Color.WHITE);
                title.setTextSize(13.5f);
                title.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                card.addView(title);

                TextView badge = new TextView(ctx);
                badge.setText(spec.requiresApiKey ? "BYOK API" : "FREE");
                badge.setTextSize(10f);
                badge.setTypeface(Typeface.DEFAULT_BOLD);
                badge.setTextColor(spec.requiresApiKey ? Color.parseColor("#D2A8FF") : Color.parseColor("#3FB950"));
                card.addView(badge);

                card.setOnClickListener(v -> {
                    if (!spec.requiresApiKey) {
                        FeatureExecutionDialog.show(ctx, spec, new FeatureExecutionDialog.ExecutionResultCallback() {
                            @Override public void onApplyPhotoFeature(String featureId, String paramValue) {
                                setPendingCommand(featureId, paramValue);
                                listener.onOpenPhotoTool(spec, paramValue);
                            }
                            @Override public void onApplyVideoFeature(String featureId, String paramValue) {
                                setPendingCommand(featureId, paramValue);
                                listener.onOpenVideoTool(spec, paramValue);
                            }
                            @Override public void onApplyAiFeature(String featureId, String promptOrPreset) {
                                setPendingCommand(featureId, promptOrPreset);
                                listener.onOpenAiTool(spec, promptOrPreset);
                            }
                        });
                    } else if (hasAnyAiApiKey(globalPrefs, vault, uid)) {
                        FeatureExecutionDialog.show(ctx, spec, new FeatureExecutionDialog.ExecutionResultCallback() {
                            @Override public void onApplyPhotoFeature(String featureId, String paramValue) {}
                            @Override public void onApplyVideoFeature(String featureId, String paramValue) {}
                            @Override public void onApplyAiFeature(String featureId, String promptOrPreset) {
                                listener.onOpenAiTool(spec);
                            }
                        });
                    } else {
                        new AlertDialog.Builder(ctx)
                                .setTitle("API Key Required (BYOK)")
                                .setMessage("'" + spec.name + "' requires your own API key (" + spec.group + ").\n\nAdd your API key in Profile > Key Vault to run AI tools, or use the Free Photo & Video Studios.")
                                .setPositiveButton("Add API Key", (d, w) -> listener.onNavigateToApiVault())
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                });

                container.addView(card);
            }
        }
        return container;
    }
}
