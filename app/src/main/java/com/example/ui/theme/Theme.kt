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
    primary = StudioVermilionLight,
    onPrimary = Color(0xFF1F0600),
    primaryContainer = StudioVermilionContainerDark,
    onPrimaryContainer = Color(0xFFFFDAD1),
    secondary = StudioCyanAccent,
    onSecondary = Color(0xFF051D29),
    secondaryContainer = Color(0xFF123244),
    onSecondaryContainer = Color(0xFFC9EDFF),
    background = ObsidianTable,
    onBackground = ChalkWhite,
    surface = ObsidianSurface,
    onSurface = ChalkWhite,
    surfaceVariant = ObsidianContainer,
    onSurfaceVariant = Color(0xFFA8B3C7),
    outline = ObsidianOutline,
)

private val LightColorScheme = lightColorScheme(
    primary = StudioVermilion,
    onPrimary = Color.White,
    primaryContainer = StudioVermilionContainerLight,
    onPrimaryContainer = Color(0xFF3E0900),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    background = WarmPaper,
    onBackground = InkBlack,
    surface = WarmPaperSurface,
    onSurface = InkBlack,
    surfaceVariant = WarmPaperContainer,
    onSurfaceVariant = Color(0xFF4F5666),
    outline = WarmPaperOutline,
)

@Composable
fun PanDrawTheme(
    darkTheme: Boolean = true,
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
