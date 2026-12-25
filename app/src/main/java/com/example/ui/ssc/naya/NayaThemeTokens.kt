package com.example.ui.ssc.naya

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AtelierShapes
import com.example.ui.theme.AtelierTypography

/**
 * Separate visual token layer for the new Saffron Editorial dark interface.
 * Intentionally independent of the legacy UI theme colors and cards.
 */
object NayaTokens {
    val Bg = Color(0xFF0D0D0C)          // Matte obsidian charcoal
    val Surface = Color(0xFF161513)     // Subtle elevated editorial surface
    val SurfacePressed = Color(0xFF211F1C)
    val Hairline = Color(0xFF2A2723)    // Ultra-thin structural rule
    val Ink = Color(0xFFF5EFE4)         // Warm ivory primary text
    val InkMuted = Color(0xFF9F988C)    // Quiet stone secondary text
    val InkFaint = Color(0xFF6E685E)    // Subtle metadata
    val Saffron = Color(0xFFE8723C)     // Single primary accent
    val SaffronInk = Color(0xFF130B07)  // High-contrast ink on saffron CTA
    val SaffronTint = Color(0xFF2B1A12) // Quiet warm charcoal container
    val SaffronSoft = Color(0xFFF5C1A5) // Readable ink on SaffronTint
    val Sage = Color(0xFF4AB785)        // Calm success / synced dot
    val SageTint = Color(0xFF14271F)
    val SageSoft = Color(0xFFA7E3C6)
    val Danger = Color(0xFFE3645B)      // Quiet error / wrong indicator
    val DangerTint = Color(0xFF2D1614)
    val DangerSoft = Color(0xFFF5B5B0)
}

val NayaColorScheme = darkColorScheme(
    primary = NayaTokens.Saffron,
    onPrimary = NayaTokens.SaffronInk,
    primaryContainer = NayaTokens.SaffronTint,
    onPrimaryContainer = NayaTokens.SaffronSoft,
    secondary = NayaTokens.Sage,
    onSecondary = Color(0xFF081F15),
    secondaryContainer = NayaTokens.SageTint,
    onSecondaryContainer = NayaTokens.SageSoft,
    tertiary = NayaTokens.InkMuted,
    onTertiary = NayaTokens.Bg,
    tertiaryContainer = NayaTokens.SurfacePressed,
    onTertiaryContainer = NayaTokens.Ink,
    background = NayaTokens.Bg,
    onBackground = NayaTokens.Ink,
    surface = NayaTokens.Bg,
    onSurface = NayaTokens.Ink,
    surfaceVariant = NayaTokens.Surface,
    onSurfaceVariant = NayaTokens.InkMuted,
    surfaceContainerLowest = NayaTokens.Bg,
    surfaceContainerLow = NayaTokens.Surface,
    surfaceContainer = NayaTokens.Surface,
    surfaceContainerHigh = NayaTokens.SurfacePressed,
    surfaceContainerHighest = NayaTokens.SurfacePressed,
    outline = NayaTokens.Hairline,
    outlineVariant = NayaTokens.Hairline,
    error = NayaTokens.Danger,
    onError = Color(0xFF2B0B09),
    errorContainer = NayaTokens.DangerTint,
    onErrorContainer = NayaTokens.DangerSoft,
)

@Composable
fun NayaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NayaColorScheme,
        typography = AtelierTypography,
        shapes = AtelierShapes,
        content = content,
    )
}
