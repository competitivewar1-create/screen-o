package com.example.bluetooth

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.roundToInt

enum class BtMouseConnectionStatus {
    UNSUPPORTED,
    PERMISSION_REQUIRED,
    BLUETOOTH_OFF,
    INITIALIZING,
    READY,
    CONNECTING,
    CONNECTED,
    ERROR,
}

data class BtPairedDevice(
    val address: String,
    val name: String,
    val category: String,
    val isConnected: Boolean,
    val isLikelyHost: Boolean,
)

data class BtMouseHardwareState(
    val status: BtMouseConnectionStatus = BtMouseConnectionStatus.INITIALIZING,
    val isHidSupported: Boolean = true,
    val isAppRegistered: Boolean = false,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val pairedDevices: List<BtPairedDevice> = emptyList(),
    val isDragLocked: Boolean = false,
    val lastError: String? = null,
    val statusNote: String? = null,
    val reportsSentCount: Long = 0L,
)

/**
 * Standard USB HID Consumer Control usages (Report ID 2).
 */
object HidConsumerUsage {
    const val NEXT_TRACK = 0x00B5
    const val PREV_TRACK = 0x00B6
    const val PLAY_PAUSE = 0x00CD
    const val VOLUME_UP = 0x00E9
    const val VOLUME_DOWN = 0x00EA
    const val AC_HOME = 0x0223
    const val AC_BACK = 0x0224
}

/**
 * Pure Bluetooth Classic HID Mouse + Consumer Control controller using Android's native
 * [BluetoothHidDevice] API (API 28+). Works with Android tablets, iPads, Windows, macOS,
 * and Chromebooks with zero companion app or Wi-Fi needed.
 */
class BluetoothHidMouseController(private val appContext: Context) {

    private val _state = MutableStateFlow(BtMouseHardwareState())
    val state: StateFlow<BtMouseHardwareState> = _state.asStateFlow()

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var hidDevice: BluetoothHidDevice? = null
    private var activeDevice: BluetoothDevice? = null
    private var receiverRegistered: Boolean = false
    private var currentProtocol: Byte = 1 // 1 = Report Protocol, 0 = Boot Protocol
    private var currentButtons: Int = 0
    private var dragLocked: Boolean = false
    private var isStarted: Boolean = false

    // Sub-pixel remainders keep slow finger movements butter-smooth
    private var remX: Float = 0f
    private var remY: Float = 0f
    private var remScroll: Float = 0f
    private val reportLock = Any()

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val btState = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    when (btState) {
                        BluetoothAdapter.STATE_ON -> refresh()
                        BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                            activeDevice = null
                            hidDevice = null
                            currentButtons = 0
                            dragLocked = false
                            _state.update {
                                it.copy(
                                    status = BtMouseConnectionStatus.BLUETOOTH_OFF,
                                    isAppRegistered = false,
                                    connectedDeviceName = null,
                                    connectedDeviceAddress = null,
                                    isDragLocked = false,
                                    pairedDevices = emptyList(),
                                    statusNote = "Turn on Bluetooth to connect your tablet."
                                )
                            }
                        }
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    refreshPairedDevices()
                }
            }
        }
    }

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

    fun start() {
        isStarted = true
        registerReceiverIfNeeded()
        refresh()
    }

    fun refresh() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _state.update {
                it.copy(
                    status = BtMouseConnectionStatus.UNSUPPORTED,
                    isHidSupported = false,
                    lastError = "Wireless Bluetooth HID Mouse requires Android 9 (Pie) or newer."
                )
            }
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _state.update {
                it.copy(
                    status = BtMouseConnectionStatus.UNSUPPORTED,
                    isHidSupported = false,
                    lastError = "This device does not have a Bluetooth adapter."
                )
            }
            return
        }
        if (!hasConnectPermission()) {
            _state.update {
                it.copy(
                    status = BtMouseConnectionStatus.PERMISSION_REQUIRED,
                    lastError = null,
                    statusNote = "Allow Nearby Devices / Bluetooth to pair and control your tablet."
                )
            }
            return
        }
        val isEnabled = runCatching { adapter.isEnabled }.getOrDefault(false)
        if (!isEnabled) {
            _state.update {
                it.copy(
                    status = BtMouseConnectionStatus.BLUETOOTH_OFF,
                    isAppRegistered = false,
                    connectedDeviceName = null,
                    connectedDeviceAddress = null,
                    pairedDevices = emptyList(),
                    lastError = null,
                    statusNote = "Turn on Bluetooth to use your phone as a wireless mouse."
                )
            }
            return
        }

        if (hidDevice == null) {
            _state.update {
                it.copy(
                    status = BtMouseConnectionStatus.INITIALIZING,
                    lastError = null,
                    statusNote = "Starting Bluetooth HID mouse profile…"
                )
            }
            initHidProfile(adapter)
        } else {
            ensureAppRegistered()
            refreshPairedDevices()
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun initHidProfile(adapter: BluetoothAdapter) {
        val ok = runCatching {
            adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
        }.getOrDefault(false)
        if (!ok) {
            _state.update {
                it.copy(
                    status = BtMouseConnectionStatus.UNSUPPORTED,
                    isHidSupported = false,
                    lastError = "Your phone's firmware does not support the Bluetooth HID Device profile."
                )
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
            if (profile != BluetoothProfile.HID_DEVICE || proxy !is BluetoothHidDevice) return
            hidDevice = proxy
            ensureAppRegistered()
            refreshPairedDevices()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                hidDevice = null
                activeDevice = null
                currentButtons = 0
                dragLocked = false
                _state.update {
                    it.copy(
                        status = BtMouseConnectionStatus.READY,
                        isAppRegistered = false,
                        connectedDeviceName = null,
                        connectedDeviceAddress = null,
                        isDragLocked = false,
                        statusNote = "Bluetooth HID service disconnected. Tap Refresh."
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    @RequiresApi(Build.VERSION_CODES.P)
    private fun ensureAppRegistered() {
        val hid = hidDevice ?: return
        if (!hasConnectPermission()) return
        if (_state.value.isAppRegistered) return

        val sdp = BluetoothHidDeviceAppSdpSettings(
            "Atelier BT Mouse",
            "Wireless Bluetooth Trackpad & Mouse",
            "Atelier",
            BluetoothHidDevice.SUBCLASS1_MOUSE,
            HID_REPORT_DESCRIPTOR
        )

        val submitted = runCatching {
            hid.registerApp(sdp, null, null, executor, hidCallback)
        }.onFailure { err ->
            _state.update {
                it.copy(
                    status = BtMouseConnectionStatus.ERROR,
                    lastError = err.message ?: "Could not register Bluetooth HID profile."
                )
            }
        }.getOrDefault(false)

        if (!submitted) {
            _state.update {
                it.copy(
                    status = BtMouseConnectionStatus.ERROR,
                    lastError = "Could not start Bluetooth mouse service. Another mouse app may be active."
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private val hidCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        object : BluetoothHidDevice.Callback() {
            override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
                val safeConnected = if (registered && pluggedDevice != null) {
                    val connState = runCatching { hidDevice?.getConnectionState(pluggedDevice) }.getOrNull()
                    if (connState == BluetoothProfile.STATE_CONNECTED) pluggedDevice else null
                } else null

                if (safeConnected != null) {
                    activeDevice = safeConnected
                }
                _state.update { prev ->
                    val name = safeConnected?.let(::safeDeviceName)
                    prev.copy(
                        isAppRegistered = registered,
                        connectedDeviceName = name ?: prev.connectedDeviceName.takeIf { activeDevice != null },
                        connectedDeviceAddress = safeConnected?.address ?: prev.connectedDeviceAddress.takeIf { activeDevice != null },
                        status = when {
                            safeConnected != null -> BtMouseConnectionStatus.CONNECTED
                            registered -> BtMouseConnectionStatus.READY
                            else -> BtMouseConnectionStatus.ERROR
                        },
                        statusNote = when {
                            safeConnected != null -> "Connected to $name"
                            registered -> "Ready — pair or tap your tablet below to connect."
                            else -> "Bluetooth mouse profile stopped."
                        }
                    )
                }
                refreshPairedDevices()
            }

            override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
                val devName = device?.let(::safeDeviceName) ?: "Tablet"
                when (state) {
                    BluetoothProfile.STATE_CONNECTING -> {
                        _state.update {
                            it.copy(
                                status = BtMouseConnectionStatus.CONNECTING,
                                connectedDeviceName = devName,
                                connectedDeviceAddress = device?.address,
                                lastError = null,
                                statusNote = "Connecting to $devName…"
                            )
                        }
                    }
                    BluetoothProfile.STATE_CONNECTED -> {
                        activeDevice = device
                        synchronized(reportLock) {
                            remX = 0f
                            remY = 0f
                            remScroll = 0f
                            currentButtons = 0
                            dragLocked = false
                            currentProtocol = 1
                        }
                        _state.update {
                            it.copy(
                                status = BtMouseConnectionStatus.CONNECTED,
                                connectedDeviceName = devName,
                                connectedDeviceAddress = device?.address,
                                isDragLocked = false,
                                lastError = null,
                                statusNote = "Connected to $devName — swipe trackpad to move cursor."
                            )
                        }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        if (activeDevice?.address == device?.address) {
                            activeDevice = null
                            synchronized(reportLock) {
                                currentButtons = 0
                                dragLocked = false
                            }
                        }
                        _state.update {
                            it.copy(
                                status = if (it.isAppRegistered) BtMouseConnectionStatus.READY else BtMouseConnectionStatus.INITIALIZING,
                                connectedDeviceName = null,
                                connectedDeviceAddress = null,
                                isDragLocked = false,
                                statusNote = "$devName disconnected. Tap to reconnect."
                            )
                        }
                    }
                }
                refreshPairedDevices()
            }

            override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
                val hid = hidDevice ?: return
                if (device == null || !hasConnectPermission()) return
                val payload = when (id.toInt()) {
                    REPORT_ID_MOUSE -> byteArrayOf(currentButtons.toByte(), 0, 0, 0)
                    REPORT_ID_CONSUMER -> byteArrayOf(0, 0)
                    else -> byteArrayOf(0, 0, 0)
                }
                runCatching { hid.replyReport(device, type, id, payload) }
            }

            override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
                val hid = hidDevice ?: return
                if (device == null || !hasConnectPermission()) return
                runCatching {
                    hid.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
                }
            }

            override fun onSetProtocol(device: BluetoothDevice?, protocol: Byte) {
                currentProtocol = protocol
            }
        }
    } else {
        null
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        val adapter = bluetoothAdapter ?: return
        if (!hasConnectPermission() || !runCatching { adapter.isEnabled }.getOrDefault(false)) {
            _state.update { it.copy(pairedDevices = emptyList()) }
            return
        }
        val activeAddr = activeDevice?.address
        val bonded = runCatching { adapter.bondedDevices.orEmpty() }.getOrDefault(emptySet())
        val items = bonded.map { dev ->
            val name = safeDeviceName(dev)
            val (category, likelyHost) = classifyDevice(dev)
            BtPairedDevice(
                address = dev.address,
                name = name,
                category = category,
                isConnected = dev.address == activeAddr,
                isLikelyHost = likelyHost
            )
        }.sortedWith(compareByDescending<BtPairedDevice> { it.isConnected }.thenByDescending { it.isLikelyHost }.thenBy { it.name.lowercase() })
        _state.update { it.copy(pairedDevices = items) }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val adapter = bluetoothAdapter ?: return
        val hid = hidDevice
        if (hid == null || !hasConnectPermission()) {
            refresh()
            return
        }
        ensureAppRegistered()
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull() ?: return
        val devName = safeDeviceName(device)
        // Disconnect any previous host first so handoff is clean
        val previous = activeDevice
        if (previous != null && previous.address != address) {
            runCatching { hid.disconnect(previous) }
        }
        _state.update {
            it.copy(
                status = BtMouseConnectionStatus.CONNECTING,
                connectedDeviceName = devName,
                connectedDeviceAddress = address,
                lastError = null,
                statusNote = "Connecting to $devName…"
            )
        }
        val ok = runCatching { hid.connect(device) }.getOrDefault(false)
        if (!ok) {
            _state.update {
                it.copy(
                    status = BtMouseConnectionStatus.READY,
                    connectedDeviceName = null,
                    connectedDeviceAddress = null,
                    lastError = "Couldn't initiate connection to $devName. Select 'Atelier BT Mouse' on your tablet's Bluetooth menu."
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val hid = hidDevice ?: return
        val device = activeDevice ?: return
        if (!hasConnectPermission()) return
        releaseAllButtons()
        runCatching { hid.disconnect(device) }
        activeDevice = null
        _state.update {
            it.copy(
                status = if (it.isAppRegistered) BtMouseConnectionStatus.READY else BtMouseConnectionStatus.INITIALIZING,
                connectedDeviceName = null,
                connectedDeviceAddress = null,
                isDragLocked = false,
                statusNote = "Disconnected."
            )
        }
        refreshPairedDevices()
    }

    fun moveCursor(deltaX: Float, deltaY: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (activeDevice == null) return
        synchronized(reportLock) {
            remX += deltaX
            remY += deltaY
            var ix = remX.roundToInt()
            var iy = remY.roundToInt()
            if (ix == 0 && iy == 0) return
            remX -= ix
            remY -= iy
            // Split large flicks into compliant -127..127 chunks
            while (ix != 0 || iy != 0) {
                val cx = ix.coerceIn(-127, 127)
                val cy = iy.coerceIn(-127, 127)
                sendMouseReport(currentButtons, cx, cy, 0)
                ix -= cx
                iy -= cy
            }
        }
    }

    fun scrollWheel(deltaSteps: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (activeDevice == null) return
        synchronized(reportLock) {
            remScroll += deltaSteps
            var iscroll = remScroll.roundToInt()
            if (iscroll == 0) return
            remScroll -= iscroll
            while (iscroll != 0) {
                val cs = iscroll.coerceIn(-127, 127)
                sendMouseReport(currentButtons, 0, 0, cs)
                iscroll -= cs
            }
        }
    }

    fun setButtonPressed(mask: Int, pressed: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        synchronized(reportLock) {
            val next = if (pressed) currentButtons or mask else currentButtons and mask.inv()
            val effective = if (dragLocked) next or BTN_LEFT else next
            if (effective == currentButtons) return
            currentButtons = effective
            sendMouseReport(currentButtons, 0, 0, 0)
        }
    }

    fun clickButton(mask: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        if (activeDevice == null) return
        synchronized(reportLock) {
            val down = currentButtons or mask
            sendMouseReport(down, 0, 0, 0)
            val up = if (dragLocked) (down and mask.inv()) or BTN_LEFT else (down and mask.inv())
            currentButtons = up
            sendMouseReport(currentButtons, 0, 0, 0)
        }
    }

    fun doubleClickLeft() {
        clickButton(BTN_LEFT)
        clickButton(BTN_LEFT)
    }

    fun toggleDragLock(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        synchronized(reportLock) {
            dragLocked = !dragLocked
            currentButtons = if (dragLocked) currentButtons or BTN_LEFT else currentButtons and BTN_LEFT.inv()
            sendMouseReport(currentButtons, 0, 0, 0)
            _state.update { it.copy(isDragLocked = dragLocked) }
            return dragLocked
        }
    }

    fun releaseAllButtons() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        synchronized(reportLock) {
            dragLocked = false
            if (currentButtons != 0) {
                currentButtons = 0
                sendMouseReport(0, 0, 0, 0)
            }
            _state.update { it.copy(isDragLocked = false) }
        }
    }

    @SuppressLint("MissingPermission")
    fun sendConsumerKey(usage: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val hid = hidDevice ?: return
        val device = activeDevice ?: return
        if (!hasConnectPermission()) return
        val lo = (usage and 0xFF).toByte()
        val hi = ((usage shr 8) and 0xFF).toByte()
        runCatching {
            hid.sendReport(device, REPORT_ID_CONSUMER, byteArrayOf(lo, hi))
            hid.sendReport(device, REPORT_ID_CONSUMER, byteArrayOf(0, 0))
            _state.update { it.copy(reportsSentCount = it.reportsSentCount + 1) }
        }
    }

    @SuppressLint("MissingPermission")
    @RequiresApi(Build.VERSION_CODES.P)
    private fun sendMouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int) {
        val hid = hidDevice ?: return
        val device = activeDevice ?: return
        if (!hasConnectPermission()) return
        val sent = runCatching {
            if (currentProtocol.toInt() == 0) {
                // Boot protocol: 3 bytes (buttons, dx, dy)
                hid.sendReport(device, 0, byteArrayOf(buttons.toByte(), dx.toByte(), dy.toByte()))
            } else {
                // Report protocol: 4 bytes (buttons, dx, dy, vertical wheel)
                hid.sendReport(device, REPORT_ID_MOUSE, byteArrayOf(buttons.toByte(), dx.toByte(), dy.toByte(), wheel.toByte()))
            }
        }.getOrDefault(false)
        if (sent) {
            _state.update { it.copy(reportsSentCount = it.reportsSentCount + 1) }
        }
    }

    @SuppressLint("MissingPermission")
    private fun safeDeviceName(device: BluetoothDevice): String {
        val raw = runCatching { device.name }.getOrNull()
        return raw?.takeIf { it.isNotBlank() } ?: device.address
    }

    @SuppressLint("MissingPermission")
    private fun classifyDevice(device: BluetoothDevice): Pair<String, Boolean> {
        val btClass = runCatching { device.bluetoothClass }.getOrNull()
        return when (btClass?.majorDeviceClass) {
            BluetoothClass.Device.Major.COMPUTER -> "Tablet / PC" to true
            BluetoothClass.Device.Major.PHONE -> "Phone / Tab" to true
            BluetoothClass.Device.Major.AUDIO_VIDEO -> "Audio / TV" to false
            BluetoothClass.Device.Major.PERIPHERAL -> "Peripheral" to false
            BluetoothClass.Device.Major.WEARABLE -> "Wearable" to false
            else -> "Bluetooth Device" to true
        }
    }

    private fun registerReceiverIfNeeded() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                appContext.registerReceiver(stateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                appContext.registerReceiver(stateReceiver, filter)
            }
            receiverRegistered = true
        }
    }

    @SuppressLint("MissingPermission")
    fun release() {
        isStarted = false
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(stateReceiver) }
            receiverRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val hid = hidDevice
            val adapter = bluetoothAdapter
            if (hid != null && hasConnectPermission()) {
                runCatching {
                    activeDevice?.let { hid.disconnect(it) }
                    hid.unregisterApp()
                }
            }
            if (hid != null && adapter != null) {
                runCatching { adapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid) }
            }
        }
        activeDevice = null
        hidDevice = null
        executor.shutdownNow()
    }

    companion object {
        const val BTN_LEFT = 0x01
        const val BTN_RIGHT = 0x02
        const val BTN_MIDDLE = 0x04

        private const val REPORT_ID_MOUSE = 1
        private const val REPORT_ID_CONSUMER = 2

        /**
         * Compliant USB HID Descriptor:
         *  - Report ID 1: 3-button Mouse + 5-bit pad + relative X/Y/Wheel
         *  - Report ID 2: 16-bit Consumer Control (Home, Back, Volume, Media/Slide nav)
         */
        val HID_REPORT_DESCRIPTOR: ByteArray = byteArrayOf(
            // --- Mouse (Report ID 1) ---
            0x05, 0x01,       // Usage Page (Generic Desktop)
            0x09, 0x02,       // Usage (Mouse)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x85.toByte(), 0x01, //   Report ID (1)
            0x09, 0x01,       //   Usage (Pointer)
            0xA1.toByte(), 0x00, //   Collection (Physical)
            0x05, 0x09,       //     Usage Page (Button)
            0x19, 0x01,       //     Usage Minimum (1)
            0x29, 0x03,       //     Usage Maximum (3)
            0x15, 0x00,       //     Logical Minimum (0)
            0x25, 0x01,       //     Logical Maximum (1)
            0x95.toByte(), 0x03, //     Report Count (3)
            0x75, 0x01,       //     Report Size (1)
            0x81.toByte(), 0x02, //     Input (Data, Variable, Absolute)
            0x95.toByte(), 0x01, //     Report Count (1)
            0x75, 0x05,       //     Report Size (5)
            0x81.toByte(), 0x01, //     Input (Constant) padding
            0x05, 0x01,       //     Usage Page (Generic Desktop)
            0x09, 0x30,       //     Usage (X)
            0x09, 0x31,       //     Usage (Y)
            0x09, 0x38,       //     Usage (Wheel)
            0x15, 0x81.toByte(), //     Logical Minimum (-127)
            0x25, 0x7F,       //     Logical Maximum (127)
            0x75, 0x08,       //     Report Size (8)
            0x95.toByte(), 0x03, //     Report Count (3)
            0x81.toByte(), 0x06, //     Input (Data, Variable, Relative)
            0xC0.toByte(),    //   End Collection (Physical)
            0xC0.toByte(),    // End Collection (Application)

            // --- Consumer Control (Report ID 2) ---
            0x05, 0x0C,       // Usage Page (Consumer)
            0x09, 0x01,       // Usage (Consumer Control)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x85.toByte(), 0x02, //   Report ID (2)
            0x15, 0x00,       //   Logical Minimum (0)
            0x26, 0xFF.toByte(), 0x03, // Logical Maximum (1023)
            0x19, 0x00,       //   Usage Minimum (0)
            0x2A, 0xFF.toByte(), 0x03, // Usage Maximum (1023)
            0x75, 0x10,       //   Report Size (16)
            0x95.toByte(), 0x01, //   Report Count (1)
            0x81.toByte(), 0x00, //   Input (Data, Array, Absolute)
            0xC0.toByte(),    // End Collection (Application)
        )
    }
}
