package com.acf.standalone.core;

import android.util.Log;

public final class SafeLog {
    private static final String TAG = "NEXORA_PRO";

    private SafeLog() {}

    public static String redact(String raw) {
        if (raw == null) return "";
        String s = raw.replaceAll("Bearer\\s+[A-Za-z0-9._-]+", "Bearer [REDACTED]");
        s = s.replaceAll("(?i)\\b(api[_-]?key|key)\\s*[:=]\\s*[A-Za-z0-9._:-]{6,}", "$1=[REDACTED]");
        s = s.replaceAll("(?i)Key\\s+[A-Za-z0-9._:-]+", "Key [REDACTED]");
        s = s.replaceAll("sk-[A-Za-z0-9_-]{10,}", "sk-[REDACTED]");
        s = s.replaceAll("sk_[A-Za-z0-9_-]{10,}", "sk_[REDACTED]");
        s = s.replaceAll("AIza[A-Za-z0-9_-]{10,}", "AIza[REDACTED]");
        s = s.replaceAll("r8_[A-Za-z0-9_-]{10,}", "r8_[REDACTED]");
        s = s.replaceAll("sb_[A-Za-z0-9_-]{10,}", "sb_[REDACTED]");
        s = s.replaceAll("eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+", "[JWT_REDACTED]");
        return s;
    }

    public static void info(String module, String message) {
        Log.i(TAG, "[" + module + "] " + redact(message));
    }

    public static void error(String module, String message, Throwable t) {
        String err = (t != null && t.getMessage() != null) ? redact(t.getMessage()) : "";
        Log.e(TAG, "[" + module + "] " + redact(message) + (err.isEmpty() ? "" : (" | " + err)));
    }
}
