package com.example.core.cockpit

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.util.Calendar

data class CockpitAdaptationState(
    val lightMode: CockpitLightMode = CockpitLightMode.NIGHT,
    val lightSource: String = "Manual",
    val drivingRestricted: Boolean = false
)
val LocalCockpitAdaptation = compositionLocalOf { CockpitAdaptationState() }

@Composable
fun rememberCockpitAdaptation(autoLight: Boolean, focus: Boolean, fresh: Boolean,
    accuracy: Float?, speedKmh: Int, reliableSpeed: Boolean, fixElapsedMillis: Long): CockpitAdaptationState {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val latestSpeed by rememberUpdatedState(speedKmh)
    val latestFix by rememberUpdatedState(fixElapsedMillis)
    val trusted by rememberUpdatedState(fresh && reliableSpeed && accuracy != null && accuracy.isFinite() && accuracy in 0f..20f)
    val lightPolicy = remember(autoLight) { AmbientLightPolicy() }
    val drivingPolicy = remember(focus) { DrivingFocusPolicy() }
    var state by remember { mutableStateOf(CockpitAdaptationState()) }
    LaunchedEffect(owner, autoLight, focus) {
        if (!autoLight && !focus) {
            state = CockpitAdaptationState()
            return@LaunchedEffect
        }
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = if (autoLight) runCatching { manager?.getDefaultSensor(Sensor.TYPE_LIGHT) }.getOrNull() else null
            var lux: Float? = null
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) { lux = event.values.firstOrNull()?.takeIf { it.isFinite() && it >= 0f } }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            val registered = sensor != null && runCatching {
                manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL) == true
            }.getOrDefault(false)
            try {
                while (true) {
                    val now = SystemClock.elapsedRealtime()
                    val mode = if (autoLight) lightPolicy.update(lux, Calendar.getInstance().get(Calendar.HOUR_OF_DAY), now) else CockpitLightMode.NIGHT
                    state = CockpitAdaptationState(mode, if (!autoLight) "Manual" else if (lux != null) "Light sensor" else "Clock fallback",
                        drivingPolicy.update(focus, trusted, latestSpeed, now, latestFix))
                    delay(1_000L)
                }
            } finally {
                if (registered) runCatching { manager?.unregisterListener(listener) }
                // A foreground gap must not count as confirmed stationary time.
                drivingPolicy.update(focus, false, 0, SystemClock.elapsedRealtime())
            }
        }
    }
    return state.copy(drivingRestricted = focus && state.drivingRestricted)
}

/** Optional window-only cap. Never changes global settings or overrides Android automatic brightness.
 * Restore the previous preference on pause, mode changes or disposal.
 */
@Composable
fun ApplyNightDimming(activity: ComponentActivity?, enabled: Boolean) {
    DisposableEffect(activity, enabled) {
        val owner = activity
        var previous: Float? = null
        var applied: Float? = null
        fun restore() {
            if (owner != null && previous != null && owner.window.attributes.screenBrightness == applied) {
                val params = owner.window.attributes
                params.screenBrightness = previous!!
                owner.window.attributes = params
            }
            previous = null
            applied = null
        }
        fun apply() {
            if (!enabled || owner == null || previous != null) return
            val resolver = owner.contentResolver
            val auto = runCatching { Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE) != Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL }.getOrDefault(true)
            val brightness = runCatching { Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrNull()
            val params = owner.window.attributes
            val cap = nightBrightnessCap(brightness, auto, params.screenBrightness) ?: return
            previous = params.screenBrightness
            applied = cap
            params.screenBrightness = cap
            owner.window.attributes = params
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> apply()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> restore()
                else -> Unit
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            restore()
        }
    }
}
