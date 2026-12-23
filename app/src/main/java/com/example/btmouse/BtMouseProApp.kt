package com.example.btmouse

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun BtMouseProApp(viewModel: BtMouseViewModel) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val pressedButtons by viewModel.pressedButtons.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.motionTelemetry.collectAsStateWithLifecycle()
    val fpStatus by viewModel.fpStatus.collectAsStateWithLifecycle()
    val isBlackout by viewModel.isBlackoutActive.collectAsStateWithLifecycle()
    val isAimLocked by viewModel.isAimLocked.collectAsStateWithLifecycle()
    val isAimHeld by viewModel.isAimHeld.collectAsStateWithLifecycle()
    val isTiltScroll by viewModel.isTiltScrollEnabled.collectAsStateWithLifecycle()
    val gamepadState by viewModel.gamepadState.collectAsStateWithLifecycle()
    val hidTxStatus by viewModel.hidTxStatus.collectAsStateWithLifecycle()
    val isGamepadFullscreen by viewModel.isGamepadFullscreen.collectAsStateWithLifecycle()
    val pulseBadge by viewModel.pulseBadge.collectAsStateWithLifecycle()

    // Keep screen awake while controller is open
    DisposableEffect(view) {
        val prev = view.keepScreenOn
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = prev }
    }

    // Lifecycle hook: pause sensors & release buttons on exit/background
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onForegroundChanged(true)
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> viewModel.onForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onForegroundChanged(false)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshStatus()
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshStatus()
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshStatus()
    }

    fun requestPermissions() {
        val perms = viewModel.requiredPermissions()
        if (perms.isNotEmpty()) {
            permissionLauncher.launch(perms)
        } else {
            viewModel.refreshStatus()
        }
    }

    fun requestEnableBt() {
        runCatching {
            enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            }
        }
    }

    fun makePhoneVisible() {
        val perms = viewModel.requiredPermissions()
        if (perms.isNotEmpty() && connectionState is HidConnectionState.PermissionRequired) {
            permissionLauncher.launch(perms)
            return
        }
        runCatching {
            val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
            }
            discoverableLauncher.launch(intent)
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        }
    }

    fun openBluetoothSettings() {
        runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
    }

    fun openAccessibilitySettings() {
        runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
    }

    val hideChrome = isGamepadFullscreen && selectedTab == MouseTab.GAME

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BtPalette.Obsidian),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hideChrome) Modifier else Modifier.widthIn(max = 680.dp))
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            if (!hideChrome) {
                BtTopStatusBar(
                    connectionState = connectionState,
                    onToggleBlackout = { viewModel.toggleBlackout(true) },
                    onStatusClick = {
                        when (connectionState) {
                            HidConnectionState.PermissionRequired -> requestPermissions()
                            HidConnectionState.BluetoothOff -> requestEnableBt()
                            else -> viewModel.selectTab(MouseTab.PAIR)
                        }
                    },
                )

                BtConnectionBanner(
                    connectionState = connectionState,
                    onRequestPermissions = ::requestPermissions,
                    onEnableBluetooth = ::requestEnableBt,
                    onOpenPairTab = { viewModel.selectTab(MouseTab.PAIR) },
                )

                BtSegmentedTabs(
                    selectedTab = selectedTab,
                    onSelectTab = viewModel::selectTab,
                )

                if (
                    settings.hidProfileMode == HidProfileMode.PURE_GAMEPAD &&
                    selectedTab != MouseTab.GAME &&
                    selectedTab != MouseTab.PAIR
                ) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BtPalette.AmberContainer,
                        border = BorderStroke(1.dp, BtPalette.AmberWarn.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Pure Gamepad mode active",
                                style = MaterialTheme.typography.bodySmall,
                                color = BtPalette.AmberWarn,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BtPalette.SurfaceRaised,
                                border = BorderStroke(1.dp, BtPalette.AmberWarn.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.setHidProfileMode(HidProfileMode.COMBO) }
                                    .testTag("switch_to_combo_banner"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                ) {
                                    Text(
                                        text = "Use Combo",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BtPalette.TextPrimary,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
            }

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "bt_tab_transition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { tab ->
                when (tab) {
                    MouseTab.PAD -> TrackpadScreen(
                        pressedButtons = pressedButtons,
                        settings = settings,
                        onMoveCursor = viewModel::moveCursor,
                        onScrollVertical = viewModel::scrollVertical,
                        onLeftClick = viewModel::leftClick,
                        onRightClick = viewModel::rightClick,
                        onLeftPressChanged = viewModel::setLeftPressed,
                        onMiddlePressChanged = viewModel::setMiddlePressed,
                        onRightPressChanged = viewModel::setRightPressed,
                        onToggleDragLock = viewModel::toggleDragLock,
                        onConsumerAction = viewModel::sendConsumerAction,
                    )

                    MouseTab.AIR -> AirMouseScreen(
                        telemetry = telemetry,
                        isAimLocked = isAimLocked,
                        isAimHeld = isAimHeld,
                        isTiltScrollEnabled = isTiltScroll,
                        settings = settings,
                        onAimHeldChanged = viewModel::setAimHeld,
                        onToggleAimLock = viewModel::toggleAimLock,
                        onToggleTiltScroll = viewModel::toggleTiltScroll,
                        onRecenterTilt = viewModel::recenterTilt,
                        onLeftPressChanged = viewModel::setLeftPressed,
                        onRightPressChanged = viewModel::setRightPressed,
                        onUpdateSettings = viewModel::updateSettings,
                    )

                    MouseTab.GAME -> GamepadScreen(
                        state = gamepadState,
                        hidTxStatus = hidTxStatus,
                        settings = settings,
                        isFullscreen = isGamepadFullscreen,
                        hasTiltSensor = telemetry.hasTiltSensor,
                        onButtonChanged = viewModel::setGamepadButton,
                        onHatChanged = viewModel::setGamepadHat,
                        onLeftStickChanged = viewModel::setLeftStick,
                        onRightStickChanged = viewModel::setRightStick,
                        onToggleTiltSteer = viewModel::toggleTiltSteer,
                        onCycleSteerMode = viewModel::cycleSteerMode,
                        onToggleSteerInvert = viewModel::toggleSteerInvert,
                        onSteerSensitivityChanged = viewModel::setSteerSensitivity,
                        onRecenterSteer = viewModel::recenterSteer,
                        onManualWheelSteer = viewModel::setManualWheelSteer,
                        onToggleFullscreen = viewModel::setGamepadFullscreen,
                        onSetHidProfileMode = viewModel::setHidProfileMode,
                        onReleaseAll = viewModel::resetGamepadInputs,
                    )

                    MouseTab.REMOTE -> RemoteScreen(
                        settings = settings,
                        onScrollSteps = viewModel::scrollSteps,
                        onLeftClick = viewModel::leftClick,
                        onRightClick = viewModel::rightClick,
                        onConsumerAction = viewModel::sendConsumerAction,
                    )

                    MouseTab.PAIR -> PairScreen(
                        pairedDevices = pairedDevices,
                        settings = settings,
                        fpStatus = fpStatus,
                        onMakeVisible = ::makePhoneVisible,
                        onOpenBluetoothSettings = ::openBluetoothSettings,
                        onOpenAccessibilitySettings = ::openAccessibilitySettings,
                        onConnectDevice = viewModel::connectDevice,
                        onDisconnectDevice = viewModel::disconnectDevice,
                        onUpdateSettings = viewModel::updateSettings,
                    )
                }
            }
        }

        // Transient Volume / Fingerprint action pulse badge
        if (!isBlackout) {
            PulseBadgeOverlay(
                event = pulseBadge,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 74.dp),
            )
        }

        // Pure #000000 AMOLED Blackout Overlay
        if (isBlackout) {
            BlackoutOverlay(
                scrollOnly = settings.blackoutScrollOnly,
                tiltScrollActive = isTiltScroll,
                pulseBadge = pulseBadge,
                onScrollVertical = viewModel::scrollVertical,
                onMoveCursor = viewModel::moveCursor,
                onWake = { viewModel.toggleBlackout(false) },
            )
        }
    }
}
