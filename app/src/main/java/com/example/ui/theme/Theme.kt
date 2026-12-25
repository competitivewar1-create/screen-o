package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.example.model.CustomThemeConfig

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFE8723C),
    onPrimary = Color(0xFF130B07),
    primaryContainer = Color(0xFF2B1A12),
    onPrimaryContainer = Color(0xFFF5C1A5),
    secondary = Color(0xFF4AB785),
    onSecondary = Color(0xFF081F15),
    secondaryContainer = Color(0xFF14271F),
    onSecondaryContainer = Color(0xFFA7E3C6),
    tertiary = Color(0xFF9F988C),
    onTertiary = Color(0xFF0D0D0C),
    tertiaryContainer = Color(0xFF211F1C),
    onTertiaryContainer = Color(0xFFF5EFE4),
    background = Color(0xFF0D0D0C),
    onBackground = Color(0xFFF5EFE4),
    surface = Color(0xFF0D0D0C),
    onSurface = Color(0xFFF5EFE4),
    surfaceVariant = Color(0xFF161513),
    onSurfaceVariant = Color(0xFF9F988C),
    surfaceContainerLowest = Color(0xFF0D0D0C),
    surfaceContainerLow = Color(0xFF161513),
    surfaceContainer = Color(0xFF161513),
    surfaceContainerHigh = Color(0xFF211F1C),
    surfaceContainerHighest = Color(0xFF211F1C),
    outline = Color(0xFF2A2723),
    outlineVariant = Color(0xFF2A2723),
    error = Color(0xFFE3645B),
    onError = Color(0xFF2B0B09),
    errorContainer = Color(0xFF2D1614),
    onErrorContainer = Color(0xFFF5B5B0),
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = Color(0xFF0F2B7A),
    secondary = TerracottaSecondary,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainerLight,
    onSecondaryContainer = Color(0xFF5A1C10),
    tertiary = StudioSage,
    onTertiary = Color.White,
    background = SandstoneBg,
    onBackground = InkBlack,
    surface = RagPaperCard,
    onSurface = InkBlack,
    surfaceVariant = StoneSurfaceVar,
    onSurfaceVariant = SubtleCharcoal,
    outline = StoneOutline,
    outlineVariant = Color(0xFFE4DFD3),
    error = StudioCoral,
    onError = Color.White,
)

@Composable
fun AtelierTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    customTheme: CustomThemeConfig? = null,
    designStyleId: String = "cobalt",
    content: @Composable () -> Unit,
) {
    val style = com.example.ui.ssc.naya.NayaDesignStyle.fromId(designStyleId)
    val colorScheme =
        when {
            customTheme != null && customTheme.enabled -> {
                val primary = Color(customTheme.primaryArgb)
                val bg = Color(customTheme.backgroundArgb)
                val surf = Color(customTheme.surfaceArgb)
                val onPri = if (primary.luminance() > 0.52f) InkBlack else Color.White
                if (customTheme.isDark) {
                    darkColorScheme(
                        primary = primary,
                        onPrimary = onPri,
                        primaryContainer = primary.copy(alpha = 0.25f),
                        onPrimaryContainer = ChalkWhite,
                        secondary = TerracottaBright,
                        onSecondary = Color(0xFF331009),
                        background = bg,
                        onBackground = ChalkWhite,
                        surface = surf,
                        onSurface = ChalkWhite,
                        surfaceVariant = ObsidianContainer,
                        onSurfaceVariant = SubtleGraphite,
                        outline = primary.copy(alpha = 0.45f),
                    )
                } else {
                    lightColorScheme(
                        primary = primary,
                        onPrimary = onPri,
                        primaryContainer = primary.copy(alpha = 0.14f),
                        onPrimaryContainer = InkBlack,
                        secondary = TerracottaSecondary,
                        onSecondary = Color.White,
                        background = bg,
                        onBackground = InkBlack,
                        surface = surf,
                        onSurface = InkBlack,
                        surfaceVariant = StoneSurfaceVar,
                        onSurfaceVariant = SubtleCharcoal,
                        outline = primary.copy(alpha = 0.35f),
                    )
                }
            }
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            else -> com.example.ui.ssc.naya.nayaColorSchemeFor(style, darkTheme)
        }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AtelierTypography,
        shapes = AtelierShapes,
        content = content
    )
}
