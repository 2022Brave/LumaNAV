package com.example.core.cockpit

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.VehicleTelemetry

@Composable
internal fun AutoHudActivation(enabled: Boolean, telemetry: VehicleTelemetry, onActivate: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val current = rememberUpdatedState(telemetry)
    val activate = rememberUpdatedState(onActivate)
    DisposableEffect(enabled, context, lifecycle) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gesture = FlatHudGesture()
        var registered = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (!registered || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) || event.values.size < 3) return
                val t = current.value
                val stopped = t.isLiveGpsActive && !t.isLocationFallback && t.reliableSpeed && t.speedKmh == 0 &&
                    SystemClock.elapsedRealtime() - t.speedFixElapsedMillis in 0L..5000L
                if (gesture.update(event.values[0], event.values[1], event.values[2], event.timestamp / 1_000_000L, stopped)) activate.value()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        fun stop() { manager?.unregisterListener(listener); registered = false; gesture.reset() }
        fun start() { if (enabled && !registered && sensor != null && manager != null) registered = manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL) }
        val observer = LifecycleEventObserver { _, event ->
            when (event) { Lifecycle.Event.ON_RESUME -> start(); Lifecycle.Event.ON_PAUSE -> stop(); else -> Unit }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        onDispose { lifecycle.removeObserver(observer); stop() }
    }
}
