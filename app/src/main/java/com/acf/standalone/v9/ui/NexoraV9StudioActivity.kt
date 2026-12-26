package com.acf.standalone.v9.ui

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.*

private data class ActiveWorkspace(val uri: Uri, val toolId: String, val label: String)

class NexoraV9StudioActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.acf.standalone.v9.engine.NexoraCrashReporter.install(this)
        setContent {
            var appPrefs by remember { mutableStateOf(com.acf.standalone.v9.engine.NexoraV9AppSettings.load(this)) }
            NexoraMaterialTheme(
                themeMode = appPrefs.themeMode,
                reducedMotion = appPrefs.reducedMotion
            ) {
                var workspace by remember { mutableStateOf<ActiveWorkspace?>(null) }

                val current = workspace
                if (current == null) {
                    NexoraV9HomeHub(
                        onBack = { finish() },
                        onOpenWorkspace = { uri, toolId, label ->
                            val mime = runCatching { contentResolver.getType(uri) }.getOrNull()
                            com.acf.standalone.v9.engine.NexoraBugDetector.crumb(
                                "STUDIO:open tool=$toolId ${NexoraMediaSourceRouter.safeUriBreadcrumb(uri, mime)}"
                            )
                            workspace = ActiveWorkspace(uri, toolId, label)
                        },
                        onPrefsChanged = { updated -> appPrefs = updated }
                    )
                } else {
                    NexoraEditorScreen(
                        initialUri = current.uri,
                        initialLabel = current.label,
                        initialToolId = current.toolId,
                        onClose = {
                            com.acf.standalone.v9.engine.NexoraBugDetector.crumb("STUDIO:close tool=${current.toolId}")
                            workspace = null
                        }
                    )
                }
            }
        }
    }
}
