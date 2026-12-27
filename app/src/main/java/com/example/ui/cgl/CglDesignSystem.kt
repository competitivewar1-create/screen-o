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

// Exact Modern Dark Academia palette specified by the user
val CglDarkPalette = CglPalette(
    isDark = true,
    bg = Color(0xFF111827),
    surface = Color(0xFF1E293B),
    surfaceGlass = Color(0xE01E293B),
    surfaceElevated = Color(0xFF263349),
    border = Color(0xFF334155),
    borderHighlight = Color(0x558B5CF6),
    primary = Color(0xFF8B5CF6),
    secondary = Color(0xFF3B82F6),
    success = Color(0xFF22C55E),
    warning = Color(0xFFF59E0B),
    danger = Color(0xFFEF4444),
    text = Color(0xFFE2E8F0),
    textMuted = Color(0xFF94A3B8),
    textDim = Color(0xFF64748B),
    onPrimary = Color(0xFFFFFFFF),
    track = Color(0xFF0F172A),
)

val CglLightPalette = CglPalette(
    isDark = false,
    bg = Color(0xFFF3F6FB),
    surface = Color(0xFFFFFFFF),
    surfaceGlass = Color(0xEEFFFFFF),
    surfaceElevated = Color(0xFFEEF2F8),
    border = Color(0xFFD5DFEE),
    borderHighlight = Color(0x447C3AED),
    primary = Color(0xFF7C3AED),
    secondary = Color(0xFF2563EB),
    success = Color(0xFF16A34A),
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    text = Color(0xFF0F172A),
    textMuted = Color(0xFF475569),
    textDim = Color(0xFF64748B),
    onPrimary = Color(0xFFFFFFFF),
    track = Color(0xFFE2E8F0),
)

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
    content: @Composable () -> Unit,
) {
    val palette = if (darkTheme) CglDarkPalette else CglLightPalette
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
