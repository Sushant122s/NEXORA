package com.acf.standalone.v9.ui

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.NexoraAtomicFile
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NexoraDraftInfo(
    val file: File,
    val displayName: String,
    val savedAtMs: Long,
    val clipCount: Int,
    val sizeBytes: Long
)

data class MissingMediaEntry(
    val id: String,
    val kind: String, // "Video", "Audio", "Overlay"
    val label: String,
    val uriString: String
)

object NexoraProjectDraftManager {

    private fun projectsDir(context: Context): File {
        return File(context.filesDir, "nexora_v9_projects").apply { mkdirs() }
    }

    fun listDrafts(context: Context): List<NexoraDraftInfo> {
        val dir = projectsDir(context)
        val files = dir.listFiles()?.filter { it.isFile && it.name.startsWith("proj_") && it.name.endsWith(".json") }.orEmpty()
        return files.mapNotNull { file ->
            try {
                val root = JSONObject(file.readText())
                val clips = root.optJSONArray("clips")
                val firstClipLabel = clips?.optJSONObject(0)?.optString("label", "")?.trim().orEmpty()
                val fallbackName = firstClipLabel.ifBlank { file.nameWithoutExtension }
                val name = root.optString("displayName", fallbackName).ifBlank { fallbackName }
                val savedAt = root.optLong("savedAt", file.lastModified())
                NexoraDraftInfo(
                    file = file,
                    displayName = name,
                    savedAtMs = savedAt,
                    clipCount = clips?.length() ?: 0,
                    sizeBytes = file.length()
                )
            } catch (_: Exception) {
                null
            }
        }.sortedByDescending { it.savedAtMs }
    }

    fun renameDraft(file: File, newName: String): Boolean {
        val clean = newName.trim().take(60)
        if (clean.isEmpty() || !file.exists()) return false
        return try {
            val root = JSONObject(file.readText())
            root.put("displayName", clean)
            root.put("savedAt", System.currentTimeMillis())
            NexoraAtomicFile.writeUtf8Atomic(file, root.toString())
        } catch (_: Exception) {
            false
        }
    }

    fun duplicateDraft(context: Context, source: NexoraDraftInfo): Boolean {
        if (!source.file.exists()) return false
        return try {
            val root = JSONObject(source.file.readText())
            root.put("displayName", "${source.displayName} (Copy)")
            root.put("savedAt", System.currentTimeMillis())
            val copyFile = File(projectsDir(context), "proj_copy_${System.currentTimeMillis()}.json")
            NexoraAtomicFile.writeUtf8Atomic(copyFile, root.toString())
        } catch (_: Exception) {
            false
        }
    }

    fun deleteDraft(file: File): Boolean {
        return try {
            file.exists() && file.delete()
        } catch (_: Exception) {
            false
        }
    }

    fun isUriAccessible(context: Context, uri: Uri): Boolean {
        return try {
            if (uri.scheme == "file") {
                val path = uri.path ?: return false
                File(path).exists()
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun detectMissingMedia(
        context: Context,
        clips: List<EditorClip>,
        audioClips: List<EditorAudioClip>,
        overlays: List<EditorOverlayItem>
    ): List<MissingMediaEntry> {
        val missing = mutableListOf<MissingMediaEntry>()
        clips.forEach { c ->
            if (!isUriAccessible(context, c.uri)) {
                missing.add(MissingMediaEntry(c.id, "Video", c.label, c.uri.toString()))
            }
        }
        audioClips.forEach { a ->
            if (!isUriAccessible(context, a.uri)) {
                missing.add(MissingMediaEntry(a.id, "Audio", a.label, a.uri.toString()))
            }
        }
        overlays.forEach { ov ->
            if (!isUriAccessible(context, ov.uri)) {
                missing.add(MissingMediaEntry(ov.id, "Overlay", ov.label, ov.uri.toString()))
            }
        }
        return missing
    }
}

@Composable
fun NexoraProjectManagerDialog(
    context: Context,
    clips: List<EditorClip>,
    audioClips: List<EditorAudioClip>,
    overlays: List<EditorOverlayItem>,
    onRelinkRequest: (MissingMediaEntry) -> Unit,
    onDismiss: () -> Unit
) {
    val cyan = Color(0xFF22D3EE)
    var refreshTick by remember { mutableIntStateOf(0) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Drafts, 1 = Missing Media
    var renamingDraft by remember { mutableStateOf<NexoraDraftInfo?>(null) }
    var renameText by remember { mutableStateOf("") }

    val drafts = remember(refreshTick) { NexoraProjectDraftManager.listDrafts(context) }
    val missingMedia = remember(clips, audioClips, overlays, refreshTick) {
        NexoraProjectDraftManager.detectMissingMedia(context, clips, audioClips, overlays)
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141923),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Project Manager", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Drafts (${drafts.size})",
                        color = if (activeTab == 0) cyan else Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { activeTab = 0 }
                    )
                    Text(
                        "Media (${missingMedia.size})",
                        color = if (activeTab == 1) Color(0xFFF59E0B) else Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { activeTab = 1 }
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeTab == 0) {
                    if (drafts.isEmpty()) {
                        Text("Abhi koi saved draft nahi hai.", fontSize = 12.sp, color = Color(0xFF94A3B8))
                    } else {
                        drafts.forEach { d ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF1E2433))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    d.displayName,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${d.clipCount} clips · ${dateFmt.format(Date(d.savedAtMs))} · ${(d.sizeBytes / 1024).coerceAtLeast(1)} KB",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 10.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        "Rename",
                                        color = cyan,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            renamingDraft = d
                                            renameText = d.displayName
                                        }
                                    )
                                    Text(
                                        "Duplicate",
                                        color = Color(0xFFA78BFA),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            NexoraProjectDraftManager.duplicateDraft(context, d)
                                            refreshTick++
                                        }
                                    )
                                    Text(
                                        "Delete",
                                        color = Color(0xFFEF4444),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            NexoraProjectDraftManager.deleteDraft(d.file)
                                            refreshTick++
                                        }
                                    )
                                }
                            }
                        }
                    }

                    renamingDraft?.let { target ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, cyan, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Rename Draft", color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = renameText,
                                onValueChange = { renameText = it },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = cyan
                                )
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "Save",
                                    color = cyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        NexoraProjectDraftManager.renameDraft(target.file, renameText)
                                        renamingDraft = null
                                        refreshTick++
                                    }
                                )
                                Text(
                                    "Cancel",
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.sp,
                                    modifier = Modifier.clickable { renamingDraft = null }
                                )
                            }
                        }
                    }
                } else {
                    if (missingMedia.isEmpty()) {
                        Text("All timeline media files are linked and accessible.", color = Color(0xFF10B981), fontSize = 12.sp)
                    } else {
                        missingMedia.forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF2A1D1D))
                                    .border(1.dp, Color(0xFFEF4444), RoundedCornerShape(8.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${entry.kind}: ${entry.label}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("File missing / permission lost", color = Color(0xFFFCA5A5), fontSize = 9.sp)
                                }
                                Text(
                                    "Relink",
                                    color = cyan,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clickable { onRelinkRequest(entry) }
                                        .padding(start = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { refreshTick++ }) { Text("Refresh", color = cyan) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = Color(0xFF94A3B8)) }
        }
    )
}
