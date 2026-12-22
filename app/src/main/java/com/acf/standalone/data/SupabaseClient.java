package com.acf.standalone.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class SupabaseClient {
    public static final String BASE_URL = "https://zkpcrmrdlliirjjilsxd.supabase.co";
    public static final String ANON_KEY = "sb_publishable_dRIaAvlecwPCTLYV1FiK3w_20ANhZfi";

    public static class ApiException extends Exception {
        public final int statusCode;
        public ApiException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }
    }

    public static JSONObject json(Object... pairs) throws JSONException {
        JSONObject o = new JSONObject();
        for (int i = 0; i < pairs.length; i += 2) {
            o.put((String) pairs[i], pairs[i + 1]);
        }
        return o;
    }

    public String requestRaw(String method, String fullUrl, String apiKeyHeader,
                             String bearerToken, JSONObject body, String preferHeader) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(fullUrl).openConnection();
        try {
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(25000);
            conn.setRequestMethod(method);
            conn.setRequestProperty("Accept", "application/json");
            if (preferHeader != null) {
                conn.setRequestProperty("Prefer", preferHeader);
            }

            if (fullUrl.equals("https://api.anthropic.com/v1/messages")) {
                conn.setRequestProperty("anthropic-version", "2023-06-01");
                conn.setRequestProperty("x-api-key", bearerToken);
                bearerToken = null;
            } else if (fullUrl.startsWith("https://generativelanguage.googleapis.com/")) {
                conn.setRequestProperty("x-goog-api-key", bearerToken);
                bearerToken = null;
            }

            if (apiKeyHeader != null) {
                conn.setRequestProperty("apikey", apiKeyHeader);
            }
            if (bearerToken != null && !bearerToken.isEmpty()) {
                conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
            }

            if (body != null && !"GET".equals(method) && !"DELETE".equals(method)) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }

            int code = conn.getResponseCode();
            InputStream in = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            if (in != null) {
                byte[] chunk = new byte[8192];
                int n;
                while ((n = in.read(chunk)) != -1) {
                    if (buf.size() + n > 4_000_000) {
                        throw new ApiException(code, "Response exceeded 4 MB safety cap");
                    }
                    buf.write(chunk, 0, n);
                }
                in.close();
            }
            String raw = buf.toString("UTF-8");
            if (code < 200 || code >= 300) {
                String detail = parseErrorDetail(raw);
                throw new ApiException(code, "HTTP " + code + ": " + detail);
            }
            return raw;
        } finally {
            conn.disconnect();
        }
    }

    private String parseErrorDetail(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "Empty error response";
        try {
            JSONObject err = new JSONObject(raw);
            if (err.has("error_description")) return err.getString("error_description");
            if (err.has("msg")) return err.getString("msg");
            if (err.has("message")) return err.getString("message");
            if (err.has("error")) {
                Object eo = err.get("error");
                if (eo instanceof JSONObject) return ((JSONObject) eo).optString("message", raw);
                return String.valueOf(eo);
            }
        } catch (Exception ignored) {}
        return raw.length() > 180 ? raw.substring(0, 180) + "..." : raw;
    }

    public JSONObject postSupabase(String path, String bearerToken, JSONObject body, String prefer) throws Exception {
        String raw = requestRaw("POST", BASE_URL + path, ANON_KEY, bearerToken, body, prefer);
        if (raw == null || raw.trim().isEmpty()) return new JSONObject();
        if (raw.trim().startsWith("[")) {
            JSONArray arr = new JSONArray(raw);
            return arr.length() > 0 ? arr.getJSONObject(0) : new JSONObject();
        }
        return new JSONObject(raw);
    }

    public JSONArray getSupabaseArray(String path, String bearerToken) throws Exception {
        String raw = requestRaw("GET", BASE_URL + path, ANON_KEY, bearerToken, null, null);
        return (raw == null || raw.trim().isEmpty()) ? new JSONArray() : new JSONArray(raw);
    }

    public void deleteSupabase(String path, String bearerToken) throws Exception {
        requestRaw("DELETE", BASE_URL + path, ANON_KEY, bearerToken, null, null);
    }
}
