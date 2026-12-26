package com.mux.carz.rendering

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/** Gravity readings fused from the gyroscope, used for tilt steering. */
class TiltSensor(context: Context, private val onGravity: (Float, Float) -> Unit) : SensorEventListener {
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var listening = false

    fun start() {
        if (listening || !isSupported(manager)) return
        listening = manager.registerListener(
            this, manager.getDefaultSensor(Sensor.TYPE_GRAVITY), SensorManager.SENSOR_DELAY_GAME
        )
    }

    fun stop() {
        if (!listening) return
        manager.unregisterListener(this)
        listening = false
    }

    override fun onSensorChanged(event: SensorEvent) = onGravity(event.values[0], event.values[1])

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        fun isSupported(context: Context): Boolean =
            isSupported(context.getSystemService(Context.SENSOR_SERVICE) as SensorManager)

        private fun isSupported(manager: SensorManager): Boolean =
            manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null &&
                manager.getDefaultSensor(Sensor.TYPE_GRAVITY) != null
    }
}
