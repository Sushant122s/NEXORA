package com.acf.standalone.studio.settings

import android.content.Context
import android.widget.Toast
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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.auth.SessionManager
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.theme.StudioColors
import com.acf.standalone.v9.engine.NexoraUpdateManager
import com.acf.standalone.v9.engine.NexoraV9AppSettings

@Composable
fun StudioSettingsScreen(
    context: Context,
    session: SessionManager,
    onBack: () -> Unit = {},
    onCheckUpdateNow: () -> Unit,
    onSignedOut: () -> Unit
) {
    var prefs by remember { mutableStateOf(NexoraV9AppSettings.load(context)) }
    var cacheBytes by remember { mutableLongStateOf(NexoraV9AppSettings.computeCacheSizeBytes(context)) }
    val versionName = remember { NexoraUpdateManager.getInstalledVersionName(context) }
    val versionCode = remember { NexoraUpdateManager.getInstalledVersionCode(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.BgObsidian)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = { StudioHaptics.tap(context); onBack() }) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = StudioColors.TextPrimary)
            }
            Text("Settings & Account", style = MaterialTheme.typography.headlineSmall)
        }

        // Account Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(StudioColors.CyanSoftBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Person, null, tint = StudioColors.Cyan, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(session.friendlyName, color = StudioColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(session.email.ifBlank { "Offline local studio" }, color = StudioColors.TextMuted, fontSize = 12.sp)
                Text(
                    "Plan: ${session.plan}",
                    color = StudioColors.Cyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Interaction & Haptics
        Text("Experience", style = MaterialTheme.typography.titleSmall, color = StudioColors.TextSecondary)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(18.dp))
        ) {
            SettingsToggleRow(
                icon = Icons.Rounded.Vibration,
                title = "Touch / Haptic Feedback",
                subtitle = "Subtle vibration on taps, splits & timeline snaps",
                checked = StudioHaptics.enabled,
                onCheckedChange = { on ->
                    StudioHaptics.setEnabled(context, on)
                    prefs = prefs.copy(hapticsEnabled = on)
                    if (on) StudioHaptics.tap(context)
                }
            )
            HorizontalDivider(color = StudioColors.BorderHairline)
            SettingsToggleRow(
                icon = Icons.Rounded.SystemUpdate,
                title = "App-Open Update Popup",
                subtitle = "Alert automatically when a new NEXORA release is live",
                checked = prefs.autoUpdateCheck,
                onCheckedChange = { on ->
                    StudioHaptics.tap(context)
                    prefs = prefs.copy(autoUpdateCheck = on)
                    NexoraV9AppSettings.save(context, prefs)
                }
            )
        }

        // Default Video Export Quality
        Text("Video Export Defaults", style = MaterialTheme.typography.titleSmall, color = StudioColors.TextSecondary)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(18.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(720 to "720P", 1080 to "1080P", 1440 to "2K", 2160 to "4K").forEach { (h, lbl) ->
                    FilterChip(
                        selected = prefs.defaultExportHeight == h,
                        onClick = {
                            StudioHaptics.tap(context)
                            prefs = prefs.copy(defaultExportHeight = h)
                            NexoraV9AppSettings.save(context, prefs)
                        },
                        label = { Text(lbl, fontSize = 11.sp, fontWeight = if (prefs.defaultExportHeight == h) FontWeight.Bold else FontWeight.Normal) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioColors.CyanSoftBg,
                            selectedLabelColor = StudioColors.Cyan
                        )
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(24, 30, 60).forEach { fps ->
                    FilterChip(
                        selected = prefs.defaultExportFps == fps,
                        onClick = {
                            StudioHaptics.tap(context)
                            prefs = prefs.copy(defaultExportFps = fps)
                            NexoraV9AppSettings.save(context, prefs)
                        },
                        label = { Text("${fps} FPS", fontSize = 11.sp, fontWeight = if (prefs.defaultExportFps == fps) FontWeight.Bold else FontWeight.Normal) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StudioColors.CyanSoftBg,
                            selectedLabelColor = StudioColors.Cyan
                        )
                    )
                }
            }
        }

        // OTA & Storage
        Text("App & Updates", style = MaterialTheme.typography.titleSmall, color = StudioColors.TextSecondary)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(18.dp))
        ) {
            SettingsActionRow(
                icon = Icons.Rounded.CloudDownload,
                title = "Check for Update Now",
                subtitle = "Installed: v$versionName (code $versionCode)",
                onClick = {
                    StudioHaptics.tap(context)
                    onCheckUpdateNow()
                }
            )
            HorizontalDivider(color = StudioColors.BorderHairline)
            SettingsActionRow(
                icon = Icons.Rounded.CleaningServices,
                title = "Clear Cache",
                subtitle = "Temp files: ${NexoraV9AppSettings.formatBytes(cacheBytes)}",
                onClick = {
                    StudioHaptics.heavy(context)
                    val freed = NexoraV9AppSettings.clearAppCache(context)
                    cacheBytes = NexoraV9AppSettings.computeCacheSizeBytes(context)
                    Toast.makeText(context, "Freed ${NexoraV9AppSettings.formatBytes(freed)}", Toast.LENGTH_SHORT).show()
                }
            )
        }

        Spacer(Modifier.height(6.dp))

        OutlinedButton(
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioColors.Danger.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().height(48.dp),
            onClick = {
                StudioHaptics.heavy(context)
                session.signOut()
                onSignedOut()
            }
        ) {
            Icon(Icons.Rounded.Logout, null, tint = StudioColors.Danger, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Sign Out", color = StudioColors.Danger, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = StudioColors.Cyan, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = StudioColors.TextMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StudioColors.BgObsidian,
                checkedTrackColor = StudioColors.Cyan
            )
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = StudioColors.Cyan, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = StudioColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = StudioColors.TextMuted, fontSize = 11.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = StudioColors.TextMuted)
    }
}
