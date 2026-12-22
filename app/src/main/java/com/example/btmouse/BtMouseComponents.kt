package com.example.btmouse

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun BtTopStatusBar(
    connectionState: HidConnectionState,
    onToggleBlackout: () -> Unit,
    onStatusClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (dotColor, statusText, detailText, isPulsing) = when (connectionState) {
        is HidConnectionState.Connected -> StatusMeta(
            color = BtPalette.EmeraldLive,
            label = stringResource(R.string.bt_status_connected),
            detail = connectionState.deviceName,
            pulse = true,
        )
        is HidConnectionState.Connecting -> StatusMeta(
            color = BtPalette.AmberWarn,
            label = stringResource(R.string.bt_status_connecting),
            detail = connectionState.deviceName,
            pulse = true,
        )
        is HidConnectionState.Ready -> StatusMeta(
            color = BtPalette.CyanAccent,
            label = stringResource(R.string.bt_status_ready),
            detail = "HID active",
            pulse = false,
        )
        HidConnectionState.BluetoothOff -> StatusMeta(
            color = BtPalette.CoralError,
            label = stringResource(R.string.bt_status_off),
            detail = "Tap to enable",
            pulse = false,
        )
        HidConnectionState.PermissionRequired -> StatusMeta(
            color = BtPalette.AmberWarn,
            label = stringResource(R.string.bt_status_permission),
            detail = "Tap to grant",
            pulse = false,
        )
        HidConnectionState.Initializing -> StatusMeta(
            color = BtPalette.TextSecondary,
            label = "Starting…",
            detail = "Bluetooth HID",
            pulse = true,
        )
        HidConnectionState.Unsupported -> StatusMeta(
            color = BtPalette.CoralError,
            label = stringResource(R.string.bt_status_unsupported),
            detail = "API 28+ HID required",
            pulse = false,
        )
        is HidConnectionState.Error -> StatusMeta(
            color = BtPalette.CoralError,
            label = "Error",
            detail = connectionState.message,
            pulse = false,
        )
    }

    val pulseAlpha = if (isPulsing) {
        val transition = rememberInfiniteTransition(label = "status_pulse")
        transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "pulse_alpha",
        ).value
    } else 1f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Bluetooth,
                    contentDescription = null,
                    tint = BtPalette.CyanAccent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = BtPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = BtPalette.SurfaceRaised,
                border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f)),
                modifier = Modifier
                    .heightIn(min = 28.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onStatusClick)
                    .testTag("bt_status_chip"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = statusText.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = dotColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "• $detailText",
                        style = MaterialTheme.typography.labelSmall,
                        color = BtPalette.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.width(8.dp))

        IconButton(
            onClick = onToggleBlackout,
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(BtPalette.SurfaceRaised)
                .border(1.dp, BtPalette.BorderHairline, RoundedCornerShape(14.dp))
                .testTag("blackout_toggle_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.DarkMode,
                contentDescription = stringResource(R.string.bt_blackout_cd),
                tint = BtPalette.CyanAccent,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

private data class StatusMeta(
    val color: Color,
    val label: String,
    val detail: String,
    val pulse: Boolean,
)

@Composable
fun BtSegmentedTabs(
    selectedTab: MouseTab,
    onSelectTab: (MouseTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = BtPalette.SurfaceDark,
        border = BorderStroke(1.dp, BtPalette.BorderHairline),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MouseTab.entries.forEach { tab ->
                val active = tab == selectedTab
                val icon = when (tab) {
                    MouseTab.PAD -> Icons.Outlined.TouchApp
                    MouseTab.AIR -> Icons.Outlined.TrackChanges
                    MouseTab.GAME -> Icons.Filled.SportsEsports
                    MouseTab.REMOTE -> Icons.Outlined.SettingsRemote
                    MouseTab.PAIR -> Icons.Filled.Bluetooth
                }
                val bg = if (active) BtPalette.CyanDim else Color.Transparent
                val fg = if (active) BtPalette.CyanAccent else BtPalette.TextSecondary
                val border = if (active) BtPalette.CyanAccent.copy(alpha = 0.4f) else Color.Transparent

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(12.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp)
                        .testTag("tab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.label,
                        tint = fg,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun BtConnectionBanner(
    connectionState: HidConnectionState,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onOpenPairTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val banner: Triple<String, String, () -> Unit>? = when (connectionState) {
        HidConnectionState.PermissionRequired -> Triple(
            "Bluetooth permissions needed to act as a wireless mouse.",
            stringResource(R.string.bt_grant_permission),
            onRequestPermissions,
        )
        HidConnectionState.BluetoothOff -> Triple(
            "Bluetooth is turned off. Enable Bluetooth to connect.",
            stringResource(R.string.bt_enable_bt),
            onEnableBluetooth,
        )
        HidConnectionState.Unsupported -> Triple(
            "This device or Android version lacks Bluetooth HID Device support (API 28+).",
            "Details",
            onOpenPairTab,
        )
        else -> null
    }

    AnimatedVisibility(
        visible = banner != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        banner?.let { (message, actionLabel, onAction) ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BtPalette.AmberContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, BtPalette.AmberWarn.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.BluetoothDisabled,
                        contentDescription = null,
                        tint = BtPalette.AmberWarn,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = BtPalette.TextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onAction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BtPalette.AmberWarn,
                            contentColor = Color(0xFF1F1200),
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("bt_banner_action"),
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QuickConsumerActionBar(
    onAction: (ConsumerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions = remember {
        listOf(
            ConsumerAction.BACK to Icons.AutoMirrored.Filled.ArrowBack,
            ConsumerAction.HOME to Icons.Filled.Home,
            ConsumerAction.PREV_TRACK to Icons.Filled.SkipPrevious,
            ConsumerAction.PLAY_PAUSE to Icons.Filled.PlayArrow,
            ConsumerAction.NEXT_TRACK to Icons.Filled.SkipNext,
            ConsumerAction.VOLUME_DOWN to Icons.AutoMirrored.Filled.VolumeDown,
            ConsumerAction.VOLUME_UP to Icons.AutoMirrored.Filled.VolumeUp,
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        actions.forEach { (action, icon) ->
            QuickChipButton(
                icon = icon,
                label = action.label,
                onClick = { onAction(action) },
                testTag = "quick_${action.name.lowercase()}",
            )
        }
    }
}

@Composable
private fun QuickChipButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BtPalette.SurfaceRaised,
        border = BorderStroke(1.dp, BtPalette.BorderHairline),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = BtPalette.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = BtPalette.TextSecondary,
            )
        }
    }
}

@Composable
fun HoldableMouseButton(
    label: String,
    isActive: Boolean,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    testTag: String = "",
) {
    var pressed by remember { mutableStateOf(false) }
    val highlighted = pressed || isActive

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) BtPalette.CyanDim else BtPalette.SurfaceRaised,
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) BtPalette.CyanAccent else BtPalette.BorderHairline,
        ),
        modifier = modifier
            .heightIn(min = 56.dp)
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (highlighted) BtPalette.CyanAccent else BtPalette.TextSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) BtPalette.CyanAccent else BtPalette.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun PulseBadgeOverlay(
    event: PulseBadgeEvent?,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false,
) {
    AnimatedVisibility(
        visible = event != null,
        enter = fadeIn(tween(120)) + scaleIn(initialScale = 0.85f),
        exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.9f),
        modifier = modifier,
    ) {
        event?.let {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (dimmed) Color(0xFF111622) else BtPalette.SurfaceRaised.copy(alpha = 0.95f),
                border = BorderStroke(
                    1.dp,
                    if (dimmed) BtPalette.CyanAccent.copy(alpha = 0.4f) else BtPalette.CyanAccent,
                ),
            ) {
                Text(
                    text = it.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (dimmed) BtPalette.CyanAccent.copy(alpha = 0.8f) else BtPalette.CyanAccent,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
fun DragLockButton(
    locked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (locked) BtPalette.AmberContainer else BtPalette.SurfaceRaised
    val border = if (locked) BtPalette.AmberWarn else BtPalette.BorderHairline
    val fg = if (locked) BtPalette.AmberWarn else BtPalette.TextSecondary

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        border = BorderStroke(if (locked) 1.5.dp else 1.dp, border),
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .testTag("mouse_drag_lock_button"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.PanTool,
                contentDescription = stringResource(R.string.bt_drag_lock),
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (locked) "LOCKED" else "DRAG",
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
