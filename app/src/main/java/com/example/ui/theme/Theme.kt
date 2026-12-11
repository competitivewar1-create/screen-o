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
    primary = VioletBright,
    onPrimary = Color(0xFF1A1433),
    primaryContainer = VioletContainerDark,
    onPrimaryContainer = Color(0xFFE8E2FF),
    secondary = Color(0xFF8C94B8),
    onSecondary = Color(0xFF141726),
    secondaryContainer = Color(0xFF2B2D3C),
    onSecondaryContainer = Color(0xFFDDE1F2),
    tertiary = StudioAmber,
    onTertiary = Color(0xFF281800),
    background = GraphiteBg,
    onBackground = ChalkWhite,
    surface = GraphiteSurface,
    onSurface = ChalkWhite,
    surfaceVariant = GraphiteContainer,
    onSurfaceVariant = SubtleGraphite,
    outline = GraphiteOutline,
    outlineVariant = Color(0xFF2D2C36),
    error = Color(0xFFF27D68),
    onError = Color(0xFF2D0D08),
)

private val LightColorScheme = lightColorScheme(
    primary = VioletPrimary,
    onPrimary = Color.White,
    primaryContainer = VioletContainerLight,
    onPrimaryContainer = Color(0xFF2E2266),
    secondary = Color(0xFF5D5A72),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE9E7F0),
    onSecondaryContainer = Color(0xFF242230),
    tertiary = StudioAmber,
    onTertiary = Color.White,
    background = WarmWhiteBg,
    onBackground = InkBlack,
    surface = PureWhiteCard,
    onSurface = InkBlack,
    surfaceVariant = SoftGreySurfaceVar,
    onSurfaceVariant = SubtleCharcoal,
    outline = SoftGreyOutline,
    outlineVariant = Color(0xFFECEAEF),
    error = StudioCoral,
    onError = Color.White,
)

@Composable
fun PanDrawTheme(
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
                        secondary = primary,
                        onSecondary = onPri,
                        background = bg,
                        onBackground = ChalkWhite,
                        surface = surf,
                        onSurface = ChalkWhite,
                        surfaceVariant = GraphiteContainer,
                        onSurfaceVariant = SubtleGraphite,
                        outline = primary.copy(alpha = 0.45f),
                    )
                } else {
                    lightColorScheme(
                        primary = primary,
                        onPrimary = onPri,
                        primaryContainer = primary.copy(alpha = 0.16f),
                        onPrimaryContainer = InkBlack,
                        secondary = primary,
                        onSecondary = onPri,
                        background = bg,
                        onBackground = InkBlack,
                        surface = surf,
                        onSurface = InkBlack,
                        surfaceVariant = SoftGreySurfaceVar,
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
        typography = PanDrawTypography,
        shapes = ScreenInkShapes,
        content = content
    )
}
