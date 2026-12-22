package com.example.btmouse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun RemoteScreen(
    settings: MouseSettings,
    onScrollSteps: (Int) -> Unit,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    onConsumerAction: (ConsumerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    fun buzz() {
        if (settings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "PDF, SLIDE & MEDIA REMOTE",
            style = MaterialTheme.typography.labelSmall,
            color = BtPalette.TextMuted,
            modifier = Modifier.padding(start = 4.dp),
        )

        // Giant Thumb-Friendly Scroll Pad
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BigRemoteTile(
                icon = Icons.Filled.KeyboardArrowUp,
                label = "Scroll Up",
                accent = BtPalette.CyanAccent,
                onClick = { buzz(); onScrollSteps(5) },
                modifier = Modifier
                    .weight(1f)
                    .height(128.dp),
                testTag = "remote_scroll_up",
            )
            BigRemoteTile(
                icon = Icons.Filled.KeyboardArrowDown,
                label = "Scroll Down",
                accent = BtPalette.CyanAccent,
                onClick = { buzz(); onScrollSteps(-5) },
                modifier = Modifier
                    .weight(1f)
                    .height(128.dp),
                testTag = "remote_scroll_down",
            )
        }

        // Click Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BigRemoteTile(
                icon = null,
                label = "Left Click",
                accent = BtPalette.TextPrimary,
                onClick = { buzz(); onLeftClick() },
                modifier = Modifier
                    .weight(1f)
                    .height(74.dp),
                testTag = "remote_left_click",
            )
            BigRemoteTile(
                icon = null,
                label = "Right Click",
                accent = BtPalette.TextPrimary,
                onClick = { buzz(); onRightClick() },
                modifier = Modifier
                    .weight(1f)
                    .height(74.dp),
                testTag = "remote_right_click",
            )
        }

        // Slide / Media Row
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BtPalette.SurfaceDark,
            border = BorderStroke(1.dp, BtPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "MEDIA & PRESENTATION",
                    style = MaterialTheme.typography.labelSmall,
                    color = BtPalette.TextMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BigRemoteTile(
                        icon = Icons.Filled.SkipPrevious,
                        label = "Prev",
                        accent = BtPalette.TextPrimary,
                        onClick = { buzz(); onConsumerAction(ConsumerAction.PREV_TRACK) },
                        modifier = Modifier.weight(1f),
                        testTag = "remote_prev",
                    )
                    BigRemoteTile(
                        icon = Icons.Filled.PlayArrow,
                        label = "Play / Pause",
                        accent = BtPalette.EmeraldLive,
                        onClick = { buzz(); onConsumerAction(ConsumerAction.PLAY_PAUSE) },
                        modifier = Modifier.weight(1.25f),
                        highlighted = true,
                        testTag = "remote_play_pause",
                    )
                    BigRemoteTile(
                        icon = Icons.Filled.SkipNext,
                        label = "Next",
                        accent = BtPalette.TextPrimary,
                        onClick = { buzz(); onConsumerAction(ConsumerAction.NEXT_TRACK) },
                        modifier = Modifier.weight(1f),
                        testTag = "remote_next",
                    )
                }
            }
        }

        // System Navigation & Volume Row
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BtPalette.SurfaceDark,
            border = BorderStroke(1.dp, BtPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "SYSTEM & VOLUME",
                    style = MaterialTheme.typography.labelSmall,
                    color = BtPalette.TextMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BigRemoteTile(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = "Back",
                        accent = BtPalette.TextPrimary,
                        onClick = { buzz(); onConsumerAction(ConsumerAction.BACK) },
                        modifier = Modifier.weight(1f),
                        testTag = "remote_back",
                    )
                    BigRemoteTile(
                        icon = Icons.Filled.Home,
                        label = "Home",
                        accent = BtPalette.TextPrimary,
                        onClick = { buzz(); onConsumerAction(ConsumerAction.HOME) },
                        modifier = Modifier.weight(1f),
                        testTag = "remote_home",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BigRemoteTile(
                        icon = Icons.AutoMirrored.Filled.VolumeDown,
                        label = "Vol −",
                        accent = BtPalette.TextPrimary,
                        onClick = { buzz(); onConsumerAction(ConsumerAction.VOLUME_DOWN) },
                        modifier = Modifier.weight(1f),
                        testTag = "remote_vol_down",
                    )
                    BigRemoteTile(
                        icon = Icons.AutoMirrored.Filled.VolumeUp,
                        label = "Vol +",
                        accent = BtPalette.TextPrimary,
                        onClick = { buzz(); onConsumerAction(ConsumerAction.VOLUME_UP) },
                        modifier = Modifier.weight(1f),
                        testTag = "remote_vol_up",
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun BigRemoteTile(
    icon: ImageVector?,
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    testTag: String = "",
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) BtPalette.EmeraldContainer.copy(alpha = 0.7f) else BtPalette.SurfaceRaised,
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) BtPalette.EmeraldLive.copy(alpha = 0.6f) else BtPalette.BorderHairline,
        ),
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) BtPalette.EmeraldLive else BtPalette.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}
