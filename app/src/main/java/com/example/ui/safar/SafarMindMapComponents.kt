package com.example.ui.safar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class MindMapViewMode(val label: String) {
    TREE("ट्री मैप"),
    CANVAS("कैनवास"),
    CARDS("कार्ड्स"),
}

/**
 * Sleek segmented control for switching between Organic Vertical Tree, Zoomable Radial Canvas, and Cards.
 */
@Composable
fun MindMapSegmentedSwitch(
    selected: MindMapViewMode,
    onSelect: (MindMapViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MindMapViewMode.entries.forEach { mode ->
                val isSelected = mode == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isSelected) SafarColors.Gold else Color.Transparent)
                        .clickable { onSelect(mode) }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("mindmap_mode_${mode.name.lowercase()}"),
                ) {
                    Text(
                        text = mode.label,
                        color = if (isSelected) SafarColors.GoldInk else SafarColors.Muted,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * Smooth circular mastery progress arc rendered on Canvas.
 */
@Composable
fun MindMapMasteryRing(
    percent: Int,
    accent: Color,
    size: Dp = 56.dp,
    strokeWidth: Dp = 5.dp,
    modifier: Modifier = Modifier,
) {
    val safePct = percent.coerceIn(0, 100)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size),
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = SafarColors.SegTrack,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (safePct > 0) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * (safePct / 100f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            text = "$safePct%",
            color = SafarColors.Ink,
            fontSize = if (size >= 52.dp) 13.sp else 10.sp,
            fontWeight = FontWeight.Black,
        )
    }
}

/**
 * Atmospheric central root card for the top of the Mind Map.
 */
@Composable
fun MindMapRootHero(
    eyebrow: String,
    title: String,
    subtitle: String,
    accent: Color,
    masteryPct: Int,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
        shadowElevation = 8.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(accent.copy(alpha = 0.24f), SafarColors.Card, SafarColors.BgNavy.copy(alpha = 0.65f))
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = eyebrow,
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        text = title,
                        color = SafarColors.Ink,
                        fontSize = 21.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = subtitle,
                        color = SafarColors.Muted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
                MindMapMasteryRing(
                    percent = masteryPct,
                    accent = if (masteryPct >= 70) SafarColors.Mint else accent,
                    size = 60.dp,
                    strokeWidth = 5.5.dp,
                )
            }
            actions()
        }
    }
}

/**
 * Compact action button for Mind Map branch strips and hero cards.
 */
@Composable
fun MindMapActionChip(
    label: String,
    icon: ImageVector? = null,
    containerColor: Color = SafarColors.Pill,
    contentColor: Color = SafarColors.Ink,
    borderColor: Color = SafarColors.Border,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tag: String? = null,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (enabled) containerColor else SafarColors.Pill.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, if (enabled) borderColor else SafarColors.Border.copy(alpha = 0.35f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) contentColor else SafarColors.Muted.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                color = if (enabled) contentColor else SafarColors.Muted.copy(alpha = 0.5f),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * True visual Mind-Map Key ──●── Value connection row (wraps cleanly, zero clipping).
 */
@Composable
fun MindMapKvConnectionRow(
    keyText: String,
    valueText: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = accent.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
            modifier = Modifier.weight(0.46f),
        ) {
            Text(
                text = keyText,
                color = accent,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
        Canvas(
            modifier = Modifier
                .width(22.dp)
                .height(16.dp),
        ) {
            val midY = size.height / 2f
            drawLine(
                color = accent.copy(alpha = 0.8f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = SafarColors.Gold,
                radius = 3.2.dp.toPx(),
                center = Offset(size.width / 2f, midY),
            )
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SafarColors.Pill.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, SafarColors.Border),
            modifier = Modifier.weight(0.54f),
        ) {
            Text(
                text = valueText,
                color = SafarColors.Ink,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
        }
    }
}

/**
 * Callout card for AI Mind Map Memory Tricks & Exam Traps.
 */
@Composable
fun MindMapCallout(
    label: String,
    text: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp).padding(top = 1.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp)
                Text(text, color = SafarColors.Ink, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

/**
 * Organic Vertical Bezier Mind-Map Branch Node.
 * Left gutter draws a continuous vertical stem + curved Bezier elbow into this branch card.
 * Tapping expands full-width, non-clipping child twigs right below!
 */
@Composable
fun MindMapVerticalBranchNode(
    title: String,
    meta: String,
    badge: String,
    accent: Color,
    isExpanded: Boolean,
    isLast: Boolean,
    weakCount: Int = 0,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    expandedContent: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
    ) {
        // Left organic Bezier trunk gutter
        Canvas(
            modifier = Modifier
                .width(28.dp)
                .fillMaxHeight(),
        ) {
            val stemX = 8.dp.toPx()
            val nodeY = 30.dp.toPx()
            // Upper trunk segment
            drawLine(
                color = SafarColors.Border,
                start = Offset(stemX, 0f),
                end = Offset(stemX, if (isLast) nodeY else size.height),
                strokeWidth = 2.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            // Curved Bezier elbow sprouting off trunk into this branch card
            val curve = Path().apply {
                moveTo(stemX, (nodeY - 18.dp.toPx()).coerceAtLeast(0f))
                cubicTo(stemX, nodeY, stemX + 8.dp.toPx(), nodeY, size.width, nodeY)
            }
            drawPath(
                path = curve,
                color = accent.copy(alpha = if (isExpanded) 1f else 0.72f),
                style = Stroke(width = (if (isExpanded) 3f else 2.2f).dp.toPx(), cap = StrokeCap.Round),
            )
            // Glowing node anchor on trunk
            drawCircle(
                color = if (isExpanded) accent else SafarColors.Bg,
                radius = 5.dp.toPx(),
                center = Offset(stemX, nodeY),
            )
            drawCircle(
                color = accent,
                radius = 5.dp.toPx(),
                center = Offset(stemX, nodeY),
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SafarColors.Card,
            border = BorderStroke(
                width = if (isExpanded) 1.6.dp else 1.dp,
                color = if (isExpanded) accent.copy(alpha = 0.85f) else SafarColors.Border,
            ),
            shadowElevation = if (isExpanded) 6.dp else 1.dp,
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 12.dp)
                .clip(RoundedCornerShape(20.dp)),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header row (always >= 48dp touch target)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .background(if (isExpanded) accent.copy(alpha = 0.14f) else Color.Transparent)
                        .clickable(onClick = onToggle)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = title,
                            color = SafarColors.Ink,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = meta,
                                color = SafarColors.Muted,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                            if (weakCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SafarColors.Pink.copy(alpha = 0.22f),
                                ) {
                                    Text(
                                        text = "$weakCount कमज़ोर",
                                        color = SafarColors.Pink,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accent.copy(alpha = 0.18f),
                    ) {
                        Text(
                            text = badge,
                            color = if (isExpanded) SafarColors.Ink else accent,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (isExpanded) "छोटा करें" else "खोलें",
                        tint = SafarColors.Muted,
                        modifier = Modifier.size(20.dp),
                    )
                }

                // Expanded full-width child twigs (ZERO clipping!)
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, bottom = 14.dp, top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        expandedContent()
                    }
                }
            }
        }
    }
}

/**
 * Clean 2-column Subject card used in Cards overview mode.
 */
@Composable
fun MindMapSubjectGridCard(
    ov: SubjectOverviewSummary,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SafarColors.Card,
        border = BorderStroke(1.dp, SafarColors.Border),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("mindmap_card_${ov.worldId}"),
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.16f), SafarColors.Card)
                    )
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                MindMapMasteryRing(
                    percent = ov.masteredPct,
                    accent = if (ov.masteredPct >= 70) SafarColors.Mint else accent,
                    size = 40.dp,
                    strokeWidth = 3.8.dp,
                )
            }
            Text(
                text = ov.title,
                color = SafarColors.Ink,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${ov.chapterCount} अध्याय · ${ov.totalFacts} फ़ैक्ट्स",
                color = SafarColors.Muted,
                fontSize = 12.sp,
            )
            val preview = ov.previewKvChips.firstOrNull()
            if (preview != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SafarColors.Bg.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "${preview.first} → ${preview.second}",
                        color = SafarColors.Gold,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            } else if (ov.weakCount > 0) {
                Text(
                    text = "${ov.weakCount} कमज़ोर सवाल",
                    color = SafarColors.Pink,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * Convenience helper for the quick revision fact bullet row inside expanded Mind Map branches.
 */
@Composable
fun MindMapFactBullet(
    index: Int,
    text: String,
    accent: Color,
    isWeak: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(if (isWeak) SafarColors.Pink.copy(alpha = 0.25f) else accent.copy(alpha = 0.18f)),
        ) {
            Text(
                text = "$index",
                color = if (isWeak) SafarColors.Pink else accent,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Text(
            text = text,
            color = SafarColors.Ink.copy(alpha = 0.94f),
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Action strip helper row inside an expanded chapter branch.
 */
@Composable
fun MindMapBranchActionStrip(
    questionCount: Int,
    extraCount: Int,
    hasAiTree: Boolean,
    isAiTreeGenerating: Boolean,
    isAiPackGenerating: Boolean,
    aiMcqCount: Int,
    onQuiz: () -> Unit,
    onExtraQuiz: () -> Unit,
    onAiTree: () -> Unit,
    onAiFacts: () -> Unit,
    onPlayAiMcqs: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MindMapActionChip(
            label = "क्विज़ ($questionCount)",
            icon = Icons.Rounded.PlayArrow,
            containerColor = SafarColors.Gold,
            contentColor = SafarColors.GoldInk,
            borderColor = SafarColors.Gold,
            onClick = onQuiz,
        )
        if (extraCount > 0) {
            MindMapActionChip(
                label = "Extra ($extraCount)",
                icon = Icons.Rounded.Bolt,
                containerColor = SafarColors.Mint.copy(alpha = 0.18f),
                contentColor = SafarColors.Mint,
                borderColor = SafarColors.Mint.copy(alpha = 0.55f),
                onClick = onExtraQuiz,
            )
        }
        MindMapActionChip(
            label = when {
                isAiTreeGenerating -> "AI ट्री बन रहा…"
                hasAiTree -> "AI ट्री देखें"
                else -> "AI ट्री बनाएँ"
            },
            icon = Icons.Rounded.Psychology,
            containerColor = SafarColors.Purple.copy(alpha = 0.24f),
            contentColor = SafarColors.Ink,
            borderColor = SafarColors.Purple.copy(alpha = 0.7f),
            enabled = !isAiTreeGenerating,
            onClick = onAiTree,
        )
        MindMapActionChip(
            label = if (isAiPackGenerating) "AI फ़ैक्ट्स…" else "AI फ़ैक्ट्स",
            icon = Icons.Rounded.AutoAwesome,
            enabled = !isAiPackGenerating,
            onClick = onAiFacts,
        )
        if (aiMcqCount > 0) {
            MindMapActionChip(
                label = "AI Quiz ($aiMcqCount)",
                icon = Icons.Rounded.TipsAndUpdates,
                containerColor = SafarColors.Cyan.copy(alpha = 0.25f),
                contentColor = SafarColors.Ink,
                borderColor = SafarColors.Cyan,
                onClick = onPlayAiMcqs,
            )
        }
    }
}

/**
 * Reusable empty / status banner for Mind Map screen.
 */
@Composable
fun MindMapNoticeBanner(
    text: String,
    accent: Color,
    isWarning: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isWarning) Icons.Rounded.WarningAmber else Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                color = SafarColors.Ink,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
