package com.acf.standalone.studio.core

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.studio.theme.StudioColors
import com.acf.standalone.v9.engine.NexoraUpdateInfo
import com.acf.standalone.v9.engine.NexoraUpdateManager
import com.acf.standalone.v9.engine.NexoraV9AppSettings
import com.acf.standalone.v9.engine.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Automatic App-Open OTA Update Popup.
 * Always checks GitHub Releases `latest.json` when the app opens (if autoUpdateCheck is ON),
 * verifies SHA-256 + signing certificate, and hands off to the Android installer cleanly.
 */
@Composable
fun StudioAutoUpdatePopup(
    context: Context,
    manualTriggerKey: Int = 0,
    onCheckResultToast: Boolean = false
) {
    val scope = rememberCoroutineScope()
    var availableInfo by remember { mutableStateOf<NexoraUpdateInfo?>(null) }
    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lastManualKey by remember { mutableIntStateOf(0) }

    // Runs automatically on app open (when autoUpdateCheck is ON) AND whenever user taps "Check for Update" in Settings
    LaunchedEffect(manualTriggerKey) {
        val isManual = manualTriggerKey > 0 && manualTriggerKey != lastManualKey
        if (isManual) lastManualKey = manualTriggerKey
        if (!isManual && !NexoraV9AppSettings.load(context).autoUpdateCheck) return@LaunchedEffect
        val result = withContext(Dispatchers.IO) {
            // Bypass 24h throttle when autoUpdateCheck is ON so user immediately sees update popup on app open
            NexoraUpdateManager.checkForUpdate(context, isManual = true)
        }
        when (result) {
            is UpdateCheckResult.Available -> {
                errorMsg = null
                progress = 0
                availableInfo = result.info
                StudioHaptics.tick(context)
            }
            is UpdateCheckResult.UpToDate -> {
                if (isManual || onCheckResultToast) {
                    Toast.makeText(
                        context,
                        "Already on latest version (${result.currentVersionName})",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            is UpdateCheckResult.Error -> {
                if (isManual) {
                    Toast.makeText(context, "Update check failed: ${result.message}", Toast.LENGTH_SHORT).show()
                }
            }
            is UpdateCheckResult.Skipped -> Unit
        }
    }

    val info = availableInfo ?: return
    val currentName = remember { NexoraUpdateManager.getInstalledVersionName(context) }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) availableInfo = null },
        containerColor = StudioColors.SurfaceCard,
        titleContentColor = StudioColors.TextPrimary,
        textContentColor = StudioColors.TextSecondary,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.CyanSoftBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = "Update",
                    tint = StudioColors.Cyan,
                    modifier = Modifier.size(26.dp)
                )
            }
        },
        title = {
            Text(
                text = "Update Available",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioColors.SurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Current: $currentName", fontSize = 11.sp, color = StudioColors.TextMuted)
                    Text(
                        "New: ${info.versionName}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = StudioColors.Cyan
                    )
                }
                Text(info.notes, fontSize = 13.sp, color = StudioColors.TextSecondary)
                if (isDownloading) {
                    LinearProgressIndicator(
                        progress = { (progress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = StudioColors.Cyan,
                        trackColor = StudioColors.SurfaceElevated
                    )
                    Text(
                        "Downloading & verifying SHA-256... $progress%",
                        fontSize = 11.sp,
                        color = StudioColors.Cyan
                    )
                }
                errorMsg?.let { err ->
                    Text(err, fontSize = 11.sp, color = StudioColors.Danger)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isDownloading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.Cyan,
                    contentColor = StudioColors.BgObsidian
                ),
                shape = RoundedCornerShape(12.dp),
                onClick = {
                    StudioHaptics.tap(context)
                    errorMsg = null
                    isDownloading = true
                    progress = 0
                    scope.launch {
                        val dl = withContext(Dispatchers.IO) {
                            NexoraUpdateManager.downloadAndVerifyApk(context, info) { p ->
                                progress = p
                            }
                        }
                        isDownloading = false
                        dl.onSuccess { apkFile ->
                            StudioHaptics.heavy(context)
                            NexoraUpdateManager.launchInstaller(context, apkFile).onFailure { err ->
                                errorMsg = err.localizedMessage ?: "Allow unknown app install & retry."
                            }
                        }.onFailure { err ->
                            errorMsg = err.localizedMessage ?: "Download failed."
                        }
                    }
                }
            ) {
                Text(
                    if (isDownloading) "Updating..." else "Update Now",
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = {
                    StudioHaptics.tap(context)
                    availableInfo = null
                }) {
                    Text("Later", color = StudioColors.TextMuted)
                }
            }
        }
    )
}
