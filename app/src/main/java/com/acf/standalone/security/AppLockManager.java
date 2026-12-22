package com.acf.standalone.security;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

public final class AppLockManager {
    public static final int REQ_DEVICE_UNLOCK = 2005;
    private static final String KEY_LOCK_ENABLED = "security_app_lock_enabled";
    private final SharedPreferences prefs;
    private boolean unlockedForSession = false;
    private boolean promptInFlight = false;

    public AppLockManager(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    public boolean isEnabled() {
        return prefs.getBoolean(KEY_LOCK_ENABLED, false);
    }

    public boolean isDeviceSecure(Context ctx) {
        KeyguardManager km = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
        return km != null && km.isKeyguardSecure();
    }

    public String setEnabled(Context ctx, boolean enable) {
        if (enable && !isDeviceSecure(ctx)) {
            prefs.edit().putBoolean(KEY_LOCK_ENABLED, false).apply();
            return "Device PIN, Pattern, or Fingerprint is not set in Android Settings. Set a screen lock first.";
        }
        prefs.edit().putBoolean(KEY_LOCK_ENABLED, enable).apply();
        if (enable) unlockedForSession = true;
        return enable ? "Security App Lock enabled" : "Security App Lock disabled";
    }

    public boolean resetLockWhenDeviceUnsecured(Context ctx) {
        if (isEnabled() && !isDeviceSecure(ctx)) {
            prefs.edit().putBoolean(KEY_LOCK_ENABLED, false).apply();
            unlockedForSession = true;
            promptInFlight = false;
            return true;
        }
        return false;
    }

    public void onAppBackgrounded() {
        unlockedForSession = false;
    }

    public boolean shouldBlockAccess(Context ctx) {
        if (!isEnabled()) return false;
        if (!isDeviceSecure(ctx)) {
            // Prevent permanent lockout if user removed Android device PIN/Pattern in system settings
            resetLockWhenDeviceUnsecured(ctx);
            return false;
        }
        return !unlockedForSession;
    }

    public boolean requestUnlockIfNeeded(Activity activity) {
        if (!shouldBlockAccess(activity)) return false;
        if (promptInFlight) return true;
        KeyguardManager km = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
        if (km == null || !km.isKeyguardSecure()) {
            resetLockWhenDeviceUnsecured(activity);
            return false;
        }
        Intent intent = km.createConfirmDeviceCredentialIntent(
                "NEXORA AI Security Lock",
                "Verify your phone PIN, pattern, or fingerprint to continue"
        );
        if (intent != null) {
            promptInFlight = true;
            activity.startActivityForResult(intent, REQ_DEVICE_UNLOCK);
        }
        return true;
    }

    public boolean handleActivityResult(int requestCode, int resultCode) {
        if (requestCode != REQ_DEVICE_UNLOCK) return false;
        promptInFlight = false;
        unlockedForSession = (resultCode == Activity.RESULT_OK);
        return true;
    }
}
