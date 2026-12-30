package com.acf.standalone.studio.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.core.StudioShare
import com.acf.standalone.studio.theme.StudioColors
import com.acf.standalone.v9.engine.NexoraV9AiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AiMessage(val isUser: Boolean, val text: String, val isError: Boolean = false)

private const val AI_CHAT_PREFS = "nexora_v11_ai_chat"
private const val KEY_CHAT_HISTORY = "messages_json"
private const val MAX_PERSISTED_MESSAGES = 40
private const val MAX_CONTEXT_TURNS = 12

private fun loadAiHistory(context: Context): List<AiMessage> {
    val raw = context.getSharedPreferences(AI_CHAT_PREFS, Context.MODE_PRIVATE).getString(KEY_CHAT_HISTORY, "[]").orEmpty()
    return runCatching {
        val arr = JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val txt = o.optString("text")
                if (txt.isNotBlank()) add(AiMessage(o.optBoolean("isUser"), txt, o.optBoolean("isError")))
            }
        }
    }.getOrDefault(emptyList())
}

private fun saveAiHistory(context: Context, list: List<AiMessage>) {
    val arr = JSONArray()
    list.takeLast(MAX_PERSISTED_MESSAGES).forEach {
        arr.put(JSONObject().apply {
            put("isUser", it.isUser)
            put("text", it.text)
            put("isError", it.isError)
        })
    }
    context.getSharedPreferences(AI_CHAT_PREFS, Context.MODE_PRIVATE).edit().putString(KEY_CHAT_HISTORY, arr.toString()).apply()
}

internal fun buildGeminiContentsJson(history: List<AiMessage>, newUserPrompt: String): JSONArray {
    val arr = JSONArray()
    history.filterNot { it.isError }.takeLast(MAX_CONTEXT_TURNS).forEach { msg ->
        arr.put(JSONObject().apply {
            put("role", if (msg.isUser) "user" else "model")
            put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
        })
    }
    arr.put(JSONObject().apply {
        put("role", "user")
        put("parts", JSONArray().put(JSONObject().put("text", newUserPrompt)))
    })
    return arr
}

/**
 * Clean full-screen AI SUSHANT chat powered by the existing KeyVault-encrypted Gemini backend.
 * Zero plaintext key storage, multi-turn memory, persistent history, Hindi/English ready, Copy / Share / Retry / Clear.
 */
@Composable
fun StudioAiSushantScreen(context: Context, initialPrompt: String = "") {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var messages by remember { mutableStateOf(loadAiHistory(context)) }
    var input by remember { mutableStateOf(initialPrompt) }
    var busy by remember { mutableStateOf(false) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var hasKey by remember { mutableStateOf(NexoraV9AiConfig.getApiKey(context).isNotEmpty()) }

    LaunchedEffect(initialPrompt) {
        if (initialPrompt.isNotBlank()) input = initialPrompt
    }

    fun updateMessages(next: List<AiMessage>) {
        messages = next
        saveAiHistory(context, next)
    }

    fun sendMessage(promptText: String) {
        val clean = promptText.trim()
        if (clean.isEmpty() || busy) return
        val apiKey = NexoraV9AiConfig.getApiKey(context)
        if (apiKey.isEmpty()) {
            showKeyDialog = true
            return
        }
        StudioHaptics.tap(context)
        val priorHistory = messages
        updateMessages(messages + AiMessage(isUser = true, text = clean))
        input = ""
        busy = true
        val model = NexoraV9AiConfig.getModel(context)
        scope.launch {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
            val res = withContext(Dispatchers.IO) {
                callGemini(apiKey, model, priorHistory, clean)
            }
            busy = false
            res.onSuccess { reply ->
                StudioHaptics.tick(context)
                updateMessages(messages + AiMessage(isUser = false, text = reply))
            }.onFailure { err ->
                updateMessages(
                    messages + AiMessage(
                        isUser = false,
                        text = err.localizedMessage ?: "Gemini request failed. Check key & internet.",
                        isError = true
                    )
                )
            }
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.BgObsidian)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioColors.Violet.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = StudioColors.Violet, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("AI SUSHANT", color = StudioColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (hasKey) "Gemini · Ready" else "Tap key icon to connect Gemini",
                        color = if (hasKey) StudioColors.Emerald else StudioColors.Amber,
                        fontSize = 11.sp
                    )
                }
            }
            Row {
                IconButton(onClick = { StudioHaptics.tap(context); showKeyDialog = true }) {
                    Icon(Icons.Rounded.Key, contentDescription = "API Key", tint = StudioColors.Cyan)
                }
                IconButton(
                    enabled = messages.isNotEmpty(),
                    onClick = { StudioHaptics.tap(context); showClearDialog = true }
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear", tint = if (messages.isNotEmpty()) StudioColors.TextMuted else StudioColors.TextMuted.copy(alpha = 0.35f))
                }
            }
        }

        // Messages
        if (messages.isEmpty()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = StudioColors.Violet, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(10.dp))
                Text("Ask AI SUSHANT anything", color = StudioColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text("Hindi or English · Video scripts, hooks, editing tips", color = StudioColors.TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(18.dp))
                listOf(
                    "Write a 30s Hindi YouTube Shorts hook about editing",
                    "Give 5 viral Instagram Reel ideas for creators",
                    "Best color grading settings for moody cinematic look"
                ).forEach { suggestion ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioColors.SurfaceCard)
                            .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(12.dp))
                            .clickable { sendMessage(suggestion) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(suggestion, color = StudioColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(messages) { idx, msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 300.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        msg.isError -> StudioColors.Danger.copy(alpha = 0.16f)
                                        msg.isUser -> StudioColors.CyanSoftBg
                                        else -> StudioColors.SurfaceCard
                                    }
                                )
                                .border(
                                    1.dp,
                                    when {
                                        msg.isError -> StudioColors.Danger.copy(alpha = 0.45f)
                                        msg.isUser -> StudioColors.Cyan.copy(alpha = 0.35f)
                                        else -> StudioColors.BorderHairline
                                    },
                                    RoundedCornerShape(16.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = msg.text,
                                color = if (msg.isError) StudioColors.Danger else StudioColors.TextPrimary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp
                            )
                            if (!msg.isUser) {
                                Row(
                                    modifier = Modifier.padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        "Copy",
                                        color = StudioColors.Cyan,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("AI SUSHANT", msg.text))
                                            StudioHaptics.tap(context)
                                            Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                    if (!msg.isError) {
                                        Text(
                                            "Share",
                                            color = StudioColors.Emerald,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable {
                                                StudioHaptics.tap(context)
                                                StudioShare.shareText(context, msg.text)
                                            }
                                        )
                                    }
                                    if (msg.isError && idx > 0) {
                                        Text(
                                            "Retry",
                                            color = StudioColors.Amber,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable {
                                                val retryPrompt = messages[idx - 1].text
                                                updateMessages(messages.filterIndexed { i, _ -> i != idx && i != idx - 1 })
                                                sendMessage(retryPrompt)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (busy) {
                    item {
                        Text("AI SUSHANT is thinking...", color = StudioColors.TextMuted, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }

        // Input Composer
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask in Hindi or English...", fontSize = 13.sp, color = StudioColors.TextMuted) },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = StudioColors.TextPrimary,
                    unfocusedTextColor = StudioColors.TextPrimary,
                    focusedBorderColor = StudioColors.Cyan,
                    unfocusedBorderColor = StudioColors.BorderHairline,
                    focusedContainerColor = StudioColors.SurfaceCard,
                    unfocusedContainerColor = StudioColors.SurfaceCard
                ),
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (busy || input.isBlank()) StudioColors.SurfaceElevated else StudioColors.Cyan)
                    .clickable(enabled = !busy && input.isNotBlank()) { sendMessage(input) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Send,
                    contentDescription = "Send",
                    tint = if (busy || input.isBlank()) StudioColors.TextMuted else StudioColors.BgObsidian,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("Clear Chat History?", color = StudioColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = { Text("All saved messages in AI SUSHANT will be removed.", color = StudioColors.TextSecondary, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Danger, contentColor = StudioColors.TextPrimary),
                    onClick = {
                        updateMessages(emptyList())
                        showClearDialog = false
                        StudioHaptics.heavy(context)
                    }
                ) { Text("Clear", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel", color = StudioColors.TextMuted) }
            }
        )
    }

    if (showKeyDialog) {
        var keyDraft by remember { mutableStateOf("") }
        var showKeyText by remember { mutableStateOf(false) }
        var modelDraft by remember { mutableStateOf(NexoraV9AiConfig.getModel(context)) }
        AlertDialog(
            onDismissRequest = { showKeyDialog = false },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("Gemini API Key (Encrypted)", color = StudioColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Stored encrypted via Android Keystore. Never sent anywhere except Google Gemini API.",
                        color = StudioColors.TextMuted,
                        fontSize = 11.sp
                    )
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("New Gemini API Key") },
                        singleLine = true,
                        visualTransformation = if (showKeyText) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showKeyText = !showKeyText }) {
                                Icon(
                                    if (showKeyText) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showKeyText) "Hide key" else "Show key",
                                    tint = StudioColors.TextMuted
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        label = { Text("Model") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                    onClick = {
                        runCatching {
                            if (keyDraft.isNotBlank()) NexoraV9AiConfig.setApiKey(context, keyDraft.trim())
                            val cleanModel = modelDraft.trim().removePrefix("models/").ifBlank { NexoraV9AiConfig.DEFAULT_MODEL }
                            NexoraV9AiConfig.setModel(context, cleanModel)
                            hasKey = NexoraV9AiConfig.getApiKey(context).isNotEmpty()
                            showKeyDialog = false
                            Toast.makeText(context, "Saved securely", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, err.localizedMessage ?: "Failed to save key", Toast.LENGTH_LONG).show()
                        }
                    }
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showKeyDialog = false }) { Text("Cancel", color = StudioColors.TextMuted) }
            }
        )
    }
}

private fun callGemini(apiKey: String, model: String, history: List<AiMessage>, prompt: String): Result<String> = runCatching {
    val cleanModel = model.trim().removePrefix("models/").ifBlank { NexoraV9AiConfig.DEFAULT_MODEL }
    val url = URL("https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent")
    val conn = (url.openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 45000
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("x-goog-api-key", apiKey)
    }
    try {
        val payload = JSONObject().apply {
            put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(
                        JSONObject().put(
                            "text",
                            "You are SUSHANT AI, the built-in creator assistant inside NEXORA AI video & photo editor. Give concise, practical answers in Hindi or English matching the user's language."
                        )
                    )
                )
            )
            put("contents", buildGeminiContentsJson(history, prompt))
        }
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            val msg = runCatching { JSONObject(body).optJSONObject("error")?.optString("message") }.getOrNull()
            error(msg?.takeIf { it.isNotBlank() } ?: "HTTP $code")
        }
        val root = JSONObject(body)
        val reply = root.optJSONArray("candidates")
            ?.optJSONObject(0)
            ?.optJSONObject("content")
            ?.optJSONArray("parts")
            ?.optJSONObject(0)
            ?.optString("text")
            .orEmpty()
            .trim()
        if (reply.isEmpty()) error("Empty response from Gemini.")
        reply
    } finally {
        conn.disconnect()
    }
}
