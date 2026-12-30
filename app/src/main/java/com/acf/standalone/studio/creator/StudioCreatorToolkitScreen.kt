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
private const val KEY_CHECKLIST = "checklist_json"

private val DEFAULT_CHECKLIST_LABELS = listOf(
    "Hook grabs attention in first 3 seconds",
    "Audio clear & balanced (no clipping)",
    "Captions readable in safe zone",
    "1080P / 30fps or 60fps verified",
    "Thumbnail / Cover frame selected"
)

private fun loadChecklistState(context: Context): List<Boolean> {
    val raw = context.getSharedPreferences(TOOLKIT_PREFS, Context.MODE_PRIVATE).getString(KEY_CHECKLIST, "[]").orEmpty()
    val parsed = runCatching {
        val arr = JSONArray(raw)
        List(DEFAULT_CHECKLIST_LABELS.size) { idx -> arr.optBoolean(idx, false) }
    }.getOrNull()
    return parsed ?: List(DEFAULT_CHECKLIST_LABELS.size) { false }
}

private fun saveChecklistState(context: Context, states: List<Boolean>) {
    val arr = JSONArray()
    states.forEach { arr.put(it) }
    context.getSharedPreferences(TOOLKIT_PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CHECKLIST, arr.toString()).apply()
}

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
    var editingIdea by remember { mutableStateOf<ToolkitIdea?>(null) }
    var pendingDeleteIdea by remember { mutableStateOf<ToolkitIdea?>(null) }

    val initialChecks = remember { loadChecklistState(context) }
    val checklistItems = remember {
        mutableStateListOf<Pair<String, Boolean>>().apply {
            DEFAULT_CHECKLIST_LABELS.forEachIndexed { idx, lbl ->
                add(lbl to (initialChecks.getOrNull(idx) ?: false))
            }
        }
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
                placeholder = { Text("Enter video topic (e.g. Budget phone review)", fontSize = 12.sp, color = StudioColors.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = StudioColors.TextPrimary,
                    unfocusedTextColor = StudioColors.TextPrimary,
                    focusedBorderColor = StudioColors.Cyan,
                    unfocusedBorderColor = StudioColors.BorderHairline,
                    focusedContainerColor = StudioColors.BgObsidian,
                    unfocusedContainerColor = StudioColors.BgObsidian
                ),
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
                        Text("Edit", color = StudioColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                            StudioHaptics.tap(context)
                            editingIdea = idea
                        })
                        Text("Copy", color = StudioColors.Cyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText(idea.title, "${idea.title}\n\n${idea.script}"))
                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                        })
                        Text("Share", color = StudioColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                            StudioHaptics.tap(context)
                            StudioShare.shareText(context, "${idea.title}\n\n${idea.script}")
                        })
                        Text("Delete", color = StudioColors.Danger, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable {
                            StudioHaptics.tap(context)
                            pendingDeleteIdea = idea
                        })
                    }
                }
            }
        }

        // Pre-Publish Checklist
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Pre-Publish Checklist", style = MaterialTheme.typography.titleSmall, color = StudioColors.TextSecondary)
            if (checklistItems.any { it.second }) {
                Text(
                    "Reset",
                    color = StudioColors.Cyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable {
                        StudioHaptics.tap(context)
                        DEFAULT_CHECKLIST_LABELS.forEachIndexed { idx, lbl -> checklistItems[idx] = lbl to false }
                        saveChecklistState(context, checklistItems.map { it.second })
                    }
                )
            }
        }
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
                            saveChecklistState(context, checklistItems.map { it.second })
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        colors = CheckboxDefaults.colors(
                            checkedColor = StudioColors.Cyan,
                            checkmarkColor = StudioColors.BgObsidian,
                            uncheckedColor = StudioColors.TextMuted
                        ),
                        onCheckedChange = {
                            StudioHaptics.tick(context)
                            checklistItems[idx] = label to it
                            saveChecklistState(context, checklistItems.map { it.second })
                        }
                    )
                    Text(label, color = if (checked) StudioColors.Emerald else StudioColors.TextSecondary, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    pendingDeleteIdea?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteIdea = null },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("Delete Idea?", color = StudioColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = { Text("Remove \"${target.title}\" and its script notes?", color = StudioColors.TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Danger, contentColor = StudioColors.TextPrimary),
                    onClick = {
                        val updated = ideas.filterNot { it.id == target.id }
                        ideas = updated
                        saveIdeas(context, updated)
                        pendingDeleteIdea = null
                        StudioHaptics.heavy(context)
                    }
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteIdea = null }) { Text("Cancel", color = StudioColors.TextMuted) }
            }
        )
    }

    if (showAddDialog || editingIdea != null) {
        val editing = editingIdea
        var title by remember(editing) { mutableStateOf(editing?.title.orEmpty()) }
        var script by remember(editing) { mutableStateOf(editing?.script.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false; editingIdea = null },
            containerColor = StudioColors.SurfaceCard,
            title = { Text(if (editing != null) "Edit Video Idea" else "New Video Idea", color = StudioColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title / Hook") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = StudioColors.TextPrimary,
                            unfocusedTextColor = StudioColors.TextPrimary,
                            focusedBorderColor = StudioColors.Cyan,
                            unfocusedBorderColor = StudioColors.BorderHairline
                        )
                    )
                    OutlinedTextField(
                        value = script,
                        onValueChange = { script = it },
                        label = { Text("Script / Notes") },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = StudioColors.TextPrimary,
                            unfocusedTextColor = StudioColors.TextPrimary,
                            focusedBorderColor = StudioColors.Cyan,
                            unfocusedBorderColor = StudioColors.BorderHairline
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                    onClick = {
                        val updated = if (editing != null) {
                            ideas.map { if (it.id == editing.id) it.copy(title = title.trim(), script = script.trim()) else it }
                        } else {
                            listOf(ToolkitIdea(java.util.UUID.randomUUID().toString(), title.trim(), script.trim())) + ideas
                        }
                        ideas = updated
                        saveIdeas(context, updated)
                        showAddDialog = false
                        editingIdea = null
                        StudioHaptics.heavy(context)
                    }
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false; editingIdea = null }) { Text("Cancel", color = StudioColors.TextMuted) }
            }
        )
    }
}
