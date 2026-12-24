package com.acf.standalone.v9.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
    onDismiss: () -> Unit
) {
    val cyan = Color(0xFF00F0FF)
    val scope = rememberCoroutineScope()
    var savedKey by remember { mutableStateOf(NexoraV9AiConfig.getApiKey(context)) }
    var showKeyEditor by remember { mutableStateOf(savedKey.isBlank()) }
    var keyDraft by remember { mutableStateOf(savedKey) }
    var prompt by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf(
            GeminiChatMsg(false, "Hi! Main Nexora Gemini AI hoon. Script, captions, shayari, ya editing ideas pucho.")
        )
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
                Text("✦ Gemini AI Assistant", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showKeyEditor = !showKeyEditor }) {
                    Text(if (showKeyEditor) "Hide Key" else "API Key", color = cyan, fontSize = 11.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                if (keyDraft.isNotBlank()) {
                                    NexoraV9AiConfig.setApiKey(context, keyDraft)
                                    savedKey = NexoraV9AiConfig.getApiKey(context)
                                    showKeyEditor = false
                                    Toast.makeText(context, "API Key permanently saved!", Toast.LENGTH_SHORT).show()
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

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(min = 120.dp, max = 230.dp)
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        placeholder = { Text("Ask Gemini...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        enabled = !isLoading && prompt.isNotBlank(),
                        onClick = {
                            val activeKey = NexoraV9AiConfig.getApiKey(context)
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
                                val reply = callGeminiApi(activeKey, q)
                                messages.add(GeminiChatMsg(false, reply))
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

private suspend fun callGeminiApi(apiKey: String, userPrompt: String): String =
    withContext(Dispatchers.IO) {
        runCatching {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 25000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }
            val body = JSONObject().put(
                "contents", JSONArray().put(
                    JSONObject().put(
                        "parts", JSONArray().put(JSONObject().put("text", userPrompt))
                    )
                )
            )
            OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(body.toString()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
            if (code !in 200..299) {
                "API Error ($code): check your Gemini API key."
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
