package com.example.btmouse

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.FingerprintGestureController
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/**
 * Optional minimal AccessibilityService strictly limited to hardware fingerprint
 * swipe gestures (canRetrieveWindowContent=false, flagRequestFingerprintGestures only).
 * Android reserves screen-off fingerprint touches for unlocking the device.
 */
class FingerprintScrollAccessibilityService : AccessibilityService() {

    private var gestureCallback: FingerprintGestureController.FingerprintGestureCallback? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            BtMouseActionBridge.updateStatus(FingerprintGestureStatus.ApiTooOld)
            return
        }
        val controller = runCatching { fingerprintGestureController }.getOrNull()
        if (controller == null) {
            BtMouseActionBridge.updateStatus(FingerprintGestureStatus.HardwareUnavailable)
            return
        }
        val supported = runCatching { controller.isGestureDetectionAvailable }.getOrDefault(false)
        BtMouseActionBridge.updateStatus(
            if (supported) FingerprintGestureStatus.Active
            else FingerprintGestureStatus.HardwareUnavailable
        )

        val callback = object : FingerprintGestureController.FingerprintGestureCallback() {
            override fun onGestureDetectionAvailabilityChanged(available: Boolean) {
                BtMouseActionBridge.updateStatus(
                    if (available) FingerprintGestureStatus.Active
                    else FingerprintGestureStatus.HardwareUnavailable
                )
            }

            override fun onGestureDetected(gesture: Int) {
                val action = when (gesture) {
                    FingerprintGestureController.FINGERPRINT_GESTURE_SWIPE_UP ->
                        FingerprintAction.SCROLL_UP
                    FingerprintGestureController.FINGERPRINT_GESTURE_SWIPE_DOWN ->
                        FingerprintAction.SCROLL_DOWN
                    FingerprintGestureController.FINGERPRINT_GESTURE_SWIPE_LEFT ->
                        FingerprintAction.PREV
                    FingerprintGestureController.FINGERPRINT_GESTURE_SWIPE_RIGHT ->
                        FingerprintAction.NEXT
                    else -> null
                }
                if (action != null) {
                    BtMouseActionBridge.emitAction(action)
                }
            }
        }
        gestureCallback = callback
        runCatching { controller.registerFingerprintGestureCallback(callback, null) }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            gestureCallback?.let { cb ->
                runCatching {
                    fingerprintGestureController?.unregisterFingerprintGestureCallback(cb)
                }
            }
        }
        gestureCallback = null
        BtMouseActionBridge.updateStatus(FingerprintGestureStatus.ServiceDisabled)
        super.onDestroy()
    }
}
