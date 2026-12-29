package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class CapCutToolbarTab {
    ROOT, VIDEO, AUDIO, TEXT, EFFECTS, EFFECT_SELECTED, OVERLAY, CAPTIONS
}

/**
 * Clean CapCut-exact horizontal bottom toolbar with left Back pill and auto context-switching.
 * Kept in its own file so NexoraEditorScreen stays well under the JVM 64KB bytecode limit.
 */
@Composable
fun NexoraCapCutToolbar(
    mode: CapCutToolbarTab,
    onBack: () -> Unit,
    onAction: (String) -> Unit
) {
    val bg = Color(0xFF0D1017)
    val scroll = rememberScrollState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (mode != CapCutToolbarTab.ROOT) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1A1F2B))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (mode == CapCutToolbarTab.AUDIO || mode == CapCutToolbarTab.OVERLAY) "«" else "<",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(scroll)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
            val items: List<Pair<String, String>> = when (mode) {
                // CANONICAL SINGLE-HOME ARCHITECTURE:
                // Every global add/look/canvas tool lives ONCE in ROOT.
                // Selecting a clip/layer shows ONLY tools specific to that selected object.
                CapCutToolbarTab.ROOT -> listOf(
                    "✂" to "Edit",
                    "♪" to "Audio",
                    "T" to "Text",
                    "☺" to "Stickers",
                    "☆" to "Effects",
                    "◌" to "Filters",
                    "sliders" to "Adjust",
                    "▣" to "Overlay",
                    "▤" to "Captions",
                    "▢" to "Ratio",
                    "▨" to "Background",
                    "⚑" to "Markers"
                )
                CapCutToolbarTab.VIDEO -> listOf(
                    "][" to "Split",
                    "↔" to "Trim",
                    "🗑" to "Delete",
                    "♪" to "Volume",
                    "◎" to "Speed",
                    "▣" to "Animations",
                    "∿" to "Graphs",
                    "⌗" to "Crop",
                    "⊞" to "Transform",
                    "◐" to "Opacity",
                    "◎" to "Mask",
                    "✦" to "Cutout BG",
                    "◧" to "Chroma",
                    "❐" to "Duplicate",
                    "⇄" to "Replace",
                    "❚❚" to "Freeze",
                    "↺" to "Reverse",
                    "⇕" to "Stabilize",
                    "⚑" to "Beats",
                    "♫" to "Extract",
                    "≈" to "Audio fx",
                    "⎌" to "Unlink"
                )
                CapCutToolbarTab.AUDIO -> listOf(
                    "♪" to "Sounds",
                    "][" to "Split",
                    "🔊" to "Volume",
                    "▤" to "Fade",
                    "◎" to "Speed",
                    "🗑" to "Delete",
                    "❐" to "Duplicate",
                    "⚑" to "Beats",
                    "≈" to "Audio fx",
                    "⇕" to "Tracks"
                )
                CapCutToolbarTab.TEXT -> listOf(
                    "A+" to "Add text",
                    "✎" to "Edit text",
                    "Aa" to "Style",
                    "▣" to "Text Anim",
                    "🗑" to "Delete",
                    "✎" to "Draw",
                    "♪" to "Text to audio",
                    "✦" to "AI Helper"
                )
                CapCutToolbarTab.EFFECTS -> listOf(
                    "☆" to "Video effects",
                    "✦" to "Browse 150 FX"
                )
                CapCutToolbarTab.OVERLAY -> listOf(
                    "+" to "Add overlay",
                    "][" to "Split",
                    "♪" to "Volume",
                    "◐" to "Opacity",
                    "⧉" to "Splice",
                    "▤" to "Layer",
                    "🗑" to "Delete",
                    "▣" to "Animations",
                    "⌗" to "Crop",
                    "◎" to "Speed",
                    "❐" to "Duplicate",
                    "⇄" to "Replace",
                    "⇅" to "Maintrack",
                    "◎" to "Mask",
                    "✦" to "Cutout BG",
                    "◧" to "Chroma",
                    "❚❚" to "Freeze",
                    "↺" to "Reverse",
                    "⇕" to "Stabilize"
                )
                CapCutToolbarTab.CAPTIONS -> listOf(
                    "▤" to "Enter captions",
                    "🎤" to "Voice Caption",
                    "⇪" to "Import"
                )
                CapCutToolbarTab.EFFECT_SELECTED -> listOf(
                    "sliders" to "Adjust",
                    "⇄" to "Replace",
                    "◎" to "Object",
                    "❐" to "Duplicate",
                    "🗑" to "Delete"
                )
            }

            items.forEach { (icon, label) ->
                CapCutToolbarCell(
                    icon = if (icon == "sliders") "≡" else icon,
                    label = label,
                    onClick = { onAction(label) }
                )
            }
            }
            if (scroll.value > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(18.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(bg, Color.Transparent)
                            )
                        )
                )
            }
            if (scroll.value < scroll.maxValue) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(18.dp)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, bg)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun CapCutToolbarCell(
    icon: String,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(min = 58.dp, max = 78.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = icon,
            color = Color(0xFFE5E7EB),
            fontSize = 18.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = Color(0xFFCBD5E1),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
