package com.example.ui.safar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AtelierShapes
import com.example.ui.theme.AtelierTypography

/**
 * Exact visual design system derived from Mera_Safar_Full__6__1a36d4a1.html ("मेरा सफ़र").
 */
object SafarColors {
    val Bg = Color(0xFF1C0B3A)          // Deep royal purple
    val BgNavy = Color(0xFF0B2A4A)      // Midnight navy gradient bottom
    val Card = Color(0xFF291A4F)        // Surface card
    val Pill = Color(0xFF35265E)        // Nav bar & chip surface
    val Border = Color(0xFF47376F)      // Textarea / pill border
    val NodeLocked = Color(0xFF2E3858)  // Locked map circle
    val SegTrack = Color(0xFF3D2F5E)    // Unfilled quiz segment

    val Ink = Color(0xFFFFFFFF)
    val Muted = Color(0xFFC9C2E6)

    val Gold = Color(0xFFFFD166)        // Current node, streak, stars
    val GoldInk = Color(0xFF3D2A00)

    val Mint = Color(0xFF06D6A0)        // Completed node, progress fill
    val MintInk = Color(0xFF06251C)
    val OkDark = Color(0xFF078C69)      // Selected correct answer block
    val OkOutline = Color(0xFF6FFFD2)

    val BadDark = Color(0xFFB4233F)     // Selected wrong answer block
    val BadOutline = Color(0xFFFF9AAB)

    val Pink = Color(0xFFEF476F)
    val Cyan = Color(0xFF118AB2)
    val Orange = Color(0xFFF78C2B)
    val OrangeDeep = Color(0xFFC96A12)
    val Purple = Color(0xFF7B5CD6)

    val WorldColors = listOf(Pink, Cyan, Orange, Purple)
    val FeatureColors = listOf(Pink, Cyan, OrangeDeep, Purple)
    val OptionColors = listOf(Pink, Cyan, Orange, Purple)

    val HomeGradient: Brush
        get() = Brush.verticalGradient(listOf(Bg, BgNavy))
}

val LocalSafarZoom = compositionLocalOf { 1.0f }

val SafarColorScheme = darkColorScheme(
    primary = SafarColors.Gold,
    onPrimary = SafarColors.GoldInk,
    primaryContainer = SafarColors.Pill,
    onPrimaryContainer = SafarColors.Ink,
    secondary = SafarColors.Mint,
    onSecondary = SafarColors.MintInk,
    secondaryContainer = SafarColors.OkDark,
    onSecondaryContainer = SafarColors.Ink,
    tertiary = SafarColors.Purple,
    onTertiary = SafarColors.Ink,
    background = SafarColors.Bg,
    onBackground = SafarColors.Ink,
    surface = SafarColors.Card,
    onSurface = SafarColors.Ink,
    surfaceVariant = SafarColors.Pill,
    onSurfaceVariant = SafarColors.Muted,
    outline = SafarColors.Border,
    outlineVariant = SafarColors.SegTrack,
    error = SafarColors.Pink,
    onError = SafarColors.Ink,
    errorContainer = SafarColors.BadDark,
    onErrorContainer = SafarColors.Ink,
)

@Composable
fun SafarTheme(
    zoom: Float = 1.0f,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalSafarZoom provides zoom.coerceIn(0.8f, 1.5f)) {
        MaterialTheme(
            colorScheme = SafarColorScheme,
            typography = AtelierTypography,
            shapes = AtelierShapes,
            content = content,
        )
    }
}

fun safarCleanName(raw: String): String =
    raw.replace(Regex("^[\\p{So}\\p{Cs}\\uFE0F\\u200D\\s]+"), "").trim().ifBlank { raw.trim() }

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
        shape = RoundedCornerShape(999.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = SafarColors.Ink,
            contentColor = SafarColors.Bg,
            disabledContainerColor = SafarColors.Pill,
            disabledContentColor = SafarColors.Muted,
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text = text,
            fontSize = (18f * zoom).sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SafarColorPillButton(
    text: String,
    bgColor: Color,
    contentColor: Color = SafarColors.Ink,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    heightDp: Int = 56,
    tag: String? = null,
) {
    val zoom = LocalSafarZoom.current
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bgColor,
            contentColor = contentColor,
            disabledContainerColor = bgColor.copy(alpha = 0.35f),
            disabledContentColor = contentColor.copy(alpha = 0.5f),
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text = text,
            fontSize = (17.5f * zoom).sp,
            fontWeight = FontWeight.ExtraBold,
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
        shape = RoundedCornerShape(999.dp),
        color = if (highlight) SafarColors.Gold else SafarColors.Pill,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = SafarColors.Ink),
                onClick = onClick,
            )
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text = label,
            color = if (highlight) SafarColors.GoldInk else SafarColors.Ink,
            fontSize = (13.5f * zoom).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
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
        Box(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(44.dp)
                .clip(CircleShape)
                .background(SafarColors.Pill)
                .clickable(onClick = onBack)
                .testTag("safar_back_btn"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "‹",
                color = SafarColors.Ink,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = title,
            color = SafarColors.Ink,
            fontSize = (19f * zoom).sp,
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
                fontSize = (15.5f * zoom).sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * Exact floating translucent bottom pill navigation bar from Mera_Safar_Full__6__1a36d4a1.html,
 * with quick PDF Reader button included per user request.
 */
@Composable
fun SafarFloatingNavBar(
    onBack: () -> Unit,
    onHome: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onOpenPdf: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = SafarColors.Pill.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, SafarColors.Border),
            modifier = Modifier
                .shadow(14.dp, RoundedCornerShape(999.dp)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                NavPillItem("‹", "Back", onBack, "nav_back")
                NavPillItem("⌂", "Home", onHome, "nav_home")
                NavPillItem("A−", "Smaller", onZoomOut, "nav_zoom_out", smallFont = true)
                NavPillItem("A+", "Larger", onZoomIn, "nav_zoom_in", smallFont = true)
                NavPillItem("PDF", "PDF Reader", onOpenPdf, "nav_pdf", accent = true, smallFont = true)
            }
        }
    }
}

@Composable
private fun NavPillItem(
    label: String,
    desc: String,
    onClick: () -> Unit,
    tag: String,
    accent: Boolean = false,
    smallFont: Boolean = false,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(46.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (accent) SafarColors.Gold else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = if (accent) 14.dp else 13.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (accent) SafarColors.GoldInk else SafarColors.Ink,
            fontSize = if (smallFont) 15.sp else 22.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

/**
 * Centered compact question-filter modal showing the exact chapter & level,
 * with dim backdrop dismiss and a toggle to start levels directly without asking every time.
 */
@Composable
fun SafarQuizFilterOverlay(
    levelTitle: String,
    allCount: Int,
    freshCount: Int,
    wrongCount: Int,
    knownCount: Int,
    fullChapterCount: Int = 0,
    skipNextTime: Boolean,
    onToggleSkipNextTime: () -> Unit,
    onPick: (String) -> Unit,
    onPlayFullChapter: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val zoom = LocalSafarZoom.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SafarColors.Bg.copy(alpha = 0.80f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .padding(horizontal = 20.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = SafarColors.Card,
            border = BorderStroke(1.5.dp, SafarColors.Border),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .shadow(20.dp, RoundedCornerShape(28.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (levelTitle.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = SafarColors.Pill,
                    ) {
                        Text(
                            text = levelTitle,
                            color = SafarColors.Gold,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }
                Text(
                    text = "कौन से सवाल?",
                    color = SafarColors.Ink,
                    fontSize = (22f * zoom).sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(2.dp))
                SafarColorPillButton(
                    text = "All · $allCount",
                    bgColor = SafarColors.Purple,
                    enabled = allCount > 0,
                    heightDp = 52,
                    tag = "filter_all",
                    onClick = { onPick("all") },
                )
                SafarColorPillButton(
                    text = "Unattempted · $freshCount",
                    bgColor = SafarColors.Cyan,
                    enabled = freshCount > 0,
                    heightDp = 52,
                    tag = "filter_fresh",
                    onClick = { onPick("fresh") },
                )
                SafarColorPillButton(
                    text = "Wrong · $wrongCount",
                    bgColor = SafarColors.Pink,
                    enabled = wrongCount > 0,
                    heightDp = 52,
                    tag = "filter_wrong",
                    onClick = { onPick("wrong") },
                )
                SafarColorPillButton(
                    text = "Known · $knownCount",
                    bgColor = SafarColors.OkDark,
                    enabled = knownCount > 0,
                    heightDp = 52,
                    tag = "filter_known",
                    onClick = { onPick("known") },
                )
                if (onPlayFullChapter != null && fullChapterCount > allCount) {
                    SafarWhitePillButton(
                        text = "📚 पूरा अध्याय खेलें ($fullChapterCount Qs)",
                        onClick = onPlayFullChapter,
                        tag = "filter_full_chapter",
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (skipNextTime) SafarColors.Mint.copy(alpha = 0.2f) else SafarColors.Pill,
                    border = BorderStroke(1.dp, if (skipNextTime) SafarColors.Mint else SafarColors.Border),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onToggleSkipNextTime)
                        .testTag("filter_skip_toggle"),
                ) {
                    Text(
                        text = if (skipNextTime) "✓ अगली बार सीधे All शुरू होगा" else "☐ अगली बार यह न पूछें (Direct Start)",
                        color = if (skipNextTime) SafarColors.Mint else SafarColors.Muted,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    )
                }
                SafarColorPillButton(
                    text = "Cancel",
                    bgColor = SafarColors.Pill,
                    heightDp = 48,
                    tag = "filter_cancel",
                    onClick = onDismiss,
                )
            }
        }
    }
}
