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
                CapCutToolbarTab.ROOT -> listOf(
                    "✂" to "Edit",
                    "♪" to "Audio",
                    "T" to "Text",
                    "☆" to "Effects",
                    "▣" to "Overlay",
                    "▤" to "Captions",
                    "◌" to "Filters",
                    "sliders" to "Adjust",
                    "☺" to "Stickers",
                    "✦" to "Transcript",
                    "▢" to "Ratio",
                    "▨" to "Background"
                )
                CapCutToolbarTab.VIDEO -> listOf(
                    "][" to "Split",
                    "♪" to "Volume",
                    "▣" to "Animations",
                    "☆" to "Effects",
                    "🗑" to "Delete",
                    "◎" to "Speed",
                    "⚑" to "Beats",
                    "⌗" to "Crop",
                    "❐" to "Duplicate",
                    "⇄" to "Replace",
                    "⇅" to "Maintrack",
                    "⧉" to "Overlay",
                    "sliders" to "Adjust",
                    "◌" to "Filters",
                    "HD" to "Video quality",
                    "✦" to "Remove BG",
                    "◐" to "Opacity",
                    "⊞" to "Transform",
                    "⇕" to "Stabilize",
                    "♫" to "Extract",
                    "∿" to "Reduce noise",
                    "◉" to "Isolate voice",
                    "≈" to "Audio fx",
                    "◎" to "Enhance voice",
                    "❚❚" to "Freeze",
                    "↺" to "Reverse",
                    "◎" to "Mask",
                    "⎌" to "Unlink",
                    "▤" to "Transcript"
                )
                CapCutToolbarTab.AUDIO -> listOf(
                    "♪" to "Sounds",
                    "][" to "Split",
                    "🔊" to "Volume",
                    "▤" to "Fade",
                    "🗑" to "Delete",
                    "≈" to "Audio fx",
                    "❐" to "Duplicate",
                    "⚑" to "Beats",
                    "◎" to "Speed",
                    "∿" to "Reduce noise",
                    "⇕" to "Tracks"
                )
                CapCutToolbarTab.TEXT -> listOf(
                    "A+" to "Add text",
                    "CC" to "Auto Captions",
                    "☺" to "Stickers",
                    "✎" to "Draw",
                    "▤" to "Text template",
                    "♪" to "Text to audio",
                    "♪" to "Auto lyrics",
                    "✦" to "AI writer"
                )
                CapCutToolbarTab.EFFECTS -> listOf(
                    "▣" to "Video effects",
                    "☺" to "Body effects",
                    "◇" to "Photo effects",
                    "✦" to "AI effects"
                )
                CapCutToolbarTab.OVERLAY -> listOf(
                    "+" to "Add overlay",
                    "][" to "Split",
                    "♪" to "Volume",
                    "⧉" to "Splice",
                    "🗑" to "Delete",
                    "▣" to "Animations",
                    "☆" to "Effects",
                    "◎" to "Speed",
                    "⚑" to "Beats",
                    "⌗" to "Crop",
                    "❐" to "Duplicate",
                    "⇄" to "Replace",
                    "sliders" to "Adjust",
                    "◌" to "Filters",
                    "HD" to "Video quality",
                    "◐" to "Opacity",
                    "⇕" to "Stabilize",
                    "❚❚" to "Freeze",
                    "↺" to "Reverse",
                    "◎" to "Mask"
                )
                CapCutToolbarTab.CAPTIONS -> listOf(
                    "▤" to "Enter captions",
                    "CC" to "Auto Captions",
                    "▣" to "Caption tmpl",
                    "♪" to "Auto lyrics",
                    "☺" to "AI emojis",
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
