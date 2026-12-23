package com.acf.standalone.v9.ui

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.acf.standalone.v9.engine.NexoraV9AppSettings
import com.acf.standalone.v9.engine.NexoraV9ProjectManager
import com.acf.standalone.v9.engine.NexoraV9ProjectStore
import com.acf.standalone.v9.engine.V9DraftData
import com.acf.standalone.v9.engine.V9ProjectRecord
import com.acf.standalone.v9.engine.V9ProjectSort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class NexoraLaunchConfig(
    val mediaUris: List<Uri> = emptyList(),
    val loadSavedDraft: Boolean = false,
    val projectId: String? = null,
    val projectName: String = "",
    val initialTabName: String = "NONE",
    val exportHeight: Int = 1080,
    val initialRatio: String = "Original",
    val autoEnhance: Boolean = false,
    val chromaKeyOn: Boolean = false,
    val initialScript: String = "",
    val karaokeOn: Boolean = false,
    val presetFilterName: String = ""
)

private enum class HomeBottomTab(val icon: String, val label: String) {
    EDIT("✂", "Studio"),
    TEMPLATES("▣", "Templates"),
    PROJECTS("📁", "Projects"),
    ME("⚙", "Settings")
}

private data class LocalMediaItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val album: String,
    val isVideo: Boolean,
    val durationMs: Long
)

private data class TemplatePreset(
    val title: String,
    val ratio: String,
    val tag: String,
    val filter: String,
    val script: String,
    val colorA: Color,
    val colorB: Color
)

private val nexoraTemplates = listOf(
    TemplatePreset("Shayari Gold", "9:16", "Reels • 15s", "Cinematic", "Khamoshi bhi ek zubaan hoti hai...", Color(0xFF1E293B), Color(0xFFB45309)),
    TemplatePreset("Beat Sync Edit", "9:16", "Phonk • 12s", "Contrast", "Feel the drop", Color(0xFF0F172A), Color(0xFF0891B2)),
    TemplatePreset("Kodak Story", "4:5", "Retro • 20s", "Warm", "Yaadein jo mitती nahi...", Color(0xFF292524), Color(0xFF9A3412)),
    TemplatePreset("YouTube Wide", "16:9", "Vlog • 30s", "Natural", "Welcome back to the channel", Color(0xFF172554), Color(0xFF4F46E5))
)

@Composable
fun NexoraHomeScreen(
    onOpenPicker: (startWithPhotos: Boolean, pendingConfig: NexoraLaunchConfig) -> Unit,
    onOpenStudio: (NexoraLaunchConfig) -> Unit,
    onCloseApp: () -> Unit
) {
    val context = LocalContext.current
    val pm = remember { NexoraV9ProjectManager(context) }
    var activeBottomTab by remember { mutableStateOf(HomeBottomTab.EDIT) }
    var appPrefs by remember { mutableStateOf(NexoraV9AppSettings.load(context)) }
    var projectsVersion by remember { mutableIntStateOf(0) }
    var recentProjects by remember { mutableStateOf<List<V9ProjectRecord>>(emptyList()) }
    var showInfoDialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showScriptDialog by remember { mutableStateOf(false) }
    var scriptInput by remember { mutableStateOf("") }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val uri = res.data?.data
        if (uri != null) {
            onOpenStudio(NexoraLaunchConfig(mediaUris = listOf(uri), exportHeight = appPrefs.defaultExportHeight))
        }
    }

    LaunchedEffect(activeBottomTab, projectsVersion) {
        NexoraV9ProjectStore.migrateLegacyIfNeeded(context)
        recentProjects = pm.query(includeDeleted = false, sortBy = V9ProjectSort.DATE_MODIFIED, ascending = false)
    }

    val palette = nexoraPaletteFor(appPrefs.themeMode)
    val bgDark = palette.bg
    val cardDark = palette.card
    val accentCyan = palette.accent

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgDark)
            .systemBarsPadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.linearGradient(listOf(accentCyan, Color(0xFF6366F1)))),
                    contentAlignment = Alignment.Center
                ) {
                    Text("N", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
                Text("NEXORA", color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            }
            Text(
                "✕",
                color = palette.textSecondary,
                fontSize = 18.sp,
                modifier = Modifier.clip(CircleShape).clickable { onCloseApp() }.padding(6.dp)
            )
        }

        // Body per active bottom tab
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeBottomTab) {
                HomeBottomTab.EDIT -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Primary CTA Card: New video
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.horizontalGradient(listOf(Color(0xFF00C6FF), Color(0xFF0072FF))))
                                .clickable { onOpenPicker(false, NexoraLaunchConfig()) }
                                .padding(horizontal = 20.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("New video", color = Color.Black, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                                    Text("Multi-track • GLSL FX • 1080p", color = Color(0xFF0F172A), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("+", color = Color.Black, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Secondary Row: Edit photo & Free templates
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardDark)
                                    .border(1.dp, Color(0xFF272B3B), RoundedCornerShape(12.dp))
                                    .clickable { onOpenPicker(true, NexoraLaunchConfig(initialTabName = "ADJUST")) }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("🖼", fontSize = 18.sp)
                                    Text("Edit photo", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardDark)
                                    .border(1.dp, Color(0xFF272B3B), RoundedCornerShape(12.dp))
                                    .clickable { activeBottomTab = HomeBottomTab.TEMPLATES }
                                    .padding(horizontal = 14.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("▣", color = accentCyan, fontSize = 18.sp)
                                    Text("Free templates", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        // Quick Tools Grid (8 Clean Working NEXORA Tools)
                        Text("Quick tools", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        val tools = listOf(
                            Triple("📷", "Shoot Video") {
                                runCatching { cameraLauncher.launch(Intent(MediaStore.ACTION_VIDEO_CAPTURE)) }
                                    .onFailure { Toast.makeText(context, "Camera unavailable", Toast.LENGTH_SHORT).show() }
                            },
                            Triple("◐", "Auto Enhance") { onOpenPicker(false, NexoraLaunchConfig(initialTabName = "ADJUST", autoEnhance = true, exportHeight = appPrefs.defaultExportHeight)) },
                            Triple("T", "Cover Maker") { onOpenPicker(false, NexoraLaunchConfig(initialTabName = "TEXT", initialRatio = "9:16", exportHeight = appPrefs.defaultExportHeight)) },
                            Triple("CC", "SRT / Captions") { onOpenPicker(false, NexoraLaunchConfig(initialTabName = "TEXT", karaokeOn = true, exportHeight = appPrefs.defaultExportHeight)) },
                            Triple("✂", "Chroma Key") { onOpenPicker(false, NexoraLaunchConfig(initialTabName = "ADJUST", chromaKeyOn = true, exportHeight = appPrefs.defaultExportHeight)) },
                            Triple("🎙", "Voiceover") { onOpenStudio(NexoraLaunchConfig(initialTabName = "AUDIO", exportHeight = appPrefs.defaultExportHeight)) },
                            Triple("✍", "Script Text") { showScriptDialog = true },
                            Triple("⚙", "Settings") { activeBottomTab = HomeBottomTab.ME }
                        )
                        tools.chunked(4).forEach { rowTools ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowTools.forEach { (icon, label, action) ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(cardDark)
                                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                            .clickable { action() }
                                            .padding(vertical = 10.dp, horizontal = 4.dp)
                                    ) {
                                        Text(icon, color = accentCyan, fontSize = 18.sp)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            label,
                                            color = palette.textPrimary,
                                            fontSize = 9.5.sp,
                                            lineHeight = 11.sp,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Recent Projects Strip (Multi-Project)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Recent projects (${recentProjects.size})", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Manage all",
                                color = accentCyan,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable { activeBottomTab = HomeBottomTab.PROJECTS }.padding(4.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            recentProjects.take(6).forEach { proj ->
                                Box(
                                    modifier = Modifier
                                        .width(164.dp)
                                        .height(84.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cardDark)
                                        .border(1.dp, accentCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .clickable {
                                            onOpenStudio(
                                                NexoraLaunchConfig(
                                                    loadSavedDraft = true,
                                                    projectId = proj.id,
                                                    projectName = proj.name,
                                                    exportHeight = proj.settings.height
                                                )
                                            )
                                        }
                                        .padding(10.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                                        Text(
                                            proj.name,
                                            color = palette.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${proj.settings.aspectRatio} • ${formatProjectDuration(proj.durationMs)}",
                                            color = accentCyan,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(formatRelativeTime(proj.modifiedAtMs), color = palette.textSecondary, fontSize = 10.sp)
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .width(136.dp)
                                    .height(84.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardDark)
                                    .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                    .clickable { onOpenPicker(false, NexoraLaunchConfig(exportHeight = appPrefs.defaultExportHeight)) },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("+", color = accentCyan, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    Text("New project", color = palette.textSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }

                HomeBottomTab.TEMPLATES -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Free templates", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        nexoraTemplates.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { tpl ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(150.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Brush.verticalGradient(listOf(tpl.colorA, tpl.colorB)))
                                            .clickable {
                                                onOpenPicker(
                                                    false,
                                                    NexoraLaunchConfig(
                                                        initialRatio = tpl.ratio,
                                                        initialTabName = "TEXT",
                                                        initialScript = tpl.script,
                                                        karaokeOn = true,
                                                        presetFilterName = tpl.filter
                                                    )
                                                )
                                            }
                                            .padding(12.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(tpl.tag, color = Color(0xFFE2E8F0), fontSize = 10.sp)
                                            Column {
                                                Text(tpl.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                                                Text("Use template →", color = accentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HomeBottomTab.PROJECTS -> {
                    NexoraProjectsManagerTab(
                        palette = palette,
                        projectsVersion = projectsVersion,
                        onProjectsChanged = { projectsVersion++ },
                        onOpenProject = { proj ->
                            onOpenStudio(
                                NexoraLaunchConfig(
                                    loadSavedDraft = true,
                                    projectId = proj.id,
                                    projectName = proj.name,
                                    exportHeight = proj.settings.height
                                )
                            )
                        },
                        onNewVideoProject = {
                            onOpenPicker(false, NexoraLaunchConfig(exportHeight = appPrefs.defaultExportHeight))
                        },
                        onNewBlankProject = {
                            val created = pm.createProject(name = "Blank Project ${recentProjects.size + 1}")
                            projectsVersion++
                            onOpenStudio(
                                NexoraLaunchConfig(
                                    projectId = created.id,
                                    projectName = created.name,
                                    exportHeight = appPrefs.defaultExportHeight
                                )
                            )
                        }
                    )
                }

                HomeBottomTab.ME -> {
                    NexoraMeSettingsTab(
                        palette = palette,
                        prefs = appPrefs,
                        projectCount = recentProjects.size,
                        onUpdatePrefs = { updated ->
                            appPrefs = updated
                            NexoraV9AppSettings.save(context, updated)
                        }
                    )
                }
            }
        }

        // Home Bottom Navigation Bar (4 Clean Tabs)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .background(palette.bar)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            HomeBottomTab.values().forEach { tab ->
                val sel = activeBottomTab == tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { activeBottomTab = tab }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(tab.icon, color = if (sel) accentCyan else palette.textPrimary, fontSize = 16.sp)
                    Text(tab.label, color = if (sel) accentCyan else palette.textSecondary, fontSize = 10.sp)
                }
            }
        }
    }

    showInfoDialog?.let { (title, body) ->
        AlertDialog(
            onDismissRequest = { showInfoDialog = null },
            title = { Text(title) },
            text = { Text(body) },
            confirmButton = { TextButton(onClick = { showInfoDialog = null }) { Text("OK") } }
        )
    }

    if (showScriptDialog) {
        AlertDialog(
            onDismissRequest = { showScriptDialog = false },
            title = { Text("Script to video") },
            text = {
                BasicTextField(
                    value = scriptInput,
                    onValueChange = { scriptInput = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth().height(90.dp)
                                .background(Color(0xFF1E293B), RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            if (scriptInput.isEmpty()) Text("Enter caption or shayari script...", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            inner()
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val txt = scriptInput.trim().ifBlank { "My NEXORA Video" }
                    showScriptDialog = false
                    onOpenPicker(false, NexoraLaunchConfig(initialTabName = "TEXT", initialScript = txt, karaokeOn = true))
                }) { Text("Select Video") }
            },
            dismissButton = {
                TextButton(onClick = { showScriptDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun NexoraMediaPickerScreen(
    startWithPhotos: Boolean,
    pendingConfig: NexoraLaunchConfig,
    onBack: () -> Unit,
    onConfirm: (NexoraLaunchConfig) -> Unit
) {
    val context = LocalContext.current
    var sourceTab by remember { mutableStateOf("Albums") } // Albums / Spaces / Library
    var showVideos by remember { mutableStateOf(!startWithPhotos) } // Videos / Photos
    var hdEnabled by remember { mutableStateOf(true) }
    var selectedRatio by remember { mutableStateOf(pendingConfig.initialRatio) }
    var showCropDialog by remember { mutableStateOf(false) }
    var showScriptDialog by remember { mutableStateOf(false) }
    var scriptInput by remember { mutableStateOf(pendingConfig.initialScript) }
    var previewItem by remember { mutableStateOf<LocalMediaItem?>(null) }

    var mediaItems by remember { mutableStateOf<List<LocalMediaItem>>(emptyList()) }
    val selectedOrder = remember { mutableStateListOf<LocalMediaItem>() }
    var videoAccess by remember { mutableStateOf(readMediaAccessState(context, isVideo = true)) }
    var imageAccess by remember { mutableStateOf(readMediaAccessState(context, isVideo = false)) }
    val activeAccess = if (showVideos) videoAccess else imageAccess
    val hasPermission = activeAccess != MediaAccessState.DENIED

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        videoAccess = readMediaAccessState(context, isVideo = true)
        imageAccess = readMediaAccessState(context, isVideo = false)
    }

    val systemPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            onConfirm(
                pendingConfig.copy(
                    mediaUris = uris,
                    exportHeight = if (hdEnabled) 1080 else 720,
                    initialRatio = selectedRatio
                )
            )
        }
    }

    LaunchedEffect(activeAccess, showVideos) {
        mediaItems = if (activeAccess != MediaAccessState.DENIED) {
            withContext(Dispatchers.IO) {
                loadDeviceMedia(context, showVideos)
            }
        } else {
            emptyList()
        }
    }

    val bgDark = Color(0xFF0A0B0F)
    val accentCyan = Color(0xFF00E5FF)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgDark)
            .systemBarsPadding()
    ) {
        // Header + Source Tabs (Albums / Spaces / Library)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "✕",
                color = Color.White,
                fontSize = 18.sp,
                modifier = Modifier.clip(CircleShape).clickable { onBack() }.padding(6.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                listOf("Albums", "Spaces", "Library").forEach { tab ->
                    val sel = sourceTab == tab
                    Text(
                        tab,
                        color = if (sel) Color.White else Color(0xFF64748B),
                        fontSize = 14.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.clickable { sourceTab = tab }.padding(vertical = 4.dp)
                    )
                }
            }
            Text(
                "Add media",
                color = accentCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { systemPicker.launch(if (showVideos) "video/*" else "image/*") }.padding(4.dp)
            )
        }

        // Videos / Photos Toggle Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Videos",
                color = if (showVideos) accentCyan else Color(0xFF94A3B8),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { showVideos = true }.padding(vertical = 4.dp)
            )
            Text(
                "Photos",
                color = if (!showVideos) accentCyan else Color(0xFF94A3B8),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { showVideos = false }.padding(vertical = 4.dp)
            )
            Spacer(Modifier.weight(1f))
            Text(
                "Script to video",
                color = Color(0xFFFDE047),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF27272A))
                    .clickable { showScriptDialog = true }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        // Partial Access Banner (Android 14+ selected-only media)
        if (activeAccess == MediaAccessState.PARTIAL) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1E293B))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Selected ${if (showVideos) "videos" else "photos"} only",
                    color = Color(0xFFE2E8F0),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Manage",
                        color = accentCyan,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            if (Build.VERSION.SDK_INT >= 34) {
                                permLauncher.launch(
                                    arrayOf(
                                        if (showVideos) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_MEDIA_IMAGES,
                                        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                                    )
                                )
                            }
                        }
                    )
                    Text(
                        text = "Picker",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { systemPicker.launch(if (showVideos) "video/*" else "image/*") }
                    )
                }
            }
        }

        // Grid Body
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!hasPermission) {
                Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Allow media access", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Grant permission to browse your videos and photos.", color = Color(0xFF94A3B8), fontSize = 12.sp, textAlign = TextAlign.Center)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accentCyan)
                            .clickable {
                                val perms = if (Build.VERSION.SDK_INT >= 34) {
                                    arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                                } else if (Build.VERSION.SDK_INT >= 33) {
                                    arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_IMAGES)
                                } else {
                                    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
                                }
                                permLauncher.launch(perms)
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text("Grant permission", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Text(
                        "Or use System Picker",
                        color = accentCyan,
                        fontSize = 12.sp,
                        modifier = Modifier.clickable { systemPicker.launch(if (showVideos) "video/*" else "image/*") }.padding(6.dp)
                    )
                }
            } else if (sourceTab == "Spaces") {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Spaces works offline with local drafts in Projects.", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
            } else if (mediaItems.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No ${if (showVideos) "videos" else "photos"} found. Tap Add media above.", color = Color(0xFF94A3B8), fontSize = 12.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(mediaItems, key = { "${it.isVideo}_${it.id}" }) { item ->
                        val selIndex = selectedOrder.indexOfFirst { it.uri == item.uri }
                        val isSel = selIndex >= 0
                        MediaGridTile(
                            item = item,
                            selectedNumber = if (isSel) selIndex + 1 else 0,
                            onToggle = {
                                if (isSel) selectedOrder.removeAt(selIndex)
                                else selectedOrder.add(item)
                            },
                            onPreview = { previewItem = item }
                        )
                    }
                }
            }
        }

        // Bottom Picker Bar: Crop | HD toggle | Collage | Add (N)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .background(Color(0xFF11131A))
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF232632))
                        .clickable { showCropDialog = true }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text("Crop: $selectedRatio", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (hdEnabled) accentCyan.copy(alpha = 0.22f) else Color(0xFF232632))
                        .border(1.dp, if (hdEnabled) accentCyan else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { hdEnabled = !hdEnabled }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(if (hdEnabled) "HD ON" else "HD 720p", color = if (hdEnabled) accentCyan else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF232632))
                        .clickable {
                            if (selectedOrder.size >= 2) {
                                onConfirm(
                                    pendingConfig.copy(
                                        mediaUris = selectedOrder.map { it.uri },
                                        exportHeight = if (hdEnabled) 1080 else 720,
                                        initialRatio = "1:1"
                                    )
                                )
                            } else {
                                Toast.makeText(context, "Select 2+ items for Collage", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text("Collage", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selectedOrder.isNotEmpty()) accentCyan else Color(0xFF334155))
                    .clickable {
                        if (selectedOrder.isNotEmpty()) {
                            onConfirm(
                                pendingConfig.copy(
                                    mediaUris = selectedOrder.map { it.uri },
                                    exportHeight = if (hdEnabled) 1080 else 720,
                                    initialRatio = selectedRatio
                                )
                            )
                        } else {
                            systemPicker.launch(if (showVideos) "video/*" else "image/*")
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Text(
                    if (selectedOrder.isNotEmpty()) "Add (${selectedOrder.size})" else "Add",
                    color = if (selectedOrder.isNotEmpty()) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }

    val pItem = previewItem
    if (pItem != null) {
        val selIdx = selectedOrder.indexOfFirst { it.uri == pItem.uri }
        val isSel = selIdx >= 0
        var previewBitmap by remember(pItem.uri) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(pItem.uri) {
            previewBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val bmp: Bitmap? = if (Build.VERSION.SDK_INT >= 29) {
                        context.contentResolver.loadThumbnail(pItem.uri, Size(720, 720), null)
                    } else if (pItem.isVideo) {
                        @Suppress("DEPRECATION")
                        MediaStore.Video.Thumbnails.getThumbnail(
                            context.contentResolver, pItem.id, MediaStore.Video.Thumbnails.MINI_KIND, null
                        )
                    } else {
                        context.contentResolver.openInputStream(pItem.uri)?.use { BitmapFactory.decodeStream(it) }
                    }
                    bmp?.asImageBitmap()
                }.getOrNull()
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding()
        ) {
            if (pItem.isVideo) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { ctx ->
                        android.widget.VideoView(ctx).apply {
                            setVideoURI(pItem.uri)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                        }
                    },
                    onRelease = { vv ->
                        runCatching { vv.stopPlayback() }
                    },
                    modifier = Modifier.fillMaxSize().padding(vertical = 64.dp)
                )
            } else {
                val pb = previewBitmap
                if (pb != null) {
                    Image(
                        bitmap = pb,
                        contentDescription = pItem.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(vertical = 64.dp)
                    )
                }
            }
            // Top bar: Back & Selection Badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "←",
                    color = Color.White,
                    fontSize = 22.sp,
                    modifier = Modifier.clip(CircleShape).clickable { previewItem = null }.padding(6.dp)
                )
                Text(
                    pItem.name,
                    color = Color.White,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (isSel) accentCyan else Color.Black.copy(alpha = 0.55f))
                        .border(1.5.dp, Color.White, CircleShape)
                        .clickable {
                            if (isSel) selectedOrder.removeAt(selIdx)
                            else selectedOrder.add(pItem)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSel) {
                        Text("${selIdx + 1}", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            // Bottom bar: Crop, HD, Add
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color(0xFF0E1016))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF232632))
                            .clickable { showCropDialog = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Crop: $selectedRatio", color = Color.White, fontSize = 11.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (hdEnabled) accentCyan.copy(alpha = 0.22f) else Color(0xFF232632))
                            .border(1.dp, if (hdEnabled) accentCyan else Color.Transparent, RoundedCornerShape(8.dp))
                            .clickable { hdEnabled = !hdEnabled }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(if (hdEnabled) "HD ON" else "HD 720p", color = if (hdEnabled) accentCyan else Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentCyan)
                        .clickable {
                            if (!isSel) selectedOrder.add(pItem)
                            previewItem = null
                            onConfirm(
                                pendingConfig.copy(
                                    mediaUris = selectedOrder.map { it.uri },
                                    exportHeight = if (hdEnabled) 1080 else 720,
                                    initialRatio = selectedRatio
                                )
                            )
                        }
                        .padding(horizontal = 18.dp, vertical = 9.dp)
                ) {
                    Text(
                        "Add (${if (selectedOrder.isEmpty()) 1 else selectedOrder.size})",
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }

    if (showCropDialog) {
        AlertDialog(
            onDismissRequest = { showCropDialog = false },
            title = { Text("Crop / Aspect Ratio") },
            text = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Original", "9:16", "16:9", "1:1", "4:5").forEach { r ->
                        Text(
                            r,
                            color = if (selectedRatio == r) Color(0xFF00E5FF) else Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF1E293B))
                                .clickable {
                                    selectedRatio = r
                                    showCropDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showCropDialog = false }) { Text("Close") } }
        )
    }

    if (showScriptDialog) {
        AlertDialog(
            onDismissRequest = { showScriptDialog = false },
            title = { Text("Script to video") },
            text = {
                BasicTextField(
                    value = scriptInput,
                    onValueChange = { scriptInput = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth().height(90.dp)
                                .background(Color(0xFF1E293B), RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            if (scriptInput.isEmpty()) Text("Type script / captions...", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            inner()
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val txt = scriptInput.trim().ifBlank { "My NEXORA Video" }
                    showScriptDialog = false
                    if (selectedOrder.isNotEmpty()) {
                        onConfirm(
                            pendingConfig.copy(
                                mediaUris = selectedOrder.map { it.uri },
                                exportHeight = if (hdEnabled) 1080 else 720,
                                initialRatio = selectedRatio,
                                initialTabName = "TEXT",
                                initialScript = txt,
                                karaokeOn = true
                            )
                        )
                    } else {
                        Toast.makeText(context, "Script saved! Now select a video and tap Add.", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showScriptDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MediaGridTile(
    item: LocalMediaItem,
    selectedNumber: Int,
    onToggle: () -> Unit,
    onPreview: () -> Unit
) {
    val context = LocalContext.current
    var thumb by remember(item.uri) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(item.uri) {
        thumb = withContext(Dispatchers.IO) {
            runCatching {
                val bmp: Bitmap? = if (Build.VERSION.SDK_INT >= 29) {
                    context.contentResolver.loadThumbnail(item.uri, Size(240, 240), null)
                } else {
                    if (item.isVideo) {
                        @Suppress("DEPRECATION")
                        MediaStore.Video.Thumbnails.getThumbnail(
                            context.contentResolver, item.id, MediaStore.Video.Thumbnails.MINI_KIND, null
                        )
                    } else {
                        context.contentResolver.openInputStream(item.uri)?.use {
                            BitmapFactory.decodeStream(it)
                        }
                    }
                }
                bmp?.asImageBitmap()
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1A1D28))
            .border(
                width = if (selectedNumber > 0) 2.dp else 0.dp,
                color = if (selectedNumber > 0) Color(0xFF00E5FF) else Color.Transparent,
                shape = RoundedCornerShape(4.dp)
            )
            .clickable { onPreview() }
    ) {
        val t = thumb
        if (t != null) {
            Image(
                bitmap = t,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        // Selection Badge (1, 2, 3...)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (selectedNumber > 0) Color(0xFF00E5FF) else Color.Black.copy(alpha = 0.5f))
                .border(1.5.dp, Color.White, CircleShape)
                .clickable { onToggle() },
            contentAlignment = Alignment.Center
        ) {
            if (selectedNumber > 0) {
                Text("$selectedNumber", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        if (item.isVideo && item.durationMs > 0L) {
            val sec = (item.durationMs / 1000L)
            Text(
                String.format("%02d:%02d", sec / 60L, sec % 60L),
                color = Color.White,
                fontSize = 9.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
    }
}

private enum class MediaAccessState { FULL, PARTIAL, DENIED }

private fun readMediaAccessState(context: Context, isVideo: Boolean): MediaAccessState {
    return if (Build.VERSION.SDK_INT >= 34) {
        val targetPerm = if (isVideo) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_MEDIA_IMAGES
        val full = ContextCompat.checkSelfPermission(context, targetPerm) == PackageManager.PERMISSION_GRANTED
        val partial = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        when {
            full -> MediaAccessState.FULL
            partial -> MediaAccessState.PARTIAL
            else -> MediaAccessState.DENIED
        }
    } else if (Build.VERSION.SDK_INT >= 33) {
        val targetPerm = if (isVideo) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_MEDIA_IMAGES
        if (ContextCompat.checkSelfPermission(context, targetPerm) == PackageManager.PERMISSION_GRANTED) {
            MediaAccessState.FULL
        } else {
            MediaAccessState.DENIED
        }
    } else {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
            MediaAccessState.FULL
        } else {
            MediaAccessState.DENIED
        }
    }
}

private fun loadDeviceMedia(context: Context, videosOnly: Boolean): List<LocalMediaItem> {
    val list = mutableListOf<LocalMediaItem>()
    val collection = if (videosOnly) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val projection = if (videosOnly) {
        arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.DURATION
        )
    } else {
        arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.BUCKET_DISPLAY_NAME
        )
    }
    val sort = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
    runCatching {
        context.contentResolver.query(collection, projection, null, null, sort)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(projection[0])
            val nameCol = cursor.getColumnIndexOrThrow(projection[1])
            val albumCol = cursor.getColumnIndexOrThrow(projection[2])
            val durCol = if (videosOnly) cursor.getColumnIndex(MediaStore.Video.Media.DURATION) else -1
            var count = 0
            while (cursor.moveToNext() && count < 120) {
                val id = cursor.getLong(idCol)
                val name = cursor.getString(nameCol) ?: "Media"
                val album = cursor.getString(albumCol) ?: "Recent"
                val dur = if (durCol >= 0) cursor.getLong(durCol) else 0L
                if (videosOnly) {
                    val lowName = name.lowercase()
                    val isCodeJunk = lowName.endsWith(".d.ts") || lowName.endsWith(".d.mts") ||
                        lowName.endsWith(".d.cts") || lowName.endsWith(".tsx") || lowName.endsWith(".js")
                    if (isCodeJunk || dur <= 0L) continue
                }
                val uri = ContentUris.withAppendedId(collection, id)
                list.add(LocalMediaItem(id, uri, name, album, videosOnly, dur))
                count++
            }
        }
    }
    return list
}
