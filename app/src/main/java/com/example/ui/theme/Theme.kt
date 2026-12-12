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
    primary = CobaltBright,
    onPrimary = Color(0xFF0B193D),
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = TerracottaBright,
    onSecondary = Color(0xFF331009),
    secondaryContainer = TerracottaContainerDark,
    onSecondaryContainer = Color(0xFFFFDAD2),
    tertiary = Color(0xFF3DD6A3),
    onTertiary = Color(0xFF06291D),
    background = ObsidianBg,
    onBackground = ChalkWhite,
    surface = ObsidianSurface,
    onSurface = ChalkWhite,
    surfaceVariant = ObsidianContainer,
    onSurfaceVariant = SubtleGraphite,
    outline = ObsidianOutline,
    outlineVariant = Color(0xFF252B37),
    error = Color(0xFFFF7A66),
    onError = Color(0xFF330C06),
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
    content: @Composable () -> Unit,
) {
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
            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AtelierTypography,
        shapes = AtelierShapes,
        content = content
    )
}
