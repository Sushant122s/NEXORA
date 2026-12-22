package com.acf.standalone.v9.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.*

data class NexoraThemePalette(
    val bg: Color,
    val card: Color,
    val bar: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val accent: Color
)

fun nexoraPaletteFor(mode: NexoraThemeMode): NexoraThemePalette = when (mode) {
    NexoraThemeMode.DARK -> NexoraThemePalette(
        bg = Color(0xFF0A0B0F),
        card = Color(0xFF161822),
        bar = Color(0xFF0E1016),
        textPrimary = Color.White,
        textSecondary = Color(0xFF94A3B8),
        border = Color(0xFF272B3B),
        accent = Color(0xFF00E5FF)
    )
    NexoraThemeMode.MIDNIGHT -> NexoraThemePalette(
        bg = Color(0xFF060918),
        card = Color(0xFF0F1733),
        bar = Color(0xFF0A1026),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFF93C5FD),
        border = Color(0xFF1E3A8A),
        accent = Color(0xFF38BDF8)
    )
    NexoraThemeMode.LIGHT -> NexoraThemePalette(
        bg = Color(0xFFF1F5F9),
        card = Color(0xFFFFFFFF),
        bar = Color(0xFFE2E8F0),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF475569),
        border = Color(0xFFCBD5E1),
        accent = Color(0xFF0284C7)
    )
}

fun formatProjectDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60L
    val s = totalSec % 60L
    return String.format("%d:%02d", m, s)
}

fun formatRelativeTime(ms: Long): String {
    val diff = (System.currentTimeMillis() - ms).coerceAtLeast(0L)
    val mins = diff / 60000L
    val hrs = mins / 60L
    val days = hrs / 24L
    return when {
        mins < 1L -> "Just now"
        mins < 60L -> "${mins}m ago"
        hrs < 24L -> "${hrs}h ago"
        else -> "${days}d ago"
    }
}

@Composable
fun NexoraProjectsManagerTab(
    palette: NexoraThemePalette,
    projectsVersion: Int,
    onProjectsChanged: () -> Unit,
    onOpenProject: (V9ProjectRecord) -> Unit,
    onNewVideoProject: () -> Unit,
    onNewBlankProject: () -> Unit
) {
    val context = LocalContext.current
    val pm = remember { NexoraV9ProjectManager(context) }

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") }
    var sortBy by remember { mutableStateOf(V9ProjectSort.DATE_MODIFIED) }
    var renameTarget by remember { mutableStateOf<V9ProjectRecord?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteConfirmTarget by remember { mutableStateOf<V9ProjectRecord?>(null) }

    val displayed = remember(projectsVersion, searchQuery, filterMode, sortBy) {
        val all = pm.query(
            search = searchQuery,
            onlyFavorites = (filterMode == "FAV"),
            includeDeleted = (filterMode == "TRASH"),
            sortBy = sortBy,
            ascending = (sortBy == V9ProjectSort.NAME)
        )
        if (filterMode == "TRASH") all.filter { it.deleted } else all.filter { !it.deleted }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Projects (${displayed.size})", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.card)
                        .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                        .clickable { onNewBlankProject() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("+ Blank", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.accent)
                        .clickable { onNewVideoProject() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("+ Video", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        BasicTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.sp),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.card)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (searchQuery.isEmpty()) {
                        Text("Search projects by name...", color = palette.textSecondary, fontSize = 12.sp)
                    }
                    inner()
                }
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("ALL" to "All", "FAV" to "★ Favorites", "TRASH" to "🗑 Trash").forEach { (id, label) ->
                val sel = filterMode == id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sel) palette.accent else palette.card)
                        .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(8.dp))
                        .clickable { filterMode = id }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(label, color = if (sel) Color.Black else palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            val sortLabel = when (sortBy) {
                V9ProjectSort.DATE_MODIFIED -> "Sort: Latest"
                V9ProjectSort.NAME -> "Sort: Name"
                V9ProjectSort.DURATION -> "Sort: Duration"
                V9ProjectSort.FILE_SIZE -> "Sort: Size"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                    .clickable {
                        val vals = V9ProjectSort.values()
                        sortBy = vals[(sortBy.ordinal + 1) % vals.size]
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(sortLabel, color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (displayed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.card)
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (filterMode == "TRASH") "Trash is empty" else "No projects found",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (filterMode == "TRASH") "Deleted projects appear here for recovery." else "Tap + Video or + Blank to create a project.",
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                displayed.forEach { proj ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.card)
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                            .clickable(enabled = !proj.deleted) { onOpenProject(proj) }
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    proj.name,
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${proj.settings.aspectRatio} • ${formatProjectDuration(proj.durationMs)} • ${proj.settings.height}p • ${formatRelativeTime(proj.modifiedAtMs)}",
                                    color = palette.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            if (!proj.deleted) {
                                Text(
                                    if (proj.favorite) "★" else "☆",
                                    color = if (proj.favorite) Color(0xFFFACC15) else palette.textSecondary,
                                    fontSize = 18.sp,
                                    modifier = Modifier
                                        .clickable {
                                            pm.toggleFavorite(proj.id)
                                            onProjectsChanged()
                                        }
                                        .padding(6.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!proj.deleted) {
                                SmallProjectAction("Open", palette.accent, Color.Black) { onOpenProject(proj) }
                                SmallProjectAction("Rename", palette.bar, palette.textPrimary) {
                                    renameTarget = proj
                                    renameInput = proj.name
                                }
                                SmallProjectAction("Duplicate", palette.bar, palette.textPrimary) {
                                    val copy = pm.duplicateProject(proj.id)
                                    if (copy != null) {
                                        NexoraV9ProjectStore.duplicateProjectDraft(context, proj.id, copy.id)
                                        Toast.makeText(context, "Duplicated: ${copy.name}", Toast.LENGTH_SHORT).show()
                                        onProjectsChanged()
                                    }
                                }
                                SmallProjectAction("Trash", Color(0xFF450A0A), Color(0xFFFCA5A5)) {
                                    pm.softDeleteProject(proj.id)
                                    Toast.makeText(context, "Moved to Trash", Toast.LENGTH_SHORT).show()
                                    onProjectsChanged()
                                }
                            } else {
                                SmallProjectAction("Restore", palette.accent, Color.Black) {
                                    pm.restoreProject(proj.id)
                                    Toast.makeText(context, "Project restored", Toast.LENGTH_SHORT).show()
                                    onProjectsChanged()
                                }
                                SmallProjectAction("Delete Forever", Color(0xFF7F1D1D), Color.White) {
                                    deleteConfirmTarget = proj
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                BasicTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    decorationBox = { inner ->
                        Box(
                            Modifier.fillMaxWidth()
                                .background(Color(0xFF1E293B), RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            inner()
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pm.renameProject(target.id, renameInput)) {
                        onProjectsChanged()
                    }
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteConfirmTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Forever?") },
            text = { Text("Permanently delete \"${target.name}\"? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    pm.hardDeleteProject(target.id)
                    NexoraV9ProjectStore.deleteProjectDraftFile(context, target.id)
                    Toast.makeText(context, "Deleted permanently", Toast.LENGTH_SHORT).show()
                    onProjectsChanged()
                    deleteConfirmTarget = null
                }) { Text("Delete", color = Color(0xFFEF4444)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SmallProjectAction(label: String, bg: Color, fg: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun NexoraMeSettingsTab(
    palette: NexoraThemePalette,
    prefs: NexoraAppPrefs,
    projectCount: Int,
    onUpdatePrefs: (NexoraAppPrefs) -> Unit
) {
    val context = LocalContext.current
    var cacheBytes by remember { mutableLongStateOf(NexoraV9AppSettings.computeCacheSizeBytes(context)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Studio Settings", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Appearance Theme", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexoraThemeMode.values().forEach { mode ->
                    val sel = prefs.themeMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (sel) palette.accent else palette.bar)
                            .clickable { onUpdatePrefs(prefs.copy(themeMode = mode)) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(mode.label, color = if (sel) Color.Black else palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Default Export Preset", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Resolution:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(68.dp))
                listOf(720 to "720p", 1080 to "1080p", 2160 to "4K").forEach { (h, lbl) ->
                    val sel = prefs.defaultExportHeight == h
                    SmallProjectAction(lbl, if (sel) palette.accent else palette.bar, if (sel) Color.Black else palette.textPrimary) {
                        onUpdatePrefs(prefs.copy(defaultExportHeight = h))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Frame Rate:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(68.dp))
                listOf(24, 30, 60).forEach { fps ->
                    val sel = prefs.defaultExportFps == fps
                    SmallProjectAction("${fps}fps", if (sel) palette.accent else palette.bar, if (sel) Color.Black else palette.textPrimary) {
                        onUpdatePrefs(prefs.copy(defaultExportFps = fps))
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Codec:", color = palette.textSecondary, fontSize = 11.sp, modifier = Modifier.width(68.dp))
                SmallProjectAction("H.264", if (!prefs.defaultExportHevc) palette.accent else palette.bar, if (!prefs.defaultExportHevc) Color.Black else palette.textPrimary) {
                    onUpdatePrefs(prefs.copy(defaultExportHevc = false))
                }
                SmallProjectAction("HEVC", if (prefs.defaultExportHevc) palette.accent else palette.bar, if (prefs.defaultExportHevc) Color.Black else palette.textPrimary) {
                    onUpdatePrefs(prefs.copy(defaultExportHevc = true))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto-save Drafts on Exit", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                SmallProjectAction(
                    if (prefs.autosaveEnabled) "ON" else "OFF",
                    if (prefs.autosaveEnabled) palette.accent else palette.bar,
                    if (prefs.autosaveEnabled) Color.Black else palette.textPrimary
                ) {
                    onUpdatePrefs(prefs.copy(autosaveEnabled = !prefs.autosaveEnabled))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Storage & Cache", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("Saved Projects: $projectCount • Cache Size: ${NexoraV9AppSettings.formatBytes(cacheBytes)}", color = palette.textSecondary, fontSize = 11.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallProjectAction("Clear Cache", palette.accent, Color.Black) {
                    val freed = NexoraV9AppSettings.clearAppCache(context)
                    cacheBytes = NexoraV9AppSettings.computeCacheSizeBytes(context)
                    Toast.makeText(context, "Cache cleared (${NexoraV9AppSettings.formatBytes(freed)} freed)", Toast.LENGTH_SHORT).show()
                }
                SmallProjectAction("Refresh Size", palette.bar, palette.textPrimary) {
                    cacheBytes = NexoraV9AppSettings.computeCacheSizeBytes(context)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.card)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("NEXORA Studio V10 (Offline)", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("Engine: Media3 Transformer + OpenGL ES 2.0", color = palette.textSecondary, fontSize = 11.sp)
            Text("Privacy: 100% on-device storage, zero cloud upload", color = palette.textSecondary, fontSize = 11.sp)
        }
    }
}
