package com.example.btmouse

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MouseSettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<MouseSettings> = _settings.asStateFlow()

    private fun load(): MouseSettings = MouseSettings(
        cursorSpeed = prefs.getFloat(KEY_CURSOR_SPEED, 1.4f).coerceIn(0.4f, 3.5f),
        scrollSpeed = prefs.getFloat(KEY_SCROLL_SPEED, 1.2f).coerceIn(0.4f, 3.0f),
        airSpeed = prefs.getFloat(KEY_AIR_SPEED, 1.5f).coerceIn(0.4f, 3.5f),
        tiltSpeed = prefs.getFloat(KEY_TILT_SPEED, 1.1f).coerceIn(0.3f, 3.0f),
        tiltDeadzoneDeg = prefs.getFloat(KEY_TILT_DEADZONE, 8f).coerceIn(2f, 20f),
        tapToClick = prefs.getBoolean(KEY_TAP_TO_CLICK, true),
        naturalScrolling = prefs.getBoolean(KEY_NATURAL_SCROLL, false),
        pointerAcceleration = prefs.getBoolean(KEY_POINTER_ACCEL, true),
        hapticFeedback = prefs.getBoolean(KEY_HAPTICS, true),
        volumeKeysScroll = prefs.getBoolean(KEY_VOLUME_SCROLL, true),
        blackoutScrollOnly = prefs.getBoolean(KEY_BLACKOUT_SCROLL_ONLY, true),
        hidProfileMode = when (prefs.getString(KEY_HID_PROFILE_MODE, HidProfileMode.COMBO.id)) {
            HidProfileMode.PURE_GAMEPAD.id -> HidProfileMode.PURE_GAMEPAD
            else -> HidProfileMode.COMBO
        },
    )

    fun update(transform: (MouseSettings) -> MouseSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putFloat(KEY_CURSOR_SPEED, next.cursorSpeed)
            .putFloat(KEY_SCROLL_SPEED, next.scrollSpeed)
            .putFloat(KEY_AIR_SPEED, next.airSpeed)
            .putFloat(KEY_TILT_SPEED, next.tiltSpeed)
            .putFloat(KEY_TILT_DEADZONE, next.tiltDeadzoneDeg)
            .putBoolean(KEY_TAP_TO_CLICK, next.tapToClick)
            .putBoolean(KEY_NATURAL_SCROLL, next.naturalScrolling)
            .putBoolean(KEY_POINTER_ACCEL, next.pointerAcceleration)
            .putBoolean(KEY_HAPTICS, next.hapticFeedback)
            .putBoolean(KEY_VOLUME_SCROLL, next.volumeKeysScroll)
            .putBoolean(KEY_BLACKOUT_SCROLL_ONLY, next.blackoutScrollOnly)
            .putString(KEY_HID_PROFILE_MODE, next.hidProfileMode.id)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "bt_mouse_pro_settings"
        private const val KEY_CURSOR_SPEED = "cursor_speed"
        private const val KEY_SCROLL_SPEED = "scroll_speed"
        private const val KEY_AIR_SPEED = "air_speed"
        private const val KEY_TILT_SPEED = "tilt_speed"
        private const val KEY_TILT_DEADZONE = "tilt_deadzone"
        private const val KEY_TAP_TO_CLICK = "tap_to_click"
        private const val KEY_NATURAL_SCROLL = "natural_scroll"
        private const val KEY_POINTER_ACCEL = "pointer_accel"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_VOLUME_SCROLL = "volume_scroll"
        private const val KEY_BLACKOUT_SCROLL_ONLY = "blackout_scroll_only"
        private const val KEY_HID_PROFILE_MODE = "hid_profile_mode"
    }
}
