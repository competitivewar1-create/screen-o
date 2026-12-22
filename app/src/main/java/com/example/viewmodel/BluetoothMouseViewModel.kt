package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.bluetooth.BluetoothHidMouseController
import com.example.bluetooth.BtMouseActionBridge
import com.example.bluetooth.BtMouseHardwareState
import com.example.bluetooth.FingerprintGestureStatus
import com.example.bluetooth.HidConsumerUsage
import com.example.bluetooth.MotionSensorMouseEngine
import com.example.bluetooth.MotionSensorTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BtMouseMode {
    TRACKPAD,
    AIR,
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
    val volumeKeysScroll: Boolean = true,
    val blackoutScrollOnly: Boolean = true,
    val airSensitivity: Float = 1.6f,
    val tiltScrollSpeed: Float = 1.0f,
    val tiltDeadzoneDeg: Float = 9f,
    val tiltScrollEnabled: Boolean = false,
)

data class BtMouseUiState(
    val mode: BtMouseMode = BtMouseMode.TRACKPAD,
    val prefs: BtMousePreferences = BtMousePreferences(),
    val isBlackoutActive: Boolean = false,
    val lastQuickActionPulse: String? = null,
    val isAirAimHeld: Boolean = false,
    val isAirAimLocked: Boolean = false,
)

class BluetoothMouseViewModel(application: Application) : AndroidViewModel(application) {

    val controller = BluetoothHidMouseController(application.applicationContext)
    val hardwareState: StateFlow<BtMouseHardwareState> = controller.state
    val fingerprintStatus: StateFlow<FingerprintGestureStatus> = BtMouseActionBridge.fingerprintStatus

    val motionEngine = MotionSensorMouseEngine(
        context = application.applicationContext,
        onMoveCursor = { dx, dy -> controller.moveCursor(dx, dy) },
        onScroll = { steps -> controller.scrollWheel(steps) },
    )
    val motionTelemetry: StateFlow<MotionSensorTelemetry> = motionEngine.telemetry

    private val sharedPrefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(BtMouseUiState(prefs = loadPrefs()))
    val uiState: StateFlow<BtMouseUiState> = _uiState.asStateFlow()

    init {
        applyMotionConfig(_uiState.value.prefs)
    }

    @Volatile
    private var isScreenVisible: Boolean = false

    private val bridgeHandler = object : BtMouseActionBridge.Handler {
        override val isVolumeScrollActive: Boolean
            get() = isScreenVisible && _uiState.value.prefs.volumeKeysScroll

        override fun onVolumeScroll(scrollUp: Boolean) {
            stepScroll(scrollUp = scrollUp, sourceLabel = if (scrollUp) "Vol+ ▲" else "Vol− ▼")
        }

        override fun onFingerprintScroll(scrollUp: Boolean) {
            stepScroll(scrollUp = scrollUp, sourceLabel = if (scrollUp) "FP ▲" else "FP ▼")
        }

        override fun onFingerprintSlide(next: Boolean) {
            if (next) onNextSlide() else onPrevSlide()
            _uiState.update { it.copy(lastQuickActionPulse = if (next) "FP Next ▶" else "◀ FP Prev") }
        }
    }

    fun setScreenVisible(visible: Boolean) {
        isScreenVisible = visible
        if (visible) {
            BtMouseActionBridge.attach(bridgeHandler)
            syncMotionEngine()
        } else {
            _uiState.update { it.copy(isBlackoutActive = false, isAirAimHeld = false, isAirAimLocked = false) }
            motionEngine.stopAll()
            BtMouseActionBridge.detach(bridgeHandler)
        }
    }

    private fun applyMotionConfig(prefs: BtMousePreferences) {
        motionEngine.configure(
            gyroSensitivity = prefs.airSensitivity,
            tiltSpeed = prefs.tiltScrollSpeed,
            tiltDeadzoneDeg = prefs.tiltDeadzoneDeg,
            naturalScroll = prefs.naturalScroll,
        )
    }

    private fun syncMotionEngine() {
        if (!isScreenVisible) {
            motionEngine.stopAll()
            return
        }
        val st = _uiState.value
        val airOn = st.mode == BtMouseMode.AIR && (st.isAirAimHeld || st.isAirAimLocked) && !st.isBlackoutActive
        val tiltOn = st.prefs.tiltScrollEnabled && (st.mode == BtMouseMode.AIR || st.isBlackoutActive)
        motionEngine.setModes(airActive = airOn, tiltActive = tiltOn)
    }

    fun setAirAimHeld(held: Boolean) {
        _uiState.update { it.copy(isAirAimHeld = held) }
        syncMotionEngine()
    }

    fun toggleAirAimLock() {
        _uiState.update { it.copy(isAirAimLocked = !it.isAirAimLocked) }
        syncMotionEngine()
    }

    fun recenterAirTilt() {
        motionEngine.recenterTilt()
        _uiState.update { it.copy(lastQuickActionPulse = "Tilt Recentered") }
    }

    private fun stepScroll(scrollUp: Boolean, sourceLabel: String) {
        val prefs = _uiState.value.prefs
        val baseSteps = (2.6f * prefs.scrollSensitivity).coerceAtLeast(1f)
        val delta = if (scrollUp) baseSteps else -baseSteps
        controller.scrollWheel(delta)
        _uiState.update { it.copy(lastQuickActionPulse = sourceLabel) }
    }

    fun clearQuickActionPulse() {
        _uiState.update { it.copy(lastQuickActionPulse = null) }
    }

    fun ensureStarted() {
        controller.start()
        BtMouseActionBridge.attach(bridgeHandler)
    }

    fun refresh() {
        controller.refresh()
    }

    fun selectMode(mode: BtMouseMode) {
        _uiState.update {
            it.copy(
                mode = mode,
                isAirAimHeld = if (mode == BtMouseMode.AIR) it.isAirAimHeld else false,
                isAirAimLocked = if (mode == BtMouseMode.AIR) it.isAirAimLocked else false,
            )
        }
        syncMotionEngine()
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
    fun setVolumeKeysScroll(enabled: Boolean) = updatePrefs { it.copy(volumeKeysScroll = enabled) }
    fun setBlackoutScrollOnly(enabled: Boolean) = updatePrefs { it.copy(blackoutScrollOnly = enabled) }
    fun updateAirSensitivity(value: Float) = updatePrefs { it.copy(airSensitivity = value.coerceIn(0.6f, 3.5f)) }
    fun updateTiltScrollSpeed(value: Float) = updatePrefs { it.copy(tiltScrollSpeed = value.coerceIn(0.4f, 2.5f)) }
    fun updateTiltDeadzone(value: Float) = updatePrefs { it.copy(tiltDeadzoneDeg = value.coerceIn(4f, 20f)) }
    fun setTiltScrollEnabled(enabled: Boolean) {
        updatePrefs { it.copy(tiltScrollEnabled = enabled) }
        syncMotionEngine()
    }

    fun setBlackoutActive(active: Boolean) {
        _uiState.update { it.copy(isBlackoutActive = active, isAirAimHeld = false) }
        syncMotionEngine()
    }

    private fun updatePrefs(transform: (BtMousePreferences) -> BtMousePreferences) {
        val next = transform(_uiState.value.prefs)
        _uiState.update { it.copy(prefs = next) }
        applyMotionConfig(next)
        sharedPrefs.edit()
            .putFloat(KEY_CURSOR_SENS, next.cursorSensitivity)
            .putFloat(KEY_SCROLL_SENS, next.scrollSensitivity)
            .putBoolean(KEY_NATURAL_SCROLL, next.naturalScroll)
            .putBoolean(KEY_TAP_CLICK, next.tapToClick)
            .putBoolean(KEY_ACCEL, next.pointerAcceleration)
            .putBoolean(KEY_HAPTICS, next.hapticFeedback)
            .putBoolean(KEY_VOL_SCROLL, next.volumeKeysScroll)
            .putBoolean(KEY_BLACKOUT_SCROLL_ONLY, next.blackoutScrollOnly)
            .putFloat(KEY_AIR_SENS, next.airSensitivity)
            .putFloat(KEY_TILT_SPEED, next.tiltScrollSpeed)
            .putFloat(KEY_TILT_DEADZONE, next.tiltDeadzoneDeg)
            .putBoolean(KEY_TILT_ENABLED, next.tiltScrollEnabled)
            .apply()
    }

    private fun loadPrefs(): BtMousePreferences = BtMousePreferences(
        cursorSensitivity = sharedPrefs.getFloat(KEY_CURSOR_SENS, 1.65f),
        scrollSensitivity = sharedPrefs.getFloat(KEY_SCROLL_SENS, 1.0f),
        naturalScroll = sharedPrefs.getBoolean(KEY_NATURAL_SCROLL, true),
        tapToClick = sharedPrefs.getBoolean(KEY_TAP_CLICK, true),
        pointerAcceleration = sharedPrefs.getBoolean(KEY_ACCEL, true),
        hapticFeedback = sharedPrefs.getBoolean(KEY_HAPTICS, true),
        volumeKeysScroll = sharedPrefs.getBoolean(KEY_VOL_SCROLL, true),
        blackoutScrollOnly = sharedPrefs.getBoolean(KEY_BLACKOUT_SCROLL_ONLY, true),
        airSensitivity = sharedPrefs.getFloat(KEY_AIR_SENS, 1.6f),
        tiltScrollSpeed = sharedPrefs.getFloat(KEY_TILT_SPEED, 1.0f),
        tiltDeadzoneDeg = sharedPrefs.getFloat(KEY_TILT_DEADZONE, 9f),
        tiltScrollEnabled = sharedPrefs.getBoolean(KEY_TILT_ENABLED, false),
    )

    override fun onCleared() {
        motionEngine.stopAll()
        BtMouseActionBridge.detach(bridgeHandler)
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
        private const val KEY_VOL_SCROLL = "volume_keys_scroll"
        private const val KEY_BLACKOUT_SCROLL_ONLY = "blackout_scroll_only"
        private const val KEY_AIR_SENS = "air_sensitivity"
        private const val KEY_TILT_SPEED = "tilt_scroll_speed"
        private const val KEY_TILT_DEADZONE = "tilt_deadzone_deg"
        private const val KEY_TILT_ENABLED = "tilt_scroll_enabled"

        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BluetoothMouseViewModel(application) as T
                }
            }
    }
}
