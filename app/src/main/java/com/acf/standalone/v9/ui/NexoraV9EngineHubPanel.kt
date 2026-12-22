package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.NexoraV9AdvancedTimeline
import com.acf.standalone.v9.engine.NexoraV9EffectsStack
import com.acf.standalone.v9.engine.NexoraV9KeyframeGraphEngine
import com.acf.standalone.v9.engine.NexoraV9MaskStack
import com.acf.standalone.v9.engine.NexoraV9MediaLibrary
import com.acf.standalone.v9.engine.NexoraV9ProjectManager
import com.acf.standalone.v9.engine.NexoraV9TransitionManager
import com.acf.standalone.v9.engine.V9AdvMaskType
import com.acf.standalone.v9.engine.V9AdvSpeedCurvePreset
import com.acf.standalone.v9.engine.V9AdvTrackType
import com.acf.standalone.v9.engine.V9AppliedEffect
import com.acf.standalone.v9.engine.V9BasicColorSpec
import com.acf.standalone.v9.engine.V9EffectsCatalog
import com.acf.standalone.v9.engine.V9KfEasing
import com.acf.standalone.v9.engine.V9KfProperty
import com.acf.standalone.v9.engine.V9MaskLayer
import com.acf.standalone.v9.engine.V9MotionPreset
import com.acf.standalone.v9.engine.V9ProjectSourceType
import com.acf.standalone.v9.engine.V9SpeedConfig
import com.acf.standalone.v9.engine.V9TransformState
import com.acf.standalone.v9.engine.V9TransitionPresets
import com.acf.standalone.v9.engine.V9MusicMood
import com.acf.standalone.v9.engine.V9SfxType
import com.acf.standalone.v9.engine.V9TextStyleKind
import com.acf.standalone.v9.engine.V9TextAnimKind
import com.acf.standalone.v9.engine.V9AdvBlendMode
import com.acf.standalone.v9.engine.V9StickerKind

enum class V9EngineHubTab(val label: String) {
    PROJECTS("Projects"),
    MEDIA("Media"),
    TIMELINE("Timeline"),
    MOTION("Motion"),
    SPEED("Speed"),
    KEYFRAMES("Keyframes"),
    MASKS("Masks"),
    FX("FX"),
    TRANSITIONS("Transitions"),
    COLOR("Color"),
    AUDIO_LIB("Audio Lib"),
    TEXT("Text"),
    COMPOSITE("Composite")
}

@Composable
fun NexoraV9EngineHubDrawer(
    accentCyan: Color = Color(0xFF00E5FF),
    surfaceColor: Color = Color(0xFF14151B),
    onToast: (String) -> Unit = {},
    onClose: () -> Unit = {}
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(V9EngineHubTab.PROJECTS) }

    val projectManager = remember { NexoraV9ProjectManager(context) }
    val mediaLibrary = remember { NexoraV9MediaLibrary(context) }
    val advTimeline = remember { NexoraV9AdvancedTimeline() }
    val kfGraph = remember { NexoraV9KeyframeGraphEngine() }
    val maskStack = remember { NexoraV9MaskStack() }
    val fxStack = remember { NexoraV9EffectsStack() }
    val transitionMgr = remember { NexoraV9TransitionManager() }

    var transform by remember { mutableStateOf(V9TransformState()) }
    var speedCfg by remember { mutableStateOf(V9SpeedConfig()) }
    var colorSpec by remember { mutableStateOf(V9BasicColorSpec()) }
    var statusText by remember { mutableStateOf("Ready") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(surfaceColor)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Engine Hub",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                "Close",
                color = accentCyan,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onClose() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            V9EngineHubTab.values().forEach { tab ->
                val selected = tab == activeTab
                Text(
                    tab.label,
                    color = if (selected) Color.Black else Color(0xFFE2E8F0),
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) accentCyan else Color(0xFF232632))
                        .clickable { activeTab = tab }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            when (activeTab) {
                V9EngineHubTab.PROJECTS -> {
                    HubAction("New Project", accentCyan) {
                        val p = projectManager.createProject("Project ${System.currentTimeMillis() % 1000}", V9ProjectSourceType.BLANK)
                        statusText = "Created: ${p.name}"
                        onToast(statusText)
                    }
                    HubAction("Count", accentCyan) {
                        statusText = "Projects: ${projectManager.query().size} | Dupes: ${projectManager.detectDuplicates().size}"
                        onToast(statusText)
                    }
                }
                V9EngineHubTab.MEDIA -> {
                    HubAction("Refresh Library", accentCyan) {
                        val items = mediaLibrary.query()
                        statusText = "Media items: ${items.size}"
                        onToast(statusText)
                    }
                    HubAction("Audit Missing", accentCyan) {
                        val missing = mediaLibrary.auditMissingMedia()
                        statusText = "Missing media: $missing"
                        onToast(statusText)
                    }
                }
                V9EngineHubTab.TIMELINE -> {
                    V9AdvTrackType.values().take(4).forEach { type ->
                        HubAction("+ ${type.name}", accentCyan) {
                            advTimeline.addTrack(type)
                            statusText = "Tracks: ${advTimeline.getTracks().size}"
                            onToast(statusText)
                        }
                    }
                    HubAction("Marker", accentCyan) {
                        advTimeline.addMarker(label = "Beat")
                        statusText = "Markers: ${advTimeline.getMarkers().size}"
                        onToast(statusText)
                    }
                }
                V9EngineHubTab.MOTION -> {
                    V9MotionPreset.values().take(6).forEach { preset ->
                        HubAction(preset.label, accentCyan) {
                            transform = transform.copy(motionPreset = preset)
                            statusText = "Motion: ${preset.label}"
                            onToast(statusText)
                        }
                    }
                }
                V9EngineHubTab.SPEED -> {
                    V9AdvSpeedCurvePreset.values().take(6).forEach { preset ->
                        HubAction(preset.label, accentCyan) {
                            speedCfg = speedCfg.copy(
                                useCurve = preset != V9AdvSpeedCurvePreset.CUSTOM,
                                curvePreset = preset,
                                curvePoints = V9SpeedConfig.presetPoints(preset)
                            )
                            statusText = "Speed Curve: ${preset.label}"
                            onToast(statusText)
                        }
                    }
                }
                V9EngineHubTab.KEYFRAMES -> {
                    HubAction("Add Scale Ease", accentCyan) {
                        kfGraph.addOrUpdate(V9KfProperty.SCALE_X, 500L, 1.25f, V9KfEasing.EASE_IN_OUT)
                        statusText = "Scale KF: ${kfGraph.getKeyframes(V9KfProperty.SCALE_X).size}"
                        onToast(statusText)
                    }
                    HubAction("Add Opacity", accentCyan) {
                        kfGraph.addOrUpdate(V9KfProperty.OPACITY, 500L, 0.8f, V9KfEasing.EASE_OUT)
                        statusText = "Opacity KF: ${kfGraph.getKeyframes(V9KfProperty.OPACITY).size}"
                        onToast(statusText)
                    }
                }
                V9EngineHubTab.MASKS -> {
                    V9AdvMaskType.values().take(6).forEach { maskType ->
                        HubAction(maskType.name, accentCyan) {
                            maskStack.addMask(V9MaskLayer(type = maskType))
                            statusText = "Masks: ${maskStack.getAll().size} (${maskType.name})"
                            onToast(statusText)
                        }
                    }
                }
                V9EngineHubTab.FX -> {
                    V9EffectsCatalog.ALL.take(6).forEach { fx ->
                        HubAction(fx.label, accentCyan) {
                            fxStack.add(V9AppliedEffect(effectId = fx.id, label = fx.label))
                            statusText = "FX Stack: ${fxStack.getAll().size} (+${fx.label})"
                            onToast(statusText)
                        }
                    }
                }
                V9EngineHubTab.TRANSITIONS -> {
                    V9TransitionPresets.ALL.take(6).forEach { tr ->
                        HubAction(tr.label, accentCyan) {
                            transitionMgr.setForCut("cut_0", tr)
                            statusText = "Transition: ${tr.label} (${tr.durationMs}ms)"
                            onToast(statusText)
                        }
                    }
                }
                V9EngineHubTab.AUDIO_LIB -> {
                    V9MusicMood.values().take(4).forEach { mood ->
                        HubAction(mood.name, accentCyan) {
                            statusText = "Music mood: ${mood.name}"
                            onToast(statusText)
                        }
                    }
                    V9SfxType.values().take(4).forEach { sfx ->
                        HubAction("SFX:${sfx.name}", accentCyan) {
                            statusText = "SFX selected: ${sfx.name}"
                            onToast(statusText)
                        }
                    }
                }
                V9EngineHubTab.TEXT -> {
                    V9TextStyleKind.values().take(4).forEach { style ->
                        HubAction(style.name, accentCyan) {
                            statusText = "Text style: ${style.name}"
                            onToast(statusText)
                        }
                    }
                    V9TextAnimKind.values().take(4).forEach { anim ->
                        HubAction("Anim:${anim.name}", accentCyan) {
                            statusText = "Text anim: ${anim.name}"
                            onToast(statusText)
                        }
                    }
                }
                V9EngineHubTab.COMPOSITE -> {
                    V9AdvBlendMode.values().take(4).forEach { mode ->
                        HubAction(mode.name, accentCyan) {
                            statusText = "Blend: ${mode.name}"
                            onToast(statusText)
                        }
                    }
                    V9StickerKind.values().take(4).forEach { kind ->
                        HubAction("Sticker:${kind.name}", accentCyan) {
                            statusText = "Sticker kind: ${kind.name}"
                            onToast(statusText)
                        }
                    }
                }
                V9EngineHubTab.COLOR -> {
                    HubAction("Reset", accentCyan) {
                        colorSpec = V9BasicColorSpec()
                        statusText = "Color reset"
                        onToast(statusText)
                    }
                    HubAction("Contrast+", accentCyan) {
                        colorSpec = colorSpec.copy(contrast = (colorSpec.contrast + 0.1f).coerceAtMost(2f)).sanitized()
                        statusText = "Contrast: ${String.format("%.1f", colorSpec.contrast)}"
                        onToast(statusText)
                    }
                    HubAction("Warm+", accentCyan) {
                        colorSpec = colorSpec.copy(temperature = (colorSpec.temperature + 0.1f).coerceAtMost(1f)).sanitized()
                        statusText = "Temp: ${String.format("%.1f", colorSpec.temperature)}"
                        onToast(statusText)
                    }
                }
            }
        }

        Text(
            statusText,
            color = Color(0xFF94A3B8),
            fontSize = 10.sp
        )
    }
}

@Composable
private fun HubAction(label: String, accentCyan: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF232632))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}
