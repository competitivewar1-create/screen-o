package com.example.btmouse

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import kotlin.math.abs

@Composable
fun TrackpadScreen(
    pressedButtons: Int,
    settings: MouseSettings,
    onMoveCursor: (Float, Float) -> Unit,
    onScrollVertical: (Float) -> Unit,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    onLeftPressChanged: (Boolean) -> Unit,
    onMiddlePressChanged: (Boolean) -> Unit,
    onRightPressChanged: (Boolean) -> Unit,
    onToggleDragLock: () -> Unit,
    onConsumerAction: (ConsumerAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val leftActive = (pressedButtons and BluetoothHidMouseController.BUTTON_LEFT) != 0
    val middleActive = (pressedButtons and BluetoothHidMouseController.BUTTON_MIDDLE) != 0
    val rightActive = (pressedButtons and BluetoothHidMouseController.BUTTON_RIGHT) != 0

    var touchPos by remember { mutableStateOf<Offset?>(null) }
    var twoFingerActive by remember { mutableStateOf(false) }
    var scrollOffsetPx by remember { mutableFloatStateOf(0f) }
    var scrollTouching by remember { mutableStateOf(false) }

    val rippleAlpha by animateFloatAsState(
        targetValue = if (touchPos != null) 1f else 0f,
        animationSpec = tween(if (touchPos != null) 80 else 320),
        label = "pad_ripple_alpha",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Trackpad + Right-Edge Vertical Scroll Strip
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Anodized Obsidian Multi-Touch Surface
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF131B2A), BtPalette.TrackpadBase),
                            radius = 900f,
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = if (twoFingerActive || leftActive) {
                            BtPalette.CyanAccent.copy(alpha = 0.65f)
                        } else {
                            BtPalette.BorderBright
                        },
                        shape = RoundedCornerShape(24.dp),
                    )
                    .semantics { contentDescription = "Multi-touch Bluetooth trackpad" }
                    .testTag("trackpad_surface")
                    .pointerInput(settings.tapToClick, settings.hapticFeedback) {
                        var lastTapUpMs = 0L
                        awaitEachGesture {
                            val firstDown = awaitFirstDown(requireUnconsumed = false)
                            val downTime = System.currentTimeMillis()
                            val downPos = firstDown.position
                            var totalMove = 0f
                            var maxPointers = 1
                            var lastTwoFingerAvgY: Float? = null
                            var doubleTapDrag = (downTime - lastTapUpMs) < 260L

                            if (doubleTapDrag) {
                                onLeftPressChanged(true)
                                if (settings.hapticFeedback) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                            touchPos = downPos

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val pressedPointers = event.changes.filter { it.pressed }
                                if (pressedPointers.size > maxPointers) {
                                    maxPointers = pressedPointers.size
                                }
                                if (pressedPointers.isEmpty()) break

                                if (pressedPointers.size >= 2) {
                                    twoFingerActive = true
                                    val avgY = pressedPointers.map { it.position.y }.average().toFloat()
                                    val avgX = pressedPointers.map { it.position.x }.average().toFloat()
                                    touchPos = Offset(avgX, avgY)
                                    val prevY = lastTwoFingerAvgY
                                    if (prevY != null) {
                                        val dy = avgY - prevY
                                        if (abs(dy) > 0.25f) {
                                            totalMove += abs(dy)
                                            onScrollVertical(dy * 1.1f)
                                        }
                                    }
                                    lastTwoFingerAvgY = avgY
                                    event.changes.forEach { it.consume() }
                                } else {
                                    twoFingerActive = false
                                    lastTwoFingerAvgY = null
                                    val ptr = pressedPointers.first()
                                    val delta = ptr.positionChange()
                                    touchPos = ptr.position
                                    if (maxPointers == 1 && (abs(delta.x) > 0.1f || abs(delta.y) > 0.1f)) {
                                        totalMove += abs(delta.x) + abs(delta.y)
                                        onMoveCursor(delta.x, delta.y)
                                    }
                                    ptr.consume()
                                }
                            }

                            val upTime = System.currentTimeMillis()
                            val elapsed = upTime - downTime
                            touchPos = null
                            twoFingerActive = false

                            if (doubleTapDrag) {
                                onLeftPressChanged(false)
                                lastTapUpMs = 0L
                            } else if (totalMove < 14f && elapsed < 280L) {
                                if (maxPointers >= 2) {
                                    onRightClick()
                                    if (settings.hapticFeedback) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    lastTapUpMs = 0L
                                } else if (settings.tapToClick) {
                                    onLeftClick()
                                    if (settings.hapticFeedback) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    lastTapUpMs = upTime
                                }
                            } else {
                                lastTapUpMs = 0L
                            }
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 28.dp.toPx()
                    var y = step
                    while (y < size.height - 12f) {
                        var x = step
                        while (x < size.width - 12f) {
                            drawCircle(
                                color = BtPalette.TrackpadDot,
                                radius = 1.6.dp.toPx(),
                                center = Offset(x, y),
                            )
                            x += step
                        }
                        y += step
                    }

                    // Active finger ripple glow
                    touchPos?.let { pos ->
                        val glowColor = if (twoFingerActive) BtPalette.EmeraldLive else BtPalette.CyanAccent
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    glowColor.copy(alpha = 0.34f * rippleAlpha),
                                    Color.Transparent,
                                ),
                                center = pos,
                                radius = 64.dp.toPx(),
                            ),
                            radius = 64.dp.toPx(),
                            center = pos,
                        )
                        drawCircle(
                            color = glowColor.copy(alpha = 0.8f * rippleAlpha),
                            radius = 12.dp.toPx(),
                            center = pos,
                            style = Stroke(width = 1.8.dp.toPx()),
                        )
                        drawCircle(
                            color = glowColor.copy(alpha = rippleAlpha),
                            radius = 3.5.dp.toPx(),
                            center = pos,
                        )
                    }
                }

                // Subtle gesture legend
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = when {
                            twoFingerActive -> "2-FINGER SCROLL"
                            leftActive -> "DRAGGING"
                            else -> "1F MOVE / TAP  •  2F SCROLL / RIGHT-CLICK"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            twoFingerActive -> BtPalette.EmeraldLive
                            leftActive -> BtPalette.AmberWarn
                            else -> BtPalette.TextMuted
                        },
                    )
                }
            }

            // Dedicated Right-Edge Vertical Scroll Strip (>= 56.dp wide)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (scrollTouching) Color(0xFF142133) else BtPalette.SurfaceDark,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (scrollTouching) BtPalette.CyanAccent.copy(alpha = 0.7f) else BtPalette.BorderBright,
                ),
                modifier = Modifier
                    .width(56.dp)
                    .fillMaxHeight()
                    .semantics { contentDescription = "Vertical scroll strip" }
                    .testTag("scroll_strip")
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            scrollTouching = true
                            var lastY = down.position.y
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val ptr = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ptr.pressed) break
                                val dy = ptr.position.y - lastY
                                lastY = ptr.position.y
                                if (abs(dy) > 0.25f) {
                                    scrollOffsetPx = (scrollOffsetPx + dy) % 24f
                                    onScrollVertical(dy * 1.45f)
                                }
                                ptr.consume()
                            }
                            scrollTouching = false
                        }
                    },
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val spacing = 18.dp.toPx()
                        val offset = ((scrollOffsetPx % spacing) + spacing) % spacing
                        var y = offset + 28.dp.toPx()
                        val activeColor = if (scrollTouching) BtPalette.CyanAccent else BtPalette.BorderBright
                        while (y < size.height - 28.dp.toPx()) {
                            val halfW = if (scrollTouching) 13.dp.toPx() else 9.dp.toPx()
                            drawRoundRect(
                                color = activeColor,
                                topLeft = Offset((size.width - halfW * 2) / 2f, y - 1.5.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(halfW * 2, 3.dp.toPx()),
                                cornerRadius = CornerRadius(4f, 4f),
                            )
                            y += spacing
                        }
                    }
                    Text(
                        text = "▲",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (scrollTouching) BtPalette.CyanAccent else BtPalette.TextMuted,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp),
                    )
                    Text(
                        text = "▼",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (scrollTouching) BtPalette.CyanAccent else BtPalette.TextMuted,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp),
                    )
                }
            }
        }

        // Tactile Holdable Mouse Button Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HoldableMouseButton(
                label = stringResource(R.string.bt_left_click),
                isActive = leftActive,
                onPressChanged = { pressed ->
                    if (pressed && settings.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onLeftPressChanged(pressed)
                },
                modifier = Modifier.weight(1.45f),
                testTag = "mouse_left_button",
            )
            DragLockButton(
                locked = leftActive,
                onToggle = {
                    if (settings.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onToggleDragLock()
                },
                modifier = Modifier.weight(0.75f),
            )
            HoldableMouseButton(
                label = stringResource(R.string.bt_middle_click),
                isActive = middleActive,
                onPressChanged = { pressed ->
                    if (pressed && settings.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onMiddlePressChanged(pressed)
                },
                modifier = Modifier.weight(0.8f),
                testTag = "mouse_middle_button",
            )
            HoldableMouseButton(
                label = stringResource(R.string.bt_right_click),
                isActive = rightActive,
                onPressChanged = { pressed ->
                    if (pressed && settings.hapticFeedback) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onRightPressChanged(pressed)
                },
                modifier = Modifier.weight(1.2f),
                testTag = "mouse_right_button",
            )
        }

        QuickConsumerActionBar(onAction = { action ->
            if (settings.hapticFeedback) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onConsumerAction(action)
        })
    }
}
