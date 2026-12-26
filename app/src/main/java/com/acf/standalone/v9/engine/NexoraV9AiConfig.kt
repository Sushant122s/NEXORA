package com.acf.standalone.v9.engine

import android.content.Context
import com.acf.standalone.security.KeyVault

object NexoraV9AiConfig {
    private const val PREFS = "nexora_v9_ai_prefs"
    private const val GLOBAL_PREFS = "nexora_v8_global"
    private const val SESSION_PREFS = "nexora_v8_session_store"
    private const val KEY_API = "gemini_api_key"
    private const val KEY_ENABLED = "gemini_enabled"
    private const val KEY_MODEL = "gemini_model"
    private const val KEY_DRAFTS = "nexora_recent_drafts"
    private const val VAULT_SLOT_GEMINI = "provider_0"
    private const val FALLBACK_VAULT_UID = "local_device"
    const val DEFAULT_MODEL = "gemini-3.5-flash-lite"

    private fun resolveActiveUid(context: Context): String {
        val sessionUid = context.getSharedPreferences(SESSION_PREFS, Context.MODE_PRIVATE)
            .getString("active_uid", "")?.trim().orEmpty()
        if (sessionUid.isNotEmpty()) return sessionUid
        val gp = context.getSharedPreferences(GLOBAL_PREFS, Context.MODE_PRIVATE)
        return gp.getString("user_id", gp.getString("uid", ""))?.trim().orEmpty()
    }

    private fun resolveVaultUid(context: Context): String =
        resolveActiveUid(context).ifEmpty { FALLBACK_VAULT_UID }

    private fun vault(context: Context): KeyVault =
        KeyVault(context.getSharedPreferences(GLOBAL_PREFS, Context.MODE_PRIVATE))

    fun getApiKey(context: Context): String {
        val kv = vault(context)
        val activeUid = resolveActiveUid(context)

        // 1) Primary: Encrypted Profile KeyVault (provider_0)
        if (activeUid.isNotEmpty()) {
            val fromVault = runCatching { kv.readSecret(activeUid, VAULT_SLOT_GEMINI).orEmpty() }
                .getOrDefault("").trim()
            if (fromVault.isNotEmpty()) return fromVault
        }

        // 2) Device-local KeyVault slot (encrypted via Android Keystore, never plaintext)
        val fromDeviceVault = runCatching { kv.readSecret(FALLBACK_VAULT_UID, VAULT_SLOT_GEMINI).orEmpty() }
            .getOrDefault("").trim()
        if (fromDeviceVault.isNotEmpty()) return fromDeviceVault

        // 3) One-time migration: encrypt legacy plaintext key into KeyVault & purge plaintext
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val legacy = prefs.getString(KEY_API, "")?.trim().orEmpty()
        if (legacy.isNotEmpty()) {
            val targetUid = activeUid.ifEmpty { FALLBACK_VAULT_UID }
            val migrated = runCatching { kv.saveSecret(targetUid, VAULT_SLOT_GEMINI, legacy) }.isSuccess
            if (migrated) {
                prefs.edit().remove(KEY_API).commit()
                return legacy
            }
            // Do not keep exposing unencrypted key if Keystore encryption is unavailable
            prefs.edit().remove(KEY_API).putBoolean(KEY_ENABLED, false).commit()
            return ""
        }
        return ""
    }

    fun setApiKey(context: Context, key: String) {
        val clean = key.trim()
        if (clean.isEmpty()) return
        val vaultUid = resolveVaultUid(context)
        val savedInVault = runCatching { vault(context).saveSecret(vaultUid, VAULT_SLOT_GEMINI, clean) }.isSuccess
        if (!savedInVault) {
            // Never silently fall back to plaintext SharedPreferences
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_API)
                .putBoolean(KEY_ENABLED, false)
                .commit()
            throw IllegalStateException("Android Keystore unavailable: API key was not saved in plaintext.")
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_API)
            .putBoolean(KEY_ENABLED, true)
            .commit()
    }

    fun getModel(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MODEL, DEFAULT_MODEL)?.trim()
            .takeIf { !it.isNullOrEmpty() } ?: DEFAULT_MODEL

    fun setModel(context: Context, model: String) {
        val clean = model.trim().ifEmpty { DEFAULT_MODEL }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODEL, clean)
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
        val kv = vault(context)
        val uid = resolveActiveUid(context)
        if (uid.isNotEmpty()) {
            runCatching { kv.removeSecret(uid, VAULT_SLOT_GEMINI) }
        }
        runCatching { kv.removeSecret(FALLBACK_VAULT_UID, VAULT_SLOT_GEMINI) }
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

    fun deleteRecentDraft(context: Context, uri: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DRAFTS, "").orEmpty()
            .split("\n").filter { it.isNotBlank() && !it.startsWith("$uri|") }
        prefs.edit().putString(KEY_DRAFTS, existing.joinToString("\n")).commit()
    }

    fun clearAllDrafts(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY_DRAFTS).commit()
    }
}
