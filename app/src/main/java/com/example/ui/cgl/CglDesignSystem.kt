package com.example.ui.cgl

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AtelierShapes
import com.example.ui.theme.AtelierTypography

data class CglPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceGlass: Color,
    val surfaceElevated: Color,
    val border: Color,
    val borderHighlight: Color,
    val primary: Color,
    val secondary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val text: Color,
    val textMuted: Color,
    val textDim: Color,
    val onPrimary: Color,
    val track: Color,
)

data class CglThemePreset(
    val id: String,
    val name: String,
    val tagline: String,
    val darkBg: Long,
    val darkSurface: Long,
    val darkElevated: Long,
    val darkBorder: Long,
    val darkText: Long,
    val lightBg: Long,
    val lightSurface: Long,
    val lightElevated: Long,
    val lightBorder: Long,
    val lightText: Long,
    val primaryDark: Long,
    val primaryLight: Long,
    val secondary: Long,
)

val CglThemePresets: List<CglThemePreset> = listOf(
    CglThemePreset("dark_academia", "Dark Academia", "Violet & slate", 0xFF111827, 0xFF1E293B, 0xFF263349, 0xFF334155, 0xFFE2E8F0, 0xFFF3F6FB, 0xFFFFFFFF, 0xFFEEF2F8, 0xFFD5DFEE, 0xFF0F172A, 0xFF8B5CF6, 0xFF7C3AED, 0xFF3B82F6),
    CglThemePreset("midnight_slate", "Midnight Slate", "Crisp indigo", 0xFF0B1120, 0xFF151E32, 0xFF1E2A44, 0xFF2D3C5E, 0xFFE5ECF6, 0xFFF1F5F9, 0xFFFFFFFF, 0xFFE2E8F0, 0xFFCBD5E1, 0xFF0F172A, 0xFF6366F1, 0xFF4F46E5, 0xFF0EA5E9),
    CglThemePreset("forest_scholar", "Forest Scholar", "Calm emerald", 0xFF0D1B17, 0xFF142822, 0xFF1B362E, 0xFF2A4A40, 0xFFE3F2EC, 0xFFF1F8F5, 0xFFFFFFFF, 0xFFE3F0EA, 0xFFC5DBD0, 0xFF0F261F, 0xFF10B981, 0xFF059669, 0xFF14B8A6),
    CglThemePreset("royal_indigo", "Royal Indigo", "Deep library", 0xFF121226, 0xFF1C1C38, 0xFF26264B, 0xFF373766, 0xFFEBECFA, 0xFFF4F3FF, 0xFFFFFFFF, 0xFFE8E6FA, 0xFFD0CCF0, 0xFF1A173B, 0xFFA78BFA, 0xFF6D28D9, 0xFF60A5FA),
    CglThemePreset("oceanic_ink", "Oceanic Ink", "Focus cyan", 0xFF0C1821, 0xFF132534, 0xFF1B3347, 0xFF28465E, 0xFFE0F2FE, 0xFFF0F9FF, 0xFFFFFFFF, 0xFFE0F2FE, 0xFFBAE6FD, 0xFF082F49, 0xFF0EA5E9, 0xFF0284C7, 0xFF38BDF8),
    CglThemePreset("warm_sepia", "Warm Sepia", "Paper comfort", 0xFF1C1712, 0xFF29211A, 0xFF362B22, 0xFF4D3E31, 0xFFF5EBDC, 0xFFFAF6EE, 0xFFFFFDF9, 0xFFF1E8D8, 0xFFDDD0BA, 0xFF2D2218, 0xFFD97706, 0xFFB45309, 0xFFEA580C),
    CglThemePreset("solar_amber", "Solar Amber", "Golden grit", 0xFF17130C, 0xFF241E14, 0xFF32291C, 0xFF483B28, 0xFFFEF3C7, 0xFFFFFBEB, 0xFFFFFFFF, 0xFFFEF3C7, 0xFFFDE68A, 0xFF352208, 0xFFF59E0B, 0xFFD97706, 0xFFF97316),
    CglThemePreset("rosewood", "Rosewood", "Warm berry", 0xFF1A1218, 0xFF281B25, 0xFF362532, 0xFF4E3648, 0xFFFCE7F3, 0xFFFDF2F8, 0xFFFFFFFF, 0xFFFCE7F3, 0xFFFBCFE8, 0xFF3B0F2A, 0xFFEC4899, 0xFFDB2777, 0xFFA855F7),
    CglThemePreset("graphite_min", "Graphite Minimal", "Pure focus", 0xFF141619, 0xFF1F2227, 0xFF2A2E35, 0xFF3B404A, 0xFFE5E7EB, 0xFFF5F5F7, 0xFFFFFFFF, 0xFFECEEF2, 0xFFD6DAE2, 0xFF18181B, 0xFF3B82F6, 0xFF2563EB, 0xFF64748B),
    CglThemePreset("arctic_paper", "Arctic Paper", "Ultra crisp", 0xFF101920, 0xFF182630, 0xFF213442, 0xFF314B5D, 0xFFE6F4FA, 0xFFF7FAFC, 0xFFFFFFFF, 0xFFEDF2F7, 0xFFCBD5E0, 0xFF1A202C, 0xFF06B6D4, 0xFF0891B2, 0xFF3B82F6),
)

val CglAccentSwatches: List<Pair<String, Long>> = listOf(
    "Preset" to 0L,
    "Violet" to 0xFF8B5CF6,
    "Blue" to 0xFF3B82F6,
    "Emerald" to 0xFF10B981,
    "Amber" to 0xFFF59E0B,
    "Rose" to 0xFFEC4899,
    "Cyan" to 0xFF06B6D4,
    "Coral" to 0xFFF97316,
    "Indigo" to 0xFF6366F1,
)

fun resolveCglPalette(
    presetId: String = "dark_academia",
    darkTheme: Boolean = true,
    customAccentHex: Long = 0L,
): CglPalette {
    val preset = CglThemePresets.firstOrNull { it.id == presetId } ?: CglThemePresets.first()
    val customColor = customAccentHex.takeIf { it != 0L }?.let { Color(it) }
    val primary = customColor ?: Color(if (darkTheme) preset.primaryDark else preset.primaryLight)
    return if (darkTheme) {
        val surface = Color(preset.darkSurface)
        CglPalette(
            isDark = true,
            bg = Color(preset.darkBg),
            surface = surface,
            surfaceGlass = surface.copy(alpha = 0.88f),
            surfaceElevated = Color(preset.darkElevated),
            border = Color(preset.darkBorder),
            borderHighlight = primary.copy(alpha = 0.40f),
            primary = primary,
            secondary = Color(preset.secondary),
            success = Color(0xFF22C55E),
            warning = Color(0xFFF59E0B),
            danger = Color(0xFFEF4444),
            text = Color(preset.darkText),
            textMuted = Color(preset.darkText).copy(alpha = 0.68f),
            textDim = Color(preset.darkText).copy(alpha = 0.46f),
            onPrimary = Color(0xFFFFFFFF),
            track = Color(preset.darkBg).copy(alpha = 0.85f),
        )
    } else {
        val surface = Color(preset.lightSurface)
        CglPalette(
            isDark = false,
            bg = Color(preset.lightBg),
            surface = surface,
            surfaceGlass = surface.copy(alpha = 0.94f),
            surfaceElevated = Color(preset.lightElevated),
            border = Color(preset.lightBorder),
            borderHighlight = primary.copy(alpha = 0.34f),
            primary = primary,
            secondary = Color(preset.secondary),
            success = Color(0xFF16A34A),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            text = Color(preset.lightText),
            textMuted = Color(preset.lightText).copy(alpha = 0.70f),
            textDim = Color(preset.lightText).copy(alpha = 0.50f),
            onPrimary = Color(0xFFFFFFFF),
            track = Color(preset.lightBorder),
        )
    }
}

val CglDarkPalette = resolveCglPalette("dark_academia", darkTheme = true)
val CglLightPalette = resolveCglPalette("dark_academia", darkTheme = false)

val LocalCglPalette = compositionLocalOf { CglDarkPalette }

object CglColors {
    val current: CglPalette
        @Composable @ReadOnlyComposable get() = LocalCglPalette.current

    val Bg: Color @Composable @ReadOnlyComposable get() = current.bg
    val Surface: Color @Composable @ReadOnlyComposable get() = current.surface
    val SurfaceGlass: Color @Composable @ReadOnlyComposable get() = current.surfaceGlass
    val SurfaceElevated: Color @Composable @ReadOnlyComposable get() = current.surfaceElevated
    val Border: Color @Composable @ReadOnlyComposable get() = current.border
    val BorderHighlight: Color @Composable @ReadOnlyComposable get() = current.borderHighlight
    val Primary: Color @Composable @ReadOnlyComposable get() = current.primary
    val Secondary: Color @Composable @ReadOnlyComposable get() = current.secondary
    val Success: Color @Composable @ReadOnlyComposable get() = current.success
    val Warning: Color @Composable @ReadOnlyComposable get() = current.warning
    val Danger: Color @Composable @ReadOnlyComposable get() = current.danger
    val Text: Color @Composable @ReadOnlyComposable get() = current.text
    val TextMuted: Color @Composable @ReadOnlyComposable get() = current.textMuted
    val TextDim: Color @Composable @ReadOnlyComposable get() = current.textDim
    val OnPrimary: Color @Composable @ReadOnlyComposable get() = current.onPrimary
    val Track: Color @Composable @ReadOnlyComposable get() = current.track
}

@Composable
fun CglTheme(
    darkTheme: Boolean = true,
    presetId: String = "dark_academia",
    customAccentHex: Long = 0L,
    content: @Composable () -> Unit,
) {
    val palette = resolveCglPalette(presetId = presetId, darkTheme = darkTheme, customAccentHex = customAccentHex)
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.secondary,
            onSecondary = Color.White,
            tertiary = palette.success,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.primary,
            onPrimary = palette.onPrimary,
            secondary = palette.secondary,
            onSecondary = Color.White,
            tertiary = palette.success,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textMuted,
            outline = palette.border,
            error = palette.danger,
        )
    }
    CompositionLocalProvider(LocalCglPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AtelierTypography,
            shapes = AtelierShapes,
            content = content,
        )
    }
}

/**
 * Glassmorphic rounded card (18dp radius) tailored to Modern Dark Academia & crisp Light theme.
 */
@Composable
fun CglGlassCard(
    modifier: Modifier = Modifier,
    radius: Dp = 18.dp,
    accent: Color? = null,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = CglColors.current
    val borderColor = when {
        highlighted && accent != null -> accent.copy(alpha = 0.65f)
        highlighted -> p.borderHighlight
        accent != null -> accent.copy(alpha = 0.30f)
        else -> p.border
    }
    val shape = RoundedCornerShape(radius)
    val bgBrush = if (accent != null && p.isDark) {
        Brush.linearGradient(listOf(accent.copy(alpha = 0.14f), p.surfaceGlass))
    } else if (accent != null && !p.isDark) {
        Brush.linearGradient(listOf(accent.copy(alpha = 0.08f), p.surfaceGlass))
    } else {
        Brush.verticalGradient(listOf(p.surfaceGlass, p.surface))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(if (highlighted) 1.3.dp else 1.dp, borderColor), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun CglSectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            color = CglColors.Text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                color = CglColors.Primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun CglChip(
    label: String,
    selected: Boolean = false,
    accent: Color = CglColors.Primary,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
) {
    val p = CglColors.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent else p.surface,
        border = BorderStroke(1.dp, if (selected) accent else p.border),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else p.textMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                color = if (selected) Color.White else p.text,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun CglBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.40f)),
        modifier = modifier,
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun CglLinearMeter(
    progress: Float,
    color: Color = CglColors.Primary,
    height: Dp = 7.dp,
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val track = CglColors.Track
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
    ) {
        val r = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = track, size = size, cornerRadius = r)
        if (clamped > 0f) {
            drawRoundRect(
                color = color,
                size = Size((size.width * clamped).coerceAtLeast(size.height), size.height),
                cornerRadius = r,
            )
        }
    }
}

@Composable
fun CglRingGauge(
    progress: Float,
    color: Color = CglColors.Primary,
    size: Dp = 68.dp,
    strokeWidth: Dp = 7.dp,
    centerLabel: String,
    centerSub: String = "",
    modifier: Modifier = Modifier,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val track = CglColors.Track
    val textColor = CglColors.Text
    val subColor = CglColors.TextMuted
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(strokePx, cap = StrokeCap.Round),
            )
            if (clamped > 0f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * clamped,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                color = textColor,
                fontSize = if (size >= 64.dp) 15.sp else 12.sp,
                fontWeight = FontWeight.Black,
            )
            if (centerSub.isNotBlank()) {
                Text(
                    text = centerSub,
                    color = subColor,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
fun CglWeeklyBarChart(
    labels: List<String>,
    values: List<Float>,
    accent: Color = CglColors.Primary,
    unitSuffix: String = "m",
    height: Dp = 132.dp,
    modifier: Modifier = Modifier,
) {
    val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
    val track = CglColors.Track
    val labelColor = CglColors.TextMuted
    val valColor = CglColors.Text
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            labels.forEachIndexed { idx, label ->
                val v = values.getOrElse(idx) { 0f }
                val frac = (v / maxVal).coerceIn(0f, 1f)
                val isToday = idx == labels.lastIndex
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = if (v > 0f) "${v.toInt()}$unitSuffix" else "",
                        color = if (isToday) accent else valColor.copy(alpha = 0.72f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(height - 38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(track),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        if (frac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(((height.value - 38f) * frac).coerceAtLeast(6f).dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isToday) Brush.verticalGradient(listOf(accent, CglColors.Secondary))
                                        else Brush.verticalGradient(listOf(accent.copy(alpha = 0.80f), accent.copy(alpha = 0.45f)))
                                    ),
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = label,
                        color = if (isToday) accent else labelColor,
                        fontSize = 11.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun CglTrendLineChart(
    labels: List<String>,
    values: List<Float>,
    color: Color = CglColors.Secondary,
    height: Dp = 128.dp,
    modifier: Modifier = Modifier,
) {
    val gridColor = CglColors.Border
    val mutedColor = CglColors.TextMuted
    if (values.isEmpty()) {
        CglEmptyState(title = "No trend data yet", subtitle = "Complete mock tests or quizzes to chart your progress.")
        return
    }
    val maxV = (values.maxOrNull() ?: 100f).coerceAtLeast(10f)
    val minV = (values.minOrNull() ?: 0f).coerceAtMost(maxV - 5f).coerceAtLeast(0f)
    val range = (maxV - minV).coerceAtLeast(1f)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            val padX = 14.dp.toPx()
            val padY = 12.dp.toPx()
            val w = size.width - padX * 2f
            val h = size.height - padY * 2f

            // Subtle horizontal grid lines
            for (i in 0..3) {
                val y = padY + h * (i / 3f)
                drawLine(gridColor.copy(alpha = 0.45f), Offset(padX, y), Offset(size.width - padX, y), strokeWidth = 1.dp.toPx())
            }

            val pts = values.mapIndexed { idx, v ->
                val x = if (values.size == 1) padX + w / 2f else padX + w * (idx.toFloat() / (values.size - 1))
                val y = padY + h * (1f - ((v - minV) / range).coerceIn(0f, 1f))
                Offset(x, y)
            }
            if (pts.size >= 2) {
                val linePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) {
                        val prev = pts[i - 1]
                        val curr = pts[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(pts.last().x, padY + h)
                    lineTo(pts.first().x, padY + h)
                    close()
                }
                drawPath(
                    fillPath,
                    brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent)),
                )
                drawPath(linePath, color = color, style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round))
            }
            pts.forEach { pt ->
                drawCircle(color = color, radius = 4.6.dp.toPx(), center = pt)
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = pt)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.take(6).forEach {
                Text(it, color = mutedColor, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
}

@Composable
fun CglEmptyState(
    title: String,
    subtitle: String,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val p = CglColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 22.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(p.primary.copy(alpha = 0.14f)),
            ) {
                Icon(icon, contentDescription = null, tint = p.primary, modifier = Modifier.size(24.dp))
            }
        }
        Text(title, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(subtitle, color = p.textMuted, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            CglChip(label = actionLabel, selected = true, onClick = onAction)
        }
    }
}

@Composable
fun CglMetricTile(
    label: String,
    value: String,
    sub: String = "",
    accent: Color = CglColors.Primary,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    CglGlassCard(
        accent = accent,
        contentPadding = 14.dp,
        onClick = onClick,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, color = CglColors.TextMuted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }
        }
        Text(value, color = CglColors.Text, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1)
        if (sub.isNotBlank()) {
            Text(sub, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
