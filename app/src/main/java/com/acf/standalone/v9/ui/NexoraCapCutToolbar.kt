package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.theme.StudioColors

enum class CapCutToolbarTab {
    ROOT, VIDEO, AUDIO, TEXT, EFFECTS, EFFECT_SELECTED, OVERLAY, CAPTIONS
}

/**
 * NEXORA AI v11 — Canonical Single-Home Bottom Toolbar.
 * 100% crisp Material Rounded Vector Icons (zero emoji/Unicode glyphs),
 * Option A Matte Obsidian + Crisp Cyan palette, and live StudioHaptics feedback.
 */
@Composable
fun NexoraCapCutToolbar(
    mode: CapCutToolbarTab,
    onBack: () -> Unit,
    onAction: (String) -> Unit
) {
    val context = LocalContext.current
    val bg = StudioColors.BgObsidian
    val scroll = rememberScrollState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .background(bg)
            .border(0.5.dp, StudioColors.BorderHairline)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (mode != CapCutToolbarTab.ROOT) {
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioColors.SurfaceCard)
                    .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(10.dp))
                    .clickable {
                        StudioHaptics.tap(context)
                        onBack()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Back",
                    tint = StudioColors.TextPrimary,
                    modifier = Modifier.size(22.dp)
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
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val items: List<Pair<ImageVector, String>> = when (mode) {
                    // CANONICAL SINGLE-HOME ARCHITECTURE:
                    // Every global add/look/canvas tool lives ONCE in ROOT.
                    // Selecting a clip/layer shows ONLY tools specific to that selected object.
                    CapCutToolbarTab.ROOT -> listOf(
                        Icons.Rounded.ContentCut to "Edit",
                        Icons.Rounded.MusicNote to "Audio",
                        Icons.Rounded.TextFields to "Text",
                        Icons.Rounded.EmojiEmotions to "Stickers",
                        Icons.Rounded.AutoAwesome to "Effects",
                        Icons.Rounded.FilterVintage to "Filters",
                        Icons.Rounded.Tune to "Adjust",
                        Icons.Rounded.Layers to "Overlay",
                        Icons.Rounded.Subtitles to "Captions",
                        Icons.Rounded.AspectRatio to "Ratio",
                        Icons.Rounded.Wallpaper to "Background",
                        Icons.Rounded.BookmarkAdd to "Markers"
                    )
                    CapCutToolbarTab.VIDEO -> listOf(
                        Icons.Rounded.ContentCut to "Split",
                        Icons.Rounded.Straighten to "Trim",
                        Icons.Rounded.DeleteOutline to "Delete",
                        Icons.Rounded.VolumeUp to "Volume",
                        Icons.Rounded.Speed to "Speed",
                        Icons.Rounded.Animation to "Animations",
                        Icons.Rounded.ShowChart to "Graphs",
                        Icons.Rounded.Crop to "Crop",
                        Icons.Rounded.OpenWith to "Transform",
                        Icons.Rounded.Opacity to "Opacity",
                        Icons.Rounded.CenterFocusStrong to "Mask",
                        Icons.Rounded.AutoFixHigh to "Cutout BG",
                        Icons.Rounded.Gradient to "Chroma",
                        Icons.Rounded.ContentCopy to "Duplicate",
                        Icons.Rounded.SwapHoriz to "Replace",
                        Icons.Rounded.PauseCircleOutline to "Freeze",
                        Icons.Rounded.Replay to "Reverse",
                        Icons.Rounded.Vibration to "Stabilize",
                        Icons.Rounded.GraphicEq to "Beats",
                        Icons.Rounded.Audiotrack to "Extract",
                        Icons.Rounded.Equalizer to "Audio fx",
                        Icons.Rounded.LinkOff to "Unlink"
                    )
                    CapCutToolbarTab.AUDIO -> listOf(
                        Icons.Rounded.LibraryMusic to "Sounds",
                        Icons.Rounded.ContentCut to "Split",
                        Icons.Rounded.VolumeUp to "Volume",
                        Icons.Rounded.TrendingUp to "Fade",
                        Icons.Rounded.Speed to "Speed",
                        Icons.Rounded.DeleteOutline to "Delete",
                        Icons.Rounded.ContentCopy to "Duplicate",
                        Icons.Rounded.GraphicEq to "Beats",
                        Icons.Rounded.Equalizer to "Audio fx",
                        Icons.Rounded.ViewAgenda to "Tracks"
                    )
                    CapCutToolbarTab.TEXT -> listOf(
                        Icons.Rounded.Title to "Add text",
                        Icons.Rounded.Edit to "Edit text",
                        Icons.Rounded.FormatColorText to "Style",
                        Icons.Rounded.Animation to "Text Anim",
                        Icons.Rounded.DeleteOutline to "Delete",
                        Icons.Rounded.Brush to "Draw",
                        Icons.Rounded.RecordVoiceOver to "Text to audio",
                        Icons.Rounded.AutoAwesome to "AI Helper"
                    )
                    CapCutToolbarTab.EFFECTS -> listOf(
                        Icons.Rounded.Flare to "Video effects",
                        Icons.Rounded.GridView to "Browse 150 FX"
                    )
                    CapCutToolbarTab.OVERLAY -> listOf(
                        Icons.Rounded.AddPhotoAlternate to "Add overlay",
                        Icons.Rounded.ContentCut to "Split",
                        Icons.Rounded.VolumeUp to "Volume",
                        Icons.Rounded.Opacity to "Opacity",
                        Icons.Rounded.Blender to "Splice",
                        Icons.Rounded.Layers to "Layer",
                        Icons.Rounded.DeleteOutline to "Delete",
                        Icons.Rounded.Animation to "Animations",
                        Icons.Rounded.Crop to "Crop",
                        Icons.Rounded.Speed to "Speed",
                        Icons.Rounded.ContentCopy to "Duplicate",
                        Icons.Rounded.SwapHoriz to "Replace",
                        Icons.Rounded.VerticalAlignBottom to "Maintrack",
                        Icons.Rounded.CenterFocusStrong to "Mask",
                        Icons.Rounded.AutoFixHigh to "Cutout BG",
                        Icons.Rounded.Gradient to "Chroma",
                        Icons.Rounded.PauseCircleOutline to "Freeze",
                        Icons.Rounded.Replay to "Reverse",
                        Icons.Rounded.Vibration to "Stabilize"
                    )
                    CapCutToolbarTab.CAPTIONS -> listOf(
                        Icons.Rounded.Subtitles to "Enter captions",
                        Icons.Rounded.Mic to "Voice Caption",
                        Icons.Rounded.UploadFile to "Import"
                    )
                    CapCutToolbarTab.EFFECT_SELECTED -> listOf(
                        Icons.Rounded.Tune to "Adjust",
                        Icons.Rounded.SwapHoriz to "Replace",
                        Icons.Rounded.Adjust to "Object",
                        Icons.Rounded.ContentCopy to "Duplicate",
                        Icons.Rounded.DeleteOutline to "Delete"
                    )
                }

                items.forEach { (icon, label) ->
                    CapCutToolbarCell(
                        icon = icon,
                        label = label,
                        isDanger = label == "Delete",
                        isAccent = label == "Cutout BG" || label == "AI Helper" || label == "Graphs",
                        onClick = {
                            if (label == "Delete" || label == "Split") StudioHaptics.heavy(context)
                            else StudioHaptics.tap(context)
                            onAction(label)
                        }
                    )
                }
            }

            if (scroll.value > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(18.dp)
                        .fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(bg, Color.Transparent)))
                )
            }
            if (scroll.value < scroll.maxValue) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(18.dp)
                        .fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, bg)))
                )
            }
        }
    }
}

@Composable
private fun CapCutToolbarCell(
    icon: ImageVector,
    label: String,
    isDanger: Boolean = false,
    isAccent: Boolean = false,
    onClick: () -> Unit
) {
    val tint = when {
        isDanger -> Color(0xFFF87171)
        isAccent -> StudioColors.Cyan
        else -> StudioColors.TextPrimary
    }
    Column(
        modifier = Modifier
            .widthIn(min = 58.dp, max = 76.dp)
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            color = if (isDanger) Color(0xFFFCA5A5) else StudioColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
