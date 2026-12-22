package com.example.bluetooth

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.FingerprintGestureController
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/**
 * Optional, user-enabled AccessibilityService that listens strictly to fingerprint sensor
 * swipe gestures (no window content access!) and forwards them to [BtMouseActionBridge]
 * when Wireless BT Mouse is active.
 *
 * Note: Android restricts fingerprint gestures on most phones when the screen is off/locked
 * (reserved for unlocking). Availability varies by OEM hardware.
 */
class FingerprintScrollAccessibilityService : AccessibilityService() {

    private var gestureCallback: FingerprintGestureController.FingerprintGestureCallback? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            BtMouseActionBridge.updateFingerprintStatus(
                isServiceEnabled = true,
                isHardwareAvailable = false
            )
            return
        }

        val controller = runCatching { fingerprintGestureController }.getOrNull()
        if (controller == null) {
            BtMouseActionBridge.updateFingerprintStatus(
                isServiceEnabled = true,
                isHardwareAvailable = false
            )
            return
        }

        val available = runCatching { controller.isGestureDetectionAvailable }.getOrDefault(false)
        BtMouseActionBridge.updateFingerprintStatus(
            isServiceEnabled = true,
            isHardwareAvailable = available
        )

        val callback = object : FingerprintGestureController.FingerprintGestureCallback() {
            override fun onGestureDetectionAvailabilityChanged(available: Boolean) {
                BtMouseActionBridge.updateFingerprintStatus(
                    isServiceEnabled = true,
                    isHardwareAvailable = available
                )
            }

            override fun onGestureDetected(gesture: Int) {
                val mapped = when (gesture) {
                    FingerprintGestureController.FINGERPRINT_GESTURE_SWIPE_UP ->
                        BtMouseActionBridge.GESTURE_SWIPE_UP
                    FingerprintGestureController.FINGERPRINT_GESTURE_SWIPE_DOWN ->
                        BtMouseActionBridge.GESTURE_SWIPE_DOWN
                    FingerprintGestureController.FINGERPRINT_GESTURE_SWIPE_LEFT ->
                        BtMouseActionBridge.GESTURE_SWIPE_LEFT
                    FingerprintGestureController.FINGERPRINT_GESTURE_SWIPE_RIGHT ->
                        BtMouseActionBridge.GESTURE_SWIPE_RIGHT
                    else -> return
                }
                BtMouseActionBridge.handleFingerprintGesture(mapped)
            }
        }
        gestureCallback = callback
        runCatching { controller.registerFingerprintGestureCallback(callback, null) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused — this service only listens for fingerprint swipe gestures.
    }

    override fun onInterrupt() {
        // No ongoing speech/feedback to interrupt.
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            gestureCallback?.let { cb ->
                runCatching { fingerprintGestureController.unregisterFingerprintGestureCallback(cb) }
            }
        }
        gestureCallback = null
        BtMouseActionBridge.updateFingerprintStatus(
            isServiceEnabled = false,
            isHardwareAvailable = null
        )
        super.onDestroy()
    }
}
