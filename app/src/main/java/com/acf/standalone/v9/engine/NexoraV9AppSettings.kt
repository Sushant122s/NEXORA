package com.acf.standalone.v9.engine

import android.content.Context
import java.io.File

enum class NexoraThemeMode(val label: String) {
    DARK("Dark"),
    MIDNIGHT("AMOLED"),
    LIGHT("Light")
}

data class NexoraAppPrefs(
    val themeMode: NexoraThemeMode = NexoraThemeMode.DARK,
    val defaultExportHeight: Int = 1080,
    val defaultExportFps: Int = 30,
    val defaultExportHevc: Boolean = false,
    val autosaveEnabled: Boolean = true,
    val autoUpdateCheck: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
    val reducedMotion: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val showTips: Boolean = true,
    val onboardingCompleted: Boolean = false
)

object NexoraV9AppSettings {
    private const val PREFS_NAME = "nexora_v10_prefs"
    private const val LEGACY_GLOBAL_PREFS = "nexora_v8_global"

    fun load(context: Context): NexoraAppPrefs {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val legacy = context.getSharedPreferences(LEGACY_GLOBAL_PREFS, Context.MODE_PRIVATE)
        val fallbackMode = if (legacy.getBoolean("dark_theme", true)) NexoraThemeMode.DARK else NexoraThemeMode.LIGHT
        val rawMode = sp.getString("themeMode", null)
        val mode = if (rawMode != null) {
            runCatching { NexoraThemeMode.valueOf(rawMode) }.getOrDefault(fallbackMode)
        } else {
            fallbackMode
        }
        return NexoraAppPrefs(
            themeMode = mode,
            defaultExportHeight = sp.getInt("defaultExportHeight", 1080),
            defaultExportFps = sp.getInt("defaultExportFps", 30),
            defaultExportHevc = sp.getBoolean("defaultExportHevc", false),
            autosaveEnabled = sp.getBoolean("autosaveEnabled", true),
            autoUpdateCheck = sp.getBoolean("autoUpdateCheck", true),
            lastUpdateCheckMs = sp.getLong("lastUpdateCheckMs", 0L),
            reducedMotion = sp.getBoolean("reducedMotion", false),
            hapticsEnabled = sp.getBoolean("hapticsEnabled", true),
            showTips = sp.getBoolean("showTips", true),
            onboardingCompleted = sp.getBoolean("onboardingCompleted", false)
        )
    }

    fun save(context: Context, prefs: NexoraAppPrefs) {
        val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit()
            .putString("themeMode", prefs.themeMode.name)
            .putInt("defaultExportHeight", prefs.defaultExportHeight)
            .putInt("defaultExportFps", prefs.defaultExportFps)
            .putBoolean("defaultExportHevc", prefs.defaultExportHevc)
            .putBoolean("autosaveEnabled", prefs.autosaveEnabled)
            .putBoolean("autoUpdateCheck", prefs.autoUpdateCheck)
            .putLong("lastUpdateCheckMs", prefs.lastUpdateCheckMs)
            .putBoolean("reducedMotion", prefs.reducedMotion)
            .putBoolean("hapticsEnabled", prefs.hapticsEnabled)
            .putBoolean("showTips", prefs.showTips)
            .putBoolean("onboardingCompleted", prefs.onboardingCompleted)
            .apply()
        // Keep legacy MainActivity theme flag synchronized as a single source of truth
        context.getSharedPreferences(LEGACY_GLOBAL_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("dark_theme", prefs.themeMode != NexoraThemeMode.LIGHT)
            .apply()
    }

    fun syncLegacyDarkTheme(context: Context, isDark: Boolean) {
        val current = load(context)
        val nextMode = if (isDark) {
            if (current.themeMode == NexoraThemeMode.MIDNIGHT) NexoraThemeMode.MIDNIGHT else NexoraThemeMode.DARK
        } else {
            NexoraThemeMode.LIGHT
        }
        save(context, current.copy(themeMode = nextMode))
    }

    fun exportResolutionLabel(height: Int): String = when {
        height >= 2160 -> "4K"
        height >= 1440 -> "2K"
        height >= 1080 -> "1080P"
        height >= 720 -> "720P"
        else -> "480P"
    }

    private fun dirSize(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        if (file.isFile) return file.length()
        var total = 0L
        file.listFiles()?.forEach { child -> total += dirSize(child) }
        return total
    }

    private fun clearDirContents(dir: File?): Long {
        if (dir == null || !dir.exists() || !dir.isDirectory) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            val size = dirSize(child)
            if (child.deleteRecursively()) {
                freed += size
            }
        }
        return freed
    }

    fun computeCacheSizeBytes(context: Context): Long {
        return dirSize(context.cacheDir) + dirSize(context.externalCacheDir)
    }

    fun clearAppCache(context: Context): Long {
        return clearDirContents(context.cacheDir) + clearDirContents(context.externalCacheDir)
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
