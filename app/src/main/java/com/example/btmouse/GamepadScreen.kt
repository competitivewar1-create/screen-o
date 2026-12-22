package com.example.btmouse

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private fun Context.findGamepadActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Composable
fun GamepadScreen(
    state: GamepadState,
    settings: MouseSettings,
    isFullscreen: Boolean,
    hasTiltSensor: Boolean,
    onButtonChanged: (Int, Boolean) -> Unit,
    onHatChanged: (Int) -> Unit,
    onLeftStickChanged: (Float, Float) -> Unit,
    onRightStickChanged: (Float, Float) -> Unit,
    onToggleTiltSteer: () -> Unit,
    onToggleFullscreen: (Boolean) -> Unit,
    onReleaseAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current

    fun buzz() {
        if (settings.hapticFeedback) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    // Release all stuck gamepad inputs if user leaves composable
    DisposableEffect(Unit) {
        onDispose { onReleaseAll() }
    }

    // Fullscreen landscape console grip mode
    if (isFullscreen) {
        BackHandler { onToggleFullscreen(false) }
        DisposableEffect(Unit) {
            val activity = context.findGamepadActivity()
            val prevOrient = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            val window = activity?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            onDispose {
                activity?.requestedOrientation = prevOrient
                controller?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = if (isFullscreen) 14.dp else 16.dp, vertical = if (isFullscreen) 8.dp else 6.dp),
    ) {
        val isWide = maxWidth >= 560.dp || isFullscreen
        if (isWide) {
            LandscapeGamepadLayout(
                state = state,
                isFullscreen = isFullscreen,
                hasTiltSensor = hasTiltSensor,
                onButtonChanged = { m, p -> if (p) buzz(); onButtonChanged(m, p) },
                onHatChanged = onHatChanged,
                onLeftStickChanged = onLeftStickChanged,
                onRightStickChanged = onRightStickChanged,
                onToggleTiltSteer = onToggleTiltSteer,
                onToggleFullscreen = onToggleFullscreen,
            )
        } else {
            PortraitGamepadLayout(
                state = state,
                hasTiltSensor = hasTiltSensor,
                onButtonChanged = { m, p -> if (p) buzz(); onButtonChanged(m, p) },
                onHatChanged = onHatChanged,
                onLeftStickChanged = onLeftStickChanged,
                onRightStickChanged = onRightStickChanged,
                onToggleTiltSteer = onToggleTiltSteer,
                onEnterFullscreen = { onToggleFullscreen(true) },
            )
        }
    }
}

@Composable
private fun LandscapeGamepadLayout(
    state: GamepadState,
    isFullscreen: Boolean,
    hasTiltSensor: Boolean,
    onButtonChanged: (Int, Boolean) -> Unit,
    onHatChanged: (Int) -> Unit,
    onLeftStickChanged: (Float, Float) -> Unit,
    onRightStickChanged: (Float, Float) -> Unit,
    onToggleTiltSteer: () -> Unit,
    onToggleFullscreen: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Shoulder Triggers Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShoulderButton(
                    label = "L2 / LT",
                    pressed = (state.buttons and GamepadButtons.LT_DIGITAL) != 0,
                    onPressChanged = { onButtonChanged(GamepadButtons.LT_DIGITAL, it) },
                    accent = BtPalette.AmberWarn,
                    width = 96.dp,
                    testTag = "gp_lt",
                )
                ShoulderButton(
                    label = "L1 / LB",
                    pressed = (state.buttons and GamepadButtons.LB) != 0,
                    onPressChanged = { onButtonChanged(GamepadButtons.LB, it) },
                    accent = BtPalette.CyanAccent,
                    width = 88.dp,
                    testTag = "gp_lb",
                )
            }

            // Center utility pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SmallUtilityPill(
                    label = "SELECT",
                    active = (state.buttons and GamepadButtons.SELECT) != 0,
                    onPressChanged = { onButtonChanged(GamepadButtons.SELECT, it) },
                    testTag = "gp_select",
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (state.tiltSteerEnabled) BtPalette.EmeraldContainer else BtPalette.SurfaceRaised,
                    border = BorderStroke(
                        1.dp,
                        if (state.tiltSteerEnabled) BtPalette.EmeraldLive else BtPalette.BorderHairline,
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(enabled = hasTiltSensor, onClick = onToggleTiltSteer)
                        .testTag("gp_tilt_steer"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ScreenRotation,
                            contentDescription = "Tilt Steer",
                            tint = if (state.tiltSteerEnabled) BtPalette.EmeraldLive else BtPalette.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (state.tiltSteerEnabled) "STEER ON" else "TILT",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.tiltSteerEnabled) BtPalette.EmeraldLive else BtPalette.TextSecondary,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = BtPalette.SurfaceRaised,
                    border = BorderStroke(1.dp, BtPalette.BorderBright),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onToggleFullscreen(!isFullscreen) }
                        .testTag("gp_fullscreen_toggle"),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                            contentDescription = "Toggle Fullscreen",
                            tint = BtPalette.CyanAccent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                SmallUtilityPill(
                    label = "START",
                    active = (state.buttons and GamepadButtons.START) != 0,
                    onPressChanged = { onButtonChanged(GamepadButtons.START, it) },
                    testTag = "gp_start",
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShoulderButton(
                    label = "R1 / RB",
                    pressed = (state.buttons and GamepadButtons.RB) != 0,
                    onPressChanged = { onButtonChanged(GamepadButtons.RB, it) },
                    accent = BtPalette.CyanAccent,
                    width = 88.dp,
                    testTag = "gp_rb",
                )
                ShoulderButton(
                    label = "R2 / RT",
                    pressed = (state.buttons and GamepadButtons.RT_DIGITAL) != 0,
                    onPressChanged = { onButtonChanged(GamepadButtons.RT_DIGITAL, it) },
                    accent = BtPalette.AmberWarn,
                    width = 96.dp,
                    testTag = "gp_rt",
                )
            }
        }

        // Main Dual-Thumb Console Area
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left Cluster: Stick + D-Pad
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnalogStickPad(
                        label = "L",
                        x = state.leftX,
                        y = state.leftY,
                        sizeDp = 128.dp,
                        onMoved = onLeftStickChanged,
                        testTag = "gp_left_stick",
                    )
                    Spacer(Modifier.height(6.dp))
                    SmallUtilityPill(
                        label = "L3",
                        active = (state.buttons and GamepadButtons.L3) != 0,
                        onPressChanged = { onButtonChanged(GamepadButtons.L3, it) },
                        testTag = "gp_l3",
                    )
                }
                DPad8Way(
                    hat = state.hat,
                    sizeDp = 128.dp,
                    onHatChanged = onHatChanged,
                )
            }

            // Center Home + Live Axis Indicator
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HomeGuideButton(
                    active = (state.buttons and GamepadButtons.HOME) != 0,
                    onPressChanged = { onButtonChanged(GamepadButtons.HOME, it) },
                )
                Text(
                    text = "L ${formatAxis(state.leftX)},${formatAxis(state.leftY)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BtPalette.TextMuted,
                )
                Text(
                    text = "R ${formatAxis(state.rightX)},${formatAxis(state.rightY)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BtPalette.TextMuted,
                )
            }

            // Right Cluster: R-Stick + ABXY
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnalogStickPad(
                        label = "R",
                        x = state.rightX,
                        y = state.rightY,
                        sizeDp = 128.dp,
                        onMoved = onRightStickChanged,
                        testTag = "gp_right_stick",
                    )
                    Spacer(Modifier.height(6.dp))
                    SmallUtilityPill(
                        label = "R3",
                        active = (state.buttons and GamepadButtons.R3) != 0,
                        onPressChanged = { onButtonChanged(GamepadButtons.R3, it) },
                        testTag = "gp_r3",
                    )
                }
                AbxyDiamondPad(
                    buttons = state.buttons,
                    padSize = 148.dp,
                    buttonSize = 50.dp,
                    onButtonChanged = onButtonChanged,
                )
            }
        }
    }
}

@Composable
private fun PortraitGamepadLayout(
    state: GamepadState,
    hasTiltSensor: Boolean,
    onButtonChanged: (Int, Boolean) -> Unit,
    onHatChanged: (Int) -> Unit,
    onLeftStickChanged: (Float, Float) -> Unit,
    onRightStickChanged: (Float, Float) -> Unit,
    onToggleTiltSteer: () -> Unit,
    onEnterFullscreen: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Rotate to Landscape Fullscreen + Tilt Steer Bar
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = BtPalette.SurfaceDark,
            border = BorderStroke(1.dp, BtPalette.BorderHairline),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Filled.SportsEsports,
                        contentDescription = null,
                        tint = BtPalette.CyanAccent,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "HID Gamepad (Report 3)",
                            style = MaterialTheme.typography.titleSmall,
                            color = BtPalette.TextPrimary,
                        )
                        Text(
                            text = "Unpair & re-pair once if old device ignores gamepad.",
                            style = MaterialTheme.typography.bodySmall,
                            color = BtPalette.TextMuted,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BtPalette.CyanDim,
                    border = BorderStroke(1.dp, BtPalette.CyanAccent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onEnterFullscreen)
                        .testTag("gp_fullscreen_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fullscreen,
                            contentDescription = "Fullscreen Landscape",
                            tint = BtPalette.CyanAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Landscape",
                            style = MaterialTheme.typography.labelMedium,
                            color = BtPalette.CyanAccent,
                        )
                    }
                }
            }
        }

        // Shoulder Triggers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShoulderButton(
                label = "L2 / LT",
                pressed = (state.buttons and GamepadButtons.LT_DIGITAL) != 0,
                onPressChanged = { onButtonChanged(GamepadButtons.LT_DIGITAL, it) },
                accent = BtPalette.AmberWarn,
                modifier = Modifier.weight(1f),
                testTag = "gp_lt",
            )
            ShoulderButton(
                label = "L1 / LB",
                pressed = (state.buttons and GamepadButtons.LB) != 0,
                onPressChanged = { onButtonChanged(GamepadButtons.LB, it) },
                accent = BtPalette.CyanAccent,
                modifier = Modifier.weight(1f),
                testTag = "gp_lb",
            )
            ShoulderButton(
                label = "R1 / RB",
                pressed = (state.buttons and GamepadButtons.RB) != 0,
                onPressChanged = { onButtonChanged(GamepadButtons.RB, it) },
                accent = BtPalette.CyanAccent,
                modifier = Modifier.weight(1f),
                testTag = "gp_rb",
            )
            ShoulderButton(
                label = "R2 / RT",
                pressed = (state.buttons and GamepadButtons.RT_DIGITAL) != 0,
                onPressChanged = { onButtonChanged(GamepadButtons.RT_DIGITAL, it) },
                accent = BtPalette.AmberWarn,
                modifier = Modifier.weight(1f),
                testTag = "gp_rt",
            )
        }

        // D-Pad + ABXY Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DPad8Way(
                hat = state.hat,
                sizeDp = 152.dp,
                onHatChanged = onHatChanged,
            )
            AbxyDiamondPad(
                buttons = state.buttons,
                padSize = 158.dp,
                buttonSize = 52.dp,
                onButtonChanged = onButtonChanged,
            )
        }

        // Center Menu Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SmallUtilityPill(
                label = "SELECT",
                active = (state.buttons and GamepadButtons.SELECT) != 0,
                onPressChanged = { onButtonChanged(GamepadButtons.SELECT, it) },
                modifier = Modifier.weight(1f),
                testTag = "gp_select",
            )
            HomeGuideButton(
                active = (state.buttons and GamepadButtons.HOME) != 0,
                onPressChanged = { onButtonChanged(GamepadButtons.HOME, it) },
            )
            SmallUtilityPill(
                label = "START",
                active = (state.buttons and GamepadButtons.START) != 0,
                onPressChanged = { onButtonChanged(GamepadButtons.START, it) },
                modifier = Modifier.weight(1f),
                testTag = "gp_start",
            )
        }

        // Dual Analog Sticks + L3 / R3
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnalogStickPad(
                            label = "L",
                            x = state.leftX,
                            y = state.leftY,
                            sizeDp = 128.dp,
                            onMoved = onLeftStickChanged,
                            testTag = "gp_left_stick",
                        )
                        Spacer(Modifier.height(6.dp))
                        SmallUtilityPill(
                            label = "L3",
                            active = (state.buttons and GamepadButtons.L3) != 0,
                            onPressChanged = { onButtonChanged(GamepadButtons.L3, it) },
                            testTag = "gp_l3",
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AnalogStickPad(
                            label = "R",
                            x = state.rightX,
                            y = state.rightY,
                            sizeDp = 128.dp,
                            onMoved = onRightStickChanged,
                            testTag = "gp_right_stick",
                        )
                        Spacer(Modifier.height(6.dp))
                        SmallUtilityPill(
                            label = "R3",
                            active = (state.buttons and GamepadButtons.R3) != 0,
                            onPressChanged = { onButtonChanged(GamepadButtons.R3, it) },
                            testTag = "gp_r3",
                        )
                    }
                }

                // Tilt-to-Steer Toggle + Telemetry
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (state.tiltSteerEnabled) BtPalette.EmeraldContainer else BtPalette.SurfaceRaised,
                        border = BorderStroke(
                            1.dp,
                            if (state.tiltSteerEnabled) BtPalette.EmeraldLive else BtPalette.BorderHairline,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = hasTiltSensor, onClick = onToggleTiltSteer)
                            .testTag("gp_tilt_steer"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ScreenRotation,
                                contentDescription = "Tilt Steer",
                                tint = if (state.tiltSteerEnabled) BtPalette.EmeraldLive else BtPalette.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (state.tiltSteerEnabled) "Tilt Steer: ON" else "Tilt Steer (Racing)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.tiltSteerEnabled) BtPalette.EmeraldLive else BtPalette.TextSecondary,
                            )
                        }
                    }

                    Text(
                        text = "L ${formatAxis(state.leftX)},${formatAxis(state.leftY)}  R ${formatAxis(state.rightX)},${formatAxis(state.rightY)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = BtPalette.TextMuted,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ShoulderButton(
    label: String,
    pressed: Boolean,
    onPressChanged: (Boolean) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    width: Dp? = null,
    testTag: String = "",
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (pressed) accent.copy(alpha = 0.25f) else BtPalette.SurfaceRaised,
        border = BorderStroke(
            width = if (pressed) 1.5.dp else 1.dp,
            color = if (pressed) accent else BtPalette.BorderBright,
        ),
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier)
            .heightIn(min = 50.dp)
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    onPressChanged(false)
                }
            }
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (pressed) accent else BtPalette.TextPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SmallUtilityPill(
    label: String,
    active: Boolean,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) BtPalette.CyanDim else BtPalette.SurfaceRaised,
        border = BorderStroke(1.dp, if (active) BtPalette.CyanAccent else BtPalette.BorderHairline),
        modifier = modifier
            .heightIn(min = 48.dp)
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    onPressChanged(false)
                }
            }
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) BtPalette.CyanAccent else BtPalette.TextSecondary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun HomeGuideButton(
    active: Boolean,
    onPressChanged: (Boolean) -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = if (active) BtPalette.CyanDim else BtPalette.SurfaceRaised,
        border = BorderStroke(1.5.dp, if (active) BtPalette.CyanAccent else BtPalette.BorderBright),
        modifier = Modifier
            .size(48.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    onPressChanged(false)
                }
            }
            .testTag("gp_home"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Home,
                contentDescription = "Gamepad Home",
                tint = if (active) BtPalette.CyanAccent else BtPalette.TextPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun DPad8Way(
    hat: Int,
    sizeDp: Dp,
    onHatChanged: (Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .testTag("gp_dpad")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun updateHat(pos: Offset) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val dx = pos.x - cx
                        val dy = pos.y - cy
                        if (hypot(dx, dy) < size.width * 0.14f) {
                            onHatChanged(GamepadHat.NEUTRAL)
                            return
                        }
                        // Angle: 0 = Up, clockwise in 45° sectors
                        val deg = ((atan2(dx.toDouble(), -dy.toDouble()) * 180.0 / PI) + 360.0) % 360.0
                        val sector = (((deg + 22.5) % 360.0) / 45.0).toInt().coerceIn(0, 7)
                        onHatChanged(sector)
                    }
                    updateHat(down.position)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val ptr = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ptr.pressed) break
                        updateHat(ptr.position)
                        ptr.consume()
                    }
                    onHatChanged(GamepadHat.NEUTRAL)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val armW = w * 0.34f
            val corner = CornerRadius(14.dp.toPx(), 14.dp.toPx())

            drawCircle(
                color = BtPalette.SurfaceDark,
                radius = w * 0.49f,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = BtPalette.BorderHairline,
                radius = w * 0.49f,
                center = Offset(cx, cy),
                style = Stroke(1.2.dp.toPx()),
            )
            // Vertical cross bar
            drawRoundRect(
                color = BtPalette.SurfaceRaised,
                topLeft = Offset(cx - armW / 2f, h * 0.08f),
                size = Size(armW, h * 0.84f),
                cornerRadius = corner,
            )
            // Horizontal cross bar
            drawRoundRect(
                color = BtPalette.SurfaceRaised,
                topLeft = Offset(w * 0.08f, cy - armW / 2f),
                size = Size(w * 0.84f, armW),
                cornerRadius = corner,
            )

            val upOn = hat == GamepadHat.UP || hat == GamepadHat.UP_LEFT || hat == GamepadHat.UP_RIGHT
            val dnOn = hat == GamepadHat.DOWN || hat == GamepadHat.DOWN_LEFT || hat == GamepadHat.DOWN_RIGHT
            val ltOn = hat == GamepadHat.LEFT || hat == GamepadHat.UP_LEFT || hat == GamepadHat.DOWN_LEFT
            val rtOn = hat == GamepadHat.RIGHT || hat == GamepadHat.UP_RIGHT || hat == GamepadHat.DOWN_RIGHT

            val dotR = 6.dp.toPx()
            drawCircle(if (upOn) BtPalette.CyanAccent else BtPalette.TextMuted, dotR, Offset(cx, h * 0.22f))
            drawCircle(if (dnOn) BtPalette.CyanAccent else BtPalette.TextMuted, dotR, Offset(cx, h * 0.78f))
            drawCircle(if (ltOn) BtPalette.CyanAccent else BtPalette.TextMuted, dotR, Offset(w * 0.22f, cy))
            drawCircle(if (rtOn) BtPalette.CyanAccent else BtPalette.TextMuted, dotR, Offset(w * 0.78f, cy))

            drawCircle(BtPalette.Obsidian, w * 0.09f, Offset(cx, cy))
        }
    }
}

@Composable
private fun AnalogStickPad(
    label: String,
    x: Float,
    y: Float,
    sizeDp: Dp,
    onMoved: (Float, Float) -> Unit,
    testTag: String,
) {
    val active = hypot(x, y) > 0.05f
    Box(
        modifier = Modifier
            .size(sizeDp)
            .testTag(testTag)
            .pointerInput(label) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun emit(pos: Offset) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val maxR = size.width * 0.36f
                        val dx = pos.x - cx
                        val dy = pos.y - cy
                        val dist = hypot(dx, dy)
                        val clamped = if (dist > maxR) maxR / dist else 1f
                        val nx = (dx * clamped / maxR).coerceIn(-1f, 1f)
                        val ny = (dy * clamped / maxR).coerceIn(-1f, 1f)
                        onMoved(nx, ny)
                    }
                    emit(down.position)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val ptr = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ptr.pressed) break
                        emit(ptr.position)
                        ptr.consume()
                    }
                    onMoved(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.width * 0.48f
            val travelR = size.width * 0.30f
            val knobR = size.width * 0.21f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF141D2E), BtPalette.TrackpadBase),
                    center = Offset(cx, cy),
                    radius = outerR,
                ),
                radius = outerR,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = if (active) BtPalette.CyanAccent.copy(alpha = 0.65f) else BtPalette.BorderBright,
                radius = outerR,
                center = Offset(cx, cy),
                style = Stroke(1.4.dp.toPx()),
            )
            drawCircle(
                color = BtPalette.BorderHairline,
                radius = travelR,
                center = Offset(cx, cy),
                style = Stroke(1.dp.toPx()),
            )

            val kx = cx + x.coerceIn(-1f, 1f) * travelR
            val ky = cy + y.coerceIn(-1f, 1f) * travelR

            if (active) {
                drawLine(
                    color = BtPalette.CyanAccent.copy(alpha = 0.45f),
                    start = Offset(cx, cy),
                    end = Offset(kx, ky),
                    strokeWidth = 3.dp.toPx(),
                )
            }
            drawCircle(
                color = if (active) BtPalette.CyanDim else BtPalette.SurfaceRaised,
                radius = knobR,
                center = Offset(kx, ky),
            )
            drawCircle(
                color = if (active) BtPalette.CyanAccent else BtPalette.BorderBright,
                radius = knobR,
                center = Offset(kx, ky),
                style = Stroke(2.dp.toPx()),
            )
        }
        if (!active) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = BtPalette.TextMuted,
            )
        }
    }
}

@Composable
private fun AbxyDiamondPad(
    buttons: Int,
    padSize: Dp,
    buttonSize: Dp,
    onButtonChanged: (Int, Boolean) -> Unit,
) {
    Box(modifier = Modifier.size(padSize)) {
        FaceActionButton(
            label = "Y",
            color = BtPalette.AmberWarn,
            pressed = (buttons and GamepadButtons.Y) != 0,
            buttonSize = buttonSize,
            onPressChanged = { onButtonChanged(GamepadButtons.Y, it) },
            modifier = Modifier.align(Alignment.TopCenter),
            testTag = "gp_y",
        )
        FaceActionButton(
            label = "X",
            color = BtPalette.CyanAccent,
            pressed = (buttons and GamepadButtons.X) != 0,
            buttonSize = buttonSize,
            onPressChanged = { onButtonChanged(GamepadButtons.X, it) },
            modifier = Modifier.align(Alignment.CenterStart),
            testTag = "gp_x",
        )
        FaceActionButton(
            label = "B",
            color = BtPalette.CoralError,
            pressed = (buttons and GamepadButtons.B) != 0,
            buttonSize = buttonSize,
            onPressChanged = { onButtonChanged(GamepadButtons.B, it) },
            modifier = Modifier.align(Alignment.CenterEnd),
            testTag = "gp_b",
        )
        FaceActionButton(
            label = "A",
            color = BtPalette.EmeraldLive,
            pressed = (buttons and GamepadButtons.A) != 0,
            buttonSize = buttonSize,
            onPressChanged = { onButtonChanged(GamepadButtons.A, it) },
            modifier = Modifier.align(Alignment.BottomCenter),
            testTag = "gp_a",
        )
    }
}

@Composable
private fun FaceActionButton(
    label: String,
    color: Color,
    pressed: Boolean,
    buttonSize: Dp,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "",
) {
    Surface(
        shape = CircleShape,
        color = if (pressed) color.copy(alpha = 0.35f) else BtPalette.SurfaceRaised,
        border = BorderStroke(
            width = if (pressed) 2.5.dp else 1.5.dp,
            color = if (pressed) color else color.copy(alpha = 0.55f),
        ),
        modifier = modifier
            .size(buttonSize)
            .pointerInput(label) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    onPressChanged(false)
                }
            }
            .testTag(testTag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (pressed) Color.White else color,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun formatAxis(v: Float): String = (v * 100f).roundToInt().toString().padStart(3, ' ')
