package com.example.btmouse

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.abs

@Composable
fun AirMouseScreen(
    telemetry: MotionTelemetry,
    isAimLocked: Boolean,
    isAimHeld: Boolean,
    isTiltScrollEnabled: Boolean,
    settings: MouseSettings,
    onAimHeldChanged: (Boolean) -> Unit,
    onToggleAimLock: () -> Unit,
    onToggleTiltScroll: () -> Unit,
    onRecenterTilt: () -> Unit,
    onLeftPressChanged: (Boolean) -> Unit,
    onRightPressChanged: (Boolean) -> Unit,
    onUpdateSettings: ((MouseSettings) -> MouseSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val aimActive = isAimLocked || isAimHeld

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!telemetry.hasGyroscope) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BtPalette.CoralContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, BtPalette.CoralError.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = null,
                        tint = BtPalette.CoralError,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "No hardware gyroscope detected on this phone. Air Mouse cursor steering requires a gyroscope, though Tilt Scroll may still work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = BtPalette.TextPrimary,
                    )
                }
            }
        }

        // Live Gyro Crosshair Radar + Vertical Tilt Gauge
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = BtPalette.SurfaceDark,
            border = BorderStroke(
                width = 1.dp,
                color = if (aimActive) BtPalette.CyanAccent.copy(alpha = 0.65f) else BtPalette.BorderHairline,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val maxR = minOf(cx, cy) - 8.dp.toPx()

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    if (aimActive) BtPalette.CyanAccent.copy(alpha = 0.14f) else Color.Transparent,
                                    Color.Transparent,
                                ),
                                center = Offset(cx, cy),
                                radius = maxR,
                            ),
                            radius = maxR,
                            center = Offset(cx, cy),
                        )
                        drawCircle(
                            color = BtPalette.BorderBright,
                            radius = maxR,
                            center = Offset(cx, cy),
                            style = Stroke(1.2.dp.toPx()),
                        )
                        drawCircle(
                            color = BtPalette.BorderHairline,
                            radius = maxR * 0.55f,
                            center = Offset(cx, cy),
                            style = Stroke(1.dp.toPx()),
                        )
                        drawLine(
                            color = BtPalette.BorderHairline,
                            start = Offset(cx - maxR, cy),
                            end = Offset(cx + maxR, cy),
                            strokeWidth = 1.dp.toPx(),
                        )
                        drawLine(
                            color = BtPalette.BorderHairline,
                            start = Offset(cx, cy - maxR),
                            end = Offset(cx, cy + maxR),
                            strokeWidth = 1.dp.toPx(),
                        )

                        val dotX = (cx + (telemetry.gyroVelocityX / 3.0f).coerceIn(-1f, 1f) * maxR * 0.85f)
                        val dotY = (cy + (telemetry.gyroVelocityY / 3.0f).coerceIn(-1f, 1f) * maxR * 0.85f)
                        val dotColor = if (aimActive) BtPalette.CyanAccent else BtPalette.TextMuted

                        if (aimActive) {
                            drawCircle(
                                color = dotColor.copy(alpha = 0.25f),
                                radius = 18.dp.toPx(),
                                center = Offset(dotX, dotY),
                            )
                        }
                        drawCircle(
                            color = dotColor,
                            radius = 7.dp.toPx(),
                            center = Offset(dotX, dotY),
                        )
                    }
                    Text(
                        text = if (aimActive) "GYRO LIVE" else "HOLD OR LOCK",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (aimActive) BtPalette.CyanAccent else BtPalette.TextMuted,
                        modifier = Modifier.align(Alignment.BottomStart),
                    )
                }

                // Vertical Tilt Angle Gauge
                Column(
                    modifier = Modifier.width(64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "TILT",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTiltScrollEnabled) BtPalette.EmeraldLive else BtPalette.TextMuted,
                    )
                    Spacer(Modifier.height(6.dp))
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .width(24.dp),
                    ) {
                        val barW = 10.dp.toPx()
                        val left = (size.width - barW) / 2f
                        drawRoundRect(
                            color = BtPalette.SurfaceRaised,
                            topLeft = Offset(left, 0f),
                            size = Size(barW, size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f),
                        )
                        val cy = size.height / 2f
                        drawLine(
                            color = BtPalette.BorderBright,
                            start = Offset(0f, cy),
                            end = Offset(size.width, cy),
                            strokeWidth = 2.dp.toPx(),
                        )
                        val diff = (telemetry.tiltAngleDeg - telemetry.neutralAngleDeg).coerceIn(-35f, 35f)
                        val norm = diff / 35f
                        val indicatorY = cy - norm * (size.height * 0.44f)
                        val inDead = abs(diff) < settings.tiltDeadzoneDeg
                        drawCircle(
                            color = when {
                                !isTiltScrollEnabled -> BtPalette.TextMuted
                                inDead -> BtPalette.AmberWarn
                                else -> BtPalette.EmeraldLive
                            },
                            radius = 7.dp.toPx(),
                            center = Offset(size.width / 2f, indicatorY),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${(telemetry.tiltAngleDeg - telemetry.neutralAngleDeg).toInt()}°",
                        style = MaterialTheme.typography.labelSmall,
                        color = BtPalette.TextSecondary,
                    )
                }
            }
        }

        // Giant HOLD TO AIM trigger + Lock Aim toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (aimActive) BtPalette.CyanDim else BtPalette.SurfaceRaised,
                border = BorderStroke(
                    width = if (aimActive) 2.dp else 1.dp,
                    color = if (aimActive) BtPalette.CyanAccent else BtPalette.BorderBright,
                ),
                modifier = Modifier
                    .weight(1.7f)
                    .heightIn(min = 96.dp)
                    .pointerInput(telemetry.hasGyroscope) {
                        if (!telemetry.hasGyroscope) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            if (settings.hapticFeedback) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onAimHeldChanged(true)
                            waitForUpOrCancellation()
                            onAimHeldChanged(false)
                        }
                    }
                    .testTag("air_hold_to_aim"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.CenterFocusStrong,
                        contentDescription = stringResource(R.string.bt_hold_to_aim),
                        tint = if (aimActive) BtPalette.CyanAccent else BtPalette.TextPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (isAimLocked) "AIM LOCKED" else stringResource(R.string.bt_hold_to_aim),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (aimActive) BtPalette.CyanAccent else BtPalette.TextPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (isAimLocked) BtPalette.AmberContainer else BtPalette.SurfaceRaised,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isAimLocked) BtPalette.AmberWarn else BtPalette.BorderHairline,
                ),
                modifier = Modifier
                    .weight(0.95f)
                    .heightIn(min = 96.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(enabled = telemetry.hasGyroscope) {
                        if (settings.hapticFeedback) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onToggleAimLock()
                    }
                    .testTag("air_lock_aim"),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (isAimLocked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                        contentDescription = stringResource(R.string.bt_lock_aim),
                        tint = if (isAimLocked) BtPalette.AmberWarn else BtPalette.TextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.bt_lock_aim),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isAimLocked) BtPalette.AmberWarn else BtPalette.TextSecondary,
                    )
                }
            }
        }

        // Left / Right Click Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            HoldableMouseButton(
                label = "Left Click",
                isActive = false,
                onPressChanged = onLeftPressChanged,
                modifier = Modifier.weight(1f),
                testTag = "air_left_click",
            )
            HoldableMouseButton(
                label = "Right Click",
                isActive = false,
                onPressChanged = onRightPressChanged,
                modifier = Modifier.weight(1f),
                testTag = "air_right_click",
            )
        }

        // Hands-Free Tilt Scroll Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = BtPalette.SurfaceDark,
            border = BorderStroke(1.dp, BtPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            imageVector = Icons.Filled.SwapVert,
                            contentDescription = null,
                            tint = if (isTiltScrollEnabled) BtPalette.EmeraldLive else BtPalette.TextSecondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.bt_tilt_scroll),
                                style = MaterialTheme.typography.titleMedium,
                                color = BtPalette.TextPrimary,
                            )
                            Text(
                                text = if (telemetry.usingAccelerometerFallback) {
                                    "Hands-free scroll (accelerometer fallback)"
                                } else {
                                    "Works even in AMOLED Blackout Mode"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = BtPalette.TextSecondary,
                            )
                        }
                    }
                    Switch(
                        checked = isTiltScrollEnabled,
                        onCheckedChange = { onToggleTiltScroll() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = BtPalette.Obsidian,
                            checkedTrackColor = BtPalette.EmeraldLive,
                        ),
                        modifier = Modifier.testTag("air_tilt_switch"),
                    )
                }

                if (isTiltScrollEnabled) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BtPalette.SurfaceRaised,
                        border = BorderStroke(1.dp, BtPalette.BorderBright),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onRecenterTilt)
                            .testTag("air_recenter_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "RECENTER NEUTRAL ANGLE",
                                style = MaterialTheme.typography.labelMedium,
                                color = BtPalette.CyanAccent,
                            )
                        }
                    }
                }

                CompactTuningSlider(
                    label = "Air Cursor Speed",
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
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun CompactTuningSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = BtPalette.TextSecondary,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = BtPalette.CyanAccent,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = BtPalette.CyanAccent,
                activeTrackColor = BtPalette.CyanAccent,
                inactiveTrackColor = BtPalette.BorderBright,
            ),
        )
    }
}
