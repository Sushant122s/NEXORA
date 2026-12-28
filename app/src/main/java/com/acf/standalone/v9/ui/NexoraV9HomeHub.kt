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
import com.acf.standalone.v9.engine.AiCapabilityBucket
import com.acf.standalone.v9.engine.NexoraAiLabCatalog
import com.acf.standalone.v9.engine.NexoraAppPrefs
import com.acf.standalone.v9.engine.NexoraCrashReporter
import com.acf.standalone.v9.engine.NexoraFormatPreset
import com.acf.standalone.v9.engine.NexoraProjectPassport
import com.acf.standalone.v9.engine.NexoraProjectSortFilter
import com.acf.standalone.v9.engine.NexoraThemeMode
import com.acf.standalone.v9.engine.NexoraUpdateManager
import com.acf.standalone.v9.engine.NexoraV9AiConfig
import com.acf.standalone.v9.engine.NexoraV9AppSettings
import com.acf.standalone.v9.engine.NexoraV9RealMediaTools
import com.acf.standalone.v9.engine.ProjectFilterMode
import com.acf.standalone.v9.engine.ProjectSortMode
import com.acf.standalone.v9.engine.UnifiedProjectRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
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

private val studioTools = listOf(
    NexoraToolItem("new_video", "Video Editor", "Pro", "🎬", NexoraTheme.AccentCyan),
    NexoraToolItem("edit_photo", "Photo Editor", "Quick", "🖼️", Color(0xFF38BDF8)),
    NexoraToolItem("shoot", "Shoot & Record", "Cam", "🎥", Color(0xFFF43F5E)),
    NexoraToolItem("autocut", "AutoCut", "Offline", "⚡", NexoraTheme.AccentCyan),
    NexoraToolItem("auto_enhance", "Auto Enhance", "Color", "✨", Color(0xFF10B981)),
    NexoraToolItem("cover_maker", "Cover Maker", "PNG", "🗂️", Color(0xFFF59E0B)),
    NexoraToolItem("extract_audio", "Extract Audio", "M4A", "🎵", Color(0xFFFB7185)),
    NexoraToolItem("compress", "Compress", "Export", "📦", Color(0xFF34D399)),
    NexoraToolItem("retouch", "Retouch", "Live", "🪄", Color(0xFFA855F7))
)

private var lastNexoraHomeToast: Toast? = null
private fun showSingleHomeToast(context: Context, msg: String) {
    lastNexoraHomeToast?.cancel()
    lastNexoraHomeToast = Toast.makeText(context, msg, Toast.LENGTH_SHORT).also { it.show() }
}

enum class HomeTab(val label: String, val icon: String) {
    HOME("Home", "🏠"),
    CREATE("Create", "＋"),
    PROJECTS("Projects", "📁"),
    AI_LAB("AI Lab", "✦"),
    ME("Me", "👤");

    companion object {
        fun fromExtra(value: String?): HomeTab = when (value?.uppercase(Locale.US)) {
            "CREATE", "TEMPLATES" -> CREATE
            "PROJECTS" -> PROJECTS
            "AI_LAB", "AI" -> AI_LAB
            "ME", "SETTINGS", "PROFILE" -> ME
            else -> HOME
        }
    }
}

@Composable
fun NexoraV9HomeHub(
    initialTab: HomeTab = HomeTab.HOME,
    initialAction: String? = null,
    onBack: () -> Unit,
    onOpenAiChat: () -> Unit = onBack,
    onOpenAccountSettings: () -> Unit = onBack,
    onOpenWorkspace: (uri: Uri, toolId: String, label: String) -> Unit,
    onPrefsChanged: (NexoraAppPrefs) -> Unit = {}
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme

    var appPrefs by remember { mutableStateOf(NexoraV9AppSettings.load(context)) }
    var activeTab by remember { mutableStateOf(initialTab) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var projectsQuery by remember { mutableStateOf("") }
    var projectFilter by remember { mutableStateOf(ProjectFilterMode.ALL) }
    var projectSort by remember { mutableStateOf(ProjectSortMode.RECENT) }

    var showAiDialog by remember { mutableStateOf(false) }
    var showSpaceDialog by remember { mutableStateOf(false) }
    var showCrashDialog by remember { mutableStateOf(false) }
    var showDiagnosticCenter by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showCatalogBrowser by remember { mutableStateOf(false) }
    var showOnboarding by remember { mutableStateOf(!appPrefs.onboardingCompleted) }
    var crashTick by remember { mutableIntStateOf(0) }
    var cacheBytes by remember { mutableLongStateOf(0L) }

    var coverBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var inspectInfo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingToolId by remember { mutableStateOf("new_video") }
    var aiConnected by remember { mutableStateOf(NexoraV9AiConfig.isEnabled(context)) }
    var draftsTick by remember { mutableIntStateOf(0) }
    var pendingDeleteProject by remember { mutableStateOf<UnifiedProjectRecord?>(null) }
    var pendingRenameProject by remember { mutableStateOf<UnifiedProjectRecord?>(null) }
    var passportPreview by remember { mutableStateOf<NexoraProjectPassport?>(null) }
    var showClearAllDraftsDialog by remember { mutableStateOf(false) }

    fun updatePrefs(next: NexoraAppPrefs) {
        appPrefs = next
        NexoraV9AppSettings.save(context, next)
        onPrefsChanged(next)
    }

    LaunchedEffect(draftsTick, activeTab) {
        if (activeTab == HomeTab.ME || activeTab == HomeTab.HOME) {
            cacheBytes = withContext(Dispatchers.IO) {
                NexoraV9AppSettings.computeCacheSizeBytes(context)
            }
        }
    }

    val recentDrafts = remember(draftsTick) { NexoraV9AiConfig.getRecentDrafts(context) }
    val savedDraftFiles = remember(draftsTick) { NexoraProjectDraftManager.listDrafts(context) }
    val unifiedProjects = remember(recentDrafts, savedDraftFiles) {
        val list = mutableListOf<UnifiedProjectRecord>()
        savedDraftFiles.forEach { d ->
            list += UnifiedProjectRecord(
                key = "file:${d.file.absolutePath}",
                title = d.displayName,
                savedAtMs = d.savedAtMs,
                clipCount = d.clipCount,
                sizeBytes = d.sizeBytes,
                isSavedDraftFile = true,
                filePath = d.file.absolutePath
            )
        }
        recentDrafts.forEach { (uriStr, label, ts) ->
            list += UnifiedProjectRecord(
                key = "uri:$uriStr",
                title = label,
                savedAtMs = ts,
                clipCount = 1,
                sizeBytes = 0L,
                isSavedDraftFile = false,
                uriString = uriStr
            )
        }
        list
    }

    // Account summary from shared session store (read-only; never exposes tokens/keys)
    val accountSummary = remember {
        val sp = context.getSharedPreferences("nexora_v8_session_store", Context.MODE_PRIVATE)
        val uid = sp.getString("active_uid", "").orEmpty()
        val email = sp.getString("active_email", "").orEmpty()
        val name = sp.getString("active_name", "").orEmpty()
        val isOffline = uid.isBlank() || uid.startsWith("offline_")
        Triple(
            if (isOffline) "Offline Creator" else name.ifBlank { email.substringBefore("@").ifBlank { "NEXORA User" } },
            if (isOffline) "Local Studio Mode (No account required)" else email.ifBlank { "Signed-in account" },
            isOffline
        )
    }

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
                else showSingleHomeToast(context, "Could not extract a frame from this video.")
            }
            "extract_audio" -> {
                showSingleHomeToast(context, "Extracting audio (.m4a)...")
                Thread {
                    val result = NexoraV9RealMediaTools(context.applicationContext).extractAudioToDownloads(uri)
                    android.os.Handler(android.os.Looper.getMainLooper()).post {
                        result.onSuccess { outFile ->
                            val sizeKb = (outFile.length() / 1024L).coerceAtLeast(1L)
                            inspectInfo = "Audio Extracted" to "Saved M4A file:\n${outFile.name}\nSize: ${sizeKb} KB\nFolder: ${outFile.parent}"
                            showSingleHomeToast(context, "Saved: ${outFile.name}")
                        }.onFailure { err ->
                            inspectInfo = "Audio Extract Failed" to (err.localizedMessage ?: "Unknown error while extracting audio.")
                            showSingleHomeToast(context, "Audio extraction failed")
                        }
                    }
                }.start()
            }
            "compress" -> {
                showSingleHomeToast(context, "Opening exporter — select 480P/720P or HEVC to reduce size")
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

    fun launchSystemVideoCamera() {
        try {
            val captureIntent = Intent(MediaStore.ACTION_VIDEO_CAPTURE)
            cameraLauncher.launch(captureIntent)
        } catch (_: android.content.ActivityNotFoundException) {
            showSingleHomeToast(context, "No camera app found that supports video capture.")
        } catch (_: SecurityException) {
            showSingleHomeToast(context, "Camera permission required. Allow Camera in App Settings.")
            runCatching {
                context.startActivity(
                    Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        } catch (e: Exception) {
            showSingleHomeToast(context, "Could not open camera: ${e.localizedMessage ?: "unknown error"}")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchSystemVideoCamera()
        } else {
            showSingleHomeToast(context, "Camera permission denied. Enable Camera in Settings to record video.")
        }
    }

    fun launchTool(toolId: String) {
        pendingToolId = toolId
        com.acf.standalone.v9.engine.NexoraBugDetector.crumb("HOME:launchTool=$toolId")
        when (toolId) {
            "shoot" -> {
                val hasCam = androidx.core.content.ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.CAMERA
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                if (hasCam) {
                    launchSystemVideoCamera()
                } else {
                    cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
                }
            }
            "space" -> showSpaceDialog = true
            "ai_chat" -> onOpenAiChat()
            "gemini_chat" -> {
                if (!aiConnected) {
                    showAiDialog = true
                } else {
                    videoPicker.launch(arrayOf("video/*"))
                }
            }
            "photo_tools", "remove_bg", "ai_photo", "edit_photo" -> {
                imagePicker.launch(arrayOf("image/*"))
            }
            else -> {
                videoPicker.launch(arrayOf("video/*"))
            }
        }
    }

    fun openUnifiedProject(item: UnifiedProjectRecord) {
        if (!item.uriString.isNullOrBlank()) {
            onOpenWorkspace(Uri.parse(item.uriString), "resume", item.title)
        } else if (!item.filePath.isNullOrBlank()) {
            val f = File(item.filePath)
            val firstUriStr = runCatching {
                val root = org.json.JSONObject(f.readText())
                root.optJSONArray("clips")?.optJSONObject(0)?.optString("uri").orEmpty()
            }.getOrDefault("")
            if (firstUriStr.isNotBlank()) {
                onOpenWorkspace(Uri.parse(firstUriStr), "resume", item.title)
            } else {
                showSingleHomeToast(context, "Draft has no linked clip URI. Inspect Passport for details.")
            }
        }
    }

    LaunchedEffect(initialAction) {
        if (initialAction == "catalog") showCatalogBrowser = true
    }

    val heroGradient = Brush.linearGradient(
        colors = listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF0E7490))
    )
    val installedVerName = remember { NexoraUpdateManager.getInstalledVersionName(context) }
    val installedVerCode = remember { NexoraUpdateManager.getInstalledVersionCode(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Global OTA update banner (visible across all tabs)
        NexoraUpdateBannerHost(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
                HomeTab.HOME -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        // Top Studio Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(cs.surfaceVariant)
                                        .clickable(onClick = onBack),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("←", color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text(
                                        text = NexoraBrand.PRODUCT_NAME,
                                        color = cs.onBackground,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = "v$installedVerName • ${if (accountSummary.third) "Offline" else "Signed In"}",
                                        color = cs.onSurfaceVariant,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(NexoraTheme.RadiusPill))
                                        .background(if (aiConnected) cs.primary.copy(alpha = 0.18f) else cs.surfaceVariant)
                                        .border(NexoraTheme.Hairline, if (aiConnected) cs.primary else cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusPill))
                                        .clickable { showAiDialog = true }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (aiConnected) "AI Ready" else "Add AI Key",
                                        color = if (aiConnected) cs.primary else cs.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(cs.surfaceVariant)
                                        .clickable { searchOpen = !searchOpen },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("🔍", fontSize = 13.sp)
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (searchOpen) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search tools or projects...", fontSize = 13.sp) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            // Primary Hero Card
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(NexoraTheme.RadiusLg))
                                    .background(heroGradient)
                                    .padding(18.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            NexoraBrand.TAGLINE,
                                            color = Color.White.copy(alpha = 0.8f),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            "Start a new edit",
                                            color = Color.White,
                                            fontSize = 22.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = { launchTool("new_video") },
                                            modifier = Modifier.weight(1.2f).height(44.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = NexoraTheme.AccentCyan,
                                                contentColor = Color(0xFF041016)
                                            ),
                                            shape = RoundedCornerShape(NexoraTheme.RadiusMd)
                                        ) {
                                            Text("+ New Video", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { launchTool("edit_photo") },
                                            modifier = Modifier.weight(1f).height(44.dp),
                                            shape = RoundedCornerShape(NexoraTheme.RadiusMd),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                        ) {
                                            Text("Edit Photo", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }

                            // Continue Editing / Recent Projects with Async Thumbnails
                            val homeRecent = recentDrafts.filter {
                                searchQuery.isBlank() || it.second.contains(searchQuery, ignoreCase = true)
                            }
                            if (homeRecent.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Continue Editing", color = cs.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                        Text(
                                            "See all ›",
                                            color = cs.primary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable { activeTab = HomeTab.PROJECTS }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        homeRecent.take(6).forEach { (uriStr, label, ts) ->
                                            var thumb by remember(uriStr) { mutableStateOf<Bitmap?>(null) }
                                            LaunchedEffect(uriStr) {
                                                thumb = withContext(Dispatchers.IO) {
                                                    extractVideoFrame(context, Uri.parse(uriStr))
                                                }
                                            }
                                            val dateStr = remember(ts) {
                                                SimpleDateFormat("dd MMM", Locale.US).format(Date(ts))
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .width(104.dp)
                                                    .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                                    .background(cs.surface)
                                                    .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                                    .clickable { onOpenWorkspace(Uri.parse(uriStr), "resume", label) }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(68.dp)
                                                        .background(cs.surfaceVariant),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    val bmp = thumb
                                                    if (bmp != null) {
                                                        Image(
                                                            bitmap = bmp.asImageBitmap(),
                                                            contentDescription = label,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier.fillMaxSize()
                                                        )
                                                    } else {
                                                        Text("🎬", fontSize = 20.sp)
                                                    }
                                                }
                                                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                                                    Text(label, color = cs.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(dateStr, color = cs.onSurfaceVariant, fontSize = 9.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Quick Editing Tools (filtered)
                            val filteredTools = studioTools.filter {
                                searchQuery.isBlank() || it.title.contains(searchQuery, ignoreCase = true)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Quick Tools", color = cs.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                filteredTools.chunked(3).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowItems.forEach { tool ->
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                                    .background(cs.surface)
                                                    .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                                    .clickable { launchTool(tool.id) }
                                                    .padding(vertical = 12.dp, horizontal = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(tool.accent.copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(tool.icon, fontSize = 16.sp)
                                                }
                                                Text(
                                                    tool.title,
                                                    color = cs.onSurface,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(tool.badge, color = tool.accent, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                        repeat(3 - rowItems.size) { Spacer(modifier = Modifier.weight(1f)) }
                                    }
                                }
                            }

                            // Creative Resources (450 Pro Presets)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(NexoraTheme.RadiusLg))
                                    .background(cs.surface)
                                    .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusLg))
                                    .clickable { showCatalogBrowser = true }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Creative Library · 450 Presets", color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Text("150 FX • 150 Animations • 150 Transitions + .cube LUT", color = cs.onSurfaceVariant, fontSize = 11.sp)
                                }
                                Text("Browse ›", color = cs.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }

                            // Storage & Project Status Card
                            val stat = remember { StatFs(Environment.getDataDirectory().path) }
                            val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                    .background(cs.surface)
                                    .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                    .clickable { activeTab = HomeTab.ME }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Studio Status & Storage", color = cs.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${String.format(Locale.US, "%.1f", freeGb)} GB free • ${unifiedProjects.size} item(s) • Cache ${NexoraV9AppSettings.formatBytes(cacheBytes)}",
                                        color = cs.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                                Text("Manage ›", color = cs.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }
                }

                HomeTab.CREATE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Create", color = cs.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Text("Choose a workflow or format to start editing offline.", color = cs.onSurfaceVariant, fontSize = 12.sp)
                        }

                        // Primary Workflows
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CreateActionCard(
                                title = "New Video",
                                subtitle = "Multi-track NLE",
                                icon = "🎬",
                                accent = NexoraTheme.AccentCyan,
                                modifier = Modifier.weight(1f),
                                onClick = { launchTool("new_video") }
                            )
                            CreateActionCard(
                                title = "Edit Photo",
                                subtitle = "Filters & Adjust",
                                icon = "🖼️",
                                accent = Color(0xFF38BDF8),
                                modifier = Modifier.weight(1f),
                                onClick = { launchTool("edit_photo") }
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CreateActionCard(
                                title = "Shoot Video",
                                subtitle = "Device Camera",
                                icon = "🎥",
                                accent = Color(0xFFF43F5E),
                                modifier = Modifier.weight(1f),
                                onClick = { launchTool("shoot") }
                            )
                            CreateActionCard(
                                title = "Open Draft",
                                subtitle = "${unifiedProjects.size} saved",
                                icon = "📂",
                                accent = Color(0xFF10B981),
                                modifier = Modifier.weight(1f),
                                onClick = { activeTab = HomeTab.PROJECTS }
                            )
                        }

                        // Multi-Format Social Presets (Real export height saved to prefs)
                        Text("Format Presets", color = cs.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        NexoraFormatPreset.entries.chunked(2).forEach { rowPresets ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                rowPresets.forEach { preset ->
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                            .background(cs.surface)
                                            .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                            .clickable {
                                                updatePrefs(appPrefs.copy(defaultExportHeight = preset.defaultHeight))
                                                showSingleHomeToast(context, "Selected ${preset.ratioLabel} (${preset.label})")
                                                launchTool("new_video")
                                            }
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(preset.ratioLabel, color = cs.primary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                                        Text(preset.label, color = cs.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text(preset.subtitle, color = cs.onSurfaceVariant, fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        // Templates & Pro Catalog
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                .background(cs.surface)
                                .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                .clickable { showCatalogBrowser = true }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Pro Catalog · 450 Presets", color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text("Browse FX, Animations, Transitions & .cube LUT", color = cs.onSurfaceVariant, fontSize = 11.sp)
                            }
                            Text("Open ›", color = cs.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }

                        // Media & Audio Utilities
                        Text("Audio & Media Tools", color = cs.onBackground, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        listOf(
                            Triple("Extract Audio (.m4a)", "Save video audio track to Downloads offline", "extract_audio"),
                            Triple("Compress Video", "Opens exporter ready for 480P/720P or HEVC", "compress"),
                            Triple("Cover Frame Maker", "Extract high-quality PNG frame from video", "cover_maker"),
                            Triple("AutoCut Silence Tool", "Detect silent gaps locally in editor", "autocut")
                        ).forEach { (title, sub, id) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                    .background(cs.surface)
                                    .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                    .clickable { launchTool(id) }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, color = cs.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(sub, color = cs.onSurfaceVariant, fontSize = 11.sp)
                                }
                                Text("Run ›", color = cs.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                HomeTab.PROJECTS -> {
                    val filteredProjects = remember(unifiedProjects, projectsQuery, projectFilter, projectSort) {
                        NexoraProjectSortFilter.apply(unifiedProjects, projectsQuery, projectFilter, projectSort)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Projects (${unifiedProjects.size})", color = cs.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            Button(
                                onClick = { launchTool("new_video") },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text("+ New", fontSize = 12.sp) }
                        }

                        OutlinedTextField(
                            value = projectsQuery,
                            onValueChange = { projectsQuery = it },
                            placeholder = { Text("Search projects by name or path...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Filter Chips
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ProjectFilterMode.values().forEach { fm ->
                                FilterChip(
                                    selected = projectFilter == fm,
                                    onClick = { projectFilter = fm },
                                    label = { Text(fm.label, fontSize = 11.sp) }
                                )
                            }
                        }

                        // Sort Chips
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Sort:", color = cs.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            ProjectSortMode.values().forEach { sm ->
                                AssistChip(
                                    onClick = { projectSort = sm },
                                    label = {
                                        Text(
                                            sm.label,
                                            fontSize = 10.sp,
                                            fontWeight = if (projectSort == sm) FontWeight.Bold else FontWeight.Normal,
                                            color = if (projectSort == sm) cs.primary else cs.onSurfaceVariant
                                        )
                                    }
                                )
                            }
                        }

                        if (filteredProjects.isEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    if (unifiedProjects.isEmpty()) "No projects yet. Start editing offline anytime." else "No projects matched your search/filter.",
                                    color = cs.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(onClick = { launchTool("new_video") }) {
                                    Text("Create New Project")
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                filteredProjects.forEach { item ->
                                    val dateStr = remember(item.savedAtMs) {
                                        SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(item.savedAtMs))
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                            .background(cs.surface)
                                            .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                            .clickable { openUnifiedProject(item) }
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(item.title, color = cs.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(
                                                    buildString {
                                                        append(if (item.isSavedDraftFile) "Saved Draft" else "Recent Media")
                                                        append(" • ").append(dateStr)
                                                        if (item.isSavedDraftFile) {
                                                            append(" • ${item.clipCount} clip(s)")
                                                            append(" • ${NexoraV9AppSettings.formatBytes(item.sizeBytes)}")
                                                        }
                                                    },
                                                    color = cs.onSurfaceVariant,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Text("Open ›", color = cs.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text(
                                                "Passport",
                                                color = cs.primary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.clickable {
                                                    val accessible = if (!item.uriString.isNullOrBlank()) {
                                                        NexoraProjectDraftManager.isUriAccessible(context, Uri.parse(item.uriString))
                                                    } else true
                                                    passportPreview = NexoraProjectPassport.build(
                                                        projectName = item.title,
                                                        appVersionName = installedVerName,
                                                        appVersionCode = installedVerCode,
                                                        savedAtMs = item.savedAtMs,
                                                        clipCount = item.clipCount,
                                                        sizeBytes = item.sizeBytes,
                                                        missingMediaCount = if (accessible) 0 else 1
                                                    )
                                                }
                                            )
                                            if (item.isSavedDraftFile && !item.filePath.isNullOrBlank()) {
                                                Text(
                                                    "Rename",
                                                    color = cs.onSurfaceVariant,
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.clickable { pendingRenameProject = item }
                                                )
                                                Text(
                                                    "Duplicate",
                                                    color = cs.onSurfaceVariant,
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.clickable {
                                                        val info = savedDraftFiles.find { it.file.absolutePath == item.filePath }
                                                        if (info != null && NexoraProjectDraftManager.duplicateDraft(context, info)) {
                                                            draftsTick++
                                                            showSingleHomeToast(context, "Draft duplicated")
                                                        } else {
                                                            showSingleHomeToast(context, "Duplicate failed")
                                                        }
                                                    }
                                                )
                                            }
                                            Text(
                                                "Delete",
                                                color = cs.error,
                                                fontSize = 11.sp,
                                                modifier = Modifier.clickable { pendingDeleteProject = item }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HomeTab.AI_LAB -> {
                    val aiEntries = remember { NexoraAiLabCatalog.entries() }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("AI Lab", color = cs.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(NexoraTheme.RadiusLg))
                                .background(heroGradient)
                                .padding(16.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Zero-Cost Hybrid AI Mode", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    if (aiConnected) "Optional Gemini BYOK key active (stored encrypted in Android Keystore). Suggestions require your approval before modifying projects."
                                    else "Offline mode active. Basic editing works with no account or key. Add your own optional Gemini API key to enable the AI Copilot.",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 12.sp
                                )
                                Button(
                                    onClick = { showAiDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.35f))
                                ) {
                                    Text(if (aiConnected) "Manage BYOK Key" else "Configure Optional Key", color = Color.White)
                                }
                            }
                        }

                        AiCapabilityBucket.values().forEach { bucket ->
                            val group = aiEntries.filter { it.bucket == bucket }
                            if (group.isNotEmpty()) {
                                val badgeColor = when (bucket) {
                                    AiCapabilityBucket.AVAILABLE_OFFLINE -> NexoraTheme.SuccessGreen
                                    AiCapabilityBucket.REQUIRES_BYOK -> NexoraTheme.AccentCyan
                                    AiCapabilityBucket.PARTIAL -> NexoraTheme.WarningAmber
                                    AiCapabilityBucket.NOT_IMPLEMENTED -> cs.onSurfaceVariant
                                }
                                Text(bucket.label, color = badgeColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                group.forEach { entry ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                            .background(cs.surface)
                                            .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                            .clickable(enabled = entry.actionToolId != null) {
                                                entry.actionToolId?.let { launchTool(it) }
                                            }
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(entry.title, color = cs.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                            Text(entry.description, color = cs.onSurfaceVariant, fontSize = 11.sp)
                                        }
                                        if (entry.actionToolId != null) {
                                            Text("Open ›", color = cs.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        } else {
                                            Text("N/A", color = cs.onSurfaceVariant, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HomeTab.ME -> {
                    val crashCount = remember(crashTick) { NexoraCrashReporter.getCrashFiles(context).size }
                    val stat = remember { StatFs(Environment.getDataDirectory().path) }
                    val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
                    val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Me & Settings", color = cs.onBackground, fontSize = 22.sp, fontWeight = FontWeight.Bold)

                        // Account & Security Card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(NexoraTheme.RadiusLg))
                                .background(cs.surface)
                                .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusLg))
                                .clickable { onOpenAccountSettings() }
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(accountSummary.first, color = cs.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                Text(accountSummary.second, color = cs.onSurfaceVariant, fontSize = 11.sp)
                                Text("Account, App Lock, KeyVault & Sign Out", color = cs.primary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                            Text("Manage ›", color = cs.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        // Canonical Global App Updates Card
                        NexoraUpdateSettingsCard()

                        // Appearance & Experience
                        Text("Appearance", color = cs.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                .background(cs.surface)
                                .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Theme", color = cs.onSurface, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    NexoraThemeMode.values().forEach { mode ->
                                        val sel = appPrefs.themeMode == mode
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (sel) cs.primary else cs.surfaceVariant)
                                                .clickable { updatePrefs(appPrefs.copy(themeMode = mode)) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                mode.label,
                                                color = if (sel) cs.onPrimary else cs.onSurface,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                            SettingToggleRow("Reduced Motion", "Minimizes UI transitions", appPrefs.reducedMotion) {
                                updatePrefs(appPrefs.copy(reducedMotion = it))
                            }
                            SettingToggleRow("Haptic Feedback", "Subtle touch ticks on edits", appPrefs.hapticsEnabled) {
                                updatePrefs(appPrefs.copy(hapticsEnabled = it))
                            }
                            SettingToggleRow("First-Use Tips", "Helpful contextual editing hints", appPrefs.showTips) {
                                updatePrefs(appPrefs.copy(showTips = it))
                            }
                        }

                        // Export Preferences (wired directly into NexoraEditorScreen!)
                        Text("Export Defaults", color = cs.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                .background(cs.surface)
                                .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Resolution", color = cs.onSurface, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(720 to "720P", 1080 to "1080P", 2160 to "4K").forEach { (h, label) ->
                                        val sel = appPrefs.defaultExportHeight == h
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (sel) cs.primary else cs.surfaceVariant)
                                                .clickable { updatePrefs(appPrefs.copy(defaultExportHeight = h)) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(label, color = if (sel) cs.onPrimary else cs.onSurface, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Frame Rate", color = cs.onSurface, fontSize = 14.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(24, 30, 60).forEach { fps ->
                                        val sel = appPrefs.defaultExportFps == fps
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (sel) cs.primary else cs.surfaceVariant)
                                                .clickable { updatePrefs(appPrefs.copy(defaultExportFps = fps)) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text("${fps}fps", color = if (sel) cs.onPrimary else cs.onSurface, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                            SettingToggleRow("Prefer HEVC (H.265)", "Smaller files on supported devices", appPrefs.defaultExportHevc) {
                                updatePrefs(appPrefs.copy(defaultExportHevc = it))
                            }
                            SettingToggleRow("Autosave Drafts", "Saves timeline changes automatically", appPrefs.autosaveEnabled) {
                                updatePrefs(appPrefs.copy(autosaveEnabled = it))
                            }
                        }

                        // Storage Management
                        Text("Storage & Cache", color = cs.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
                                .background(cs.surface)
                                .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Device free: ${String.format(Locale.US, "%.2f", freeGb)} GB / ${String.format(Locale.US, "%.2f", totalGb)} GB",
                                color = cs.onSurface,
                                fontSize = 13.sp
                            )
                            Text(
                                "App cache: ${NexoraV9AppSettings.formatBytes(cacheBytes)} • Saved items: ${unifiedProjects.size}",
                                color = cs.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    val freed = NexoraV9AppSettings.clearAppCache(context)
                                    cacheBytes = NexoraV9AppSettings.computeCacheSizeBytes(context)
                                    showSingleHomeToast(context, "Cleared ${NexoraV9AppSettings.formatBytes(freed)} cache")
                                }) {
                                    Text("Clear Cache", fontSize = 12.sp)
                                }
                                if (recentDrafts.isNotEmpty()) {
                                    OutlinedButton(onClick = { showClearAllDraftsDialog = true }) {
                                        Text("Clear Drafts", color = cs.error, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        // AI, Privacy, Diagnostics & Help
                        Text("Diagnostics, Privacy & Help", color = cs.onBackground, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        SettingActionRow("Smart Bug Detector (A–Z)", "Read-only diagnostics & backup recovery", "Scan ›", cs.primary) {
                            showDiagnosticCenter = true
                        }
                        SettingActionRow("Gemini BYOK API Key", "Encrypted in Android Keystore (optional)", if (aiConnected) "ON" else "OFF", if (aiConnected) NexoraTheme.SuccessGreen else cs.onSurfaceVariant) {
                            showAiDialog = true
                        }
                        SettingActionRow("Crash Logs", "Local diagnostic reports", if (crashCount > 0) "$crashCount log(s) ›" else "Clean (0)", if (crashCount > 0) NexoraTheme.WarningAmber else NexoraTheme.SuccessGreen) {
                            showCrashDialog = true
                        }
                        SettingActionRow("Help & Tutorials (Offline)", "Editing guide & keyboard/gesture tips", "Open ›", cs.primary) {
                            showHelpDialog = true
                        }
                        SettingActionRow("Replay Onboarding Tour", "Quick walkthrough of NEXORA Studio", "View ›", cs.primary) {
                            showOnboarding = true
                        }

                        Text(
                            "${NexoraBrand.PRODUCT_NAME} v$installedVerName ($installedVerCode)\n${NexoraBrand.CREATOR_CREDIT}",
                            color = cs.onSurfaceVariant,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Canonical 5-Tab Bottom Navigation Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .background(cs.surface)
                .border(NexoraTheme.Hairline, cs.outlineVariant),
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
                    Text(
                        tab.icon,
                        fontSize = if (tab == HomeTab.CREATE) 18.sp else 15.sp,
                        color = if (selected) cs.primary else cs.onSurfaceVariant
                    )
                    Text(
                        text = tab.label,
                        color = if (selected) cs.primary else cs.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }
    }

    // === DIALOGS ===
    if (showAiDialog) {
        var keyInput by remember { mutableStateOf(NexoraV9AiConfig.getApiKey(context)) }
        var enabledInput by remember { mutableStateOf(NexoraV9AiConfig.isEnabled(context)) }
        AlertDialog(
            onDismissRequest = { showAiDialog = false },
            title = { Text("Gemini AI (Optional BYOK)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Stored encrypted in Android Keystore on this device only. Leave blank to keep editing offline.", fontSize = 12.sp)
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Gemini API Key") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Enable AI Copilot", fontSize = 13.sp)
                        Switch(checked = enabledInput, onCheckedChange = { enabledInput = it })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val saveResult = runCatching {
                        if (keyInput.isNotBlank()) NexoraV9AiConfig.setApiKey(context, keyInput)
                        NexoraV9AiConfig.setEnabled(context, enabledInput && keyInput.isNotBlank())
                    }
                    if (saveResult.isSuccess) {
                        aiConnected = NexoraV9AiConfig.isEnabled(context)
                        showAiDialog = false
                        showSingleHomeToast(context, if (aiConnected) "BYOK Gemini AI enabled" else "Offline mode active")
                    } else {
                        showSingleHomeToast(context, "Keystore unavailable: key was not saved in plaintext.")
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    NexoraV9AiConfig.clear(context)
                    aiConnected = false
                    showAiDialog = false
                }) { Text("Clear", color = cs.error) }
            }
        )
    }

    passportPreview?.let { pp ->
        AlertDialog(
            onDismissRequest = { passportPreview = null },
            title = { Text("Project Passport & Truth Check", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text(pp.toReadableSummary(), fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "NEXORA Project Passport: ${pp.projectName}")
                        putExtra(Intent.EXTRA_TEXT, pp.toJson().toString(2))
                    }
                    runCatching { context.startActivity(Intent.createChooser(share, "Share Project Passport")) }
                }) { Text("Share JSON") }
            },
            dismissButton = {
                TextButton(onClick = { passportPreview = null }) { Text("Close") }
            }
        )
    }

    pendingRenameProject?.let { target ->
        var newName by remember(target.key) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { pendingRenameProject = null },
            title = { Text("Rename Project", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val fp = target.filePath
                    if (!fp.isNullOrBlank() && NexoraProjectDraftManager.renameDraft(File(fp), newName)) {
                        draftsTick++
                        showSingleHomeToast(context, "Project renamed")
                    } else {
                        showSingleHomeToast(context, "Could not rename project")
                    }
                    pendingRenameProject = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRenameProject = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteProject?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDeleteProject = null },
            title = { Text("Delete Project Permanently?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text("'${item.title}' and its saved project metadata will be permanently deleted. Your original gallery media will not be deleted.", fontSize = 13.sp)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (item.isSavedDraftFile && !item.filePath.isNullOrBlank()) {
                        NexoraProjectDraftManager.deleteDraft(File(item.filePath))
                    } else if (!item.uriString.isNullOrBlank()) {
                        NexoraV9AiConfig.deleteRecentDraft(context, item.uriString)
                        NexoraProjectPersistence.delete(context, item.uriString)
                        NexoraExtrasPersistence.delete(context, item.uriString)
                        NexoraProjectPersistence.delete(context, item.title)
                        NexoraExtrasPersistence.delete(context, item.title)
                    }
                    draftsTick++
                    pendingDeleteProject = null
                    showSingleHomeToast(context, "Project deleted")
                }) { Text("Delete", color = cs.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProject = null }) { Text("Cancel") }
            }
        )
    }

    if (showClearAllDraftsDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDraftsDialog = false },
            title = { Text("Clear All Recent Drafts?", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Text("All ${recentDrafts.size} recent drafts and saved timeline metadata will be permanently deleted. Original gallery files remain safe.", fontSize = 13.sp)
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
                    showSingleHomeToast(context, "All recent drafts cleared")
                }) { Text("Delete All", color = cs.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDraftsDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showCrashDialog) {
        val crashFiles = remember(crashTick) { NexoraCrashReporter.getCrashFiles(context) }
        val latest = crashFiles.firstOrNull()
        val previewText = remember(latest) {
            if (latest == null) "No crashes recorded."
            else runCatching { latest.readText().take(1800) }.getOrDefault("Unable to read log file.")
        }
        AlertDialog(
            onDismissRequest = { showCrashDialog = false },
            title = { Text("Crash Logs (${crashFiles.size})", fontSize = 16.sp, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (latest != null) Text("Latest: ${latest.name}", color = cs.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                        }) { Text("Share") }
                    }
                    TextButton(onClick = {
                        showCrashDialog = false
                        showDiagnosticCenter = true
                    }) { Text("Run Scan") }
                    TextButton(onClick = { showCrashDialog = false }) { Text("Close") }
                }
            },
            dismissButton = {
                if (crashFiles.isNotEmpty()) {
                    TextButton(onClick = {
                        NexoraCrashReporter.clearAll(context)
                        crashTick++
                    }) { Text("Clear", color = cs.error) }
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
        val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)
        val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
        AlertDialog(
            onDismissRequest = { showSpaceDialog = false },
            title = { Text("Local Storage Space") },
            text = {
                Text(
                    "Free: ${String.format(Locale.US, "%.2f", freeGb)} GB / ${String.format(Locale.US, "%.2f", totalGb)} GB\nApp cache: ${NexoraV9AppSettings.formatBytes(cacheBytes)}\nSaved projects: ${unifiedProjects.size}",
                    fontSize = 13.sp
                )
            },
            confirmButton = { TextButton(onClick = { showSpaceDialog = false }) { Text("OK") } }
        )
    }

    coverBitmap?.let { bmp ->
        AlertDialog(
            onDismissRequest = { coverBitmap = null },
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
                                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/NEXORA")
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
                            val dir = File(
                                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                                "NEXORA"
                            ).apply { mkdirs() }
                            val f = File(dir, fileName)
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
                }) { Text("Save PNG") }
            },
            dismissButton = {
                TextButton(onClick = { coverBitmap = null }) { Text("Close") }
            }
        )
    }

    inspectInfo?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { inspectInfo = null },
            title = { Text(title) },
            text = { Text(body, fontSize = 13.sp) },
            confirmButton = { TextButton(onClick = { inspectInfo = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun CreateActionCard(
    title: String,
    subtitle: String,
    icon: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(NexoraTheme.RadiusLg))
            .background(cs.surface)
            .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusLg))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, fontSize = 18.sp)
        }
        Text(title, color = cs.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = cs.onSurfaceVariant, fontSize = 11.sp)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = cs.onSurface, fontSize = 13.sp)
            Text(subtitle, color = cs.onSurfaceVariant, fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingActionRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    actionColor: Color,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(NexoraTheme.RadiusMd))
            .background(cs.surface)
            .border(NexoraTheme.Hairline, cs.outlineVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = cs.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = cs.onSurfaceVariant, fontSize = 10.sp)
        }
        Text(actionLabel, color = actionColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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

private fun isMostlyBlackFrame(bmp: Bitmap): Boolean {
    val w = bmp.width
    val h = bmp.height
    if (w <= 0 || h <= 0) return true
    var sum = 0L
    var count = 0
    val stepX = (w / 6).coerceAtLeast(1)
    val stepY = (h / 6).coerceAtLeast(1)
    var y = stepY / 2
    while (y < h) {
        var x = stepX / 2
        while (x < w) {
            val px = bmp.getPixel(x, y)
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            sum += (r * 299 + g * 587 + b * 114) / 1000
            count++
            x += stepX
        }
        y += stepY
    }
    return count == 0 || (sum / count) < 12L
}

private fun extractVideoFrame(context: Context, uri: Uri): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val candidatesUs = buildList {
            add(500_000L)
            if (durationMs > 2_000L) {
                add((durationMs * 250L)) // 25% of duration in us
                add((durationMs * 500L)) // 50% of duration in us
            } else if (durationMs > 0L) {
                add(durationMs * 500L)
            }
        }.distinct()
        var fallback: Bitmap? = null
        for (timeUs in candidatesUs) {
            val frame = runCatching {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                    ?: retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }.getOrNull() ?: continue
            if (fallback == null) fallback = frame
            if (!isMostlyBlackFrame(frame)) {
                if (fallback != frame) runCatching { fallback?.recycle() }
                return frame
            }
            if (fallback != frame) runCatching { frame.recycle() }
        }
        fallback
    } catch (_: Exception) {
        null
    } finally {
        try { retriever.release() } catch (_: Exception) {}
    }
}
