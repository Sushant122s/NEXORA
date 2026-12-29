package com.acf.standalone.studio.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * NEXORA AI v11 Design System — Option A: Matte Obsidian + Crisp Cyan.
 * Single source of truth for colors, surfaces, hairlines, and typography.
 */
object StudioColors {
    val BgObsidian = Color(0xFF090C11)
    val SurfaceCard = Color(0xFF121721)
    val SurfaceElevated = Color(0xFF18202E)
    val SurfacePressed = Color(0xFF1F293B)
    val BorderHairline = Color(0xFF232C3D)
    val BorderActive = Color(0xFF22D3EE)

    val Cyan = Color(0xFF22D3EE)
    val CyanDeep = Color(0xFF0891B2)
    val CyanSoftBg = Color(0xFF0F2A33)
    val Violet = Color(0xFF8B5CF6)
    val Emerald = Color(0xFF10B981)
    val Amber = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val NexoraDarkScheme = darkColorScheme(
    primary = StudioColors.Cyan,
    onPrimary = Color(0xFF041016),
    primaryContainer = StudioColors.CyanSoftBg,
    onPrimaryContainer = StudioColors.Cyan,
    secondary = StudioColors.Violet,
    onSecondary = Color.White,
    tertiary = StudioColors.Emerald,
    background = StudioColors.BgObsidian,
    onBackground = StudioColors.TextPrimary,
    surface = StudioColors.SurfaceCard,
    onSurface = StudioColors.TextPrimary,
    surfaceVariant = StudioColors.SurfaceElevated,
    onSurfaceVariant = StudioColors.TextSecondary,
    outline = StudioColors.BorderHairline,
    error = StudioColors.Danger,
    onError = Color.White
)

private val NexoraTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
        color = StudioColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = StudioColors.TextPrimary
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = StudioColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal,
        color = StudioColors.TextSecondary
    ),
    bodySmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Normal,
        color = StudioColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.2.sp,
        color = StudioColors.TextPrimary
    ),
    labelSmall = TextStyle(
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
        color = StudioColors.TextMuted
    )
)

@Composable
fun NexoraStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NexoraDarkScheme,
        typography = NexoraTypography,
        content = content
    )
}
