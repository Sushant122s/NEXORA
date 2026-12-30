package com.acf.standalone.studio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import android.provider.OpenableColumns
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.auth.AuthRepository
import com.acf.standalone.auth.SessionManager
import com.acf.standalone.data.SupabaseClient
import com.acf.standalone.security.KeyVault
import com.acf.standalone.studio.ai.StudioAiSushantScreen
import com.acf.standalone.studio.auth.StudioAuthScreen
import com.acf.standalone.studio.core.StudioAutoUpdatePopup
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.creator.StudioCreatorToolkitScreen
import com.acf.standalone.studio.home.StudioDestination
import com.acf.standalone.studio.home.StudioHomeScreen
import com.acf.standalone.studio.photo.StudioCollageScreen
import com.acf.standalone.studio.photo.StudioPhotoEditorScreen
import com.acf.standalone.studio.photo.StudioTemplatesScreen
import com.acf.standalone.studio.settings.StudioSettingsScreen
import com.acf.standalone.studio.theme.NexoraStudioTheme
import com.acf.standalone.studio.theme.StudioColors
import com.acf.standalone.studio.voice.StudioVoiceScreen
import com.acf.standalone.v9.engine.NexoraCrashReporter
import com.acf.standalone.v9.engine.NexoraV9AiConfig
import com.acf.standalone.v9.ui.NexoraEditorScreen
import com.acf.standalone.v9.ui.NexoraExtrasPersistence
import com.acf.standalone.v9.ui.NexoraProjectPersistence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ActiveVideoProject(val uri: Uri, val label: String)

/**
 * NEXORA AI v11 — Clean Single-Entry Studio Activity.
 * - Matte Obsidian + Crisp Cyan Design System (Option A)
 * - Automatic App-Open OTA Update Popup
 * - Existing Supabase Auth / Login preserved cleanly
 * - Global Haptic / Touch Feedback ON/OFF
 * - 5 Core Creative Modules + Settings
 */
class NexoraStudioActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NexoraCrashReporter.install(this)
        StudioHaptics.init(this)

        val globalPrefs = getSharedPreferences("nexora_v8_global", MODE_PRIVATE)
        val vault = KeyVault(globalPrefs)
        val supabaseClient = SupabaseClient()
        val session = SessionManager(this, vault, supabaseClient)
        val authRepo = AuthRepository(supabaseClient, session)

        setContent {
            NexoraStudioTheme {
                val scope = rememberCoroutineScope()
                var isAuthed by remember { mutableStateOf(session.isLoggedIn || session.hasSavedSession()) }
                var restoredAttempted by remember { mutableStateOf(false) }
                var manualUpdateTrigger by remember { mutableIntStateOf(0) }
                var destination by remember { mutableStateOf(StudioDestination.HOME) }
                var activeVideo by remember { mutableStateOf<ActiveVideoProject?>(null) }
                var activePhotoUri by remember { mutableStateOf<Uri?>(null) }
                var showCollage by remember { mutableStateOf(false) }
                var showTemplates by remember { mutableStateOf(false) }
                var aiPrefillPrompt by remember { mutableStateOf("") }
                var recentDrafts by remember { mutableStateOf(NexoraV9AiConfig.getRecentDrafts(this@NexoraStudioActivity)) }

                // Silently refresh saved session token on startup (keep offline sessions intact)
                LaunchedEffect(Unit) {
                    if (!restoredAttempted) {
                        restoredAttempted = true
                        if (session.hasSavedSession() && !session.isLoggedIn) {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    val savedUid = getSharedPreferences("nexora_v8_session_store", MODE_PRIVATE)
                                        .getString("active_uid", "").orEmpty()
                                    if (savedUid.startsWith("offline_")) {
                                        val savedEmail = getSharedPreferences("nexora_v8_session_store", MODE_PRIVATE)
                                            .getString("active_email", "creator@nexora.local").orEmpty()
                                        session.activateOfflineCreatorSession(savedEmail)
                                    } else {
                                        session.refreshAccessToken()
                                        session.syncProfileAndEntitlements()
                                    }
                                    true
                                }.getOrDefault(false)
                            }
                            isAuthed = ok || session.hasSavedSession()
                        }
                    }
                }

                // Automatic App-Open OTA Update Popup (runs on every fresh launch!)
                StudioAutoUpdatePopup(
                    context = this@NexoraStudioActivity,
                    manualTriggerKey = manualUpdateTrigger
                )

                val videoPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        val uriStr = uri.toString()
                        val label = resolveFriendlyVideoName(this@NexoraStudioActivity, uri)
                        val alreadyInRecents = recentDrafts.any { it.first == uriStr }
                        if (!alreadyInRecents) {
                            // Clear any orphaned draft left over from an older version's Delete action
                            val rawSeg = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
                            listOf(uriStr, label, rawSeg).filter { it.isNotBlank() }.distinct().forEach { key ->
                                runCatching { NexoraProjectPersistence.delete(this@NexoraStudioActivity, key) }
                                runCatching { NexoraExtrasPersistence.delete(this@NexoraStudioActivity, key) }
                            }
                        }
                        NexoraV9AiConfig.saveRecentDraft(this@NexoraStudioActivity, uriStr, label)
                        recentDrafts = NexoraV9AiConfig.getRecentDrafts(this@NexoraStudioActivity)
                        activeVideo = ActiveVideoProject(uri, label)
                    }
                }

                val photoPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        activePhotoUri = uri
                    }
                }

                val currentVideo = activeVideo
                val currentPhoto = activePhotoUri

                // Android hardware/gesture Back returns cleanly to parent/Home instead of exiting the app
                BackHandler(
                    enabled = isAuthed && (
                        currentVideo != null ||
                            showTemplates ||
                            showCollage ||
                            currentPhoto != null ||
                            destination != StudioDestination.HOME
                        )
                ) {
                    when {
                        currentVideo != null -> {
                            activeVideo = null
                            recentDrafts = NexoraV9AiConfig.getRecentDrafts(this@NexoraStudioActivity)
                        }
                        showTemplates -> showTemplates = false
                        showCollage -> showCollage = false
                        currentPhoto != null -> activePhotoUri = null
                        destination != StudioDestination.HOME -> destination = StudioDestination.HOME
                    }
                }

                when {
                    !isAuthed -> {
                        StudioAuthScreen(
                            context = this@NexoraStudioActivity,
                            authRepo = authRepo,
                            session = session,
                            onAuthenticated = { isAuthed = true }
                        )
                    }
                    currentVideo != null -> {
                        NexoraEditorScreen(
                            initialUri = currentVideo.uri,
                            initialLabel = currentVideo.label,
                            initialToolId = "video_edit",
                            onClose = {
                                activeVideo = null
                                recentDrafts = NexoraV9AiConfig.getRecentDrafts(this@NexoraStudioActivity)
                            }
                        )
                    }
                    showTemplates -> {
                        StudioTemplatesScreen(
                            context = this@NexoraStudioActivity,
                            onBack = { showTemplates = false }
                        )
                    }
                    showCollage -> {
                        StudioCollageScreen(
                            context = this@NexoraStudioActivity,
                            onBack = { showCollage = false }
                        )
                    }
                    currentPhoto != null -> {
                        StudioPhotoEditorScreen(
                            context = this@NexoraStudioActivity,
                            imageUri = currentPhoto,
                            onOpenCollage = { showCollage = true },
                            onBack = { activePhotoUri = null }
                        )
                    }
                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(StudioColors.BgObsidian)
                                .statusBarsPadding()
                                .navigationBarsPadding()
                        ) {
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                when (destination) {
                                    StudioDestination.HOME -> StudioHomeScreen(
                                        context = this@NexoraStudioActivity,
                                        friendlyName = session.friendlyName,
                                        planLabel = if (session.isOfflineSession) "Offline Studio" else session.plan.replaceFirstChar { it.uppercase() },
                                        recentDrafts = recentDrafts,
                                        onOpenVideoPicker = { videoPicker.launch(arrayOf("video/*")) },
                                        onOpenPhotoPicker = { photoPicker.launch(arrayOf("image/*")) },
                                        onOpenCollage = { showCollage = true },
                                        onOpenTemplates = { showTemplates = true },
                                        onOpenDraft = { uriStr, label ->
                                            val clean = when {
                                                label.startsWith("video:") -> "Video #${label.removePrefix("video:").takeLast(4)}"
                                                label.startsWith("image:") -> "Photo #${label.removePrefix("image:").takeLast(4)}"
                                                else -> label
                                            }
                                            activeVideo = ActiveVideoProject(Uri.parse(uriStr), clean)
                                        },
                                        onRenameDraft = { uriStr, newLabel ->
                                            NexoraV9AiConfig.saveRecentDraft(this@NexoraStudioActivity, uriStr, newLabel)
                                            recentDrafts = NexoraV9AiConfig.getRecentDrafts(this@NexoraStudioActivity)
                                        },
                                        onDeleteDraft = { uriStr ->
                                            val savedLabel = recentDrafts.firstOrNull { it.first == uriStr }?.second.orEmpty()
                                            val rawSeg = runCatching { Uri.parse(uriStr).lastPathSegment?.substringAfterLast('/').orEmpty() }.getOrDefault("")
                                            NexoraV9AiConfig.deleteRecentDraft(this@NexoraStudioActivity, uriStr)
                                            listOf(uriStr, savedLabel, rawSeg).filter { it.isNotBlank() }.distinct().forEach { key ->
                                                runCatching { NexoraProjectPersistence.delete(this@NexoraStudioActivity, key) }
                                                runCatching { NexoraExtrasPersistence.delete(this@NexoraStudioActivity, key) }
                                            }
                                            recentDrafts = NexoraV9AiConfig.getRecentDrafts(this@NexoraStudioActivity)
                                        },
                                        onNavigate = { target ->
                                            destination = target
                                        }
                                    )
                                    StudioDestination.VOICE -> StudioVoiceScreen(context = this@NexoraStudioActivity)
                                    StudioDestination.AI -> {
                                        StudioAiSushantScreen(
                                            context = this@NexoraStudioActivity,
                                            initialPrompt = aiPrefillPrompt
                                        )
                                        LaunchedEffect(aiPrefillPrompt) {
                                            if (aiPrefillPrompt.isNotEmpty()) aiPrefillPrompt = ""
                                        }
                                    }
                                    StudioDestination.TOOLKIT -> StudioCreatorToolkitScreen(
                                        context = this@NexoraStudioActivity,
                                        onAskAi = { prompt ->
                                            aiPrefillPrompt = prompt
                                            destination = StudioDestination.AI
                                        }
                                    )
                                    StudioDestination.SETTINGS -> StudioSettingsScreen(
                                        context = this@NexoraStudioActivity,
                                        session = session,
                                        onBack = { destination = StudioDestination.HOME },
                                        onCheckUpdateNow = { manualUpdateTrigger++ },
                                        onSignedOut = {
                                            destination = StudioDestination.HOME
                                            isAuthed = false
                                        }
                                    )
                                    StudioDestination.VIDEO -> {
                                        LaunchedEffect(Unit) { videoPicker.launch(arrayOf("video/*")); destination = StudioDestination.HOME }
                                    }
                                    StudioDestination.PHOTO -> {
                                        LaunchedEffect(Unit) { photoPicker.launch(arrayOf("image/*")); destination = StudioDestination.HOME }
                                    }
                                }
                            }

                            StudioBottomNav(
                                current = destination,
                                onSelect = { dest ->
                                    StudioHaptics.tap(this@NexoraStudioActivity)
                                    when (dest) {
                                        StudioDestination.VIDEO -> videoPicker.launch(arrayOf("video/*"))
                                        StudioDestination.PHOTO -> photoPicker.launch(arrayOf("image/*"))
                                        else -> destination = dest
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun resolveFriendlyVideoName(context: android.content.Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)?.trim().orEmpty()
                    if (name.isNotBlank()) return name.substringBeforeLast('.')
                }
            }
        }
    }
    val raw = uri.lastPathSegment?.substringAfterLast('/')?.trim().orEmpty()
    return when {
        raw.startsWith("video:") -> "Video #${raw.removePrefix("video:").takeLast(4)}"
        raw.startsWith("image:") -> "Photo #${raw.removePrefix("image:").takeLast(4)}"
        raw.isBlank() -> "Video Project"
        else -> raw
    }
}

@Composable
private fun StudioBottomNav(
    current: StudioDestination,
    onSelect: (StudioDestination) -> Unit
) {
    val items: List<Triple<StudioDestination, ImageVector, String>> = listOf(
        Triple(StudioDestination.HOME, Icons.Rounded.Home, "Home"),
        Triple(StudioDestination.VIDEO, Icons.Rounded.VideoLibrary, "Video"),
        Triple(StudioDestination.PHOTO, Icons.Rounded.PhotoFilter, "Photo"),
        Triple(StudioDestination.VOICE, Icons.Rounded.GraphicEq, "Voice"),
        Triple(StudioDestination.AI, Icons.Rounded.AutoAwesome, "AI"),
        Triple(StudioDestination.TOOLKIT, Icons.Rounded.DashboardCustomize, "Toolkit")
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .background(StudioColors.SurfaceCard)
            .border(0.5.dp, StudioColors.BorderHairline)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (dest, icon, label) ->
            val active = current == dest
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (active) StudioColors.CyanSoftBg else Color.Transparent)
                    .clickable { onSelect(dest) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) StudioColors.Cyan else StudioColors.TextMuted,
                    modifier = Modifier.size(21.dp)
                )
                Text(
                    text = label,
                    color = if (active) StudioColors.Cyan else StudioColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
