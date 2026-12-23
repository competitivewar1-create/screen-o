package com.example.btmouse

import android.app.Application
import android.content.ComponentName
import android.provider.Settings
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

class BtMouseViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = MouseSettingsStore(application)
    val settings: StateFlow<MouseSettings> = settingsStore.settings

    private val hidController = BluetoothHidMouseController(application)
    val connectionState: StateFlow<HidConnectionState> = hidController.connectionState
    val pairedDevices: StateFlow<List<PairedBtDevice>> = hidController.pairedDevices
    val pressedButtons: StateFlow<Int> = hidController.pressedButtons
    val hidTxStatus: StateFlow<String> = hidController.hidTxStatus

    private val motionEngine = MotionSensorMouseEngine(
        appContext = application,
        onAirDelta = { dx, dy -> hidController.moveAndScroll(dx, dy, 0f) },
        onTiltScrollDelta = { scroll -> hidController.moveAndScroll(0f, 0f, scroll) },
        onTiltSteer = { steerX -> updateTiltSteer(steerX) },
    )
    val motionTelemetry: StateFlow<MotionTelemetry> = motionEngine.telemetry
    val fpStatus: StateFlow<FingerprintGestureStatus> = BtMouseActionBridge.fpStatus

    private val _selectedTab = MutableStateFlow(MouseTab.PAD)
    val selectedTab: StateFlow<MouseTab> = _selectedTab.asStateFlow()

    private val _isBlackoutActive = MutableStateFlow(false)
    val isBlackoutActive: StateFlow<Boolean> = _isBlackoutActive.asStateFlow()

    private val _isAimLocked = MutableStateFlow(false)
    val isAimLocked: StateFlow<Boolean> = _isAimLocked.asStateFlow()

    private val _isAimHeld = MutableStateFlow(false)
    val isAimHeld: StateFlow<Boolean> = _isAimHeld.asStateFlow()

    private val _isTiltScrollEnabled = MutableStateFlow(false)
    val isTiltScrollEnabled: StateFlow<Boolean> = _isTiltScrollEnabled.asStateFlow()

    private val _gamepadState = MutableStateFlow(GamepadState())
    val gamepadState: StateFlow<GamepadState> = _gamepadState.asStateFlow()

    private val _isGamepadFullscreen = MutableStateFlow(false)
    val isGamepadFullscreen: StateFlow<Boolean> = _isGamepadFullscreen.asStateFlow()

    private val _pulseBadge = MutableStateFlow<PulseBadgeEvent?>(null)
    val pulseBadge: StateFlow<PulseBadgeEvent?> = _pulseBadge.asStateFlow()

    private val pulseCounter = AtomicLong(0L)
    private var isForegroundActive = false
    private var lastSteerSentMs = 0L

    init {
        hidController.start(settings.value.hidProfileMode)
        motionEngine.updateTuning(settings.value)
        viewModelScope.launch {
            settings.collect { current ->
                motionEngine.updateTuning(current)
            }
        }
        viewModelScope.launch {
            BtMouseActionBridge.fpActions.collect { action ->
                if (!isForegroundActive) return@collect
                when (action) {
                    FingerprintAction.SCROLL_UP -> {
                        val step = if (settings.value.naturalScrolling) -3 else 3
                        hidController.sendScrollSteps(step)
                    }
                    FingerprintAction.SCROLL_DOWN -> {
                        val step = if (settings.value.naturalScrolling) 3 else -3
                        hidController.sendScrollSteps(step)
                    }
                    FingerprintAction.PREV -> hidController.sendConsumerAction(ConsumerAction.PREV_TRACK)
                    FingerprintAction.NEXT -> hidController.sendConsumerAction(ConsumerAction.NEXT_TRACK)
                }
                emitPulse(action.label)
            }
        }
    }

    fun onForegroundChanged(active: Boolean) {
        isForegroundActive = active
        BtMouseActionBridge.isMouseScreenVisible = active
        if (active) {
            hidController.refreshStatusAndInit()
            refreshFingerprintServiceHint()
            if (_selectedTab.value == MouseTab.GAME && _gamepadState.value.tiltSteerEnabled) {
                motionEngine.updateSteerConfig(
                    sensitivity = _gamepadState.value.steerSensitivity,
                    invert = _gamepadState.value.steerInvert,
                )
                motionEngine.setTiltSteerActive(true)
            }
            if (_isTiltScrollEnabled.value) {
                motionEngine.setTiltScrollActive(true)
            }
        } else {
            hidController.releaseAllButtons()
            _isAimHeld.value = false
            _gamepadState.value = _gamepadState.value.copy(
                buttons = 0,
                hat = GamepadHat.NEUTRAL,
                leftX = 0f,
                leftY = 0f,
                rightX = 0f,
                rightY = 0f,
                leftTrigger = 0f,
                rightTrigger = 0f,
                liveSteerValue = 0f,
            )
            motionEngine.stopAll()
        }
    }

    fun refreshStatus() {
        hidController.refreshStatusAndInit()
        refreshFingerprintServiceHint()
    }

    private fun refreshFingerprintServiceHint() {
        val ctx = getApplication<Application>()
        val enabled = Settings.Secure.getString(
            ctx.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val target = ComponentName(ctx, FingerprintScrollAccessibilityService::class.java).flattenToString()
        val targetShort = ComponentName(ctx, FingerprintScrollAccessibilityService::class.java).flattenToShortString()
        val isServiceEnabled = enabled.contains(target, ignoreCase = true) ||
            enabled.contains(targetShort, ignoreCase = true)
        if (!isServiceEnabled && BtMouseActionBridge.fpStatus.value !is FingerprintGestureStatus.ServiceDisabled) {
            BtMouseActionBridge.updateStatus(FingerprintGestureStatus.ServiceDisabled)
        }
    }

    fun selectTab(tab: MouseTab) {
        val prev = _selectedTab.value
        _selectedTab.value = tab
        if (tab != MouseTab.AIR) {
            _isAimHeld.value = false
            motionEngine.setAimActive(false)
        } else {
            motionEngine.setAimActive(_isAimLocked.value || _isAimHeld.value)
        }
        if (prev == MouseTab.GAME && tab != MouseTab.GAME) {
            _isGamepadFullscreen.value = false
            motionEngine.setTiltSteerActive(false)
            resetGamepadInputs()
        } else if (tab == MouseTab.GAME && _gamepadState.value.tiltSteerEnabled) {
            motionEngine.setTiltSteerActive(true)
        }
    }

    fun toggleBlackout(active: Boolean) {
        _isBlackoutActive.value = active
        if (active && _isTiltScrollEnabled.value) {
            motionEngine.setTiltScrollActive(true)
        }
    }

    fun connectDevice(address: String) = hidController.connectToDevice(address)
    fun disconnectDevice(address: String? = null) = hidController.disconnectDevice(address)

    fun moveCursor(dxPx: Float, dyPx: Float) {
        val s = settings.value
        val (ax, ay) = applyPointerAcceleration(dxPx * 0.45f, dyPx * 0.45f, s.cursorSpeed, s.pointerAcceleration)
        hidController.moveAndScroll(ax, ay, 0f)
    }

    fun scrollVertical(deltaPx: Float) {
        val s = settings.value
        val sign = if (s.naturalScrolling) 1f else -1f
        hidController.moveAndScroll(0f, 0f, deltaPx * 0.045f * s.scrollSpeed * sign)
    }

    fun scrollSteps(steps: Int) {
        val sign = if (settings.value.naturalScrolling) -1 else 1
        hidController.sendScrollSteps(steps * sign)
    }

    fun leftClick() = hidController.clickButton(BluetoothHidMouseController.BUTTON_LEFT)
    fun rightClick() = hidController.clickButton(BluetoothHidMouseController.BUTTON_RIGHT)
    fun middleClick() = hidController.clickButton(BluetoothHidMouseController.BUTTON_MIDDLE)

    fun setLeftPressed(pressed: Boolean) =
        hidController.setButtonPressed(BluetoothHidMouseController.BUTTON_LEFT, pressed)

    fun setRightPressed(pressed: Boolean) =
        hidController.setButtonPressed(BluetoothHidMouseController.BUTTON_RIGHT, pressed)

    fun setMiddlePressed(pressed: Boolean) =
        hidController.setButtonPressed(BluetoothHidMouseController.BUTTON_MIDDLE, pressed)

    fun toggleDragLock() {
        hidController.toggleButtonLock(BluetoothHidMouseController.BUTTON_LEFT)
    }

    fun sendConsumerAction(action: ConsumerAction) = hidController.sendConsumerAction(action)

    fun setAimHeld(held: Boolean) {
        _isAimHeld.value = held
        motionEngine.setAimActive(held || _isAimLocked.value)
    }

    fun toggleAimLock() {
        val next = !_isAimLocked.value
        _isAimLocked.value = next
        motionEngine.setAimActive(next || _isAimHeld.value)
    }

    fun toggleTiltScroll() {
        val next = !_isTiltScrollEnabled.value
        _isTiltScrollEnabled.value = next
        motionEngine.setTiltScrollActive(next)
    }

    fun recenterTilt() = motionEngine.recenterNeutralAngle()

    fun setGamepadFullscreen(fullscreen: Boolean) {
        _isGamepadFullscreen.value = fullscreen
    }

    fun setGamepadButton(mask: Int, pressed: Boolean) {
        val cur = _gamepadState.value
        val nextButtons = if (pressed) cur.buttons or mask else cur.buttons and mask.inv()
        val nextLt = if (mask == GamepadButtons.LT_DIGITAL) (if (pressed) 1f else 0f) else cur.leftTrigger
        val nextRt = if (mask == GamepadButtons.RT_DIGITAL) (if (pressed) 1f else 0f) else cur.rightTrigger
        if (nextButtons == cur.buttons && nextLt == cur.leftTrigger && nextRt == cur.rightTrigger) return
        val next = cur.copy(buttons = nextButtons, leftTrigger = nextLt, rightTrigger = nextRt)
        _gamepadState.value = next
        dispatchGamepadOrKeyboard(next)
    }

    fun setGamepadHat(hat: Int) {
        val cur = _gamepadState.value
        if (cur.hat == hat) return
        val next = cur.copy(hat = hat)
        _gamepadState.value = next
        dispatchGamepadOrKeyboard(next)
    }

    fun setLeftStick(x: Float, y: Float) {
        val cur = _gamepadState.value
        val nx = x.coerceIn(-1f, 1f)
        val ny = y.coerceIn(-1f, 1f)
        if (nx == cur.leftX && ny == cur.leftY) return
        val next = cur.copy(leftX = nx, leftY = ny, liveSteerValue = nx)
        _gamepadState.value = next
        dispatchGamepadOrKeyboard(next)
    }

    fun setRightStick(x: Float, y: Float) {
        val cur = _gamepadState.value
        val nx = x.coerceIn(-1f, 1f)
        val ny = y.coerceIn(-1f, 1f)
        if (nx == cur.rightX && ny == cur.rightY) return
        val next = cur.copy(rightX = nx, rightY = ny)
        _gamepadState.value = next
        hidController.sendGamepadReport(next)
    }

    fun toggleTiltSteer() {
        val cur = _gamepadState.value
        val nextEnabled = !cur.tiltSteerEnabled
        val next = cur.copy(
            tiltSteerEnabled = nextEnabled,
            leftX = if (nextEnabled) cur.leftX else 0f,
            hat = if (nextEnabled) cur.hat else GamepadHat.NEUTRAL,
            liveSteerValue = if (nextEnabled) cur.liveSteerValue else 0f,
        )
        _gamepadState.value = next
        motionEngine.updateSteerConfig(cur.steerSensitivity, cur.steerInvert)
        motionEngine.setTiltSteerActive(nextEnabled && _selectedTab.value == MouseTab.GAME)
        if (!nextEnabled) hidController.sendGamepadReport(next)
    }

    fun setHidProfileMode(mode: HidProfileMode) {
        if (settings.value.hidProfileMode == mode) return
        settingsStore.update { it.copy(hidProfileMode = mode) }
        if (mode == HidProfileMode.PURE_GAMEPAD) {
            val cur = _gamepadState.value
            if (cur.steerMode == SteerMode.ARROWS || cur.steerMode == SteerMode.WASD) {
                _gamepadState.value = cur.copy(
                    steerMode = SteerMode.BOTH,
                    hat = GamepadHat.NEUTRAL,
                    leftX = 0f,
                )
            }
        }
        hidController.setProfileMode(mode)
    }

    fun cycleSteerMode() {
        val modes = if (settings.value.hidProfileMode == HidProfileMode.PURE_GAMEPAD) {
            listOf(SteerMode.BOTH, SteerMode.STICK, SteerMode.DPAD)
        } else {
            SteerMode.entries
        }
        val cur = _gamepadState.value
        val curIdx = modes.indexOf(cur.steerMode).let { if (it < 0) 0 else it }
        val nextMode = modes[(curIdx + 1) % modes.size]
        val cleared = cur.copy(
            steerMode = nextMode,
            hat = GamepadHat.NEUTRAL,
            leftX = 0f,
        )
        _gamepadState.value = cleared
        hidController.sendGamepadReport(cleared)
        hidController.sendKeyboardKeys(emptySet())
        applySteerValue(cur.liveSteerValue, forceSend = true)
    }

    fun setSteerSensitivity(sensitivity: Float) {
        val s = sensitivity.coerceIn(0.6f, 2.6f)
        _gamepadState.value = _gamepadState.value.copy(steerSensitivity = s)
        motionEngine.updateSteerConfig(s, _gamepadState.value.steerInvert)
    }

    fun toggleSteerInvert() {
        val inv = !_gamepadState.value.steerInvert
        _gamepadState.value = _gamepadState.value.copy(steerInvert = inv)
        motionEngine.updateSteerConfig(_gamepadState.value.steerSensitivity, inv)
    }

    fun recenterSteer() {
        motionEngine.recenterSteer()
        applySteerValue(0f, forceSend = true)
    }

    fun setManualWheelSteer(steerX: Float) {
        applySteerValue(steerX.coerceIn(-1f, 1f), forceSend = true)
    }

    private fun updateTiltSteer(steerX: Float) {
        if (_selectedTab.value != MouseTab.GAME || !_gamepadState.value.tiltSteerEnabled) return
        applySteerValue(steerX, forceSend = false)
    }

    private fun applySteerValue(steerX: Float, forceSend: Boolean) {
        val cur = _gamepadState.value
        val clamped = steerX.coerceIn(-1f, 1f)
        val now = System.currentTimeMillis()
        val returningToCenter = clamped == 0f && cur.liveSteerValue != 0f
        if (!forceSend && !returningToCenter && (now - lastSteerSentMs) < 20L) return
        if (!forceSend && !returningToCenter && kotlin.math.abs(cur.liveSteerValue - clamped) < 0.025f) return

        val nextLeftX = when (cur.steerMode) {
            SteerMode.BOTH, SteerMode.STICK -> clamped
            SteerMode.DPAD, SteerMode.ARROWS, SteerMode.WASD -> 0f
        }
        val nextHat = when (cur.steerMode) {
            SteerMode.BOTH, SteerMode.DPAD -> when {
                clamped <= -0.30f -> GamepadHat.LEFT
                clamped >= 0.30f -> GamepadHat.RIGHT
                else -> GamepadHat.NEUTRAL
            }
            SteerMode.STICK, SteerMode.ARROWS, SteerMode.WASD -> cur.hat
        }
        val next = cur.copy(
            leftX = nextLeftX,
            hat = nextHat,
            liveSteerValue = clamped,
        )
        _gamepadState.value = next
        lastSteerSentMs = now
        dispatchGamepadOrKeyboard(next)
    }

    private fun dispatchGamepadOrKeyboard(state: GamepadState) {
        if (settings.value.hidProfileMode == HidProfileMode.PURE_GAMEPAD) {
            hidController.sendGamepadReport(state)
            return
        }
        when (state.steerMode) {
            SteerMode.ARROWS, SteerMode.WASD -> {
                val isArrows = state.steerMode == SteerMode.ARROWS
                val leftKey = if (isArrows) HidKeys.LEFT_ARROW else HidKeys.A
                val rightKey = if (isArrows) HidKeys.RIGHT_ARROW else HidKeys.D
                val gasKey = if (isArrows) HidKeys.UP_ARROW else HidKeys.W
                val brakeKey = if (isArrows) HidKeys.DOWN_ARROW else HidKeys.S

                val keys = LinkedHashSet<Int>()
                val hat = state.hat
                val steer = state.liveSteerValue
                if (steer <= -0.25f || hat == GamepadHat.LEFT || hat == GamepadHat.UP_LEFT || hat == GamepadHat.DOWN_LEFT) {
                    keys.add(leftKey)
                }
                if (steer >= 0.25f || hat == GamepadHat.RIGHT || hat == GamepadHat.UP_RIGHT || hat == GamepadHat.DOWN_RIGHT) {
                    keys.add(rightKey)
                }
                if ((state.buttons and GamepadButtons.RT_DIGITAL) != 0 ||
                    (state.buttons and GamepadButtons.B) != 0 ||
                    hat == GamepadHat.UP || hat == GamepadHat.UP_LEFT || hat == GamepadHat.UP_RIGHT
                ) {
                    keys.add(gasKey)
                }
                if ((state.buttons and GamepadButtons.LT_DIGITAL) != 0 ||
                    hat == GamepadHat.DOWN || hat == GamepadHat.DOWN_LEFT || hat == GamepadHat.DOWN_RIGHT
                ) {
                    keys.add(brakeKey)
                }
                if ((state.buttons and GamepadButtons.A) != 0 || (state.buttons and GamepadButtons.X) != 0) {
                    keys.add(HidKeys.SPACE)
                }
                if ((state.buttons and GamepadButtons.START) != 0) keys.add(HidKeys.ENTER)
                if ((state.buttons and GamepadButtons.SELECT) != 0) keys.add(HidKeys.ESC)
                hidController.sendKeyboardKeys(keys)
            }
            SteerMode.BOTH, SteerMode.STICK, SteerMode.DPAD -> {
                hidController.sendGamepadReport(state)
            }
        }
    }

    fun resetGamepadInputs() {
        val cur = _gamepadState.value
        val next = cur.copy(
            buttons = 0,
            hat = GamepadHat.NEUTRAL,
            leftX = 0f,
            leftY = 0f,
            rightX = 0f,
            rightY = 0f,
            leftTrigger = 0f,
            rightTrigger = 0f,
            liveSteerValue = 0f,
        )
        _gamepadState.value = next
        hidController.sendGamepadReport(next)
        hidController.sendKeyboardKeys(emptySet())
    }

    fun updateSettings(transform: (MouseSettings) -> MouseSettings) {
        settingsStore.update(transform)
    }

    fun handleHardwareVolumeKey(keyCode: Int, action: Int): Boolean {
        if (!isForegroundActive || !settings.value.volumeKeysScroll) return false
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false
        }
        if (action == KeyEvent.ACTION_DOWN) {
            val baseStep = if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) 3 else -3
            val dir = if (settings.value.naturalScrolling) -1 else 1
            hidController.sendScrollSteps(baseStep * dir)
            emitPulse(if (keyCode == KeyEvent.KEYCODE_VOLUME_UP) "VOL+ ▲" else "VOL− ▼")
        }
        return true
    }

    fun releaseAllButtons() = hidController.releaseAllButtons()

    fun requiredPermissions(): Array<String> = BluetoothHidMouseController.requiredRuntimePermissions()

    private fun emitPulse(label: String) {
        val id = pulseCounter.incrementAndGet()
        _pulseBadge.value = PulseBadgeEvent(id, label)
        viewModelScope.launch {
            delay(850L)
            if (_pulseBadge.value?.id == id) {
                _pulseBadge.value = null
            }
        }
    }

    override fun onCleared() {
        BtMouseActionBridge.isMouseScreenVisible = false
        motionEngine.stopAll()
        hidController.shutdown()
        super.onCleared()
    }
}
