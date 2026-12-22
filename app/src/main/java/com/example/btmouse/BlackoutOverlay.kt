package com.example.btmouse

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import kotlin.math.abs

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Pure #000000 AMOLED Blackout Overlay:
 * - Dims window brightness to 0.01f and hides system bars (restored cleanly on exit).
 * - Keeps Bluetooth HID active while allowing swipe scrolling (or cursor+scroll when Scroll-Only is off).
 * - Double-tap anywhere or press Back to wake the screen.
 */
@Composable
fun BlackoutOverlay(
    scrollOnly: Boolean,
    tiltScrollActive: Boolean,
    pulseBadge: PulseBadgeEvent?,
    onScrollVertical: (Float) -> Unit,
    onMoveCursor: (Float, Float) -> Unit,
    onWake: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current

    BackHandler(onBack = onWake)

    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val window = activity?.window
        val prevBrightness = window?.attributes?.screenBrightness ?: -1f
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (window != null) {
            val lp = window.attributes
            lp.screenBrightness = 0.01f
            window.attributes = lp
        }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            if (window != null) {
                val lp = window.attributes
                lp.screenBrightness = prevBrightness
                window.attributes = lp
            }
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BtPalette.BlackoutBg)
            .testTag("blackout_overlay")
            .pointerInput(scrollOnly) {
                var lastTapUpMs = 0L
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val downTime = System.currentTimeMillis()
                    var totalMove = 0f
                    var maxPointers = 1
                    var lastAvgY: Float? = null

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val active = event.changes.filter { it.pressed }
                        if (active.size > maxPointers) maxPointers = active.size
                        if (active.isEmpty()) break

                        if (active.size >= 2) {
                            val avgY = active.map { it.position.y }.average().toFloat()
                            lastAvgY?.let { prev ->
                                val dy = avgY - prev
                                if (abs(dy) > 0.25f) {
                                    totalMove += abs(dy)
                                    onScrollVertical(dy * 1.2f)
                                }
                            }
                            lastAvgY = avgY
                            event.changes.forEach { it.consume() }
                        } else {
                            lastAvgY = null
                            val ptr = active.first()
                            val delta = ptr.positionChange()
                            if (abs(delta.x) > 0.1f || abs(delta.y) > 0.1f) {
                                totalMove += abs(delta.x) + abs(delta.y)
                                if (scrollOnly) {
                                    onScrollVertical(delta.y * 1.25f)
                                } else {
                                    onMoveCursor(delta.x, delta.y)
                                }
                            }
                            ptr.consume()
                        }
                    }

                    val upTime = System.currentTimeMillis()
                    if (totalMove < 16f && (upTime - downTime) < 280L) {
                        if ((upTime - lastTapUpMs) < 340L) {
                            lastTapUpMs = 0L
                            onWake()
                        } else {
                            lastTapUpMs = upTime
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Text(
                text = stringResource(R.string.bt_blackout_hint),
                style = MaterialTheme.typography.labelMedium,
                color = BtPalette.BlackoutHint,
            )
            Text(
                text = buildString {
                    append(if (scrollOnly) "SWIPE TO SCROLL" else "SWIPE TO MOVE • 2F SCROLL")
                    if (tiltScrollActive) append(" • TILT ON")
                },
                style = MaterialTheme.typography.labelSmall,
                color = BtPalette.BlackoutHint.copy(alpha = 0.8f),
            )
        }

        PulseBadgeOverlay(
            event = pulseBadge,
            dimmed = true,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp),
        )
    }
}
