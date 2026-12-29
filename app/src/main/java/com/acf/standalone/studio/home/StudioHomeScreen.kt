package com.acf.standalone.studio.home

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.R
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.theme.StudioColors

enum class StudioDestination(val label: String) {
    HOME("Home"),
    VIDEO("Video"),
    PHOTO("Photo"),
    VOICE("Voice"),
    AI("AI"),
    TOOLKIT("Toolkit"),
    SETTINGS("Settings")
}

@Composable
fun StudioHomeScreen(
    context: Context,
    friendlyName: String,
    planLabel: String,
    recentDrafts: List<Triple<String, String, Long>>,
    onOpenVideoPicker: () -> Unit,
    onOpenPhotoPicker: () -> Unit,
    onOpenCollage: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onOpenDraft: (uri: String, label: String) -> Unit,
    onRenameDraft: (uri: String, newLabel: String) -> Unit = { _, _ -> },
    onDeleteDraft: (uri: String) -> Unit = {},
    onNavigate: (StudioDestination) -> Unit
) {
    var menuDraft by remember { mutableStateOf<Pair<String, String>?>(null) }
    var renameText by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.nexora_icon),
                    contentDescription = "NEXORA AI",
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Column {
                    Text(
                        "NEXORA AI",
                        color = StudioColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Hi, $friendlyName · $planLabel",
                        color = StudioColors.TextMuted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(StudioColors.SurfaceCard)
                    .border(1.dp, StudioColors.BorderHairline, CircleShape)
                    .clickable {
                        StudioHaptics.tap(context)
                        onNavigate(StudioDestination.SETTINGS)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = StudioColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Primary Hero Launch Card — New Video
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0E3A47), Color(0xFF121C2B))
                    )
                )
                .border(1.dp, StudioColors.Cyan.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .clickable {
                    StudioHaptics.heavy(context)
                    onOpenVideoPicker()
                }
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioColors.Cyan.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            "VIDEO STUDIO",
                            color = StudioColors.Cyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                    }
                    Text(
                        "New Video Project",
                        color = StudioColors.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Multi-track timeline, FX, captions, AI cutout & HD export",
                        color = StudioColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(StudioColors.Cyan),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "New Video",
                        tint = StudioColors.BgObsidian,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        // Studio Modules 2x2 Grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Creative Suite", style = MaterialTheme.typography.titleSmall, color = StudioColors.TextSecondary)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioModuleTile(
                    icon = Icons.Rounded.PhotoFilter,
                    title = "Photo Editor",
                    subtitle = "Crop, Filters, Cutout BG",
                    accent = StudioColors.Cyan,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        StudioHaptics.tap(context)
                        onOpenPhotoPicker()
                    }
                )
                StudioModuleTile(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Voice Studio",
                    subtitle = "Text ↔ Audio & SRT",
                    accent = StudioColors.Emerald,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        StudioHaptics.tap(context)
                        onNavigate(StudioDestination.VOICE)
                    }
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioModuleTile(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "AI SUSHANT",
                    subtitle = "Scripts, Ideas, Q&A",
                    accent = StudioColors.Violet,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        StudioHaptics.tap(context)
                        onNavigate(StudioDestination.AI)
                    }
                )
                StudioModuleTile(
                    icon = Icons.Rounded.DashboardCustomize,
                    title = "Creator Toolkit",
                    subtitle = "Hooks, Titles, Checklist",
                    accent = StudioColors.Amber,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        StudioHaptics.tap(context)
                        onNavigate(StudioDestination.TOOLKIT)
                    }
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StudioModuleTile(
                    icon = Icons.Rounded.GridView,
                    title = "Collage Maker",
                    subtitle = "2–4 Photo Grids & Frames",
                    accent = StudioColors.Cyan,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        StudioHaptics.tap(context)
                        onOpenCollage()
                    }
                )
                StudioModuleTile(
                    icon = Icons.Rounded.Dashboard,
                    title = "Templates",
                    subtitle = "YT Thumb, Reel, Poster",
                    accent = StudioColors.Violet,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        StudioHaptics.tap(context)
                        onOpenTemplates()
                    }
                )
            }
        }

        // Recent Projects
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Recent Projects", style = MaterialTheme.typography.titleSmall, color = StudioColors.TextSecondary)
            if (recentDrafts.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(StudioColors.SurfaceCard)
                        .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.MovieCreation, null, tint = StudioColors.TextMuted)
                    Text(
                        "Your video projects will appear here with automatic recovery.",
                        color = StudioColors.TextMuted,
                        fontSize = 12.sp
                    )
                }
            } else {
                recentDrafts.take(6).forEach { (uri, label, _) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioColors.SurfaceCard)
                            .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(14.dp))
                            .clickable {
                                StudioHaptics.tap(context)
                                onOpenDraft(uri, label)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioColors.SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.VideoLibrary, null, tint = StudioColors.Cyan, modifier = Modifier.size(20.dp))
                            }
                            val displayLabel = when {
                                label.startsWith("video:") -> "Video #${label.removePrefix("video:").takeLast(4)}"
                                label.startsWith("image:") -> "Photo #${label.removePrefix("image:").takeLast(4)}"
                                else -> label
                            }
                            Text(
                                displayLabel,
                                color = StudioColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            StudioHaptics.tap(context)
                            menuDraft = uri to label
                            renameText = label
                        }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = StudioColors.TextMuted)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }

    menuDraft?.let { (draftUri, draftLabel) ->
        AlertDialog(
            onDismissRequest = { menuDraft = null },
            containerColor = StudioColors.SurfaceCard,
            title = { Text("Manage Project", color = StudioColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        label = { Text("Project Name", fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = {
                        StudioHaptics.heavy(context)
                        onDeleteDraft(draftUri)
                        menuDraft = null
                    }) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = StudioColors.Danger, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Remove from Recents", color = StudioColors.Danger, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = renameText.isNotBlank() && renameText.trim() != draftLabel,
                    colors = ButtonDefaults.buttonColors(containerColor = StudioColors.Cyan, contentColor = StudioColors.BgObsidian),
                    onClick = {
                        StudioHaptics.tap(context)
                        onRenameDraft(draftUri, renameText.trim())
                        menuDraft = null
                    }
                ) { Text("Rename", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { menuDraft = null }) { Text("Close", color = StudioColors.TextMuted) }
            }
        )
    }
}

@Composable
private fun StudioModuleTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(StudioColors.SurfaceCard)
            .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(22.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = StudioColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = StudioColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
