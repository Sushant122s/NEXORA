package com.acf.standalone.studio.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/**
 * Direct Share helper so users can immediately upload exported videos/photos
 * to YouTube, Instagram Reels/Stories, WhatsApp, or any installed app.
 */
object StudioShare {
    fun shareMedia(context: Context, uri: Uri, mimeType: String, title: String = "Share with NEXORA AI") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, title))
        }.onFailure {
            Toast.makeText(context, "No app found to share this file.", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareText(context: Context, text: String, title: String = "Share text") {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, title))
        }.onFailure {
            Toast.makeText(context, "Unable to open share sheet.", Toast.LENGTH_SHORT).show()
        }
    }
}
