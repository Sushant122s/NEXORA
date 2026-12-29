package com.acf.standalone.v9.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Extracted modal dialogs from NexoraEditorScreen to keep the main editor screen modular.
 */
@Composable
internal fun NexoraEditorDialogs(
    context: Context,
    projectKey: String,
    cyan: Color,
    playheadMs: Long,
    coverPreview: Bitmap?,
    onDismissCover: () -> Unit,
    showProjectManagerDialog: Boolean,
    clips: List<EditorClip>,
    audioClips: List<EditorAudioClip>,
    overlayItems: List<EditorOverlayItem>,
    onRelinkRequest: (MissingMediaEntry) -> Unit,
    onDismissProjectManager: () -> Unit,
    showExportDialog: Boolean,
    exportRes: String,
    exportFps: Int,
    exportPercent: Int,
    exportStatus: String,
    exportResult: ExportResult?,
    onCancelExport: () -> Unit,
    onDismissExport: () -> Unit
) {
    coverPreview?.let { bmp ->
        val dialogScope = rememberCoroutineScope()
        AlertDialog(
            onDismissRequest = onDismissCover,
            containerColor = Color(0xFF141923),
            titleContentColor = Color.White,
            title = { Text("Project Cover @ ${formatTimecode(playheadMs)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Cover frame",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Text(
                        "Save as PNG cover or create an offline AI cutout thumbnail (ML Kit).",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        Toast.makeText(context, "Creating offline cutout cover...", Toast.LENGTH_SHORT).show()
                        dialogScope.launch {
                            val cutRes = withContext(Dispatchers.IO) {
                                com.acf.standalone.v9.ai.NexoraOfflineBgRemover.removeBackground(
                                    source = bmp,
                                    style = com.acf.standalone.v9.ai.BgCutoutStyle.TRANSPARENT
                                )
                            }
                            cutRes.onSuccess { cutBmp ->
                                val saved = withContext(Dispatchers.IO) {
                                    NexoraProjectPersistence.saveProjectCoverBitmap(context, projectKey, cutBmp, "NEXORA_Cover_Cutout")
                                }
                                saved.onSuccess { savedName ->
                                    Toast.makeText(context, "Cutout cover saved: $savedName", Toast.LENGTH_SHORT).show()
                                    onDismissCover()
                                }.onFailure { err ->
                                    Toast.makeText(context, "Save failed: ${err.localizedMessage ?: "error"}", Toast.LENGTH_LONG).show()
                                }
                            }.onFailure { err ->
                                Toast.makeText(context, "Cutout failed: ${err.localizedMessage ?: "error"}", Toast.LENGTH_LONG).show()
                            }
                        }
                    }) { Text("Cutout PNG", color = Color(0xFFC084FC)) }
                    TextButton(onClick = {
                        val res = NexoraProjectPersistence.saveProjectCoverBitmap(context, projectKey, bmp)
                        res.onSuccess { savedName ->
                            Toast.makeText(context, "Cover saved: $savedName", Toast.LENGTH_SHORT).show()
                            val shareFile = java.io.File(context.cacheDir, "nexora_covers/$savedName")
                            if (shareFile.exists()) {
                                val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
                                com.acf.standalone.studio.core.StudioShare.shareMedia(context, uri, "image/png", "Share Video Cover")
                            }
                            onDismissCover()
                        }.onFailure { err ->
                            Toast.makeText(context, "Cover save failed: ${err.localizedMessage ?: "error"}", Toast.LENGTH_LONG).show()
                        }
                    }) { Text("Save Cover", color = cyan) }
                }
            },
            dismissButton = { TextButton(onClick = onDismissCover) { Text("Cancel", color = Color(0xFF94A3B8)) } }
        )
    }

    if (showProjectManagerDialog) {
        NexoraProjectManagerDialog(
            context = context,
            clips = clips,
            audioClips = audioClips,
            overlays = overlayItems,
            onRelinkRequest = onRelinkRequest,
            onDismiss = onDismissProjectManager
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { if (exportResult != null) onDismissExport() },
            containerColor = Color(0xFF141923),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = {
                Text(
                    if (exportResult?.success == true) "Export Complete" else "Exporting Video ($exportRes · ${exportFps}fps)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(
                        progress = { (exportPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = cyan,
                        trackColor = Color(0xFF1E293B)
                    )
                    Text(
                        text = exportResult?.let {
                            if (it.success) "${it.message}\nSaved: ${it.displayPath}"
                            else it.message
                        } ?: "$exportStatus ($exportPercent%)",
                        fontSize = 12.sp
                    )
                }
            },
            confirmButton = {
                val res = exportResult
                if (res != null && res.success && res.outputUri != null) {
                    TextButton(onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "video/mp4"
                            putExtra(Intent.EXTRA_STREAM, res.outputUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(share, "Share NEXORA Video")) }
                    }) { Text("Share", color = cyan) }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (exportResult == null) onCancelExport()
                    onDismissExport()
                }) { Text(if (exportResult == null) "Cancel" else "Close", color = Color(0xFF94A3B8)) }
            }
        )
    }
}
