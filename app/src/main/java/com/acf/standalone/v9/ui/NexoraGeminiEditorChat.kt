package com.acf.standalone.v9.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.NexoraV9AiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

private data class GeminiChatMsg(val isUser: Boolean, val text: String)

@Composable
fun NexoraGeminiEditorChatDialog(
    context: Context,
    onRunAction: (String) -> String = { "No action handler attached" },
    onDismiss: () -> Unit
) {
    val cyan = Color(0xFF00F0FF)
    val scope = rememberCoroutineScope()
    var savedKey by remember { mutableStateOf(NexoraV9AiConfig.getApiKey(context)) }
    var savedModel by remember { mutableStateOf(NexoraV9AiConfig.getModel(context)) }
    var showKeyEditor by remember { mutableStateOf(savedKey.isBlank()) }
    var keyDraft by remember { mutableStateOf(savedKey) }
    var modelDraft by remember { mutableStateOf(savedModel) }
    var prompt by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var pendingPlan by remember { mutableStateOf<GeminiActionPlan?>(null) }

    val messages = remember {
        mutableStateListOf(
            GeminiChatMsg(
                false,
                "Hi! Main ${NexoraBrand.PRODUCT_NAME} Gemini AI hoon ($savedModel). Koi bhi edit suggestion mango — pehle Action Plan dikhaunga, aapke Approve karne par hi timeline par apply hoga (undoable)!"
            )
        )
    }

    fun handleModelReply(reply: String) {
        val plan = NexoraGeminiActionValidator.parseActionPlan(reply)
        val note = buildString {
            if (plan.explanationText.isNotEmpty()) append(plan.explanationText)
            if (plan.rejectedTags.isNotEmpty()) {
                if (isNotEmpty()) append("\n")
                append("⚠ Blocked unsafe/unsupported tag(s): ${plan.rejectedTags.joinToString(", ")}")
            }
        }.ifBlank { "Suggestion ready." }
        messages.add(GeminiChatMsg(false, note))
        pendingPlan = if (plan.hasPendingActions) plan else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF111622),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("✦ Gemini AI Editor", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(savedModel, fontSize = 10.sp, color = Color(0xFF94A3B8))
                }
                TextButton(onClick = { showKeyEditor = !showKeyEditor }) {
                    Text(if (showKeyEditor) "Hide" else "Key / Model", color = cyan, fontSize = 11.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showKeyEditor) {
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        label = { Text("Permanent Gemini API Key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        label = { Text("Model Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("gemini-3.5-flash-lite", "gemini-2.5-flash", "gemini-2.0-flash").forEach { m ->
                            val sel = modelDraft.trim() == m
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) cyan else Color(0xFF1E2636))
                                    .clickable { modelDraft = m }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(m, fontSize = 10.sp, color = if (sel) Color.Black else Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (keyDraft.isNotBlank()) {
                                    val saved = runCatching {
                                        NexoraV9AiConfig.setApiKey(context, keyDraft)
                                        NexoraV9AiConfig.setModel(context, modelDraft)
                                    }
                                    if (saved.isSuccess) {
                                        savedKey = NexoraV9AiConfig.getApiKey(context)
                                        savedModel = NexoraV9AiConfig.getModel(context)
                                        showKeyEditor = false
                                        Toast.makeText(context, "Saved securely: $savedModel", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "Keystore error: API key save nahi hui.", Toast.LENGTH_LONG).show()
                                    }
                                } else {
                                    Toast.makeText(context, "Valid API key dalo", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = cyan, contentColor = Color.Black),
                            modifier = Modifier.weight(1f)
                        ) { Text("Save Permanently", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        if (savedKey.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    NexoraV9AiConfig.clear(context)
                                    savedKey = ""
                                    keyDraft = ""
                                    Toast.makeText(context, "Key cleared", Toast.LENGTH_SHORT).show()
                                }
                            ) { Text("Clear", color = Color(0xFFEF4444), fontSize = 11.sp) }
                        }
                    }
                }

                // 1-tap offline editing quick chips
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "✨ Enhance" to "ENHANCE",
                        "↺ Reverse" to "REVERSE",
                        "∿ Noise" to "NOISE",
                        "🎙 Voice" to "VOICE",
                        "❚❚ Freeze" to "FREEZE",
                        "🐢 0.5x" to "SPEED_SLOW",
                        "⚡ 1.5x" to "SPEED_FAST",
                        "T Caption" to "ADD_TEXT"
                    ).forEach { (label, cmd) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1A2233))
                                .clickable {
                                    val res = onRunAction(cmd)
                                    messages.add(GeminiChatMsg(false, "✓ $res"))
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(label, fontSize = 10.sp, color = cyan, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 210.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0A0E17))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(messages) { msg ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Text(
                                text = msg.text,
                                fontSize = 12.sp,
                                color = if (msg.isUser) Color.Black else Color(0xFFE2E8F0),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (msg.isUser) cyan else Color(0xFF1E2636))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                Text(
                    "Privacy: Sirf aapka prompt Gemini API ko bheja jata hai. Media files kabhi upload nahi hoti.",
                    fontSize = 10.sp,
                    color = Color(0xFF94A3B8)
                )

                pendingPlan?.let { plan ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF132A2E))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Action Plan Approval Required", color = cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        plan.approvedActions.forEach { act ->
                            Text(
                                "• ${act.type.label}${if (act.argument.isNotBlank()) " (${act.argument})" else ""}",
                                color = Color.White,
                                fontSize = 11.sp
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val results = plan.approvedActions.map { onRunAction(it.toCommandString()) }
                                    messages.add(GeminiChatMsg(false, "✓ Applied: ${results.joinToString(" • ")}"))
                                    pendingPlan = null
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = cyan, contentColor = Color.Black)
                            ) { Text("Approve & Apply", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                            TextButton(onClick = {
                                messages.add(GeminiChatMsg(false, "Action plan cancelled."))
                                pendingPlan = null
                            }) { Text("Reject", color = Color(0xFFFCA5A5), fontSize = 11.sp) }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = { Text("e.g. enhance & reverse clip...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = !isLoading && prompt.isNotBlank(),
                        onClick = {
                            val activeKey = NexoraV9AiConfig.getApiKey(context)
                            val activeModel = NexoraV9AiConfig.getModel(context)
                            if (activeKey.isBlank()) {
                                showKeyEditor = true
                                Toast.makeText(context, "Pehle API Key save karo", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val q = prompt.trim()
                            prompt = ""
                            messages.add(GeminiChatMsg(true, q))
                            isLoading = true
                            scope.launch {
                                val rawReply = callGeminiApi(activeKey, activeModel, q)
                                handleModelReply(rawReply)
                                isLoading = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = cyan, contentColor = Color.Black)
                    ) {
                        Text(if (isLoading) "..." else "Send", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = cyan)
            }
        }
    )
}

private suspend fun callGeminiApi(apiKey: String, model: String, userPrompt: String): String =
    withContext(Dispatchers.IO) {
        runCatching {
            val cleanModel = model.trim().ifEmpty { NexoraV9AiConfig.DEFAULT_MODEL }
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:generateContent"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 25000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            val systemPrompt = """
                You are NEXORA Video Editor AI Assistant. Keep replies short and helpful in Hinglish/English.
                When the user asks to perform an editing action on the current clip, append ONE or MORE command tags at the end of your reply:
                - [CMD:ENHANCE] for auto-enhance / improve quality / brightness / contrast
                - [CMD:REVERSE] to toggle reverse clip
                - [CMD:NOISE] to toggle reduce noise
                - [CMD:VOICE] to toggle enhance voice
                - [CMD:FREEZE] to toggle freeze frame
                - [CMD:SPEED_SLOW] for slow motion (0.5x)
                - [CMD:SPEED_FAST] for fast speed (1.5x)
                - [CMD:SPEED_NORMAL] for normal speed (1.0x)
                - [CMD:DUPLICATE] to duplicate clip
                - [CMD:ADD_TEXT] to add a new text/caption layer
                User request: $userPrompt
            """.trimIndent()

            val body = JSONObject().put(
                "contents", JSONArray().put(
                    JSONObject().put(
                        "parts", JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            )
            OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(body.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
            if (code !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                "API Error ($code) [$cleanModel]: ${errMsg.ifEmpty { raw.take(180) }}"
            } else {
                val json = JSONObject(raw)
                json.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    ?.trim()
                    .orEmpty()
                    .ifEmpty { "Empty response from Gemini." }
            }
        }.getOrElse { e -> "Network error: ${e.localizedMessage ?: "unknown"}" }
    }
