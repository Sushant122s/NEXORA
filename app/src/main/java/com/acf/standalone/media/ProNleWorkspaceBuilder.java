package com.acf.standalone.media;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TextureView;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.acf.standalone.core.AppExecutors;
import com.acf.standalone.security.KeyVault;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ProNleWorkspaceBuilder {

    public interface StudioDockCallback {
        default void onPhotoUpdated() {}
        default void onVideoUpdated() {}
        default void onLiveVideoSpeedChanged(float speed) {}
        default void onLiveClipVolumeChanged(float volume) {}
        default void onRenderVideoNow() {}
        default void onAttachAudio() {}
        default void onAttachSpecificAudio(File audioFile) {}
        default void onRemoveAudioTrack() {}
        default void onExtractAudio() {}
        default void onGrabFrame() {}
        default void onAutoSplitSeconds(int seconds) {}
        default void onSplitAtPlayhead() {}
        default void onTrimClip(int clipIdx, long newStartMs, long newEndMs) {}
        default void onApplyClipAnimation(String mode, String animName, float durationSec) {}
        default void onMoveClipLeft() {}
        default void onMoveClipRight() {}
        default void onAddKeyframe() {}
        default void onAddAnotherClip() {}
        default void onReplaceSelectedClip() {}
        default void onDuplicateSelectedClip() {}
        default void onDeleteSelectedClip() {}
        default void onToggleMuteAll() {}
        default void onApplyTransition(String transitionName) {}
        default void onApplyTransitionToAll(String transitionName) {}
        default void onAddSubtitleText(String text) {}
        default void onOpenAiByok(String toolTitle) {}
        default void onNavigateToApiVault() {}
        default void onOpenVoiceStudio() {}
        default void onApplyPhotoText(String text) {}
        default void onTimelineScrubMs(long targetMs) {}
        default void onTimelineZoomChanged(float newZoom) {}
        default void onAspectRatioChanged(String ratioLabel) {}
        default void onLiveEffectChanged(String fxName) {}
        default void onRemoveTimelineEffect() {}
        default void onStyleLiveText(int color, boolean hasBgBox, float sizeSp) {}
        default void onAddBeatMarker() {}
        default void onRemoveBeatMarker() {}
        default void onAutoGenerateBeats(int intensityPercent) {}
        default void onClearBeatMarkers() {}
        default void onFreezeFrameRequested() {}
        default void onReverseClipRequested() {}
        default void onToggleSafeZone() {}
        default void onOpenTrackControls() {}
        default void onTransformAction(String action) {}
    }

    private static MediaPlayer audioPreviewMp = null;
    public static final int PX_PER_SEC = 54;
    public static float TIMELINE_ZOOM = 1.0f;
    public static File ACTIVE_AUDIO_FILE = null;
    public static List<Long> ACTIVE_BEAT_MARKERS = new ArrayList<>();
    public static String ACTIVE_LIVE_EFFECT = "None";
    public static String ACTIVE_EFFECT_CATEGORY = "Trending";
    public static String ACTIVE_LAST_TRANSITION = "FADE";
    public static boolean IS_EFFECT_SELECTED = false;
    public static float ACTIVE_FX_INTENSITY = 0.75f;
    public static float ACTIVE_FX_SPEED = 1.0f;
    public static volatile long ACTIVE_FX_DURATION_MS = 3000L;
    public static long ACTIVE_TOTAL_MS = 10000L;
    public static long ACTIVE_PLAYHEAD_MS = 0L;

    private static final Map<String, List<String[]>> EFFECT_CATALOG = new LinkedHashMap<>();
    static {
        EFFECT_CATALOG.put("Trending", Arrays.asList(
                new String[]{"⊘", "None"},
                new String[]{"📳", "Shake"},
                new String[]{"⚡", "Black Flash 2"},
                new String[]{"💎", "Diamond Zoom"},
                new String[]{"💧", "Ripple"},
                new String[]{"🌗", "Black Fade"},
                new String[]{"✦", "Apply Fade All"}
        ));
        EFFECT_CATALOG.put("Classic", Arrays.asList(
                new String[]{"⊘", "None"},
                new String[]{"🌫", "Blur"},
                new String[]{"🌗", "Black Fade"},
                new String[]{"⚡", "Black Flash 2"},
                new String[]{"💎", "Diamond Zoom"}
        ));
        EFFECT_CATALOG.put("NEW", Arrays.asList(
                new String[]{"⊘", "None"},
                new String[]{"⚡", "Slash Reveal"},
                new String[]{"✨", "Edge Glow"},
                new String[]{"📳", "Shake"},
                new String[]{"💧", "Ripple"}
        ));
        EFFECT_CATALOG.put("Hits", Arrays.asList(
                new String[]{"⊘", "None"},
                new String[]{"📼", "Retro Flicker"},
                new String[]{"📳", "Shake"},
                new String[]{"⚡", "Black Flash 2"},
                new String[]{"✦", "Apply Fade All"}
        ));
    }

    private static int dp(Context ctx, int val) {
        return Math.round(val * ctx.getResources().getDisplayMetrics().density);
    }

    public static void stopAudioPreview() {
        if (audioPreviewMp != null) {
            try {
                if (audioPreviewMp.isPlaying()) audioPreviewMp.stop();
                audioPreviewMp.release();
            } catch (Exception ignored) {}
            audioPreviewMp = null;
        }
    }

    private static String fmtTc(long posMs, long durMs) {
        long sPos = Math.max(0L, posMs) / 1000L;
        long sDur = Math.max(0L, durMs) / 1000L;
        return String.format(Locale.US, "%02d:%02d / %02d:%02d",
                sPos / 60L, sPos % 60L, sDur / 60L, sDur % 60L);
    }

    public static View buildEditsFilmstripTimeline(
            Context ctx,
            List<VideoTimelineController.TimelineClip> clips,
            int selectedClipIdx,
            long currentPlayheadMs,
            boolean isMuted,
            String audioTrackName,
            String subtitleSummary,
            java.util.function.IntConsumer onSelectClip,
            java.util.function.IntConsumer onTapTransition,
            Runnable onAddClip,
            Runnable onToggleMute,
            Runnable onOpenAiClipper,
            Runnable onSetCover,
            Runnable onAddAudioLane,
            Runnable onAddTextLane,
            StudioDockCallback dockCb
    ) {
        int timelineHeightPx = dp(ctx, 212);
        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int halfPad = Math.max(dp(ctx, 140), screenW / 2);
        int pxPerSec = Math.max(dp(ctx, 26), Math.round(dp(ctx, PX_PER_SEC) * TIMELINE_ZOOM));

        long totalDurMs = 0L;
        for (VideoTimelineController.TimelineClip c : clips) {
            totalDurMs += Math.max(400L, c.effectiveDurationMs());
        }
        ACTIVE_TOTAL_MS = Math.max(1000L, totalDurMs);
        ACTIVE_PLAYHEAD_MS = Math.max(0L, currentPlayheadMs);
        int totalTimelinePx = Math.max(pxPerSec * 4, Math.round((totalDurMs / 1000f) * pxPerSec));

        FrameLayout timelineStack = new FrameLayout(ctx);
        timelineStack.setBackgroundColor(Color.parseColor("#0A0C10"));
        timelineStack.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, timelineHeightPx));

        final boolean[] isUserDragging = {false};
        final long[] lastTouchScrollMs = {0L};
        final HorizontalScrollView scroll = new HorizontalScrollView(ctx);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setTag("capcut_timeline_scroll");
        scroll.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        final android.view.ScaleGestureDetector tlPinch = new android.view.ScaleGestureDetector(
                ctx, new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScale(android.view.ScaleGestureDetector d) {
                        float nextZoom = Math.max(0.45f, Math.min(3.5f, TIMELINE_ZOOM * d.getScaleFactor()));
                        if (Math.abs(nextZoom - TIMELINE_ZOOM) > 0.04f) {
                            TIMELINE_ZOOM = nextZoom;
                            if (dockCb != null) dockCb.onTimelineZoomChanged(nextZoom);
                        }
                        return true;
                    }
                });
        final long finalTotalDurMs = totalDurMs;
        scroll.setOnTouchListener((v, ev) -> {
            if (ev.getPointerCount() >= 2) {
                tlPinch.onTouchEvent(ev);
                return true;
            }
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE) {
                isUserDragging[0] = true;
                lastTouchScrollMs[0] = System.currentTimeMillis();
                ProNleEffectState.markUserSeek(ACTIVE_PLAYHEAD_MS);
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                isUserDragging[0] = false;
                lastTouchScrollMs[0] = System.currentTimeMillis();
                ProNleEffectState.markUserSeek(ACTIVE_PLAYHEAD_MS);
            }
            return false;
        });

        scroll.getViewTreeObserver().addOnScrollChangedListener(() -> {
            boolean recentFling = (System.currentTimeMillis() - lastTouchScrollMs[0]) < 700L;
            if ((isUserDragging[0] || recentFling) && finalTotalDurMs > 0 && dockCb != null) {
                int sx = scroll.getScrollX();
                long ms = Math.max(0L, Math.min(finalTotalDurMs, Math.round((sx * 1000.0) / pxPerSec)));
                ACTIVE_PLAYHEAD_MS = ms;
                ProNleEffectState.markUserSeek(ms);
                dockCb.onTimelineScrubMs(ms);
            }
        });

        LinearLayout canvasColumn = new LinearLayout(ctx);
        canvasColumn.setOrientation(LinearLayout.VERTICAL);
        int leftToolsW = dp(ctx, 148);
        canvasColumn.setPadding(Math.max(dp(ctx, 12), halfPad - leftToolsW), dp(ctx, 4), halfPad, dp(ctx, 6));

        // 1. Top Ruler Row
        LinearLayout rulerRow = new LinearLayout(ctx);
        rulerRow.setOrientation(LinearLayout.HORIZONTAL);
        rulerRow.setGravity(Gravity.CENTER_VERTICAL);
        rulerRow.setLayoutParams(new LinearLayout.LayoutParams(leftToolsW + totalTimelinePx + dp(ctx, 60), dp(ctx, 18)));

        TextView leftTimecode = new TextView(ctx);
        leftTimecode.setTag("capcut_left_timecode");
        leftTimecode.setText(fmtTc(ACTIVE_PLAYHEAD_MS, totalDurMs));
        leftTimecode.setTextColor(Color.parseColor("#9CA3AF"));
        leftTimecode.setTextSize(10f);
        leftTimecode.setTypeface(Typeface.MONOSPACE);
        leftTimecode.setLayoutParams(new LinearLayout.LayoutParams(leftToolsW, LinearLayout.LayoutParams.WRAP_CONTENT));
        rulerRow.addView(leftTimecode);

        int totalSecs = Math.max(4, (int) Math.ceil(totalDurMs / 1000.0) + 1);
        for (int s = 0; s <= totalSecs; s++) {
            TextView tick = new TextView(ctx);
            tick.setText(s % 2 == 0 ? String.format(Locale.US, "%02d:%02d", s / 60, s % 60) : "•");
            tick.setTextColor(Color.parseColor("#6B7280"));
            tick.setTextSize(9f);
            tick.setTypeface(Typeface.MONOSPACE);
            tick.setLayoutParams(new LinearLayout.LayoutParams(pxPerSec, LinearLayout.LayoutParams.WRAP_CONTENT));
            rulerRow.addView(tick);
        }
        canvasColumn.addView(rulerRow);

        // 2. Main Split Body
        LinearLayout bodySplit = new LinearLayout(ctx);
        bodySplit.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout leftCol = new LinearLayout(ctx);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setPadding(0, dp(ctx, 2), dp(ctx, 8), 0);
        leftCol.setLayoutParams(new LinearLayout.LayoutParams(leftToolsW, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout topThreeRow = new LinearLayout(ctx);
        topThreeRow.setOrientation(LinearLayout.HORIZONTAL);
        topThreeRow.setGravity(Gravity.CENTER_VERTICAL);
        topThreeRow.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 54)));

        LinearLayout muteCard = new LinearLayout(ctx);
        muteCard.setOrientation(LinearLayout.VERTICAL);
        muteCard.setGravity(Gravity.CENTER);
        muteCard.setOnClickListener(v -> { if (onToggleMute != null) onToggleMute.run(); });
        TextView mIc = new TextView(ctx);
        mIc.setText(isMuted ? "🔇" : "🔊");
        mIc.setTextColor(Color.WHITE);
        mIc.setTextSize(14f);
        mIc.setGravity(Gravity.CENTER);
        muteCard.addView(mIc);
        TextView mLb = new TextView(ctx);
        mLb.setText(isMuted ? "Unmute\nclip" : "Mute\nclip");
        mLb.setTextColor(Color.parseColor("#D1D5DB"));
        mLb.setTextSize(8.5f);
        mLb.setGravity(Gravity.CENTER);
        muteCard.addView(mLb);
        topThreeRow.addView(muteCard, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout clipWrap = new FrameLayout(ctx);
        clipWrap.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout clipCard = new LinearLayout(ctx);
        clipCard.setOrientation(LinearLayout.VERTICAL);
        clipCard.setGravity(Gravity.CENTER);
        clipCard.setPadding(0, dp(ctx, 6), 0, 0);
        clipCard.setOnClickListener(v -> { if (onOpenAiClipper != null) onOpenAiClipper.run(); });
        TextView cIc = new TextView(ctx);
        cIc.setText("✂");
        cIc.setTextColor(Color.parseColor("#38BDF8"));
        cIc.setTextSize(14f);
        cIc.setGravity(Gravity.CENTER);
        clipCard.addView(cIc);
        TextView cLb = new TextView(ctx);
        cLb.setText("AI clipper");
        cLb.setTextColor(Color.WHITE);
        cLb.setTextSize(8.5f);
        cLb.setGravity(Gravity.CENTER);
        clipCard.addView(cLb);
        clipWrap.addView(clipCard);

        TextView newTag = new TextView(ctx);
        newTag.setText("New");
        newTag.setTextColor(Color.WHITE);
        newTag.setTextSize(7.5f);
        newTag.setTypeface(Typeface.DEFAULT_BOLD);
        newTag.setPadding(dp(ctx, 4), 0, dp(ctx, 4), 1);
        GradientDrawable ntBg = new GradientDrawable();
        ntBg.setColor(Color.parseColor("#EA580C"));
        ntBg.setCornerRadius(dp(ctx, 5));
        newTag.setBackground(ntBg);
        FrameLayout.LayoutParams ntLp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        ntLp.gravity = Gravity.TOP | Gravity.END;
        clipWrap.addView(newTag, ntLp);
        topThreeRow.addView(clipWrap);

        LinearLayout covCard = new LinearLayout(ctx);
        covCard.setOrientation(LinearLayout.VERTICAL);
        covCard.setGravity(Gravity.CENTER);
        covCard.setOnClickListener(v -> { if (onSetCover != null) onSetCover.run(); });
        TextView vIc = new TextView(ctx);
        vIc.setText("✎");
        vIc.setTextColor(Color.WHITE);
        vIc.setTextSize(14f);
        vIc.setGravity(Gravity.CENTER);
        covCard.addView(vIc);
        TextView vLb = new TextView(ctx);
        vLb.setText("Cover");
        vLb.setTextColor(Color.parseColor("#D1D5DB"));
        vLb.setTextSize(8.5f);
        vLb.setGravity(Gravity.CENTER);
        covCard.addView(vLb);
        topThreeRow.addView(covCard, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        leftCol.addView(topThreeRow);

        TextView audBadge = new TextView(ctx);
        audBadge.setText("♪");
        audBadge.setTextColor(Color.parseColor("#9CA3AF"));
        audBadge.setTextSize(12f);
        audBadge.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        audBadge.setOnClickListener(v -> { if (onAddAudioLane != null) onAddAudioLane.run(); });
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 32));
        abLp.topMargin = dp(ctx, 8);
        abLp.rightMargin = dp(ctx, 4);
        leftCol.addView(audBadge, abLp);

        TextView txtBadge = new TextView(ctx);
        txtBadge.setText("T");
        txtBadge.setTextColor(Color.parseColor("#9CA3AF"));
        txtBadge.setTextSize(12f);
        txtBadge.setTypeface(Typeface.DEFAULT_BOLD);
        txtBadge.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        txtBadge.setOnClickListener(v -> { if (onAddTextLane != null) onAddTextLane.run(); });
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 30));
        tbLp.topMargin = dp(ctx, 6);
        tbLp.rightMargin = dp(ctx, 6);
        leftCol.addView(txtBadge, tbLp);

        bodySplit.addView(leftCol);

        LinearLayout rightTracks = new LinearLayout(ctx);
        rightTracks.setOrientation(LinearLayout.VERTICAL);

        // Track 1: Filmstrip Video Clips + Transition Badge + '+' Add Clip
        LinearLayout filmRow = new LinearLayout(ctx);
        filmRow.setOrientation(LinearLayout.HORIZONTAL);
        filmRow.setGravity(Gravity.CENTER_VERTICAL);
        filmRow.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(ctx, 56)));

        if (clips.isEmpty()) {
            TextView emptyTip = new TextView(ctx);
            emptyTip.setText("+ Import Video Clip");
            emptyTip.setTextColor(Color.WHITE);
            emptyTip.setTextSize(11.5f);
            emptyTip.setTypeface(Typeface.DEFAULT_BOLD);
            emptyTip.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
            GradientDrawable eBg = new GradientDrawable();
            eBg.setColor(Color.parseColor("#181B24"));
            eBg.setCornerRadius(dp(ctx, 8));
            emptyTip.setBackground(eBg);
            emptyTip.setOnClickListener(v -> { if (onAddClip != null) onAddClip.run(); });
            filmRow.addView(emptyTip);
        } else {
            for (int i = 0; i < clips.size(); i++) {
                final int idx = i;
                final VideoTimelineController.TimelineClip clip = clips.get(i);
                boolean isSel = (idx == selectedClipIdx);
                long effClipMs = Math.max(400L, clip.effectiveDurationMs());

                int clipWidthPx = Math.max(dp(ctx, 64), Math.round((effClipMs / 1000f) * pxPerSec));
                int thumbCount = Math.max(2, Math.min(12, clipWidthPx / dp(ctx, 34)));
                int eachThumbW = Math.max(dp(ctx, 24), clipWidthPx / thumbCount);

                FrameLayout clipContainer = new FrameLayout(ctx);
                GradientDrawable cBg = new GradientDrawable();
                cBg.setColor(Color.parseColor("#181B24"));
                cBg.setCornerRadius(dp(ctx, 8));
                cBg.setStroke(isSel ? dp(ctx, 2) : 1, isSel ? Color.WHITE : Color.parseColor("#374151"));
                clipContainer.setBackground(cBg);
                clipContainer.setPadding(isSel ? dp(ctx, 10) : 1, 2, isSel ? dp(ctx, 10) : 1, 2);

                LinearLayout thumbStrip = new LinearLayout(ctx);
                thumbStrip.setOrientation(LinearLayout.HORIZONTAL);
                final ImageView[] thumbs = new ImageView[thumbCount];
                for (int t = 0; t < thumbCount; t++) {
                    ImageView iv = new ImageView(ctx);
                    iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    iv.setBackgroundColor(Color.parseColor("#1F2937"));
                    thumbStrip.addView(iv, new LinearLayout.LayoutParams(eachThumbW, dp(ctx, 48)));
                    thumbs[t] = iv;
                }
                clipContainer.addView(thumbStrip);

                final TextView durTag = new TextView(ctx);
                durTag.setText(String.format(Locale.US, "%.1fs", effClipMs / 1000.0));
                durTag.setTextColor(Color.WHITE);
                durTag.setTextSize(8.5f);
                durTag.setTypeface(Typeface.DEFAULT_BOLD);
                durTag.setBackgroundColor(0xB8000000);
                durTag.setPadding(dp(ctx, 4), 1, dp(ctx, 4), 1);
                clipContainer.addView(durTag, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));

                if (clip.keyframes != null && !clip.keyframes.isEmpty()) {
                    for (VideoTimelineController.ClipKeyframe kf : clip.keyframes) {
                        float frac = Math.max(0.03f, Math.min(0.95f, (float) kf.timeOffsetMs / effClipMs));
                        TextView diamond = new TextView(ctx);
                        diamond.setText("◆");
                        diamond.setTextColor(Color.parseColor("#F43F5E"));
                        diamond.setTextSize(13f);
                        diamond.setShadowLayer(4f, 0f, 1f, Color.BLACK);
                        FrameLayout.LayoutParams dLp = new FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
                        dLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
                        dLp.leftMargin = Math.round(frac * clipWidthPx);
                        clipContainer.addView(diamond, dLp);
                    }
                }

                if (isSel) {
                    TextView leftHandle = new TextView(ctx);
                    leftHandle.setText("┃");
                    leftHandle.setTextColor(Color.BLACK);
                    leftHandle.setTextSize(10f);
                    leftHandle.setGravity(Gravity.CENTER);
                    leftHandle.setBackgroundColor(Color.WHITE);
                    FrameLayout.LayoutParams lhLp = new FrameLayout.LayoutParams(dp(ctx, 10), dp(ctx, 48));
                    lhLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
                    final float[] downX = {0f};
                    final long[] liveStart = {clip.trimStartMs};
                    leftHandle.setOnTouchListener((v, ev) -> {
                        int act = ev.getActionMasked();
                        if (act == MotionEvent.ACTION_DOWN) {
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                            downX[0] = ev.getRawX();
                            liveStart[0] = clip.trimStartMs;
                            return true;
                        } else if (act == MotionEvent.ACTION_MOVE) {
                            long deltaMs = (long) (((ev.getRawX() - downX[0]) / pxPerSec) * 1000f);
                            liveStart[0] = Math.max(0L, Math.min(clip.trimEndMs - 400L, clip.trimStartMs + deltaMs));
                            durTag.setText(String.format(Locale.US, "%.1fs", (clip.trimEndMs - liveStart[0]) / 1000.0));
                            return true;
                        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                            if (dockCb != null) dockCb.onTrimClip(idx, liveStart[0], clip.trimEndMs);
                            return true;
                        }
                        return false;
                    });
                    clipContainer.addView(leftHandle, lhLp);

                    TextView rightHandle = new TextView(ctx);
                    rightHandle.setText("┃");
                    rightHandle.setTextColor(Color.BLACK);
                    rightHandle.setTextSize(10f);
                    rightHandle.setGravity(Gravity.CENTER);
                    rightHandle.setBackgroundColor(Color.WHITE);
                    FrameLayout.LayoutParams rhLp = new FrameLayout.LayoutParams(dp(ctx, 10), dp(ctx, 48));
                    rhLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
                    final float[] rDownX = {0f};
                    final long[] liveEnd = {clip.trimEndMs};
                    rightHandle.setOnTouchListener((v, ev) -> {
                        int act = ev.getActionMasked();
                        if (act == MotionEvent.ACTION_DOWN) {
                            v.getParent().requestDisallowInterceptTouchEvent(true);
                            rDownX[0] = ev.getRawX();
                            liveEnd[0] = clip.trimEndMs;
                            return true;
                        } else if (act == MotionEvent.ACTION_MOVE) {
                            long deltaMs = (long) (((ev.getRawX() - rDownX[0]) / pxPerSec) * 1000f);
                            long maxE = clip.sourceDurationMs > 0L ? clip.sourceDurationMs : clip.trimEndMs + 10000L;
                            liveEnd[0] = Math.max(clip.trimStartMs + 400L, Math.min(maxE, clip.trimEndMs + deltaMs));
                            durTag.setText(String.format(Locale.US, "%.1fs", (liveEnd[0] - clip.trimStartMs) / 1000.0));
                            return true;
                        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                            v.getParent().requestDisallowInterceptTouchEvent(false);
                            if (dockCb != null) dockCb.onTrimClip(idx, clip.trimStartMs, liveEnd[0]);
                            return true;
                        }
                        return false;
                    });
                    clipContainer.addView(rightHandle, rhLp);
                }

                final int reqThumbs = thumbCount;
                AppExecutors.io(() -> {
                    List<Bitmap> extracted = ProNleVisualKit.extractClipThumbnails(clip.sourceFile, reqThumbs);
                    AppExecutors.main(() -> {
                        for (int k = 0; k < extracted.size() && k < thumbs.length; k++) {
                            thumbs[k].setImageBitmap(extracted.get(k));
                        }
                    });
                });

                clipContainer.setOnClickListener(v -> { if (onSelectClip != null) onSelectClip.accept(idx); });
                filmRow.addView(clipContainer);

                TextView trBadge = new TextView(ctx);
                trBadge.setText(clip.transitionOut != VideoTimelineController.TransitionType.NONE ? "✦" : "┃┃");
                trBadge.setTextColor(Color.BLACK);
                trBadge.setTextSize(9.5f);
                trBadge.setTypeface(Typeface.DEFAULT_BOLD);
                trBadge.setGravity(Gravity.CENTER);
                GradientDrawable trBg = new GradientDrawable();
                trBg.setColor(clip.transitionOut != VideoTimelineController.TransitionType.NONE ? Color.parseColor("#38BDF8") : Color.WHITE);
                trBg.setCornerRadius(dp(ctx, 5));
                trBadge.setBackground(trBg);
                LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(dp(ctx, 20), dp(ctx, 24));
                trLp.setMargins(dp(ctx, 3), 0, dp(ctx, 3), 0);
                trBadge.setLayoutParams(trLp);
                trBadge.setOnClickListener(v -> { if (onTapTransition != null) onTapTransition.accept(idx); });
                filmRow.addView(trBadge);
            }
        }

        TextView plusBtn = new TextView(ctx);
        plusBtn.setText("+");
        plusBtn.setTextColor(Color.BLACK);
        plusBtn.setTextSize(18f);
        plusBtn.setTypeface(Typeface.DEFAULT_BOLD);
        plusBtn.setGravity(Gravity.CENTER);
        GradientDrawable pBg = new GradientDrawable();
        pBg.setColor(Color.WHITE);
        pBg.setCornerRadius(dp(ctx, 8));
        plusBtn.setBackground(pBg);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(ctx, 34), dp(ctx, 34));
        pLp.setMargins(dp(ctx, 6), 0, dp(ctx, 6), 0);
        plusBtn.setLayoutParams(pLp);
        plusBtn.setOnClickListener(v -> { if (onAddClip != null) onAddClip.run(); });
        filmRow.addView(plusBtn);
        rightTracks.addView(filmRow);

        // Track 2: Audio Lane
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(ctx, 32));
        aLp.topMargin = dp(ctx, 8);

        if (audioTrackName != null && !audioTrackName.isEmpty()) {
            LinearLayout waveBox = new LinearLayout(ctx);
            waveBox.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable wBg = new GradientDrawable();
            wBg.setColor(Color.parseColor("#0F2942"));
            wBg.setCornerRadius(dp(ctx, 6));
            wBg.setStroke(1, Color.parseColor("#22D3EE"));
            waveBox.setBackground(wBg);
            ProNleVisualKit.AudioWaveformStrip wave = new ProNleVisualKit.AudioWaveformStrip(ctx, "♪  " + audioTrackName, ACTIVE_AUDIO_FILE);
            wave.setBeatMarkers(ACTIVE_BEAT_MARKERS, pxPerSec);
            waveBox.addView(wave, new LinearLayout.LayoutParams(Math.max(dp(ctx, 220), totalTimelinePx), dp(ctx, 30)));
            waveBox.setOnClickListener(v -> { if (onAddAudioLane != null) onAddAudioLane.run(); });
            rightTracks.addView(waveBox, aLp);
        } else {
            TextView addAudPill = new TextView(ctx);
            addAudPill.setText("+ Add audio");
            addAudPill.setTextColor(Color.parseColor("#E5E7EB"));
            addAudPill.setTextSize(11f);
            addAudPill.setGravity(Gravity.CENTER_VERTICAL);
            addAudPill.setPadding(dp(ctx, 14), 0, dp(ctx, 24), 0);
            GradientDrawable apBg = new GradientDrawable();
            apBg.setColor(Color.parseColor("#161922"));
            apBg.setCornerRadius(dp(ctx, 6));
            addAudPill.setBackground(apBg);
            addAudPill.setOnClickListener(v -> { if (onAddAudioLane != null) onAddAudioLane.run(); });
            rightTracks.addView(addAudPill, aLp);
        }

        // Track 3: Text / Captions Lane
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(ctx, 30));
        tLp.topMargin = dp(ctx, 6);

        TextView addTxtPill = new TextView(ctx);
        addTxtPill.setText(subtitleSummary != null && !subtitleSummary.isEmpty() ? subtitleSummary : "+ Add text");
        addTxtPill.setTextColor(Color.parseColor("#E5E7EB"));
        addTxtPill.setTextSize(11f);
        addTxtPill.setGravity(Gravity.CENTER_VERTICAL);
        addTxtPill.setPadding(dp(ctx, 14), 0, dp(ctx, 24), 0);
        GradientDrawable tpBg = new GradientDrawable();
        tpBg.setColor(Color.parseColor("#161922"));
        tpBg.setCornerRadius(dp(ctx, 6));
        addTxtPill.setBackground(tpBg);
        addTxtPill.setOnClickListener(v -> { if (onAddTextLane != null) onAddTextLane.run(); });
        rightTracks.addView(addTxtPill, tLp);

        // Track 4: Purple Effect Bar ("Main video | Shake") with left/right resize handles
        if (ACTIVE_LIVE_EFFECT != null && !"None".equalsIgnoreCase(ACTIVE_LIVE_EFFECT)) {
            long fxStartMs = Math.max(0L, Math.min(Math.max(0L, totalDurMs - 500L), ProNleEffectState.effectStartMs));
            long effFxMs = Math.max(500L, Math.min(Math.max(1000L, totalDurMs - fxStartMs), ACTIVE_FX_DURATION_MS));
            ProNleEffectState.effectStartMs = fxStartMs;
            ProNleEffectState.effectEndMs = fxStartMs + effFxMs;

            int initFxLeft = Math.max(0, Math.round((fxStartMs / 1000f) * pxPerSec));
            int initFxW = Math.max(dp(ctx, 80), Math.min(totalTimelinePx - initFxLeft, Math.round((effFxMs / 1000f) * pxPerSec)));
            final LinearLayout.LayoutParams fxLp = new LinearLayout.LayoutParams(initFxW, dp(ctx, 28));
            fxLp.topMargin = dp(ctx, 6);
            fxLp.leftMargin = initFxLeft;

            final LinearLayout fxBar = new LinearLayout(ctx);
            fxBar.setOrientation(LinearLayout.HORIZONTAL);
            fxBar.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable fxBg = new GradientDrawable();
            fxBg.setColor(Color.parseColor("#6D28D9"));
            fxBg.setCornerRadius(dp(ctx, 6));
            fxBg.setStroke(IS_EFFECT_SELECTED ? dp(ctx, 2) : 0, Color.WHITE);
            fxBar.setBackground(fxBg);

            final TextView fxLabel = new TextView(ctx);
            fxLabel.setText(String.format(Locale.US, "%s | %s (%.1fs)", ProNleEffectState.effectLayer, ACTIVE_LIVE_EFFECT, effFxMs / 1000.0));
            fxLabel.setTextColor(Color.WHITE);
            fxLabel.setTextSize(10f);
            fxLabel.setTypeface(Typeface.DEFAULT_BOLD);
            fxLabel.setPadding(dp(ctx, 8), 0, dp(ctx, 8), 0);
            fxLabel.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            if (IS_EFFECT_SELECTED) {
                TextView lHandle = new TextView(ctx);
                lHandle.setText("┃");
                lHandle.setTextColor(Color.BLACK);
                lHandle.setTextSize(10f);
                lHandle.setGravity(Gravity.CENTER);
                lHandle.setBackgroundColor(Color.WHITE);
                final float[] lDownX = {0f};
                final int[] lStartW = {initFxW};
                final int[] lStartM = {initFxLeft};
                lHandle.setOnTouchListener((v, ev) -> {
                    int act = ev.getActionMasked();
                    if (act == MotionEvent.ACTION_DOWN) {
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        lDownX[0] = ev.getRawX();
                        lStartW[0] = fxLp.width;
                        lStartM[0] = fxLp.leftMargin;
                        return true;
                    } else if (act == MotionEvent.ACTION_MOVE) {
                        int dx = Math.round(ev.getRawX() - lDownX[0]);
                        int maxShift = lStartW[0] - dp(ctx, 80);
                        int clampedDx = Math.max(-lStartM[0], Math.min(maxShift, dx));
                        int nm = lStartM[0] + clampedDx;
                        int nw = Math.max(dp(ctx, 80), lStartW[0] - clampedDx);
                        fxLp.leftMargin = nm;
                        fxLp.width = nw;
                        fxBar.setLayoutParams(fxLp);
                        long ns = Math.max(0L, Math.round((nm / (float) pxPerSec) * 1000f));
                        long nd = Math.max(500L, Math.round((nw / (float) pxPerSec) * 1000f));
                        ProNleEffectState.effectStartMs = ns;
                        ProNleEffectState.effectEndMs = ns + nd;
                        ACTIVE_FX_DURATION_MS = nd;
                        fxLabel.setText(String.format(Locale.US, "%s | %s (%.1fs)", ProNleEffectState.effectLayer, ACTIVE_LIVE_EFFECT, nd / 1000.0));
                        return true;
                    } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                        v.getParent().requestDisallowInterceptTouchEvent(false);
                        return true;
                    }
                    return false;
                });
                fxBar.addView(lHandle, new LinearLayout.LayoutParams(dp(ctx, 10), LinearLayout.LayoutParams.MATCH_PARENT));
            }

            fxBar.addView(fxLabel);

            if (IS_EFFECT_SELECTED) {
                TextView rHandle = new TextView(ctx);
                rHandle.setText("┃");
                rHandle.setTextColor(Color.BLACK);
                rHandle.setTextSize(10f);
                rHandle.setGravity(Gravity.CENTER);
                rHandle.setBackgroundColor(Color.WHITE);
                final float[] rDownX = {0f};
                final int[] rStartW = {initFxW};
                rHandle.setOnTouchListener((v, ev) -> {
                    int act = ev.getActionMasked();
                    if (act == MotionEvent.ACTION_DOWN) {
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        rDownX[0] = ev.getRawX();
                        rStartW[0] = fxLp.width;
                        return true;
                    } else if (act == MotionEvent.ACTION_MOVE) {
                        int maxW = Math.max(dp(ctx, 80), totalTimelinePx - fxLp.leftMargin);
                        int nw = Math.max(dp(ctx, 80), Math.min(maxW, rStartW[0] + Math.round(ev.getRawX() - rDownX[0])));
                        fxLp.width = nw;
                        fxBar.setLayoutParams(fxLp);
                        long nd = Math.max(500L, Math.round((nw / (float) pxPerSec) * 1000f));
                        ProNleEffectState.effectEndMs = ProNleEffectState.effectStartMs + nd;
                        ACTIVE_FX_DURATION_MS = nd;
                        fxLabel.setText(String.format(Locale.US, "%s | %s (%.1fs)", ProNleEffectState.effectLayer, ACTIVE_LIVE_EFFECT, nd / 1000.0));
                        return true;
                    } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                        v.getParent().requestDisallowInterceptTouchEvent(false);
                        return true;
                    }
                    return false;
                });
                fxBar.addView(rHandle, new LinearLayout.LayoutParams(dp(ctx, 10), LinearLayout.LayoutParams.MATCH_PARENT));
            }

            fxBar.setOnClickListener(v -> {
                IS_EFFECT_SELECTED = !IS_EFFECT_SELECTED;
                if (dockCb != null) dockCb.onLiveEffectChanged(ACTIVE_LIVE_EFFECT);
            });
            rightTracks.addView(fxBar, fxLp);
        }

        bodySplit.addView(rightTracks);
        canvasColumn.addView(bodySplit);

        scroll.addView(canvasColumn);
        timelineStack.addView(scroll);

        final int targetScrollX = (ACTIVE_PLAYHEAD_MS <= 50L) ? 0 : Math.round((ACTIVE_PLAYHEAD_MS / 1000f) * pxPerSec);
        scroll.post(() -> {
            if (!isUserDragging[0] && !ProNleEffectState.isSeekLocked()) {
                scroll.scrollTo(targetScrollX, 0);
            }
        });

        View playheadLine = new View(ctx);
        playheadLine.setBackgroundColor(Color.WHITE);
        playheadLine.setClickable(false);
        playheadLine.setFocusable(false);
        FrameLayout.LayoutParams phLp = new FrameLayout.LayoutParams(dp(ctx, 2), timelineHeightPx);
        phLp.gravity = Gravity.CENTER_HORIZONTAL;
        timelineStack.addView(playheadLine, phLp);

        return timelineStack;
    }

    public static View buildEditsVideoBottomToolbar(
            Context ctx,
            boolean hasSelectedClip,
            TextureView liveTextureView,
            Bitmap sampleFrameForThumbs,
            SharedPreferences globalPrefs,
            KeyVault vault,
            String uid,
            StudioDockCallback cb
    ) {
        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#0A0C10"));

        LinearLayout bottomSheet = new LinearLayout(ctx);
        bottomSheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(Color.parseColor("#14171F"));
        sheetBg.setCornerRadii(new float[]{dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), 0f, 0f, 0f, 0f});
        sheetBg.setStroke(1, Color.parseColor("#2A2F3D"));
        bottomSheet.setBackground(sheetBg);
        bottomSheet.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 14));
        bottomSheet.setTag("nexora_editor_sheet");
        bottomSheet.setVisibility(View.GONE);

        HorizontalScrollView toolbarScroll = new HorizontalScrollView(ctx);
        toolbarScroll.setHorizontalScrollBarEnabled(false);
        toolbarScroll.setPadding(dp(ctx, 4), dp(ctx, 6), dp(ctx, 4), dp(ctx, 10));

        LinearLayout iconRow = new LinearLayout(ctx);
        iconRow.setOrientation(LinearLayout.HORIZONTAL);
        iconRow.setGravity(Gravity.CENTER_VERTICAL);
        toolbarScroll.addView(iconRow);

        final Runnable[] renderPrimaryBar = new Runnable[1];
        final Runnable[] renderClipEditBar = new Runnable[1];
        final Runnable[] renderAudioSubBar = new Runnable[1];
        final Runnable[] renderEffectSelectedBar = new Runnable[1];

        renderPrimaryBar[0] = () -> {
            iconRow.removeAllViews();
            String[][] mainTools = {
                    {"split", "Edit"},
                    {"audio", "Audio"},
                    {"text", "Text"},
                    {"effects", "Effects"},
                    {"ratio", "Overlay"},
                    {"adjust", "Color/HSL"},
                    {"keyframe", "Bezier"},
                    {"captions", "Captions"},
                    {"filters", "LUTs/Filters"},
                    {"autoclip", "AI Clipper"},
                    {"ai", "AI (BYOK)"}
            };
            for (String[] t : mainTools) {
                iconRow.addView(makeEditsIconItem(ctx, t[0], t[1], () -> {
                    if ("split".equals(t[0])) {
                        renderClipEditBar[0].run();
                    } else if ("audio".equals(t[0])) {
                        renderAudioSubBar[0].run();
                        openAudioSheet(ctx, bottomSheet, cb);
                    } else if ("Text".equals(t[1]) && liveTextureView != null) {
                        ProNleProSheets.openKineticTextSheet(ctx, bottomSheet, cb);
                    } else if ("Overlay".equals(t[1])) {
                        ProNleProSheets.openMaskChromaBlendSheet(ctx, bottomSheet, cb);
                    } else if ("Color/HSL".equals(t[1])) {
                        ProNleProSheets.openProColorHslSheet(ctx, bottomSheet, liveTextureView, cb);
                    } else if ("Bezier".equals(t[1])) {
                        ProNleBezierGraphHelper.openBezierSheet(ctx, bottomSheet, () -> { if (cb != null) cb.onVideoUpdated(); });
                    } else if ("LUTs/Filters".equals(t[1])) {
                        ProNleLutHelper.openLutBrowserSheet(ctx, bottomSheet, () -> { if (cb != null) cb.onVideoUpdated(); });
                    } else if ("ai".equals(t[0])) {
                        if (!SeparatedEditorHubController.hasAnyAiApiKey(globalPrefs, vault, uid)) {
                            com.acf.standalone.ai.ByokAiStudioHub.openKeyManagerDialog(ctx, globalPrefs, vault, uid, null);
                        } else if (cb != null) {
                            cb.onOpenAiByok("AI Studio");
                        }
                    } else {
                        openVideoToolSheet(ctx, bottomSheet, t[0], t[1], liveTextureView, sampleFrameForThumbs, cb);
                    }
                }));
            }
        };

        renderAudioSubBar[0] = () -> {
            iconRow.removeAllViews();
            iconRow.addView(makeBackArrow(ctx, () -> {
                stopAudioPreview();
                bottomSheet.setVisibility(View.GONE);
                renderPrimaryBar[0].run();
            }));

            String[][] audTools = {
                    {"audio", "Extract"},
                    {"audio", "Sounds"},
                    {"effects", "Sound FX"},
                    {"adjust", "Volume"},
                    {"voice", "Record"},
                    {"captions", "Text to audio"}
            };
            for (String[] at : audTools) {
                iconRow.addView(makeEditsIconItem(ctx, at[0], at[1], () -> {
                    if ("Extract".equals(at[1]) && cb != null) cb.onExtractAudio();
                    else if ("Sounds".equals(at[1])) openAudioSheet(ctx, bottomSheet, cb);
                    else if ("Volume".equals(at[1])) ProNleProSheets.openProAudioMixerSheet(ctx, bottomSheet, cb);
                    else if ("Record".equals(at[1])) ProAudioFxRecorder.openVoiceoverRecorderSheet(ctx, bottomSheet, new File(ctx.getFilesDir(), "voiceover"), cb);
                    else if ("Sound FX".equals(at[1])) ProNleAudioDuckingHelper.openAudioDuckingAndFxSheet(ctx, bottomSheet, () -> { if (cb != null) cb.onVideoUpdated(); });
                    else if (cb != null) cb.onOpenVoiceStudio();
                }));
            }
        };

        renderClipEditBar[0] = () -> {
            iconRow.removeAllViews();
            iconRow.addView(makeBackArrow(ctx, () -> {
                bottomSheet.setVisibility(View.GONE);
                renderPrimaryBar[0].run();
            }));

            String[][] editTools = {
                    {"split", "Split"},
                    {"audio", "Volume"},
                    {"animations", "Animations"},
                    {"effects", "Effects"},
                    {"del", "Delete"},
                    {"speed", "Speed"},
                    {"keyframe", "Beats"},
                    {"keyframe", "Bezier"},
                    {"ratio", "Mask/Blend"},
                    {"ratio", "Canvas"},
                    {"ratio", "Transform"},
                    {"adjust", "Tracks"},
                    {"effects", "Freeze"},
                    {"speed", "Reverse"},
                    {"ratio", "Safe Zone"},
                    {"dup", "Duplicate"},
                    {"autoclip", "Replace"},
                    {"filters", "LUTs/Filters"},
                    {"adjust", "Color/HSL"},
                    {"left", "Move Left"},
                    {"right", "Move Right"}
            };
            for (String[] t : editTools) {
                iconRow.addView(makeEditsIconItem(ctx, t[0], t[1], () -> {
                    if ("split".equals(t[0]) && cb != null) cb.onSplitAtPlayhead();
                    else if ("Volume".equals(t[1])) ProNleProSheets.openProAudioMixerSheet(ctx, bottomSheet, cb);
                    else if ("animations".equals(t[0])) openAnimationsSheet(ctx, bottomSheet, cb);
                    else if ("Speed".equals(t[1])) ProNleSpeedRampHelper.openSpeedRampSheet(ctx, bottomSheet, cb);
                    else if ("Beats".equals(t[1])) openBeatsSheet(ctx, bottomSheet, cb);
                    else if ("Bezier".equals(t[1])) ProNleBezierGraphHelper.openBezierSheet(ctx, bottomSheet, () -> { if (cb != null) cb.onVideoUpdated(); });
                    else if ("Mask/Blend".equals(t[1])) { ProNleProjectModel.PipTrackItem p0 = ProNleProjectModel.INSTANCE.pipTracks.isEmpty() ? null : ProNleProjectModel.INSTANCE.pipTracks.get(0); ProNleMaskChromaSheetHelper.openMaskAndChromaSheet(ctx, bottomSheet, p0, () -> { if (cb != null) cb.onVideoUpdated(); }); }
                    else if ("Canvas".equals(t[1])) ProNleSnapAndPresetHelper.openSnapAndExportPresetSheet(ctx, bottomSheet, () -> { if (cb != null) cb.onAspectRatioChanged(ProNleProjectModel.INSTANCE.aspectRatio); });
                    else if ("Transform".equals(t[1])) ProDraftsAndTrackSheet.openTransformFramingSheet(ctx, bottomSheet, cb);
                    else if ("Tracks".equals(t[1]) && cb != null) cb.onOpenTrackControls();
                    else if ("Freeze".equals(t[1]) && cb != null) cb.onFreezeFrameRequested();
                    else if ("Reverse".equals(t[1]) && cb != null) cb.onReverseClipRequested();
                    else if ("Safe Zone".equals(t[1]) && cb != null) cb.onToggleSafeZone();
                    else if ("Color/HSL".equals(t[1])) ProNleProSheets.openProColorHslSheet(ctx, bottomSheet, liveTextureView, cb);
                    else if ("Replace".equals(t[1]) && cb != null) cb.onReplaceSelectedClip();
                    else if ("left".equals(t[0]) && cb != null) cb.onMoveClipLeft();
                    else if ("right".equals(t[0]) && cb != null) cb.onMoveClipRight();
                    else if ("dup".equals(t[0]) && cb != null) cb.onDuplicateSelectedClip();
                    else if ("del".equals(t[0]) && cb != null) cb.onDeleteSelectedClip();
                    else openVideoToolSheet(ctx, bottomSheet, t[0], t[1], liveTextureView, sampleFrameForThumbs, cb);
                }));
            }
        };

        renderEffectSelectedBar[0] = () -> {
            iconRow.removeAllViews();
            iconRow.addView(makeBackArrow(ctx, () -> {
                IS_EFFECT_SELECTED = false;
                bottomSheet.setVisibility(View.GONE);
                renderPrimaryBar[0].run();
            }));
            String[][] fxSelTools = {
                    {"adjust", "Adjust"},
                    {"effects", "Replace"},
                    {"dup", "Duplicate"},
                    {"del", "Delete"},
                    {"ratio", "Object"},
                    {"filters", "Layer"}
            };
            for (String[] ft : fxSelTools) {
                iconRow.addView(makeEditsIconItem(ctx, ft[0], ft[1], () -> {
                    if ("Adjust".equals(ft[1])) {
                        openEffectAdjustSheet(ctx, bottomSheet, cb);
                    } else if ("Replace".equals(ft[1])) {
                        openVideoToolSheet(ctx, bottomSheet, "effects", "Effects", liveTextureView, sampleFrameForThumbs, cb);
                    } else if ("Duplicate".equals(ft[1])) {
                        ACTIVE_FX_DURATION_MS = Math.min(ACTIVE_TOTAL_MS, ACTIVE_FX_DURATION_MS + 1500L);
                        ProNleEffectState.effectEndMs = Math.min(ACTIVE_TOTAL_MS, ProNleEffectState.effectStartMs + ACTIVE_FX_DURATION_MS);
                        Toast.makeText(ctx, "Duplicated & extended effect: " + ACTIVE_LIVE_EFFECT, Toast.LENGTH_SHORT).show();
                        if (cb != null) cb.onLiveEffectChanged(ACTIVE_LIVE_EFFECT);
                    } else if ("Delete".equals(ft[1])) {
                        IS_EFFECT_SELECTED = false;
                        ACTIVE_LIVE_EFFECT = "None";
                        ProNleEffectState.clearEffect();
                        bottomSheet.setVisibility(View.GONE);
                        if (cb != null) cb.onRemoveTimelineEffect();
                    } else if ("Object".equals(ft[1])) {
                        String curObj = ProNleEffectState.effectObjectTarget;
                        String nextObj = "All".equals(curObj) ? "Main Video" : ("Main Video".equals(curObj) ? "Overlay" : "All");
                        ProNleEffectState.effectObjectTarget = nextObj;
                        Toast.makeText(ctx, "Effect Object: " + nextObj, Toast.LENGTH_SHORT).show();
                    } else {
                        String curLayer = ProNleEffectState.effectLayer;
                        String nextLayer = "Main video".equals(curLayer) ? "Overlay" : ("Overlay".equals(curLayer) ? "All layers" : "Main video");
                        ProNleEffectState.effectLayer = nextLayer;
                        Toast.makeText(ctx, "Effect Layer: " + nextLayer, Toast.LENGTH_SHORT).show();
                        if (cb != null) cb.onLiveEffectChanged(ACTIVE_LIVE_EFFECT);
                    }
                }));
            }
        };

        if (IS_EFFECT_SELECTED && !"None".equalsIgnoreCase(ACTIVE_LIVE_EFFECT)) renderEffectSelectedBar[0].run();
        else if (hasSelectedClip) renderClipEditBar[0].run();
        else renderPrimaryBar[0].run();

        container.addView(bottomSheet);
        container.addView(toolbarScroll);
        return container;
    }

    private static void openBeatsSheet(Context ctx, LinearLayout sheet, StudioDockCallback cb) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);
        sheet.setAlpha(0f);
        sheet.animate().alpha(1f).setDuration(150).setInterpolator(new DecelerateInterpolator()).start();

        final int[] intensityVal = {55};
        final boolean[] autoOn = {false};

        ScrollView bScroll = new ScrollView(ctx);
        bScroll.setFillViewport(true);
        LinearLayout inner = new LinearLayout(ctx);
        inner.setOrientation(LinearLayout.VERTICAL);
        bScroll.addView(inner);
        sheet.addView(bScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 168)));

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleTv = new TextView(ctx);
        titleTv.setText("Beats");
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTextSize(14.5f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setGravity(Gravity.CENTER);
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(titleTv);

        TextView doneBtn = new TextView(ctx);
        doneBtn.setText("✓");
        doneBtn.setTextColor(Color.WHITE);
        doneBtn.setTextSize(17f);
        doneBtn.setTypeface(Typeface.DEFAULT_BOLD);
        doneBtn.setPadding(dp(ctx, 12), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        hdr.addView(doneBtn);
        inner.addView(hdr);

        int screenW = ctx.getResources().getDisplayMetrics().widthPixels;
        int halfW = Math.max(dp(ctx, 140), screenW / 2);
        int beatPxSec = dp(ctx, 44);
        int waveW = Math.max(dp(ctx, 260), Math.round((ACTIVE_TOTAL_MS / 1000f) * beatPxSec));

        FrameLayout waveFrame = new FrameLayout(ctx);
        LinearLayout.LayoutParams wfLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 38));
        wfLp.topMargin = dp(ctx, 4);
        wfLp.bottomMargin = dp(ctx, 6);
        waveFrame.setLayoutParams(wfLp);

        final HorizontalScrollView beatScroll = new HorizontalScrollView(ctx);
        beatScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout beatPad = new LinearLayout(ctx);
        beatPad.setPadding(halfW, 0, halfW, 0);

        final ProNleVisualKit.AudioWaveformStrip beatWave = new ProNleVisualKit.AudioWaveformStrip(ctx, "", ACTIVE_AUDIO_FILE);
        beatWave.setBeatMarkers(ACTIVE_BEAT_MARKERS, beatPxSec);
        beatPad.addView(beatWave, new LinearLayout.LayoutParams(waveW, dp(ctx, 36)));
        beatScroll.addView(beatPad);
        waveFrame.addView(beatScroll, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View needle = new View(ctx);
        needle.setBackgroundColor(Color.WHITE);
        FrameLayout.LayoutParams nLp = new FrameLayout.LayoutParams(dp(ctx, 2), dp(ctx, 38));
        nLp.gravity = Gravity.CENTER_HORIZONTAL;
        waveFrame.addView(needle, nLp);
        inner.addView(waveFrame);

        final TextView addBeatBtn = new TextView(ctx);
        addBeatBtn.setText("+ Add beat");
        addBeatBtn.setTextColor(Color.WHITE);
        addBeatBtn.setTextSize(12f);
        addBeatBtn.setTypeface(Typeface.DEFAULT_BOLD);
        addBeatBtn.setGravity(Gravity.CENTER);
        addBeatBtn.setPadding(dp(ctx, 18), dp(ctx, 6), dp(ctx, 18), dp(ctx, 6));
        GradientDrawable abBg = new GradientDrawable();
        abBg.setColor(Color.parseColor("#232734"));
        abBg.setCornerRadius(dp(ctx, 10));
        abBg.setStroke(1, Color.parseColor("#38BDF8"));
        addBeatBtn.setBackground(abBg);
        LinearLayout.LayoutParams abLp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        abLp.gravity = Gravity.CENTER_HORIZONTAL;
        abLp.bottomMargin = dp(ctx, 6);

        final boolean[] isBeatDragging = {false};
        final long[] lastBeatScrollMs = {0L};
        beatScroll.setOnTouchListener((v, ev) -> {
            int act = ev.getActionMasked();
            if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE) {
                isBeatDragging[0] = true;
                lastBeatScrollMs[0] = System.currentTimeMillis();
            } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                isBeatDragging[0] = false;
                lastBeatScrollMs[0] = System.currentTimeMillis();
            }
            return false;
        });
        beatScroll.getViewTreeObserver().addOnScrollChangedListener(() -> {
            boolean recentBeatFling = (System.currentTimeMillis() - lastBeatScrollMs[0]) < 600L;
            if ((isBeatDragging[0] || recentBeatFling) && ACTIVE_TOTAL_MS > 0 && cb != null) {
                long ms = Math.max(0L, Math.min(ACTIVE_TOTAL_MS, Math.round((beatScroll.getScrollX() * 1000.0) / beatPxSec)));
                ACTIVE_PLAYHEAD_MS = ms;
                ProNleEffectState.markUserSeek(ms);
                cb.onTimelineScrubMs(ms);
            }
        });

        final Handler beatSyncHandler = new Handler(Looper.getMainLooper());
        final Runnable beatTicker = new Runnable() {
            @Override public void run() {
                if (sheet.getVisibility() != View.VISIBLE || !beatWave.isAttachedToWindow()) return;
                if (!isBeatDragging[0] && !ProNleEffectState.isSeekLocked()) {
                    beatScroll.scrollTo(Math.round((ACTIVE_PLAYHEAD_MS / 1000f) * beatPxSec), 0);
                }
                boolean nearBeat = false;
                for (Long b : ACTIVE_BEAT_MARKERS) {
                    if (Math.abs(b - ACTIVE_PLAYHEAD_MS) <= 350L) { nearBeat = true; break; }
                }
                addBeatBtn.setText(nearBeat ? "− Delete beat" : "+ Add beat");
                beatWave.setBeatMarkers(ACTIVE_BEAT_MARKERS, beatPxSec);
                beatWave.invalidate();
                beatSyncHandler.postDelayed(this, 120L);
            }
        };
        beatSyncHandler.post(beatTicker);

        doneBtn.setOnClickListener(v -> {
            beatSyncHandler.removeCallbacks(beatTicker);
            sheet.setVisibility(View.GONE);
        });

        addBeatBtn.setOnClickListener(v -> {
            if ("− Delete beat".equals(addBeatBtn.getText().toString())) {
                if (cb != null) cb.onRemoveBeatMarker();
                addBeatBtn.setText("+ Add beat");
                Toast.makeText(ctx, "Beat removed", Toast.LENGTH_SHORT).show();
            } else {
                if (cb != null) cb.onAddBeatMarker();
                addBeatBtn.setText("− Delete beat");
                Toast.makeText(ctx, "Beat added at " + String.format(Locale.US, "%.1fs", ACTIVE_PLAYHEAD_MS / 1000f), Toast.LENGTH_SHORT).show();
            }
            beatWave.setBeatMarkers(ACTIVE_BEAT_MARKERS, beatPxSec);
            beatWave.invalidate();
        });
        inner.addView(addBeatBtn, abLp);

        LinearLayout autoRow = new LinearLayout(ctx);
        autoRow.setOrientation(LinearLayout.HORIZONTAL);
        autoRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout toggleCol = new LinearLayout(ctx);
        toggleCol.setOrientation(LinearLayout.VERTICAL);
        toggleCol.setGravity(Gravity.CENTER);
        final Switch autoSw = new Switch(ctx);
        toggleCol.addView(autoSw);
        TextView autoLbl = new TextView(ctx);
        autoLbl.setText("Auto-generate");
        autoLbl.setTextColor(Color.parseColor("#9CA3AF"));
        autoLbl.setTextSize(9.5f);
        toggleCol.addView(autoLbl);
        autoRow.addView(toggleCol);

        TextView lightLbl = new TextView(ctx);
        lightLbl.setText("Light");
        lightLbl.setTextColor(Color.parseColor("#9CA3AF"));
        lightLbl.setTextSize(10.5f);
        lightLbl.setPadding(dp(ctx, 10), 0, dp(ctx, 6), 0);
        autoRow.addView(lightLbl);

        SeekBar intSb = new SeekBar(ctx);
        intSb.setMax(100);
        intSb.setProgress(intensityVal[0]);
        intSb.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        intSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                intensityVal[0] = p;
                if (u && autoOn[0] && cb != null) {
                    cb.onAutoGenerateBeats(intensityVal[0]);
                    beatWave.setBeatMarkers(ACTIVE_BEAT_MARKERS, beatPxSec);
                    beatWave.invalidate();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        autoRow.addView(intSb);

        TextView intenseLbl = new TextView(ctx);
        intenseLbl.setText("Intense");
        intenseLbl.setTextColor(Color.parseColor("#9CA3AF"));
        intenseLbl.setTextSize(10.5f);
        intenseLbl.setPadding(dp(ctx, 6), 0, dp(ctx, 4), 0);
        autoRow.addView(intenseLbl);

        final boolean[] suppressBeatSwitch = {false};
        autoSw.setOnCheckedChangeListener((btn, checked) -> {
            if (suppressBeatSwitch[0]) return;
            if (checked && !autoOn[0]) {
                new AlertDialog.Builder(ctx)
                    .setTitle("Add beats automatically?")
                    .setMessage("Beats will be auto-generated from sounds for easier editing.")
                    .setNegativeButton("Not now", (d, w) -> {
                        autoOn[0] = false;
                        suppressBeatSwitch[0] = true;
                        autoSw.setChecked(false);
                        suppressBeatSwitch[0] = false;
                    })
                    .setPositiveButton("Add beats", (d, w) -> {
                        autoOn[0] = true;
                        if (cb != null) cb.onAutoGenerateBeats(intensityVal[0]);
                        beatWave.setBeatMarkers(ACTIVE_BEAT_MARKERS, beatPxSec);
                        beatWave.invalidate();
                    }).show();
            } else if (!checked) {
                autoOn[0] = false;
                if (cb != null) cb.onClearBeatMarkers();
                beatWave.setBeatMarkers(ACTIVE_BEAT_MARKERS, beatPxSec);
                beatWave.invalidate();
            }
        });

        inner.addView(autoRow);
    }

    private static void openEffectAdjustSheet(Context ctx, LinearLayout sheet, StudioDockCallback cb) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView tv = new TextView(ctx);
        tv.setText("Adjust • " + ACTIVE_LIVE_EFFECT);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(tv);

        TextView doneBtn = new TextView(ctx);
        doneBtn.setText("✓");
        doneBtn.setTextColor(Color.WHITE);
        doneBtn.setTextSize(17f);
        doneBtn.setPadding(dp(ctx, 14), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        doneBtn.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(doneBtn);
        sheet.addView(hdr);

        addLiveAdjustSlider(ctx, sheet, "Intensity", Math.round(ACTIVE_FX_INTENSITY * 100f), p -> {
            float norm = Math.max(0.05f, p / 100f);
            ACTIVE_FX_INTENSITY = norm;
            ProNleEffectState.intensity = norm * 100f;
            if (cb != null) cb.onVideoUpdated();
        });
        int initSpdProg = Math.max(0, Math.min(100, Math.round(((ACTIVE_FX_SPEED - 0.25f) / 2.75f) * 100f)));
        addLiveAdjustSlider(ctx, sheet, "Speed", initSpdProg, p -> {
            float spd = 0.25f + (p / 100f) * 2.75f;
            ACTIVE_FX_SPEED = spd;
            ProNleEffectState.speed = spd;
            if (cb != null) cb.onVideoUpdated();
        });
    }

    public static void openTransitionSheet(Context ctx, LinearLayout sheet, int clipIdx, StudioDockCallback cb) {
        ProEffectsTransitionsCatalog.openExpandedTransitionSheet(ctx, sheet, clipIdx, cb);
    }

    private static void openAnimationsSheet(Context ctx, LinearLayout sheet, StudioDockCallback cb) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);
        sheet.setAlpha(0f);
        sheet.animate().alpha(1f).setDuration(150).setInterpolator(new DecelerateInterpolator()).start();

        final String[] activeMode = {"In"};
        final String[] selectedAnim = {"Shake Away"};
        final float[] animDur = {1.0f};

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        final TextView titleTv = new TextView(ctx);
        titleTv.setText("Animations • In");
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTextSize(14f);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        titleTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(titleTv);

        TextView doneBtn = new TextView(ctx);
        doneBtn.setText("✓");
        doneBtn.setTextColor(Color.WHITE);
        doneBtn.setTextSize(18f);
        doneBtn.setTypeface(Typeface.DEFAULT_BOLD);
        doneBtn.setPadding(dp(ctx, 14), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        doneBtn.setOnClickListener(v -> {
            if (cb != null) cb.onApplyClipAnimation(activeMode[0], selectedAnim[0], animDur[0]);
            sheet.setVisibility(View.GONE);
        });
        hdr.addView(doneBtn);
        sheet.addView(hdr);

        LinearLayout modeRow = new LinearLayout(ctx);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 6));
        for (String m : new String[]{"In", "Out", "Combo"}) {
            modeRow.addView(makeSheetChip(ctx, m, () -> {
                activeMode[0] = m;
                titleTv.setText("Animations • " + m);
                if (cb != null) cb.onApplyClipAnimation(activeMode[0], selectedAnim[0], animDur[0]);
            }));
        }
        sheet.addView(modeRow);

        HorizontalScrollView animScroll = new HorizontalScrollView(ctx);
        animScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout animRow = new LinearLayout(ctx);
        animRow.setOrientation(LinearLayout.HORIZONTAL);
        animRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 6));

        String[][] animCards = {
                {"⊘", "None"},
                {"📳", "Shake Away"},
                {"🔍", "Zoom In"},
                {"🌗", "Fade In"},
                {"🔄", "Slide & Flip"},
                {"Pend", "Swing"},
                {"🎯", "Focus"},
                {"📖", "Unfold"},
                {"🌈", "Chroma Wave"},
                {"✨", "Glowing Carousel"}
        };
        for (String[] ac : animCards) {
            final String an = ac[1];
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8));
            GradientDrawable cBg = new GradientDrawable();
            cBg.setColor(Color.parseColor("#1E222D"));
            cBg.setCornerRadius(dp(ctx, 10));
            cBg.setStroke(1, Color.parseColor("#374151"));
            card.setBackground(cBg);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(ctx, 76), dp(ctx, 64));
            cLp.setMargins(0, 0, dp(ctx, 8), 0);
            card.setLayoutParams(cLp);

            TextView ic = new TextView(ctx);
            ic.setText(ac[0]);
            ic.setTextColor(Color.parseColor("#38BDF8"));
            ic.setTextSize(15f);
            ic.setGravity(Gravity.CENTER);
            card.addView(ic);

            TextView lb = new TextView(ctx);
            lb.setText(an);
            lb.setTextColor(Color.WHITE);
            lb.setTextSize(9.5f);
            lb.setSingleLine(true);
            lb.setGravity(Gravity.CENTER);
            card.addView(lb);

            card.setOnClickListener(v -> {
                selectedAnim[0] = an;
                if (cb != null) cb.onApplyClipAnimation(activeMode[0], selectedAnim[0], animDur[0]);
            });
            animRow.addView(card);
        }
        animScroll.addView(animRow);
        sheet.addView(animScroll);

        LinearLayout durRow = new LinearLayout(ctx);
        durRow.setOrientation(LinearLayout.HORIZONTAL);
        durRow.setGravity(Gravity.CENTER_VERTICAL);
        durRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 2));

        final TextView durVal = new TextView(ctx);
        durVal.setText("1.0s");
        durVal.setTextColor(Color.parseColor("#38BDF8"));
        durVal.setTextSize(12f);
        durVal.setTypeface(Typeface.DEFAULT_BOLD);
        durVal.setWidth(dp(ctx, 52));
        durRow.addView(durVal);

        SeekBar durSb = new SeekBar(ctx);
        durSb.setMax(123);
        durSb.setProgress(8);
        durSb.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        durSb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                animDur[0] = 0.2f + (p * 0.1f);
                durVal.setText(String.format(Locale.US, "%.1fs", animDur[0]));
                if (u && cb != null) cb.onApplyClipAnimation(activeMode[0], selectedAnim[0], animDur[0]);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        durRow.addView(durSb);
        sheet.addView(durRow);
    }

    public static View buildEditsPhotoBottomToolbar(
            Context ctx,
            Object photoEngineObj,
            ImageView previewView,
            SharedPreferences globalPrefs,
            KeyVault vault,
            String uid,
            StudioDockCallback cb
    ) {
        final PhotoEditorEngine pe = (photoEngineObj instanceof PhotoEditorEngine) ? (PhotoEditorEngine) photoEngineObj : null;

        LinearLayout container = new LinearLayout(ctx);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#0B0D12"));

        LinearLayout bottomSheet = new LinearLayout(ctx);
        bottomSheet.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable sheetBg = new GradientDrawable();
        sheetBg.setColor(Color.parseColor("#161922"));
        sheetBg.setCornerRadii(new float[]{dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), dp(ctx, 16), 0f, 0f, 0f, 0f});
        sheetBg.setStroke(1, Color.parseColor("#2A2F3D"));
        bottomSheet.setBackground(sheetBg);
        bottomSheet.setPadding(dp(ctx, 14), dp(ctx, 10), dp(ctx, 14), dp(ctx, 14));
        bottomSheet.setTag("nexora_editor_sheet");
        bottomSheet.setVisibility(View.GONE);

        HorizontalScrollView toolbarScroll = new HorizontalScrollView(ctx);
        toolbarScroll.setHorizontalScrollBarEnabled(false);
        toolbarScroll.setPadding(dp(ctx, 6), dp(ctx, 6), dp(ctx, 6), dp(ctx, 10));

        LinearLayout iconRow = new LinearLayout(ctx);
        iconRow.setOrientation(LinearLayout.HORIZONTAL);
        iconRow.setGravity(Gravity.CENTER_VERTICAL);
        toolbarScroll.addView(iconRow);

        String[][] pTools = {
                {"effects", "Auto Fix"},
                {"adjust", "Adjust"},
                {"filters", "LUTs/Filters"},
                {"ratio", "Crop/Flip"},
                {"captions", "Bokeh/FX"},
                {"speed", "HSL/Tone"},
                {"text", "Text/Grade"},
                {"ai", "AI (BYOK)"}
        };
        for (String[] t : pTools) {
            iconRow.addView(makeEditsIconItem(ctx, t[0], t[1], () -> {
                if ("ai".equals(t[0])) {
                    if (!SeparatedEditorHubController.hasAnyAiApiKey(globalPrefs, vault, uid)) {
                        Toast.makeText(ctx, "Add API Key in Profile > Key Vault", Toast.LENGTH_LONG).show();
                        if (cb != null) cb.onNavigateToApiVault();
                    } else if (cb != null) {
                        cb.onOpenAiByok("AI Photo Studio");
                    }
                    return;
                }
                if (pe == null || !pe.hasImage()) {
                    Toast.makeText(ctx, "Tap + Import Photo first", Toast.LENGTH_SHORT).show();
                    return;
                }
                if ("Auto Fix".equals(t[1])) {
                    pe.applyMagicAutoEnhance();
                    if (previewView != null) previewView.setImageBitmap(pe.getPreviewBitmap());
                    if (cb != null) cb.onPhotoUpdated();
                    Toast.makeText(ctx, "Magic Auto Enhance applied!", Toast.LENGTH_SHORT).show();
                    return;
                }
                openPhotoToolSheet(ctx, bottomSheet, t[1], pe, previewView, cb);
            }));
        }

        container.addView(bottomSheet);
        container.addView(toolbarScroll);
        return container;
    }

    private static void refreshPhotoPreview(PhotoEditorEngine pe, ImageView previewView, StudioDockCallback cb) {
        if (pe == null || !pe.hasImage()) return;
        Bitmap out = pe.renderPreview();
        if (previewView != null && out != null) previewView.setImageBitmap(out);
        if (cb != null) cb.onPhotoUpdated();
    }

    private static void openPhotoToolSheet(
            Context ctx,
            LinearLayout sheet,
            String title,
            PhotoEditorEngine pe,
            ImageView previewView,
            StudioDockCallback cb
    ) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);
        sheet.setAlpha(0f);
        sheet.animate().alpha(1f).setDuration(150).setInterpolator(new DecelerateInterpolator()).start();

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView tv = new TextView(ctx);
        tv.setText("Photo Pro • " + title);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(tv);

        TextView checkBtn = new TextView(ctx);
        checkBtn.setText("✓");
        checkBtn.setTextColor(Color.WHITE);
        checkBtn.setTextSize(17f);
        checkBtn.setTypeface(Typeface.DEFAULT_BOLD);
        checkBtn.setPadding(dp(ctx, 14), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        checkBtn.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(checkBtn);
        sheet.addView(hdr);

        PhotoEditorEngine.PhotoState st = pe.getState();

        if ("Adjust".equals(title)) {
            pe.pushUndoSnapshot();
            addLiveAdjustSlider(ctx, sheet, "Brightness", Math.round((st.brightness / 2.2f) + 50f), p -> {
                st.brightness = (p - 50) * 2.2f;
                refreshPhotoPreview(pe, previewView, cb);
            });
            addLiveAdjustSlider(ctx, sheet, "Contrast", Math.round((st.contrast - 0.4f) * 80f), p -> {
                st.contrast = 0.4f + (p / 80f);
                refreshPhotoPreview(pe, previewView, cb);
            });
            addLiveAdjustSlider(ctx, sheet, "Saturation", Math.round(st.saturation * 50f), p -> {
                st.saturation = p / 50f;
                refreshPhotoPreview(pe, previewView, cb);
            });
            addLiveAdjustSlider(ctx, sheet, "Warmth", Math.round((st.warmth / 1.4f) + 50f), p -> {
                st.warmth = (p - 50) * 1.4f;
                refreshPhotoPreview(pe, previewView, cb);
            });
        } else if ("Filters".equals(title)) {
            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));
            String[] pFilters = {"Natural", "Kodak Warm", "Cyber Neon", "B&W Noir", "High Contrast", "Vintage Sepia"};
            for (int i = 0; i < pFilters.length; i++) {
                final int idx = i;
                row.addView(makeSheetChip(ctx, pFilters[i], () -> {
                    pe.pushUndoSnapshot();
                    st.filterIndex = idx;
                    refreshPhotoPreview(pe, previewView, cb);
                }));
            }
            hs.addView(row);
            sheet.addView(hs);
        } else if ("Crop/Flip".equals(title)) {
            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));
            String[] crops = {"Original", "1:1 Square", "4:5 Portrait", "9:16 Story", "16:9 Wide", "4:3 Classic"};
            int[] cropMap = {0, 1, 5, 2, 3, 4};
            for (int i = 0; i < crops.length; i++) {
                final int cCode = cropMap[i];
                row.addView(makeSheetChip(ctx, crops[i], () -> {
                    pe.pushUndoSnapshot();
                    st.cropIndex = cCode;
                    refreshPhotoPreview(pe, previewView, cb);
                }));
            }
            row.addView(makeSheetChip(ctx, "↻ Rotate 90°", () -> {
                pe.pushUndoSnapshot();
                st.rotationDeg = (st.rotationDeg + 90) % 360;
                refreshPhotoPreview(pe, previewView, cb);
            }));
            hs.addView(row);
            sheet.addView(hs);
        } else if ("Bokeh/FX".equals(title)) {
            pe.pushUndoSnapshot();
            addLiveAdjustSlider(ctx, sheet, "DSLR Bokeh", Math.round((st.bokehStrength / 20f) * 100f), p -> {
                st.bokehStrength = Math.round((p / 100f) * 20f);
                st.blurRadius = 0;
                refreshPhotoPreview(pe, previewView, cb);
            });
            addLiveAdjustSlider(ctx, sheet, "HDR Boost", Math.round(st.hdrBoost * 100f), p -> {
                st.hdrBoost = p / 100f;
                refreshPhotoPreview(pe, previewView, cb);
            });
            addLiveAdjustSlider(ctx, sheet, "Vignette", Math.round(st.vignette * 100f), p -> {
                st.vignette = p / 100f;
                refreshPhotoPreview(pe, previewView, cb);
            });
        } else if ("HSL/Tone".equals(title)) {
            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));
            String[] hslOpts = {"HSL Off", "Warm Reds", "Emerald Greens", "Cyber Blues", "Golden Skin"};
            for (int i = 0; i < hslOpts.length; i++) {
                final int hIdx = i;
                row.addView(makeSheetChip(ctx, hslOpts[i], () -> {
                    pe.pushUndoSnapshot();
                    st.hslPreset = hIdx;
                    refreshPhotoPreview(pe, previewView, cb);
                }));
            }
            hs.addView(row);
            sheet.addView(hs);
        } else if ("Text/Grade".equals(title)) {
            EditText et = new EditText(ctx);
            et.setHint("Enter watermark or text on photo...");
            et.setText(st.watermarkText);
            et.setTextColor(Color.WHITE);
            et.setHintTextColor(Color.parseColor("#9CA3AF"));
            sheet.addView(et);

            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout btnRow = new LinearLayout(ctx);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            btnRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 2));
            btnRow.addView(makeSheetChip(ctx, "✓ Apply Text", () -> {
                if (cb != null) cb.onApplyPhotoText(et.getText().toString().trim());
                sheet.setVisibility(View.GONE);
            }));
            btnRow.addView(makeSheetChip(ctx, "↺ Reset All", () -> {
                Bitmap resetBmp = pe.resetAll();
                if (previewView != null && resetBmp != null) previewView.setImageBitmap(resetBmp);
                if (cb != null) cb.onPhotoUpdated();
            }));
            hs.addView(btnRow);
            sheet.addView(hs);
        }
    }

    public static void openAudioSheet(Context ctx, LinearLayout sheet, StudioDockCallback cb) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);
        sheet.setAlpha(0f);
        sheet.animate().alpha(1f).setDuration(150).setInterpolator(new DecelerateInterpolator()).start();

        LinearLayout hdr = new LinearLayout(ctx);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);

        TextView tv = new TextView(ctx);
        tv.setText("Audio & Music Studio");
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(14f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hdr.addView(tv);

        TextView browseBtn = new TextView(ctx);
        browseBtn.setText("📂 Browse");
        browseBtn.setTextColor(Color.parseColor("#38BDF8"));
        browseBtn.setTextSize(12f);
        browseBtn.setTypeface(Typeface.DEFAULT_BOLD);
        browseBtn.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 10), dp(ctx, 2));
        browseBtn.setOnClickListener(v -> { if (cb != null) cb.onAttachAudio(); });
        hdr.addView(browseBtn);

        TextView checkBtn = new TextView(ctx);
        checkBtn.setText("✕");
        checkBtn.setTextColor(Color.WHITE);
        checkBtn.setTextSize(16f);
        checkBtn.setPadding(dp(ctx, 10), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        checkBtn.setOnClickListener(v -> {
            stopAudioPreview();
            sheet.setVisibility(View.GONE);
        });
        hdr.addView(checkBtn);
        sheet.addView(hdr);

        HorizontalScrollView ctrlScroll = new HorizontalScrollView(ctx);
        ctrlScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout audCtrlRow = new LinearLayout(ctx);
        audCtrlRow.setOrientation(LinearLayout.HORIZONTAL);
        audCtrlRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 4));
        audCtrlRow.addView(makeSheetChip(ctx, "🟡 Beats Studio", () -> openBeatsSheet(ctx, sheet, cb)));
        audCtrlRow.addView(makeSheetChip(ctx, "🎚 Fade In/Out", () -> {
            RealEditorStateBinder.SHARED_VIDEO_CFG.audioFadeInOut = !RealEditorStateBinder.SHARED_VIDEO_CFG.audioFadeInOut;
            Toast.makeText(ctx, "Audio Fade: " + (RealEditorStateBinder.SHARED_VIDEO_CFG.audioFadeInOut ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
        }));
        audCtrlRow.addView(makeSheetChip(ctx, "✨ Enhance Voice", () -> {
            RealEditorStateBinder.applyToVideoConfig("aud_fx_eq", "Podcast Clarity");
            Toast.makeText(ctx, "Voice Enhanced (Clarity EQ)", Toast.LENGTH_SHORT).show();
        }));
        audCtrlRow.addView(makeSheetChip(ctx, "🔊 Extract Audio", () -> {
            stopAudioPreview();
            sheet.setVisibility(View.GONE);
            if (cb != null) cb.onExtractAudio();
        }));
        audCtrlRow.addView(makeSheetChip(ctx, "🗑 Remove Audio", () -> {
            stopAudioPreview();
            sheet.setVisibility(View.GONE);
            if (cb != null) cb.onRemoveAudioTrack();
        }));
        ctrlScroll.addView(audCtrlRow);
        sheet.addView(ctrlScroll);

        addLiveAdjustSlider(ctx, sheet, "Music Vol", Math.round(RealEditorStateBinder.SHARED_VIDEO_CFG.externalVolume * 50f), p -> {
            RealEditorStateBinder.SHARED_VIDEO_CFG.externalVolume = p / 50f;
        });

        final String[] audTab = {"ALL"};
        final String[] audQuery = {""};
        final LinearLayout listContainer = new LinearLayout(ctx);
        listContainer.setOrientation(LinearLayout.VERTICAL);

        final List<File> extractedFiles = new ArrayList<>();
        collectAudioFiles(new File(ctx.getExternalFilesDir(null), "nexora_users"), extractedFiles, 0);
        collectAudioFiles(new File(ctx.getFilesDir(), "nexora_users"), extractedFiles, 0);

        final List<File> deviceFiles = new ArrayList<>();
        collectAudioFiles(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), deviceFiles, 0);
        collectAudioFiles(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), deviceFiles, 0);

        final Runnable rebuildAudioRows = () -> {
            listContainer.removeAllViews();
            List<File> pool = new ArrayList<>();
            if ("EXTRACTED".equals(audTab[0])) pool.addAll(extractedFiles);
            else if ("DEVICE".equals(audTab[0])) pool.addAll(deviceFiles);
            else {
                pool.addAll(extractedFiles);
                pool.addAll(deviceFiles);
            }
            String q = audQuery[0].trim().toLowerCase(Locale.US);
            List<File> filtered = new ArrayList<>();
            for (File f : pool) {
                if (q.isEmpty() || f.getName().toLowerCase(Locale.US).contains(q)) {
                    filtered.add(f);
                }
            }
            if (filtered.isEmpty()) {
                TextView noAud = new TextView(ctx);
                noAud.setText("No matching audio in " + audTab[0] + ". Tap 📂 Browse above.");
                noAud.setTextColor(Color.parseColor("#9CA3AF"));
                noAud.setTextSize(11f);
                noAud.setPadding(0, dp(ctx, 8), 0, dp(ctx, 6));
                listContainer.addView(noAud);
                return;
            }
            int maxShow = Math.min(filtered.size(), 25);
            for (int i = 0; i < maxShow; i++) {
                final File af = filtered.get(i);
                LinearLayout row = new LinearLayout(ctx);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(ctx, 5), 0, dp(ctx, 5));

                TextView playIc = new TextView(ctx);
                playIc.setText("▶");
                playIc.setTextColor(Color.WHITE);
                playIc.setTextSize(14f);
                playIc.setPadding(dp(ctx, 6), dp(ctx, 4), dp(ctx, 12), dp(ctx, 4));
                playIc.setOnClickListener(v -> {
                    try {
                        stopAudioPreview();
                        audioPreviewMp = new MediaPlayer();
                        audioPreviewMp.setDataSource(af.getAbsolutePath());
                        audioPreviewMp.prepare();
                        audioPreviewMp.start();
                        Toast.makeText(ctx, "Previewing: " + af.getName(), Toast.LENGTH_SHORT).show();
                    } catch (Exception ex) {
                        Toast.makeText(ctx, "Cannot preview file", Toast.LENGTH_SHORT).show();
                    }
                });
                row.addView(playIc);

                TextView nameTv = new TextView(ctx);
                nameTv.setText(af.getName());
                nameTv.setTextColor(Color.WHITE);
                nameTv.setTextSize(11.5f);
                nameTv.setSingleLine(true);
                nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(nameTv);

                TextView addPlus = new TextView(ctx);
                addPlus.setText("+");
                addPlus.setTextColor(Color.WHITE);
                addPlus.setTextSize(16f);
                addPlus.setTypeface(Typeface.DEFAULT_BOLD);
                addPlus.setGravity(Gravity.CENTER);
                addPlus.setPadding(dp(ctx, 12), dp(ctx, 2), dp(ctx, 12), dp(ctx, 2));
                GradientDrawable pBg = new GradientDrawable();
                pBg.setColor(Color.parseColor("#2563EB"));
                pBg.setCornerRadius(dp(ctx, 6));
                addPlus.setBackground(pBg);
                addPlus.setOnClickListener(v -> {
                    stopAudioPreview();
                    sheet.setVisibility(View.GONE);
                    if (cb != null) cb.onAttachSpecificAudio(af);
                });
                row.addView(addPlus);
                listContainer.addView(row);
            }
        };

        LinearLayout tabRow = new LinearLayout(ctx);
        tabRow.setOrientation(LinearLayout.HORIZONTAL);
        tabRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));
        tabRow.addView(makeSheetChip(ctx, "All (" + (extractedFiles.size() + deviceFiles.size()) + ")", () -> {
            audTab[0] = "ALL";
            rebuildAudioRows.run();
        }));
        tabRow.addView(makeSheetChip(ctx, "Extracted (" + extractedFiles.size() + ")", () -> {
            audTab[0] = "EXTRACTED";
            rebuildAudioRows.run();
        }));
        tabRow.addView(makeSheetChip(ctx, "Device (" + deviceFiles.size() + ")", () -> {
            audTab[0] = "DEVICE";
            rebuildAudioRows.run();
        }));
        sheet.addView(tabRow);

        EditText searchEt = new EditText(ctx);
        searchEt.setHint("Search audio (.mp3, .m4a, .wav)...");
        searchEt.setSingleLine(true);
        searchEt.setTextColor(Color.WHITE);
        searchEt.setHintTextColor(Color.parseColor("#9CA3AF"));
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {
                audQuery[0] = s != null ? s.toString() : "";
                rebuildAudioRows.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        sheet.addView(searchEt);

        ScrollView sv = new ScrollView(ctx);
        sv.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, 118)));
        sv.addView(listContainer);
        sheet.addView(sv);
        rebuildAudioRows.run();
    }

    private static void collectAudioFiles(File dir, List<File> out, int depth) {
        if (dir == null || !dir.exists() || depth > 3 || out.size() >= 100) return;
        File[] items = dir.listFiles();
        if (items == null) return;
        for (File f : items) {
            if (out.size() >= 100) break;
            if (f.isFile()) {
                String n = f.getName().toLowerCase(Locale.US);
                if (n.endsWith(".m4a") || n.endsWith(".mp3") || n.endsWith(".wav") || n.endsWith(".aac")) {
                    out.add(f);
                }
            } else if (f.isDirectory()) {
                collectAudioFiles(f, out, depth + 1);
            }
        }
    }

    private static void openVideoToolSheet(
            Context ctx,
            LinearLayout sheet,
            String toolId,
            String title,
            TextureView liveTextureView,
            Bitmap sampleFrame,
            StudioDockCallback cb
    ) {
        sheet.removeAllViews();
        sheet.setVisibility(View.VISIBLE);
        sheet.setAlpha(0f);
        sheet.animate().alpha(1f).setDuration(150).setInterpolator(new DecelerateInterpolator()).start();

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

        TextView checkBtn = new TextView(ctx);
        checkBtn.setText("✓");
        checkBtn.setTextColor(Color.WHITE);
        checkBtn.setTextSize(17f);
        checkBtn.setTypeface(Typeface.DEFAULT_BOLD);
        checkBtn.setPadding(dp(ctx, 14), dp(ctx, 2), dp(ctx, 6), dp(ctx, 2));
        checkBtn.setOnClickListener(v -> sheet.setVisibility(View.GONE));
        hdr.addView(checkBtn);
        sheet.addView(hdr);

        if ("clip_vol".equals(toolId)) {
            addLiveAdjustSlider(ctx, sheet, "Clip Volume", Math.round(RealEditorStateBinder.SHARED_VIDEO_CFG.originalVolume * 100f), p -> {
                float vol = p / 100f;
                RealEditorStateBinder.SHARED_VIDEO_CFG.originalVolume = vol;
                if (cb != null) cb.onLiveClipVolumeChanged(vol);
            });

        } else if ("autoclip".equals(toolId)) {
            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));
            int[] presets = {3, 5, 10, 15, 30, 60};
            for (int sec : presets) {
                row.addView(makeSheetChip(ctx, "✂ " + sec + "s Clips", () -> {
                    if (cb != null) cb.onAutoSplitSeconds(sec);
                    sheet.setVisibility(View.GONE);
                }));
            }
            hs.addView(row);
            sheet.addView(hs);

        } else if ("filters".equals(toolId)) {
            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(ctx, 8), 0, dp(ctx, 2));

            String[] filterNames = {"Natural", "Toasty", "Subtle", "Fresh", "Lively", "Crisp", "Noir"};
            for (int i = 0; i < filterNames.length; i++) {
                final int fIdx = i;
                final String fName = filterNames[i];
                row.addView(makeSheetChip(ctx, fName, () -> {
                    ProNleVisualKit.LIVE_VIDEO_GRADE.filterIndex = fIdx;
                    RealEditorStateBinder.SHARED_VIDEO_CFG.filterPreset = fIdx;
                    ProNleVisualKit.applyLiveGradeToTextureView(liveTextureView, ProNleVisualKit.LIVE_VIDEO_GRADE);
                    Toast.makeText(ctx, "Filter: " + fName, Toast.LENGTH_SHORT).show();
                }));
            }
            hs.addView(row);
            sheet.addView(hs);

        } else if ("adjust".equals(toolId)) {
            if ("Opacity".equals(title) && liveTextureView != null) {
                addLiveAdjustSlider(ctx, sheet, "Opacity", Math.round(liveTextureView.getAlpha() * 100f), p -> {
                    liveTextureView.setAlpha(Math.max(0.05f, p / 100f));
                });
            }
            addLiveAdjustSlider(ctx, sheet, "Brightness", 50, p -> {
                ProNleVisualKit.LIVE_VIDEO_GRADE.brightness = (p - 50) * 1.5f;
                ProNleVisualKit.applyLiveGradeToTextureView(liveTextureView, ProNleVisualKit.LIVE_VIDEO_GRADE);
            });
            addLiveAdjustSlider(ctx, sheet, "Contrast", 50, p -> {
                ProNleVisualKit.LIVE_VIDEO_GRADE.contrast = 0.5f + (p / 65f);
                ProNleVisualKit.applyLiveGradeToTextureView(liveTextureView, ProNleVisualKit.LIVE_VIDEO_GRADE);
            });
            addLiveAdjustSlider(ctx, sheet, "Saturation", 50, p -> {
                ProNleVisualKit.LIVE_VIDEO_GRADE.saturation = p / 50f;
                ProNleVisualKit.applyLiveGradeToTextureView(liveTextureView, ProNleVisualKit.LIVE_VIDEO_GRADE);
            });

        } else if ("speed".equals(toolId)) {
            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));
            float[] speeds = {0.25f, 0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f};
            for (float sp : speeds) {
                row.addView(makeSheetChip(ctx, sp + "x", () -> {
                    RealEditorStateBinder.SHARED_VIDEO_CFG.speedFactor = sp;
                    if (cb != null) cb.onLiveVideoSpeedChanged(sp);
                    Toast.makeText(ctx, "Speed: " + sp + "x", Toast.LENGTH_SHORT).show();
                }));
            }
            hs.addView(row);
            sheet.addView(hs);

        } else if ("audio".equals(toolId) || "voice".equals(toolId) || "audio_fx".equals(toolId)) {
            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));
            row.addView(makeSheetChip(ctx, "🎵 Device Sounds", () -> openAudioSheet(ctx, sheet, cb)));
            row.addView(makeSheetChip(ctx, "🔊 Extract Audio", () -> { if (cb != null) cb.onExtractAudio(); }));
            row.addView(makeSheetChip(ctx, "🎙 Podcast EQ", () -> {
                RealEditorStateBinder.applyToVideoConfig("aud_fx_eq", "Podcast Clarity");
                Toast.makeText(ctx, "Podcast EQ enabled", Toast.LENGTH_SHORT).show();
            }));
            row.addView(makeSheetChip(ctx, "🔈 Deep Bass", () -> {
                RealEditorStateBinder.applyToVideoConfig("aud_fx_eq", "Deep Bass Voice");
                Toast.makeText(ctx, "Deep Bass enabled", Toast.LENGTH_SHORT).show();
            }));
            hs.addView(row);
            sheet.addView(hs);

        } else if ("text".equals(toolId) || "captions".equals(toolId)) {
            EditText et = new EditText(ctx);
            et.setHint("text".equals(toolId) ? "Enter title / watermark text..." : "Enter subtitle / caption line...");
            et.setTextColor(Color.WHITE);
            et.setHintTextColor(Color.parseColor("#9CA3AF"));
            sheet.addView(et);

            Button btn = new Button(ctx);
            btn.setText("text".equals(toolId) ? "Apply Text" : "+ Add Caption");
            btn.setTextColor(Color.BLACK);
            btn.setBackgroundColor(Color.WHITE);
            btn.setOnClickListener(v -> {
                String txt = et.getText().toString().trim();
                if (txt.isEmpty()) return;
                if ("text".equals(toolId)) {
                    if (liveTextureView == null) {
                        if (cb != null) cb.onApplyPhotoText(txt);
                    } else {
                        RealEditorStateBinder.SHARED_VIDEO_CFG.watermarkText = txt;
                        if (cb != null) cb.onAddSubtitleText(txt);
                    }
                } else if (cb != null) {
                    cb.onAddSubtitleText(txt);
                }
                sheet.setVisibility(View.GONE);
            });
            sheet.addView(btn);

            if (liveTextureView != null && cb != null) {
                LinearLayout styleRow = new LinearLayout(ctx);
                styleRow.setOrientation(LinearLayout.HORIZONTAL);
                styleRow.setPadding(0, dp(ctx, 6), 0, dp(ctx, 2));
                styleRow.addView(makeSheetChip(ctx, "⬜ White", () -> cb.onStyleLiveText(Color.WHITE, false, 18f)));
                styleRow.addView(makeSheetChip(ctx, "🟨 Yellow", () -> cb.onStyleLiveText(Color.parseColor("#FACC15"), false, 20f)));
                styleRow.addView(makeSheetChip(ctx, "⬛ Dark Box", () -> cb.onStyleLiveText(Color.WHITE, true, 18f)));
                styleRow.addView(makeSheetChip(ctx, "🟥 Neon Pink", () -> cb.onStyleLiveText(Color.parseColor("#FB7185"), true, 21f)));
                sheet.addView(styleRow);
            }

        } else if ("effects".equals(toolId)) {
            LinearLayout catRow = new LinearLayout(ctx);
            catRow.setOrientation(LinearLayout.HORIZONTAL);
            catRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 6));

            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            final LinearLayout cardRow = new LinearLayout(ctx);
            cardRow.setOrientation(LinearLayout.HORIZONTAL);
            cardRow.setPadding(0, dp(ctx, 4), 0, dp(ctx, 4));

            final Runnable[] populateFxCards = new Runnable[1];
            populateFxCards[0] = () -> {
                cardRow.removeAllViews();
                List<String[]> fxCards = ProEffectsTransitionsCatalog.EFFECTS_BY_CAT.get(ACTIVE_EFFECT_CATEGORY);
                if (fxCards == null) fxCards = ProEffectsTransitionsCatalog.EFFECTS_BY_CAT.get("Basic");
                for (String[] fc : fxCards) {
                    final String fx = fc[1];
                    LinearLayout card = new LinearLayout(ctx);
                    card.setOrientation(LinearLayout.VERTICAL);
                    card.setGravity(Gravity.CENTER);
                    card.setPadding(dp(ctx, 8), dp(ctx, 8), dp(ctx, 8), dp(ctx, 8));
                    GradientDrawable cBg = new GradientDrawable();
                    cBg.setColor(Color.parseColor("#1E222D"));
                    cBg.setCornerRadius(dp(ctx, 10));
                    cBg.setStroke(fx.equals(ACTIVE_LIVE_EFFECT) ? dp(ctx, 2) : 1,
                            fx.equals(ACTIVE_LIVE_EFFECT) ? Color.parseColor("#38BDF8") : Color.parseColor("#374151"));
                    card.setBackground(cBg);
                    LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(ctx, 76), dp(ctx, 64));
                    cLp.setMargins(0, 0, dp(ctx, 8), 0);
                    card.setLayoutParams(cLp);

                    TextView ic = new TextView(ctx);
                    ic.setText(fc[0]);
                    ic.setTextColor(Color.parseColor("#38BDF8"));
                    ic.setTextSize(15f);
                    ic.setGravity(Gravity.CENTER);
                    card.addView(ic);

                    TextView lb = new TextView(ctx);
                    lb.setText(fx);
                    lb.setTextColor(Color.WHITE);
                    lb.setTextSize(9.5f);
                    lb.setSingleLine(true);
                    lb.setGravity(Gravity.CENTER);
                    card.addView(lb);

                    card.setOnClickListener(v -> {
                        if ("Apply Fade All".equals(fx)) {
                            if (cb != null) cb.onApplyTransitionToAll("FADE");
                            return;
                        }
                        ACTIVE_LIVE_EFFECT = fx;
                        if ("None".equals(fx)) {
                            IS_EFFECT_SELECTED = false;
                            ProNleEffectState.clearEffect();
                            RealEditorStateBinder.applyToVideoConfig("fx_pack", "None");
                            if (cb != null) cb.onApplyTransition("NONE");
                        } else {
                            IS_EFFECT_SELECTED = true;
                            ACTIVE_FX_DURATION_MS = Math.min(Math.max(1500L, ACTIVE_TOTAL_MS / 2L), 4000L);
                            ProNleEffectState.setActiveEffect(fx);
                            ProNleEffectState.effectStartMs = Math.max(0L, Math.min(Math.max(0L, ACTIVE_TOTAL_MS - 500L), ACTIVE_PLAYHEAD_MS));
                            ProNleEffectState.effectEndMs = Math.min(ACTIVE_TOTAL_MS, ProNleEffectState.effectStartMs + ACTIVE_FX_DURATION_MS);
                            ProNleEffectState.intensity = ACTIVE_FX_INTENSITY * 100f;
                            ProNleEffectState.speed = ACTIVE_FX_SPEED;
                            if ("Black Fade".equals(fx) || "Black Flash 2".equals(fx)) {
                                // keep clip transition untouched
                            } else if ("Diamond Zoom".equals(fx)) {
                                // keep clip transition untouched
                            } else if ("Shake".equals(fx) || "Retro Flicker".equals(fx)) {
                                RealEditorStateBinder.applyToVideoConfig("fx_pack", "RGB Glitch");
                                // keep clip transition untouched
                            } else {
                                RealEditorStateBinder.applyToVideoConfig("fx_pack", "Neon Edge");
                                // keep clip transition untouched
                            }
                        }
                        if (cb != null) cb.onLiveEffectChanged(fx);
                        sheet.setVisibility(View.GONE);
                    });
                    cardRow.addView(card);
                }
            };

            for (String cat : ProEffectsTransitionsCatalog.EFFECTS_BY_CAT.keySet()) {
                View chipView = makeSheetChip(ctx, cat, () -> {
                    ACTIVE_EFFECT_CATEGORY = cat;
                    populateFxCards[0].run();
                });
                if (cat.equals(ACTIVE_EFFECT_CATEGORY) && chipView.getBackground() instanceof GradientDrawable) {
                    GradientDrawable gd = (GradientDrawable) chipView.getBackground();
                    gd.setStroke(dp(ctx, 2), Color.parseColor("#38BDF8"));
                }
                catRow.addView(chipView);
            }
            sheet.addView(catRow);
            populateFxCards[0].run();
            hs.addView(cardRow);
            sheet.addView(hs);

        } else if ("ratio".equals(toolId)) {
            HorizontalScrollView hs = new HorizontalScrollView(ctx);
            hs.setHorizontalScrollBarEnabled(false);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(ctx, 8), 0, dp(ctx, 4));
            String[] ratios = {"Original", "9:16 Reels", "16:9 YouTube", "1:1 Square", "Rotate 90°", "Flip H"};
            for (String rt : ratios) {
                row.addView(makeSheetChip(ctx, rt, () -> {
                    RealEditorStateBinder.applyToVideoConfig("v_transform", rt);
                    if (cb != null) cb.onAspectRatioChanged(rt);
                }));
            }
            hs.addView(row);
            sheet.addView(hs);
        }
    }

    private static TextView makeBackArrow(Context ctx, Runnable onBack) {
        TextView backArrow = new TextView(ctx);
        backArrow.setText("‹");
        backArrow.setTextColor(Color.WHITE);
        backArrow.setTextSize(22f);
        backArrow.setTypeface(Typeface.DEFAULT_BOLD);
        backArrow.setGravity(Gravity.CENTER);
        GradientDrawable bBg = new GradientDrawable();
        bBg.setColor(Color.parseColor("#1F2430"));
        bBg.setCornerRadius(dp(ctx, 8));
        backArrow.setBackground(bBg);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(ctx, 44), dp(ctx, 46));
        bLp.setMargins(dp(ctx, 2), 0, dp(ctx, 6), 0);
        backArrow.setLayoutParams(bLp);
        backArrow.setOnClickListener(v -> { if (onBack != null) onBack.run(); });
        return backArrow;
    }

    private static void addLiveAdjustSlider(Context ctx, LinearLayout parent, String name, int init, java.util.function.IntConsumer onSlide) {
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(ctx, 4), 0, dp(ctx, 2));

        TextView lbl = new TextView(ctx);
        lbl.setText(name);
        lbl.setTextColor(Color.parseColor("#D1D5DB"));
        lbl.setTextSize(11.5f);
        lbl.setWidth(dp(ctx, 82));
        row.addView(lbl);

        SeekBar sb = new SeekBar(ctx);
        sb.setMax(100);
        sb.setProgress(Math.max(0, Math.min(100, init)));
        sb.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                if (u && onSlide != null) onSlide.accept(p);
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        row.addView(sb);
        parent.addView(row);
    }

    private static View makeEditsIconItem(Context ctx, String iconType, String label, Runnable onClick) {
        LinearLayout item = new LinearLayout(ctx);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(ctx, 68), dp(ctx, 50));
        iLp.setMargins(dp(ctx, 2), 0, dp(ctx, 2), 0);
        item.setLayoutParams(iLp);
        item.setPadding(dp(ctx, 3), dp(ctx, 4), dp(ctx, 3), dp(ctx, 4));
        item.setClickable(true);
        item.setFocusable(true);

        ProNleVisualKit.VectorIconView icon = new ProNleVisualKit.VectorIconView(ctx, iconType, Color.WHITE);
        icon.setClickable(false);
        item.addView(icon, new LinearLayout.LayoutParams(dp(ctx, 21), dp(ctx, 21)));

        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(9.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        tv.setClickable(false);
        tv.setPadding(0, dp(ctx, 4), 0, 0);
        item.addView(tv);

        item.setOnClickListener(v -> { if (onClick != null) onClick.run(); });
        return item;
    }

    private static View makeSheetChip(Context ctx, String text, Runnable onClick) {
        TextView chip = new TextView(ctx);
        chip.setText(text);
        chip.setTextColor(Color.WHITE);
        chip.setTextSize(11.5f);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setGravity(Gravity.CENTER);
        chip.setMinHeight(dp(ctx, 44));
        chip.setMinWidth(dp(ctx, 48));
        chip.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#232734"));
        bg.setCornerRadius(dp(ctx, 10));
        bg.setStroke(1, Color.parseColor("#374151"));
        chip.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, dp(ctx, 8), 0);
        chip.setLayoutParams(lp);
        chip.setOnClickListener(v -> { if (onClick != null) onClick.run(); });
        return chip;
    }
}
