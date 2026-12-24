package com.acf.standalone.v9.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Reusable spring micro-interaction button inspired by Faros 12 Icon Interactions.
 * Supports bounce scale, spin/flip/pop modes, active color morph, and haptic feedback.
 */
enum class NexoraIconMotion {
    BOUNCE,      // Add / Check / Copy / Bookmark
    SPIN_CW,     // Refresh / Redo / Settings
    SPIN_CCW,    // Reverse / Undo
    POP_DELETE,  // Trash lid pop + red tint
    TILT,        // Pin / Beat flag
    PULSE_GLOW   // Play/Pause / Mic / Keyframe
}

@Composable
fun NexoraAnimatedIconButton(
    icon: String,
    activeIcon: String = icon,
    active: Boolean = false,
    motion: NexoraIconMotion = NexoraIconMotion.BOUNCE,
    size: Dp = 36.dp,
    activeBg: Color = Color(0xFF00F0FF),
    idleBg: Color = Color(0xFF1A1F2B),
    activeTint: Color = Color.Black,
    idleTint: Color = Color.White,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var spinAccum by remember { mutableFloatStateOf(0f) }

    val scale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.84f
            active && motion == NexoraIconMotion.BOUNCE -> 1.08f
            active && motion == NexoraIconMotion.PULSE_GLOW -> 1.06f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "iconScale"
    )

    val rotation by animateFloatAsState(
        targetValue = when (motion) {
            NexoraIconMotion.SPIN_CW -> spinAccum
            NexoraIconMotion.SPIN_CCW -> -spinAccum
            NexoraIconMotion.TILT -> if (active) -18f else 0f
            NexoraIconMotion.POP_DELETE -> if (pressed) -14f else 0f
            else -> 0f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "iconRot"
    )

    val bg by animateColorAsState(
        targetValue = when {
            motion == NexoraIconMotion.POP_DELETE && pressed -> Color(0xFF7F1D1D)
            active -> activeBg
            else -> idleBg
        },
        animationSpec = tween(180),
        label = "iconBg"
    )

    val tint by animateColorAsState(
        targetValue = if (active) activeTint else idleTint,
        animationSpec = tween(160),
        label = "iconTint"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = rotation
            }
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (motion == NexoraIconMotion.SPIN_CW || motion == NexoraIconMotion.SPIN_CCW) {
                    spinAccum += 360f
                }
                onClick()
            }
    ) {
        Text(
            text = if (active) activeIcon else icon,
            color = tint,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
