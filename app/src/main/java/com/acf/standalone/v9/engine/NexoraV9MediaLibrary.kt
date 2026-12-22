package com.acf.standalone.v9.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

enum class V9MediaType { VIDEO, AUDIO, IMAGE }
enum class V9MediaFilter { ALL, VIDEOS, IMAGES, AUDIO, RECENT, FAVORITES }
enum class V9MediaSort { NAME, DATE_IMPORTED, DURATION, FILE_SIZE }

object V9SupportedFormats {
    val VIDEO_EXT = setOf("mp4", "mov", "mkv", "avi", "webm", "m4v", "3gp")
    val AUDIO_EXT = setOf("mp3", "wav", "aac", "m4a", "flac", "ogg")
    val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "bmp", "gif", "tiff", "tif", "svg")

    val VIDEO_MIME_TYPES = arrayOf(
        "video/mp4", "video/quicktime", "video/x-matroska",
        "video/x-msvideo", "video/webm", "video/x-m4v", "video/3gpp", "video/*"
    )
    val AUDIO_MIME_TYPES = arrayOf(
        "audio/mpeg", "audio/wav", "audio/x-wav", "audio/aac",
        "audio/mp4", "audio/x-m4a", "audio/flac", "audio/ogg", "audio/*"
    )
    val IMAGE_MIME_TYPES = arrayOf(
        "image/jpeg", "image/png", "image/webp", "image/bmp",
        "image/gif", "image/tiff", "image/svg+xml", "image/*"
    )

    fun detectType(fileName: String, mimeType: String? = null): V9MediaType? {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = mimeType?.lowercase(Locale.US).orEmpty()
        return when {
            mime.startsWith("video/") || ext in VIDEO_EXT -> V9MediaType.VIDEO
            mime.startsWith("audio/") || ext in AUDIO_EXT -> V9MediaType.AUDIO
            mime.startsWith("image/") || ext in IMAGE_EXT -> V9MediaType.IMAGE
            else -> null
        }
    }

    fun isSupported(fileName: String, mimeType: String? = null): Boolean =
        detectType(fileName, mimeType) != null
}

data class V9MediaItem(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val uriString: String,
    val type: V9MediaType,
    val mimeType: String = "",
    val formatExt: String = "",
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val hasAlphaChannel: Boolean = false,
    val importedAtMs: Long = System.currentTimeMillis(),
    val favorite: Boolean = false,
    val folder: String = "Default",
    val thumbnailPath: String? = null,
    val waveformPeaks: List<Float> = emptyList(),
    val isMissing: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("displayName", displayName)
        put("uriString", uriString)
        put("type", type.name)
        put("mimeType", mimeType)
        put("formatExt", formatExt)
        put("durationMs", durationMs)
        put("width", width)
        put("height", height)
        put("fileSizeBytes", fileSizeBytes)
        put("hasAlphaChannel", hasAlphaChannel)
        put("importedAtMs", importedAtMs)
        put("favorite", favorite)
        put("folder", folder)
        put("thumbnailPath", thumbnailPath ?: "")
        put("waveformPeaks", JSONArray(waveformPeaks.map { it.toDouble() }))
        put("isMissing", isMissing)
    }

    companion object {
        fun fromJson(o: JSONObject): V9MediaItem {
            val peaks = mutableListOf<Float>()
            o.optJSONArray("waveformPeaks")?.let { arr ->
                for (i in 0 until arr.length()) peaks.add(arr.optDouble(i, 0.0).toFloat())
            }
            return V9MediaItem(
                id = o.optString("id", UUID.randomUUID().toString()),
                displayName = o.optString("displayName", "Media"),
                uriString = o.optString("uriString", ""),
                type = runCatching { V9MediaType.valueOf(o.optString("type", "VIDEO")) }
                    .getOrDefault(V9MediaType.VIDEO),
                mimeType = o.optString("mimeType", ""),
                formatExt = o.optString("formatExt", ""),
                durationMs = o.optLong("durationMs", 0L),
                width = o.optInt("width", 0),
                height = o.optInt("height", 0),
                fileSizeBytes = o.optLong("fileSizeBytes", 0L),
                hasAlphaChannel = o.optBoolean("hasAlphaChannel", false),
                importedAtMs = o.optLong("importedAtMs", System.currentTimeMillis()),
                favorite = o.optBoolean("favorite", false),
                folder = o.optString("folder", "Default"),
                thumbnailPath = o.optString("thumbnailPath", "").ifEmpty { null },
                waveformPeaks = peaks,
                isMissing = o.optBoolean("isMissing", false)
            )
        }
    }
}

class NexoraV9MediaLibrary(private val context: Context) {

    private val indexFile = File(context.filesDir, "nexora_v9_media_library.json")
    private val thumbDir = File(context.filesDir, "media_thumbs").apply { if (!exists()) mkdirs() }

    fun loadAll(): MutableList<V9MediaItem> {
        if (!indexFile.exists()) return mutableListOf()
        return try {
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            MutableList(arr.length()) { i -> V9MediaItem.fromJson(arr.getJSONObject(i)) }
        } catch (_: Throwable) {
            mutableListOf()
        }
    }

    private fun saveAllAtomic(list: List<V9MediaItem>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        val tmp = File(indexFile.parentFile, "${indexFile.name}.tmp")
        FileOutputStream(tmp).use { fos ->
            fos.write(arr.toString().toByteArray(Charsets.UTF_8))
            fos.flush()
            fos.fd.sync()
        }
        if (!tmp.renameTo(indexFile)) {
            indexFile.writeBytes(tmp.readBytes())
            tmp.delete()
        }
    }

    fun importSingle(uri: Uri, folder: String = "Default", generateThumb: Boolean = true): V9MediaItem? {
        val resolver = context.contentResolver
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "media_${System.currentTimeMillis()}"
        var size = 0L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0 && !c.isNull(ni)) name = c.getString(ni)
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
        }
        val mime = resolver.getType(uri).orEmpty()
        val type = V9SupportedFormats.detectType(name, mime) ?: return null
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)

        var durationMs = 0L
        var width = 0
        var height = 0
        var hasAlpha = (ext == "png" || ext == "webp" || ext == "svg")

        if (type == V9MediaType.VIDEO || type == V9MediaType.AUDIO) {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, uri)
                durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                if (type == V9MediaType.VIDEO) {
                    width = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { mmr.release() }
            }
        } else if (type == V9MediaType.IMAGE && ext != "svg") {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                width = opts.outWidth.coerceAtLeast(0)
                height = opts.outHeight.coerceAtLeast(0)
            }
        }

        val id = UUID.randomUUID().toString()
        val thumbPath = if (generateThumb && type != V9MediaType.AUDIO) {
            generateThumbnail(id, uri, type, ext)
        } else null

        val item = V9MediaItem(
            id = id,
            displayName = name,
            uriString = uri.toString(),
            type = type,
            mimeType = mime,
            formatExt = ext,
            durationMs = durationMs,
            width = width,
            height = height,
            fileSizeBytes = size,
            hasAlphaChannel = hasAlpha,
            folder = folder.ifBlank { "Default" },
            thumbnailPath = thumbPath,
            isMissing = false
        )
        val list = loadAll()
        list.add(0, item)
        saveAllAtomic(list)
        return item
    }

    fun importBatch(uris: List<Uri>, folder: String = "Default"): List<V9MediaItem> =
        uris.mapNotNull { runCatching { importSingle(it, folder) }.getOrNull() }

    private fun generateThumbnail(id: String, uri: Uri, type: V9MediaType, ext: String): String? {
        val outFile = File(thumbDir, "$id.jpg")
        return try {
            val bmp: Bitmap? = if (type == V9MediaType.VIDEO) {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(context, uri)
                    mmr.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    runCatching { mmr.release() }
                }
            } else if (ext != "svg") {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } else {
                null
            }
            if (bmp == null) return null
            val scaled = if (bmp.width > 320) {
                val h = (bmp.height * (320f / bmp.width)).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bmp, 320, h, true)
            } else bmp
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 78, fos)
                fos.flush()
            }
            if (scaled !== bmp) scaled.recycle()
            bmp.recycle()
            outFile.absolutePath
        } catch (_: Throwable) {
            null
        }
    }

    fun query(
        filter: V9MediaFilter = V9MediaFilter.ALL,
        search: String = "",
        sortBy: V9MediaSort = V9MediaSort.DATE_IMPORTED,
        ascending: Boolean = false
    ): List<V9MediaItem> {
        val q = search.trim().lowercase(Locale.US)
        val filtered = loadAll().filter { item ->
            val filterOk = when (filter) {
                V9MediaFilter.ALL -> true
                V9MediaFilter.VIDEOS -> item.type == V9MediaType.VIDEO
                V9MediaFilter.IMAGES -> item.type == V9MediaType.IMAGE
                V9MediaFilter.AUDIO -> item.type == V9MediaType.AUDIO
                V9MediaFilter.RECENT -> true
                V9MediaFilter.FAVORITES -> item.favorite
            }
            val searchOk = q.isEmpty() ||
                item.displayName.lowercase(Locale.US).contains(q) ||
                item.formatExt.contains(q) ||
                item.folder.lowercase(Locale.US).contains(q)
            filterOk && searchOk
        }
        val sorted = when (sortBy) {
            V9MediaSort.NAME -> filtered.sortedBy { it.displayName.lowercase(Locale.US) }
            V9MediaSort.DATE_IMPORTED -> filtered.sortedBy { it.importedAtMs }
            V9MediaSort.DURATION -> filtered.sortedBy { it.durationMs }
            V9MediaSort.FILE_SIZE -> filtered.sortedBy { it.fileSizeBytes }
        }
        val ordered = if (ascending) sorted else sorted.reversed()
        return if (filter == V9MediaFilter.RECENT) ordered.take(30) else ordered
    }

    fun renameMedia(id: String, newName: String): Boolean {
        if (newName.isBlank()) return false
        val list = loadAll()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return false
        list[idx] = list[idx].copy(displayName = newName.trim())
        saveAllAtomic(list)
        return true
    }

    fun toggleFavorite(id: String): Boolean {
        val list = loadAll()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val cur = list[idx]
        list[idx] = cur.copy(favorite = !cur.favorite)
        saveAllAtomic(list)
        return true
    }

    fun deleteMedia(id: String): Boolean {
        val list = loadAll()
        val target = list.firstOrNull { it.id == id } ?: return false
        target.thumbnailPath?.let { runCatching { File(it).delete() } }
        list.removeAll { it.id == id }
        saveAllAtomic(list)
        return true
    }

    fun replaceOrRelinkMedia(id: String, newUri: Uri): Boolean {
        val list = loadAll()
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val cur = list[idx]
        val thumb = if (cur.type != V9MediaType.AUDIO) {
            generateThumbnail(cur.id, newUri, cur.type, cur.formatExt)
        } else cur.thumbnailPath
        list[idx] = cur.copy(uriString = newUri.toString(), thumbnailPath = thumb, isMissing = false)
        saveAllAtomic(list)
        return true
    }

    fun auditMissingMedia(): Int {
        val list = loadAll()
        var missingCount = 0
        val updated = list.map { item ->
            val accessible = runCatching {
                val uri = Uri.parse(item.uriString)
                context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
            }.getOrDefault(false)
            if (!accessible) missingCount++
            if (item.isMissing != !accessible) item.copy(isMissing = !accessible) else item
        }
        saveAllAtomic(updated)
        return missingCount
    }
}
