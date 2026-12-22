package com.example.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.bluetooth.MotionSensorTelemetry
import com.example.ui.theme.StudioSage
import com.example.viewmodel.BtMousePreferences
import kotlin.math.abs

@Composable
fun AirMouseWorkspace(
    isConnected: Boolean,
    isAirAimHeld: Boolean,
    isAirAimLocked: Boolean,
    telemetry: MotionSensorTelemetry,
    prefs: BtMousePreferences,
    onAirAimHeldChange: (Boolean) -> Unit,
    onToggleAirLock: () -> Unit,
    onToggleTiltScroll: (Boolean) -> Unit,
    onRecenterTilt: () -> Unit,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    onAirSensitivityChange: (Float) -> Unit,
    onTiltSpeedChange: (Float) -> Unit,
    onTiltDeadzoneChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val aimActive = (isAirAimHeld || isAirAimLocked) && telemetry.hasGyroscope
    val borderColor by animateColorAsState(
        targetValue = when {
            aimActive && isConnected -> StudioSage
            telemetry.tiltScrollActive && abs(telemetry.relativeTiltDeg) > prefs.tiltDeadzoneDeg -> Color(0xFF38BDF8)
            else -> Color(0xFF334155)
        },
        label = "air_border_color"
    )
    val holdScale by animateFloatAsState(
        targetValue = if (isAirAimHeld) 0.96f else 1f,
        label = "air_hold_scale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live Gyroscope Crosshair & Tilt Angle Radar
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color(0xFF0F172A),
            border = BorderStroke(1.5.dp, borderColor),
            shadowElevation = 5.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(178.dp)
                .testTag("bt_air_radar")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF1E293B), Color(0xFF0B1120)),
                            center = center,
                            radius = size.maxDimension * 0.72f
                        )
                    )
                    val maxR = size.minDimension * 0.38f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = maxR,
                        center = center,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.12f),
                        radius = maxR * 0.55f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.09f),
                        start = Offset(center.x - maxR - 10.dp.toPx(), center.y),
                        end = Offset(center.x + maxR + 10.dp.toPx(), center.y),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.09f),
                        start = Offset(center.x, center.y - maxR - 10.dp.toPx()),
                        end = Offset(center.x, center.y + maxR + 10.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )

                    // Live Tilt Scroll vertical bar on right edge of radar
                    if (telemetry.tiltScrollActive) {
                        val barX = size.width - 24.dp.toPx()
                        val barTop = 28.dp.toPx()
                        val barH = size.height - 56.dp.toPx()
                        val barMid = barTop + barH / 2f
                        drawLine(
                            color = Color.White.copy(alpha = 0.14f),
                            start = Offset(barX, barTop),
                            end = Offset(barX, barTop + barH),
                            strokeWidth = 4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        val frac = (telemetry.relativeTiltDeg / 35f).coerceIn(-1f, 1f)
                        val activeY = barMid + frac * (barH / 2f)
                        val activeTiltColor = if (abs(telemetry.relativeTiltDeg) > prefs.tiltDeadzoneDeg) {
                            Color(0xFF38BDF8)
                        } else {
                            Color.White.copy(alpha = 0.4f)
                        }
                        drawLine(
                            color = activeTiltColor,
                            start = Offset(barX, barMid),
                            end = Offset(barX, activeY),
                            strokeWidth = 5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawRect(
                            color = Color.White.copy(alpha = 0.25f),
                            topLeft = Offset(barX - 6.dp.toPx(), barMid - 1.dp.toPx()),
                            size = Size(12.dp.toPx(), 2.dp.toPx())
                        )
                    }

                    // Live Gyro velocity dot
                    val dotPos = Offset(
                        x = center.x + telemetry.liveCursorVx * maxR,
                        y = center.y + telemetry.liveCursorVy * maxR,
                    )
                    val dotColor = when {
                        aimActive -> StudioSage
                        telemetry.hasGyroscope -> Color(0xFF94A3B8)
                        else -> Color(0xFFEF4444)
                    }
                    if (aimActive) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(dotColor.copy(alpha = 0.42f), Color.Transparent),
                                center = dotPos,
                                radius = 34.dp.toPx()
                            ),
                            radius = 34.dp.toPx(),
                            center = dotPos
                        )
                    }
                    drawCircle(color = dotColor, radius = 7.dp.toPx(), center = dotPos)
                }

                // Top-left live sensor badge
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ScreenRotation,
                            contentDescription = null,
                            tint = if (aimActive) StudioSage else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                !telemetry.hasGyroscope -> "No Gyroscope"
                                aimActive -> "AIR LIVE"
                                else -> "Gyro Ready"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (aimActive) StudioSage else Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                // Bottom hint
                Text(
                    text = when {
                        !telemetry.hasGyroscope -> "Use Trackpad / Tilt Scroll on this phone"
                        aimActive -> "Move wrist gently to steer tablet cursor"
                        else -> "Hold button below or toggle Lock to steer"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.56f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp, start = 16.dp, end = 16.dp)
                )

                // Top-right live tilt angle readout
                if (telemetry.tiltScrollActive) {
                    Text(
                        text = "%+.0f°".format(telemetry.relativeTiltDeg),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (abs(telemetry.relativeTiltDeg) > prefs.tiltDeadzoneDeg) {
                            Color(0xFF38BDF8)
                        } else {
                            Color.White.copy(alpha = 0.55f)
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp)
                    )
                }
            }
        }

        // Giant Hold-to-Aim + Lock Toggle row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (aimActive) StudioSage.copy(alpha = 0.22f) else MaterialTheme.colorScheme.primary,
                border = BorderStroke(
                    width = if (aimActive) 2.dp else 0.dp,
                    color = if (aimActive) StudioSage else Color.Transparent
                ),
                shadowElevation = if (isAirAimHeld) 0.dp else 4.dp,
                modifier = Modifier
                    .weight(1.6f)
                    .fillMaxHeight()
                    .scale(holdScale)
                    .testTag("bt_air_hold_button")
                    .pointerInput(telemetry.hasGyroscope) {
                        if (!telemetry.hasGyroscope) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onAirAimHeldChange(true)
                            do {
                                val ev = awaitPointerEvent()
                            } while (ev.changes.any { it.pressed })
                            onAirAimHeldChange(false)
                        }
                    }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ScreenRotation,
                        contentDescription = "Hold to aim",
                        tint = if (aimActive) StudioSage else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (isAirAimLocked) "AIR AIM LOCKED" else if (isAirAimHeld) "AIMING…" else "HOLD TO AIM",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (aimActive) StudioSage else MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Surface(
                onClick = onToggleAirLock,
                enabled = telemetry.hasGyroscope,
                shape = RoundedCornerShape(22.dp),
                color = if (isAirAimLocked) StudioSage.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (isAirAimLocked) 1.5.dp else 1.dp,
                    color = if (isAirAimLocked) StudioSage else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
                ),
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .testTag("bt_air_lock_button")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isAirAimLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = "Toggle Air Aim Lock",
                        tint = if (isAirAimLocked) StudioSage else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (isAirAimLocked) "Locked" else "Lock Aim",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isAirAimLocked) StudioSage else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Tactile Click Buttons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onLeftClick,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .weight(1.3f)
                    .fillMaxHeight()
                    .testTag("bt_air_left_click")
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.TouchApp, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Left Click", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
            Surface(
                onClick = onRightClick,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("bt_air_right_click")
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Mouse, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Right", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Tilt Scroll Card + Quick Sliders
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = "Tilt scroll",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text("Tilt Scroll (Hands-Free)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (telemetry.hasTiltSensor) {
                                    "Tilt forward/back to scroll • Works in Blackout too"
                                } else {
                                    "No gravity/accelerometer sensor found"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Switch(
                        checked = prefs.tiltScrollEnabled && telemetry.hasTiltSensor,
                        onCheckedChange = { if (telemetry.hasTiltSensor) onToggleTiltScroll(it) },
                        enabled = telemetry.hasTiltSensor,
                        modifier = Modifier.testTag("bt_tilt_scroll_switch")
                    )
                }

                if (telemetry.hasTiltSensor && prefs.tiltScrollEnabled) {
                    OutlinedButton(
                        onClick = onRecenterTilt,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bt_tilt_recenter_btn")
                    ) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Recenter Neutral Angle")
                    }
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Air Cursor Speed", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("%.2fx".format(prefs.airSensitivity), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = prefs.airSensitivity,
                        onValueChange = onAirSensitivityChange,
                        valueRange = 0.6f..3.5f
                    )
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tilt Scroll Speed", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("%.2fx".format(prefs.tiltScrollSpeed), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = prefs.tiltScrollSpeed,
                        onValueChange = onTiltSpeedChange,
                        valueRange = 0.4f..2.5f
                    )
                }

                Column {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tilt Deadzone", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("±%.0f°".format(prefs.tiltDeadzoneDeg), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = prefs.tiltDeadzoneDeg,
                        onValueChange = onTiltDeadzoneChange,
                        valueRange = 4f..20f
                    )
                }
            }
        }
    }
}
