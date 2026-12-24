package com.example.overlay

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun ScreenDrawOverlayService.buildLassoFloatingBar() {
    val dark = isDarkUi()
    val bar = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = GradientDrawable().apply {
            setColor(resolveGlassBackgroundColor())
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), if (dark) 0xAA313949.toInt() else 0x99CBC3B4.toInt())
        }
        elevation = dp(12).toFloat()
        visibility = View.GONE
    }
    fun actionBtn(label: String, bg: Int, onClick: () -> Unit): TextView = TextView(this).apply {
        text = label
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(10), dp(6), dp(10), dp(6))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(6) }
        background = GradientDrawable().apply {
            setColor(bg)
            cornerRadius = dp(11).toFloat()
        }
        setOnClickListener { onClick() }
    }
    bar.addView(actionBtn("Auto-Text", 0xFF1C4ED8.toInt()) {
        val selIds = canvasView?.getSelectedItemIds().orEmpty()
        runAutoCorrectOnOverlayStrokes(selIds)
    })
    bar.addView(actionBtn("Duplicate", 0xFF158062.toInt()) { canvasView?.duplicateSelection() })
    bar.addView(actionBtn("Delete", 0xFFD94E34.toInt()) { canvasView?.deleteSelection() })
    bar.addView(actionBtn("Done", 0xFF313949.toInt()) { canvasView?.clearSelection() })

    val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        y = dp(32)
    }
    lassoActionBar = bar
    runCatching { windowManager.addView(bar, params) }
        .onFailure { lassoActionBar = null }
}

internal fun ScreenDrawOverlayService.updateLassoBarVisibility(hasSelection: Boolean) {
    lassoActionBar?.visibility = if (hasSelection) View.VISIBLE else View.GONE
}

internal fun ScreenDrawOverlayService.triggerScreenshotHideMode() {
    dismissAllPopups()
    controlPill?.visibility = View.GONE
    lassoActionBar?.visibility = View.GONE
    showToast("Screenshot mode: toolbar hidden for 3.5s")
    screenshotRestoreJob?.cancel()
    screenshotRestoreJob = serviceScope.launch {
        delay(3500L)
        controlPill?.visibility = View.VISIBLE
        wakeSmartToolbar()
    }
}

internal fun ScreenDrawOverlayService.toggleTimerOverlay() {
    if (timerOverlayView != null) {
        timerJob?.cancel()
        timerRunning = false
        runCatching { windowManager.removeView(timerOverlayView) }
        timerOverlayView = null
        timerDisplayView = null
        return
    }
    val dark = isDarkUi()
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = GradientDrawable().apply {
            setColor(resolveGlassBackgroundColor())
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), if (dark) 0xAA313949.toInt() else 0x99CBC3B4.toInt())
        }
        elevation = dp(12).toFloat()
    }
    val display = TextView(this).apply {
        text = formatTimer(timerMillis)
        setTextColor(if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        setPadding(dp(6), dp(4), dp(10), dp(4))
    }
    timerDisplayView = display
    box.addView(display)

    fun miniChip(txt: String, bg: Int = 0xFF1C4ED8.toInt(), onClick: () -> Unit): TextView = TextView(this).apply {
        text = txt
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(9), dp(6), dp(9), dp(6))
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { marginEnd = dp(4) }
        background = GradientDrawable().apply {
            setColor(bg)
            cornerRadius = dp(10).toFloat()
        }
        setOnClickListener { onClick() }
    }
    box.addView(miniChip("Start/Pause") {
        timerRunning = !timerRunning
        if (timerRunning) startOverlayTimerTick() else timerJob?.cancel()
    })
    box.addView(miniChip(if (isCountdownMode) "Down" else "Up", 0xFF313949.toInt()) {
        isCountdownMode = !isCountdownMode
        timerRunning = false
        timerJob?.cancel()
        timerMillis = if (isCountdownMode) 60_000L else 0L
        display.text = formatTimer(timerMillis)
    })
    box.addView(miniChip("Close", 0xFFD94E34.toInt()) { toggleTimerOverlay() })

    val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.END
        x = dp(14)
        y = dp(48)
    }
    timerOverlayView = box
    runCatching { windowManager.addView(box, params) }
        .onFailure {
            timerOverlayView = null
            timerDisplayView = null
            showToast("Could not show overlay timer")
        }
}

internal fun ScreenDrawOverlayService.startOverlayTimerTick() {
    timerJob?.cancel()
    timerJob = serviceScope.launch {
        while (timerRunning) {
            delay(1000L)
            if (isCountdownMode) {
                timerMillis = (timerMillis - 1000L).coerceAtLeast(0L)
                timerDisplayView?.text = formatTimer(timerMillis)
                if (timerMillis <= 0L) {
                    timerRunning = false
                    playAlarmBeep()
                    showToast("Overlay Countdown finished!")
                }
            } else {
                timerMillis += 1000L
                timerDisplayView?.text = formatTimer(timerMillis)
            }
        }
    }
}

internal fun playAlarmBeep() {
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
        tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 800)
    }
}

internal fun ScreenDrawOverlayService.showAddStickerPopup() {
    dismissAllPopups()
    val dark = isDarkUi()
    val container = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = GradientDrawable().apply {
            setColor(if (dark) 0xF5161A22.toInt() else 0xF8FFFDF9.toInt())
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), if (dark) 0xFF313949.toInt() else 0xFFCBC3B4.toInt())
        }
        elevation = dp(12).toFloat()
    }
    val input = EditText(this).apply {
        hint = "Emoji / symbol..."
        setHintTextColor(if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt())
        setTextColor(if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        isSingleLine = true
        layoutParams = LinearLayout.LayoutParams(dp(150), LinearLayout.LayoutParams.WRAP_CONTENT)
    }
    val addBtn = TextView(this).apply {
        text = "Save"
        setTextColor(Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = GradientDrawable().apply {
            setColor(0xFF1C4ED8.toInt())
            cornerRadius = dp(11).toFloat()
        }
        setOnClickListener {
            val glyph = input.text?.toString()?.trim().orEmpty()
            val ok = settingsStore.addCustomSticker(glyph)
            showToast(if (ok) "Added $glyph" else "Could not add sticker")
            dismissAllPopups()
            showMorePopup()
        }
    }
    val cancelBtn = TextView(this).apply {
        text = "Close"
        setTextColor(if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt())
        setPadding(dp(10), dp(8), dp(6), dp(8))
        setOnClickListener { dismissAllPopups() }
    }
    container.addView(input)
    container.addView(addBtn)
    container.addView(cancelBtn)

    val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.CENTER }
    textInputOverlay = container
    runCatching {
        windowManager.addView(container, params)
        input.requestFocus()
    }.onFailure {
        textInputOverlay = null
        showToast("Could not open sticker input")
    }
}

internal fun ScreenDrawOverlayService.showTextEntryPopup(worldX: Float, worldY: Float) {
    dismissAllPopups()
    val dark = isDarkUi()
    val container = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = GradientDrawable().apply {
            setColor(if (dark) 0xF5161A22.toInt() else 0xF8FFFDF9.toInt())
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), if (dark) 0xFF313949.toInt() else 0xFFCBC3B4.toInt())
        }
        elevation = dp(12).toFloat()
    }
    val input = EditText(this).apply {
        hint = "Enter overlay text..."
        setHintTextColor(if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt())
        setTextColor(if (dark) 0xFFF3F5F8.toInt() else 0xFF141619.toInt())
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        imeOptions = EditorInfo.IME_ACTION_DONE
        isSingleLine = true
        layoutParams = LinearLayout.LayoutParams(dp(190), LinearLayout.LayoutParams.WRAP_CONTENT)
    }
    val addBtn = TextView(this).apply {
        text = "Add"
        setTextColor(Color.WHITE)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(12), dp(8), dp(12), dp(8))
        background = GradientDrawable().apply {
            setColor(0xFF1C4ED8.toInt())
            cornerRadius = dp(11).toFloat()
        }
        setOnClickListener {
            val txt = input.text?.toString()?.trim().orEmpty()
            if (txt.isNotEmpty()) canvasView?.addTextAnnotation(txt, worldX, worldY)
            dismissAllPopups()
        }
    }
    val cancelBtn = TextView(this).apply {
        text = "Close"
        setTextColor(if (dark) 0xFF9EA6B8.toInt() else 0xFF565A63.toInt())
        setPadding(dp(10), dp(8), dp(6), dp(8))
        setOnClickListener { dismissAllPopups() }
    }
    container.addView(input)
    container.addView(addBtn)
    container.addView(cancelBtn)

    val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        overlayWindowType(),
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.CENTER }
    textInputOverlay = container
    runCatching {
        windowManager.addView(container, params)
        input.requestFocus()
    }.onFailure {
        textInputOverlay = null
        showToast("Could not open text input")
    }
}
