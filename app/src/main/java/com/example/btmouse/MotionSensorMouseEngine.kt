package com.example.btmouse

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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Real gyroscope Air Mouse and gravity/accelerometer Tilt Scroll engine.
 * - Uses DisplayManager for orientation-safe axis remapping across API 24-37+.
 * - Unregisters listeners immediately when inactive or paused to save battery.
 */
class MotionSensorMouseEngine(
    private val appContext: Context,
    private val onAirDelta: (dx: Float, dy: Float) -> Unit,
    private val onTiltScrollDelta: (scroll: Float) -> Unit,
    private val onTiltSteer: (steerX: Float) -> Unit = {},
) : SensorEventListener {

    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager =
        appContext.getSystemService(DisplayManager::class.java)

    private val gyroSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val gravitySensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    private val accelSensor: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val tiltSensor: Sensor? = gravitySensor ?: accelSensor
    private val usingAccelFallback: Boolean = gravitySensor == null && accelSensor != null

    val hasGyroscope: Boolean = gyroSensor != null
    val hasTiltSensor: Boolean = tiltSensor != null

    private val _telemetry = MutableStateFlow(
        MotionTelemetry(
            hasGyroscope = hasGyroscope,
            hasTiltSensor = hasTiltSensor,
            usingAccelerometerFallback = usingAccelFallback,
        )
    )
    val telemetry: StateFlow<MotionTelemetry> = _telemetry.asStateFlow()

    private var aimActive = false
    private var tiltActive = false
    private var tiltSteerActive = false
    private var gyroRegistered = false
    private var tiltRegistered = false

    private var airSpeed = 1.5f
    private var tiltSpeed = 1.1f
    private var tiltDeadzoneDeg = 8f
    private var naturalScroll = false

    private var steerSensitivity = 1.35f
    private var steerInvert = false
    private var steerNeutralDeg = 0f
    private var lastSteerDeg = 0f
    private var lastSteerRotation = -1
    private var needsSteerRecenter = true
    private var smoothSteer = 0f

    // Smoothing & low-pass filter state
    private var smoothGx = 0f
    private var smoothGy = 0f
    private var lastGyroNs = 0L
    private var lastTiltNs = 0L

    private val gravFilter = FloatArray(3)
    private var gravInitialized = false
    private var neutralPitchDeg = 35f
    private var lastPitchDeg = 35f
    private var needsRecenter = true

    fun updateTuning(settings: MouseSettings) {
        airSpeed = settings.airSpeed
        tiltSpeed = settings.tiltSpeed
        tiltDeadzoneDeg = settings.tiltDeadzoneDeg
        naturalScroll = settings.naturalScrolling
    }

    fun setAimActive(active: Boolean) {
        aimActive = active
        if (!active) {
            smoothGx = 0f
            smoothGy = 0f
            lastGyroNs = 0L
        }
        syncListeners()
        publishTelemetry(gx = 0f, gy = 0f)
    }

    fun setTiltScrollActive(active: Boolean) {
        tiltActive = active
        if (active) {
            needsRecenter = true
            lastTiltNs = 0L
        }
        syncListeners()
        publishTelemetry(gx = smoothGx, gy = smoothGy)
    }

    fun setTiltSteerActive(active: Boolean) {
        tiltSteerActive = active
        if (active) {
            needsSteerRecenter = true
            smoothSteer = 0f
            lastTiltNs = 0L
        } else {
            smoothSteer = 0f
            onTiltSteer(0f)
        }
        syncListeners()
    }

    fun updateSteerConfig(sensitivity: Float, invert: Boolean) {
        steerSensitivity = sensitivity.coerceIn(0.6f, 2.6f)
        steerInvert = invert
    }

    fun recenterSteer() {
        steerNeutralDeg = lastSteerDeg
        needsSteerRecenter = false
        smoothSteer = 0f
        onTiltSteer(0f)
    }

    fun recenterNeutralAngle() {
        neutralPitchDeg = lastPitchDeg
        needsRecenter = false
        publishTelemetry(gx = smoothGx, gy = smoothGy)
    }

    fun stopAll() {
        aimActive = false
        tiltActive = false
        tiltSteerActive = false
        smoothGx = 0f
        smoothGy = 0f
        lastGyroNs = 0L
        lastTiltNs = 0L
        onTiltSteer(0f)
        syncListeners()
        publishTelemetry(gx = 0f, gy = 0f)
    }

    private fun syncListeners() {
        val sm = sensorManager ?: return
        val shouldRunGyro = aimActive && gyroSensor != null
        val shouldRunTilt = (tiltActive || tiltSteerActive) && tiltSensor != null

        if (shouldRunGyro && !gyroRegistered) {
            lastGyroNs = 0L
            sm.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
            gyroRegistered = true
        } else if (!shouldRunGyro && gyroRegistered) {
            sm.unregisterListener(this, gyroSensor)
            gyroRegistered = false
        }

        if (shouldRunTilt && !tiltRegistered) {
            lastTiltNs = 0L
            gravInitialized = false
            sm.registerListener(this, tiltSensor, SensorManager.SENSOR_DELAY_GAME)
            tiltRegistered = true
        } else if (!shouldRunTilt && tiltRegistered) {
            sm.unregisterListener(this, tiltSensor)
            tiltRegistered = false
        }
    }

    private fun currentRotation(): Int {
        return displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> handleGyro(event)
            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> handleTilt(event)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun handleGyro(event: SensorEvent) {
        if (!aimActive) return
        val dt = if (lastGyroNs == 0L) {
            lastGyroNs = event.timestamp
            return
        } else {
            ((event.timestamp - lastGyroNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        }
        lastGyroNs = event.timestamp

        // Angular velocity rad/s remapped to current screen orientation
        val rawPitch = event.values[0]
        val rawRoll = event.values[1]
        val rawYaw = event.values[2]

        val (screenYaw, screenPitch) = when (currentRotation()) {
            Surface.ROTATION_90 -> (-rawYaw) to rawRoll
            Surface.ROTATION_180 -> (-rawYaw) to (-rawPitch)
            Surface.ROTATION_270 -> (-rawYaw) to (-rawRoll)
            else -> (-rawYaw) to (-rawPitch)
        }

        // Low-pass smoothing for steady aim
        val alpha = 0.38f
        smoothGx = smoothGx + alpha * (screenYaw - smoothGx)
        smoothGy = smoothGy + alpha * (screenPitch - smoothGy)

        // Small gyro deadzone to prevent cursor drift
        val dead = 0.032f
        val vx = if (abs(smoothGx) < dead) 0f else smoothGx
        val vy = if (abs(smoothGy) < dead) 0f else smoothGy

        if (vx != 0f || vy != 0f) {
            val scale = 680f * airSpeed * dt
            // Positive yaw left->right maps naturally; pitch down moves cursor down
            onAirDelta(vx * scale, vy * scale)
        }
        publishTelemetry(gx = smoothGx, gy = smoothGy)
    }

    private fun handleTilt(event: SensorEvent) {
        if (!tiltActive && !tiltSteerActive) return
        val dt = if (lastTiltNs == 0L) {
            lastTiltNs = event.timestamp
            return
        } else {
            ((event.timestamp - lastTiltNs) / 1_000_000_000f).coerceIn(0.001f, 0.08f)
        }
        lastTiltNs = event.timestamp

        val values = event.values
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            if (!gravInitialized) {
                gravFilter[0] = values[0]
                gravFilter[1] = values[1]
                gravFilter[2] = values[2]
                gravInitialized = true
            } else {
                val lp = 0.16f
                gravFilter[0] += lp * (values[0] - gravFilter[0])
                gravFilter[1] += lp * (values[1] - gravFilter[1])
                gravFilter[2] += lp * (values[2] - gravFilter[2])
            }
        } else {
            gravFilter[0] = values[0]
            gravFilter[1] = values[1]
            gravFilter[2] = values[2]
        }

        val rot = currentRotation()
        if (tiltSteerActive) {
            if (rot != lastSteerRotation) {
                lastSteerRotation = rot
                needsSteerRecenter = true
                smoothSteer = 0f
            }
            // Orientation-remapped lateral steering axis (works in Portrait, Landscape, & reverse)
            val (latAxis, otherA, otherB) = when (rot) {
                Surface.ROTATION_90 -> Triple(gravFilter[1], gravFilter[0], gravFilter[2])
                Surface.ROTATION_180 -> Triple(gravFilter[0], gravFilter[1], gravFilter[2])
                Surface.ROTATION_270 -> Triple(-gravFilter[1], gravFilter[0], gravFilter[2])
                else -> Triple(-gravFilter[0], gravFilter[1], gravFilter[2])
            }
            val planar = sqrt((otherA * otherA + otherB * otherB).toDouble()).coerceAtLeast(1.0)
            val rollDeg = Math.toDegrees(atan2(latAxis.toDouble(), planar)).toFloat()
            lastSteerDeg = rollDeg
            if (needsSteerRecenter) {
                steerNeutralDeg = rollDeg
                needsSteerRecenter = false
            }
            val deltaDeg = (rollDeg - steerNeutralDeg) * (if (steerInvert) -1f else 1f)
            val deadDeg = 3.5f
            val fullLockDeg = (36f / steerSensitivity).coerceIn(14f, 55f)
            val rawSteer = when {
                abs(deltaDeg) < deadDeg -> 0f
                deltaDeg > 0f -> ((deltaDeg - deadDeg) / (fullLockDeg - deadDeg)).coerceIn(0f, 1f)
                else -> ((deltaDeg + deadDeg) / (fullLockDeg - deadDeg)).coerceIn(-1f, 0f)
            }
            // Fast low-pass filter so steering feels crisp yet steady
            smoothSteer += 0.42f * (rawSteer - smoothSteer)
            val output = if (rawSteer == 0f && abs(smoothSteer) < 0.04f) 0f else smoothSteer
            onTiltSteer(output)
        }

        if (!tiltActive) return

        val (axisForward, axisUp) = when (rot) {
            Surface.ROTATION_90 -> (-gravFilter[0]) to gravFilter[2]
            Surface.ROTATION_180 -> (-gravFilter[1]) to gravFilter[2]
            Surface.ROTATION_270 -> gravFilter[0] to gravFilter[2]
            else -> gravFilter[1] to gravFilter[2]
        }

        val norm = sqrt((gravFilter[0] * gravFilter[0] + gravFilter[1] * gravFilter[1] + gravFilter[2] * gravFilter[2]).toDouble())
        if (norm < 0.1) return

        val pitchDeg = Math.toDegrees(atan2(axisForward.toDouble(), axisUp.toDouble())).toFloat()
        lastPitchDeg = pitchDeg
        if (needsRecenter) {
            neutralPitchDeg = pitchDeg
            needsRecenter = false
        }

        val deltaDeg = pitchDeg - neutralPitchDeg
        val effective = when {
            deltaDeg > tiltDeadzoneDeg -> deltaDeg - tiltDeadzoneDeg
            deltaDeg < -tiltDeadzoneDeg -> deltaDeg + tiltDeadzoneDeg
            else -> 0f
        }

        if (effective != 0f) {
            val normalized = (effective / 28f).coerceIn(-2.0f, 2.0f)
            val sign = if (naturalScroll) -1f else 1f
            // Tilt top away (negative pitch delta) scrolls down on standard wheel (-steps)
            val scrollStep = normalized * tiltSpeed * 18f * dt * sign
            onTiltScrollDelta(scrollStep)
        }
        publishTelemetry(gx = smoothGx, gy = smoothGy)
    }

    private fun publishTelemetry(gx: Float, gy: Float) {
        _telemetry.value = MotionTelemetry(
            hasGyroscope = hasGyroscope,
            hasTiltSensor = hasTiltSensor,
            usingAccelerometerFallback = usingAccelFallback,
            gyroVelocityX = gx.coerceIn(-4f, 4f),
            gyroVelocityY = gy.coerceIn(-4f, 4f),
            tiltAngleDeg = lastPitchDeg,
            neutralAngleDeg = neutralPitchDeg,
            isAiming = aimActive,
            isTiltScrolling = tiltActive,
        )
    }
}
