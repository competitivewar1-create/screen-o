package com.example.ui.ssc.naya

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily

private val LEADING_EMOJI_REGEX = Regex("^[\\p{So}\\p{Cs}\\uFE0F\\u200D\\s]+")

fun nayaCleanText(raw: String): String = raw.replace(LEADING_EMOJI_REGEX, "").trim().ifBlank { raw.trim() }

@Composable
fun NayaRule(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 1.dp,
        color = NayaTokens.Hairline,
    )
}

@Composable
fun NayaProgressHairline(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = NayaTokens.Saffron,
    height: Dp = 2.5.dp,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(NayaTokens.Hairline)
    ) {
        if (clamped > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(height)
                    .background(color)
            )
        }
    }
}

@Composable
fun NayaSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        color = NayaTokens.InkFaint,
        fontFamily = JetBrainsMonoFontFamily,
        fontSize = 11.5.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 1.2.sp,
        modifier = modifier,
    )
}

@Composable
fun NayaPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tag: String? = null,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(NayaTokens.ButtonRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = NayaTokens.Saffron,
            contentColor = NayaTokens.SaffronInk,
            disabledContainerColor = NayaTokens.SurfacePressed,
            disabledContentColor = NayaTokens.InkFaint,
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text = text,
            fontSize = 17.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun NayaGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Boolean = false,
    tag: String? = null,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(NayaTokens.ButtonRadius),
        border = BorderStroke(
            width = 1.dp,
            color = if (accent) NayaTokens.Saffron else NayaTokens.Hairline,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (accent) NayaTokens.Saffron else NayaTokens.Ink,
            disabledContentColor = NayaTokens.InkFaint,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier
            .height(48.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun NayaListRow(
    title: String,
    subtitle: String? = null,
    meta: String = "",
    metaAccent: Boolean = false,
    leadingIndex: String? = null,
    progressFraction: Float? = null,
    tag: String? = null,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(color = NayaTokens.Saffron),
                    onClick = onClick,
                )
                .padding(vertical = 16.dp)
                .then(if (tag != null) Modifier.testTag(tag) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!leadingIndex.isNullOrBlank()) {
                Text(
                    text = leadingIndex,
                    color = NayaTokens.InkFaint,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.5.sp,
                    modifier = Modifier.width(28.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = NayaTokens.Ink,
                    fontSize = 18.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        color = NayaTokens.InkMuted,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (progressFraction != null) {
                    Spacer(Modifier.height(8.dp))
                    NayaProgressHairline(fraction = progressFraction, height = 2.dp)
                }
            }
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    color = if (metaAccent) NayaTokens.Saffron else NayaTokens.InkMuted,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 13.sp,
                    fontWeight = if (metaAccent) FontWeight.Bold else FontWeight.Normal,
                )
            }
            Text(
                text = "→",
                color = NayaTokens.InkFaint,
                fontSize = 16.sp,
            )
        }
        NayaRule()
    }
}

enum class NayaOptionState {
    IDLE,
    SELECTED,
    CORRECT,
    WRONG,
    DIMMED,
}

@Composable
fun NayaOptionRow(
    letter: String,
    text: String,
    secondaryText: String? = null,
    optionState: NayaOptionState,
    enabled: Boolean,
    tag: String? = null,
    onClick: () -> Unit,
) {
    val borderColor = when (optionState) {
        NayaOptionState.IDLE -> NayaTokens.Hairline
        NayaOptionState.SELECTED -> NayaTokens.Saffron
        NayaOptionState.CORRECT -> NayaTokens.Sage
        NayaOptionState.WRONG -> NayaTokens.Danger
        NayaOptionState.DIMMED -> NayaTokens.Hairline.copy(alpha = 0.55f)
    }
    val bgColor = when (optionState) {
        NayaOptionState.IDLE -> NayaTokens.Surface
        NayaOptionState.SELECTED -> NayaTokens.SaffronTint
        NayaOptionState.CORRECT -> NayaTokens.SageTint
        NayaOptionState.WRONG -> NayaTokens.DangerTint
        NayaOptionState.DIMMED -> NayaTokens.Bg
    }
    val textColor = when (optionState) {
        NayaOptionState.DIMMED -> NayaTokens.InkFaint
        NayaOptionState.CORRECT -> NayaTokens.SageSoft
        NayaOptionState.WRONG -> NayaTokens.DangerSoft
        else -> NayaTokens.Ink
    }
    val letterColor = when (optionState) {
        NayaOptionState.SELECTED -> NayaTokens.Saffron
        NayaOptionState.CORRECT -> NayaTokens.Sage
        NayaOptionState.WRONG -> NayaTokens.Danger
        else -> NayaTokens.InkFaint
    }

    val optRadius = NayaTokens.OptionRadius
    Surface(
        shape = RoundedCornerShape(optRadius),
        color = bgColor,
        border = BorderStroke(
            width = if (optionState == NayaOptionState.IDLE || optionState == NayaOptionState.DIMMED) 1.dp else 1.5.dp,
            color = borderColor,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(optRadius))
            .minimumInteractiveComponentSize()
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = NayaTokens.Saffron),
                onClick = onClick,
            )
            .then(if (tag != null) Modifier.testTag(tag) else Modifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = letter,
                color = letterColor,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = text,
                    color = textColor,
                    fontSize = 17.sp,
                    lineHeight = 24.sp,
                    fontWeight = if (optionState == NayaOptionState.CORRECT || optionState == NayaOptionState.SELECTED) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Normal
                    },
                )
                if (!secondaryText.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = secondaryText,
                        color = NayaTokens.InkMuted,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
            when (optionState) {
                NayaOptionState.CORRECT -> Icon(
                    Icons.Default.Check,
                    contentDescription = "Correct",
                    tint = NayaTokens.Sage,
                    modifier = Modifier.size(18.dp),
                )
                NayaOptionState.WRONG -> Icon(
                    Icons.Default.Close,
                    contentDescription = "Wrong",
                    tint = NayaTokens.Danger,
                    modifier = Modifier.size(18.dp),
                )
                else -> {}
            }
        }
    }
}

@Composable
fun NayaExplainNote(
    label: String,
    body: String,
    secondaryBody: String? = null,
    accentColor: Color = NayaTokens.Saffron,
    modifier: Modifier = Modifier,
) {
    val noteRadius = (NayaTokens.CardRadius / 2).coerceAtLeast(4.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(noteRadius))
            .background(NayaTokens.Surface)
            .border(1.dp, NayaTokens.Hairline, RoundedCornerShape(noteRadius)),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accentColor)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            NayaSectionLabel(text = label)
            Text(
                text = body,
                color = NayaTokens.Ink,
                fontSize = 15.5.sp,
                lineHeight = 23.sp,
            )
            if (!secondaryBody.isNullOrBlank()) {
                Text(
                    text = secondaryBody,
                    color = NayaTokens.InkMuted,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                )
            }
        }
    }
}

@Composable
fun NayaFilterStrip(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { (key, label) ->
            val selected = key == selectedKey
            Column(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(color = NayaTokens.Saffron),
                        onClick = { onSelect(key) },
                    )
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = label,
                    color = if (selected) NayaTokens.Ink else NayaTokens.InkFaint,
                    fontSize = 15.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                )
                Box(
                    modifier = Modifier
                        .size(width = if (selected) 22.dp else 0.dp, height = 2.dp)
                        .background(NayaTokens.Saffron)
                )
            }
        }
    }
}

@Composable
fun NayaStatLine(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        items.forEach { (value, label) ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    color = NayaTokens.Ink,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = label,
                    color = NayaTokens.InkFaint,
                    fontSize = 12.5.sp,
                )
            }
        }
    }
}

@Composable
fun NayaEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            color = NayaTokens.Ink,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = subtitle,
            color = NayaTokens.InkMuted,
            fontSize = 15.sp,
            lineHeight = 22.sp,
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(8.dp))
            NayaPrimaryButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
fun NayaInlineAction(
    label: String,
    accent: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(4.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = NayaTokens.Saffron),
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (accent) NayaTokens.Saffron else NayaTokens.InkMuted,
            fontSize = 13.5.sp,
            fontWeight = if (accent) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}
