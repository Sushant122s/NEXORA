package com.acf.standalone.cloud;

import android.content.SharedPreferences;

import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.data.SupabaseClient;
import com.acf.standalone.security.KeyVault;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class CloudGenEngine {
    public static final String MODEL_T2V = "https://queue.fal.run/fal-ai/wan/v2.7/text-to-video";
    public static final String MODEL_T2I = "https://queue.fal.run/fal-ai/flux/schnell";

    private final SessionManager session;
    private final KeyVault vault;

    public CloudGenEngine(SessionManager session, KeyVault vault) {
        this.session = session;
        this.vault = vault;
    }

    private String jobPrefKey() {
        return "cloud_job_state_" + session.getUid();
    }

    public String getSavedJobRaw() {
        return session.getUserPrefs().getString(jobPrefKey(), "");
    }

    public String getSavedResultUrl() {
        return session.getUserPrefs().getString(jobPrefKey() + "_result_url", "");
    }

    public boolean isLastJobImage() {
        return session.getUserPrefs().getBoolean(jobPrefKey() + "_is_image", false);
    }

    public String getDetectedExtension() {
        String url = getSavedResultUrl().toLowerCase(java.util.Locale.US);
        if (url.contains(".png")) return "png";
        if (url.contains(".jpg") || url.contains(".jpeg")) return "jpg";
        if (url.contains(".webp")) return "webp";
        if (url.contains(".mp4")) return "mp4";
        return isLastJobImage() ? "png" : "mp4";
    }

    public void clearSavedJob() {
        session.getUserPrefs().edit()
                .remove(jobPrefKey())
                .remove(jobPrefKey() + "_result_url")
                .remove(jobPrefKey() + "_download_id")
                .apply();
    }

    public static String mapAspectRatioToFalImageSize(String ratio) {
        if ("16:9".equals(ratio)) return "landscape_16_9";
        if ("1:1".equals(ratio)) return "square_hd";
        return "portrait_16_9";
    }

    public JSONObject submitJob(boolean isImageMode, String prompt, String aspectRatio, String resolution, int durationSec) throws Exception {
        if (!session.canCloudGen()) {
            throw new IllegalStateException("Cloud AI Generation is disabled on your current plan.");
        }
        String cleanPrompt = prompt != null ? prompt.trim() : "";
        if (cleanPrompt.isEmpty() || cleanPrompt.length() > 4000) {
            throw new IllegalArgumentException("Prompt must be between 1 and 4000 characters.");
        }
        if (!getSavedJobRaw().isEmpty()) {
            throw new IllegalStateException("Resolve or clear your existing active job before submitting another.");
        }

        String falKey = vault.readSecret(session.getUid(), "fal_api_key");
        if (falKey == null || falKey.trim().isEmpty()) {
            throw new IllegalStateException("Save your fal.ai API key first.");
        }

        SharedPreferences up = session.getUserPrefs();
        if (!up.edit()
                .putString(jobPrefKey(), "uncertain")
                .putBoolean(jobPrefKey() + "_is_image", isImageMode)
                .putString(jobPrefKey() + "_last_prompt", cleanPrompt)
                .putString(jobPrefKey() + "_last_ratio", aspectRatio)
                .putString(jobPrefKey() + "_last_res", resolution)
                .remove(jobPrefKey() + "_result_url")
                .commit()) {
            throw new IllegalStateException("Failed to persist submission guard.");
        }

        String endpoint = isImageMode ? MODEL_T2I : MODEL_T2V;
        JSONObject payload = isImageMode
                ? SupabaseClient.json("prompt", cleanPrompt, "image_size", mapAspectRatioToFalImageSize(aspectRatio))
                : SupabaseClient.json("prompt", cleanPrompt, "aspect_ratio", aspectRatio, "resolution", resolution, "duration", durationSec);

        JSONObject resp = callFalQueue(endpoint, falKey.trim(), payload);
        if (!up.edit().putString(jobPrefKey(), resp.toString()).commit()) {
            throw new IllegalStateException("Job submitted on fal.ai, but local record save failed.");
        }
        return resp;
    }

    public JSONObject retryLastJob() throws Exception {
        SharedPreferences up = session.getUserPrefs();
        String lastPrompt = up.getString(jobPrefKey() + "_last_prompt", "");
        if (lastPrompt.isEmpty()) throw new IllegalStateException("No previous cloud job parameters to retry.");
        boolean wasImg = up.getBoolean(jobPrefKey() + "_is_image", false);
        String ratio = up.getString(jobPrefKey() + "_last_ratio", "9:16");
        String res = up.getString(jobPrefKey() + "_last_res", "720p");
        clearSavedJob();
        return submitJob(wasImg, lastPrompt, ratio, res, 5);
    }

    public String pollJobStatus() throws Exception {
        if (!session.canCloudGen()) {
            throw new IllegalStateException("Cloud generation access inactive.");
        }
        String raw = getSavedJobRaw();
        if (raw.isEmpty() || "uncertain".equals(raw)) {
            throw new IllegalStateException("No recoverable job found. Clear local record or check fal.ai dashboard.");
        }
        String falKey = vault.readSecret(session.getUid(), "fal_api_key");
        if (falKey == null || falKey.trim().isEmpty()) {
            throw new IllegalStateException("Save your fal.ai API key first.");
        }

        JSONObject job = new JSONObject(raw);
        String statusUrl = job.getString("status_url");
        JSONObject st = callFalQueue(statusUrl, falKey.trim(), null);
        String status = st.optString("status", "UNKNOWN");

        if ("COMPLETED".equals(status)) {
            String respUrl = job.getString("response_url");
            JSONObject res = callFalQueue(respUrl, falKey.trim(), null);
            String mediaUrl = "";
            if (res.has("video")) {
                mediaUrl = res.getJSONObject("video").optString("url", "");
            } else if (res.has("images") && res.getJSONArray("images").length() > 0) {
                mediaUrl = res.getJSONArray("images").getJSONObject(0).optString("url", "");
            }
            if (mediaUrl.isEmpty() || !mediaUrl.startsWith("https://")) {
                throw new IllegalStateException("Invalid media URL returned by provider.");
            }
            session.getUserPrefs().edit().putString(jobPrefKey() + "_result_url", mediaUrl).apply();
        }
        return status;
    }

    private JSONObject callFalQueue(String urlStr, String falKey, JSONObject body) throws Exception {
        URL u = new URL(urlStr);
        if (!"https".equals(u.getProtocol()) || !"queue.fal.run".equals(u.getHost())) {
            throw new SecurityException("Blocked non-fal queue host: " + u.getHost());
        }
        HttpURLConnection conn = (HttpURLConnection) u.openConnection();
        try {
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(60000);
            conn.setRequestProperty("Authorization", "Key " + falKey);
            if (body != null) {
                conn.setRequestMethod("POST");
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = conn.getResponseCode();
            InputStream in = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            final int maxBytes = 2 * 1024 * 1024;
            if (in != null) {
                byte[] b = new byte[8192];
                int n;
                int total = 0;
                while ((n = in.read(b)) != -1) {
                    total += n;
                    if (total > maxBytes) {
                        in.close();
                        throw new IllegalStateException("fal.ai response exceeded 2 MB safety limit.");
                    }
                    buf.write(b, 0, n);
                }
                in.close();
            }
            String raw = buf.toString("UTF-8");
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("fal.ai HTTP " + code + ": " + (raw.length() > 160 ? raw.substring(0, 160) : raw));
            }
            return new JSONObject(raw);
        } finally {
            conn.disconnect();
        }
    }
}
