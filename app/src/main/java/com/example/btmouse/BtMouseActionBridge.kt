package com.example.btmouse

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FingerprintAction(val label: String) {
    SCROLL_UP("FP ▲"),
    SCROLL_DOWN("FP ▼"),
    PREV("FP ◀"),
    NEXT("FP ▶"),
}

/**
 * Lightweight in-process bridge between the optional FingerprintScrollAccessibilityService
 * and the active BT Mouse Pro ViewModel. Zero screen content is ever read or stored.
 */
object BtMouseActionBridge {
    private val _fpStatus = MutableStateFlow<FingerprintGestureStatus>(
        FingerprintGestureStatus.ServiceDisabled
    )
    val fpStatus: StateFlow<FingerprintGestureStatus> = _fpStatus.asStateFlow()

    private val _fpActions = MutableSharedFlow<FingerprintAction>(extraBufferCapacity = 8)
    val fpActions: SharedFlow<FingerprintAction> = _fpActions.asSharedFlow()

    @Volatile
    var isMouseScreenVisible: Boolean = false

    fun updateStatus(status: FingerprintGestureStatus) {
        _fpStatus.value = status
    }

    fun emitAction(action: FingerprintAction) {
        if (!isMouseScreenVisible) return
        _fpActions.tryEmit(action)
    }
}
