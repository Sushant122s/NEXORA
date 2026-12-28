package com.acf.standalone.ai;

import android.content.SharedPreferences;

import com.acf.standalone.auth.SessionManager;
import com.acf.standalone.core.SafeLog;
import com.acf.standalone.data.SupabaseClient;
import com.acf.standalone.security.KeyVault;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AiChatEngine {
    public static final String[] PROVIDERS = {"Gemini", "Groq", "OpenRouter", "OpenAI", "Claude"};
    public static final String[] DEFAULT_MODELS = {
            "gemini-3.5-flash-lite",
            "llama-3.3-70b-versatile",
            "google/gemini-2.0-flash-exp:free",
            "gpt-4o-mini",
            "claude-3-5-haiku-latest"
    };
    public static final String[] PERSONAS = {
            "Helpful Creator Assistant",
            "Viral Script & Hook Writer",
            "Senior Android & Python Coder",
            "Hindi & Urdu Shayari Poet",
            "Strict Fact-Checker & Tutor"
    };

    public static class ChatMessage {
        public final String id;
        public final String role; // "user" or "assistant"
        public String content;
        public final long timestampMs;
        public boolean failed;
        public String errorNote;

        public ChatMessage(String id, String role, String content, long timestampMs, boolean failed, String errorNote) {
            this.id = id;
            this.role = "assistant".equals(role) ? "assistant" : "user";
            this.content = content != null ? content : "";
            this.timestampMs = timestampMs;
            this.failed = failed;
            this.errorNote = errorNote != null ? errorNote : "";
        }
    }

    public static class ChatThread {
        public final String id;
        public String title;
        public String folder;
        public String persona;
        public String systemPrompt;
        public boolean pinned;
        public int providerIndex;
        public String modelId;
        public final List<ChatMessage> messages = new ArrayList<>();

        public ChatThread(String id, String title) {
            this.id = id;
            this.title = title;
            this.folder = "General";
            this.persona = PERSONAS[0];
            this.systemPrompt = "";
            this.pinned = false;
            this.providerIndex = 0;
            this.modelId = DEFAULT_MODELS[0];
        }
    }

    public interface StreamListener {
        void onChunk(String accumulatedText);
        void onComplete(String finalText, boolean fromCache);
        void onError(String errorMessage);
    }

    private final SessionManager session;
    private final KeyVault vault;
    private final List<ChatThread> threads = new ArrayList<>();
    private String activeThreadId = "";
    public static final class RequestHandle {
        public final String id = UUID.randomUUID().toString();
        public final AtomicBoolean cancelled = new AtomicBoolean(false);
        public volatile HttpURLConnection conn = null;
        public void cancel() {
            cancelled.set(true);
            HttpURLConnection c = conn;
            if (c != null) {
                try { c.disconnect(); } catch (Exception ignored) {}
            }
        }
    }
    private final List<RequestHandle> activeRequests = java.util.Collections.synchronizedList(new ArrayList<>());

    public AiChatEngine(SessionManager session, KeyVault vault) {
        this.session = session;
        this.vault = vault;
        this.session.addCleanupHook(this::clearMemory);
    }

    public static int safeProviderIndex(int idx) {
        if (idx < 0 || idx >= PROVIDERS.length) return 0;
        return idx;
    }

    public static String resolveValidatedModel(int providerIdx, String requestedModel) {
        int safeIdx = safeProviderIndex(providerIdx);
        String cand = requestedModel != null ? requestedModel.trim() : "";
        if (cand.isEmpty()) return DEFAULT_MODELS[safeIdx];
        if (!cand.matches("[A-Za-z0-9._:/-]+")) {
            throw new IllegalArgumentException("Invalid model ID format: " + cand);
        }
        return cand;
    }

    public synchronized void clearMemory() {
        cancelActiveRequest();
        threads.clear();
        activeThreadId = "";
    }

    public void cancelActiveRequest() {
        synchronized (activeRequests) {
            for (RequestHandle h : activeRequests) {
                h.cancel();
            }
            activeRequests.clear();
        }
    }

    public void clearCacheForCurrentUser() {
        if (!session.isLoggedIn()) return;
        SharedPreferences up = session.getUserPrefs();
        SharedPreferences.Editor ed = up.edit();
        for (String k : up.getAll().keySet()) {
            if (k.startsWith("chat_cache_")) ed.remove(k);
        }
        ed.apply();
    }

    public synchronized void loadForCurrentUser() {
        threads.clear();
        if (!session.isLoggedIn()) return;
        SharedPreferences up = session.getUserPrefs();
        String raw = "";
        try {
            raw = vault.readSecret(session.getUid(), "ai_chat_threads_enc_v81");
        } catch (Exception ignored) {}
        if (raw == null || raw.isEmpty()) {
            // Migrate legacy plaintext threads if present, then wipe plaintext key
            raw = up.getString("ai_chat_threads_v8", "");
            if (raw != null && !raw.isEmpty()) {
                up.edit().remove("ai_chat_threads_v8").apply();
            }
        }
        if (raw != null && !raw.isEmpty()) {
            try {
                JSONArray arr = new JSONArray(raw);
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject to = arr.optJSONObject(i);
                    if (to == null) continue;
                    int pIdx = safeProviderIndex(to.optInt("providerIndex", 0));
                    ChatThread t = new ChatThread(to.optString("id", UUID.randomUUID().toString()), to.optString("title", "Chat"));
                    t.folder = to.optString("folder", "General");
                    t.persona = to.optString("persona", PERSONAS[0]);
                    t.systemPrompt = to.optString("systemPrompt", "");
                    t.pinned = to.optBoolean("pinned", false);
                    t.providerIndex = pIdx;
                    String rawModel = to.optString("modelId", DEFAULT_MODELS[pIdx]).replace("gemini-2.5-flash", "gemini-3.5-flash-lite");
                    t.modelId = rawModel.trim().isEmpty() ? DEFAULT_MODELS[pIdx] : rawModel.trim();

                    JSONArray msgs = to.optJSONArray("messages");
                    if (msgs != null) {
                        for (int j = 0; j < msgs.length(); j++) {
                            JSONObject mo = msgs.optJSONObject(j);
                            if (mo == null) continue;
                            String role = mo.optString("role", "user");
                            String body = mo.optString("content", "");
                            if (body.trim().isEmpty()) continue;
                            t.messages.add(new ChatMessage(
                                    mo.optString("id", UUID.randomUUID().toString()),
                                    role,
                                    body,
                                    mo.optLong("ts", System.currentTimeMillis()),
                                    mo.optBoolean("failed", false),
                                    mo.optString("err", "")
                            ));
                        }
                    }
                    threads.add(t);
                }
            } catch (Exception e) {
                SafeLog.error("AiChatEngine", "Failed to parse saved threads", e);
            }
        }
        if (threads.isEmpty()) {
            createNewThread("Welcome Session");
        } else {
            activeThreadId = threads.get(0).id;
        }
    }

    public synchronized void persistForCurrentUser() {
        if (!session.isLoggedIn()) return;
        try {
            JSONArray arr = new JSONArray();
            for (ChatThread t : threads) {
                JSONObject to = new JSONObject();
                to.put("id", t.id);
                to.put("title", t.title);
                to.put("folder", t.folder);
                to.put("persona", t.persona);
                to.put("systemPrompt", t.systemPrompt);
                to.put("pinned", t.pinned);
                to.put("providerIndex", safeProviderIndex(t.providerIndex));
                to.put("modelId", t.modelId);
                JSONArray msgs = new JSONArray();
                int start = Math.max(0, t.messages.size() - 60);
                for (int j = start; j < t.messages.size(); j++) {
                    ChatMessage m = t.messages.get(j);
                    JSONObject mo = new JSONObject();
                    mo.put("id", m.id);
                    mo.put("role", m.role);
                    mo.put("content", m.content);
                    mo.put("ts", m.timestampMs);
                    mo.put("failed", m.failed);
                    mo.put("err", m.errorNote);
                    msgs.put(mo);
                }
                to.put("messages", msgs);
                arr.put(to);
            }
            // Encrypt chat history at rest using AndroidKeyStore-backed KeyVault (AES/GCM/NoPadding)
            vault.saveSecret(session.getUid(), "ai_chat_threads_enc_v81", arr.toString());
            session.getUserPrefs().edit().remove("ai_chat_threads_v8").apply();
        } catch (Exception e) {
            SafeLog.error("AiChatEngine", "Persist threads error", e);
        }
    }

    public synchronized ChatThread createNewThread(String title) {
        ChatThread t = new ChatThread(UUID.randomUUID().toString(), title != null && !title.isEmpty() ? title : "New Chat");
        t.messages.add(new ChatMessage(
                UUID.randomUUID().toString(),
                "assistant",
                "Namaste " + session.getFriendlyName() + "! Main **SUSHANT AI** hoon (powered by **Gemini**). Scripts, editing tips, Hindi/English writing, ya coding — poochho kuch bhi! Apni encrypted API key Profile → API Key Vault mein save karein.",
                System.currentTimeMillis(),
                false,
                ""
        ));
        threads.add(0, t);
        activeThreadId = t.id;
        persistForCurrentUser();
        return t;
    }

    public synchronized ChatThread getActiveThread() {
        for (ChatThread t : threads) {
            if (t.id.equals(activeThreadId)) return t;
        }
        if (threads.isEmpty()) return createNewThread("New Chat");
        activeThreadId = threads.get(0).id;
        return threads.get(0);
    }

    public synchronized List<ChatThread> getAllThreads(String searchQuery) {
        String q = searchQuery != null ? searchQuery.trim().toLowerCase(Locale.US) : "";
        List<ChatThread> out = new ArrayList<>();
        for (ChatThread t : threads) {
            if (t.pinned && matchesQuery(t, q)) out.add(t);
        }
        for (ChatThread t : threads) {
            if (!t.pinned && matchesQuery(t, q)) out.add(t);
        }
        return out;
    }

    private boolean matchesQuery(ChatThread t, String q) {
        if (q.isEmpty()) return true;
        if (t.title.toLowerCase(Locale.US).contains(q) || t.folder.toLowerCase(Locale.US).contains(q)) return true;
        for (ChatMessage m : t.messages) {
            if (m.content.toLowerCase(Locale.US).contains(q)) return true;
        }
        return false;
    }

    public synchronized void selectThread(String id) {
        this.activeThreadId = id;
    }

    public synchronized boolean renameThread(String id, String newTitle) {
        String clean = newTitle != null ? newTitle.trim() : "";
        if (clean.isEmpty()) return false;
        if (clean.length() > 60) clean = clean.substring(0, 60);
        for (ChatThread t : threads) {
            if (t.id.equals(id)) {
                t.title = clean;
                persistForCurrentUser();
                return true;
            }
        }
        return false;
    }

    public synchronized void deleteThread(String id) {
        for (int i = 0; i < threads.size(); i++) {
            if (threads.get(i).id.equals(id)) {
                threads.remove(i);
                break;
            }
        }
        if (threads.isEmpty()) createNewThread("New Chat");
        else activeThreadId = threads.get(0).id;
        persistForCurrentUser();
    }

    public String computeCacheKey(String uid, int providerIdx, String model, String systemCtx, List<ChatMessage> history) {
        try {
            int safeIdx = safeProviderIndex(providerIdx);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder norm = new StringBuilder();
            norm.append(uid).append("|").append(safeIdx).append("|").append(model).append("|").append(systemCtx).append("|");
            List<ChatMessage> cleanTurns = sanitizeConversationTurns(history);
            int start = Math.max(0, cleanTurns.size() - 12);
            for (int i = start; i < cleanTurns.size(); i++) {
                ChatMessage m = cleanTurns.get(i);
                norm.append(m.role).append(":").append(m.content.trim()).append("\n");
            }
            byte[] dig = md.digest(norm.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder("chat_cache_");
            for (byte b : dig) hex.append(String.format(java.util.Locale.US, "%02x", b));
            return hex.toString();
        } catch (Exception e) {
            SafeLog.error("AiChatEngine", "Cache key computation error", e);
            return "";
        }
    }

    // Ensures user-first start & alternating user/assistant turns without failed/empty messages
    private List<ChatMessage> sanitizeConversationTurns(List<ChatMessage> rawHistory) {
        List<ChatMessage> turns = new ArrayList<>();
        if (rawHistory == null) return turns;
        for (ChatMessage m : rawHistory) {
            if (m == null || m.failed) continue;
            String trimmed = m.content != null ? m.content.trim() : "";
            if (trimmed.isEmpty()) continue;
            String normRole = "assistant".equals(m.role) ? "assistant" : "user";
            if (turns.isEmpty() && !"user".equals(normRole)) {
                // Skip leading welcome/assistant greeting so conversation starts cleanly on user
                continue;
            }
            if (!turns.isEmpty() && turns.get(turns.size() - 1).role.equals(normRole)) {
                // Merge consecutive same-role messages into a single turn
                ChatMessage prev = turns.get(turns.size() - 1);
                prev.content = prev.content + "\n\n" + trimmed;
            } else {
                turns.add(new ChatMessage(m.id, normRole, trimmed, m.timestampMs, false, ""));
            }
        }
        return turns;
    }

    public void sendPrompt(String userPrompt, int providerIdx, String modelId, StreamListener listener) {
        if (!session.canAiChat()) {
            listener.onError("AI Chat is disabled on your current license.");
            return;
        }
        String cleanPrompt = userPrompt != null ? userPrompt.trim() : "";
        if (cleanPrompt.isEmpty()) {
            listener.onError("Please enter a prompt.");
            return;
        }

        int safeIdx = safeProviderIndex(providerIdx);
        String cleanModel;
        try {
            cleanModel = resolveValidatedModel(safeIdx, modelId);
        } catch (Exception e) {
            listener.onError(e.getMessage());
            return;
        }

        ChatThread thread = getActiveThread();
        thread.providerIndex = safeIdx;
        thread.modelId = cleanModel;

        if ("New Chat".equals(thread.title) || "Welcome Session".equals(thread.title)) {
            thread.title = cleanPrompt.length() > 34 ? cleanPrompt.substring(0, 34) + "..." : cleanPrompt;
        }

        ChatMessage userMsg = new ChatMessage(UUID.randomUUID().toString(), "user", cleanPrompt, System.currentTimeMillis(), false, "");
        thread.messages.add(userMsg);
        persistForCurrentUser();

        String sysInstruction = "Persona: " + thread.persona + ". " + thread.systemPrompt;
        List<ChatMessage> cleanTurns = sanitizeConversationTurns(thread.messages);
        String cacheKey = computeCacheKey(session.getUid(), safeIdx, cleanModel, sysInstruction, cleanTurns);
        SharedPreferences up = session.getUserPrefs();
        if (!cacheKey.isEmpty() && up.contains(cacheKey)) {
            String cached = up.getString(cacheKey, "");
            thread.messages.add(new ChatMessage(UUID.randomUUID().toString(), "assistant", cached, System.currentTimeMillis(), false, ""));
            persistForCurrentUser();
            listener.onComplete(cached, true);
            return;
        }

        String apiKey;
        try {
            apiKey = vault.readSecret(session.getUid(), "provider_" + safeIdx);
        } catch (Exception e) {
            listener.onError("Key vault read error: " + e.getMessage());
            return;
        }
        if (apiKey == null || apiKey.trim().isEmpty()) {
            String err = "No API key saved for " + PROVIDERS[safeIdx] + ". Open Profile → API Key Vault to save your key (no silent third-party fallback is allowed).";
            thread.messages.add(new ChatMessage(UUID.randomUUID().toString(), "assistant", err, System.currentTimeMillis(), true, err));
            persistForCurrentUser();
            listener.onError(err);
            return;
        }

        RequestHandle handle = new RequestHandle();
        activeRequests.add(handle);
        try {
            String reply;
            if (safeIdx == 0) {
                reply = callGeminiStreaming(handle, apiKey.trim(), cleanModel, sysInstruction, cleanTurns, listener);
            } else if (safeIdx == 4) {
                reply = callClaudeStreaming(handle, apiKey.trim(), cleanModel, sysInstruction, cleanTurns, listener);
            } else {
                reply = callOpenAiCompatibleStreaming(handle, safeIdx, apiKey.trim(), cleanModel, sysInstruction, cleanTurns, listener);
            }

            if (handle.cancelled.get()) {
                listener.onError("Generation stopped by user.");
                return;
            }
            if (reply == null || reply.trim().isEmpty()) {
                throw new IllegalStateException("Provider returned an empty response.");
            }

            thread.messages.add(new ChatMessage(UUID.randomUUID().toString(), "assistant", reply.trim(), System.currentTimeMillis(), false, ""));
            if (!cacheKey.isEmpty()) {
                up.edit().putString(cacheKey, reply.trim()).apply();
            }
            persistForCurrentUser();
            listener.onComplete(reply.trim(), false);

        } catch (Exception e) {
            if (handle.cancelled.get()) {
                listener.onError("Generation stopped by user.");
                return;
            }
            String errMsg = e.getMessage() != null ? e.getMessage() : "AI request failed";
            thread.messages.add(new ChatMessage(UUID.randomUUID().toString(), "assistant", "Error: " + errMsg, System.currentTimeMillis(), true, errMsg));
            persistForCurrentUser();
            listener.onError(errMsg);
        } finally {
            activeRequests.remove(handle);
        }
    }

    private String callGeminiStreaming(RequestHandle handle, String apiKey, String model, String sys, List<ChatMessage> turns, StreamListener listener) throws Exception {
        String cleanM = model.startsWith("models/") ? model.substring(7) : model;
        JSONArray contents = new JSONArray();
        int start = Math.max(0, turns.size() - 14);
        for (int i = start; i < turns.size(); i++) {
            ChatMessage m = turns.get(i);
            String role = "assistant".equals(m.role) ? "model" : "user";
            contents.put(SupabaseClient.json(
                    "role", role,
                    "parts", new JSONArray().put(SupabaseClient.json("text", m.content))
            ));
        }

        JSONObject payload = new JSONObject();
        payload.put("systemInstruction", SupabaseClient.json("parts", new JSONArray().put(SupabaseClient.json("text", sys))));
        payload.put("contents", contents);
        payload.put("generationConfig", SupabaseClient.json("maxOutputTokens", 2048));

        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + cleanM + ":streamGenerateContent?alt=sse";
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        handle.conn = conn;
        try {
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(90000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream");
            conn.setRequestProperty("x-goog-api-key", apiKey);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("Gemini HTTP " + code + ": " + readErrorSnippet(conn.getErrorStream()));
            }

            StringBuilder full = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (handle.cancelled.get()) break;
                    if (!line.startsWith("data:")) continue;
                    String jsonPart = line.substring(5).trim();
                    if (jsonPart.isEmpty() || "[DONE]".equals(jsonPart)) continue;
                    try {
                        JSONObject chunk = new JSONObject(jsonPart);
                        JSONArray cands = chunk.optJSONArray("candidates");
                        if (cands != null && cands.length() > 0) {
                            JSONObject contentObj = cands.getJSONObject(0).optJSONObject("content");
                            JSONArray parts = contentObj != null ? contentObj.optJSONArray("parts") : null;
                            if (parts != null) {
                                for (int p = 0; p < parts.length(); p++) {
                                    JSONObject part = parts.optJSONObject(p);
                                    if (part != null && !part.optBoolean("thought", false)) {
                                        String t = part.optString("text", "");
                                        if (!t.isEmpty()) {
                                            full.append(t);
                                            listener.onChunk(full.toString());
                                        }
                                    }
                                }
                            }
                        }
                    } catch (Exception parseEx) {
                        SafeLog.error("AiChatEngine", "Malformed Gemini SSE chunk skipped", parseEx);
                    }
                }
            }
            return full.toString();
        } finally {
            handle.conn = null;
            conn.disconnect();
        }
    }

    private String callClaudeStreaming(RequestHandle handle, String apiKey, String model, String sys, List<ChatMessage> turns, StreamListener listener) throws Exception {
        JSONArray messages = new JSONArray();
        int start = Math.max(0, turns.size() - 14);
        for (int i = start; i < turns.size(); i++) {
            ChatMessage m = turns.get(i);
            messages.put(SupabaseClient.json("role", m.role, "content", m.content));
        }

        JSONObject payload = SupabaseClient.json(
                "model", model,
                "system", sys,
                "messages", messages,
                "max_tokens", 2048,
                "stream", true
        );

        HttpURLConnection conn = (HttpURLConnection) new URL("https://api.anthropic.com/v1/messages").openConnection();
        handle.conn = conn;
        try {
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(90000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream");
            conn.setRequestProperty("anthropic-version", "2023-06-01");
            conn.setRequestProperty("x-api-key", apiKey);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("Claude HTTP " + code + ": " + readErrorSnippet(conn.getErrorStream()));
            }

            StringBuilder full = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (handle.cancelled.get()) break;
                    if (!line.startsWith("data:")) continue;
                    String data = line.substring(5).trim();
                    if (data.isEmpty() || "[DONE]".equals(data)) continue;
                    try {
                        JSONObject ev = new JSONObject(data);
                        if ("content_block_delta".equals(ev.optString("type", ""))) {
                            JSONObject delta = ev.optJSONObject("delta");
                            if (delta != null && "text_delta".equals(delta.optString("type", ""))) {
                                String piece = delta.optString("text", "");
                                if (!piece.isEmpty()) {
                                    full.append(piece);
                                    listener.onChunk(full.toString());
                                }
                            }
                        }
                    } catch (Exception parseEx) {
                        SafeLog.error("AiChatEngine", "Malformed Claude SSE chunk skipped", parseEx);
                    }
                }
            }
            return full.toString();
        } finally {
            handle.conn = null;
            conn.disconnect();
        }
    }

    private String callOpenAiCompatibleStreaming(RequestHandle handle, int providerIdx, String apiKey, String model, String sys,
                                                 List<ChatMessage> turns, StreamListener listener) throws Exception {
        String endpoint = providerIdx == 1 ? "https://api.groq.com/openai/v1/chat/completions"
                : (providerIdx == 2 ? "https://openrouter.ai/api/v1/chat/completions"
                : "https://api.openai.com/v1/chat/completions");

        JSONArray messages = new JSONArray();
        messages.put(SupabaseClient.json("role", "system", "content", sys));
        int start = Math.max(0, turns.size() - 14);
        for (int i = start; i < turns.size(); i++) {
            ChatMessage m = turns.get(i);
            messages.put(SupabaseClient.json("role", m.role, "content", m.content));
        }

        JSONObject payload = SupabaseClient.json(
                "model", model,
                "messages", messages,
                "max_tokens", 2048,
                "stream", true
        );

        HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
        handle.conn = conn;
        try {
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(90000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "text/event-stream");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(payload.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("HTTP " + code + ": " + readErrorSnippet(conn.getErrorStream()));
            }

            StringBuilder full = new StringBuilder();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (handle.cancelled.get()) break;
                    if (!line.startsWith("data:")) continue;
                    String data = line.substring(5).trim();
                    if ("[DONE]".equals(data)) break;
                    try {
                        JSONObject chunkObj = new JSONObject(data);
                        JSONArray choices = chunkObj.optJSONArray("choices");
                        if (choices != null && choices.length() > 0) {
                            JSONObject delta = choices.getJSONObject(0).optJSONObject("delta");
                            if (delta != null && delta.has("content")) {
                                String piece = delta.optString("content", "");
                                if (!piece.isEmpty()) {
                                    full.append(piece);
                                    listener.onChunk(full.toString());
                                }
                            }
                        }
                    } catch (Exception parseEx) {
                        SafeLog.error("AiChatEngine", "Malformed SSE chunk skipped", parseEx);
                    }
                }
            }
            return full.toString();
        } finally {
            handle.conn = null;
            conn.disconnect();
        }
    }

    private String readErrorSnippet(InputStream err) {
        if (err == null) return "Connection error";
        try (BufferedReader er = new BufferedReader(new InputStreamReader(err, StandardCharsets.UTF_8))) {
            StringBuilder eb = new StringBuilder();
            String l;
            while ((l = er.readLine()) != null && eb.length() < 300) {
                eb.append(l);
            }
            String s = eb.toString();
            return s.length() > 160 ? s.substring(0, 160) + "..." : s;
        } catch (Exception ignored) {
            return "Error reading response";
        }
    }

    public File exportActiveThreadToMarkdown() throws Exception {
        ChatThread t = getActiveThread();
        String safeTitle = t.title.replaceAll("[^a-zA-Z0-9_-]", "_");
        String fileName = "NEXORA_Chat_" + safeTitle + "_" + new SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(new Date()) + ".md";
        File out = new File(session.getUserDirectory("exports"), fileName);
        StringBuilder md = new StringBuilder();
        md.append("# ").append(t.title).append("\n\n");
        md.append("- **Folder:** ").append(t.folder).append("\n");
        md.append("- **Persona:** ").append(t.persona).append("\n");
        md.append("- **Model:** ").append(PROVIDERS[safeProviderIndex(t.providerIndex)]).append(" / ").append(t.modelId).append("\n\n---\n\n");
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        for (ChatMessage m : t.messages) {
            md.append("### ").append("user".equals(m.role) ? "You" : "SUSHANT AI")
              .append(" (").append(fmt.format(new Date(m.timestampMs))).append(")\n\n")
              .append(m.content).append("\n\n");
        }
        try (FileOutputStream fos = new FileOutputStream(out)) {
            fos.write(md.toString().getBytes(StandardCharsets.UTF_8));
        }
        return out;
    }
}
