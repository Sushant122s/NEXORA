package com.acf.standalone.v9.engine

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class V9ProjectSourceType { BLANK, TEMPLATE, VIDEO, IMAGES, AUDIO, IMPORTED }
enum class V9ColorSpace { REC_709, DCI_P3, REC_2020 }
enum class V9PreviewQuality { FULL, HALF, QUARTER }
enum class V9ProjectSort { NAME, DATE_MODIFIED, DURATION, FILE_SIZE }

data class V9ProjectSettings(
    val width: Int = 1080,
    val height: Int = 1920,
    val fps: Int = 30,
    val aspectRatio: String = "9:16",
    val colorSpace: V9ColorSpace = V9ColorSpace.REC_709,
    val hdrEnabled: Boolean = false,
    val backgroundColorHex: String = "#000000",
    val previewQuality: V9PreviewQuality = V9PreviewQuality.FULL,
    val proxyEditingEnabled: Boolean = false,
    val timelineSnapEnabled: Boolean = true,
    val timelineTrackHeightDp: Int = 52,
    val defaultAudioSampleRate: Int = 48000,
    val defaultAudioChannels: Int = 2,
    val defaultAudioVolume: Float = 1f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("width", width)
        put("height", height)
        put("fps", fps)
        put("aspectRatio", aspectRatio)
        put("colorSpace", colorSpace.name)
        put("hdrEnabled", hdrEnabled)
        put("backgroundColorHex", backgroundColorHex)
        put("previewQuality", previewQuality.name)
        put("proxyEditingEnabled", proxyEditingEnabled)
        put("timelineSnapEnabled", timelineSnapEnabled)
        put("timelineTrackHeightDp", timelineTrackHeightDp)
        put("defaultAudioSampleRate", defaultAudioSampleRate)
        put("defaultAudioChannels", defaultAudioChannels)
        put("defaultAudioVolume", defaultAudioVolume.toDouble())
    }

    companion object {
        fun fromJson(o: JSONObject?): V9ProjectSettings {
            if (o == null) return V9ProjectSettings()
            return V9ProjectSettings(
                width = o.optInt("width", 1080),
                height = o.optInt("height", 1920),
                fps = o.optInt("fps", 30),
                aspectRatio = o.optString("aspectRatio", "9:16"),
                colorSpace = runCatching { V9ColorSpace.valueOf(o.optString("colorSpace", "REC_709")) }
                    .getOrDefault(V9ColorSpace.REC_709),
                hdrEnabled = o.optBoolean("hdrEnabled", false),
                backgroundColorHex = o.optString("backgroundColorHex", "#000000"),
                previewQuality = runCatching { V9PreviewQuality.valueOf(o.optString("previewQuality", "FULL")) }
                    .getOrDefault(V9PreviewQuality.FULL),
                proxyEditingEnabled = o.optBoolean("proxyEditingEnabled", false),
                timelineSnapEnabled = o.optBoolean("timelineSnapEnabled", true),
                timelineTrackHeightDp = o.optInt("timelineTrackHeightDp", 52),
                defaultAudioSampleRate = o.optInt("defaultAudioSampleRate", 48000),
                defaultAudioChannels = o.optInt("defaultAudioChannels", 2),
                defaultAudioVolume = o.optDouble("defaultAudioVolume", 1.0).toFloat()
            )
        }
    }
}

data class V9ProjectRecord(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val sourceType: V9ProjectSourceType = V9ProjectSourceType.BLANK,
    val folder: String = "Default",
    val mediaFolders: List<String> = listOf("Videos", "Images", "Audio"),
    val labels: Set<String> = emptySet(),
    val favorite: Boolean = false,
    val deleted: Boolean = false,
    val deletedAtMs: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val modifiedAtMs: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val thumbnailPath: String? = null,
    val primaryMediaUri: String? = null,
    val contentHash: String = "",
    val historyLog: List<String> = emptyList(),
    val settings: V9ProjectSettings = V9ProjectSettings()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("sourceType", sourceType.name)
        put("folder", folder)
        put("mediaFolders", JSONArray(mediaFolders))
        put("labels", JSONArray(labels.toList()))
        put("favorite", favorite)
        put("deleted", deleted)
        put("deletedAtMs", deletedAtMs)
        put("createdAtMs", createdAtMs)
        put("modifiedAtMs", modifiedAtMs)
        put("durationMs", durationMs)
        put("fileSizeBytes", fileSizeBytes)
        put("thumbnailPath", thumbnailPath ?: "")
        put("primaryMediaUri", primaryMediaUri ?: "")
        put("contentHash", contentHash)
        put("historyLog", JSONArray(historyLog))
        put("settings", settings.toJson())
    }

    companion object {
        fun fromJson(o: JSONObject): V9ProjectRecord {
            val mFolders = mutableListOf<String>()
            o.optJSONArray("mediaFolders")?.let { arr ->
                for (i in 0 until arr.length()) mFolders.add(arr.optString(i))
            }
            val lbls = mutableSetOf<String>()
            o.optJSONArray("labels")?.let { arr ->
                for (i in 0 until arr.length()) lbls.add(arr.optString(i))
            }
            val hist = mutableListOf<String>()
            o.optJSONArray("historyLog")?.let { arr ->
                for (i in 0 until arr.length()) hist.add(arr.optString(i))
            }
            return V9ProjectRecord(
                id = o.optString("id", UUID.randomUUID().toString()),
                name = o.optString("name", "Untitled Project"),
                sourceType = runCatching { V9ProjectSourceType.valueOf(o.optString("sourceType", "BLANK")) }
                    .getOrDefault(V9ProjectSourceType.BLANK),
                folder = o.optString("folder", "Default"),
                mediaFolders = if (mFolders.isEmpty()) listOf("Videos", "Images", "Audio") else mFolders,
                labels = lbls,
                favorite = o.optBoolean("favorite", false),
                deleted = o.optBoolean("deleted", false),
                deletedAtMs = o.optLong("deletedAtMs", 0L),
                createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis()),
                modifiedAtMs = o.optLong("modifiedAtMs", System.currentTimeMillis()),
                durationMs = o.optLong("durationMs", 0L),
                fileSizeBytes = o.optLong("fileSizeBytes", 0L),
                thumbnailPath = o.optString("thumbnailPath", "").ifEmpty { null },
                primaryMediaUri = o.optString("primaryMediaUri", "").ifEmpty { null },
                contentHash = o.optString("contentHash", ""),
                historyLog = hist,
                settings = V9ProjectSettings.fromJson(o.optJSONObject("settings"))
            )
        }
    }
}

class NexoraV9ProjectManager(private val context: Context) {

    private val indexFile = File(context.filesDir, "nexora_v9_projects_index.json")
    private val recoveryFile = File(context.filesDir, "nexora_v9_autosave_recovery.json")

    fun loadAll(): MutableList<V9ProjectRecord> {
        if (!indexFile.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            MutableList(arr.length()) { i -> V9ProjectRecord.fromJson(arr.getJSONObject(i)) }
        } catch (_: Throwable) {
            mutableListOf()
        }
    }

    private fun saveAllAtomic(list: List<V9ProjectRecord>, target: File = indexFile) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        val tmp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(tmp).use { fos ->
            fos.write(arr.toString().toByteArray(Charsets.UTF_8))
            fos.flush()
            fos.fd.sync()
        }
        if (!tmp.renameTo(target)) {
            target.writeBytes(tmp.readBytes())
            tmp.delete()
        }
    }

    fun createProject(
        name: String,
        sourceType: V9ProjectSourceType = V9ProjectSourceType.BLANK,
        folder: String = "Default",
        primaryMediaUri: String? = null,
        settings: V9ProjectSettings = V9ProjectSettings()
    ): V9ProjectRecord {
        val list = loadAll()
        val now = System.currentTimeMillis()
        val record = V9ProjectRecord(
            name = name.ifBlank { "Project ${list.size + 1}" },
            sourceType = sourceType,
            folder = folder.ifBlank { "Default" },
            primaryMediaUri = primaryMediaUri,
            createdAtMs = now,
            modifiedAtMs = now,
            historyLog = listOf("Created ($sourceType)"),
            settings = settings
        )
        list.add(0, record)
        saveAllAtomic(list)
        return record
    }

    fun duplicateProject(projectId: String): V9ProjectRecord? {
        val list = loadAll()
        val orig = list.firstOrNull { it.id == projectId } ?: return null
        val now = System.currentTimeMillis()
        val copy = orig.copy(
            id = UUID.randomUUID().toString(),
            name = "${orig.name} (Copy)",
            createdAtMs = now,
            modifiedAtMs = now,
            deleted = false,
            deletedAtMs = 0L,
            historyLog = orig.historyLog + "Duplicated"
        )
        list.add(0, copy)
        saveAllAtomic(list)
        return copy
    }

    fun renameProject(projectId: String, newName: String): Boolean {
        if (newName.isBlank()) return false
        val list = loadAll()
        val idx = list.indexOfFirst { it.id == projectId }
        if (idx < 0) return false
        val cur = list[idx]
        list[idx] = cur.copy(
            name = newName.trim(),
            modifiedAtMs = System.currentTimeMillis(),
            historyLog = (cur.historyLog + "Renamed to ${newName.trim()}").takeLast(25)
        )
        saveAllAtomic(list)
        return true
    }

    fun softDeleteProject(projectId: String): Boolean {
        val list = loadAll()
        val idx = list.indexOfFirst { it.id == projectId }
        if (idx < 0) return false
        val now = System.currentTimeMillis()
        list[idx] = list[idx].copy(deleted = true, deletedAtMs = now, modifiedAtMs = now)
        saveAllAtomic(list)
        return true
    }

    fun restoreProject(projectId: String): Boolean {
        val list = loadAll()
        val idx = list.indexOfFirst { it.id == projectId }
        if (idx < 0) return false
        list[idx] = list[idx].copy(deleted = false, deletedAtMs = 0L, modifiedAtMs = System.currentTimeMillis())
        saveAllAtomic(list)
        return true
    }

    fun hardDeleteProject(projectId: String): Boolean {
        val list = loadAll()
        val removed = list.removeAll { it.id == projectId }
        if (removed) saveAllAtomic(list)
        return removed
    }

    fun upsertProjectStats(
        projectId: String?,
        name: String?,
        durationMs: Long,
        fileSizeBytes: Long,
        primaryMediaUri: String?,
        aspectRatio: String,
        exportHeight: Int,
        exportFps: Int
    ): V9ProjectRecord {
        val list = loadAll()
        val now = System.currentTimeMillis()
        val idx = if (!projectId.isNullOrBlank()) list.indexOfFirst { it.id == projectId } else -1
        if (idx >= 0) {
            val cur = list[idx]
            val updated = cur.copy(
                name = if (!name.isNullOrBlank() && cur.name == "Untitled Project") name.trim() else cur.name,
                durationMs = durationMs.coerceAtLeast(0L),
                fileSizeBytes = fileSizeBytes.coerceAtLeast(0L),
                primaryMediaUri = primaryMediaUri ?: cur.primaryMediaUri,
                modifiedAtMs = now,
                deleted = false,
                deletedAtMs = 0L,
                settings = cur.settings.copy(
                    aspectRatio = aspectRatio.ifBlank { cur.settings.aspectRatio },
                    height = exportHeight,
                    fps = exportFps
                )
            )
            list[idx] = updated
            saveAllAtomic(list)
            return updated
        }
        val cleanName = name?.trim()?.takeIf { it.isNotBlank() } ?: "NEXORA Project ${list.size + 1}"
        val created = V9ProjectRecord(
            id = projectId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
            name = cleanName,
            sourceType = if (primaryMediaUri != null) V9ProjectSourceType.VIDEO else V9ProjectSourceType.BLANK,
            durationMs = durationMs.coerceAtLeast(0L),
            fileSizeBytes = fileSizeBytes.coerceAtLeast(0L),
            primaryMediaUri = primaryMediaUri,
            createdAtMs = now,
            modifiedAtMs = now,
            historyLog = listOf("Saved draft"),
            settings = V9ProjectSettings(aspectRatio = aspectRatio.ifBlank { "Original" }, height = exportHeight, fps = exportFps)
        )
        list.add(0, created)
        saveAllAtomic(list)
        return created
    }

    fun toggleFavorite(projectId: String): Boolean {
        val list = loadAll()
        val idx = list.indexOfFirst { it.id == projectId }
        if (idx < 0) return false
        val cur = list[idx]
        list[idx] = cur.copy(favorite = !cur.favorite, modifiedAtMs = System.currentTimeMillis())
        saveAllAtomic(list)
        return true
    }

    fun updateSettings(projectId: String, settings: V9ProjectSettings): Boolean {
        val list = loadAll()
        val idx = list.indexOfFirst { it.id == projectId }
        if (idx < 0) return false
        val cur = list[idx]
        list[idx] = cur.copy(
            settings = settings,
            modifiedAtMs = System.currentTimeMillis(),
            historyLog = (cur.historyLog + "Settings updated").takeLast(25)
        )
        saveAllAtomic(list)
        return true
    }

    fun updateOrganization(projectId: String, folder: String, labels: Set<String>): Boolean {
        val list = loadAll()
        val idx = list.indexOfFirst { it.id == projectId }
        if (idx < 0) return false
        val cur = list[idx]
        list[idx] = cur.copy(
            folder = folder.ifBlank { "Default" },
            labels = labels,
            modifiedAtMs = System.currentTimeMillis()
        )
        saveAllAtomic(list)
        return true
    }

    fun exportProjectJson(projectId: String): String? =
        loadAll().firstOrNull { it.id == projectId }?.toJson()?.toString(2)

    fun importProjectJson(rawJson: String): V9ProjectRecord? = try {
        val imported = V9ProjectRecord.fromJson(JSONObject(rawJson)).copy(
            id = UUID.randomUUID().toString(),
            sourceType = V9ProjectSourceType.IMPORTED,
            modifiedAtMs = System.currentTimeMillis(),
            deleted = false
        )
        val list = loadAll()
        list.add(0, imported)
        saveAllAtomic(list)
        imported
    } catch (_: Throwable) {
        null
    }

    fun saveRecoverySnapshot(project: V9ProjectRecord) {
        saveAllAtomic(listOf(project), recoveryFile)
    }

    fun loadRecoverySnapshot(): V9ProjectRecord? {
        if (!recoveryFile.exists()) return null
        return try {
            val arr = JSONArray(recoveryFile.readText(Charsets.UTF_8))
            if (arr.length() > 0) V9ProjectRecord.fromJson(arr.getJSONObject(0)) else null
        } catch (_: Throwable) {
            null
        }
    }

    fun query(
        search: String = "",
        folder: String? = null,
        onlyFavorites: Boolean = false,
        includeDeleted: Boolean = false,
        sortBy: V9ProjectSort = V9ProjectSort.DATE_MODIFIED,
        ascending: Boolean = false
    ): List<V9ProjectRecord> {
        val q = search.trim().lowercase()
        val filtered = loadAll().filter { p ->
            (includeDeleted || !p.deleted) &&
                (folder.isNullOrBlank() || p.folder.equals(folder, ignoreCase = true)) &&
                (!onlyFavorites || p.favorite) &&
                (q.isEmpty() || p.name.lowercase().contains(q) || p.labels.any { it.lowercase().contains(q) })
        }
        val sorted = when (sortBy) {
            V9ProjectSort.NAME -> filtered.sortedBy { it.name.lowercase() }
            V9ProjectSort.DATE_MODIFIED -> filtered.sortedBy { it.modifiedAtMs }
            V9ProjectSort.DURATION -> filtered.sortedBy { it.durationMs }
            V9ProjectSort.FILE_SIZE -> filtered.sortedBy { it.fileSizeBytes }
        }
        return if (ascending) sorted else sorted.reversed()
    }

    fun detectDuplicates(): Map<String, List<V9ProjectRecord>> {
        return loadAll()
            .filter { !it.deleted }
            .groupBy { p ->
                if (p.contentHash.isNotBlank()) "hash:${p.contentHash}"
                else "meta:${p.name.trim().lowercase()}_${p.durationMs}_${p.fileSizeBytes}"
            }
            .filterValues { it.size > 1 }
    }
}
