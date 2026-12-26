package com.acf.standalone.v9.ui

import android.content.Context
import android.net.Uri
import com.acf.standalone.v9.engine.V9MediaType
import com.acf.standalone.v9.engine.V9SupportedFormats
import java.util.Locale

/**
 * Pure-JVM routing, MIME classification, and safe diagnostic formatting
 * for main-track clips (video vs still image vs freeze frame).
 *
 * Root cause prevented:
 * Still image clips (JPG/JPEG/PNG/WEBP, including content:// URIs) must never
 * be fed into ExoPlayer's container extractor pipeline; doing so fails with
 * ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED.
 */
enum class MainClipRendererType {
    EXO_PLAYER_VIDEO,
    IMAGE_FRAME,
    FREEZE_FRAME
}

object NexoraMediaSourceRouter {
    const val DEFAULT_IMAGE_CLIP_DURATION_MS = 5000L

    private val EXTENSION_TO_MIME = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "bmp" to "image/bmp",
        "gif" to "image/gif",
        "tiff" to "image/tiff",
        "tif" to "image/tiff",
        "svg" to "image/svg+xml"
    )

    private fun extractExtension(nameOrUri: String): String {
        val withoutQuery = nameOrUri.substringBefore('?').substringBefore('#')
        val segment = withoutQuery.substringAfterLast('/')
        return segment.substringAfterLast('.', "").lowercase(Locale.US)
    }

    /**
     * Classifies whether a clip represents a still image based on ContentResolver/explicit MIME,
     * display label extension, or URI path extension (safe for content:// URIs with no extension).
     */
    fun isImageMedia(
        displayName: String,
        uriString: String,
        mimeType: String?
    ): Boolean {
        val mime = mimeType?.trim()?.lowercase(Locale.US).orEmpty()
        if (mime.startsWith("image/")) return true
        if (mime.startsWith("video/") || mime.startsWith("audio/")) return false

        val detectedFromName = V9SupportedFormats.detectType(displayName, null)
        if (detectedFromName == V9MediaType.IMAGE) return true
        if (detectedFromName == V9MediaType.VIDEO || detectedFromName == V9MediaType.AUDIO) return false

        val uriExt = extractExtension(uriString)
        return uriExt in V9SupportedFormats.IMAGE_EXT
    }

    fun isImageMedia(context: Context, uri: Uri, displayName: String): Boolean {
        val resolvedMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        return isImageMedia(displayName, uri.toString(), resolvedMime)
    }

    fun resolveMimeType(
        displayName: String,
        uriString: String,
        mimeType: String?
    ): String {
        val cleanMime = mimeType?.trim()?.lowercase(Locale.US).orEmpty()
        if (cleanMime.isNotEmpty() && cleanMime != "*/*") return cleanMime

        val extFromName = extractExtension(displayName)
        EXTENSION_TO_MIME[extFromName]?.let { return it }

        val extFromUri = extractExtension(uriString)
        EXTENSION_TO_MIME[extFromUri]?.let { return it }

        return ""
    }

    fun resolveImageMimeType(
        displayName: String,
        uriString: String,
        mimeType: String?
    ): String {
        val resolved = resolveMimeType(displayName, uriString, mimeType)
        return if (resolved.startsWith("image/")) resolved else "image/jpeg"
    }

    fun resolveMimeType(context: Context, uri: Uri, displayName: String): String {
        val resolverMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        return resolveMimeType(displayName, uri.toString(), resolverMime)
    }

    fun resolveMainClipRenderer(
        isImage: Boolean,
        isFreezeFrame: Boolean
    ): MainClipRendererType = when {
        isFreezeFrame -> MainClipRendererType.FREEZE_FRAME
        isImage -> MainClipRendererType.IMAGE_FRAME
        else -> MainClipRendererType.EXO_PLAYER_VIDEO
    }

    fun shouldRouteToExoPlayer(
        isImage: Boolean,
        isFreezeFrame: Boolean
    ): Boolean = resolveMainClipRenderer(isImage, isFreezeFrame) == MainClipRendererType.EXO_PLAYER_VIDEO

    fun defaultDurationForMediaMs(
        isImage: Boolean,
        probedDurationMs: Long,
        defaultImageDurationMs: Long = DEFAULT_IMAGE_CLIP_DURATION_MS
    ): Long = if (isImage) {
        defaultImageDurationMs.coerceAtLeast(500L)
    } else {
        probedDurationMs.coerceAtLeast(500L)
    }

    fun isImageClipForExport(
        explicitIsImage: Boolean,
        sourceUriString: String,
        resolvedMimeType: String?
    ): Boolean {
        if (explicitIsImage) return true
        return isImageMedia(
            displayName = "",
            uriString = sourceUriString,
            mimeType = resolvedMimeType
        )
    }

    /**
     * Checks whether the app can open an input stream for the URI without leaking contents.
     */
    fun canReadStream(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    }.getOrDefault(false)

    /**
     * Privacy-safe diagnostic context for player errors.
     * Deliberately excludes full URI paths, query parameters, tokens, and media contents.
     */
    fun formatPlayerDiagnosticContext(
        rendererType: MainClipRendererType,
        uriScheme: String?,
        mimeType: String?,
        isImage: Boolean,
        isFreezeFrame: Boolean,
        playheadMs: Long,
        totalDurationMs: Long,
        clipCount: Int,
        streamReadable: Boolean?,
        causeSummary: String?
    ): String {
        val scheme = uriScheme?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: "unknown"
        val mime = mimeType?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: "unknown"
        val readable = streamReadable?.toString() ?: "unknown"
        val cause = causeSummary?.replace('\n', ' ')?.take(160)?.takeIf { it.isNotBlank() } ?: "none"
        return "renderer=${rendererType.name}, scheme=$scheme, mime=$mime, " +
            "isImage=$isImage, isFreeze=$isFreezeFrame, streamReadable=$readable, " +
            "playhead=$playheadMs, total=$totalDurationMs, clips=$clipCount, cause=$cause"
    }

    /**
     * Returns a short safe breadcrumb tag without exposing private paths or query strings.
     */
    fun safeUriBreadcrumb(uri: Uri?, mimeType: String? = null): String {
        val scheme = uri?.scheme?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: "unknown"
        val mime = mimeType?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: "unknown"
        return "scheme=$scheme mime=$mime"
    }
}
