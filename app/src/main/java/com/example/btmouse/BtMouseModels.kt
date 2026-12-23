package com.example.btmouse

import androidx.compose.runtime.Immutable

enum class MouseTab(val label: String) {
    PAD("Pad"),
    AIR("Air"),
    GAME("Game"),
    REMOTE("Remote"),
    PAIR("Pair"),
}

object GamepadButtons {
    const val A = 1 shl 0
    const val B = 1 shl 1
    const val X = 1 shl 2
    const val Y = 1 shl 3
    const val LB = 1 shl 4
    const val RB = 1 shl 5
    const val LT_DIGITAL = 1 shl 6
    const val RT_DIGITAL = 1 shl 7
    const val SELECT = 1 shl 8
    const val START = 1 shl 9
    const val L3 = 1 shl 10
    const val R3 = 1 shl 11
    const val HOME = 1 shl 12
}

object GamepadHat {
    const val NEUTRAL = 8
    const val UP = 0
    const val UP_RIGHT = 1
    const val RIGHT = 2
    const val DOWN_RIGHT = 3
    const val DOWN = 4
    const val DOWN_LEFT = 5
    const val LEFT = 6
    const val UP_LEFT = 7
}

object HidKeys {
    const val A = 0x04
    const val D = 0x07
    const val S = 0x16
    const val W = 0x1A
    const val ENTER = 0x28
    const val ESC = 0x29
    const val SPACE = 0x2C
    const val RIGHT_ARROW = 0x4F
    const val LEFT_ARROW = 0x50
    const val DOWN_ARROW = 0x51
    const val UP_ARROW = 0x52
}

enum class SteerMode(val label: String) {
    BOTH("Stick+D-Pad"),
    ARROWS("Arrows ←↑→↓"),
    WASD("WASD Keys"),
    STICK("Analog Stick"),
    DPAD("D-Pad Only"),
}

enum class HidProfileMode(val id: String, val label: String) {
    COMBO("combo", "Combo (Mouse+KB+GP)"),
    PURE_GAMEPAD("pure_gamepad", "Pure Gamepad"),
}

@Immutable
data class GamepadState(
    val buttons: Int = 0,
    val hat: Int = GamepadHat.NEUTRAL,
    val leftX: Float = 0f,
    val leftY: Float = 0f,
    val rightX: Float = 0f,
    val rightY: Float = 0f,
    val leftTrigger: Float = 0f,
    val rightTrigger: Float = 0f,
    val tiltSteerEnabled: Boolean = false,
    val steerMode: SteerMode = SteerMode.BOTH,
    val steerSensitivity: Float = 1.35f,
    val steerInvert: Boolean = false,
    val liveSteerValue: Float = 0f,
)

sealed class HidConnectionState {
    data object Unsupported : HidConnectionState()
    data object PermissionRequired : HidConnectionState()
    data object BluetoothOff : HidConnectionState()
    data object Initializing : HidConnectionState()
    data class Ready(val registered: Boolean = true) : HidConnectionState()
    data class Connecting(val deviceName: String, val address: String) : HidConnectionState()
    data class Connected(val deviceName: String, val address: String) : HidConnectionState()
    data class Error(val message: String) : HidConnectionState()
}

enum class DeviceCategory {
    COMPUTER,
    TABLET,
    PHONE,
    AUDIO,
    PERIPHERAL,
}

@Immutable
data class PairedBtDevice(
    val name: String,
    val address: String,
    val category: DeviceCategory,
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
)

enum class ConsumerAction(val usage: Int, val label: String) {
    BACK(0x0224, "Back"),
    HOME(0x0223, "Home"),
    PLAY_PAUSE(0x00CD, "Play/Pause"),
    VOLUME_UP(0x00E9, "Vol+"),
    VOLUME_DOWN(0x00EA, "Vol-"),
    PREV_TRACK(0x00B6, "Prev"),
    NEXT_TRACK(0x00B5, "Next"),
}

@Immutable
data class MouseSettings(
    val cursorSpeed: Float = 1.4f,
    val scrollSpeed: Float = 1.2f,
    val airSpeed: Float = 1.5f,
    val tiltSpeed: Float = 1.1f,
    val tiltDeadzoneDeg: Float = 8f,
    val tapToClick: Boolean = true,
    val naturalScrolling: Boolean = false,
    val pointerAcceleration: Boolean = true,
    val hapticFeedback: Boolean = true,
    val volumeKeysScroll: Boolean = true,
    val blackoutScrollOnly: Boolean = true,
    val hidProfileMode: HidProfileMode = HidProfileMode.COMBO,
)

@Immutable
data class MotionTelemetry(
    val hasGyroscope: Boolean = true,
    val hasTiltSensor: Boolean = true,
    val usingAccelerometerFallback: Boolean = false,
    val gyroVelocityX: Float = 0f,
    val gyroVelocityY: Float = 0f,
    val tiltAngleDeg: Float = 0f,
    val neutralAngleDeg: Float = 0f,
    val isAiming: Boolean = false,
    val isTiltScrolling: Boolean = false,
)

sealed class FingerprintGestureStatus {
    data object ServiceDisabled : FingerprintGestureStatus()
    data object ApiTooOld : FingerprintGestureStatus()
    data object HardwareUnavailable : FingerprintGestureStatus()
    data object Active : FingerprintGestureStatus()
}

@Immutable
data class PulseBadgeEvent(
    val id: Long,
    val label: String,
)
