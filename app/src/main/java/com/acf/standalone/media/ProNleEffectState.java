package com.acf.standalone.media;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ProNleEffectState
 *
 * Shared, thread-safe state for the purple "Main video | Effect" bar, the
 * CapCut-style beats panel, the transition picker and the seek-lock used by
 * the timeline scrubber. Model (ProNleWorkspaceBuilder) and canvas
 * (ProNleVisualKit) both read from here so they never disagree.
 */
public final class ProNleEffectState {

    public static final String EFFECT_NONE = "none";

    public static volatile String activeEffect = EFFECT_NONE;
    public static volatile float intensity = 60f;   /* 0..100 */
    public static volatile float speed = 1.0f;      /* 0.25..3.0 */
    public static volatile long effectStartMs = 0L;
    public static volatile long effectEndMs = 3000L;
    public static volatile String effectLayer = "Main video";
    public static volatile String effectObjectTarget = "All";
    public static volatile String transitionId = "none";

    private static final List BEATS = Collections.synchronizedList(new ArrayList());
    public static volatile float beatStrength = 50f;   /* 0..100 Light -> Intense */
    public static volatile boolean autoGenerate = false;

    public static volatile long lastUserSeekMs = 0L;
    public static final long SEEK_LOCK_MS = 450L;

    private ProNleEffectState() {}

    public static boolean hasEffect() {
        return activeEffect != null && !EFFECT_NONE.equals(activeEffect) && !"None".equalsIgnoreCase(activeEffect);
    }

    public static boolean isEffectActiveAt(long ms) {
        if (!hasEffect()) return false;
        if (effectEndMs <= effectStartMs) return true;
        return ms >= effectStartMs && ms <= effectEndMs;
    }

    public static void setActiveEffect(String id) {
        activeEffect = (id == null || id.trim().isEmpty()) ? EFFECT_NONE : id.trim();
    }

    public static void clearEffect() {
        activeEffect = EFFECT_NONE;
        intensity = 60f;
        speed = 1.0f;
        effectStartMs = 0L;
        effectEndMs = 3000L;
        effectLayer = "Main video";
        effectObjectTarget = "All";
    }

    public static void markUserSeek(long ms) {
        lastUserSeekMs = ms < 0L ? 0L : ms;
    }

    public static boolean isSeekLocked() {
        return (System.currentTimeMillis() - lastUserSeekMs) < SEEK_LOCK_MS;
    }

    public static List snapshotBeats() {
        synchronized (BEATS) {
            return new ArrayList(BEATS);
        }
    }

    public static void setBeats(List in) {
        synchronized (BEATS) {
            BEATS.clear();
            if (in != null) {
                for (int i = 0; i < in.size(); i++) {
                    Object v = in.get(i);
                    if (v instanceof Long && ((Long) v).longValue() >= 0L) BEATS.add(v);
                }
            }
            Collections.sort(BEATS);
        }
    }

    public static void addBeat(long ms) {
        if (ms < 0L) ms = 0L;
        synchronized (BEATS) {
            for (int i = 0; i < BEATS.size(); i++) {
                if (Math.abs(((Long) BEATS.get(i)).longValue() - ms) < 40L) return;
            }
            BEATS.add(Long.valueOf(ms));
            Collections.sort(BEATS);
        }
    }

    public static void removeBeatNear(long ms, long tolerance) {
        synchronized (BEATS) {
            int best = -1;
            long bestDelta = Long.MAX_VALUE;
            for (int i = 0; i < BEATS.size(); i++) {
                long d = Math.abs(((Long) BEATS.get(i)).longValue() - ms);
                if (d <= tolerance && d < bestDelta) {
                    bestDelta = d;
                    best = i;
                }
            }
            if (best >= 0) BEATS.remove(best);
        }
    }

    public static boolean hasBeatNear(long ms, long tolerance) {
        synchronized (BEATS) {
            for (int i = 0; i < BEATS.size(); i++) {
                if (Math.abs(((Long) BEATS.get(i)).longValue() - ms) <= tolerance) return true;
            }
        }
        return false;
    }

    public static void clearBeats() {
        synchronized (BEATS) { BEATS.clear(); }
    }
}
