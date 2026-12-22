package com.example.ui

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothDisabled
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.TabletAndroid
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.bluetooth.BtMouseConnectionStatus
import com.example.bluetooth.BtMouseHardwareState
import com.example.bluetooth.BtPairedDevice
import com.example.bluetooth.FingerprintGestureStatus
import com.example.ui.theme.StudioSage
import com.example.viewmodel.BluetoothMouseViewModel
import com.example.viewmodel.BtMouseMode
import com.example.viewmodel.BtMousePreferences
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun BluetoothMouseScreen(
    viewModel: BluetoothMouseViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    val hwState by viewModel.hardwareState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val fpStatus by viewModel.fingerprintStatus.collectAsStateWithLifecycle()
    val motionTelemetry by viewModel.motionTelemetry.collectAsStateWithLifecycle()

    // Keep screen awake & attach hardware volume/fingerprint bridge while screen is open
    DisposableEffect(view) {
        val prevKeepOn = view.keepScreenOn
        view.keepScreenOn = true
        viewModel.setScreenVisible(true)
        onDispose {
            view.keepScreenOn = prevKeepOn
            viewModel.setScreenVisible(false)
            viewModel.onReleaseAllButtons()
        }
    }

    // Dim display brightness & hide system bars during AMOLED Blackout Mode
    DisposableEffect(uiState.isBlackoutActive) {
        val activity = context.findHostActivity()
        val window = activity?.window
        val prevBrightness = window?.attributes?.screenBrightness
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            if (uiState.isBlackoutActive) {
                val attrs = window.attributes
                attrs.screenBrightness = 0.01f
                window.attributes = attrs
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                val attrs = window.attributes
                attrs.screenBrightness = -1f
                window.attributes = attrs
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (window != null && uiState.isBlackoutActive) {
                val attrs = window.attributes
                attrs.screenBrightness = prevBrightness ?: -1f
                window.attributes = attrs
                WindowCompat.getInsetsController(window, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Auto-clear brief pulse badge for Volume / Fingerprint scrolls
    LaunchedEffect(uiState.lastQuickActionPulse) {
        if (uiState.lastQuickActionPulse != null) {
            delay(1000L)
            viewModel.clearQuickActionPulse()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.ensureStarted()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler {
        if (uiState.isBlackoutActive) {
            viewModel.setBlackoutActive(false)
        } else {
            viewModel.onReleaseAllButtons()
            onNavigateBack()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        viewModel.refresh()
    }

    val enableBtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        viewModel.refresh()
    }

    val discoverableLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        viewModel.refresh()
    }

    fun requestBtPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE
                )
            )
        } else {
            viewModel.refresh()
        }
    }

    fun requestTurnOnBluetooth() {
        runCatching {
            enableBtLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        }
    }

    fun requestDiscoverable() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !viewModel.controller.hasAdvertisePermission()) {
            requestBtPermissions()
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

    fun maybeHaptic(heavy: Boolean = false) {
        if (uiState.prefs.hapticFeedback) {
            haptics.performHapticFeedback(
                if (heavy) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
    }

    val isConnected = hwState.status == BtMouseConnectionStatus.CONNECTED

    Box(modifier = modifier.fillMaxSize()) {

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        viewModel.onReleaseAllButtons()
                        onNavigateBack()
                    },
                    modifier = Modifier.testTag("bt_mouse_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bt_mouse_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = when (hwState.status) {
                        BtMouseConnectionStatus.CONNECTED -> "Connected • ${hwState.connectedDeviceName ?: "Tablet"}"
                        BtMouseConnectionStatus.CONNECTING -> "Connecting to ${hwState.connectedDeviceName ?: "Tablet"}…"
                        BtMouseConnectionStatus.READY -> stringResource(R.string.bt_mouse_ready)
                        BtMouseConnectionStatus.BLUETOOTH_OFF -> stringResource(R.string.bt_mouse_off)
                        BtMouseConnectionStatus.PERMISSION_REQUIRED -> stringResource(R.string.bt_mouse_permission_needed)
                        BtMouseConnectionStatus.UNSUPPORTED -> stringResource(R.string.bt_mouse_unsupported)
                        BtMouseConnectionStatus.INITIALIZING -> "Starting Bluetooth HID…"
                        BtMouseConnectionStatus.ERROR -> hwState.lastError ?: "Bluetooth HID error"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isConnected) StudioSage else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { viewModel.setBlackoutActive(true) },
                    modifier = Modifier.testTag("bt_mouse_blackout_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Bedtime,
                        contentDescription = stringResource(R.string.bt_mouse_blackout),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                StatusPill(
                    status = hwState.status,
                    onClick = { viewModel.selectMode(BtMouseMode.DEVICES) }
                )
            }

            // Segmented mode switcher: Trackpad | Remote | Pair & Setup
            BtModeSwitcher(
                selected = uiState.mode,
                deviceCount = hwState.pairedDevices.size,
                isConnected = isConnected,
                onSelect = { viewModel.selectMode(it) }
            )

            // Actionable inline banner when disconnected / needs permission / BT off
            if (!isConnected && uiState.mode != BtMouseMode.DEVICES) {
                ConnectionBanner(
                    hwState = hwState,
                    onGrantPermission = ::requestBtPermissions,
                    onTurnOnBluetooth = ::requestTurnOnBluetooth,
                    onOpenDevices = { viewModel.selectMode(BtMouseMode.DEVICES) },
                    onQuickConnect = { addr -> viewModel.connect(addr) }
                )
            }

            // Main content area
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AnimatedContent(
                    targetState = uiState.mode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "bt_mouse_mode_transition"
                ) { mode ->
                    when (mode) {
                        BtMouseMode.TRACKPAD -> TrackpadWorkspace(
                            isConnected = isConnected,
                            isDragLocked = hwState.isDragLocked,
                            prefs = uiState.prefs,
                            onMove = { dx, dy -> viewModel.onTrackpadMove(dx, dy) },
                            onScroll = { dy -> viewModel.onScroll(dy) },
                            onLeftClick = {
                                maybeHaptic()
                                viewModel.onLeftClick()
                            },
                            onRightClick = {
                                maybeHaptic(heavy = true)
                                viewModel.onRightClick()
                            },
                            onLeftDown = {
                                maybeHaptic()
                                viewModel.onLeftDown()
                            },
                            onLeftUp = { viewModel.onLeftUp() },
                            onRightDown = {
                                maybeHaptic(heavy = true)
                                viewModel.onRightDown()
                            },
                            onRightUp = { viewModel.onRightUp() },
                            onMiddleClick = {
                                maybeHaptic()
                                viewModel.onMiddleClick()
                            },
                            onToggleDragLock = {
                                maybeHaptic(heavy = true)
                                viewModel.onToggleDragLock()
                            },
                            onBackKey = { maybeHaptic(); viewModel.onBackKey() },
                            onHomeKey = { maybeHaptic(); viewModel.onHomeKey() },
                            onVolDown = { maybeHaptic(); viewModel.onVolDown() },
                            onPlayPause = { maybeHaptic(); viewModel.onPlayPause() },
                            onVolUp = { maybeHaptic(); viewModel.onVolUp() },
                            onPrev = { maybeHaptic(); viewModel.onPrevSlide() },
                            onNext = { maybeHaptic(); viewModel.onNextSlide() },
                        )

                        BtMouseMode.AIR -> AirMouseWorkspace(
                            isConnected = isConnected,
                            isAirAimHeld = uiState.isAirAimHeld,
                            isAirAimLocked = uiState.isAirAimLocked,
                            telemetry = motionTelemetry,
                            prefs = uiState.prefs,
                            onAirAimHeldChange = { held ->
                                if (held) maybeHaptic()
                                viewModel.setAirAimHeld(held)
                            },
                            onToggleAirLock = {
                                maybeHaptic(heavy = true)
                                viewModel.toggleAirAimLock()
                            },
                            onToggleTiltScroll = { enabled ->
                                maybeHaptic()
                                viewModel.setTiltScrollEnabled(enabled)
                            },
                            onRecenterTilt = {
                                maybeHaptic(heavy = true)
                                viewModel.recenterAirTilt()
                            },
                            onLeftClick = {
                                maybeHaptic()
                                viewModel.onLeftClick()
                            },
                            onRightClick = {
                                maybeHaptic(heavy = true)
                                viewModel.onRightClick()
                            },
                            onAirSensitivityChange = viewModel::updateAirSensitivity,
                            onTiltSpeedChange = viewModel::updateTiltScrollSpeed,
                            onTiltDeadzoneChange = viewModel::updateTiltDeadzone,
                        )

                        BtMouseMode.REMOTE -> RemoteControlWorkspace(
                            isConnected = isConnected,
                            onLeftClick = { maybeHaptic(heavy = true); viewModel.onLeftClick() },
                            onRightClick = { maybeHaptic(heavy = true); viewModel.onRightClick() },
                            onScrollUp = { maybeHaptic(); viewModel.onScroll(-110f) },
                            onScrollDown = { maybeHaptic(); viewModel.onScroll(110f) },
                            onPrev = { maybeHaptic(heavy = true); viewModel.onPrevSlide() },
                            onNext = { maybeHaptic(heavy = true); viewModel.onNextSlide() },
                            onPlayPause = { maybeHaptic(); viewModel.onPlayPause() },
                            onVolDown = { maybeHaptic(); viewModel.onVolDown() },
                            onVolUp = { maybeHaptic(); viewModel.onVolUp() },
                            onBackKey = { maybeHaptic(); viewModel.onBackKey() },
                            onHomeKey = { maybeHaptic(); viewModel.onHomeKey() },
                        )

                        BtMouseMode.DEVICES -> DevicesAndSettingsWorkspace(
                            hwState = hwState,
                            fpStatus = fpStatus,
                            prefs = uiState.prefs,
                            onGrantPermission = ::requestBtPermissions,
                            onTurnOnBluetooth = ::requestTurnOnBluetooth,
                            onMakeDiscoverable = ::requestDiscoverable,
                            onOpenBtSettings = ::openBluetoothSettings,
                            onOpenAccessibilitySettings = ::openAccessibilitySettings,
                            onRefresh = { viewModel.refresh() },
                            onConnect = { addr -> viewModel.connect(addr) },
                            onDisconnect = { viewModel.disconnect() },
                            onCursorSensChange = viewModel::updateCursorSensitivity,
                            onScrollSensChange = viewModel::updateScrollSensitivity,
                            onNaturalScrollChange = viewModel::setNaturalScroll,
                            onTapToClickChange = viewModel::setTapToClick,
                            onAccelChange = viewModel::setPointerAcceleration,
                            onHapticChange = viewModel::setHapticFeedback,
                            onVolumeScrollChange = viewModel::setVolumeKeysScroll,
                            onBlackoutScrollOnlyChange = viewModel::setBlackoutScrollOnly,
                        )
                    }
                }
            }
        }
        }
    }

        // Brief visual pulse badge when Volume Keys or Fingerprint sensor trigger scroll
        val pulseText = uiState.lastQuickActionPulse
        if (pulseText != null && !uiState.isBlackoutActive) {
            Surface(
                shape = CircleShape,
                color = Color(0xFF0F172A).copy(alpha = 0.88f),
                border = BorderStroke(1.dp, StudioSage.copy(alpha = 0.55f)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
            ) {
                Text(
                    text = pulseText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = StudioSage,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Pure AMOLED Blackout Overlay (Screen-Off Feel)
        if (uiState.isBlackoutActive) {
            BlackoutScrollOverlay(
                isConnected = isConnected,
                scrollOnly = uiState.prefs.blackoutScrollOnly,
                pulseLabel = pulseText,
                volumeKeysEnabled = uiState.prefs.volumeKeysScroll,
                tiltScrollEnabled = uiState.prefs.tiltScrollEnabled,
                onMove = { dx, dy -> viewModel.onTrackpadMove(dx, dy) },
                onScroll = { dy -> viewModel.onScroll(dy) },
                onLeftClick = {
                    maybeHaptic()
                    viewModel.onLeftClick()
                },
                onWake = {
                    maybeHaptic(heavy = true)
                    viewModel.setBlackoutActive(false)
                }
            )
        }
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@Composable
private fun BlackoutScrollOverlay(
    isConnected: Boolean,
    scrollOnly: Boolean,
    pulseLabel: String?,
    volumeKeysEnabled: Boolean,
    tiltScrollEnabled: Boolean,
    onMove: (Float, Float) -> Unit,
    onScroll: (Float) -> Unit,
    onLeftClick: () -> Unit,
    onWake: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("bt_blackout_overlay")
            .pointerInput(scrollOnly) {
                var lastTapAt = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val downAt = System.currentTimeMillis()
                    var prev = down.position
                    var moved = 0f

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break
                        val p = pressed[0]
                        val dx = p.position.x - prev.x
                        val dy = p.position.y - prev.y
                        if (abs(dx) > 0.4f || abs(dy) > 0.4f) {
                            moved += kotlin.math.hypot(dx, dy)
                            if (scrollOnly) {
                                if (abs(dy) > 0.5f) onScroll(dy)
                            } else {
                                if (pressed.size >= 2) {
                                    onScroll(dy)
                                } else {
                                    onMove(dx, dy)
                                }
                            }
                        }
                        prev = p.position
                        pressed.forEach { it.consume() }
                    }

                    if (moved < 16f && (System.currentTimeMillis() - downAt) < 280L) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapAt < 340L) {
                            onWake()
                            lastTapAt = 0L
                        } else {
                            lastTapAt = now
                            if (!scrollOnly) onLeftClick()
                        }
                    }
                }
            }
    ) {
        if (pulseLabel != null) {
            Text(
                text = pulseLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.28f),
                modifier = Modifier.align(Alignment.Center)
            )
        }
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "DOUBLE-TAP TO WAKE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.26f)
            )
            Text(
                text = buildString {
                    append(if (scrollOnly) "Swipe anywhere to scroll" else "Swipe=cursor • 2-finger=scroll")
                    if (volumeKeysEnabled) append(" • Vol+/−")
                    if (tiltScrollEnabled) append(" • Tilt")
                    if (!isConnected) append(" • Not connected")
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.18f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatusPill(
    status: BtMouseConnectionStatus,
    onClick: () -> Unit,
) {
    val (label, dotColor, icon) = when (status) {
        BtMouseConnectionStatus.CONNECTED -> Triple("LIVE", StudioSage, Icons.Default.BluetoothConnected)
        BtMouseConnectionStatus.CONNECTING -> Triple("LINKING", Color(0xFFF59E0B), Icons.Default.BluetoothSearching)
        BtMouseConnectionStatus.READY -> Triple("READY", MaterialTheme.colorScheme.primary, Icons.Default.Bluetooth)
        BtMouseConnectionStatus.BLUETOOTH_OFF,
        BtMouseConnectionStatus.UNSUPPORTED,
        BtMouseConnectionStatus.ERROR -> Triple("OFF", MaterialTheme.colorScheme.error, Icons.Default.BluetoothDisabled)
        BtMouseConnectionStatus.PERMISSION_REQUIRED -> Triple("ALLOW", Color(0xFFF59E0B), Icons.Default.Bluetooth)
        BtMouseConnectionStatus.INITIALIZING -> Triple("WAIT", MaterialTheme.colorScheme.onSurfaceVariant, Icons.Default.BluetoothSearching)
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = dotColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("bt_mouse_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = dotColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = dotColor
            )
        }
    }
}

@Composable
private fun BtModeSwitcher(
    selected: BtMouseMode,
    deviceCount: Int,
    isConnected: Boolean,
    onSelect: (BtMouseMode) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ModeTabButton(
                label = "Pad",
                icon = Icons.Default.Mouse,
                selected = selected == BtMouseMode.TRACKPAD,
                onClick = { onSelect(BtMouseMode.TRACKPAD) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bt_mode_trackpad")
            )
            ModeTabButton(
                label = "Air",
                icon = Icons.Default.ScreenRotation,
                selected = selected == BtMouseMode.AIR,
                onClick = { onSelect(BtMouseMode.AIR) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bt_mode_air")
            )
            ModeTabButton(
                label = "Remote",
                icon = Icons.Default.Slideshow,
                selected = selected == BtMouseMode.REMOTE,
                onClick = { onSelect(BtMouseMode.REMOTE) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bt_mode_remote")
            )
            ModeTabButton(
                label = if (isConnected) "Paired" else "Pair ($deviceCount)",
                icon = Icons.Default.Devices,
                selected = selected == BtMouseMode.DEVICES,
                onClick = { onSelect(BtMouseMode.DEVICES) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bt_mode_devices")
            )
        }
    }
}

@Composable
private fun ModeTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        label = "bt_mode_bg"
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ConnectionBanner(
    hwState: BtMouseHardwareState,
    onGrantPermission: () -> Unit,
    onTurnOnBluetooth: () -> Unit,
    onOpenDevices: () -> Unit,
    onQuickConnect: (String) -> Unit,
) {
    val quickTarget = hwState.pairedDevices.firstOrNull { it.isLikelyHost }
        ?: hwState.pairedDevices.firstOrNull()

    val (text, ctaLabel, onCta) = when (hwState.status) {
        BtMouseConnectionStatus.PERMISSION_REQUIRED -> Triple(
            "Allow Nearby Devices permission to control your tablet via Bluetooth.",
            stringResource(R.string.bt_mouse_grant_permission),
            onGrantPermission
        )
        BtMouseConnectionStatus.BLUETOOTH_OFF -> Triple(
            "Bluetooth is turned off. Enable Bluetooth to pair your tablet.",
            stringResource(R.string.bt_mouse_turn_on),
            onTurnOnBluetooth
        )
        BtMouseConnectionStatus.UNSUPPORTED -> Triple(
            hwState.lastError ?: "Bluetooth HID mouse mode needs Android 9+.",
            "Settings",
            onOpenDevices
        )
        BtMouseConnectionStatus.CONNECTING -> Triple(
            "Connecting to ${hwState.connectedDeviceName ?: "tablet"}…",
            "Devices",
            onOpenDevices
        )
        else -> {
            if (quickTarget != null) {
                Triple(
                    "Tap to connect: ${quickTarget.name}",
                    "Connect",
                    { onQuickConnect(quickTarget.address) }
                )
            } else {
                Triple(
                    "Pair your tablet via Bluetooth once — no app needed on the tablet.",
                    "Pair Tab",
                    onOpenDevices
                )
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Bluetooth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Button(
                onClick = onCta,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("bt_banner_cta")
            ) {
                Text(ctaLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TrackpadWorkspace(
    isConnected: Boolean,
    isDragLocked: Boolean,
    prefs: BtMousePreferences,
    onMove: (Float, Float) -> Unit,
    onScroll: (Float) -> Unit,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    onLeftDown: () -> Unit,
    onLeftUp: () -> Unit,
    onRightDown: () -> Unit,
    onRightUp: () -> Unit,
    onMiddleClick: () -> Unit,
    onToggleDragLock: () -> Unit,
    onBackKey: () -> Unit,
    onHomeKey: () -> Unit,
    onVolDown: () -> Unit,
    onPlayPause: () -> Unit,
    onVolUp: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    var fingerPos by remember { mutableStateOf<Offset?>(null) }
    var activePointerCount by remember { mutableStateOf(0) }
    var scrollOffsetPx by remember { mutableFloatStateOf(0f) }

    val borderGlow by animateColorAsState(
        targetValue = when {
            isDragLocked -> Color(0xFFF59E0B)
            isConnected -> StudioSage.copy(alpha = 0.72f)
            else -> Color(0xFF334155)
        },
        label = "pad_border_glow"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Trackpad + right-edge scroll strip
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Precision Obsidian Trackpad Surface
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF0F172A),
                border = BorderStroke(1.5.dp, borderGlow),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(26.dp))
                    .testTag("bt_trackpad_surface")
                    .pointerInput(prefs.tapToClick) {
                        var lastTapTime = 0L
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val gestureStart = System.currentTimeMillis()
                            var maxPointers = 1
                            var totalMove = 0f
                            var prevCenter = down.position
                            var twoFingerPrevY: Float? = null

                            val isDoubleTapHold = prefs.tapToClick && (gestureStart - lastTapTime) < 260L
                            var dragEngaged = false

                            fingerPos = down.position
                            activePointerCount = 1

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break

                                activePointerCount = pressed.size
                                if (pressed.size > maxPointers) maxPointers = pressed.size

                                if (pressed.size == 1) {
                                    twoFingerPrevY = null
                                    val p = pressed[0]
                                    val dx = p.position.x - prevCenter.x
                                    val dy = p.position.y - prevCenter.y
                                    if (abs(dx) > 0.2f || abs(dy) > 0.2f) {
                                        if (isDoubleTapHold && !dragEngaged && totalMove > 4f) {
                                            dragEngaged = true
                                            onLeftDown()
                                        }
                                        totalMove += kotlin.math.hypot(dx, dy)
                                        onMove(dx, dy)
                                    }
                                    prevCenter = p.position
                                    fingerPos = p.position
                                    p.consume()
                                } else {
                                    val avgX = pressed.map { it.position.x }.average().toFloat()
                                    val avgY = pressed.map { it.position.y }.average().toFloat()
                                    fingerPos = Offset(avgX, avgY)
                                    val lastY = twoFingerPrevY
                                    if (lastY != null) {
                                        val dy = avgY - lastY
                                        totalMove += abs(dy)
                                        if (abs(dy) > 0.5f) {
                                            scrollOffsetPx = (scrollOffsetPx + dy) % 36f
                                            onScroll(dy)
                                        }
                                    }
                                    twoFingerPrevY = avgY
                                    pressed.forEach { it.consume() }
                                }
                            }

                            if (dragEngaged) {
                                onLeftUp()
                            } else if (prefs.tapToClick && totalMove < 14f) {
                                val elapsed = System.currentTimeMillis() - gestureStart
                                if (elapsed < 260L) {
                                    if (maxPointers >= 2) {
                                        onRightClick()
                                        lastTapTime = 0L
                                    } else {
                                        onLeftClick()
                                        lastTapTime = System.currentTimeMillis()
                                    }
                                }
                            }

                            fingerPos = null
                            activePointerCount = 0
                        }
                    }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Subtle obsidian radial vignette
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF1E293B), Color(0xFF0B1120)),
                                center = center,
                                radius = size.maxDimension * 0.78f
                            )
                        )

                        // Architectural precision dot grid
                        val step = 28.dp.toPx()
                        val dotColor = if (isConnected) Color(0xFF38BDF8).copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)
                        var gx = step * 0.75f
                        while (gx < size.width - step * 0.25f) {
                            var gy = step * 0.75f
                            while (gy < size.height - step * 0.25f) {
                                drawCircle(color = dotColor, radius = 1.6.dp.toPx(), center = Offset(gx, gy))
                                gy += step
                            }
                            gx += step
                        }

                        // Subtle center crosshair accent
                        val chColor = if (isConnected) StudioSage.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f)
                        drawLine(
                            color = chColor,
                            start = Offset(center.x - 16.dp.toPx(), center.y),
                            end = Offset(center.x + 16.dp.toPx(), center.y),
                            strokeWidth = 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = chColor,
                            start = Offset(center.x, center.y - 16.dp.toPx()),
                            end = Offset(center.x, center.y + 16.dp.toPx()),
                            strokeWidth = 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )

                        // Active finger ripple
                        fingerPos?.let { pos ->
                            val glowColor = if (activePointerCount >= 2) Color(0xFF38BDF8) else if (isDragLocked) Color(0xFFF59E0B) else StudioSage
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(glowColor.copy(alpha = 0.45f), Color.Transparent),
                                    center = pos,
                                    radius = 56.dp.toPx()
                                ),
                                radius = 56.dp.toPx(),
                                center = pos
                            )
                            drawCircle(
                                color = glowColor,
                                radius = if (activePointerCount >= 2) 13.dp.toPx() else 9.dp.toPx(),
                                center = pos
                            )
                        }
                    }

                    // Minimal corner hints inside pad
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (isDragLocked) {
                            Text(
                                text = "DRAG LOCK ACTIVE — TAP DRAG TO RELEASE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFBBF24)
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.TouchApp,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.42f),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isConnected) "Swipe • Tap=Click • 2-Finger=Scroll/Right" else "Connect tablet above to move cursor",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.5f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Dedicated 1-finger vertical Scroll Strip (52.dp wide >= 48.dp touch target)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF1E293B),
                border = BorderStroke(1.dp, if (isConnected) Color(0xFF38BDF8).copy(alpha = 0.45f) else Color(0xFF334155)),
                modifier = Modifier
                    .width(52.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(22.dp))
                    .testTag("bt_scroll_strip")
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            scrollOffsetPx = (scrollOffsetPx + dragAmount) % 28f
                            onScroll(dragAmount)
                        }
                    }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val gap = 18.dp.toPx()
                        val startY = ((scrollOffsetPx % gap) + gap) % gap
                        var y = startY
                        while (y < size.height - 8.dp.toPx()) {
                            drawLine(
                                color = if (isConnected) Color(0xFF38BDF8).copy(alpha = 0.42f) else Color.White.copy(alpha = 0.22f),
                                start = Offset(14.dp.toPx(), y),
                                end = Offset(size.width - 14.dp.toPx(), y),
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            y += gap
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = "Scroll up",
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 10.dp)
                            .size(18.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Scroll down",
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                            .size(18.dp)
                    )
                }
            }
        }

        // Tactile physical mouse buttons row: Left | Drag Lock | Mid | Right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HoldableMouseButton(
                label = stringResource(R.string.bt_mouse_left_click),
                subLabel = "HOLD",
                isActive = false,
                activeColor = MaterialTheme.colorScheme.primary,
                onDown = onLeftDown,
                onUp = onLeftUp,
                modifier = Modifier
                    .weight(1.35f)
                    .fillMaxHeight()
                    .testTag("bt_mouse_left_button")
            )
            Surface(
                onClick = onToggleDragLock,
                shape = RoundedCornerShape(18.dp),
                color = if (isDragLocked) Color(0xFFF59E0B).copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                    width = if (isDragLocked) 1.5.dp else 1.dp,
                    color = if (isDragLocked) Color(0xFFF59E0B) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                ),
                modifier = Modifier
                    .weight(0.75f)
                    .fillMaxHeight()
                    .testTag("bt_mouse_drag_lock_button")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (isDragLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = "Toggle Drag Lock",
                        tint = if (isDragLocked) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.bt_mouse_drag_lock),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isDragLocked) Color(0xFFD97706) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                onClick = onMiddleClick,
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier
                    .weight(0.65f)
                    .fillMaxHeight()
                    .testTag("bt_mouse_middle_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.bt_mouse_middle_click),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HoldableMouseButton(
                label = stringResource(R.string.bt_mouse_right_click),
                subLabel = "MENU",
                isActive = false,
                activeColor = MaterialTheme.colorScheme.secondary,
                onDown = onRightDown,
                onUp = onRightUp,
                modifier = Modifier
                    .weight(1.2f)
                    .fillMaxHeight()
                    .testTag("bt_mouse_right_button")
            )
        }

        // Compact scrollable tablet quick-actions bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickRemoteChip("Back", Icons.AutoMirrored.Filled.ArrowBack, onBackKey)
            QuickRemoteChip("Home", Icons.Default.Home, onHomeKey)
            QuickRemoteChip("Prev", Icons.AutoMirrored.Filled.KeyboardArrowLeft, onPrev)
            QuickRemoteChip("Play", Icons.Default.PlayArrow, onPlayPause)
            QuickRemoteChip("Next", Icons.AutoMirrored.Filled.KeyboardArrowRight, onNext)
            QuickRemoteChip("Vol −", Icons.AutoMirrored.Filled.VolumeDown, onVolDown)
            QuickRemoteChip("Vol +", Icons.AutoMirrored.Filled.VolumeUp, onVolUp)
        }
    }
}

@Composable
private fun HoldableMouseButton(
    label: String,
    subLabel: String,
    isActive: Boolean,
    activeColor: Color,
    onDown: () -> Unit,
    onUp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(targetValue = if (pressed) 0.96f else 1f, label = "mouse_btn_scale")
    val bg by animateColorAsState(
        targetValue = if (pressed || isActive) activeColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
        label = "mouse_btn_bg"
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = BorderStroke(
            width = if (pressed || isActive) 1.5.dp else 1.dp,
            color = if (pressed || isActive) activeColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        ),
        shadowElevation = if (pressed) 0.dp else 2.dp,
        modifier = modifier
            .scale(scale)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onDown()
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
                    pressed = false
                    onUp()
                }
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = if (pressed || isActive) activeColor else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickRemoteChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun RemoteControlWorkspace(
    isConnected: Boolean,
    onLeftClick: () -> Unit,
    onRightClick: () -> Unit,
    onScrollUp: () -> Unit,
    onScrollDown: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onPlayPause: () -> Unit,
    onVolDown: () -> Unit,
    onVolUp: () -> Unit,
    onBackKey: () -> Unit,
    onHomeKey: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Big Scroll / Slide Advance buttons ideal for PDF reading & classes on tablet
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BigRemoteTile(
                title = "Scroll Up",
                subtitle = "Page / Feed Up",
                icon = Icons.Default.KeyboardArrowUp,
                containerColor = MaterialTheme.colorScheme.surface,
                onClick = onScrollUp,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            BigRemoteTile(
                title = "Scroll Down",
                subtitle = "Page / Feed Down",
                icon = Icons.Default.KeyboardArrowDown,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                onClick = onScrollDown,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BigRemoteTile(
                title = "Left Click",
                subtitle = if (isConnected) "Primary Tap" else "Not connected",
                icon = Icons.Default.TouchApp,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = onLeftClick,
                modifier = Modifier.weight(1.3f).fillMaxHeight()
            )
            BigRemoteTile(
                title = "Right Click",
                subtitle = "Context Menu",
                icon = Icons.Default.Mouse,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                onClick = onRightClick,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BigRemoteTile("Prev", "Media/Slide", Icons.AutoMirrored.Filled.KeyboardArrowLeft, MaterialTheme.colorScheme.surface, onPrev, Modifier.weight(1f).fillMaxHeight())
            BigRemoteTile("Play", "Pause", Icons.Default.PlayArrow, MaterialTheme.colorScheme.surface, onPlayPause, Modifier.weight(1f).fillMaxHeight())
            BigRemoteTile("Next", "Media/Slide", Icons.AutoMirrored.Filled.KeyboardArrowRight, MaterialTheme.colorScheme.surface, onNext, Modifier.weight(1f).fillMaxHeight())
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickRemoteTile("Back", Icons.AutoMirrored.Filled.ArrowBack, onBackKey, Modifier.weight(1f))
            QuickRemoteTile("Home", Icons.Default.Home, onHomeKey, Modifier.weight(1f))
            QuickRemoteTile("Vol −", Icons.AutoMirrored.Filled.VolumeDown, onVolDown, Modifier.weight(1f))
            QuickRemoteTile("Vol +", Icons.AutoMirrored.Filled.VolumeUp, onVolUp, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BigRemoteTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = contentColor, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(4.dp))
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = contentColor)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickRemoteTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DevicesAndSettingsWorkspace(
    hwState: BtMouseHardwareState,
    fpStatus: FingerprintGestureStatus,
    prefs: BtMousePreferences,
    onGrantPermission: () -> Unit,
    onTurnOnBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onOpenBtSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onRefresh: () -> Unit,
    onConnect: (String) -> Unit,
    onDisconnect: () -> Unit,
    onCursorSensChange: (Float) -> Unit,
    onScrollSensChange: (Float) -> Unit,
    onNaturalScrollChange: (Boolean) -> Unit,
    onTapToClickChange: (Boolean) -> Unit,
    onAccelChange: (Boolean) -> Unit,
    onHapticChange: (Boolean) -> Unit,
    onVolumeScrollChange: (Boolean) -> Unit,
    onBlackoutScrollOnlyChange: (Boolean) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 18.dp)
    ) {
        // Quick 3-step pairing card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pair with Tablet (Bluetooth Only)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "1. Turn on Bluetooth on both phone & tablet.\n2. Tap 'Make Phone Visible' below.\n3. On your tablet, open Bluetooth → select \"Atelier BT Mouse\" (or your phone name) and pair.\n4. Tap the tablet below to connect — no app needed on the tablet!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (hwState.status) {
                            BtMouseConnectionStatus.PERMISSION_REQUIRED -> Button(
                                onClick = onGrantPermission,
                                modifier = Modifier.weight(1f).testTag("bt_grant_perm_btn")
                            ) {
                                Text(stringResource(R.string.bt_mouse_grant_permission))
                            }
                            BtMouseConnectionStatus.BLUETOOTH_OFF -> Button(
                                onClick = onTurnOnBluetooth,
                                modifier = Modifier.weight(1f).testTag("bt_turn_on_btn")
                            ) {
                                Text(stringResource(R.string.bt_mouse_turn_on))
                            }
                            else -> Button(
                                onClick = onMakeDiscoverable,
                                modifier = Modifier.weight(1f).testTag("bt_discoverable_btn")
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Visible (5m)", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = onOpenBtSettings,
                            modifier = Modifier.weight(1f).testTag("bt_open_settings_btn")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("BT Settings", maxLines = 1)
                        }
                    }
                    if (!hwState.lastError.isNullOrBlank()) {
                        Text(
                            text = hwState.lastError,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (!hwState.statusNote.isNullOrBlank()) {
                        Text(
                            text = hwState.statusNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Paired devices list header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Paired Devices (${hwState.pairedDevices.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("bt_refresh_devices_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh paired devices")
                }
            }
        }

        if (hwState.pairedDevices.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.TabletAndroid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(30.dp)
                        )
                        Text(
                            text = "No paired devices found yet",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Tap 'Visible (5m)' or open Bluetooth Settings to pair your tablet first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(hwState.pairedDevices, key = { it.address }) { dev ->
                PairedDeviceRow(
                    device = dev,
                    onConnect = { onConnect(dev.address) },
                    onDisconnect = onDisconnect
                )
            }
        }

        // Trackpad tuning settings
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Trackpad & Mouse Tuning",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Cursor Speed", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("%.2fx".format(prefs.cursorSensitivity), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = prefs.cursorSensitivity,
                            onValueChange = onCursorSensChange,
                            valueRange = 0.6f..3.5f
                        )
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Scroll Speed", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            Text("%.2fx".format(prefs.scrollSensitivity), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(
                            value = prefs.scrollSensitivity,
                            onValueChange = onScrollSensChange,
                            valueRange = 0.4f..2.5f
                        )
                    }

                    ToggleSettingRow("Tap to Click", "1-finger tap left click, 2-finger tap right click", prefs.tapToClick, onTapToClickChange)
                    ToggleSettingRow("Natural Scrolling", "Drag down to pull content down", prefs.naturalScroll, onNaturalScrollChange)
                    ToggleSettingRow("Pointer Acceleration", "Faster glide on quick swipes", prefs.pointerAcceleration, onAccelChange)
                    ToggleSettingRow("Haptic Feedback", "Subtle click vibration on buttons", prefs.hapticFeedback, onHapticChange)
                    ToggleSettingRow("Volume Keys Scroll", "Press Volume Up / Down to scroll tablet (works in Blackout)", prefs.volumeKeysScroll, onVolumeScrollChange)
                    ToggleSettingRow("Blackout Scroll-Only", "In Blackout mode, swipe anywhere on black screen to scroll", prefs.blackoutScrollOnly, onBlackoutScrollOnlyChange)
                }
            }
        }

        // Optional Fingerprint Sensor Swipe Scroll Card (honest hardware check)
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = "Fingerprint scroll",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Fingerprint Sensor Scroll (Optional)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    val statusLine = when {
                        !fpStatus.isServiceEnabled -> "Not enabled • Enable 'Atelier BT Fingerprint Scroll' in Accessibility."
                        fpStatus.isHardwareAvailable == true -> "Active • Hardware supported! Swipe Up/Down to scroll, Left/Right for slides."
                        fpStatus.isHardwareAvailable == false -> "Enabled, but this phone's hardware/OEM doesn't expose fingerprint swipe gestures. Use Blackout Mode + Volume Keys Scroll instead."
                        else -> "Checking hardware support…"
                    }
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (fpStatus.isServiceEnabled && fpStatus.isHardwareAvailable == true) StudioSage else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!fpStatus.lastGestureLabel.isNullOrBlank()) {
                        Text(
                            text = "Last gesture: ${fpStatus.lastGestureLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = "Note: Android restricts screen-off fingerprint touches to phone unlock. For eyes-free scrolling, tap the Moon icon (Blackout Mode) and use Volume Up/Down or swipe the black screen.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                    OutlinedButton(
                        onClick = onOpenAccessibilitySettings,
                        modifier = Modifier.fillMaxWidth().testTag("bt_open_accessibility_btn")
                    ) {
                        Text(
                            if (fpStatus.isServiceEnabled) "Manage Accessibility Service" else "Open Accessibility Settings"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PairedDeviceRow(
    device: BtPairedDevice,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val icon = if (device.isLikelyHost) Icons.Default.TabletAndroid else Icons.Default.Headphones
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (device.isConnected) StudioSage.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (device.isConnected) 1.5.dp else 1.dp,
            color = if (device.isConnected) StudioSage else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (device.isConnected) onDisconnect() else onConnect() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (device.isConnected) StudioSage.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = device.category,
                    tint = if (device.isConnected) StudioSage else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (device.isConnected) "Connected as Mouse • ${device.category}" else "${device.category} • ${device.address}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (device.isConnected) StudioSage else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (device.isConnected) {
                OutlinedButton(
                    onClick = onDisconnect,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StudioSage),
                    border = BorderStroke(1.dp, StudioSage)
                ) {
                    Text("Disconnect", style = MaterialTheme.typography.labelMedium)
                }
            } else {
                Button(onClick = onConnect) {
                    Text("Connect", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
