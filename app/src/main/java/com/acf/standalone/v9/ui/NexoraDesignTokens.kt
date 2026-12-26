package com.acf.standalone.v9.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

object NexoraTheme {
    // Core Surfaces (Strict Obsidian / AMOLED Hierarchy)
    val BgObsidian     = Color(0xFF090B10)
    val SurfaceLow     = Color(0xFF10131C)
    val SurfaceCard    = Color(0xFF151924)
    val SurfaceRaised  = Color(0xFF1C2230)

    // Hairline Borders (No Heavy Outlines)
    val BorderHairline = Color(0x1FFFFFFF)
    val BorderStrong   = Color(0x38FFFFFF)

    // Typography Colors
    val TextPrimary    = Color(0xFFF8FAFC)
    val TextSecondary  = Color(0xFF94A3B8)
    val TextMuted      = Color(0xFF64748B)

    // Single Signature Accent + Semantic
    val AccentCyan     = Color(0xFF22D3EE)
    val AccentCyanDim  = Color(0x1F22D3EE)
    val DangerRed      = Color(0xFFEF4444)
    val TrackEffect    = Color(0xFF7C3AED)

    // Consistent Geometry
    val RadiusSm = 8.dp
    val RadiusMd = 12.dp
    val RadiusLg = 16.dp
    val RadiusPill = 999.dp
    val Hairline = 0.75.dp
}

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

@Composable
fun NexoraMaterialTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NexoraDarkColorScheme,
        content = content
    )
}
