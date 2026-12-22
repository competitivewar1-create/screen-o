package com.example.bluetooth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FingerprintGestureStatus(
    val isServiceEnabled: Boolean = false,
    val isHardwareAvailable: Boolean? = null,
    val lastGestureLabel: String? = null,
)

/**
 * Lightweight, leak-free bridge allowing [MainActivity] (hardware volume keys) and
 * [FingerprintScrollAccessibilityService] (optional fingerprint swipe gestures) to drive
 * the currently active [BluetoothHidMouseController] session.
 */
object BtMouseActionBridge {

    interface Handler {
        val isVolumeScrollActive: Boolean
        fun onVolumeScroll(scrollUp: Boolean)
        fun onFingerprintScroll(scrollUp: Boolean)
        fun onFingerprintSlide(next: Boolean)
    }

    @Volatile
    private var activeHandler: Handler? = null

    private val _fingerprintStatus = MutableStateFlow(FingerprintGestureStatus())
    val fingerprintStatus: StateFlow<FingerprintGestureStatus> = _fingerprintStatus.asStateFlow()

    fun attach(handler: Handler) {
        activeHandler = handler
    }

    fun detach(handler: Handler) {
        if (activeHandler === handler) {
            activeHandler = null
        }
    }

    fun handleVolumeKey(isVolumeUp: Boolean): Boolean {
        val h = activeHandler ?: return false
        if (!h.isVolumeScrollActive) return false
        h.onVolumeScroll(isVolumeUp)
        return true
    }

    fun handleVolumeKeyConsumeOnly(): Boolean {
        val h = activeHandler ?: return false
        return h.isVolumeScrollActive
    }

    fun handleFingerprintGesture(gesture: Int): Boolean {
        val h = activeHandler ?: return false
        when (gesture) {
            GESTURE_SWIPE_UP -> h.onFingerprintScroll(scrollUp = true)
            GESTURE_SWIPE_DOWN -> h.onFingerprintScroll(scrollUp = false)
            GESTURE_SWIPE_LEFT -> h.onFingerprintSlide(next = true)
            GESTURE_SWIPE_RIGHT -> h.onFingerprintSlide(next = false)
            else -> return false
        }
        val label = when (gesture) {
            GESTURE_SWIPE_UP -> "Swipe Up → Scroll Up"
            GESTURE_SWIPE_DOWN -> "Swipe Down → Scroll Down"
            GESTURE_SWIPE_LEFT -> "Swipe Left → Next"
            GESTURE_SWIPE_RIGHT -> "Swipe Right → Prev"
            else -> null
        }
        _fingerprintStatus.value = _fingerprintStatus.value.copy(lastGestureLabel = label)
        return true
    }

    fun updateFingerprintStatus(
        isServiceEnabled: Boolean,
        isHardwareAvailable: Boolean? = _fingerprintStatus.value.isHardwareAvailable,
    ) {
        _fingerprintStatus.value = _fingerprintStatus.value.copy(
            isServiceEnabled = isServiceEnabled,
            isHardwareAvailable = isHardwareAvailable,
        )
    }

    const val GESTURE_SWIPE_UP = 1
    const val GESTURE_SWIPE_DOWN = 2
    const val GESTURE_SWIPE_LEFT = 3
    const val GESTURE_SWIPE_RIGHT = 4
}
