package com.example.btmouse

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

object BtPalette {
    val Obsidian = Color(0xFF090C12)
    val SurfaceDark = Color(0xFF101621)
    val SurfaceRaised = Color(0xFF161E2E)
    val SurfacePressed = Color(0xFF1E293D)
    val TrackpadBase = Color(0xFF0B0F17)
    val TrackpadDot = Color(0xFF233047)
    val BorderHairline = Color(0xFF232F44)
    val BorderBright = Color(0xFF334563)

    val CyanAccent = Color(0xFF38BDF8)
    val CyanDim = Color(0xFF0C4A6E)
    val CyanGlow = Color(0x4438BDF8)
    val EmeraldLive = Color(0xFF34D399)
    val EmeraldContainer = Color(0xFF064E3B)
    val AmberWarn = Color(0xFFFBBF24)
    val AmberContainer = Color(0xFF451A03)
    val CoralError = Color(0xFFFB7185)
    val CoralContainer = Color(0xFF4C0519)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val BlackoutBg = Color(0xFF000000)
    val BlackoutHint = Color(0xFF2A3445)
}

val SpaceGroteskFont = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

val JetBrainsMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
)

val InterFont = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
)

private val BtDarkColorScheme = darkColorScheme(
    primary = BtPalette.CyanAccent,
    onPrimary = Color(0xFF062030),
    primaryContainer = BtPalette.CyanDim,
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = BtPalette.EmeraldLive,
    onSecondary = Color(0xFF052E16),
    secondaryContainer = BtPalette.EmeraldContainer,
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = BtPalette.AmberWarn,
    onTertiary = Color(0xFF331800),
    tertiaryContainer = BtPalette.AmberContainer,
    onTertiaryContainer = Color(0xFFFEF3C7),
    error = BtPalette.CoralError,
    onError = Color(0xFF3B030F),
    errorContainer = BtPalette.CoralContainer,
    onErrorContainer = Color(0xFFFFE4E6),
    background = BtPalette.Obsidian,
    onBackground = BtPalette.TextPrimary,
    surface = BtPalette.SurfaceDark,
    onSurface = BtPalette.TextPrimary,
    surfaceVariant = BtPalette.SurfaceRaised,
    onSurfaceVariant = BtPalette.TextSecondary,
    outline = BtPalette.BorderBright,
    outlineVariant = BtPalette.BorderHairline,
)

private val BtTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = SpaceGroteskFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.2.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFont,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.5.sp,
    ),
)

private val BtShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BtMouseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BtDarkColorScheme,
        typography = BtTypography,
        shapes = BtShapes,
        content = content,
    )
}
