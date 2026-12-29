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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AtelierShapes
import com.example.ui.theme.AtelierTypography

enum class SafarThemeMode(val key: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SEPIA("sepia", "Sepia");

    fun next(): SafarThemeMode = when (this) {
        DARK -> LIGHT
        LIGHT -> SEPIA
        SEPIA -> DARK
    }

    companion object {
        fun fromKey(raw: String?): SafarThemeMode =
            entries.firstOrNull { it.key == raw } ?: DARK
    }
}

data class SafarPalette(
    val mode: SafarThemeMode,
    val bg: Color,
    val card: Color,
    val pill: Color,
    val border: Color,
    val nodeLocked: Color,
    val segTrack: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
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
 * Exact visual palette tokens from Mera_Safar_v32__1__0b9647e3.html (#skin, .th-light, .th-sepia).
 */
object SafarPalettes {
    val Dark = SafarPalette(
        mode = SafarThemeMode.DARK,
        bg = Color(0xFF0D1117),
        card = Color(0xFF171D26),
        pill = Color(0xFF232B36),
        border = Color(0xFF2B3340),
        nodeLocked = Color(0xFF232B36),
        segTrack = Color(0xFF232B36),
        ink = Color(0xFFEEF2F7),
        muted = Color(0xFFAAB4C3),
        accent = Color(0xFF8FB4FF),
        accentInk = Color(0xFF08111F),
        gold = Color(0xFFFFD166),
        goldInk = Color(0xFF3D2A00),
        mint = Color(0xFF06D6A0),
        mintInk = Color(0xFF06251C),
        okDark = Color(0xFF122A22),
        okOutline = Color(0xFF66D9A8),
        badDark = Color(0xFF331A20),
        badOutline = Color(0xFFFF7A85),
        selBg = Color(0xFF1B2440),
        heatEmpty = Color(0x22FFFFFF),
        heatLow = Color(0xFF245246),
        heatMid = Color(0xFF2F8F6D),
        heatHigh = Color(0xFF06D6A0),
        isDark = true,
    )

    val Light = SafarPalette(
        mode = SafarThemeMode.LIGHT,
        bg = Color(0xFFFFFFFF),
        card = Color(0xFFFFFFFF),
        pill = Color(0xFFF1F4F9),
        border = Color(0xFFCFD5E3),
        nodeLocked = Color(0xFFE2E8F0),
        segTrack = Color(0xFFE2E8F0),
        ink = Color(0xFF1B2130),
        muted = Color(0xFF5B6578),
        accent = Color(0xFF3B5BB5),
        accentInk = Color(0xFFFFFFFF),
        gold = Color(0xFFF5B72E),
        goldInk = Color(0xFF2B1C00),
        mint = Color(0xFF06B486),
        mintInk = Color(0xFF06251C),
        okDark = Color(0xFFD9F3E6),
        okOutline = Color(0xFF159A5D),
        badDark = Color(0xFFFBE0E3),
        badOutline = Color(0xFFDC2626),
        selBg = Color(0xFFE7EEFF),
        heatEmpty = Color(0xFFEAEEF5),
        heatLow = Color(0xFFCDE9DF),
        heatMid = Color(0xFF53BA94),
        heatHigh = Color(0xFF06B486),
        isDark = false,
    )

    val Sepia = SafarPalette(
        mode = SafarThemeMode.SEPIA,
        bg = Color(0xFFF6ECD6),
        card = Color(0xFFFFF8E8),
        pill = Color(0xFFEFE3C7),
        border = Color(0xFFCFD5E3),
        nodeLocked = Color(0xFFE1D5B9),
        segTrack = Color(0xFFE1D5B9),
        ink = Color(0xFF1B2130),
        muted = Color(0xFF635846),
        accent = Color(0xFF8A5A19),
        accentInk = Color(0xFFFFFFFF),
        gold = Color(0xFFD9901A),
        goldInk = Color(0xFF2B1C00),
        mint = Color(0xFF159A5D),
        mintInk = Color(0xFF06251C),
        okDark = Color(0xFFD9F3E6),
        okOutline = Color(0xFF15803D),
        badDark = Color(0xFFFBE0E3),
        badOutline = Color(0xFFB91C1C),
        selBg = Color(0xFFF1E3C2),
        heatEmpty = Color(0xFFE4D8BC),
        heatLow = Color(0xFFDCE6CB),
        heatMid = Color(0xFF72B588),
        heatHigh = Color(0xFF15803D),
        isDark = false,
    )

    fun forMode(mode: SafarThemeMode): SafarPalette = when (mode) {
        SafarThemeMode.DARK -> Dark
        SafarThemeMode.LIGHT -> Light
        SafarThemeMode.SEPIA -> Sepia
    }
}

/**
 * Reactive theme-aware color facade matching Mera_Safar_v32__1__0b9647e3.html (#skin).
 * All existing ui/safar screens automatically follow Dark / Light / Sepia switching.
 */
object SafarColors {
    var currentPalette by mutableStateOf(SafarPalettes.Dark)
        private set

    fun applyTheme(mode: SafarThemeMode) {
        currentPalette = SafarPalettes.forMode(mode)
    }

    val Bg: Color get() = currentPalette.bg
    val BgNavy: Color get() = currentPalette.bg
    val Card: Color get() = currentPalette.card
    val Pill: Color get() = currentPalette.pill
    val Border: Color get() = currentPalette.border
    val NodeLocked: Color get() = currentPalette.nodeLocked
    val SegTrack: Color get() = currentPalette.segTrack

    val Ink: Color get() = currentPalette.ink
    val Muted: Color get() = currentPalette.muted

    val Accent: Color get() = currentPalette.accent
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
    content: @Composable () -> Unit,
) {
    val palette = SafarPalettes.forMode(themeMode)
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
                    text = "थीम (Theme)",
                    color = SafarColors.Muted,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SafarThemeMode.entries.forEach { mode ->
                        val active = themeMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) SafarColors.Accent else SafarColors.Pill,
                            border = BorderStroke(1.dp, if (active) SafarColors.Accent else SafarColors.Border),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectTheme(mode) }
                                .testTag("quick_theme_${mode.key}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp),
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (active) SafarColors.AccentInk else SafarColors.Ink,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                            }
                        }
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
