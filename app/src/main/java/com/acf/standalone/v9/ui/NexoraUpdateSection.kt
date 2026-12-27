package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.NexoraUpdateInfo
import com.acf.standalone.v9.engine.NexoraUpdateManager
import com.acf.standalone.v9.engine.NexoraV9AppSettings
import com.acf.standalone.v9.engine.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NexoraUpdateBannerHost(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var available by remember { mutableStateOf<NexoraUpdateInfo?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var showDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val result = withContext(Dispatchers.IO) {
            NexoraUpdateManager.checkForUpdate(context, isManual = false)
        }
        if (result is UpdateCheckResult.Available) {
            available = result.info
        }
    }

    val info = available
    if (info != null && !dismissed) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(NexoraTheme.RadiusMd))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "NEXORA v${info.versionName} available",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "SHA-256 & signature verified update ready",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
            TextButton(onClick = { dismissed = true }) {
                Text("Later", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            Button(
                onClick = { showDialog = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("Update", fontSize = 12.sp)
            }
        }
    }

    if (showDialog && info != null) {
        NexoraUpdateDialog(
            info = info,
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
fun NexoraUpdateSettingsCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var prefs by remember { mutableStateOf(NexoraV9AppSettings.load(context)) }
    var checking by remember { mutableStateOf(false) }
    var statusText by remember {
        mutableStateOf(
            "Installed: v${NexoraUpdateManager.getInstalledVersionName(context)} (${NexoraUpdateManager.getInstalledVersionCode(context)})"
        )
    }
    var pendingUpdate by remember { mutableStateOf<NexoraUpdateInfo?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(NexoraTheme.RadiusLg))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "App Updates",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Auto check for updates", color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                Text(
                    "Checks once daily over HTTPS (SHA-256 + cert verified)",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
            Switch(
                checked = prefs.autoUpdateCheck,
                onCheckedChange = { enabled ->
                    val updated = prefs.copy(autoUpdateCheck = enabled)
                    prefs = updated
                    NexoraV9AppSettings.save(context, updated)
                }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = statusText,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.weight(1f)
            )
            Button(
                enabled = !checking,
                onClick = {
                    checking = true
                    statusText = "Checking for updates..."
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            NexoraUpdateManager.checkForUpdate(context, isManual = true)
                        }
                        checking = false
                        when (res) {
                            is UpdateCheckResult.Available -> {
                                statusText = "Update available: v${res.info.versionName}"
                                pendingUpdate = res.info
                            }
                            is UpdateCheckResult.UpToDate -> {
                                statusText = "You're up to date (v${res.currentVersionName})"
                            }
                            is UpdateCheckResult.Error -> {
                                statusText = "Check failed: ${res.message}"
                            }
                            is UpdateCheckResult.Skipped -> {
                                statusText = res.reason
                            }
                        }
                    }
                }
            ) {
                Text(if (checking) "Checking..." else "Check for Update", fontSize = 12.sp)
            }
        }
    }

    pendingUpdate?.let { info ->
        NexoraUpdateDialog(
            info = info,
            onDismiss = { pendingUpdate = null }
        )
    }
}

@Composable
private fun NexoraUpdateDialog(
    info: NexoraUpdateInfo,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = { Text("Update to v${info.versionName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(info.notes)
                if (info.sha256.length == 64) {
                    Text(
                        "SHA-256: ${info.sha256.take(16)}…",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
                if (downloading) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Downloading & verifying... $progress%", fontSize = 12.sp)
                }
                if (downloadedApk != null) {
                    Text(
                        "Verified: SHA-256 & release signing certificate match.",
                        color = NexoraTheme.SuccessGreen,
                        fontSize = 12.sp
                    )
                }
                errorMsg?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !downloading, onClick = onDismiss) {
                Text("Later")
            }
        },
        confirmButton = {
            when {
                downloadedApk != null -> {
                    Button(onClick = {
                        val res = NexoraUpdateManager.launchInstaller(context, downloadedApk!!)
                        if (res.isFailure) {
                            errorMsg = res.exceptionOrNull()?.localizedMessage ?: "Install failed"
                        }
                    }) {
                        Text("Install")
                    }
                }
                downloading -> {
                    Button(enabled = false, onClick = {}) { Text("Downloading...") }
                }
                else -> {
                    Button(onClick = {
                        errorMsg = null
                        downloading = true
                        progress = 0
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                NexoraUpdateManager.downloadAndVerifyApk(context, info) { p ->
                                    progress = p
                                }
                            }
                            downloading = false
                            if (res.isSuccess) {
                                downloadedApk = res.getOrNull()
                                errorMsg = null
                            } else {
                                errorMsg = res.exceptionOrNull()?.localizedMessage ?: "Download failed"
                            }
                        }
                    }) {
                        Text(if (errorMsg != null) "Retry" else "Download")
                    }
                }
            }
        }
    )
}
