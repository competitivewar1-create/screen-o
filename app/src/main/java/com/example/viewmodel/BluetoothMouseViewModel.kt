package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.bluetooth.BluetoothHidMouseController
import com.example.bluetooth.BtMouseHardwareState
import com.example.bluetooth.HidConsumerUsage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BtMouseMode {
    TRACKPAD,
    REMOTE,
    DEVICES,
}

data class BtMousePreferences(
    val cursorSensitivity: Float = 1.65f,
    val scrollSensitivity: Float = 1.0f,
    val naturalScroll: Boolean = true,
    val tapToClick: Boolean = true,
    val pointerAcceleration: Boolean = true,
    val hapticFeedback: Boolean = true,
)

data class BtMouseUiState(
    val mode: BtMouseMode = BtMouseMode.TRACKPAD,
    val prefs: BtMousePreferences = BtMousePreferences(),
)

class BluetoothMouseViewModel(application: Application) : AndroidViewModel(application) {

    val controller = BluetoothHidMouseController(application.applicationContext)
    val hardwareState: StateFlow<BtMouseHardwareState> = controller.state

    private val sharedPrefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(BtMouseUiState(prefs = loadPrefs()))
    val uiState: StateFlow<BtMouseUiState> = _uiState.asStateFlow()

    fun ensureStarted() {
        controller.start()
    }

    fun refresh() {
        controller.refresh()
    }

    fun selectMode(mode: BtMouseMode) {
        _uiState.update { it.copy(mode = mode) }
        if (mode == BtMouseMode.DEVICES) {
            controller.refreshPairedDevices()
        }
    }

    fun connect(address: String) = controller.connectToDevice(address)

    fun disconnect() = controller.disconnect()

    fun onTrackpadMove(rawDx: Float, rawDy: Float) {
        val prefs = _uiState.value.prefs
        var gain = prefs.cursorSensitivity
        if (prefs.pointerAcceleration) {
            val speed = kotlin.math.hypot(rawDx, rawDy)
            // Gentle curve so slow moves stay pixel-accurate and flicks cross the tablet quickly
            val accel = 0.72f + (speed * 0.045f).coerceAtMost(1.85f)
            gain *= accel
        }
        controller.moveCursor(rawDx * gain, rawDy * gain)
    }

    fun onScroll(rawDeltaY: Float) {
        val prefs = _uiState.value.prefs
        val dir = if (prefs.naturalScroll) 1f else -1f
        // Divide pixel drag into crisp scroll wheel notches
        controller.scrollWheel((rawDeltaY / 26f) * prefs.scrollSensitivity * dir)
    }

    fun onLeftDown() = controller.setButtonPressed(BluetoothHidMouseController.BTN_LEFT, true)
    fun onLeftUp() = controller.setButtonPressed(BluetoothHidMouseController.BTN_LEFT, false)
    fun onRightDown() = controller.setButtonPressed(BluetoothHidMouseController.BTN_RIGHT, true)
    fun onRightUp() = controller.setButtonPressed(BluetoothHidMouseController.BTN_RIGHT, false)
    fun onMiddleClick() = controller.clickButton(BluetoothHidMouseController.BTN_MIDDLE)
    fun onLeftClick() = controller.clickButton(BluetoothHidMouseController.BTN_LEFT)
    fun onRightClick() = controller.clickButton(BluetoothHidMouseController.BTN_RIGHT)
    fun onDoubleClick() = controller.doubleClickLeft()
    fun onToggleDragLock(): Boolean = controller.toggleDragLock()
    fun onReleaseAllButtons() = controller.releaseAllButtons()

    fun onBackKey() = controller.sendConsumerKey(HidConsumerUsage.AC_BACK)
    fun onHomeKey() = controller.sendConsumerKey(HidConsumerUsage.AC_HOME)
    fun onVolUp() = controller.sendConsumerKey(HidConsumerUsage.VOLUME_UP)
    fun onVolDown() = controller.sendConsumerKey(HidConsumerUsage.VOLUME_DOWN)
    fun onPlayPause() = controller.sendConsumerKey(HidConsumerUsage.PLAY_PAUSE)
    fun onPrevSlide() = controller.sendConsumerKey(HidConsumerUsage.PREV_TRACK)
    fun onNextSlide() = controller.sendConsumerKey(HidConsumerUsage.NEXT_TRACK)

    fun updateCursorSensitivity(value: Float) = updatePrefs { it.copy(cursorSensitivity = value.coerceIn(0.6f, 3.5f)) }
    fun updateScrollSensitivity(value: Float) = updatePrefs { it.copy(scrollSensitivity = value.coerceIn(0.4f, 2.5f)) }
    fun setNaturalScroll(enabled: Boolean) = updatePrefs { it.copy(naturalScroll = enabled) }
    fun setTapToClick(enabled: Boolean) = updatePrefs { it.copy(tapToClick = enabled) }
    fun setPointerAcceleration(enabled: Boolean) = updatePrefs { it.copy(pointerAcceleration = enabled) }
    fun setHapticFeedback(enabled: Boolean) = updatePrefs { it.copy(hapticFeedback = enabled) }

    private fun updatePrefs(transform: (BtMousePreferences) -> BtMousePreferences) {
        val next = transform(_uiState.value.prefs)
        _uiState.update { it.copy(prefs = next) }
        sharedPrefs.edit()
            .putFloat(KEY_CURSOR_SENS, next.cursorSensitivity)
            .putFloat(KEY_SCROLL_SENS, next.scrollSensitivity)
            .putBoolean(KEY_NATURAL_SCROLL, next.naturalScroll)
            .putBoolean(KEY_TAP_CLICK, next.tapToClick)
            .putBoolean(KEY_ACCEL, next.pointerAcceleration)
            .putBoolean(KEY_HAPTICS, next.hapticFeedback)
            .apply()
    }

    private fun loadPrefs(): BtMousePreferences = BtMousePreferences(
        cursorSensitivity = sharedPrefs.getFloat(KEY_CURSOR_SENS, 1.65f),
        scrollSensitivity = sharedPrefs.getFloat(KEY_SCROLL_SENS, 1.0f),
        naturalScroll = sharedPrefs.getBoolean(KEY_NATURAL_SCROLL, true),
        tapToClick = sharedPrefs.getBoolean(KEY_TAP_CLICK, true),
        pointerAcceleration = sharedPrefs.getBoolean(KEY_ACCEL, true),
        hapticFeedback = sharedPrefs.getBoolean(KEY_HAPTICS, true),
    )

    override fun onCleared() {
        controller.release()
        super.onCleared()
    }

    companion object {
        private const val PREFS_NAME = "atelier_bt_mouse_prefs"
        private const val KEY_CURSOR_SENS = "cursor_sensitivity"
        private const val KEY_SCROLL_SENS = "scroll_sensitivity"
        private const val KEY_NATURAL_SCROLL = "natural_scroll"
        private const val KEY_TAP_CLICK = "tap_to_click"
        private const val KEY_ACCEL = "pointer_acceleration"
        private const val KEY_HAPTICS = "haptic_feedback"

        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BluetoothMouseViewModel(application) as T
                }
            }
    }
}
