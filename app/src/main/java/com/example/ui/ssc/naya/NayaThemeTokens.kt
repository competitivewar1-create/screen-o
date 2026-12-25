package com.example.ui.ssc.naya

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AtelierShapes
import com.example.ui.theme.AtelierTypography

/**
 * Three completely distinct visual design systems bundled side-by-side:
 *  - COBALT: Midnight Cobalt (clean modern navy + electric cobalt blue)
 *  - EMERALD: Emerald Slate (warm calm forest charcoal + jade mint + gold)
 *  - OBSIDIAN: Obsidian Mono (true AMOLED black + crisp Swiss borders + lime volt)
 *
 * Each supports BOTH Dark and Light modes seamlessly across GK Studio, PDF Reader, and Settings.
 */
enum class NayaDesignStyle(
    val id: String,
    val labelHi: String,
    val labelEn: String,
    val descHi: String,
    val swatch: Color,
    val darkPreviewBg: Color,
    val lightPreviewBg: Color,
) {
    COBALT(
        id = "cobalt",
        labelHi = "मिडनाइट कोबाल्ट",
        labelEn = "Midnight Cobalt",
        descHi = "साफ़ गोल रिंग · तेज़ आधुनिक फ़ोकस",
        swatch = Color(0xFF4D8DFF),
        darkPreviewBg = Color(0xFF0B1020),
        lightPreviewBg = Color(0xFFF6F8FC),
    ),
    EMERALD(
        id = "emerald",
        labelHi = "एमरल्ड स्लेट",
        labelEn = "Emerald Slate",
        descHi = "शांत गहरा हरा · लंबी पढ़ाई के लिए आरामदायक",
        swatch = Color(0xFF34D399),
        darkPreviewBg = Color(0xFF0E1512),
        lightPreviewBg = Color(0xFFF3F7F4),
    ),
    OBSIDIAN(
        id = "obsidian",
        labelHi = "ऑब्सीडियन मोनो",
        labelEn = "Obsidian Mono",
        descHi = "AMOLED काला · तेज़ कंट्रास्ट लाइम हाइलाइट",
        swatch = Color(0xFFC6F432),
        darkPreviewBg = Color(0xFF000000),
        lightPreviewBg = Color(0xFFFFFFFF),
    );

    companion object {
        fun fromId(raw: String?): NayaDesignStyle =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: COBALT
    }
}

@Immutable
data class NayaPalette(
    val bg: Color,
    val surface: Color,
    val surfacePressed: Color,
    val hairline: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkFaint: Color,
    val accent: Color,
    val accentInk: Color,
    val accentTint: Color,
    val accentSoft: Color,
    val sage: Color,
    val sageTint: Color,
    val sageSoft: Color,
    val danger: Color,
    val dangerTint: Color,
    val dangerSoft: Color,
    val gold: Color,
    val cardRadius: Dp,
    val buttonRadius: Dp,
    val optionRadius: Dp,
    val isDark: Boolean,
)

private val CobaltDark = NayaPalette(
    bg = Color(0xFF0B1020),
    surface = Color(0xFF131B31),
    surfacePressed = Color(0xFF1B2746),
    hairline = Color(0xFF233052),
    ink = Color(0xFFF3F6FC),
    inkMuted = Color(0xFF9EAAC4),
    inkFaint = Color(0xFF6B7998),
    accent = Color(0xFF4D8DFF),
    accentInk = Color(0xFF061229),
    accentTint = Color(0xFF162749),
    accentSoft = Color(0xFFB3CEFF),
    sage = Color(0xFF22C58B),
    sageTint = Color(0xFF0E2A22),
    sageSoft = Color(0xFF99ECD0),
    danger = Color(0xFFF06464),
    dangerTint = Color(0xFF2F171A),
    dangerSoft = Color(0xFFF9B7B7),
    gold = Color(0xFFF5C451),
    cardRadius = 20.dp,
    buttonRadius = 28.dp,
    optionRadius = 16.dp,
    isDark = true,
)

private val CobaltLight = NayaPalette(
    bg = Color(0xFFF6F8FC),
    surface = Color(0xFFFFFFFF),
    surfacePressed = Color(0xFFEAF0FA),
    hairline = Color(0xFFDCE3F0),
    ink = Color(0xFF101828),
    inkMuted = Color(0xFF4E5B74),
    inkFaint = Color(0xFF7B879F),
    accent = Color(0xFF2563EB),
    accentInk = Color(0xFFFFFFFF),
    accentTint = Color(0xFFE7EFFD),
    accentSoft = Color(0xFF1D4ED8),
    sage = Color(0xFF0D9F6E),
    sageTint = Color(0xFFE3F7F0),
    sageSoft = Color(0xFF066C4B),
    danger = Color(0xFFDC2626),
    dangerTint = Color(0xFFFDECEC),
    dangerSoft = Color(0xFFB91C1C),
    gold = Color(0xFFD97706),
    cardRadius = 20.dp,
    buttonRadius = 28.dp,
    optionRadius = 16.dp,
    isDark = false,
)

private val EmeraldDark = NayaPalette(
    bg = Color(0xFF0E1512),
    surface = Color(0xFF16201B),
    surfacePressed = Color(0xFF1F2E27),
    hairline = Color(0xFF263830),
    ink = Color(0xFFF0F4F1),
    inkMuted = Color(0xFF9EB0A6),
    inkFaint = Color(0xFF697C72),
    accent = Color(0xFF34D399),
    accentInk = Color(0xFF062118),
    accentTint = Color(0xFF142D24),
    accentSoft = Color(0xFFA2F0D3),
    sage = Color(0xFF4ADE80),
    sageTint = Color(0xFF132C1D),
    sageSoft = Color(0xFFA5F3C1),
    danger = Color(0xFFE06C65),
    dangerTint = Color(0xFF2C1918),
    dangerSoft = Color(0xFFF4B6B2),
    gold = Color(0xFFF5C451),
    cardRadius = 24.dp,
    buttonRadius = 18.dp,
    optionRadius = 18.dp,
    isDark = true,
)

private val EmeraldLight = NayaPalette(
    bg = Color(0xFFF3F7F4),
    surface = Color(0xFFFFFFFF),
    surfacePressed = Color(0xFFE5EFE9),
    hairline = Color(0xFFD2E0D7),
    ink = Color(0xFF13201A),
    inkMuted = Color(0xFF4C6055),
    inkFaint = Color(0xFF74887D),
    accent = Color(0xFF059669),
    accentInk = Color(0xFFFFFFFF),
    accentTint = Color(0xFFE0F5EC),
    accentSoft = Color(0xFF047857),
    sage = Color(0xFF16A34A),
    sageTint = Color(0xFFE2F7EA),
    sageSoft = Color(0xFF15803D),
    danger = Color(0xFFDC2626),
    dangerTint = Color(0xFFFDECEC),
    dangerSoft = Color(0xFF991B1B),
    gold = Color(0xFFB45309),
    cardRadius = 24.dp,
    buttonRadius = 18.dp,
    optionRadius = 18.dp,
    isDark = false,
)

private val ObsidianDark = NayaPalette(
    bg = Color(0xFF000000),
    surface = Color(0xFF101010),
    surfacePressed = Color(0xFF1D1D1D),
    hairline = Color(0xFF262626),
    ink = Color(0xFFFFFFFF),
    inkMuted = Color(0xFFA3A3A3),
    inkFaint = Color(0xFF737373),
    accent = Color(0xFFC6F432),
    accentInk = Color(0xFF0A0F00),
    accentTint = Color(0xFF1C2406),
    accentSoft = Color(0xFFDFF989),
    sage = Color(0xFF4ADE80),
    sageTint = Color(0xFF0E2215),
    sageSoft = Color(0xFFA8F0C2),
    danger = Color(0xFFFF5A5F),
    dangerTint = Color(0xFF2A0F11),
    dangerSoft = Color(0xFFFFB4B6),
    gold = Color(0xFFFACC15),
    cardRadius = 4.dp,
    buttonRadius = 8.dp,
    optionRadius = 6.dp,
    isDark = true,
)

private val ObsidianLight = NayaPalette(
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF4F4F5),
    surfacePressed = Color(0xFFE4E4E7),
    hairline = Color(0xFFD4D4D8),
    ink = Color(0xFF09090B),
    inkMuted = Color(0xFF52525B),
    inkFaint = Color(0xFF71717A),
    accent = Color(0xFF111111),
    accentInk = Color(0xFFC6F432),
    accentTint = Color(0xFFECFCCB),
    accentSoft = Color(0xFF365314),
    sage = Color(0xFF15803D),
    sageTint = Color(0xFFDCFCE7),
    sageSoft = Color(0xFF166534),
    danger = Color(0xFFDC2626),
    dangerTint = Color(0xFFFEE2E2),
    dangerSoft = Color(0xFF991B1B),
    gold = Color(0xFFA16207),
    cardRadius = 4.dp,
    buttonRadius = 8.dp,
    optionRadius = 6.dp,
    isDark = false,
)

fun nayaPaletteFor(style: NayaDesignStyle, dark: Boolean): NayaPalette = when (style) {
    NayaDesignStyle.COBALT -> if (dark) CobaltDark else CobaltLight
    NayaDesignStyle.EMERALD -> if (dark) EmeraldDark else EmeraldLight
    NayaDesignStyle.OBSIDIAN -> if (dark) ObsidianDark else ObsidianLight
}

fun nayaColorSchemeFor(style: NayaDesignStyle, dark: Boolean): ColorScheme {
    val p = nayaPaletteFor(style, dark)
    return if (dark) {
        darkColorScheme(
            primary = p.accent,
            onPrimary = p.accentInk,
            primaryContainer = p.accentTint,
            onPrimaryContainer = p.accentSoft,
            secondary = p.sage,
            onSecondary = Color(0xFF062016),
            secondaryContainer = p.sageTint,
            onSecondaryContainer = p.sageSoft,
            tertiary = p.gold,
            onTertiary = p.bg,
            tertiaryContainer = p.surfacePressed,
            onTertiaryContainer = p.ink,
            background = p.bg,
            onBackground = p.ink,
            surface = p.bg,
            onSurface = p.ink,
            surfaceVariant = p.surface,
            onSurfaceVariant = p.inkMuted,
            surfaceContainerLowest = p.bg,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surfacePressed,
            surfaceContainerHighest = p.surfacePressed,
            outline = p.hairline,
            outlineVariant = p.hairline,
            error = p.danger,
            onError = Color(0xFF2B0B09),
            errorContainer = p.dangerTint,
            onErrorContainer = p.dangerSoft,
        )
    } else {
        lightColorScheme(
            primary = p.accent,
            onPrimary = p.accentInk,
            primaryContainer = p.accentTint,
            onPrimaryContainer = p.accentSoft,
            secondary = p.sage,
            onSecondary = Color.White,
            secondaryContainer = p.sageTint,
            onSecondaryContainer = p.sageSoft,
            tertiary = p.gold,
            onTertiary = Color.White,
            tertiaryContainer = p.surfacePressed,
            onTertiaryContainer = p.ink,
            background = p.bg,
            onBackground = p.ink,
            surface = p.surface,
            onSurface = p.ink,
            surfaceVariant = p.surfacePressed,
            onSurfaceVariant = p.inkMuted,
            surfaceContainerLowest = p.surface,
            surfaceContainerLow = p.bg,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surfacePressed,
            surfaceContainerHighest = p.surfacePressed,
            outline = p.hairline,
            outlineVariant = p.hairline,
            error = p.danger,
            onError = Color.White,
            errorContainer = p.dangerTint,
            onErrorContainer = p.dangerSoft,
        )
    }
}

@Immutable
data class NayaThemeControls(
    val onSelectStyle: (NayaDesignStyle) -> Unit = {},
    val onToggleDark: () -> Unit = {},
)

val LocalNayaPalette = compositionLocalOf<NayaPalette> { CobaltDark }
val LocalNayaStyle = compositionLocalOf<NayaDesignStyle> { NayaDesignStyle.COBALT }
val LocalNayaControls = staticCompositionLocalOf { NayaThemeControls() }

/**
 * Dynamic composable token accessors — keeps every screen seamlessly synced
 * with the active design style (Cobalt / Emerald / Obsidian) and Dark / Light mode.
 */
object NayaTokens {
    val Bg: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.bg
    val Surface: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.surface
    val SurfacePressed: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.surfacePressed
    val Hairline: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.hairline
    val Ink: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.ink
    val InkMuted: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.inkMuted
    val InkFaint: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.inkFaint
    val Saffron: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.accent
    val SaffronInk: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.accentInk
    val SaffronTint: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.accentTint
    val SaffronSoft: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.accentSoft
    val Sage: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.sage
    val SageTint: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.sageTint
    val SageSoft: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.sageSoft
    val Danger: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.danger
    val DangerTint: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.dangerTint
    val DangerSoft: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.dangerSoft
    val Gold: Color @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.gold
    val CardRadius: Dp @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.cardRadius
    val ButtonRadius: Dp @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.buttonRadius
    val OptionRadius: Dp @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.optionRadius
    val IsDark: Boolean @Composable @ReadOnlyComposable get() = LocalNayaPalette.current.isDark
    val Style: NayaDesignStyle @Composable @ReadOnlyComposable get() = LocalNayaStyle.current
}

@Composable
fun NayaThemeProvider(
    style: NayaDesignStyle,
    darkTheme: Boolean,
    controls: NayaThemeControls = NayaThemeControls(),
    content: @Composable () -> Unit,
) {
    val palette = nayaPaletteFor(style, darkTheme)
    CompositionLocalProvider(
        LocalNayaPalette provides palette,
        LocalNayaStyle provides style,
        LocalNayaControls provides controls,
    ) {
        MaterialTheme(
            colorScheme = nayaColorSchemeFor(style, darkTheme),
            typography = AtelierTypography,
            shapes = AtelierShapes,
            content = content,
        )
    }
}

@Composable
fun NayaTheme(content: @Composable () -> Unit) {
    val style = LocalNayaStyle.current
    val dark = LocalNayaPalette.current.isDark
    MaterialTheme(
        colorScheme = nayaColorSchemeFor(style, dark),
        typography = AtelierTypography,
        shapes = AtelierShapes,
        content = content,
    )
}
