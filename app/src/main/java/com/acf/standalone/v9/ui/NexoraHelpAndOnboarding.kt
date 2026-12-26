package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class NexoraHelpArticle(
    val id: String,
    val title: String,
    val category: String,
    val steps: String
)

private val OFFLINE_HELP_ARTICLES = listOf(
    NexoraHelpArticle(
        "import_media",
        "Import Videos & Images (JPG/PNG/WEBP)",
        "Basics",
        "1. Tap New video (for MP4/MOV/MKV) or Photo tools (for JPG/JPEG/PNG/WEBP).\n2. Image clips render with a dedicated still-frame renderer (default 5s) so they never fail ExoPlayer container extraction.\n3. Use Split or trim handles to adjust image duration."
    ),
    NexoraHelpArticle(
        "timeline_edit",
        "Split, Trim, Speed & Freeze Frame",
        "Editing",
        "1. Move playhead to the target point.\n2. Select a clip and tap Split to divide it.\n3. Drag white clip edges to trim start/end.\n4. Use Speed (0.25x–4x), Reverse (FFmpeg export pass), or Freeze to insert a 3s still frame."
    ),
    NexoraHelpArticle(
        "pip_overlays",
        "PIP & Multi-Layer Overlays",
        "Compositing",
        "1. Tap Overlay to add image or video PIP layers.\n2. Drag directly on preview canvas to reposition.\n3. Adjust opacity, blend mode, and visibility — exported using Media3 VideoCompositorSettings."
    ),
    NexoraHelpArticle(
        "audio_srt",
        "Audio Tracks, Voiceover & SRT Subtitles",
        "Audio & Text",
        "1. Tap Audio to add music or Record Voiceover (mic permission required).\n2. Use Import (.SRT) to load external captions or add manual Text layers.\n3. Export captions back to .SRT anytime."
    ),
    NexoraHelpArticle(
        "export_video",
        "Export Settings & Storage Preflight",
        "Export",
        "1. Tap the top-right resolution chip (480P–4K, 24–60fps).\n2. Enable Bitrate+ for +10% higher motion bitrate (not AI optical flow).\n3. NEXORA checks free storage before encoding and keeps progress cancellable."
    ),
    NexoraHelpArticle(
        "bug_detector",
        "A–Z Smart Bug Detector & Project Forensics",
        "Diagnostics",
        "1. Open Me -> Smart Bug Detector (A–Z).\n2. Tap RUN FULL SYSTEM SCAN (100% read-only; never deletes projects or uploads data).\n3. Inspect per-file proj_*/extras_* integrity, exact JSON line/column errors, and .bak recovery status.\n4. Share redacted MD/TXT or JSON report if needed."
    ),
    NexoraHelpArticle(
        "gemini_byok",
        "Optional Gemini BYOK AI Assistant",
        "AI Lab",
        "1. Enter your own Gemini API key in Me -> Gemini BYOK API Key (encrypted via Android Keystore / KeyVault).\n2. Inside the editor AI chat, NEXORA never applies edits automatically — review the Action Plan and tap Approve & Apply (fully undoable).\n3. Offline editing always works without an API key."
    ),
    NexoraHelpArticle(
        "updates_ota",
        "OTA Updates & Verification",
        "System",
        "1. Open Me -> Check for Update.\n2. NEXORA validates HTTPS host allowlist, SHA-256 checksum, and matching signing certificate before installation."
    )
)

@Composable
fun NexoraOnboardingDialog(
    onComplete: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    val slides = listOf(
        Triple("Welcome to ${NexoraBrand.PRODUCT_NAME}", NexoraBrand.TAGLINE, "An original mobile-first multi-track video studio designed for speed, precision, and offline-safe editing.\n\n${NexoraBrand.CREATOR_CREDIT}"),
        Triple("Edit Video, Images & Audio Together", "Real Preview & Export Pipeline", "Mix MP4 clips, JPG/PNG/WEBP images, multi-video PIP, timed overlays, text/SRT captions, keyframes, and audio tracks with Media3 + FFmpeg."),
        Triple("Built-In Diagnostics & Safe AI", "Transparent & Under Your Control", "Run read-only A–Z system scans with per-file project forensics. Optional Gemini BYOK AI always asks approval before touching your timeline.")
    )
    val (title, subtitle, body) = slides[step]

    AlertDialog(
        onDismissRequest = onComplete,
        containerColor = NexoraTheme.SurfaceCard,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, fontSize = 11.sp, color = NexoraTheme.AccentCyan, fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(body, fontSize = 13.sp, lineHeight = 19.sp)
                Text("Step ${step + 1} of ${slides.size}", fontSize = 10.sp, color = NexoraTheme.TextMuted)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (step < slides.lastIndex) step++ else onComplete()
                },
                colors = ButtonDefaults.buttonColors(containerColor = NexoraTheme.AccentCyan, contentColor = Color.Black)
            ) {
                Text(if (step < slides.lastIndex) "Next" else "Get Started", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onComplete) {
                Text("Skip", color = NexoraTheme.TextSecondary)
            }
        }
    )
}

@Composable
fun NexoraHelpCenterDialog(
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var expandedId by remember { mutableStateOf<String?>(OFFLINE_HELP_ARTICLES.first().id) }
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) OFFLINE_HELP_ARTICLES
        else OFFLINE_HELP_ARTICLES.filter {
            it.title.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.steps.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NexoraTheme.SurfaceCard,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = { Text("Offline Help & Tutorials", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search import, export, LUT, AI...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filtered.isEmpty()) {
                        Text("No matching help articles.", fontSize = 12.sp, color = NexoraTheme.TextMuted)
                    } else {
                        filtered.forEach { art ->
                            val open = expandedId == art.id
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(NexoraTheme.SurfaceLow)
                                    .border(0.75.dp, NexoraTheme.BorderHairline, RoundedCornerShape(10.dp))
                                    .clickable { expandedId = if (open) null else art.id }
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(art.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                    Text(art.category, color = NexoraTheme.AccentCyan, fontSize = 10.sp)
                                }
                                if (open) {
                                    Text(art.steps, color = Color(0xFFCBD5E1), fontSize = 11.sp, lineHeight = 16.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = NexoraTheme.AccentCyan) }
        }
    )
}
