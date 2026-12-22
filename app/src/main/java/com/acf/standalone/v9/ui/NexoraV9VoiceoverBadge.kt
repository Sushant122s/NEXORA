package com.acf.standalone.v9.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val NEXORA_EXTENDED_STICKERS = listOf(
    "🔥", "✨", "❤️", "😂", "🎉", "💯",
    "🚀", "⭐", "💥", "⚡", "👑", "🎬",
    "🎵", "🎶", "🎧", "📸", "💎", "🌈",
    "🦋", "😎", "🤩", "👏", "🙌", "💪",
    "📍", "⏰", "🔔", "💬", "➡️", "⬆️",
    "✅", "❌", "⚠️", "🆕", "🔴", "🌟"
)

@Composable
fun NexoraRecVoBadge(isRecording: Boolean, modifier: Modifier = Modifier) {
    if (!isRecording) return
    val pulse = rememberInfiniteTransition(label = "rec_vo_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rec_vo_dot"
    )
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xCC1A080C))
            .border(1.dp, Color(0xFFFF3B5C), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(Color(0xFFFF3B5C))
        )
        Text("REC VO", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}
