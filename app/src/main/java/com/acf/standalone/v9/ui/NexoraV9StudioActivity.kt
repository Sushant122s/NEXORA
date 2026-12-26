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
            NexoraMaterialTheme {
                var workspace by remember { mutableStateOf<ActiveWorkspace?>(null) }

                val current = workspace
                if (current == null) {
                    NexoraV9HomeHub(
                        onBack = { finish() },
                        onOpenWorkspace = { uri, toolId, label ->
                            workspace = ActiveWorkspace(uri, toolId, label)
                        }
                    )
                } else {
                    NexoraEditorScreen(
                        initialUri = current.uri,
                        initialLabel = current.label,
                        initialToolId = current.toolId,
                        onClose = { workspace = null }
                    )
                }
            }
        }
    }
}
