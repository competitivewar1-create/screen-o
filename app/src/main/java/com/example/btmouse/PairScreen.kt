package com.example.btmouse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun PairScreen(
    pairedDevices: List<PairedBtDevice>,
    settings: MouseSettings,
    fpStatus: FingerprintGestureStatus,
    onMakeVisible: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onConnectDevice: (String) -> Unit,
    onDisconnectDevice: (String) -> Unit,
    onUpdateSettings: ((MouseSettings) -> MouseSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 3-Step Pairing Guide
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BtPalette.SurfaceDark,
            border = BorderStroke(1.dp, BtPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "HOW TO PAIR (BLUETOOTH ONLY)",
                    style = MaterialTheme.typography.labelSmall,
                    color = BtPalette.CyanAccent,
                )
                GuideStep("1", "Tap Make Phone Visible below so your target device can discover this phone.")
                GuideStep("2", "Open Bluetooth settings on your tablet, phone, PC, Mac, or Chromebook and pair.")
                GuideStep("3", "Return here and tap Connect next to the paired device. No companion app needed.")
                Text(
                    text = "Tip: On iPhone or iPad, turn on Settings → Accessibility → Touch → AssistiveTouch to show the mouse pointer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BtPalette.TextMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onMakeVisible,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BtPalette.CyanAccent,
                            contentColor = Color(0xFF062030),
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pair_make_visible"),
                    ) {
                        Icon(Icons.Filled.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Visible (5m)", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onOpenBluetoothSettings,
                        border = BorderStroke(1.dp, BtPalette.BorderBright),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pair_open_bt_settings"),
                    ) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = null,
                            tint = BtPalette.TextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("BT Settings", color = BtPalette.TextPrimary, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Paired Devices List
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BtPalette.SurfaceDark,
            border = BorderStroke(1.dp, BtPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "PAIRED DEVICES (${pairedDevices.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = BtPalette.TextMuted,
                )
                if (pairedDevices.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bluetooth,
                            contentDescription = null,
                            tint = BtPalette.TextMuted,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "No paired devices yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = BtPalette.TextSecondary,
                        )
                        Text(
                            text = "Tap Visible (5m) and pair from your target device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BtPalette.TextMuted,
                        )
                    }
                } else {
                    pairedDevices.forEach { device ->
                        PairedDeviceRow(
                            device = device,
                            onConnect = { onConnectDevice(device.address) },
                            onDisconnect = { onDisconnectDevice(device.address) },
                        )
                    }
                }
            }
        }

        // Optional Fingerprint Sensor Scroll Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BtPalette.SurfaceDark,
            border = BorderStroke(1.dp, BtPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val (statusLabel, statusColor) = when (fpStatus) {
                FingerprintGestureStatus.Active -> "Active • Hardware Ready" to BtPalette.EmeraldLive
                FingerprintGestureStatus.HardwareUnavailable -> "Unsupported by OEM Hardware" to BtPalette.AmberWarn
                FingerprintGestureStatus.ApiTooOld -> "Requires Android 8.0+" to BtPalette.CoralError
                FingerprintGestureStatus.ServiceDisabled -> "Optional • Disabled" to BtPalette.TextMuted
            }
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Fingerprint,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fingerprint Sensor Scroll",
                            style = MaterialTheme.typography.titleMedium,
                            color = BtPalette.TextPrimary,
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                        )
                    }
                }
                Text(
                    text = "Maps fingerprint swipes (Up/Down = Scroll, Left/Right = Prev/Next) using a minimal AccessibilityService (zero screen reading). Note: Android reserves screen-off fingerprint touches for unlocking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = BtPalette.TextSecondary,
                )
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    border = BorderStroke(1.dp, BtPalette.BorderBright),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_accessibility_settings"),
                ) {
                    Text(
                        text = "Open Accessibility Settings",
                        color = BtPalette.TextPrimary,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Persisted Tuning Sliders & Toggles
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = BtPalette.SurfaceDark,
            border = BorderStroke(1.dp, BtPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "TUNING & PREFERENCES",
                    style = MaterialTheme.typography.labelSmall,
                    color = BtPalette.CyanAccent,
                )
                CompactTuningSlider(
                    label = "Cursor Speed",
                    value = settings.cursorSpeed,
                    range = 0.4f..3.5f,
                    valueText = "%.1fx".format(settings.cursorSpeed),
                    onValueChange = { v -> onUpdateSettings { it.copy(cursorSpeed = v) } },
                )
                CompactTuningSlider(
                    label = "Scroll Speed",
                    value = settings.scrollSpeed,
                    range = 0.4f..3.0f,
                    valueText = "%.1fx".format(settings.scrollSpeed),
                    onValueChange = { v -> onUpdateSettings { it.copy(scrollSpeed = v) } },
                )
                CompactTuningSlider(
                    label = "Air Mouse Speed",
                    value = settings.airSpeed,
                    range = 0.4f..3.5f,
                    valueText = "%.1fx".format(settings.airSpeed),
                    onValueChange = { v -> onUpdateSettings { it.copy(airSpeed = v) } },
                )
                CompactTuningSlider(
                    label = "Tilt Scroll Speed",
                    value = settings.tiltSpeed,
                    range = 0.3f..3.0f,
                    valueText = "%.1fx".format(settings.tiltSpeed),
                    onValueChange = { v -> onUpdateSettings { it.copy(tiltSpeed = v) } },
                )
                CompactTuningSlider(
                    label = "Tilt Deadzone",
                    value = settings.tiltDeadzoneDeg,
                    range = 2f..20f,
                    valueText = "${settings.tiltDeadzoneDeg.toInt()}°",
                    onValueChange = { v -> onUpdateSettings { it.copy(tiltDeadzoneDeg = v) } },
                )
                HorizontalDivider(color = BtPalette.BorderHairline, modifier = Modifier.padding(vertical = 4.dp))
                SettingToggleRow(
                    title = "Tap to Click",
                    subtitle = "Single-finger tap on trackpad sends left click",
                    checked = settings.tapToClick,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(tapToClick = c) } },
                )
                SettingToggleRow(
                    title = "Natural Scrolling",
                    subtitle = "Content follows finger movement direction",
                    checked = settings.naturalScrolling,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(naturalScrolling = c) } },
                )
                SettingToggleRow(
                    title = "Pointer Acceleration",
                    subtitle = "Slow for pixel precision, fast for flicks",
                    checked = settings.pointerAcceleration,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(pointerAcceleration = c) } },
                )
                SettingToggleRow(
                    title = "Haptic Feedback",
                    subtitle = "Crisp tactile clicks on buttons and gestures",
                    checked = settings.hapticFeedback,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(hapticFeedback = c) } },
                )
                SettingToggleRow(
                    title = "Volume Keys Scroll",
                    subtitle = "Use phone Volume Up / Down to scroll connected device",
                    checked = settings.volumeKeysScroll,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(volumeKeysScroll = c) } },
                )
                SettingToggleRow(
                    title = "Blackout Scroll-Only",
                    subtitle = "Swipes in AMOLED Blackout only scroll (no accidental cursor drift)",
                    checked = settings.blackoutScrollOnly,
                    onCheckedChange = { c -> onUpdateSettings { it.copy(blackoutScrollOnly = c) } },
                )
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun GuideStep(number: String, text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(BtPalette.CyanDim),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelSmall,
                color = BtPalette.CyanAccent,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = BtPalette.TextSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PairedDeviceRow(
    device: PairedBtDevice,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val icon = when (device.category) {
        DeviceCategory.COMPUTER -> Icons.Filled.Computer
        DeviceCategory.TABLET -> Icons.Filled.TabletAndroid
        DeviceCategory.PHONE -> Icons.Filled.Smartphone
        DeviceCategory.AUDIO -> Icons.Filled.Headphones
        DeviceCategory.PERIPHERAL -> Icons.Filled.Keyboard
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BtPalette.SurfaceRaised,
        border = BorderStroke(
            width = 1.dp,
            color = if (device.isConnected) BtPalette.EmeraldLive.copy(alpha = 0.55f) else BtPalette.BorderHairline,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (device.isConnected) BtPalette.EmeraldLive else BtPalette.TextSecondary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = BtPalette.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        device.isConnected -> "Connected"
                        device.isConnecting -> "Connecting…"
                        else -> device.address
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        device.isConnected -> BtPalette.EmeraldLive
                        device.isConnecting -> BtPalette.AmberWarn
                        else -> BtPalette.TextMuted
                    },
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (device.isConnected) BtPalette.CoralContainer else BtPalette.CyanDim,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = if (device.isConnected) onDisconnect else onConnect)
                    .testTag("device_action_${device.address}"),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (device.isConnected) "Disconnect" else "Connect",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (device.isConnected) BtPalette.CoralError else BtPalette.CyanAccent,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = BtPalette.TextPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = BtPalette.TextMuted,
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = BtPalette.Obsidian,
                checkedTrackColor = BtPalette.CyanAccent,
            ),
        )
    }
}
