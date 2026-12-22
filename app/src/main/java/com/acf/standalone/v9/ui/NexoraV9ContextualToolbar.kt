package com.acf.standalone.v9.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class NexoraToolbarContext {
    ROOT,
    CLIP,
    OVERLAY,
    EFFECT,
    AUDIO
}

data class NexoraToolbarItem(
    val id: String,
    val icon: String,
    val label: String,
    val destructive: Boolean = false
)

object NexoraContextualMenus {
    fun itemsFor(context: NexoraToolbarContext): List<NexoraToolbarItem> = when (context) {
        NexoraToolbarContext.ROOT -> listOf(
            NexoraToolbarItem("edit", "✂", "Edit"),
            NexoraToolbarItem("audio", "♪", "Audio"),
            NexoraToolbarItem("text", "T", "Text"),
            NexoraToolbarItem("effects", "✦", "Effects"),
            NexoraToolbarItem("overlay", "⧉", "Overlay"),
            NexoraToolbarItem("captions", "CC", "Captions"),
            NexoraToolbarItem("filters", "◈", "Filters"),
            NexoraToolbarItem("adjust", "◐", "Adjust"),
            NexoraToolbarItem("stickers", "☺", "Stickers"),
            NexoraToolbarItem("ratio", "▭", "Ratio"),
            NexoraToolbarItem("bg", "◫", "Canvas")
        )
        NexoraToolbarContext.CLIP -> listOf(
            NexoraToolbarItem("split", "✂", "Split"),
            NexoraToolbarItem("speed", "◷", "Speed"),
            NexoraToolbarItem("volume", "♪", "Volume"),
            NexoraToolbarItem("animation", "◈", "Anim"),
            NexoraToolbarItem("effects", "✦", "Effects"),
            NexoraToolbarItem("adjust", "◐", "Adjust"),
            NexoraToolbarItem("crop", "◰", "Transform"),
            NexoraToolbarItem("mask", "◑", "Mask"),
            NexoraToolbarItem("duplicate", "⎘", "Duplicate"),
            NexoraToolbarItem("freeze", "❄", "Freeze"),
            NexoraToolbarItem("reverse", "⇄", "Reverse"),
            NexoraToolbarItem("delete", "✕", "Delete", destructive = true)
        )
        NexoraToolbarContext.OVERLAY -> listOf(
            NexoraToolbarItem("overlay_add", "+", "Add"),
            NexoraToolbarItem("split", "✂", "Split"),
            NexoraToolbarItem("splice", "◫", "Blend"),
            NexoraToolbarItem("volume", "♪", "Volume"),
            NexoraToolbarItem("animation", "◈", "Anim"),
            NexoraToolbarItem("crop", "◰", "Transform"),
            NexoraToolbarItem("mask", "◑", "Mask"),
            NexoraToolbarItem("duplicate", "⎘", "Duplicate"),
            NexoraToolbarItem("delete", "✕", "Delete", destructive = true)
        )
        NexoraToolbarContext.EFFECT -> listOf(
            NexoraToolbarItem("fx_adjust", "◐", "Adjust"),
            NexoraToolbarItem("fx_replace", "⇄", "Replace"),
            NexoraToolbarItem("fx_duplicate", "⎘", "Duplicate"),
            NexoraToolbarItem("fx_delete", "✕", "Delete", destructive = true)
        )
        NexoraToolbarContext.AUDIO -> listOf(
            NexoraToolbarItem("audio_extract", "⤓", "Extract"),
            NexoraToolbarItem("audio_sounds", "♪", "Sounds"),
            NexoraToolbarItem("audio_fx", "✦", "Voice FX"),
            NexoraToolbarItem("audio_volume", "🔊", "Volume"),
            NexoraToolbarItem("audio_fade", "◢", "Fade"),
            NexoraToolbarItem("audio_beats", "◆", "Beats"),
            NexoraToolbarItem("audio_delete", "✕", "Delete", destructive = true)
        )
    }
}

@Composable
fun NexoraContextualToolbar(
    context: NexoraToolbarContext,
    activeItemId: String? = null,
    bgDark: Color = Color(0xFF0A0A0D),
    accentCyan: Color = Color(0xFF00E5FF),
    onBack: () -> Unit,
    onAction: (String) -> Unit
) {
    val items = NexoraContextualMenus.itemsFor(context)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .background(bgDark)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (context != NexoraToolbarContext.ROOT) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .fillMaxHeight()
                    .padding(vertical = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF1C1E26))
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Text("‹", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(6.dp))
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items.forEach { item ->
                val isSelected = item.id == activeItemId
                val tint = when {
                    item.destructive -> Color(0xFFEF4444)
                    isSelected -> accentCyan
                    else -> Color(0xFFE2E8F0)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) Color(0xFF1A2229) else Color.Transparent)
                        .clickable { onAction(item.id) }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(item.icon, color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(item.label, color = tint, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
