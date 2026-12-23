package com.example.btmouse

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppQosSettings
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure native Bluetooth HID Device (API 28+) controller supporting:
 * - Report ID 1: Mouse (4 bytes: buttons[3b + 5b pad], dx[-127..127], dy[-127..127], wheel[-127..127])
 *   with automatic 3-byte Boot Protocol fallback when host selects BOOT_PROTOCOL.
 * - Report ID 2: Consumer Control (2 bytes LE 16-bit usage: Back, Home, Play/Pause, Vol+/-, Prev/Next).
 */
class BluetoothHidMouseController(private val appContext: Context) {

    companion object {
        const val REPORT_ID_MOUSE = 1
        const val REPORT_ID_CONSUMER = 2
        const val REPORT_ID_GAMEPAD = 3
        const val REPORT_ID_KEYBOARD = 4
        const val REPORT_ID_PURE_GAMEPAD = 1

        const val BUTTON_LEFT = 0x01
        const val BUTTON_RIGHT = 0x02
        const val BUTTON_MIDDLE = 0x04

        /**
         * Compliant USB HID Report Descriptor for:
         * - Mouse (Report ID 1, 4 bytes)
         * - Consumer Control (Report ID 2, 2 bytes 16-bit Usage)
         * - Gamepad (Report ID 3, 9 bytes: 16 buttons, 8-way Hat, LX/LY/RX/RY, LT/RT)
         * - Keyboard (Report ID 4, 8 bytes: modifiers, reserved, 6 keycodes)
         */
        val HID_REPORT_DESCRIPTOR: ByteArray = byteArrayOf(
            // ===== Mouse Collection (Report ID 1) =====
            0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
            0x09.toByte(), 0x02.toByte(),       // Usage (Mouse)
            0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
            0x85.toByte(), REPORT_ID_MOUSE.toByte(), // Report ID (1)
            0x09.toByte(), 0x01.toByte(),       //   Usage (Pointer)
            0xA1.toByte(), 0x00.toByte(),       //   Collection (Physical)
            // 3 buttons (Left, Right, Middle)
            0x05.toByte(), 0x09.toByte(),       //     Usage Page (Button)
            0x19.toByte(), 0x01.toByte(),       //     Usage Minimum (1)
            0x29.toByte(), 0x03.toByte(),       //     Usage Maximum (3)
            0x15.toByte(), 0x00.toByte(),       //     Logical Minimum (0)
            0x25.toByte(), 0x01.toByte(),       //     Logical Maximum (1)
            0x95.toByte(), 0x03.toByte(),       //     Report Count (3)
            0x75.toByte(), 0x01.toByte(),       //     Report Size (1)
            0x81.toByte(), 0x02.toByte(),       //     Input (Data, Variable, Absolute)
            // 5-bit padding
            0x95.toByte(), 0x01.toByte(),       //     Report Count (1)
            0x75.toByte(), 0x05.toByte(),       //     Report Size (5)
            0x81.toByte(), 0x03.toByte(),       //     Input (Constant)
            // Relative X, Y, Vertical Wheel
            0x05.toByte(), 0x01.toByte(),       //     Usage Page (Generic Desktop)
            0x09.toByte(), 0x30.toByte(),       //     Usage (X)
            0x09.toByte(), 0x31.toByte(),       //     Usage (Y)
            0x09.toByte(), 0x38.toByte(),       //     Usage (Wheel)
            0x15.toByte(), 0x81.toByte(),       //     Logical Minimum (-127)
            0x25.toByte(), 0x7F.toByte(),       //     Logical Maximum (127)
            0x75.toByte(), 0x08.toByte(),       //     Report Size (8)
            0x95.toByte(), 0x03.toByte(),       //     Report Count (3)
            0x81.toByte(), 0x06.toByte(),       //     Input (Data, Variable, Relative)
            0xC0.toByte(),                      //   End Collection (Physical)
            0xC0.toByte(),                      // End Collection (Application)

            // ===== Consumer Control Collection (Report ID 2) =====
            0x05.toByte(), 0x0C.toByte(),       // Usage Page (Consumer)
            0x09.toByte(), 0x01.toByte(),       // Usage (Consumer Control)
            0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
            0x85.toByte(), REPORT_ID_CONSUMER.toByte(), // Report ID (2)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x26.toByte(), 0xFF.toByte(), 0x03.toByte(), // Logical Maximum (0x03FF)
            0x19.toByte(), 0x00.toByte(),       //   Usage Minimum (0)
            0x2A.toByte(), 0xFF.toByte(), 0x03.toByte(), // Usage Maximum (0x03FF)
            0x75.toByte(), 0x10.toByte(),       //   Report Size (16)
            0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
            0x81.toByte(), 0x00.toByte(),       //   Input (Data, Array, Absolute)
            0xC0.toByte(),                      // End Collection

            // ===== Gamepad Collection (Report ID 3, 9 bytes) =====
            0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
            0x09.toByte(), 0x05.toByte(),       // Usage (Gamepad)
            0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
            0x85.toByte(), REPORT_ID_GAMEPAD.toByte(), // Report ID (3)
            // 16 Buttons (2 bytes)
            0x05.toByte(), 0x09.toByte(),       //   Usage Page (Button)
            0x19.toByte(), 0x01.toByte(),       //   Usage Minimum (1)
            0x29.toByte(), 0x10.toByte(),       //   Usage Maximum (16)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
            0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
            0x95.toByte(), 0x10.toByte(),       //   Report Count (16)
            0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)
            // 8-way Hat Switch (4 bits) + 4-bit padding (1 byte)
            0x05.toByte(), 0x01.toByte(),       //   Usage Page (Generic Desktop)
            0x09.toByte(), 0x39.toByte(),       //   Usage (Hat switch)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x25.toByte(), 0x07.toByte(),       //   Logical Maximum (7)
            0x35.toByte(), 0x00.toByte(),       //   Physical Minimum (0)
            0x46.toByte(), 0x3B.toByte(), 0x01.toByte(), // Physical Maximum (315)
            0x65.toByte(), 0x14.toByte(),       //   Unit (English Rotation: Degrees)
            0x75.toByte(), 0x04.toByte(),       //   Report Size (4)
            0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
            0x81.toByte(), 0x42.toByte(),       //   Input (Data, Variable, Absolute, Null State)
            0x65.toByte(), 0x00.toByte(),       //   Unit (None)
            0x35.toByte(), 0x00.toByte(),       //   Physical Minimum (0) - reset global state!
            0x45.toByte(), 0x00.toByte(),       //   Physical Maximum (0) - reset global state!
            0x75.toByte(), 0x04.toByte(),       //   Report Size (4)
            0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
            0x81.toByte(), 0x03.toByte(),       //   Input (Constant)
            // Analog Sticks X, Y, Z (RX), Rz (RY) (-127..127, 4 bytes)
            0x05.toByte(), 0x01.toByte(),       //   Usage Page (Generic Desktop)
            0x09.toByte(), 0x30.toByte(),       //   Usage (X)
            0x09.toByte(), 0x31.toByte(),       //   Usage (Y)
            0x09.toByte(), 0x32.toByte(),       //   Usage (Z)
            0x09.toByte(), 0x35.toByte(),       //   Usage (Rz)
            0x15.toByte(), 0x81.toByte(),       //   Logical Minimum (-127)
            0x25.toByte(), 0x7F.toByte(),       //   Logical Maximum (127)
            0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
            0x95.toByte(), 0x04.toByte(),       //   Report Count (4)
            0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)
            // Analog Triggers Brake (LT), Accelerator (RT) (0..255, 2 bytes)
            0x05.toByte(), 0x02.toByte(),       //   Usage Page (Simulation Controls)
            0x09.toByte(), 0xC5.toByte(),       //   Usage (Brake)
            0x09.toByte(), 0xC4.toByte(),       //   Usage (Accelerator)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x26.toByte(), 0xFF.toByte(), 0x00.toByte(), // Logical Maximum (255)
            0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
            0x95.toByte(), 0x02.toByte(),       //   Report Count (2)
            0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)
            0xC0.toByte(),                      // End Collection

            // ===== Keyboard Collection (Report ID 4, 8 bytes) =====
            0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
            0x09.toByte(), 0x06.toByte(),       // Usage (Keyboard)
            0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
            0x85.toByte(), REPORT_ID_KEYBOARD.toByte(), // Report ID (4)
            // 8 modifier bits
            0x05.toByte(), 0x07.toByte(),       //   Usage Page (Keyboard/Keypad)
            0x19.toByte(), 0xE0.toByte(),       //   Usage Minimum (Left Control)
            0x29.toByte(), 0xE7.toByte(),       //   Usage Maximum (Right GUI)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
            0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
            0x95.toByte(), 0x08.toByte(),       //   Report Count (8)
            0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)
            // 1 reserved byte
            0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
            0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
            0x81.toByte(), 0x03.toByte(),       //   Input (Constant)
            // 6 simultaneous keycode bytes
            0x95.toByte(), 0x06.toByte(),       //   Report Count (6)
            0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x26.toByte(), 0xFF.toByte(), 0x00.toByte(), // Logical Maximum (255)
            0x05.toByte(), 0x07.toByte(),       //   Usage Page (Keyboard/Keypad)
            0x19.toByte(), 0x00.toByte(),       //   Usage Minimum (0)
            0x2A.toByte(), 0xFF.toByte(), 0x00.toByte(), // Usage Maximum (255)
            0x81.toByte(), 0x00.toByte(),       //   Input (Data, Array, Absolute)
            0xC0.toByte(),                      // End Collection
        )

        /**
         * Standalone Pure Gamepad HID Report Descriptor (Report ID 1, 9 bytes).
         * Advertised with SUBCLASS2_GAMEPAD and no Mouse/Keyboard collections so Android
         * tablets, iPads, Windows, and racing games detect it strictly as a Gamepad.
         * Uses unsigned 0..255 axes centered at 128 for maximum compatibility.
         */
        val PURE_GAMEPAD_DESCRIPTOR: ByteArray = byteArrayOf(
            0x05.toByte(), 0x01.toByte(),       // Usage Page (Generic Desktop)
            0x09.toByte(), 0x05.toByte(),       // Usage (Gamepad)
            0xA1.toByte(), 0x01.toByte(),       // Collection (Application)
            0x85.toByte(), REPORT_ID_PURE_GAMEPAD.toByte(), // Report ID (1)
            // 16 Buttons (2 bytes)
            0x05.toByte(), 0x09.toByte(),       //   Usage Page (Button)
            0x19.toByte(), 0x01.toByte(),       //   Usage Minimum (1)
            0x29.toByte(), 0x10.toByte(),       //   Usage Maximum (16)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x25.toByte(), 0x01.toByte(),       //   Logical Maximum (1)
            0x75.toByte(), 0x01.toByte(),       //   Report Size (1)
            0x95.toByte(), 0x10.toByte(),       //   Report Count (16)
            0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)
            // 8-way Hat Switch (4 bits) + 4-bit padding (1 byte)
            0x05.toByte(), 0x01.toByte(),       //   Usage Page (Generic Desktop)
            0x09.toByte(), 0x39.toByte(),       //   Usage (Hat switch)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x25.toByte(), 0x07.toByte(),       //   Logical Maximum (7)
            0x35.toByte(), 0x00.toByte(),       //   Physical Minimum (0)
            0x46.toByte(), 0x3B.toByte(), 0x01.toByte(), // Physical Maximum (315)
            0x65.toByte(), 0x14.toByte(),       //   Unit (English Rotation: Degrees)
            0x75.toByte(), 0x04.toByte(),       //   Report Size (4)
            0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
            0x81.toByte(), 0x42.toByte(),       //   Input (Data, Variable, Absolute, Null State)
            0x65.toByte(), 0x00.toByte(),       //   Unit (None)
            0x35.toByte(), 0x00.toByte(),       //   Physical Minimum (0)
            0x45.toByte(), 0x00.toByte(),       //   Physical Maximum (0)
            0x75.toByte(), 0x04.toByte(),       //   Report Size (4)
            0x95.toByte(), 0x01.toByte(),       //   Report Count (1)
            0x81.toByte(), 0x03.toByte(),       //   Input (Constant)
            // Analog Sticks X, Y, Z (RX), Rz (RY) (0..255 centered at 128, 4 bytes)
            0x05.toByte(), 0x01.toByte(),       //   Usage Page (Generic Desktop)
            0x09.toByte(), 0x30.toByte(),       //   Usage (X)
            0x09.toByte(), 0x31.toByte(),       //   Usage (Y)
            0x09.toByte(), 0x32.toByte(),       //   Usage (Z)
            0x09.toByte(), 0x35.toByte(),       //   Usage (Rz)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x26.toByte(), 0xFF.toByte(), 0x00.toByte(), // Logical Maximum (255)
            0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
            0x95.toByte(), 0x04.toByte(),       //   Report Count (4)
            0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)
            // Analog Triggers Brake (LT), Accelerator (RT) (0..255, 2 bytes)
            0x05.toByte(), 0x02.toByte(),       //   Usage Page (Simulation Controls)
            0x09.toByte(), 0xC5.toByte(),       //   Usage (Brake)
            0x09.toByte(), 0xC4.toByte(),       //   Usage (Accelerator)
            0x15.toByte(), 0x00.toByte(),       //   Logical Minimum (0)
            0x26.toByte(), 0xFF.toByte(), 0x00.toByte(), // Logical Maximum (255)
            0x75.toByte(), 0x08.toByte(),       //   Report Size (8)
            0x95.toByte(), 0x02.toByte(),       //   Report Count (2)
            0x81.toByte(), 0x02.toByte(),       //   Input (Data, Variable, Absolute)
            0xC0.toByte(),                      // End Collection
        )

        fun requiredRuntimePermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                )
            } else {
                emptyArray()
            }
        }
    }

    private val bluetoothManager =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _connectionState = MutableStateFlow<HidConnectionState>(HidConnectionState.Initializing)
    val connectionState: StateFlow<HidConnectionState> = _connectionState.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<PairedBtDevice>>(emptyList())
    val pairedDevices: StateFlow<List<PairedBtDevice>> = _pairedDevices.asStateFlow()

    private val _pressedButtons = MutableStateFlow(0)
    val pressedButtons: StateFlow<Int> = _pressedButtons.asStateFlow()

    private val _hidTxStatus = MutableStateFlow("Idle • Waiting for connection")
    val hidTxStatus: StateFlow<String> = _hidTxStatus.asStateFlow()

    private var txCount = 0L
    private var lastKeyboardPayload: ByteArray = ByteArray(8)

    private var hidDevice: BluetoothHidDevice? = null
    private var activeHost: BluetoothDevice? = null
    private var connectingAddress: String? = null
    private var isAppRegistered = false
    private var isReceiverRegistered = false
    private var currentProtocolMode: Byte = BluetoothHidDevice.PROTOCOL_REPORT_MODE
    private var profileMode: HidProfileMode = HidProfileMode.COMBO
    private var pendingReregister = false
    private val reregisterFallbackRunnable = Runnable {
        if (pendingReregister) {
            pendingReregister = false
            val proxy = hidDevice ?: return@Runnable
            registerHidApp(proxy)
        }
    }

    // Sub-pixel remainders for ultra-smooth low-speed precision
    private var remX = 0f
    private var remY = 0f
    private var remScroll = 0f

    private val lock = Any()

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    when (state) {
                        BluetoothAdapter.STATE_ON -> refreshStatusAndInit()
                        BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                            synchronized(lock) {
                                activeHost = null
                                connectingAddress = null
                                isAppRegistered = false
                                hidDevice = null
                            }
                            _pressedButtons.value = 0
                            lastKeyboardPayload = ByteArray(8)
                            _pairedDevices.value = emptyList()
                            _connectionState.value = HidConnectionState.BluetoothOff
                            _hidTxStatus.value = "NOT CONNECTED (Bluetooth Off)"
                        }
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    refreshPairedDevices()
                }
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
            val deviceProxy = proxy as? BluetoothHidDevice ?: run {
                _connectionState.value = HidConnectionState.Unsupported
                return
            }
            hidDevice = deviceProxy
            registerHidApp(deviceProxy)
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            synchronized(lock) {
                hidDevice = null
                activeHost = null
                connectingAddress = null
                isAppRegistered = false
            }
            _pressedButtons.value = 0
            refreshStatusAndInit()
        }
    }

    @SuppressLint("MissingPermission")
    private val hidCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                mainHandler.post {
                    synchronized(lock) {
                        isAppRegistered = registered
                    }
                    if (registered) {
                        if (pluggedDevice != null && activeHost == null) {
                            refreshPairedDevices()
                        }
                        if (activeHost != null) {
                            _connectionState.value = HidConnectionState.Connected(
                                deviceName = safeDeviceName(activeHost),
                                address = activeHost?.address.orEmpty()
                            )
                        } else {
                            _connectionState.value = HidConnectionState.Ready(registered = true)
                        }
                        refreshPairedDevices()
                    } else {
                        activeHost = null
                        connectingAddress = null
                        _pressedButtons.value = 0
                        lastKeyboardPayload = ByteArray(8)
                        if (pendingReregister) {
                            mainHandler.removeCallbacks(reregisterFallbackRunnable)
                            pendingReregister = false
                            val proxy = hidDevice
                            if (proxy != null && bluetoothAdapter?.isEnabled == true) {
                                registerHidApp(proxy)
                                return@post
                            }
                        }
                        if (bluetoothAdapter?.isEnabled == true) {
                            _connectionState.value = HidConnectionState.Ready(registered = false)
                        } else {
                            _connectionState.value = HidConnectionState.BluetoothOff
                        }
                    }
                }
            }

            override fun onConnectionStateChanged(device: BluetoothDevice, state: Int) {
                mainHandler.post {
                    val name = safeDeviceName(device)
                    val addr = device.address.orEmpty()
                    when (state) {
                        BluetoothProfile.STATE_CONNECTED -> {
                            synchronized(lock) {
                                activeHost = device
                                connectingAddress = null
                                remX = 0f
                                remY = 0f
                                remScroll = 0f
                            }
                            _connectionState.value = HidConnectionState.Connected(name, addr)
                        }
                        BluetoothProfile.STATE_CONNECTING -> {
                            synchronized(lock) {
                                connectingAddress = addr
                            }
                            _connectionState.value = HidConnectionState.Connecting(name, addr)
                        }
                        BluetoothProfile.STATE_DISCONNECTED, BluetoothProfile.STATE_DISCONNECTING -> {
                            synchronized(lock) {
                                if (activeHost?.address == addr) {
                                    activeHost = null
                                }
                                if (connectingAddress == addr) {
                                    connectingAddress = null
                                }
                            }
                            _pressedButtons.value = 0
                            lastKeyboardPayload = ByteArray(8)
                            _hidTxStatus.value = "NOT CONNECTED (Pair tab)"
                            _connectionState.value = if (isAppRegistered) {
                                HidConnectionState.Ready(registered = true)
                            } else {
                                HidConnectionState.Initializing
                            }
                        }
                    }
                    refreshPairedDevices()
                }
            }

            override fun onGetReport(device: BluetoothDevice, type: Byte, id: Byte, bufferSize: Int) {
                val proxy = hidDevice ?: return
                if (!hasConnectPermission()) return
                if (profileMode == HidProfileMode.PURE_GAMEPAD) {
                    if (id.toInt() == REPORT_ID_PURE_GAMEPAD) {
                        val neutral = byteArrayOf(0, 0, GamepadHat.NEUTRAL.toByte(), 128.toByte(), 128.toByte(), 128.toByte(), 128.toByte(), 0, 0)
                        runCatching { proxy.replyReport(device, type, id, neutral) }
                    } else {
                        runCatching { proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID) }
                    }
                    return
                }
                when (id.toInt()) {
                    REPORT_ID_MOUSE -> {
                        val buttons = _pressedButtons.value.toByte()
                        val payload = if (currentProtocolMode == BluetoothHidDevice.PROTOCOL_BOOT_MODE) {
                            byteArrayOf(buttons, 0, 0)
                        } else {
                            byteArrayOf(buttons, 0, 0, 0)
                        }
                        runCatching { proxy.replyReport(device, type, id, payload) }
                    }
                    REPORT_ID_CONSUMER -> {
                        runCatching { proxy.replyReport(device, type, id, byteArrayOf(0, 0)) }
                    }
                    REPORT_ID_GAMEPAD -> {
                        val neutral = byteArrayOf(0, 0, GamepadHat.NEUTRAL.toByte(), 0, 0, 0, 0, 0, 0)
                        runCatching { proxy.replyReport(device, type, id, neutral) }
                    }
                    REPORT_ID_KEYBOARD -> {
                        runCatching { proxy.replyReport(device, type, id, ByteArray(8)) }
                    }
                    else -> {
                        runCatching {
                            proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                        }
                    }
                }
            }

            override fun onSetReport(device: BluetoothDevice, type: Byte, id: Byte, data: ByteArray?) {
                val proxy = hidDevice ?: return
                if (!hasConnectPermission()) return
                runCatching {
                    proxy.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
                }
            }

            override fun onSetProtocol(device: BluetoothDevice, protocol: Byte) {
                currentProtocolMode = protocol
            }
        }
    } else null

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasAdvertisePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_ADVERTISE
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasAllRequiredPermissions(): Boolean = hasConnectPermission() && hasAdvertisePermission()

    fun start(initialMode: HidProfileMode = HidProfileMode.COMBO) {
        profileMode = initialMode
        registerReceiverIfNeeded()
        refreshStatusAndInit()
    }

    @SuppressLint("MissingPermission")
    fun setProfileMode(mode: HidProfileMode) {
        if (profileMode == mode) return
        profileMode = mode
        lastKeyboardPayload = ByteArray(8)
        _pressedButtons.value = 0
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val proxy = hidDevice ?: run {
            _hidTxStatus.value = "Mode: ${mode.label} (Ready)"
            return
        }
        if (!hasConnectPermission() || bluetoothAdapter?.isEnabled != true) {
            _hidTxStatus.value = "Mode: ${mode.label} (Unpair & re-pair)"
            return
        }
        _hidTxStatus.value = "Switched to ${mode.label} • Unpair & re-pair once"
        mainHandler.removeCallbacks(reregisterFallbackRunnable)
        pendingReregister = true
        val unregistered = runCatching { proxy.unregisterApp() }.getOrDefault(false)
        if (!unregistered) {
            pendingReregister = false
            registerHidApp(proxy)
        } else {
            mainHandler.postDelayed(reregisterFallbackRunnable, 550L)
        }
    }

    private fun registerReceiverIfNeeded() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            appContext.registerReceiver(stateReceiver, filter)
        }
        isReceiverRegistered = true
    }

    @SuppressLint("MissingPermission")
    fun refreshStatusAndInit() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _connectionState.value = HidConnectionState.Unsupported
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _connectionState.value = HidConnectionState.Unsupported
            return
        }
        if (!hasAllRequiredPermissions()) {
            _connectionState.value = HidConnectionState.PermissionRequired
            return
        }
        if (!adapter.isEnabled) {
            _pairedDevices.value = emptyList()
            _connectionState.value = HidConnectionState.BluetoothOff
            return
        }
        refreshPairedDevices()
        val existingProxy = hidDevice
        if (existingProxy != null) {
            if (!isAppRegistered) {
                registerHidApp(existingProxy)
            } else if (activeHost != null) {
                _connectionState.value = HidConnectionState.Connected(
                    deviceName = safeDeviceName(activeHost),
                    address = activeHost?.address.orEmpty()
                )
            } else {
                _connectionState.value = HidConnectionState.Ready(registered = true)
            }
            return
        }
        _connectionState.value = HidConnectionState.Initializing
        val ok = runCatching {
            adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
        }.getOrDefault(false)
        if (!ok) {
            _connectionState.value = HidConnectionState.Unsupported
        }
    }

    @SuppressLint("MissingPermission")
    private fun registerHidApp(proxy: BluetoothHidDevice) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (!hasConnectPermission()) {
            _connectionState.value = HidConnectionState.PermissionRequired
            return
        }
        val isPureGamepad = profileMode == HidProfileMode.PURE_GAMEPAD
        val sdp = if (isPureGamepad) {
            BluetoothHidDeviceAppSdpSettings(
                "BT Mouse Pro Gamepad",
                "Wireless Bluetooth HID Gamepad & Steering",
                "BT Mouse Pro",
                BluetoothHidDevice.SUBCLASS2_GAMEPAD,
                PURE_GAMEPAD_DESCRIPTOR
            )
        } else {
            BluetoothHidDeviceAppSdpSettings(
                "BT Mouse Pro",
                "Wireless HID Mouse, Gamepad, Keyboard & Remote",
                "BT Mouse Pro",
                BluetoothHidDevice.SUBCLASS1_COMBO,
                HID_REPORT_DESCRIPTOR
            )
        }
        val qos = BluetoothHidDeviceAppQosSettings(
            BluetoothHidDeviceAppQosSettings.SERVICE_BEST_EFFORT,
            800,
            9,
            0,
            11250,
            BluetoothHidDeviceAppQosSettings.MAX
        )
        val cb = hidCallback ?: return
        val started = runCatching {
            proxy.registerApp(sdp, null, qos, executor, cb)
        }.getOrDefault(false)
        if (!started) {
            _connectionState.value = HidConnectionState.Error(
                "Could not register Bluetooth HID profile on this device."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        val adapter = bluetoothAdapter ?: run {
            _pairedDevices.value = emptyList()
            return
        }
        if (!hasConnectPermission() || !adapter.isEnabled) {
            _pairedDevices.value = emptyList()
            return
        }
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        val hostAddr = activeHost?.address
        val connAddr = connectingAddress
        _pairedDevices.value = bonded
            .map { device ->
                PairedBtDevice(
                    name = safeDeviceName(device),
                    address = device.address.orEmpty(),
                    category = classifyDevice(device),
                    isConnected = device.address == hostAddr,
                    isConnecting = device.address == connAddr && device.address != hostAddr,
                )
            }
            .sortedWith(
                compareByDescending<PairedBtDevice> { it.isConnected }
                    .thenByDescending { it.isConnecting }
                    .thenBy { it.name.lowercase() }
            )
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val proxy = hidDevice ?: return
        val adapter = bluetoothAdapter ?: return
        if (!hasConnectPermission() || !adapter.isEnabled) {
            refreshStatusAndInit()
            return
        }
        val target = runCatching { adapter.bondedDevices }.getOrNull()
            ?.firstOrNull { it.address == address } ?: return
        synchronized(lock) {
            connectingAddress = address
        }
        _connectionState.value = HidConnectionState.Connecting(safeDeviceName(target), address)
        refreshPairedDevices()
        runCatching {
            proxy.connect(target)
        }.onFailure {
            synchronized(lock) { connectingAddress = null }
            _connectionState.value = HidConnectionState.Error("Connection request failed.")
            refreshPairedDevices()
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnectDevice(address: String? = activeHost?.address) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val proxy = hidDevice ?: return
        val targetAddr = address ?: return
        if (!hasConnectPermission()) return
        releaseAllButtons()
        val target = runCatching { bluetoothAdapter?.bondedDevices }.getOrNull()
            ?.firstOrNull { it.address == targetAddr } ?: return
        runCatching { proxy.disconnect(target) }
    }

    fun moveAndScroll(dx: Float, dy: Float, scroll: Float) {
        var sendX = 0
        var sendY = 0
        var sendS = 0
        synchronized(lock) {
            remX += dx
            remY += dy
            remScroll += scroll
            sendX = remX.toInt()
            sendY = remY.toInt()
            sendS = remScroll.toInt()
            remX -= sendX
            remY -= sendY
            remScroll -= sendS
        }
        if (sendX == 0 && sendY == 0 && sendS == 0) return
        dispatchChunkedMouseReports(sendX, sendY, sendS, _pressedButtons.value)
    }

    fun sendScrollSteps(steps: Int) {
        if (steps == 0) return
        dispatchChunkedMouseReports(0, 0, steps, _pressedButtons.value)
    }

    fun sendRelativeMove(dx: Int, dy: Int) {
        if (dx == 0 && dy == 0) return
        dispatchChunkedMouseReports(dx, dy, 0, _pressedButtons.value)
    }

    fun setButtonPressed(mask: Int, pressed: Boolean) {
        val updated = if (pressed) {
            _pressedButtons.value or mask
        } else {
            _pressedButtons.value and mask.inv()
        }
        if (updated == _pressedButtons.value) return
        _pressedButtons.value = updated
        sendSingleMouseReport(updated, 0, 0, 0)
    }

    fun toggleButtonLock(mask: Int): Boolean {
        val isNowLocked = (_pressedButtons.value and mask) == 0
        setButtonPressed(mask, isNowLocked)
        return isNowLocked
    }

    fun clickButton(mask: Int) {
        val before = _pressedButtons.value
        val down = before or mask
        _pressedButtons.value = down
        sendSingleMouseReport(down, 0, 0, 0)
        mainHandler.postDelayed({
            val up = _pressedButtons.value and mask.inv()
            _pressedButtons.value = up
            sendSingleMouseReport(up, 0, 0, 0)
        }, 28L)
    }

    fun releaseAllButtons() {
        val hadAny = _pressedButtons.value != 0
        _pressedButtons.value = 0
        synchronized(lock) {
            remX = 0f
            remY = 0f
            remScroll = 0f
        }
        if (hadAny) {
            sendSingleMouseReport(0, 0, 0, 0)
        }
        sendGamepadReport(GamepadState())
        sendKeyboardKeys(emptySet())
    }

    @SuppressLint("MissingPermission")
    fun sendGamepadReport(state: GamepadState) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _hidTxStatus.value = "Unsupported (API < 28)"
            return
        }
        val proxy = hidDevice
        val host = activeHost
        if (proxy == null || host == null) {
            _hidTxStatus.value = "NOT CONNECTED (Pair tab)"
            return
        }
        if (!hasConnectPermission()) {
            _hidTxStatus.value = "Permission Missing"
            return
        }
        val isPure = profileMode == HidProfileMode.PURE_GAMEPAD
        val btnLo = (state.buttons and 0xFF).toByte()
        val btnHi = ((state.buttons shr 8) and 0xFF).toByte()
        val hat = state.hat.coerceIn(0, 8).toByte()
        val lxByte: Byte
        val lyByte: Byte
        val rxByte: Byte
        val ryByte: Byte
        val lxLabel: String
        if (isPure) {
            val lxU = ((state.leftX + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            val lyU = ((state.leftY + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            val rxU = ((state.rightX + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            val ryU = ((state.rightY + 1f) * 127.5f).roundToInt().coerceIn(0, 255)
            lxByte = lxU.toByte()
            lyByte = lyU.toByte()
            rxByte = rxU.toByte()
            ryByte = ryU.toByte()
            lxLabel = lxU.toString()
        } else {
            val lxS = (state.leftX * 127f).roundToInt().coerceIn(-127, 127)
            val lyS = (state.leftY * 127f).roundToInt().coerceIn(-127, 127)
            val rxS = (state.rightX * 127f).roundToInt().coerceIn(-127, 127)
            val ryS = (state.rightY * 127f).roundToInt().coerceIn(-127, 127)
            lxByte = lxS.toByte()
            lyByte = lyS.toByte()
            rxByte = rxS.toByte()
            ryByte = ryS.toByte()
            lxLabel = lxS.toString()
        }
        val lt = (state.leftTrigger * 255f).roundToInt().coerceIn(0, 255).toByte()
        val rt = (state.rightTrigger * 255f).roundToInt().coerceIn(0, 255).toByte()
        val report = byteArrayOf(btnLo, btnHi, hat, lxByte, lyByte, rxByte, ryByte, lt, rt)
        val reportId = if (isPure) REPORT_ID_PURE_GAMEPAD else REPORT_ID_GAMEPAD
        val ok = runCatching {
            proxy.sendReport(host, reportId, report)
        }.getOrDefault(false)
        txCount++
        val tag = if (isPure) "PGP" else "GP"
        val proto = if (currentProtocolMode == BluetoothHidDevice.PROTOCOL_BOOT_MODE) "BOOT" else "RPT"
        _hidTxStatus.value = if (ok) {
            "TX OK • $tag #$txCount ($proto) LX=$lxLabel H=$hat"
        } else {
            "TX FAIL • Host rejected $tag (unpair & re-pair!)"
        }
    }

    @SuppressLint("MissingPermission")
    fun sendKeyboardKeys(keycodes: Set<Int>) {
        if (profileMode == HidProfileMode.PURE_GAMEPAD) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _hidTxStatus.value = "Unsupported (API < 28)"
            return
        }
        val proxy = hidDevice
        val host = activeHost
        if (proxy == null || host == null) {
            _hidTxStatus.value = "NOT CONNECTED (Pair tab)"
            return
        }
        if (!hasConnectPermission()) {
            _hidTxStatus.value = "Permission Missing"
            return
        }
        val payload = ByteArray(8)
        var i = 0
        for (code in keycodes) {
            if (i >= 6) break
            payload[2 + i] = code.toByte()
            i++
        }
        if (payload.contentEquals(lastKeyboardPayload)) return
        lastKeyboardPayload = payload.copyOf()
        val ok = runCatching {
            proxy.sendReport(host, REPORT_ID_KEYBOARD, payload)
        }.getOrDefault(false)
        txCount++
        _hidTxStatus.value = if (ok) {
            "TX OK • KB #$txCount keys=${keycodes.size}"
        } else {
            "TX FAIL • Host rejected KB (unpair & re-pair!)"
        }
    }

    @SuppressLint("MissingPermission")
    fun sendConsumerAction(action: ConsumerAction) {
        if (profileMode == HidProfileMode.PURE_GAMEPAD) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val proxy = hidDevice ?: return
        val host = activeHost ?: return
        if (!hasConnectPermission()) return
        val lo = (action.usage and 0xFF).toByte()
        val hi = ((action.usage shr 8) and 0xFF).toByte()
        runCatching {
            proxy.sendReport(host, REPORT_ID_CONSUMER, byteArrayOf(lo, hi))
        }
        mainHandler.postDelayed({
            runCatching {
                proxy.sendReport(host, REPORT_ID_CONSUMER, byteArrayOf(0, 0))
            }
        }, 32L)
    }

    private fun dispatchChunkedMouseReports(totalDx: Int, totalDy: Int, totalScroll: Int, buttons: Int) {
        var rx = totalDx
        var ry = totalDy
        var rs = totalScroll
        var guard = 0
        while ((rx != 0 || ry != 0 || rs != 0) && guard < 16) {
            val cx = rx.coerceIn(-127, 127)
            val cy = ry.coerceIn(-127, 127)
            val cs = rs.coerceIn(-127, 127)
            sendSingleMouseReport(buttons, cx, cy, cs)
            rx -= cx
            ry -= cy
            rs -= cs
            guard++
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendSingleMouseReport(buttons: Int, dx: Int, dy: Int, scroll: Int) {
        if (profileMode == HidProfileMode.PURE_GAMEPAD) return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val proxy = hidDevice ?: return
        val host = activeHost ?: return
        if (!hasConnectPermission()) return
        val clampedX = dx.coerceIn(-127, 127).toByte()
        val clampedY = dy.coerceIn(-127, 127).toByte()
        val clampedS = scroll.coerceIn(-127, 127).toByte()
        val report = if (currentProtocolMode == BluetoothHidDevice.PROTOCOL_BOOT_MODE) {
            byteArrayOf(buttons.toByte(), clampedX, clampedY)
        } else {
            byteArrayOf(buttons.toByte(), clampedX, clampedY, clampedS)
        }
        runCatching {
            proxy.sendReport(host, REPORT_ID_MOUSE, report)
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceName(device: BluetoothDevice?): String {
        if (device == null) return "Unknown Device"
        if (!hasConnectPermission()) return "Bluetooth Device"
        return runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: device.address.orEmpty().ifBlank { "Bluetooth Device" }
    }

    @SuppressLint("MissingPermission")
    private fun classifyDevice(device: BluetoothDevice): DeviceCategory {
        val major = runCatching { device.bluetoothClass?.majorDeviceClass }.getOrNull()
        val nameLower = safeDeviceName(device).lowercase()
        return when {
            major == BluetoothClass.Device.Major.COMPUTER -> DeviceCategory.COMPUTER
            major == BluetoothClass.Device.Major.AUDIO_VIDEO -> DeviceCategory.AUDIO
            major == BluetoothClass.Device.Major.PERIPHERAL -> DeviceCategory.PERIPHERAL
            nameLower.contains("tab") || nameLower.contains("ipad") || nameLower.contains("pad") ->
                DeviceCategory.TABLET
            major == BluetoothClass.Device.Major.PHONE -> DeviceCategory.PHONE
            nameLower.contains("mac") || nameLower.contains("pc") || nameLower.contains("win") ||
                nameLower.contains("book") || nameLower.contains("laptop") -> DeviceCategory.COMPUTER
            else -> DeviceCategory.PERIPHERAL
        }
    }

    fun shutdown() {
        mainHandler.removeCallbacks(reregisterFallbackRunnable)
        pendingReregister = false
        releaseAllButtons()
        if (isReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(stateReceiver) }
            isReceiverRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val proxy = hidDevice
            if (proxy != null) {
                if (hasConnectPermission()) {
                    runCatching { proxy.unregisterApp() }
                }
                runCatching {
                    bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, proxy)
                }
            }
        }
        hidDevice = null
        activeHost = null
        isAppRegistered = false
        executor.shutdownNow()
    }
}

/** Smooth velocity-based pointer acceleration helper. */
fun applyPointerAcceleration(dx: Float, dy: Float, speed: Float, accelerated: Boolean): Pair<Float, Float> {
    if (!accelerated) return (dx * speed) to (dy * speed)
    val mag = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
    val boost = when {
        mag < 3f -> 0.85f
        mag < 12f -> 1.0f + (mag - 3f) * 0.045f
        else -> (1.4f + (mag - 12f) * 0.03f).coerceAtMost(2.35f)
    }
    return (dx * speed * boost) to (dy * speed * boost)
}
