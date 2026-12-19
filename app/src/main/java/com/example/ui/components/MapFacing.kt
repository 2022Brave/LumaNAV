package com.example.ui.components

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.core.cockpit.MapFacingPolicy
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.roundToInt

/** GPS course wins while moving. While stopped, use reliable screen-relative true-north
 * compass orientation. Never use compass orientation as vehicle travel bearing. */
@Composable
internal fun rememberMapFacing(travelBearing: Int?, location: Pair<Double, Double>?,
    enabled: Boolean = true, retainedCourse: Int? = null): MapFacingPolicy.Facing {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val view = LocalView.current
    // Many embedded head units expose GPS but no motion/compass sensors.
    // Query once, never synthesize a compass or compute declination on every fix there.
    val manager = remember(context) {
        runCatching { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }.getOrNull()
    }
    val rotationSensor = remember(manager) {
        runCatching { manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) }.getOrNull()
    }
    val compassNeeded = enabled && travelBearing == null && retainedCourse == null && rotationSensor != null
    val declination = remember(location, compassNeeded) {
        location?.takeIf { compassNeeded && it.first.isFinite() && it.second.isFinite() && it.first in -90.0..90.0 && it.second in -180.0..180.0 }?.let {
            GeomagneticField(it.first.toFloat(), it.second.toFloat(), 0f, System.currentTimeMillis()).declination
        }
    }
    val currentDeclination by rememberUpdatedState(declination)
    var compass by remember { mutableStateOf<Int?>(null) }
    var lastHeading by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(travelBearing) {
        if (travelBearing != null) lastHeading = travelBearing
    }
    LaunchedEffect(owner, view, manager, rotationSensor, compassNeeded) {
        compass = null
        if (!compassNeeded) return@LaunchedEffect
        val activeManager = manager ?: return@LaunchedEffect
        val sensor = rotationSensor ?: return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val raw = FloatArray(9)
            val remapped = FloatArray(9)
            val angles = FloatArray(3)
            var lastSample = 0L
            val listener = object : SensorEventListener {
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                    if (accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) compass = null
                }
                override fun onSensorChanged(event: SensorEvent) {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastSample < 180L) return
                    lastSample = now
                    val correction = currentDeclination
                    if (correction == null || event.accuracy < SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM ||
                        (event.values.size >= 5 && event.values[4] >= 0f && event.values[4] > 0.79f)) {
                        compass = null
                        return
                    }
                    SensorManager.getRotationMatrixFromVector(raw, event.values)
                    val axes = when (view.display?.rotation) {
                        Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                        Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                        Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                        else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
                    }
                    if (!SensorManager.remapCoordinateSystem(raw, axes.first, axes.second, remapped) ||
                        hypot(remapped[1], remapped[4]) < 0.35f) {
                        compass = null
                        return
                    }
                    SensorManager.getOrientation(remapped, angles)
                    val azimuth = Math.toDegrees(angles[0].toDouble()).toFloat() + correction
                    if (azimuth.isFinite()) {
                        compass = MapFacingPolicy.smooth(compass, azimuth.roundToInt())
                        lastHeading = compass
                    }
                }
            }
            try {
                if (runCatching { activeManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) }.getOrDefault(false)) {
                    while (true) {
                        delay(1_000L)
                        if (android.os.SystemClock.elapsedRealtime() - lastSample > 2_000L) compass = null
                    }
                }
            } finally {
                runCatching { activeManager.unregisterListener(listener) }
                compass = null
            }
        }
    }
    return MapFacingPolicy.choose(travelBearing, compass.takeIf { enabled }, lastHeading, retainedCourse)
}

// The provider stays alive when the user changes tabs. The sensor itself runs only
// when needed, and its output is never written into the GPS travel state.
internal val LocalMapFacing = compositionLocalOf<MapFacingPolicy.Facing?> { null }
// Distinguish the user's explicit motion preference from driving-focus/AOD decorative animation budgets.
internal val LocalCameraMotionReduced = compositionLocalOf<Boolean?> { null }

@Composable
internal fun ProvideMapFacing(travelBearing: Int?, location: Pair<Double, Double>?,
    enabled: Boolean, reduceCameraMotion: Boolean = false, retainedCourse: Int? = null, content: @Composable () -> Unit) {
    val facing = rememberMapFacing(travelBearing, location, enabled, retainedCourse)
    CompositionLocalProvider(LocalMapFacing provides facing,
        LocalCameraMotionReduced provides reduceCameraMotion, content = content)
}

@Composable
internal fun currentMapFacing(travelBearing: Int? = null): MapFacingPolicy.Facing =
    LocalMapFacing.current ?: MapFacingPolicy.choose(travelBearing, null, null)
