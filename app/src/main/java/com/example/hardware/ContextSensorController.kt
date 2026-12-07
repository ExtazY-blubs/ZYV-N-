package com.example.hardware

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SensorTelemetryState(
    val strideSyncActive: Boolean = false,
    val liveCadenceBpm: Int = 0,
    val faceDownSleepArmed: Boolean = false,
    val isDeviceFaceDown: Boolean = false,
    val pocketChordActive: Boolean = false
)

/**
 * 100% opt-in, zero idle drain hardware motion controller.
 * Automatically unregisters all sensors whenever playback is paused or toggles are off.
 */
class ContextSensorController(context: Context) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val stepDetector = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val stepTimestamps = ArrayDeque<Long>(8)
    private var registered = false

    private val _telemetry = MutableStateFlow(SensorTelemetryState())
    val telemetry: StateFlow<SensorTelemetryState> = _telemetry.asStateFlow()

    fun updateBindings(
        isPlaying: Boolean,
        strideSyncEnabled: Boolean,
        faceDownSleepEnabled: Boolean,
        pocketChordEnabled: Boolean
    ) {
        unregisterAll()
        val shouldRun = isPlaying && (strideSyncEnabled || faceDownSleepEnabled)
        _telemetry.update {
            it.copy(
                strideSyncActive = strideSyncEnabled && isPlaying,
                faceDownSleepArmed = faceDownSleepEnabled && isPlaying,
                pocketChordActive = pocketChordEnabled
            )
        }
        val mgr = sensorManager ?: return
        if (!shouldRun) return

        runCatching {
            if (strideSyncEnabled && stepDetector != null) {
                mgr.registerListener(this, stepDetector, SensorManager.SENSOR_DELAY_NORMAL)
                registered = true
            }
            if (faceDownSleepEnabled && accelerometer != null) {
                mgr.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
                registered = true
            }
        }
    }

    fun unregisterAll() {
        if (registered) {
            runCatching { sensorManager?.unregisterListener(this) }
            registered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_STEP_DETECTOR -> {
                val now = System.currentTimeMillis()
                stepTimestamps.addLast(now)
                while (stepTimestamps.size > 6) stepTimestamps.removeFirst()
                if (stepTimestamps.size >= 2) {
                    val spanMs = (stepTimestamps.last() - stepTimestamps.first()).coerceAtLeast(300L)
                    val intervals = stepTimestamps.size - 1
                    val bpm = ((intervals * 60_000L) / spanMs).toInt().coerceIn(70, 185)
                    _telemetry.update { it.copy(liveCadenceBpm = bpm) }
                }
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val z = event.values.getOrNull(2) ?: 0f
                val faceDown = z < -8.5f
                if (_telemetry.value.isDeviceFaceDown != faceDown) {
                    _telemetry.update { it.copy(isDeviceFaceDown = faceDown) }
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
