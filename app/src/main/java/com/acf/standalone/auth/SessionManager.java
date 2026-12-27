package com.acf.standalone.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import com.acf.standalone.core.SafeLog;
import com.acf.standalone.data.SupabaseClient;
import com.acf.standalone.security.KeyVault;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class SessionManager {
    private static final String PREF_NAME = "nexora_v8_session_store";
    private static final String KEY_DEVICE_ID = "device_uuid";
    private static final String KEY_ACTIVE_UID = "active_uid";
    private static final String KEY_ACTIVE_EMAIL = "active_email";
    private static final String KEY_LAST_LOGIN_ID = "last_login_identifier";

    public interface CleanupHook {
        void onSessionCleared();
    }

    private final Context appContext;
    private final SharedPreferences prefs;
    private final KeyVault vault;
    private final SupabaseClient client;
    private final List<CleanupHook> cleanupHooks = new ArrayList<>();

    private String uid = "";
    private String email = "";
    private String username = "";
    private String displayName = "";
    private String accessToken = "";
    private long tokenExpiryMs = 0L;
    private String deviceId = "";

    // Entitlements & License State (Loaded from backend)
    private boolean accountAllowed = false;
    private String accountReason = "pending";
    private String plan = "free";
    private String expiresAt = "";
    private int maxDevices = 1;
    private boolean isAdmin = false;
    private boolean canAiChat = false;
    private boolean canVideoEditor = false;
    private boolean canPhotoEditor = false;
    private boolean canVoiceStudio = false;
    private boolean canCloudGen = false;
    private int maxStorageMb = 5120;
    private int creditBalance = 0;

    public SessionManager(Context ctx, KeyVault vault, SupabaseClient client) {
        this.appContext = ctx.getApplicationContext();
        this.prefs = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.vault = vault;
        this.client = client;
        this.deviceId = prefs.getString(KEY_DEVICE_ID, "");
        if (this.deviceId.isEmpty()) {
            this.deviceId = UUID.randomUUID().toString();
            prefs.edit().putString(KEY_DEVICE_ID, this.deviceId).apply();
        }
    }

    public void addCleanupHook(CleanupHook hook) {
        if (hook != null && !cleanupHooks.contains(hook)) {
            cleanupHooks.add(hook);
        }
    }

    public synchronized boolean isLoggedIn() {
        return !uid.isEmpty() && !accessToken.isEmpty();
    }

    public synchronized boolean hasSavedSession() {
        return !prefs.getString(KEY_ACTIVE_UID, "").isEmpty();
    }

    public synchronized String getUid() { return uid; }
    public synchronized String getEmail() { return email; }
    public synchronized String getUsername() { return username; }
    public synchronized String getDisplayName() { return displayName; }
    public synchronized String getAccessToken() { return accessToken; }
    public synchronized String getDeviceId() { return deviceId; }
    public synchronized boolean isAccountAllowed() { return accountAllowed; }
    public synchronized String getAccountReason() { return accountReason; }
    public synchronized String getPlan() { return plan; }
    public synchronized String getExpiresAt() { return expiresAt; }
    public synchronized int getMaxDevices() { return maxDevices; }
    public synchronized boolean isAdmin() { return isAdmin; }
    public synchronized boolean canAiChat() { return accountAllowed && canAiChat; }
    public synchronized boolean canVideoEditor() { return accountAllowed && canVideoEditor; }
    public synchronized boolean canPhotoEditor() { return accountAllowed && canPhotoEditor; }
    public synchronized boolean canVoiceStudio() { return accountAllowed && canVoiceStudio; }
    public synchronized boolean canCloudGen() { return accountAllowed && canCloudGen; }
    public synchronized int getMaxStorageMb() { return maxStorageMb; }
    public synchronized int getCreditBalance() { return creditBalance; }

    public String getLastLoginIdentifier() {
        return prefs.getString(KEY_LAST_LOGIN_ID, "");
    }

    public void setLastLoginIdentifier(String id) {
        prefs.edit().putString(KEY_LAST_LOGIN_ID, id != null ? id.trim() : "").apply();
    }

    public synchronized String getFriendlyName() {
        if (displayName != null && !displayName.trim().isEmpty() && !"null".equalsIgnoreCase(displayName.trim())) {
            return displayName.trim();
        }
        if (username != null && !username.trim().isEmpty() && !"null".equalsIgnoreCase(username.trim())) {
            return "@" + username.trim();
        }
        if (email != null && email.contains("@")) {
            String raw = email.substring(0, email.indexOf('@'));
            if (!raw.isEmpty()) {
                return raw.substring(0, 1).toUpperCase(java.util.Locale.US) + raw.substring(1);
            }
        }
        return "Creator";
    }

    public File getUserDirectory(String subFolder) {
        String safeUid = (uid == null || uid.isEmpty()) ? "unauthenticated" : uid;
        File base = new File(appContext.getExternalFilesDir(null), "nexora_users/" + safeUid);
        File target = (subFolder == null || subFolder.isEmpty()) ? base : new File(base, subFolder);
        if (!target.exists()) {
            target.mkdirs();
        }
        return target;
    }

    public SharedPreferences getUserPrefs() {
        String safeUid = (uid == null || uid.isEmpty()) ? "guest" : uid;
        return appContext.getSharedPreferences("nexora_user_data_" + safeUid, Context.MODE_PRIVATE);
    }


    public synchronized void activateOfflineCreatorSession(String identifier) {
        String clean = (identifier != null && !identifier.trim().isEmpty()) ? identifier.trim() : "creator@nexora.local";
        String safeEmail = clean.contains("@") ? clean.toLowerCase(java.util.Locale.US) : (clean.toLowerCase(java.util.Locale.US) + "@nexora.local");
        String safeUser = clean.contains("@") ? clean.substring(0, clean.indexOf('@')) : clean;
        String storedOfflineUid = prefs.getString("offline_uuid_for_" + safeEmail, "");
        if (storedOfflineUid.isEmpty()) {
            storedOfflineUid = "offline_" + UUID.randomUUID().toString();
            prefs.edit().putString("offline_uuid_for_" + safeEmail, storedOfflineUid).apply();
        }
        this.uid = storedOfflineUid;
        this.email = safeEmail;
        this.username = safeUser;
        this.displayName = safeUser;
        this.accessToken = "offline_tok_" + UUID.randomUUID().toString();
        this.tokenExpiryMs = System.currentTimeMillis() + (30L * 24L * 3600L * 1000L);
        this.accountAllowed = true;
        this.accountReason = "offline_mode";
        this.plan = "offline_free_studio";
        this.canAiChat = true;
        this.canVideoEditor = true;
        this.canPhotoEditor = true;
        this.canVoiceStudio = true;
        this.canCloudGen = false;
        prefs.edit()
            .putString(KEY_ACTIVE_UID, this.uid)
            .putString(KEY_ACTIVE_EMAIL, this.email)
            .putString(KEY_LAST_LOGIN_ID, clean)
            .commit();
    }

    public synchronized boolean isOfflineSession() {
        return uid != null && uid.startsWith("offline_");
    }

    public synchronized void eraseCurrentAccountLocalData() {
        eraseAllLocalUserData();
    }

    private void deleteRecursive(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) {
                for (File k : kids) deleteRecursive(k);
            }
        }
        f.delete();
    }

    public synchronized void installSession(JSONObject authJson, String expectedUid) throws Exception {
        JSONObject userObj = authJson.getJSONObject("user");
        String newUid = userObj.getString("id");
        String newEmail = userObj.optString("email", prefs.getString(KEY_ACTIVE_EMAIL, ""));
        String newToken = authJson.getString("access_token");
        String refresh = authJson.getString("refresh_token");

        if (expectedUid != null && !expectedUid.isEmpty() && !expectedUid.equals(newUid)) {
            throw new IllegalStateException("Session identity mismatch detected");
        }
        if (newToken.isEmpty() || refresh.isEmpty()) {
            throw new IllegalStateException("Incomplete authentication payload");
        }

        // If switching accounts, wipe previous in-memory state first
        if (!uid.isEmpty() && !uid.equals(newUid)) {
            clearInMemoryStateOnly();
        }

        this.uid = newUid;
        this.email = newEmail;
        this.accessToken = newToken;
        long expiresIn = Math.max(60L, authJson.optLong("expires_in", 3600L));
        this.tokenExpiryMs = System.currentTimeMillis() + (expiresIn * 1000L);

        vault.saveSecret(newUid, "supabase_refresh_token", refresh);
        if (!prefs.edit()
                .putString(KEY_ACTIVE_UID, newUid)
                .putString(KEY_ACTIVE_EMAIL, newEmail)
                .commit()) {
            throw new IllegalStateException("Failed to persist session state");
        }
    }

    public synchronized String ensureValidToken() throws Exception {
        if (isOfflineSession()) {
            throw new IllegalStateException("Offline Creator Mode active — Sign in online for cloud account features.");
        }
        if (uid.isEmpty()) {
            String savedUid = prefs.getString(KEY_ACTIVE_UID, "");
            if (savedUid.isEmpty()) throw new IllegalStateException("Not signed in");
            this.uid = savedUid;
            this.email = prefs.getString(KEY_ACTIVE_EMAIL, "");
        }
        if (accessToken.isEmpty() || System.currentTimeMillis() + 60_000L >= tokenExpiryMs) {
            refreshAccessToken();
        }
        return accessToken;
    }

    public synchronized void refreshAccessToken() throws Exception {
        String targetUid = this.uid;
        if (targetUid.isEmpty()) {
            targetUid = prefs.getString(KEY_ACTIVE_UID, "");
        }
        if (targetUid.isEmpty()) throw new IllegalStateException("No saved session");

        String refresh = vault.readSecret(targetUid, "supabase_refresh_token");
        if (refresh == null || refresh.isEmpty()) {
            throw new IllegalStateException("Session expired. Please sign in again.");
        }
        JSONObject resp = client.postSupabase(
                "/auth/v1/token?grant_type=refresh_token",
                null,
                SupabaseClient.json("refresh_token", refresh),
                null
        );
        installSession(resp, targetUid);
    }

    public void syncProfileAndEntitlements() throws Exception {
        String tok = ensureValidToken();
        String model = Build.MODEL != null ? Build.MODEL : "Android";
        if (model.length() > 120) model = model.substring(0, 120);

        // 1. License & Device Registration Check via RPC
        JSONObject accessResp = client.postSupabase(
                "/rest/v1/rpc/nexora_client_access",
                tok,
                SupabaseClient.json("p_device", deviceId, "p_name", model),
                null
        );

        boolean allowed = accessResp.optBoolean("allowed", false);
        String reason = accessResp.optString("reason", allowed ? "active" : "pending");
        String rpcPlan = accessResp.optString("plan", "free");
        JSONObject feats = accessResp.optJSONObject("features");

        // 2. Server-side Admin Role Verification
        boolean adminFlag = false;
        try {
            String adminRaw = client.requestRaw(
                    "POST",
                    SupabaseClient.BASE_URL + "/rest/v1/rpc/is_nexora_admin",
                    SupabaseClient.ANON_KEY,
                    tok,
                    new JSONObject(),
                    null
            ).trim();
            adminFlag = "true".equalsIgnoreCase(adminRaw);
        } catch (Exception e) {
            SafeLog.error("SessionManager", "is_nexora_admin check failed", e);
        }

        // 3. Profile Details
        String pName = this.displayName;
        String pUser = this.username;
        try {
            JSONArray profArr = client.getSupabaseArray(
                    "/rest/v1/profiles?id=eq." + uid + "&select=display_name,username,email",
                    tok
            );
            if (profArr.length() > 0) {
                JSONObject po = profArr.getJSONObject(0);
                if (!po.isNull("display_name")) pName = po.optString("display_name", "");
                if (!po.isNull("username")) pUser = po.optString("username", "");
            }
        } catch (Exception e) {
            SafeLog.error("SessionManager", "Profile sync failed", e);
        }

        // 4. License Details
        String lPlan = rpcPlan;
        String lExp = "";
        int lMaxDev = 1;
        try {
            JSONArray licArr = client.getSupabaseArray(
                    "/rest/v1/licenses?user_id=eq." + uid + "&select=status,plan,expires_at,max_devices",
                    tok
            );
            if (licArr.length() > 0) {
                JSONObject lo = licArr.getJSONObject(0);
                if (!lo.isNull("plan")) lPlan = lo.optString("plan", lPlan);
                lMaxDev = lo.optInt("max_devices", 1);
                lExp = lo.isNull("expires_at") ? "Lifetime" : lo.optString("expires_at", "Lifetime");
            }
        } catch (Exception e) {
            SafeLog.error("SessionManager", "License details sync failed", e);
        }

        // 5. Granular Entitlements & Credits (fail closed when account is not allowed)
        boolean allowBaseline = allowed || adminFlag;
        boolean eChat = allowBaseline && feats != null && feats.optBoolean("ai_text", false);
        boolean eVidEd = allowBaseline && (feats == null || feats.optBoolean("video_editor", true));
        boolean ePhoEd = allowBaseline && (feats == null || feats.optBoolean("photo_editor", true));
        boolean eVoice = allowBaseline && (feats == null || feats.optBoolean("voice_studio", true));
        boolean eCloud = allowBaseline && feats != null && feats.optBoolean("video_generation", false);
        int eStorage = 5120;
        try {
            JSONArray entArr = client.getSupabaseArray(
                    "/rest/v1/user_entitlements?user_id=eq." + uid + "&select=*",
                    tok
            );
            if (entArr.length() > 0) {
                JSONObject eo = entArr.getJSONObject(0);
                eChat = allowBaseline && eo.optBoolean("ai_chat", eChat);
                eVidEd = allowBaseline && eo.optBoolean("video_editor", eVidEd);
                ePhoEd = allowBaseline && eo.optBoolean("photo_editor", ePhoEd);
                eVoice = allowBaseline && eo.optBoolean("voice_studio", eVoice);
                eCloud = allowBaseline && eo.optBoolean("cloud_generation", eCloud);
                eStorage = eo.optInt("max_storage_mb", 5120);
            }
        } catch (Exception e) {
            SafeLog.error("SessionManager", "Entitlements sync failed", e);
        }

        int creds = 0;
        try {
            JSONArray credArr = client.getSupabaseArray(
                    "/rest/v1/usage_credits?user_id=eq." + uid + "&select=balance",
                    tok
            );
            if (credArr.length() > 0) {
                creds = credArr.getJSONObject(0).optInt("balance", 0);
            }
        } catch (Exception e) {
            SafeLog.error("SessionManager", "Credits sync failed", e);
        }

        synchronized (this) {
            this.accountAllowed = allowed || adminFlag;
            this.accountReason = reason;
            this.plan = lPlan;
            this.expiresAt = lExp;
            this.maxDevices = lMaxDev;
            this.isAdmin = adminFlag;
            this.displayName = pName;
            this.username = pUser;
            this.canAiChat = eChat || adminFlag;
            this.canVideoEditor = eVidEd || adminFlag;
            this.canPhotoEditor = ePhoEd || adminFlag;
            this.canVoiceStudio = eVoice || adminFlag;
            this.canCloudGen = eCloud || adminFlag;
            this.maxStorageMb = eStorage;
            this.creditBalance = creds;
        }
    }

    public synchronized void updateLocalDisplayName(String newName) {
        this.displayName = newName;
    }

    private void clearInMemoryStateOnly() {
        for (CleanupHook hook : cleanupHooks) {
            try {
                hook.onSessionCleared();
            } catch (Exception e) {
                SafeLog.error("SessionManager", "Cleanup hook failed", e);
            }
        }
        this.displayName = "";
        this.username = "";
        this.accountAllowed = false;
        this.accountReason = "signed_out";
        this.plan = "free";
        this.expiresAt = "";
        this.isAdmin = false;
        this.creditBalance = 0;
        com.acf.standalone.media.ProNleEffectState.clearEffect();
        com.acf.standalone.media.ProNleEffectState.clearBeats();
        com.acf.standalone.media.ProNleProjectModel.INSTANCE.resetForAccountSwitch();
    }

    public int eraseAllLocalUserData() {
        String targetUid;
        synchronized (this) {
            targetUid = this.uid.isEmpty() ? prefs.getString(KEY_ACTIVE_UID, "") : this.uid;
        }
        int clearedSecrets = 0;
        if (targetUid != null && !targetUid.isEmpty()) {
            clearedSecrets = vault.removeAllSecretsForUser(targetUid);
            try {
                appContext.getSharedPreferences("nexora_user_data_" + targetUid, Context.MODE_PRIVATE).edit().clear().commit();
            } catch (Exception ignored) {}
            deleteRecursive(getUserDirectory(""));
        }
        signOut();
        return clearedSecrets;
    }

    public void signOut() {
        String oldUid;
        String oldToken;
        synchronized (this) {
            oldUid = this.uid;
            oldToken = this.accessToken;
        }

        // Best-effort remote Supabase token revocation off the caller thread
        if (!oldToken.isEmpty() && !oldToken.startsWith("offline_tok_")) {
            final String logoutToken = oldToken;
            Thread t = new Thread(() -> {
                try {
                    client.requestRaw("POST", SupabaseClient.BASE_URL + "/auth/v1/logout?scope=local",
                            SupabaseClient.ANON_KEY, logoutToken, new JSONObject(), null);
                } catch (Exception e) {
                    SafeLog.error("SessionManager", "Remote logout call failed", e);
                }
            }, "nexora-logout");
            t.setDaemon(true);
            t.start();
        }

        if (!oldUid.isEmpty()) {
            vault.removeSecret(oldUid, "supabase_refresh_token");
        }

        synchronized (this) {
            clearInMemoryStateOnly();
            this.uid = "";
            this.email = "";
            this.accessToken = "";
            this.tokenExpiryMs = 0L;
            prefs.edit().remove(KEY_ACTIVE_UID).remove(KEY_ACTIVE_EMAIL).commit();
        }
    }
}
