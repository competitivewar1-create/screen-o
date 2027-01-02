package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.AtelierShapes
import com.example.ui.theme.AtelierTypography
import kotlin.math.roundToInt

enum class SafarThemeMode(
    val key: String,
    val icon: String,
    val label: String,
) {
    DARK("dark", "🌑", "Dark"),
    AMOLED("amoled", "🖤", "AMOLED"),
    LIGHT("light", "☀️", "Light"),
    SEPIA("sepia", "📜", "Sepia"),
    PLUM("plum", "🍇", "Royal Plum"),
    EMERALD("emerald", "🌲", "Emerald"),
    OCEAN("ocean", "🌊", "Ocean Blue"),
    SUNSET("sunset", "🌅", "Sunset"),
    SAKURA("sakura", "🌸", "Sakura"),
    NORD("nord", "🧊", "Nord"),
    MINT_LIGHT("mint_light", "🍃", "Mint Light"),
    LAVENDER_LIGHT("lavender_light", "🪻", "Lavender");

    fun next(): SafarThemeMode = when (this) {
        LIGHT -> DARK
        DARK -> AMOLED
        AMOLED -> OCEAN
        OCEAN -> SEPIA
        SEPIA -> LIGHT
        else -> LIGHT
    }

    companion object {
        fun fromKey(raw: String?): SafarThemeMode =
            entries.firstOrNull { it.key == raw } ?: LIGHT
    }
}

enum class SafarAccentPreset(
    val key: String,
    val label: String,
    val primary: Color?,
    val secondary: Color?,
) {
    DEFAULT("default", "Default", null, null),
    VIOLET("violet", "Violet", Color(0xFF7C6BFF), Color(0xFFFF7AB6)),
    EMERALD("emerald", "Emerald", Color(0xFF10B981), Color(0xFF38BDF8)),
    OCEAN("ocean", "Ocean", Color(0xFF3B82F6), Color(0xFF818CF8)),
    AMBER("amber", "Amber", Color(0xFFF59E0B), Color(0xFFFB7185)),
    ROSE("rose", "Rose", Color(0xFFEC4899), Color(0xFFA855F7));

    companion object {
        fun fromKey(raw: String?): SafarAccentPreset =
            entries.firstOrNull { it.key == raw } ?: DEFAULT
    }
}

data class SafarPalette(
    val mode: SafarThemeMode,
    val bg: Color,
    val cardAlt: Color,
    val card: Color,
    val pill: Color,
    val border: Color,
    val nodeLocked: Color,
    val segTrack: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accent2: Color,
    val accentInk: Color,
    val gold: Color,
    val goldInk: Color,
    val mint: Color,
    val mintInk: Color,
    val okDark: Color,
    val okOutline: Color,
    val badDark: Color,
    val badOutline: Color,
    val selBg: Color,
    val heatEmpty: Color,
    val heatLow: Color,
    val heatMid: Color,
    val heatHigh: Color,
    val isDark: Boolean,
)

/**
 * Curated multi-theme palette library matching docs/index.html Web CSS themes + extended dark/light presets.
 */
object SafarPalettes {
    val Dark = SafarPalette(
        mode = SafarThemeMode.DARK,
        bg = Color(0xFF0E1118),
        cardAlt = Color(0xFF141823),
        card = Color(0xFF181C28),
        pill = Color(0xFF212636),
        border = Color(0xFF2B3245),
        nodeLocked = Color(0xFF212636),
        segTrack = Color(0xFF212636),
        ink = Color(0xFFF3F4F8),
        muted = Color(0xFFA2AAC0),
        accent = Color(0xFF818CF8),
        accent2 = Color(0xFF818CF8),
        accentInk = Color(0xFF0B0F1A),
        gold = Color(0xFFE5A93B),
        goldInk = Color(0xFF2C1B00),
        mint = Color(0xFF22C55E),
        mintInk = Color(0xFF052212),
        okDark = Color(0xFF112A20),
        okOutline = Color(0xFF34D399),
        badDark = Color(0xFF33181D),
        badOutline = Color(0xFFF87171),
        selBg = Color(0xFF222842),
        heatEmpty = Color(0x22FFFFFF),
        heatLow = Color(0xFF1F4F42),
        heatMid = Color(0xFF278E67),
        heatHigh = Color(0xFF22C55E),
        isDark = true,
    )

    val Amoled = SafarPalette(
        mode = SafarThemeMode.AMOLED,
        bg = Color(0xFF000000),
        cardAlt = Color(0xFF0A0A0F),
        card = Color(0xFF11121A),
        pill = Color(0xFF1B1D29),
        border = Color(0xFF27293B),
        nodeLocked = Color(0xFF1B1D29),
        segTrack = Color(0xFF1B1D29),
        ink = Color(0xFFF5F6FF),
        muted = Color(0xFF989EB8),
        accent = Color(0xFF818CF8),
        accent2 = Color(0xFF818CF8),
        accentInk = Color(0xFF0B0F1A),
        gold = Color(0xFFE5A93B),
        goldInk = Color(0xFF2C1B00),
        mint = Color(0xFF22C55E),
        mintInk = Color(0xFF052212),
        okDark = Color(0xFF0F261F),
        okOutline = Color(0xFF34D399),
        badDark = Color(0xFF2E121B),
        badOutline = Color(0xFFF87171),
        selBg = Color(0xFF1E2238),
        heatEmpty = Color(0x22FFFFFF),
        heatLow = Color(0xFF1A473B),
        heatMid = Color(0xFF23865F),
        heatHigh = Color(0xFF22C55E),
        isDark = true,
    )

    val Light = SafarPalette(
        mode = SafarThemeMode.LIGHT,
        bg = Color(0xFFF6F7FB),
        cardAlt = Color(0xFFFFFFFF),
        card = Color(0xFFFFFFFF),
        pill = Color(0xFFEDF0F7),
        border = Color(0xFFDDE2EE),
        nodeLocked = Color(0xFFE4E8F2),
        segTrack = Color(0xFFE4E8F2),
        ink = Color(0xFF141824),
        muted = Color(0xFF565E73),
        accent = Color(0xFF4338CA),
        accent2 = Color(0xFF4338CA),
        accentInk = Color(0xFFFFFFFF),
        gold = Color(0xFFB45309),
        goldInk = Color(0xFFFFFFFF),
        mint = Color(0xFF15803D),
        mintInk = Color(0xFFFFFFFF),
        okDark = Color(0xFFE8F7EE),
        okOutline = Color(0xFF15803D),
        badDark = Color(0xFFFEECEC),
        badOutline = Color(0xFFDC2626),
        selBg = Color(0xFFEEEDFC),
        heatEmpty = Color(0xFFE6EAF5),
        heatLow = Color(0xFFC9EBDD),
        heatMid = Color(0xFF4FBA89),
        heatHigh = Color(0xFF15803D),
        isDark = false,
    )

    val Sepia = SafarPalette(
        mode = SafarThemeMode.SEPIA,
        bg = Color(0xFFF5EFE1),
        cardAlt = Color(0xFFFBF6EA),
        card = Color(0xFFFCF8EE),
        pill = Color(0xFFECE3CE),
        border = Color(0xFFDAD0B6),
        nodeLocked = Color(0xFFE1D5B9),
        segTrack = Color(0xFFE1D5B9),
        ink = Color(0xFF281E12),
        muted = Color(0xFF6A5A44),
        accent = Color(0xFF9A4E10),
        accent2 = Color(0xFF9A4E10),
        accentInk = Color(0xFFFFFFFF),
        gold = Color(0xFF9A4E10),
        goldInk = Color(0xFFFFFFFF),
        mint = Color(0xFF15803D),
        mintInk = Color(0xFFFFFFFF),
        okDark = Color(0xFFE6F6EA),
        okOutline = Color(0xFF15803D),
        badDark = Color(0xFFFBE9E7),
        badOutline = Color(0xFFB91C1C),
        selBg = Color(0xFFF2E6CD),
        heatEmpty = Color(0xFFE4D8BC),
        heatLow = Color(0xFFDCE6CB),
        heatMid = Color(0xFF6EB284),
        heatHigh = Color(0xFF15803D),
        isDark = false,
    )

    val Plum = SafarPalette(
        mode = SafarThemeMode.PLUM,
        bg = Color(0xFF1C0B3A),
        cardAlt = Color(0xFF241447),
        card = Color(0xFF291A4F),
        pill = Color(0xFF35265E),
        border = Color(0xFF47376F),
        nodeLocked = Color(0xFF35265E),
        segTrack = Color(0xFF35265E),
        ink = Color(0xFFFFFFFF),
        muted = Color(0xFFC9C2E6),
        accent = Color(0xFF9D7DF0),
        accent2 = Color(0xFFEF476F),
        accentInk = Color(0xFFFFFFFF),
        gold = Color(0xFFFFD166),
        goldInk = Color(0xFF3D2A00),
        mint = Color(0xFF06D6A0),
        mintInk = Color(0xFF06251C),
        okDark = Color(0xFF0B4A45),
        okOutline = Color(0xFF06D6A0),
        badDark = Color(0xFF5A1838),
        badOutline = Color(0xFFFF5C7A),
        selBg = Color(0xFF3B2A6B),
        heatEmpty = Color(0x22FFFFFF),
        heatLow = Color(0xFF1A524C),
        heatMid = Color(0xFF0A9F82),
        heatHigh = Color(0xFF06D6A0),
        isDark = true,
    )

    val Emerald = SafarPalette(
        mode = SafarThemeMode.EMERALD,
        bg = Color(0xFF061612),
        cardAlt = Color(0xFF0B1F19),
        card = Color(0xFF0E241D),
        pill = Color(0xFF153329),
        border = Color(0xFF214A3C),
        nodeLocked = Color(0xFF153329),
        segTrack = Color(0xFF153329),
        ink = Color(0xFFECFDF5),
        muted = Color(0xFF93C5B4),
        accent = Color(0xFF10B981),
        accent2 = Color(0xFF38BDF8),
        accentInk = Color(0xFF032318),
        gold = Color(0xFFFBBF24),
        goldInk = Color(0xFF332100),
        mint = Color(0xFF34D399),
        mintInk = Color(0xFF032318),
        okDark = Color(0xFF0D3529),
        okOutline = Color(0xFF34D399),
        badDark = Color(0xFF3A1820),
        badOutline = Color(0xFFFB7185),
        selBg = Color(0xFF143C30),
        heatEmpty = Color(0x22FFFFFF),
        heatLow = Color(0xFF154D3B),
        heatMid = Color(0xFF10936A),
        heatHigh = Color(0xFF34D399),
        isDark = true,
    )

    val Ocean = SafarPalette(
        mode = SafarThemeMode.OCEAN,
        bg = Color(0xFF071222),
        cardAlt = Color(0xFF0C1A2E),
        card = Color(0xFF0F2036),
        pill = Color(0xFF182E4D),
        border = Color(0xFF27436B),
        nodeLocked = Color(0xFF182E4D),
        segTrack = Color(0xFF182E4D),
        ink = Color(0xFFEFF6FF),
        muted = Color(0xFF96B1D6),
        accent = Color(0xFF3B82F6),
        accent2 = Color(0xFF818CF8),
        accentInk = Color(0xFFFFFFFF),
        gold = Color(0xFFFBBF24),
        goldInk = Color(0xFF332100),
        mint = Color(0xFF2DD4BF),
        mintInk = Color(0xFF052420),
        okDark = Color(0xFF0F2F33),
        okOutline = Color(0xFF2DD4BF),
        badDark = Color(0xFF3A1924),
        badOutline = Color(0xFFFB7185),
        selBg = Color(0xFF19365E),
        heatEmpty = Color(0x22FFFFFF),
        heatLow = Color(0xFF184A54),
        heatMid = Color(0xFF24978C),
        heatHigh = Color(0xFF2DD4BF),
        isDark = true,
    )

    val Sunset = SafarPalette(
        mode = SafarThemeMode.SUNSET,
        bg = Color(0xFF190E12),
        cardAlt = Color(0xFF211217),
        card = Color(0xFF27161C),
        pill = Color(0xFF372028),
        border = Color(0xFF51303B),
        nodeLocked = Color(0xFF372028),
        segTrack = Color(0xFF372028),
        ink = Color(0xFFFFF5F5),
        muted = Color(0xFFD6AEB8),
        accent = Color(0xFFF59E0B),
        accent2 = Color(0xFFFB7185),
        accentInk = Color(0xFF2B1600),
        gold = Color(0xFFFCD34D),
        goldInk = Color(0xFF332100),
        mint = Color(0xFF34D399),
        mintInk = Color(0xFF032318),
        okDark = Color(0xFF133329),
        okOutline = Color(0xFF34D399),
        badDark = Color(0xFF471822),
        badOutline = Color(0xFFFB7185),
        selBg = Color(0xFF42252D),
        heatEmpty = Color(0x22FFFFFF),
        heatLow = Color(0xFF543822),
        heatMid = Color(0xFFD97706),
        heatHigh = Color(0xFFF59E0B),
        isDark = true,
    )

    val Sakura = SafarPalette(
        mode = SafarThemeMode.SAKURA,
        bg = Color(0xFF180C17),
        cardAlt = Color(0xFF20101F),
        card = Color(0xFF261425),
        pill = Color(0xFF361D34),
        border = Color(0xFF4E2B4B),
        nodeLocked = Color(0xFF361D34),
        segTrack = Color(0xFF361D34),
        ink = Color(0xFFFDF2FA),
        muted = Color(0xFFD1A8CA),
        accent = Color(0xFFEC4899),
        accent2 = Color(0xFFA855F7),
        accentInk = Color(0xFFFFFFFF),
        gold = Color(0xFFFBBF24),
        goldInk = Color(0xFF332100),
        mint = Color(0xFF34D399),
        mintInk = Color(0xFF032318),
        okDark = Color(0xFF123228),
        okOutline = Color(0xFF34D399),
        badDark = Color(0xFF451624),
        badOutline = Color(0xFFFF6B8B),
        selBg = Color(0xFF3F203E),
        heatEmpty = Color(0x22FFFFFF),
        heatLow = Color(0xFF4A2044),
        heatMid = Color(0xFFBA3882),
        heatHigh = Color(0xFFEC4899),
        isDark = true,
    )

    val Nord = SafarPalette(
        mode = SafarThemeMode.NORD,
        bg = Color(0xFF131820),
        cardAlt = Color(0xFF181F29),
        card = Color(0xFF1C2430),
        pill = Color(0xFF263142),
        border = Color(0xFF36455C),
        nodeLocked = Color(0xFF263142),
        segTrack = Color(0xFF263142),
        ink = Color(0xFFECEFF4),
        muted = Color(0xFFA3B1C6),
        accent = Color(0xFF60A5FA),
        accent2 = Color(0xFF34D399),
        accentInk = Color(0xFF071B33),
        gold = Color(0xFFEBCB8B),
        goldInk = Color(0xFF2D2205),
        mint = Color(0xFF88C0D0),
        mintInk = Color(0xFF0B222A),
        okDark = Color(0xFF16312A),
        okOutline = Color(0xFF34D399),
        badDark = Color(0xFF3A1D24),
        badOutline = Color(0xFFBF616A),
        selBg = Color(0xFF253449),
        heatEmpty = Color(0x22FFFFFF),
        heatLow = Color(0xFF23424E),
        heatMid = Color(0xFF4D8EA3),
        heatHigh = Color(0xFF88C0D0),
        isDark = true,
    )

    val MintLight = SafarPalette(
        mode = SafarThemeMode.MINT_LIGHT,
        bg = Color(0xFFEFFAF5),
        cardAlt = Color(0xFFFFFFFF),
        card = Color(0xFFFFFFFF),
        pill = Color(0xFFDFF3E9),
        border = Color(0xFFB9E2CE),
        nodeLocked = Color(0xFFD4ECDF),
        segTrack = Color(0xFFD4ECDF),
        ink = Color(0xFF0F291E),
        muted = Color(0xFF3E6B58),
        accent = Color(0xFF059669),
        accent2 = Color(0xFF0284C7),
        accentInk = Color(0xFFFFFFFF),
        gold = Color(0xFFD97706),
        goldInk = Color(0xFFFFFFFF),
        mint = Color(0xFF059669),
        mintInk = Color(0xFFFFFFFF),
        okDark = Color(0xFFD1FAE5),
        okOutline = Color(0xFF059669),
        badDark = Color(0xFFFEE2E2),
        badOutline = Color(0xFFDC2626),
        selBg = Color(0xFFD1F2E3),
        heatEmpty = Color(0xFFDBEFE5),
        heatLow = Color(0xFFA7E3C6),
        heatMid = Color(0xFF34D399),
        heatHigh = Color(0xFF059669),
        isDark = false,
    )

    val LavenderLight = SafarPalette(
        mode = SafarThemeMode.LAVENDER_LIGHT,
        bg = Color(0xFFF5F3FF),
        cardAlt = Color(0xFFFFFFFF),
        card = Color(0xFFFFFFFF),
        pill = Color(0xFFEBE6FF),
        border = Color(0xFFD4C8FC),
        nodeLocked = Color(0xFFE1DAFC),
        segTrack = Color(0xFFE1DAFC),
        ink = Color(0xFF1E163B),
        muted = Color(0xFF5A4E82),
        accent = Color(0xFF7C3AED),
        accent2 = Color(0xFFEC4899),
        accentInk = Color(0xFFFFFFFF),
        gold = Color(0xFFD97706),
        goldInk = Color(0xFFFFFFFF),
        mint = Color(0xFF059669),
        mintInk = Color(0xFFFFFFFF),
        okDark = Color(0xFFD1FAE5),
        okOutline = Color(0xFF059669),
        badDark = Color(0xFFFEE2E2),
        badOutline = Color(0xFFDC2626),
        selBg = Color(0xFFE9E2FF),
        heatEmpty = Color(0xFFE4DDFB),
        heatLow = Color(0xFFC4B5FD),
        heatMid = Color(0xFF8B5CF6),
        heatHigh = Color(0xFF7C3AED),
        isDark = false,
    )

    fun baseForMode(mode: SafarThemeMode): SafarPalette = when (mode) {
        SafarThemeMode.DARK -> Dark
        SafarThemeMode.AMOLED -> Amoled
        SafarThemeMode.LIGHT -> Light
        SafarThemeMode.SEPIA -> Sepia
        SafarThemeMode.PLUM -> Plum
        SafarThemeMode.EMERALD -> Emerald
        SafarThemeMode.OCEAN -> Ocean
        SafarThemeMode.SUNSET -> Sunset
        SafarThemeMode.SAKURA -> Sakura
        SafarThemeMode.NORD -> Nord
        SafarThemeMode.MINT_LIGHT -> MintLight
        SafarThemeMode.LAVENDER_LIGHT -> LavenderLight
    }

    fun forMode(
        mode: SafarThemeMode,
        accentPreset: SafarAccentPreset = SafarAccentPreset.DEFAULT,
    ): SafarPalette {
        val base = baseForMode(mode)
        if (accentPreset == SafarAccentPreset.DEFAULT || accentPreset.primary == null || accentPreset.secondary == null) {
            return base
        }
        val a1 = accentPreset.primary
        val a2 = accentPreset.secondary
        val aInk = if (accentPreset == SafarAccentPreset.AMBER) Color(0xFF2B1600) else Color.White
        return base.copy(
            accent = a1,
            accent2 = a2,
            accentInk = aInk,
        )
    }
}

/**
 * Reactive theme-aware color facade matching docs/index.html themes + accent swatches.
 * Every ui/safar & ui/ssc/naya screen updates live when Theme or Accent changes.
 */
object SafarColors {
    var currentAccentPreset by mutableStateOf(SafarAccentPreset.DEFAULT)
        private set

    var currentPalette by mutableStateOf(SafarPalettes.Dark)
        private set

    fun applyTheme(
        mode: SafarThemeMode,
        accentPreset: SafarAccentPreset = currentAccentPreset,
    ) {
        currentAccentPreset = accentPreset
        currentPalette = SafarPalettes.forMode(mode, accentPreset)
    }

    val Bg: Color get() = currentPalette.bg
    val BgNavy: Color get() = currentPalette.bg
    val CardAlt: Color get() = currentPalette.cardAlt
    val Card: Color get() = currentPalette.card
    val Pill: Color get() = currentPalette.pill
    val Border: Color get() = currentPalette.border
    val NodeLocked: Color get() = currentPalette.nodeLocked
    val SegTrack: Color get() = currentPalette.segTrack

    val Ink: Color get() = currentPalette.ink
    val Muted: Color get() = currentPalette.muted

    val Accent: Color get() = currentPalette.accent
    val Accent2: Color get() = currentPalette.accent2
    val AccentInk: Color get() = currentPalette.accentInk

    val Gold: Color get() = currentPalette.gold
    val GoldInk: Color get() = currentPalette.goldInk

    val Mint: Color get() = currentPalette.mint
    val MintInk: Color get() = currentPalette.mintInk
    val OkDark: Color get() = currentPalette.okDark
    val OkOutline: Color get() = currentPalette.okOutline

    val BadDark: Color get() = currentPalette.badDark
    val BadOutline: Color get() = currentPalette.badOutline
    val SelBg: Color get() = currentPalette.selBg

    val HeatEmpty: Color get() = currentPalette.heatEmpty
    val HeatLow: Color get() = currentPalette.heatLow
    val HeatMid: Color get() = currentPalette.heatMid
    val HeatHigh: Color get() = currentPalette.heatHigh

    val Pink = Color(0xFFEF476F)
    val Cyan = Color(0xFF118AB2)
    val Orange = Color(0xFFF78C2B)
    val OrangeDeep = Color(0xFFC96A12)
    val Purple = Color(0xFF7B5CD6)

    val AccentBrush: Brush
        get() = Brush.linearGradient(listOf(currentPalette.accent, currentPalette.accent))

    val HeroBrush: Brush
        get() = Brush.verticalGradient(listOf(currentPalette.card, currentPalette.cardAlt))

    val ProgressBrush: Brush
        get() = Brush.horizontalGradient(listOf(currentPalette.accent, currentPalette.accent))

    val WorldColors: List<Color>
        get() = listOf(currentPalette.accent, currentPalette.accent, currentPalette.accent, currentPalette.accent)
    val FeatureColors: List<Color>
        get() = listOf(currentPalette.card, currentPalette.card, currentPalette.card, currentPalette.card)
    val OptionColors: List<Color>
        get() = listOf(currentPalette.card, currentPalette.card, currentPalette.card, currentPalette.card)

    val HomeGradient: Brush
        get() = Brush.verticalGradient(listOf(currentPalette.bg, currentPalette.bg))
}

val LocalSafarZoom = compositionLocalOf { 1.0f }

private fun buildSafarColorScheme(p: SafarPalette) = if (p.isDark) {
    darkColorScheme(
        primary = p.accent,
        onPrimary = p.accentInk,
        primaryContainer = p.pill,
        onPrimaryContainer = p.ink,
        secondary = p.mint,
        onSecondary = p.mintInk,
        secondaryContainer = p.okDark,
        onSecondaryContainer = p.ink,
        tertiary = p.gold,
        onTertiary = p.goldInk,
        background = p.bg,
        onBackground = p.ink,
        surface = p.card,
        onSurface = p.ink,
        surfaceVariant = p.pill,
        onSurfaceVariant = p.muted,
        outline = p.border,
        outlineVariant = p.segTrack,
        error = p.badOutline,
        onError = p.ink,
        errorContainer = p.badDark,
        onErrorContainer = p.ink,
    )
} else {
    lightColorScheme(
        primary = p.accent,
        onPrimary = p.accentInk,
        primaryContainer = p.pill,
        onPrimaryContainer = p.ink,
        secondary = p.mint,
        onSecondary = Color.White,
        secondaryContainer = p.okDark,
        onSecondaryContainer = p.ink,
        tertiary = p.gold,
        onTertiary = p.goldInk,
        background = p.bg,
        onBackground = p.ink,
        surface = p.card,
        onSurface = p.ink,
        surfaceVariant = p.pill,
        onSurfaceVariant = p.muted,
        outline = p.border,
        outlineVariant = p.segTrack,
        error = p.badOutline,
        onError = Color.White,
        errorContainer = p.badDark,
        onErrorContainer = p.ink,
    )
}

val SafarColorScheme
    get() = buildSafarColorScheme(SafarColors.currentPalette)

@Composable
fun SafarTheme(
    zoom: Float = 1.0f,
    themeMode: SafarThemeMode = SafarColors.currentPalette.mode,
    accentPreset: SafarAccentPreset = SafarColors.currentAccentPreset,
    content: @Composable () -> Unit,
) {
    val palette = SafarPalettes.forMode(themeMode, accentPreset)
    CompositionLocalProvider(LocalSafarZoom provides zoom.coerceIn(0.8f, 1.6f)) {
        MaterialTheme(
            colorScheme = buildSafarColorScheme(palette),
            typography = AtelierTypography,
            shapes = AtelierShapes,
            content = content,
        )
    }
}

fun safarCleanName(raw: String): String =
    raw.replace(Regex("^[\\p{So}\\p{Cs}\\uFE0F\\u200D\\s]+"), "").trim().ifBlank { raw.trim() }

/**
 * Primary action button matching Mera Safar v32 `.big` (#8fb4ff fill, #08111f ink, 16.dp radius).
 */
@Composable
fun SafarWhitePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tag: String? = null,
) {
    val zoom = LocalSafarZoom.current
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SafarColors.Accent,
            contentColor = SafarColors.AccentInk,
            disabledContainerColor = SafarColors.Pill,
            disabledContentColor = SafarColors.Muted,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text = text,
            fontSize = (16.5f * zoom).sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Secondary / themed card button matching Mera Safar v32 `.tools > button` / `.opt` style.
 */
@Composable
fun SafarColorPillButton(
    text: String,
    bgColor: Color,
    contentColor: Color = SafarColors.Ink,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    heightDp: Int = 52,
    tag: String? = null,
) {
    val zoom = LocalSafarZoom.current
    val resolvedBg = if (bgColor == SafarColors.Card || bgColor == SafarColors.Pill || bgColor == SafarColors.Border) {
        bgColor
    } else {
        SafarColors.Card
    }
    val resolvedBorder = if (bgColor == SafarColors.Card || bgColor == SafarColors.Pill) {
        SafarColors.Border
    } else {
        bgColor.copy(alpha = 0.65f)
    }
    val resolvedText = if (resolvedBg == SafarColors.Card || resolvedBg == SafarColors.Pill) {
        SafarColors.Ink
    } else {
        contentColor
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, resolvedBorder),
        colors = ButtonDefaults.buttonColors(
            containerColor = resolvedBg,
            contentColor = resolvedText,
            disabledContainerColor = SafarColors.Card.copy(alpha = 0.45f),
            disabledContentColor = SafarColors.Muted.copy(alpha = 0.6f),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text = text,
            fontSize = (15f * zoom).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SafarToolPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    tag: String? = null,
) {
    val zoom = LocalSafarZoom.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) SafarColors.Accent else SafarColors.Card,
        border = BorderStroke(1.dp, if (highlight) SafarColors.Accent else SafarColors.Border),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = if (highlight) SafarColors.AccentInk else SafarColors.Accent),
                onClick = onClick,
            )
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text = label,
            color = if (highlight) SafarColors.AccentInk else SafarColors.Ink,
            fontSize = (13f * zoom).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}

@Composable
fun SafarStickyHeader(
    title: String,
    streakDays: Int? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val zoom = LocalSafarZoom.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SafarColors.Bg)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = SafarColors.Card,
            border = BorderStroke(1.dp, SafarColors.Border),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onBack)
                .testTag("safar_back_btn"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Back",
                    tint = SafarColors.Ink,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Text(
            text = title,
            color = SafarColors.Ink,
            fontSize = (18.5f * zoom).sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            trailing()
        } else if (streakDays != null) {
            Text(
                text = "🔥 $streakDays",
                color = SafarColors.Gold,
                fontSize = (14.5f * zoom).sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

enum class SafarNavSheet { NONE, READ, TEST, MORE }

/**
 * Formats seconds cleanly for ETA display (e.g. "45s", "3m 20s", "1h 05m").
 */
fun formatSafarEta(totalSeconds: Int): String {
    val s = totalSeconds.coerceAtLeast(0)
    return when {
        s < 60 -> "${s}s"
        s < 3600 -> {
            val m = s / 60
            val rem = s % 60
            if (rem == 0) "${m}m" else "${m}m ${rem}s"
        }
        else -> {
            val h = s / 3600
            val m = (s % 3600) / 60
            "${h}h ${m.toString().padStart(2, '0')}m"
        }
    }
}

/**
 * Premium top-left quick controls button + dropdown panel for Theme (Dark/Light/Sepia),
 * Font Size (A− / % / A+), Language (HI / EN / HI+EN), PDF Reader, and Settings.
 */
@Composable
fun SafarQuickControlsButton(
    themeMode: SafarThemeMode,
    zoom: Float,
    lang: String,
    onSelectTheme: (SafarThemeMode) -> Unit,
    onZoomChange: (Float) -> Unit,
    onSelectLang: (String) -> Unit,
    onOpenPdf: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val zoomPct = (zoom * 100f).toInt()

    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SafarColors.Card,
            border = BorderStroke(1.dp, if (expanded) SafarColors.Accent else SafarColors.Border),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable { expanded = !expanded }
                .testTag("safar_top_left_controls_btn"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(SafarColors.Accent),
                )
                Text(
                    text = "Aa",
                    color = SafarColors.Ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }

        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = SafarColors.Card,
            border = BorderStroke(1.dp, SafarColors.Border),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .widthIn(min = 252.dp, max = 290.dp)
                .padding(horizontal = 6.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "थीम (Theme · ${SafarThemeMode.entries.size})",
                    color = SafarColors.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                SafarThemeMode.entries.chunked(3).forEach { rowModes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowModes.forEach { mode ->
                            val active = themeMode == mode
                            val preview = SafarPalettes.baseForMode(mode)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (active) SafarColors.Accent else SafarColors.Pill,
                                border = BorderStroke(1.dp, if (active) SafarColors.Accent else SafarColors.Border),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectTheme(mode) }
                                    .testTag("quick_theme_${mode.key}"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(preview.bg),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = mode.icon,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                        repeat(3 - rowModes.size) { Spacer(Modifier.weight(1f)) }
                    }
                }

                Text(
                    text = "टेक्स्ट साइज़ (Size)",
                    color = SafarColors.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SafarColors.Pill,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onZoomChange(-0.1f) }
                            .testTag("quick_zoom_out"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text("A−", color = SafarColors.Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Text(
                        text = "$zoomPct%",
                        color = SafarColors.Ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 52.dp),
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SafarColors.Pill,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onZoomChange(0.1f) }
                            .testTag("quick_zoom_in"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text("A+", color = SafarColors.Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }

                Text(
                    text = "भाषा (Offline HI / EN)",
                    color = SafarColors.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("hi" to "HI", "en" to "EN", "bi" to "HI+EN").forEach { (code, label) ->
                        val active = lang == code
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) SafarColors.Accent else SafarColors.Pill,
                            border = BorderStroke(1.dp, if (active) SafarColors.Accent else SafarColors.Border),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectLang(code) }
                                .testTag("quick_lang_$code"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                                Text(
                                    text = label,
                                    color = if (active) SafarColors.AccentInk else SafarColors.Ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SafarColors.Pill,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                expanded = false
                                onOpenPdf()
                            }
                            .testTag("quick_open_pdf"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text("PDF", color = SafarColors.Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SafarColors.Pill,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                expanded = false
                                onOpenSettings()
                            }
                            .testTag("quick_open_settings"),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                            Text("Sync & Settings", color = SafarColors.Ink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact floating pill navigation bar from Mera_Safar_v32__1__0b9647e3.html (#navBar):
 *   ‹ Back  |  Home  |  Read  |  Test  |  More
 * Highlights the true active tab based on the open sheet or current screen section.
 */
@Composable
fun SafarFloatingNavBar(
    activeSheet: SafarNavSheet,
    currentSection: SafarNavSheet = SafarNavSheet.NONE,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onToggleSheet: (SafarNavSheet) -> Unit,
    modifier: Modifier = Modifier,
) {
    val highlightTab = if (activeSheet != SafarNavSheet.NONE) activeSheet else currentSection
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = SafarColors.Card.copy(alpha = 0.97f),
            border = BorderStroke(1.dp, SafarColors.Border),
            modifier = Modifier
                .shadow(16.dp, RoundedCornerShape(18.dp)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NavBarButton(
                    label = null,
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDesc = "Back",
                    selected = false,
                    onClick = onBack,
                    tag = "nav_back",
                )
                NavBarButton(
                    label = "Home",
                    icon = null,
                    contentDesc = "Home",
                    selected = highlightTab == SafarNavSheet.NONE,
                    onClick = onHome,
                    tag = "nav_home",
                )
                NavBarButton(
                    label = "Read",
                    icon = null,
                    contentDesc = "Read menu",
                    selected = highlightTab == SafarNavSheet.READ,
                    onClick = { onToggleSheet(SafarNavSheet.READ) },
                    tag = "nav_read",
                )
                NavBarButton(
                    label = "Test",
                    icon = null,
                    contentDesc = "Test menu",
                    selected = highlightTab == SafarNavSheet.TEST,
                    onClick = { onToggleSheet(SafarNavSheet.TEST) },
                    tag = "nav_test",
                )
                NavBarButton(
                    label = "More",
                    icon = null,
                    contentDesc = "More menu",
                    selected = highlightTab == SafarNavSheet.MORE,
                    onClick = { onToggleSheet(SafarNavSheet.MORE) },
                    tag = "nav_more",
                )
            }
        }
    }
}

@Composable
private fun NavBarButton(
    label: String?,
    icon: ImageVector?,
    contentDesc: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) SafarColors.SelBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = if (icon != null) 12.dp else 14.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = SafarColors.Ink,
                modifier = Modifier.size(23.dp),
            )
        } else if (label != null) {
            Text(
                text = label,
                color = if (selected) SafarColors.Accent else SafarColors.Ink,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
            )
        }
    }
}

data class SafarSheetAction(
    val label: String,
    val tag: String,
    val onClick: () -> Unit,
)

/**
 * Exact 2-column floating sheet menu (#sheet) from Mera_Safar_v32__1__0b9647e3.html.
 */
@Composable
fun SafarNavSheetOverlay(
    title: String = "",
    items: List<SafarSheetAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.46f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SafarColors.Card,
            border = BorderStroke(1.dp, SafarColors.Border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 430.dp)
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, bottom = 84.dp)
                .shadow(24.dp, RoundedCornerShape(22.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        color = SafarColors.Accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
                items.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { action ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = SafarColors.Pill,
                                border = BorderStroke(1.dp, SafarColors.Border),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onDismiss()
                                        action.onClick()
                                    }
                                    .testTag(action.tag),
                            ) {
                                Text(
                                    text = action.label,
                                    color = SafarColors.Ink,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Universal pre-quiz filter selector shown BEFORE EVERY quiz starts:
 *   - "कितने सवाल?" count chips: 10, 20, 30, 50, 100, सभी + custom number input ("अपनी ginti")
 *   - Live expected completion time preview (@ 20s / question)
 *   - "कौन से सवाल?" filter buttons: All, Unattempted, Wrong, Known + Cancel
 */
@Composable
fun SafarQuizFilterOverlay(
    levelTitle: String,
    allCount: Int,
    freshCount: Int,
    wrongCount: Int,
    knownCount: Int,
    fullChapterCount: Int = 0,
    initialPickCount: String = "20",
    selectedDifficulty: String = "all",
    easyCount: Int = 0,
    modCount: Int = 0,
    hardCount: Int = 0,
    onSelectDifficulty: ((String) -> Unit)? = null,
    onPickCustom: ((mode: String, limit: Int, shuffle: Boolean) -> Unit)? = null,
    onPick: (mode: String, limit: Int) -> Unit,
    onPlayFullChapter: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    var selectedCountStr by remember(initialPickCount) { mutableStateOf(initialPickCount.ifBlank { "20" }) }
    var customInput by remember { mutableStateOf("") }
    var shuffleOrder by remember { mutableStateOf(true) }

    fun resolveLimit(available: Int): Int {
        if (available <= 0) return 0
        if (selectedCountStr == "सभी") return available
        val n = selectedCountStr.toIntOrNull() ?: 20
        return n.coerceIn(1, available)
    }

    fun emitPick(mode: String, limit: Int) {
        if (onPickCustom != null) {
            onPickCustom(mode, limit, shuffleOrder)
        } else {
            onPick(mode, limit)
        }
    }

    val previewCount = resolveLimit(allCount)
    val previewEta = formatSafarEta(previewCount * 20)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg.copy(alpha = 0.97f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 18.dp, vertical = 28.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState())
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(top = 12.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (levelTitle.isNotBlank()) {
                Text(
                    text = levelTitle,
                    color = SafarColors.Accent,
                    fontSize = (14f * zoom).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "कितने सवाल?",
                color = SafarColors.Ink,
                fontSize = (20f * zoom).sp,
                fontWeight = FontWeight.Black,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("10", "20", "30", "50", "100", "सभी").forEach { v ->
                    val on = selectedCountStr == v
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (on) SafarColors.Accent else SafarColors.Card,
                        border = BorderStroke(1.dp, if (on) SafarColors.Accent else SafarColors.Border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                selectedCountStr = v
                                customInput = ""
                            }
                            .testTag("filter_count_$v"),
                    ) {
                        Text(
                            text = v,
                            color = if (on) SafarColors.AccentInk else SafarColors.Ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                }
            }
            OutlinedTextField(
                value = customInput,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(4)
                    customInput = digits
                    if ((digits.toIntOrNull() ?: 0) > 0) {
                        selectedCountStr = digits
                    }
                },
                placeholder = { Text("अपनी संख्या लिखें (जैसे 15, 25)", color = SafarColors.Muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SafarColors.Card,
                    unfocusedContainerColor = SafarColors.Card,
                    focusedBorderColor = SafarColors.Accent,
                    unfocusedBorderColor = SafarColors.Border,
                    focusedTextColor = SafarColors.Ink,
                    unfocusedTextColor = SafarColors.Ink,
                    cursorColor = SafarColors.Accent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // Optional Difficulty + Shuffle Order row
            if (onSelectDifficulty != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SafarToolPill(
                        label = "सभी स्तर",
                        highlight = selectedDifficulty == "all",
                        tag = "overlay_diff_all",
                        onClick = { onSelectDifficulty("all") },
                    )
                    if (easyCount > 0) {
                        SafarToolPill(
                            label = "🟢 Easy ($easyCount)",
                            highlight = selectedDifficulty == "easy",
                            tag = "overlay_diff_easy",
                            onClick = { onSelectDifficulty("easy") },
                        )
                    }
                    if (modCount > 0) {
                        SafarToolPill(
                            label = "🟡 Mod ($modCount)",
                            highlight = selectedDifficulty == "mod",
                            tag = "overlay_diff_mod",
                            onClick = { onSelectDifficulty("mod") },
                        )
                    }
                    if (hardCount > 0) {
                        SafarToolPill(
                            label = "🔴 Hard ($hardCount)",
                            highlight = selectedDifficulty == "hard",
                            tag = "overlay_diff_hard",
                            onClick = { onSelectDifficulty("hard") },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SafarColors.Pill,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "⏳ $previewCount Qs",
                            color = SafarColors.Muted,
                            fontSize = (13f * zoom).sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "~$previewEta",
                            color = SafarColors.Accent,
                            fontSize = (13.5f * zoom).sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                SafarToolPill(
                    label = if (shuffleOrder) "🔀 मिक्स ON" else "➡️ क्रम से",
                    highlight = shuffleOrder,
                    tag = "overlay_shuffle_toggle",
                    onClick = { shuffleOrder = !shuffleOrder },
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "कौन से सवाल?",
                color = SafarColors.Ink,
                fontSize = (20f * zoom).sp,
                fontWeight = FontWeight.Black,
            )
            val allLim = resolveLimit(allCount)
            val freshLim = resolveLimit(freshCount)
            val wrongLim = resolveLimit(wrongCount)
            val knownLim = resolveLimit(knownCount)

            SafarColorPillButton(
                text = "📚 All · $allLim / $allCount (~${formatSafarEta(allLim * 20)})",
                bgColor = SafarColors.Card,
                enabled = allCount > 0,
                heightDp = 56,
                tag = "filter_all",
                onClick = { emitPick("all", allLim) },
            )
            SafarColorPillButton(
                text = "🆕 Unattempted · $freshLim / $freshCount",
                bgColor = SafarColors.Card,
                enabled = freshCount > 0,
                heightDp = 56,
                tag = "filter_fresh",
                onClick = { emitPick("fresh", freshLim) },
            )
            SafarColorPillButton(
                text = "❌ Wrong · $wrongLim / $wrongCount",
                bgColor = SafarColors.Card,
                enabled = wrongCount > 0,
                heightDp = 56,
                tag = "filter_wrong",
                onClick = { emitPick("wrong", wrongLim) },
            )
            SafarColorPillButton(
                text = "✅ Known · $knownLim / $knownCount",
                bgColor = SafarColors.Card,
                enabled = knownCount > 0,
                heightDp = 56,
                tag = "filter_known",
                onClick = { emitPick("known", knownLim) },
            )
            if (onPlayFullChapter != null && fullChapterCount > allCount) {
                SafarWhitePillButton(
                    text = "📚 पूरा अध्याय ($fullChapterCount Qs · ~${formatSafarEta(fullChapterCount * 20)})",
                    onClick = onPlayFullChapter,
                    tag = "filter_full_chapter",
                )
            }
            SafarColorPillButton(
                text = "Cancel",
                bgColor = SafarColors.Pill,
                heightDp = 50,
                tag = "filter_cancel",
                onClick = onDismiss,
            )
        }
    }
}

enum class SafarWebTab(val label: String) {
    HOME("🏠 आज"),
    READ("📖 पढ़ें"),
    PRACTICE("🎯 अभ्यास"),
    LIBRARY("🔎 लाइब्रेरी"),
}

/**
 * Sticky Web Workspace Topbar matching docs/index.html (.topbar + .navtabs + .top-prog):
 * - Gradient Brand Title ("📚 SSC मास्टर") + Saved status pill
 * - Action pills: Sync, Theme icon button (1-tap cycle), ⚙️ Customizer Studio, Streak 🔥
 * - 4-column segmented NavTabs (🏠 आज | 📖 पढ़ें | 🎯 अभ्यास | 🔎 लाइब्रेरी)
 * - Slim 4.dp overall mastery progress bar
 */
@Composable
fun SafarWebTopBar(
    activeTab: SafarWebTab,
    solvedCount: Int,
    masteredCount: Int,
    totalCount: Int,
    streakDays: Int,
    isSyncing: Boolean,
    themeMode: SafarThemeMode,
    onSelectTab: (SafarWebTab) -> Unit,
    onOpenSavedProgress: () -> Unit,
    onOpenSync: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenCustomizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoom = LocalSafarZoom.current
    val masteryFrac = if (totalCount > 0) (masteredCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        color = SafarColors.Bg,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 860.dp)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Row 1: Brand + Saved Pill + Tool Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "📚 SSC मास्टर",
                    style = TextStyle(
                        brush = SafarColors.AccentBrush,
                        fontSize = (18.5f * zoom).sp,
                        fontWeight = FontWeight.Black,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("web_brand_title"),
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SafarColors.OkDark,
                    border = BorderStroke(1.dp, SafarColors.OkOutline.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenSavedProgress)
                        .testTag("web_saved_status_pill"),
                ) {
                    Text(
                        text = "💾 $solvedCount",
                        color = SafarColors.OkOutline,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, if (isSyncing) SafarColors.Accent else SafarColors.Border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenSync)
                        .testTag("web_sync_btn"),
                ) {
                    Text(
                        text = if (isSyncing) "⏳" else "☁️",
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onCycleTheme)
                        .testTag("web_theme_cycle_btn"),
                ) {
                    Text(
                        text = themeMode.icon,
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenCustomizer)
                        .testTag("web_customizer_btn"),
                ) {
                    Text(
                        text = "🎨",
                        fontSize = 13.5.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Gold.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "🔥$streakDays",
                        color = SafarColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("safar_streak_badge"),
                    )
                }
            }

            // Row 2: Web 4-Tab NavBar (.navtabs)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SafarColors.Card,
                border = BorderStroke(1.dp, SafarColors.Border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SafarWebTab.entries.forEach { tab ->
                        val active = activeTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .then(
                                    if (active) Modifier.background(SafarColors.AccentBrush)
                                    else Modifier.background(Color.Transparent)
                                )
                                .clickable { onSelectTab(tab) }
                                .testTag("web_nav_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                color = if (active) Color.White else SafarColors.Muted,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                }
            }

            // Row 3: Slim top progress bar (.top-prog)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SafarColors.Pill),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(masteryFrac)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(SafarColors.ProgressBrush),
                )
            }
        }
    }
}

/**
 * Full Web-style Theme Studio & Customizer Dialog matching docs/index.html `openCustomizer()`:
 * - Offline Language toggle (HI / HI+EN / EN)
 * - 12 Curated Themes with mini color preview chips (bg, card, accent, accent2)
 * - 6 Accent Gradient Swatches (circular .swatch previews)
 * - Text Size slider + A− / % / A+
 * - Quick actions (PDF Reader, Sync & Settings, Reset Default)
 */
@Composable
fun SafarCustomizerDialog(
    themeMode: SafarThemeMode,
    accentPreset: SafarAccentPreset,
    zoom: Float,
    lang: String,
    onSelectTheme: (SafarThemeMode) -> Unit,
    onSelectAccent: (SafarAccentPreset) -> Unit,
    onSetZoom: (Float) -> Unit,
    onSelectLang: (String) -> Unit,
    onResetDefault: () -> Unit,
    onOpenPdf: () -> Unit,
    onOpenSync: () -> Unit,
    onDismiss: () -> Unit,
) {
    val zoomPct = (zoom * 100f).roundToInt()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = SafarColors.Card,
            border = BorderStroke(1.5.dp, SafarColors.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 540.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "🎨 Theme & Reading Studio",
                        color = SafarColors.Ink,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Surface(
                        shape = CircleShape,
                        color = SafarColors.Pill,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .testTag("customizer_close_btn"),
                    ) {
                        Box(
                            modifier = Modifier.padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Customizer",
                                tint = SafarColors.Ink,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // 1. Language
                Text(
                    text = "LANGUAGE",
                    color = SafarColors.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("hi" to "हिन्दी", "bi" to "हिं + English", "en" to "English").forEach { (code, label) ->
                        val active = lang == code
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) SafarColors.Accent else SafarColors.Pill,
                            border = BorderStroke(1.dp, if (active) SafarColors.Accent else SafarColors.Border),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectLang(code) }
                                .testTag("customizer_lang_$code"),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 11.dp)) {
                                Text(
                                    text = label,
                                    color = if (active) SafarColors.AccentInk else SafarColors.Ink,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // 2. All 12 Curated Themes with live Color Swatch Preview Cards
                Text(
                    text = "THEMES (${SafarThemeMode.entries.size} LIGHT & DARK)",
                    color = SafarColors.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                SafarThemeMode.entries.chunked(3).forEach { rowModes ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowModes.forEach { mode ->
                            val preview = SafarPalettes.baseForMode(mode)
                            val active = themeMode == mode
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = preview.card,
                                border = BorderStroke(
                                    width = if (active) 2.dp else 1.dp,
                                    color = if (active) SafarColors.Accent else preview.border,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onSelectTheme(mode) }
                                    .testTag("customizer_theme_${mode.key}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(11.dp)
                                                    .clip(CircleShape)
                                                    .background(preview.bg),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(11.dp)
                                                    .clip(CircleShape)
                                                    .background(preview.accent),
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(11.dp)
                                                    .clip(CircleShape)
                                                    .background(preview.accent2),
                                            )
                                        }
                                        if (active) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Selected",
                                                tint = preview.accent,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${mode.icon} ${mode.label}",
                                        color = preview.ink,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        repeat(3 - rowModes.size) { Spacer(Modifier.weight(1f)) }
                    }
                }

                // 3. Gradient Accent Swatches (.swatch)
                Text(
                    text = "ACCENT HIGHLIGHT",
                    color = SafarColors.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SafarAccentPreset.entries.forEach { preset ->
                        val active = accentPreset == preset
                        val c1 = preset.primary ?: SafarPalettes.baseForMode(themeMode).accent
                        val c2 = preset.secondary ?: SafarPalettes.baseForMode(themeMode).accent2
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectAccent(preset) }
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("customizer_accent_${preset.key}"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(c1, c2)))
                                    .then(
                                        if (active) Modifier.padding(2.dp) else Modifier
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (active) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = preset.label,
                                        tint = if (preset == SafarAccentPreset.AMBER) Color(0xFF2B1600) else Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = preset.label,
                                color = if (active) SafarColors.Accent else SafarColors.Muted,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // 4. Font Size Slider + A- / A+
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "TEXT SIZE",
                        color = SafarColors.Muted,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "$zoomPct%",
                        color = SafarColors.Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SafarColors.Pill,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSetZoom((zoom - 0.1f).coerceIn(0.8f, 1.5f)) }
                            .testTag("customizer_zoom_out"),
                    ) {
                        Text(
                            text = "A−",
                            color = SafarColors.Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                    Slider(
                        value = zoom,
                        onValueChange = onSetZoom,
                        valueRange = 0.8f..1.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = SafarColors.Accent,
                            activeTrackColor = SafarColors.Accent,
                            inactiveTrackColor = SafarColors.Pill,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SafarColors.Pill,
                        border = BorderStroke(1.dp, SafarColors.Border),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSetZoom((zoom + 0.1f).coerceIn(0.8f, 1.5f)) }
                            .testTag("customizer_zoom_in"),
                    ) {
                        Text(
                            text = "A+",
                            color = SafarColors.Ink,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }

                // 5. Utility Footer Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SafarColorPillButton(
                        text = "📄 PDF",
                        bgColor = SafarColors.Pill,
                        heightDp = 48,
                        tag = "customizer_pdf_btn",
                        onClick = {
                            onDismiss()
                            onOpenPdf()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SafarColorPillButton(
                        text = "☁️ Sync",
                        bgColor = SafarColors.Pill,
                        heightDp = 48,
                        tag = "customizer_sync_btn",
                        onClick = {
                            onDismiss()
                            onOpenSync()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SafarColorPillButton(
                        text = "↺ Reset",
                        bgColor = SafarColors.Pill,
                        heightDp = 48,
                        tag = "customizer_reset_btn",
                        onClick = onResetDefault,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun iconForTab(tab: SafarMainTab): ImageVector = when (tab) {
    SafarMainTab.HOME -> Icons.Rounded.Home
    SafarMainTab.SEEKHEIN -> Icons.Rounded.MenuBook
    SafarMainTab.PYQ -> Icons.Rounded.HistoryEdu
    SafarMainTab.REVISION -> Icons.Rounded.Bookmarks
    SafarMainTab.TEST -> Icons.Rounded.FactCheck
}

/**
 * Calm, clutter-free top bar with single-accent brand, offline status, bilingual switch, theme toggle, and backup trigger.
 */
@Composable
fun SafarCleanTopBar(
    title: String = "Mera Safar",
    lang: String,
    themeMode: SafarThemeMode,
    isSyncing: Boolean = false,
    syncStatusText: String? = null,
    syncStatusColor: Color? = null,
    onToggleLang: () -> Unit,
    onCycleTheme: () -> Unit,
    onOpenBackup: () -> Unit,
) {
    Surface(
        color = SafarColors.Bg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = SafarColors.Ink,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("safar_brand_title"),
                    )
                    Text(
                        text = when {
                            isSyncing -> "⏳ Syncing with Cloud…"
                            !syncStatusText.isNullOrBlank() -> syncStatusText
                            else -> "Offline Ready · Progress Saved"
                        },
                        color = when {
                            isSyncing -> SafarColors.Accent
                            syncStatusColor != null -> syncStatusColor
                            else -> SafarColors.Muted
                        },
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("safar_sync_status"),
                    )
                }
                SafarToolPill(
                    label = when (lang) { "en" -> "EN"; "bi" -> "HI+EN"; else -> "HI" },
                    highlight = lang == "bi",
                    onClick = onToggleLang,
                    tag = "topbar_lang_btn",
                )
                SafarToolPill(
                    label = "${themeMode.icon} Theme",
                    highlight = themeMode != SafarThemeMode.LIGHT,
                    onClick = onCycleTheme,
                    tag = "topbar_theme_btn",
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SafarColors.Card,
                    border = BorderStroke(1.dp, SafarColors.Border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenBackup)
                        .testTag("topbar_backup_btn"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SaveAlt,
                            contentDescription = "Backup and Sync",
                            tint = SafarColors.Accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Backup",
                            color = SafarColors.Ink,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SafarColors.Border),
            )
        }
    }
}

/**
 * Clean bottom menu for Phone screens (< 900.dp).
 */
@Composable
fun SafarBottomNavBar(
    activeTab: SafarMainTab,
    onSelectTab: (SafarMainTab) -> Unit,
) {
    Surface(
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SafarMainTab.entries.forEach { tab ->
                val active = activeTab == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) SafarColors.SelBg else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 7.dp, horizontal = 2.dp)
                        .testTag(tab.tag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = iconForTab(tab),
                        contentDescription = tab.labelHi,
                        tint = if (active) SafarColors.Accent else SafarColors.Muted,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = tab.labelHi,
                        color = if (active) SafarColors.Accent else SafarColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Clean left side menu for Laptop / Tablet screens (>= 900.dp).
 */
@Composable
fun SafarSideNavRail(
    activeTab: SafarMainTab,
    onSelectTab: (SafarMainTab) -> Unit,
    onOpenBackup: () -> Unit,
) {
    Surface(
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = Modifier
            .width(216.dp)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Mera Safar",
                color = SafarColors.Ink,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
            Text(
                text = "SSC · RRB NTPC",
                color = SafarColors.Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(10.dp))

            SafarMainTab.entries.forEach { tab ->
                val active = activeTab == tab
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) SafarColors.SelBg else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("rail_${tab.tag}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = iconForTab(tab),
                        contentDescription = tab.labelHi,
                        tint = if (active) SafarColors.Accent else SafarColors.Muted,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = tab.labelHi,
                        color = if (active) SafarColors.Accent else SafarColors.Ink,
                        fontSize = 15.5.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SafarColors.Pill,
                border = BorderStroke(1.dp, SafarColors.Border),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenBackup)
                    .testTag("rail_backup_btn"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SaveAlt,
                        contentDescription = "Backup and Sync",
                        tint = SafarColors.Accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Backup & Sync",
                        color = SafarColors.Ink,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}


