package com.example.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = TealBright,
    onPrimary = Color(0xFF042226),
    primaryContainer = TealContainerDark,
    onPrimaryContainer = Color(0xFFBDF3F8),
    secondary = StudioCyanAccent,
    onSecondary = Color(0xFF051D29),
    secondaryContainer = Color(0xFF12374A),
    onSecondaryContainer = Color(0xFFC9EDFF),
    tertiary = GoldPremium,
    onTertiary = Color(0xFF281800),
    background = DeepOceanBg,
    onBackground = ChalkWhite,
    surface = DeepOceanSurface,
    onSurface = ChalkWhite,
    surfaceVariant = DeepOceanContainer,
    onSurfaceVariant = Color(0xFFA9C2D1),
    outline = DeepOceanOutline,
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainerLight,
    onPrimaryContainer = Color(0xFF05383E),
    secondary = Color(0xFF0E7490),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = GoldPremium,
    onTertiary = Color(0xFF3A2300),
    background = LightBlueCanvasBg,
    onBackground = InkBlack,
    surface = PureWhiteCard,
    onSurface = InkBlack,
    surfaceVariant = SoftBlueSurfaceVar,
    onSurfaceVariant = Color(0xFF476478),
    outline = SoftBlueOutline,
)

@Composable
fun PanDrawTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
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
        content = content
    )
}
