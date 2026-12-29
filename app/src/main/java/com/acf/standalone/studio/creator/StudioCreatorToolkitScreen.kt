package com.acf.standalone.studio.creator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.core.StudioShare
import com.acf.standalone.studio.theme.StudioColors
import org.json.JSONArray
import org.json.JSONObject

data class ToolkitIdea(
    val id: String,
    val title: String,
    val script: String,
    val status: String = "Draft" // Draft -> Ready to Export -> Posted Manually
)

private const val TOOLKIT_PREFS = "nexora_v11_toolkit"
private const val KEY_IDEAS = "ideas_json"

private fun loadIdeas(context: Context): List<ToolkitIdea> {
    val raw = context.getSharedPreferences(TOOLKIT_PREFS, Context.MODE_PRIVATE).getString(KEY_IDEAS, "[]").orEmpty()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(ToolkitIdea(o.optString("id"), o.optString("title"), o.optString("script"), o.optString("status", "Draft")))
            }
        }
    }.getOrDefault(emptyList())
}

private fun saveIdeas(context: Context, list: List<ToolkitIdea>) {
    val arr = JSONArray()
    list.forEach {
        arr.put(JSONObject().apply {
            put("id", it.id)
            put("title", it.title)
            put("script", it.script)
            put("status", it.status)
        })
    }
    context.getSharedPreferences(TOOLKIT_PREFS, Context.MODE_PRIVATE).edit().putString(KEY_IDEAS, arr.toString()).apply()
}

/**
 * Honest Creator Toolkit — Ideas CRUD, Script Notes, Offline Hook/Title/Hashtag Generator,
 * Pre-Publish Checklist & direct Copy/Share. Zero fake auto-publish claims.
 */
@Composable
fun StudioCreatorToolkitScreen(
    context: Context,
    onAskAi: (prompt: String) -> Unit
) {
    var ideas by remember { mutableStateOf(loadIdeas(context)) }
    var topic by remember { mutableStateOf("") }
    var generatedPack by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val checklistItems = remember {
        mutableStateListOf(
            "Hook grabs attention in first 3 seconds" to false,
            "Audio clear & balanced (no clipping)" to false,
            "Captions readable in safe zone" to false,
            "1080P / 30fps or 60fps verified" to false,
            "Thumbnail / Cover frame selected" to false
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Creator Toolkit", style = MaterialTheme.typography.headlineSmall)
            Button(
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                onClick = { StudioHaptics.tap(context); showAddDialog = true }
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Idea", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Instant Hook / Title / Hashtag Pack
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(18.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Hook, Title & Hashtags", color = StudioColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                placeholder = { Text("Enter video topic (e.g. Budget phone review)", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = topic.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                    onClick = {
                        StudioHaptics.tap(context)
                        val t = topic.trim()
                        val tag = t.replace(Regex("[^A-Za-z0-9]"), "").take(18).ifBlank { "Creator" }
                        generatedPack = """
                            HOOKS:
                            • Stop scrolling! Here's the real truth about $t.
                            • 90% creators get $t wrong — watch this 30s fix.

                            TITLES:
                            • $t — Complete Beginner to Pro Guide
                            • I Tested $t So You Don't Have To

                            HASHTAGS:
                            #$tag #Reels #Shorts #ContentCreator #VideoEditing #NEXORA
                        """.trimIndent()
                    }
                ) { Text("Quick Pack", fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                OutlinedButton(
                    enabled = topic.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    onClick = {
                        StudioHaptics.tap(context)
                        onAskAi("Write 3 viral hooks, 3 YouTube titles, a short description, and 10 hashtags (Hindi + English) for: ${topic.trim()}")
                    }
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(15.dp), tint = StudioColors.Violet)
                    Spacer(Modifier.width(4.dp))
                    Text("Ask AI", fontSize = 12.sp)
                }
            }
            if (generatedPack.isNotBlank()) {
                Text(generatedPack, color = StudioColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Copy",
                        color = StudioColors.Cyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Creator Pack", generatedPack))
                            StudioHaptics.tap(context)
                            Toast.makeText(context, "Copied pack", Toast.LENGTH_SHORT).show()
                        }
                    )
                    Text(
                        "Share",
                        color = StudioColors.Emerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { StudioShare.shareText(context, generatedPack) }
                    )
                }
            }
        }

        // Saved Ideas
        Text("Saved Ideas & Scripts (${ideas.size})", style = MaterialTheme.typography.titleSmall, color = StudioColors.TextSecondary)
        if (ideas.isEmpty()) {
            Text("No saved ideas yet — tap New Idea to plan your next video.", color = StudioColors.TextMuted, fontSize = 12.sp)
        } else {
            ideas.forEach { idea ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(StudioColors.SurfaceCard)
                        .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(idea.title, color = StudioColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(
                            idea.status,
                            color = StudioColors.Amber,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(StudioColors.Amber.copy(alpha = 0.14f))
                                .clickable {
                                    val next = when (idea.status) {
                                        "Draft" -> "Ready to Export"
                                        "Ready to Export" -> "Posted Manually"
                                        else -> "Draft"
                                    }
                                    val updated = ideas.map { if (it.id == idea.id) it.copy(status = next) else it }
                                    ideas = updated
                                    saveIdeas(context, updated)
                                    StudioHaptics.tick(context)
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (idea.script.isNotBlank()) {
                        Text(idea.script, color = StudioColors.TextSecondary, fontSize = 12.sp, maxLines = 3)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Copy", color = StudioColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(idea.title, "${idea.title}\n\n${idea.script}"))
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        })
                        Text("Delete", color = StudioColors.Danger, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                            val updated = ideas.filterNot { it.id == idea.id }
                            ideas = updated
                            saveIdeas(context, updated)
                            StudioHaptics.heavy(context)
                        })
                    }
                }
            }
        }

        // Pre-Publish Checklist
        Text("Pre-Publish Checklist", style = MaterialTheme.typography.titleSmall, color = StudioColors.TextSecondary)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(16.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            checklistItems.forEachIndexed { idx, (label, checked) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            StudioHaptics.tick(context)
                            checklistItems[idx] = label to !checked
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = {
                            StudioHaptics.tick(context)
                            checklistItems[idx] = label to it
                        }
                    )
                    Text(label, color = if (checked) StudioColors.Emerald else StudioColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var script by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("New Video Idea", color = StudioColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title / Hook") }, singleLine = true)
                    OutlinedTextField(value = script, onValueChange = { script = it }, label = { Text("Script / Notes") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                    onClick = {
                        val updated = listOf(ToolkitIdea(java.util.UUID.randomUUID().toString(), title.trim(), script.trim())) + ideas
                        ideas = updated
                        saveIdeas(context, updated)
                        showAddDialog = false
                        StudioHaptics.heavy(context)
                    }
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel", color = StudioColors.TextMuted) }
            }
        )
    }
}
