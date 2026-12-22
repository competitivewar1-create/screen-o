package com.example.bluetooth

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sign

data class MotionSensorTelemetry(
    val hasGyroscope: Boolean = false,
    val hasTiltSensor: Boolean = false,
    val isRunning: Boolean = false,
    val airAimActive: Boolean = false,
    val tiltScrollActive: Boolean = false,
    /** Normalized gyro velocity preview (-1..1) for live crosshair ring */
    val liveCursorVx: Float = 0f,
    val liveCursorVy: Float = 0f,
    /** Relative pitch tilt in degrees from calibrated neutral angle (-45..45) */
    val relativeTiltDeg: Float = 0f,
)

/**
 * Real-hardware gyroscope Air Mouse + gravity/accelerometer Tilt Scroll engine.
 * Uses [DisplayManager] for axis remapping so movement stays natural in any rotation.
 */
class MotionSensorMouseEngine(
    context: Context,
    private val onMoveCursor: (dx: Float, dy: Float) -> Unit,
    private val onScroll: (steps: Float) -> Unit,
) : SensorEventListener {

    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = appContext.getSystemService(DisplayManager::class.java)

    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val gravitySensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val tiltSensor: Sensor? = gravitySensor ?: accelSensor

    private val _telemetry = MutableStateFlow(
        MotionSensorTelemetry(
            hasGyroscope = gyroSensor != null,
            hasTiltSensor = tiltSensor != null,
        )
    )
    val telemetry: StateFlow<MotionSensorTelemetry> = _telemetry.asStateFlow()

    @Volatile
    private var airActive: Boolean = false

    @Volatile
    private var tiltActive: Boolean = false

    @Volatile
    private var gyroSensitivity: Float = 1.6f

    @Volatile
    private var tiltSpeed: Float = 1.0f

    @Volatile
    private var naturalScroll: Boolean = true

    @Volatile
    private var tiltDeadzoneDeg: Float = 9f

    private var gyroRegistered = false
    private var tiltRegistered = false

    private var lastGyroTsNs = 0L
    private var lastTiltTsNs = 0L
    private var smoothVx = 0f
    private var smoothVy = 0f

    // Gravity low-pass filter when falling back to raw accelerometer
    private var gX = 0f
    private var gY = 0f
    private var gZ = 0f
    private var gInitialized = false
    private var currentPitchDeg = 0f
    private var neutralPitchDeg: Float? = null

    fun configure(
        gyroSensitivity: Float,
        tiltSpeed: Float,
        tiltDeadzoneDeg: Float,
        naturalScroll: Boolean,
    ) {
        this.gyroSensitivity = gyroSensitivity.coerceIn(0.6f, 3.5f)
        this.tiltSpeed = tiltSpeed.coerceIn(0.4f, 2.5f)
        this.tiltDeadzoneDeg = tiltDeadzoneDeg.coerceIn(4f, 20f)
        this.naturalScroll = naturalScroll
    }

    fun setModes(airActive: Boolean, tiltActive: Boolean) {
        val prevTilt = this.tiltActive
        this.airActive = airActive
        this.tiltActive = tiltActive
        if (tiltActive && !prevTilt) {
            neutralPitchDeg = null // Auto-calibrate comfortable angle on enable
            lastTiltTsNs = 0L
        }
        if (!airActive) {
            smoothVx = 0f
            smoothVy = 0f
            lastGyroTsNs = 0L
        }
        syncRegistration()
        _telemetry.update {
            it.copy(
                isRunning = gyroRegistered || tiltRegistered,
                airAimActive = airActive && gyroSensor != null,
                tiltScrollActive = tiltActive && tiltSensor != null,
                liveCursorVx = if (airActive) it.liveCursorVx else 0f,
                liveCursorVy = if (airActive) it.liveCursorVy else 0f,
                relativeTiltDeg = if (tiltActive) it.relativeTiltDeg else 0f,
            )
        }
    }

    fun recenterTilt() {
        neutralPitchDeg = if (gInitialized) currentPitchDeg else null
        _telemetry.update { it.copy(relativeTiltDeg = 0f) }
    }

    fun stopAll() {
        airActive = false
        tiltActive = false
        smoothVx = 0f
        smoothVy = 0f
        lastGyroTsNs = 0L
        lastTiltTsNs = 0L
        syncRegistration()
        _telemetry.update {
            it.copy(
                isRunning = false,
                airAimActive = false,
                tiltScrollActive = false,
                liveCursorVx = 0f,
                liveCursorVy = 0f,
                relativeTiltDeg = 0f,
            )
        }
    }

    private fun syncRegistration() {
        val sm = sensorManager ?: return
        val needGyro = airActive && gyroSensor != null
        val needTilt = tiltActive && tiltSensor != null

        if (needGyro && !gyroRegistered) {
            gyroRegistered = runCatching {
                sm.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
            }.getOrDefault(false)
        } else if (!needGyro && gyroRegistered) {
            runCatching { sm.unregisterListener(this, gyroSensor) }
            gyroRegistered = false
        }

        if (needTilt && !tiltRegistered) {
            gInitialized = false
            tiltRegistered = runCatching {
                sm.registerListener(this, tiltSensor, SensorManager.SENSOR_DELAY_UI)
            }.getOrDefault(false)
        } else if (!needTilt && tiltRegistered) {
            runCatching { sm.unregisterListener(this, tiltSensor) }
            tiltRegistered = false
        }
    }

    private fun currentRotation(): Int =
        displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> handleGyro(event)
            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> handleTilt(event)
        }
    }

    private fun handleGyro(event: SensorEvent) {
        if (!airActive) return
        val ts = event.timestamp
        val dt = if (lastGyroTsNs == 0L) {
            lastGyroTsNs = ts
            return
        } else {
            val d = (ts - lastGyroTsNs) / 1_000_000_000f
            lastGyroTsNs = ts
            d.coerceIn(0f, 0.05f)
        }
        if (dt <= 0f) return

        // Remap device angular velocity (rad/s) to screen-aligned yaw (cursor X) & pitch (cursor Y)
        val wx = event.values[0]
        val wy = event.values[1]
        val wz = event.values[2]
        val (yawRate, pitchRate) = when (currentRotation()) {
            Surface.ROTATION_90 -> Pair(-wz, -wy)
            Surface.ROTATION_180 -> Pair(wz, wx)
            Surface.ROTATION_270 -> Pair(-wz, wy)
            else -> Pair(-wz, -wx) // Portrait default
        }

        // Ignore tiny resting tremor
        val deadzone = 0.045f
        val cleanYaw = if (abs(yawRate) < deadzone) 0f else yawRate - sign(yawRate) * deadzone
        val cleanPitch = if (abs(pitchRate) < deadzone) 0f else pitchRate - sign(pitchRate) * deadzone

        // Smooth hand jitter
        val alpha = 0.38f
        smoothVx += (cleanYaw - smoothVx) * alpha
        smoothVy += (cleanPitch - smoothVy) * alpha

        val mag = hypot(smoothVx, smoothVy)
        // Mild acceleration curve for both crisp aiming and quick sweeps
        val curve = 1f + (mag * 0.55f).coerceAtMost(1.8f)
        val scalePxPerRad = 540f * gyroSensitivity * curve

        val dx = smoothVx * dt * scalePxPerRad
        val dy = smoothVy * dt * scalePxPerRad
        if (abs(dx) > 0.05f || abs(dy) > 0.05f) {
            onMoveCursor(dx, dy)
        }

        _telemetry.update {
            it.copy(
                liveCursorVx = (smoothVx / 2.2f).coerceIn(-1f, 1f),
                liveCursorVy = (smoothVy / 2.2f).coerceIn(-1f, 1f),
            )
        }
    }

    private fun handleTilt(event: SensorEvent) {
        if (!tiltActive) return
        val rx = event.values[0]
        val ry = event.values[1]
        val rz = event.values[2]

        if (event.sensor.type == Sensor.TYPE_GRAVITY || !gInitialized) {
            gX = rx
            gY = ry
            gZ = rz
            gInitialized = true
        } else {
            val lp = 0.18f
            gX += (rx - gX) * lp
            gY += (ry - gY) * lp
            gZ += (rz - gZ) * lp
        }

        // Screen-aligned pitch axis
        val forwardAxis = when (currentRotation()) {
            Surface.ROTATION_90 -> gX
            Surface.ROTATION_180 -> -gY
            Surface.ROTATION_270 -> -gX
            else -> gY
        }
        val pitchRad = atan2(forwardAxis.toDouble(), gZ.toDouble())
        val pitchDeg = Math.toDegrees(pitchRad).toFloat()
        currentPitchDeg = pitchDeg

        val neutral = neutralPitchDeg ?: run {
            neutralPitchDeg = pitchDeg
            pitchDeg
        }

        var deltaDeg = pitchDeg - neutral
        // Wrap around -180..180 cleanly
        while (deltaDeg > 180f) deltaDeg -= 360f
        while (deltaDeg < -180f) deltaDeg += 360f

        _telemetry.update {
            it.copy(relativeTiltDeg = deltaDeg.coerceIn(-45f, 45f))
        }

        val ts = event.timestamp
        val dt = if (lastTiltTsNs == 0L) {
            lastTiltTsNs = ts
            return
        } else {
            val d = (ts - lastTiltTsNs) / 1_000_000_000f
            lastTiltTsNs = ts
            d.coerceIn(0f, 0.08f)
        }
        if (dt <= 0f) return

        val dz = tiltDeadzoneDeg
        if (abs(deltaDeg) <= dz) return

        val effective = (abs(deltaDeg) - dz).coerceAtMost(35f) / 25f
        val dir = sign(deltaDeg) * if (naturalScroll) 1f else -1f
        // Smooth progressive scroll rate: gentle tilt = slow read scroll, deeper tilt = fast jump
        val notchesPerSec = (effective * effective * 18f + effective * 4.5f) * tiltSpeed
        onScroll(dir * notchesPerSec * dt)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Not required for relative delta cursor/scroll
    }
}
