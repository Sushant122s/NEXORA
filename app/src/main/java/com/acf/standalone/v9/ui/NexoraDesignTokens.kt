package com.acf.standalone.v9.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.v9.engine.NexoraThemeMode

/**
 * Original NEXORA Brand, Visual Design, Spacing, Typography, and Motion Tokens.
 * Product Owner / Creator Credit: Sushant Pandey.
 */
object NexoraBrand {
    const val PRODUCT_NAME = "NEXORA"
    const val CREATOR_CREDIT = "Created by Sushant Pandey"
    const val TAGLINE = "Precision Mobile Video Studio"
}

object NexoraTheme {
    // Core Surfaces (Strict Obsidian / AMOLED Hierarchy)
    val BgObsidian     = Color(0xFF090B10)
    val BgAmoled       = Color(0xFF000000)
    val SurfaceLow     = Color(0xFF10131C)
    val SurfaceCard    = Color(0xFF151924)
    val SurfaceRaised  = Color(0xFF1C2230)

    // Light Studio Surfaces
    val BgLight        = Color(0xFFF8FAFC)
    val SurfaceLight   = Color(0xFFFFFFFF)
    val SurfaceLightHi = Color(0xFFE2E8F0)

    // Hairline Borders (No Heavy Outlines)
    val BorderHairline = Color(0x1FFFFFFF)
    val BorderStrong   = Color(0x38FFFFFF)

    // Typography Colors
    val TextPrimary    = Color(0xFFF8FAFC)
    val TextSecondary  = Color(0xFF94A3B8)
    val TextMuted      = Color(0xFF64748B)
    val TextLightPri   = Color(0xFF0F172A)
    val TextLightSec   = Color(0xFF475569)

    // Signature Accents & Semantics
    val AccentCyan     = Color(0xFF22D3EE)
    val AccentCyanDim  = Color(0x1F22D3EE)
    val AccentViolet   = Color(0xFF7C3AED)
    val SuccessGreen   = Color(0xFF10B981)
    val WarningAmber   = Color(0xFFF59E0B)
    val DangerRed      = Color(0xFFEF4444)
    val TrackEffect    = Color(0xFF7C3AED)

    // Consistent Geometry & Spacing
    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val SpaceXl = 24.dp

    val RadiusSm = 8.dp
    val RadiusMd = 12.dp
    val RadiusLg = 16.dp
    val RadiusPill = 999.dp
    val Hairline = 0.75.dp
    val MinTouchTarget = 48.dp
}

/**
 * Pure-JVM motion duration tokens respecting accessibility/reduced-motion preferences.
 */
object NexoraMotionTokens {
    const val FAST_MS = 120
    const val STANDARD_MS = 220
    const val EMPHASIZED_MS = 320

    fun durationMs(baseMs: Int, reducedMotion: Boolean): Int =
        if (reducedMotion) 0 else baseMs.coerceAtLeast(0)
}

val LocalNexoraReducedMotion = compositionLocalOf { false }
val LocalNexoraThemeMode = compositionLocalOf { NexoraThemeMode.DARK }

private val NexoraDarkColorScheme = darkColorScheme(
    primary = NexoraTheme.AccentCyan,
    onPrimary = Color(0xFF041016),
    secondary = NexoraTheme.TrackEffect,
    onSecondary = NexoraTheme.TextPrimary,
    background = NexoraTheme.BgObsidian,
    onBackground = NexoraTheme.TextPrimary,
    surface = NexoraTheme.SurfaceCard,
    onSurface = NexoraTheme.TextPrimary,
    surfaceVariant = NexoraTheme.SurfaceRaised,
    onSurfaceVariant = NexoraTheme.TextSecondary,
    outline = NexoraTheme.BorderStrong,
    outlineVariant = NexoraTheme.BorderHairline,
    error = NexoraTheme.DangerRed,
    onError = Color.White
)

private val NexoraAmoledColorScheme = NexoraDarkColorScheme.copy(
    background = NexoraTheme.BgAmoled,
    surface = Color(0xFF0C0E14),
    surfaceVariant = Color(0xFF151924)
)

private val NexoraLightColorScheme = lightColorScheme(
    primary = Color(0xFF0891B2),
    onPrimary = Color.White,
    secondary = NexoraTheme.AccentViolet,
    onSecondary = Color.White,
    background = NexoraTheme.BgLight,
    onBackground = NexoraTheme.TextLightPri,
    surface = NexoraTheme.SurfaceLight,
    onSurface = NexoraTheme.TextLightPri,
    surfaceVariant = NexoraTheme.SurfaceLightHi,
    onSurfaceVariant = NexoraTheme.TextLightSec,
    error = NexoraTheme.DangerRed,
    onError = Color.White
)

val NexoraTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun NexoraMaterialTheme(
    themeMode: NexoraThemeMode = NexoraThemeMode.DARK,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        NexoraThemeMode.DARK -> NexoraDarkColorScheme
        NexoraThemeMode.MIDNIGHT -> NexoraAmoledColorScheme
        NexoraThemeMode.LIGHT -> NexoraLightColorScheme
    }
    CompositionLocalProvider(
        LocalNexoraReducedMotion provides reducedMotion,
        LocalNexoraThemeMode provides themeMode
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = NexoraTypography,
            content = content
        )
    }
}
