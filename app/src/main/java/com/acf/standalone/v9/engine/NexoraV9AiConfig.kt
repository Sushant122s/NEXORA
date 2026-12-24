package com.acf.standalone.v9.engine

import android.content.Context

object NexoraV9AiConfig {
    private const val PREFS = "nexora_v9_ai_prefs"
    private const val KEY_API = "gemini_api_key"
    private const val KEY_ENABLED = "gemini_enabled"
    private const val KEY_DRAFTS = "nexora_recent_drafts"

    fun getApiKey(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_API, "")?.trim().orEmpty()

    fun setApiKey(context: Context, key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return // Guard against accidental blank overwrite
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_API, clean)
            .putBoolean(KEY_ENABLED, true)
            .commit()
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false) && getApiKey(context).isNotEmpty()

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, enabled).commit()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_API).putBoolean(KEY_ENABLED, false).commit()
    }

    fun saveRecentDraft(context: Context, uri: String, label: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DRAFTS, "").orEmpty()
            .split("\n").filter { it.isNotBlank() && !it.startsWith("$uri|") }
        val updated = (listOf("$uri|$label|${System.currentTimeMillis()}") + existing).take(12)
        prefs.edit().putString(KEY_DRAFTS, updated.joinToString("\n")).apply()
    }

    fun getRecentDrafts(context: Context): List<Triple<String, String, Long>> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DRAFTS, "").orEmpty()
        return raw.split("\n").mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size >= 3) Triple(parts[0], parts[1], parts[2].toLongOrNull() ?: 0L)
            else null
        }
    }
}
