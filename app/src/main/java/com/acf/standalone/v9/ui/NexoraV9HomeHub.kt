package com.acf.standalone.v9.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.NexoraCrashReporter
import com.acf.standalone.v9.engine.NexoraV9AiConfig
import com.acf.standalone.v9.engine.NexoraV9RealMediaTools
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NexoraToolItem(
    val id: String,
    val title: String,
    val badge: String,
    val icon: String,
    val accent: Color
)

private val allTools = listOf(
    NexoraToolItem("autocut", "AutoCut", "Offline", "⚡", NexoraTheme.AccentCyan),
    NexoraToolItem("retouch", "Retouch", "Live", "✨", Color(0xFFA855F7)),
    NexoraToolItem("ai_gen", "AI Generator", "BYOK", "🤖", Color(0xFFEC4899)),
    NexoraToolItem("photo_tools", "Photo tools", "Quick", "🖼️", Color(0xFF38BDF8)),
    NexoraToolItem("shoot", "Shoot & record", "Cam", "🎥", Color(0xFFF43F5E)),
    NexoraToolItem("auto_enhance", "Auto enhance", "HD", "🪄", Color(0xFF10B981)),
    NexoraToolItem("cover_maker", "Cover maker", "Frame", "🗂️", Color(0xFFF59E0B)),
    NexoraToolItem("auto_captions", "Auto captions", "CC", "💬", Color(0xFF818CF8)),
    NexoraToolItem("ai_clipper", "AI clipper", "Smart", "✂️", Color(0xFF06B6D4)),
    NexoraToolItem("remove_bg", "Remove BG", "Cut", "👤", Color(0xFF14B8A6)),
    NexoraToolItem("ai_photo", "AI photo edit", "Edit", "🎨", Color(0xFFC084FC)),
    NexoraToolItem("space", "Space", "Local", "💾", Color(0xFF60A5FA)),
    NexoraToolItem("extract_audio", "Extract audio", "New", "🎵", Color(0xFFFB7185)),
    NexoraToolItem("compress", "Compress", "New", "📦", Color(0xFF34D399)),
    NexoraToolItem("video_gif", "Video to GIF", "New", "🎞️", Color(0xFFFBBF24))
)

private var lastNexoraHomeToast: Toast? = null
private fun showSingleHomeToast(context: Context, msg: String) {
    lastNexoraHomeToast?.cancel()
    lastNexoraHomeToast = Toast.makeText(context, msg, Toast.LENGTH_SHORT).also { it.show() }
}

enum class HomeTab(val label: String, val icon: String) {
    EDIT("Edit", "✂️"),
    TEMPLATES("Templates", "🎬"),
    AI_LAB("AI Lab", "🤖"),
    PROJECTS("Projects", "📁"),
    ME("Me", "👤")
}

@Composable
fun NexoraV9HomeHub(
    onBack: () -> Unit,
    onOpenWorkspace: (uri: Uri, toolId: String, label: String) -> Unit,
    onPrefsChanged: (com.acf.standalone.v9.engine.NexoraAppPrefs) -> Unit = {}
) {
    val context = LocalContext.current
    var appPrefs by remember { mutableStateOf(com.acf.standalone.v9.engine.NexoraV9AppSettings.load(context)) }
    var activeTab by remember { mutableStateOf(HomeTab.EDIT) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var projectsQuery by remember { mutableStateOf("") }
    var showAiDialog by remember { mutableStateOf(false) }
    var showSpaceDialog by remember { mutableStateOf(false) }
    var showCrashDialog by remember { mutableStateOf(false) }
    var showDiagnosticCenter by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showCatalogBrowser by remember { mutableStateOf(false) }
    var showOnboarding by remember { mutableStateOf(!appPrefs.onboardingCompleted) }
    var crashTick by remember { mutableIntStateOf(0) }

    fun updatePrefs(next: com.acf.standalone.v9.engine.NexoraAppPrefs) {
        appPrefs = next
        com.acf.standalone.v9.engine.NexoraV9AppSettings.save(context, next)
        onPrefsChanged(next)
    }
    var showAiGenDialog by remember { mutableStateOf(false) }
    var coverBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var inspectInfo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingToolId by remember { mutableStateOf("new_video") }
    var aiConnected by remember { mutableStateOf(NexoraV9AiConfig.isEnabled(context)) }
    var draftsTick by remember { mutableIntStateOf(0) }
    var pendingDeleteDraft by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showClearAllDraftsDialog by remember { mutableStateOf(false) }

    val recentDrafts = remember(draftsTick) { NexoraV9AiConfig.getRecentDrafts(context) }

    fun handlePickedMedia(uri: Uri, toolId: String) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {}
        val name = queryDisplayName(context, uri)
        val pickedMime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
        com.acf.standalone.v9.engine.NexoraBugDetector.crumb(
            "HOME:picked tool=$toolId ${NexoraMediaSourceRouter.safeUriBreadcrumb(uri, pickedMime)}"
        )
        NexoraV9AiConfig.saveRecentDraft(context, uri.toString(), name)
        draftsTick++

        when (toolId) {
            "cover_maker" -> {
                val bmp = extractVideoFrame(context, uri)
                if (bmp != null) coverBitmap = bmp
                else Toast.makeText(context, "Frame extract nahi hua", Toast.LENGTH_SHORT).show()
            }
            "extract_audio" -> {
                showSingleHomeToast(context, "Extracting audio (.m4a)...")
                Thread {
                    val result = NexoraV9RealMediaTools(context.applicationContext).extractAudioToDownloads(uri)
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        result.onSuccess { outFile ->
                            val sizeKb = (outFile.length() / 1024L).coerceAtLeast(1L)
                            inspectInfo = "Audio Extracted" to "Saved real M4A file:\n${outFile.name}\nSize: ${sizeKb} KB\nPath: ${outFile.parent}"
                            showSingleHomeToast(context, "Saved: ${outFile.name}")
                        }.onFailure { err ->
                            inspectInfo = "Audio Extract Failed" to (err.localizedMessage ?: "Unknown error while extracting audio")
                            showSingleHomeToast(context, "Audio extract failed")
                        }
                    }
                }.start()
            }
            "compress" -> {
                showSingleHomeToast(context, "Opening exporter (set 480P/720P, HEVC or lower bitrate)")
                onOpenWorkspace(uri, toolId, name)
            }
            else -> onOpenWorkspace(uri, toolId, name)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handlePickedMedia(uri, pendingToolId)
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handlePickedMedia(uri, pendingToolId)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val capturedUri = result.data?.data
        if (capturedUri != null) {
            handlePickedMedia(capturedUri, "shoot")
        }
    }

    fun launchTool(toolId: String) {
        pendingToolId = toolId
        com.acf.standalone.v9.engine.NexoraBugDetector.crumb("HOME:launchTool=$toolId")
        when (toolId) {
            "shoot" -> {
                try {
                    val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE)
                    cameraLauncher.launch(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, "Camera app nahi mila", Toast.LENGTH_SHORT).show()
                }
            }
            "space" -> showSpaceDialog = true
            "ai_gen" -> showAiGenDialog = true
            "photo_tools", "remove_bg", "ai_photo", "edit_photo" -> {
                imagePicker.launch(arrayOf("image/*"))
            }
            else -> {
                videoPicker.launch(arrayOf("video/*"))
            }
        }
    }

    val obsidian = NexoraTheme.BgObsidian
    val surface = NexoraTheme.SurfaceCard
    val heroGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF1E1B4B), Color(0xFF6D28D9), Color(0xFF0284C7))
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(obsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        NexoraUpdateBannerHost(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    // === MAIN CONTENT AREA ===
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                HomeTab.EDIT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Top Gradient Header (matching screenshot layout + dark NEXORA colors)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(heroGradient)
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.25f))
                                                .clickable(onClick = onBack),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("←", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text(
                                            text = "NEXORA",
                                            color = Color.White,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.sp
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(if (aiConnected) Color(0xFF0E7490) else Color.Black.copy(alpha = 0.3f))
                                                .border(1.dp, if (aiConnected) NexoraTheme.AccentCyan else Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                                                .clickable { showAiDialog = true }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = if (aiConnected) "AI ON" else "AI Key",
                                                color = Color.White,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.3f))
                                                .clickable { searchOpen = !searchOpen },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("🔍", fontSize = 13.sp)
                                        }
                                    }
                                }

                                if (searchOpen) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("Search tools or drafts...", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedTextColor = Color.White,
                                            unfocusedTextColor = Color.White,
                                            focusedBorderColor = NexoraTheme.AccentCyan,
                                            unfocusedBorderColor = Color.White.copy(alpha = 0.4f)
                                        )
                                    )
                                }

                                Column {
                                    Text("Video create", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                                    Text(
                                        text = "Get started ›",
                                        color = Color.White,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // 2 Main Action Cards: New video + Edit photo
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF2563EB)))
                                        )
                                        .clickable { launchTool("new_video") },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.White.copy(alpha = 0.22f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("+", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Text("New video", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(92.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(surface)
                                        .border(1.dp, Color(0xFF273043), RoundedCornerShape(16.dp))
                                        .clickable { launchTool("edit_photo") }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFF0E7490))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("Tools", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Column(
                                        modifier = Modifier.align(Alignment.Center),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("🖼️", fontSize = 22.sp)
                                        Text("Edit photo", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            // Recent Drafts Strip
                            val filteredDrafts = recentDrafts.filter {
                                searchQuery.isBlank() || it.second.contains(searchQuery, ignoreCase = true)
                            }
                            if (filteredDrafts.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Recent projects", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "See all ›",
                                            color = NexoraTheme.AccentCyan,
                                            fontSize = 12.sp,
                                            modifier = Modifier.clickable { activeTab = HomeTab.PROJECTS }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        filteredDrafts.take(6).forEach { (uriStr, label, ts) ->
                                            val dateStr = remember(ts) {
                                                SimpleDateFormat("MMdd", Locale.getDefault()).format(Date(ts))
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 76.dp, height = 76.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(NexoraTheme.SurfaceRaised)
                                                    .border(NexoraTheme.Hairline, NexoraTheme.BorderHairline, RoundedCornerShape(12.dp))
                                                    .clickable {
                                                        onOpenWorkspace(Uri.parse(uriStr), "resume", label)
                                                    }
                                                    .padding(6.dp)
                                            ) {
                                                Text("🎬", fontSize = 20.sp, modifier = Modifier.align(Alignment.Center))
                                                Box(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(Color(0xCCEF4444))
                                                        .align(Alignment.TopEnd)
                                                        .clickable { pendingDeleteDraft = uriStr to label },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("✕", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                }
                                                Text(
                                                    text = "$dateStr-$label",
                                                    color = Color.White.copy(alpha = 0.9f),
                                                    fontSize = 8.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.align(Alignment.BottomStart)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3-Column Working Tool Grid
                            val filteredTools = allTools.filter {
                                searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true)
                            }
                            Text("Tools", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                filteredTools.chunked(3).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEach { tool ->
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(surface)
                                                    .border(1.dp, Color(0xFF232B3E), RoundedCornerShape(14.dp))
                                                    .clickable { launchTool(tool.id) }
                                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(34.dp)
                                                            .clip(RoundedCornerShape(10.dp))
                                                            .background(tool.accent.copy(alpha = 0.16f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(tool.icon, fontSize = 16.sp)
                                                    }
                                                    Text(
                                                        text = tool.title,
                                                        color = Color(0xFFE2E8F0),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center
                                                    )
                                                    Text(
                                                        text = tool.badge,
                                                        color = tool.accent,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                        repeat(3 - rowItems.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HomeTab.TEMPLATES -> {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Templates", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(heroGradient)
                                .clickable { showCatalogBrowser = true }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Pro Catalog · 450 Presets", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("150 FX · 150 Animations · 150 Transitions + .cube LUT", color = Color.White.copy(alpha = 0.88f), fontSize = 11.sp)
                            }
                            Text("Browse ›", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Quick local presets — pick your video to apply:", color = NexoraTheme.TextSecondary, fontSize = 12.sp)
                        val presets = listOf(
                            "Reel Beat Sync (9:16)" to "autocut",
                            "Cinematic Slow-Mo" to "auto_enhance",
                            "Auto Captions Story" to "auto_captions",
                            "Clean Photo Slideshow" to "edit_photo"
                        )
                        presets.forEach { (title, id) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(surface)
                                    .border(1.dp, Color(0xFF273043), RoundedCornerShape(14.dp))
                                    .clickable { launchTool(id) }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text("Use ›", color = NexoraTheme.AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                HomeTab.AI_LAB -> {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("AI Lab", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(heroGradient)
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Hybrid AI Mode", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    if (aiConnected) "Gemini BYOK active — smart prompt tools enabled."
                                    else "Offline mode active. Add optional Gemini API key for AI scripts & hooks.",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 12.sp
                                )
                                Button(
                                    onClick = { showAiDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.35f))
                                ) {
                                    Text(if (aiConnected) "Manage API Key" else "Add AI Key", color = Color.White)
                                }
                            }
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(allTools.filter { it.id in listOf("autocut", "ai_gen", "auto_enhance", "auto_captions", "ai_clipper", "remove_bg") }) { tool ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(surface)
                                        .border(1.dp, Color(0xFF273043), RoundedCornerShape(14.dp))
                                        .clickable { launchTool(tool.id) }
                                        .padding(14.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(tool.icon, fontSize = 20.sp)
                                        Text(tool.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text(tool.badge, color = tool.accent, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                HomeTab.PROJECTS -> {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("My Projects", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = projectsQuery,
                            onValueChange = { projectsQuery = it },
                            placeholder = { Text("Search projects...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        val filteredDrafts = remember(recentDrafts, projectsQuery) {
                            val q = projectsQuery.trim().lowercase()
                            if (q.isEmpty()) recentDrafts else recentDrafts.filter { it.second.lowercase().contains(q) }
                        }
                        if (filteredDrafts.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    if (recentDrafts.isEmpty()) "Koi project nahi hai abhi. 'New video' se shuru karo." else "No project matched '$projectsQuery'.",
                                    color = NexoraTheme.TextMuted,
                                    fontSize = 13.sp
                                )
                            }
                        } else {
                            filteredDrafts.forEach { (uriStr, label, ts) ->
                                val d = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(ts))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(surface)
                                        .clickable { onOpenWorkspace(Uri.parse(uriStr), "resume", label) }
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(label, color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(d, color = NexoraTheme.TextSecondary, fontSize = 11.sp)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            "🗑",
                                            color = NexoraTheme.DangerRed,
                                            fontSize = 14.sp,
                                            modifier = Modifier
                                                .clickable { pendingDeleteDraft = uriStr to label }
                                                .padding(4.dp)
                                        )
                                        Text("Open ›", color = NexoraTheme.AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }

                HomeTab.ME -> {
                    Column(
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Settings & Local Space", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0E2B33))
                                .border(1.dp, NexoraTheme.AccentCyan.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                .clickable { showDiagnosticCenter = true }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Smart Bug Detector (A–Z)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Run full read-only system scan & share report", color = Color(0xFF94A3B8), fontSize = 11.sp)
                            }
                            Text("Scan ›", color = NexoraTheme.AccentCyan, fontWeight = FontWeight.Bold)
                        }
                        NexoraUpdateSettingsCard()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(surface)
                                .clickable { showAiDialog = true }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Gemini BYOK API Key", color = Color.White, fontSize = 14.sp)
                            Text(if (aiConnected) "ON" else "OFF", color = if (aiConnected) Color(0xFF10B981) else NexoraTheme.TextSecondary, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(surface)
                                .clickable { showSpaceDialog = true }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Device Storage Status", color = Color.White, fontSize = 14.sp)
                            Text("Check ›", color = NexoraTheme.AccentCyan)
                        }
                        val crashCount = remember(crashTick) { NexoraCrashReporter.getCrashFiles(context).size }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(surface)
                                .clickable { showCrashDialog = true }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Beta Crash Logs", color = Color.White, fontSize = 14.sp)
                            Text(
                                if (crashCount > 0) "$crashCount log(s) ›" else "Clean (0)",
                                color = if (crashCount > 0) Color(0xFFF59E0B) else Color(0xFF10B981),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        // Theme, Motion, Haptics, Tips & Offline Help
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(surface)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Theme", color = Color.White, fontSize = 14.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                com.acf.standalone.v9.engine.NexoraThemeMode.values().forEach { mode ->
                                    val sel = appPrefs.themeMode == mode
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (sel) NexoraTheme.AccentCyan else NexoraTheme.SurfaceRaised)
                                            .clickable { updatePrefs(appPrefs.copy(themeMode = mode)) }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(mode.label, color = if (sel) Color.Black else Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(surface).padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Reduced Motion", color = Color.White, fontSize = 14.sp)
                            Switch(checked = appPrefs.reducedMotion, onCheckedChange = { updatePrefs(appPrefs.copy(reducedMotion = it)) })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(surface).padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("First-Use Tips", color = Color.White, fontSize = 14.sp)
                            Switch(checked = appPrefs.showTips, onCheckedChange = { updatePrefs(appPrefs.copy(showTips = it)) })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(surface).clickable { showHelpDialog = true }.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Help & Tutorials (Offline)", color = Color.White, fontSize = 14.sp)
                            Text("Open ›", color = NexoraTheme.AccentCyan)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(surface).clickable { showOnboarding = true }.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Replay Onboarding Tour", color = Color.White, fontSize = 14.sp)
                            Text("View ›", color = NexoraTheme.AccentCyan)
                        }
                        Text(
                            "${NexoraBrand.PRODUCT_NAME} • ${NexoraBrand.CREATOR_CREDIT}",
                            color = NexoraTheme.TextMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // === 5-TAB BOTTOM NAVIGATION BAR ===
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .background(Color(0xFF10131C))
                .border(0.5.dp, Color(0xFF1F2937)),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            HomeTab.values().forEach { tab ->
                val selected = tab == activeTab
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { activeTab = tab }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(tab.icon, fontSize = 16.sp)
                    Text(
                        text = tab.label,
                        color = if (selected) NexoraTheme.AccentCyan else NexoraTheme.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }

    // === BYOK GEMINI API KEY DIALOG ===
    if (showAiDialog) {
        var keyInput by remember { mutableStateOf(NexoraV9AiConfig.getApiKey(context)) }
        var enabledInput by remember { mutableStateOf(NexoraV9AiConfig.isEnabled(context)) }
        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Gemini AI (Optional BYOK)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Key sirf aapke phone mein save hoti hai. Khali chhodne par offline tools normal chalenge.", fontSize = 12.sp, color = NexoraTheme.TextSecondary)
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Gemini API Key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable AI Boost", fontSize = 13.sp, color = Color.White)
                        Switch(checked = enabledInput, onCheckedChange = { enabledInput = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val saveResult = runCatching {
                        if (keyInput.isNotBlank()) {
                            NexoraV9AiConfig.setApiKey(context, keyInput)
                        }
                        NexoraV9AiConfig.setEnabled(context, enabledInput && keyInput.isNotBlank())
                    }
                    if (saveResult.isSuccess) {
                        aiConnected = NexoraV9AiConfig.isEnabled(context)
                        showAiDialog = false
                        Toast.makeText(context, if (aiConnected) "BYOK Gemini AI enabled" else "Offline mode active", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Keystore error: API key securely save nahi hui.", Toast.LENGTH_LONG).show()
                    }
                }) { Text("Save", color = NexoraTheme.AccentCyan) }
            },
            dismissButton = {
                TextButton(onClick = {
                    NexoraV9AiConfig.clear(context)
                    aiConnected = false
                    showAiDialog = false
                }) { Text("Clear", color = NexoraTheme.DangerRed) }
            }
        )
    }

    // === SPACE / STORAGE DIALOG ===
    if (showCrashDialog) {
        val crashFiles = remember(crashTick) { NexoraCrashReporter.getCrashFiles(context) }
        val latest = crashFiles.firstOrNull()
        val previewText = remember(latest) {
            if (latest == null) "No crashes recorded."
            else runCatching { latest.readText().take(1800) }.getOrDefault("Unable to read log file.")
        }
        AlertDialog(
            onDismissRequest = { showCrashDialog = false },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Beta Crash Logs (${crashFiles.size})", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (latest != null) {
                        Text("Latest: ${latest.name}", color = NexoraTheme.AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(previewText, fontSize = 10.sp)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (latest != null) {
                        TextButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "NEXORA Crash Log: ${latest.name}")
                                putExtra(Intent.EXTRA_TEXT, runCatching { latest.readText() }.getOrDefault(""))
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Share Crash Log")) }
                        }) { Text("Share", color = NexoraTheme.AccentCyan) }
                    }
                    TextButton(onClick = {
                        showCrashDialog = false
                        showDiagnosticCenter = true
                    }) { Text("Run Scan", color = NexoraTheme.AccentCyan) }
                    TextButton(onClick = { showCrashDialog = false }) { Text("Close", color = Color.White) }
                }
            },
            dismissButton = {
                if (crashFiles.isNotEmpty()) {
                    TextButton(onClick = {
                        NexoraCrashReporter.clearAll(context)
                        crashTick++
                    }) { Text("Clear", color = NexoraTheme.DangerRed) }
                }
            }
        )
    }

    if (showDiagnosticCenter) {
        com.acf.standalone.v9.diagnostics.NexoraDiagnosticCenterDialog(
            onDismiss = {
                showDiagnosticCenter = false
                crashTick++
            }
        )
    }

    if (showHelpDialog) {
        NexoraHelpCenterDialog(onDismiss = { showHelpDialog = false })
    }

    if (showCatalogBrowser) {
        NexoraProCatalogBrowserDialog(
            browseOnly = true,
            onPickVideoFromHome = {
                showCatalogBrowser = false
                launchTool("new_video")
            },
            onDismiss = { showCatalogBrowser = false }
        )
    }

    if (showOnboarding) {
        NexoraOnboardingDialog(onComplete = {
            showOnboarding = false
            updatePrefs(appPrefs.copy(onboardingCompleted = true))
        })
    }

    if (showSpaceDialog) {
        val stat = remember { StatFs(Environment.getDataDirectory().path) }
        val freeGb = (stat.availableBytes / (1024.0 * 1024.0 * 1024.0))
        val totalGb = (stat.totalBytes / (1024.0 * 1024.0 * 1024.0))
        AlertDialog(
            onDismissRequest = { showSpaceDialog = false },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Local Storage Space") },
            text = {
                Text(
                    "Free: ${String.format(Locale.US, "%.2f", freeGb)} GB / ${String.format(Locale.US, "%.2f", totalGb)} GB\nRecent drafts saved: ${recentDrafts.size}",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showSpaceDialog = false }) { Text("OK", color = NexoraTheme.AccentCyan) }
            },
            dismissButton = {
                if (recentDrafts.isNotEmpty()) {
                    TextButton(onClick = {
                        showSpaceDialog = false
                        showClearAllDraftsDialog = true
                    }) { Text("Clear All Drafts", color = NexoraTheme.DangerRed) }
                }
            }
        )
    }

    // === PERMANENT DELETE SINGLE DRAFT CONFIRMATION ===
    pendingDeleteDraft?.let { (delUri, delLabel) ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDraft = null },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Delete Draft Permanently?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text("'$delLabel' aur uska saved project data permanently delete ho jayega. Undo nahi hoga.", fontSize = 13.sp)
            },
            confirmButton = {
                TextButton(onClick = {
                    NexoraV9AiConfig.deleteRecentDraft(context, delUri)
                    NexoraProjectPersistence.delete(context, delUri)
                    NexoraExtrasPersistence.delete(context, delUri)
                    NexoraProjectPersistence.delete(context, delLabel)
                    NexoraExtrasPersistence.delete(context, delLabel)
                    draftsTick++
                    pendingDeleteDraft = null
                    showSingleHomeToast(context, "Draft permanently deleted")
                }) { Text("Delete", color = NexoraTheme.DangerRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDraft = null }) {
                    Text("Cancel", color = NexoraTheme.TextSecondary)
                }
            }
        )
    }

    // === CLEAR ALL DRAFTS CONFIRMATION ===
    if (showClearAllDraftsDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDraftsDialog = false },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("Clear All Saved Drafts?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text("Saare ${recentDrafts.size} recent drafts aur unka saved local data permanently delete ho jayega.", fontSize = 13.sp)
            },
            confirmButton = {
                TextButton(onClick = {
                    recentDrafts.forEach { (u, l, _) ->
                        NexoraProjectPersistence.delete(context, u)
                        NexoraExtrasPersistence.delete(context, u)
                        NexoraProjectPersistence.delete(context, l)
                        NexoraExtrasPersistence.delete(context, l)
                    }
                    NexoraV9AiConfig.clearAllDrafts(context)
                    draftsTick++
                    showClearAllDraftsDialog = false
                    showSingleHomeToast(context, "All drafts permanently cleared")
                }) { Text("Delete All", color = NexoraTheme.DangerRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDraftsDialog = false }) {
                    Text("Cancel", color = NexoraTheme.TextSecondary)
                }
            }
        )
    }

    // === AI GENERATOR QUICK SHEET ===
    if (showAiGenDialog) {
        var prompt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAiGenDialog = false },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text("AI Script / Caption Idea") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (aiConnected) "Gemini BYOK ready. Apna topic likho:"
                        else "Tip: AI Key add karoge to Gemini live ideas dega.",
                        fontSize = 12.sp,
                        color = NexoraTheme.TextSecondary
                    )
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text("Topic (e.g., Cinematic reel hook)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAiGenDialog = false
                    if (!aiConnected) showAiDialog = true
                    else Toast.makeText(context, "Prompt ready for AI Studio: ${prompt.take(30)}", Toast.LENGTH_SHORT).show()
                }) { Text(if (aiConnected) "Generate" else "Add Key", color = NexoraTheme.AccentCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showAiGenDialog = false }) { Text("Close", color = NexoraTheme.TextSecondary) }
            }
        )
    }

    // === COVER FRAME PREVIEW DIALOG ===
    coverBitmap?.let { bmp ->
        AlertDialog(
            onDismissRequest = { coverBitmap = null },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            title = { Text("Extracted Cover Frame") },
            text = {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Cover preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(200.dp).clip(RoundedCornerShape(10.dp))
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val fileName = "NEXORA_Cover_${System.currentTimeMillis()}.png"
                    val saveRes = runCatching {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                            val values = android.content.ContentValues().apply {
                                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                                put(MediaStore.Images.Media.RELATIVE_PATH, android.os.Environment.DIRECTORY_PICTURES + "/NEXORA")
                                put(MediaStore.Images.Media.IS_PENDING, 1)
                            }
                            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                                ?: error("MediaStore insert failed")
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                            } ?: error("OutputStream null")
                            values.clear()
                            values.put(MediaStore.Images.Media.IS_PENDING, 0)
                            context.contentResolver.update(uri, values, null, null)
                            fileName
                        } else {
                            val dir = java.io.File(
                                android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_PICTURES),
                                "NEXORA"
                            ).apply { mkdirs() }
                            val f = java.io.File(dir, fileName)
                            java.io.FileOutputStream(f).use { out ->
                                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                            f.name
                        }
                    }
                    saveRes.onSuccess { savedName ->
                        showSingleHomeToast(context, "Saved: $savedName")
                        coverBitmap = null
                    }.onFailure { err ->
                        showSingleHomeToast(context, "Save failed: ${err.localizedMessage ?: "error"}")
                    }
                }) { Text("Save PNG", color = NexoraTheme.AccentCyan) }
            },
            dismissButton = {
                TextButton(onClick = { coverBitmap = null }) { Text("Close", color = NexoraTheme.TextSecondary) }
            }
        )
    }

    // === MEDIA INSPECT DIALOG (COMPRESS / EXTRACT AUDIO) ===
    inspectInfo?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { inspectInfo = null },
            containerColor = NexoraTheme.SurfaceCard,
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = { Text(title) },
            text = { Text(body, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { inspectInfo = null }) { Text("OK", color = NexoraTheme.AccentCyan) }
            }
        )
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        } ?: uri.lastPathSegment ?: "media"
    } catch (_: Exception) {
        uri.lastPathSegment ?: "media"
    }
}

private fun extractVideoFrame(context: Context, uri: Uri): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    } catch (_: Exception) {
        null
    } finally {
        try { retriever.release() } catch (_: Exception) {}
    }
}

private fun getMediaMetadataSummary(context: Context, uri: Uri, name: String): String {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) ?: "?"
        val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) ?: "?"
        val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
        val sizeBytes = context.contentResolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: 0L
        val sizeMb = sizeBytes / (1024.0 * 1024.0)
        "File: $name\nDuration: ${durMs / 1000}s\nResolution: ${w}x$h\nSize: ${String.format(Locale.US, "%.2f", sizeMb)} MB\nAudio track: ${if (hasAudio) "Yes" else "No"}"
    } catch (e: Exception) {
        "File: $name\nMetadata read nahi hua."
    } finally {
        try { retriever.release() } catch (_: Exception) {}
    }
}
