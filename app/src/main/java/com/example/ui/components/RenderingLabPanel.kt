package com.example.ui.components

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.core.performance.FrameTimingAccumulator
import com.example.core.performance.LocalDisplayPerformance
import com.example.core.performance.canRunRefractionLab
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale

private tailrec fun findActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> if (context.baseContext === context) null else findActivity(context.baseContext)
    else -> null
}

private fun batteryReport(context: Context): String {
    val intent = runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        ?: return "Battery data unavailable"
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
    val percent = if (level >= 0 && scale > 0) "${level * 100 / scale}%" else "unknown"
    val degrees = if (temp == Int.MIN_VALUE) "unknown" else "${temp / 10.0} °C"
    return "Battery: $percent · battery temperature: $degrees"
}

/** Explicit, foreground-only tests. No continuous collection or upload. */
@Composable
internal fun RenderingLabPanel(parked: Boolean, accent: Color) {
    val context = LocalContext.current
    val view = LocalView.current
    val owner = LocalLifecycleOwner.current
    val perf = LocalDisplayPerformance.current
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val eligible = canRunRefractionLab(Build.VERSION.SDK_INT, view.isHardwareAccelerated, parked,
        perf.batterySaver, perf.thermalStatus, reduced)
    var expanded by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    var meshPreview by remember { mutableStateOf(false) }
    var glassPreview by remember { mutableStateOf(false) }
    var glassEnabled by remember { mutableStateOf(false) }
    var glassStatus by remember { mutableStateOf("Original source") }
    var effect by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Effect off") }
    var sampling by remember { mutableStateOf(false) }
    var sampleSeconds by remember { mutableStateOf(10) }
    var report by remember { mutableStateOf("") }
    var timing by remember { mutableStateOf("No frame sample yet") }
    LaunchedEffect(eligible, expanded, parked) {
        if (!eligible || !expanded) { preview = false; effect = false; meshPreview = false; glassPreview = false; glassEnabled = false }
        if (!parked || !expanded) sampling = false
    }
    LaunchedEffect(sampling, parked, expanded, owner, sampleSeconds) {
        if (!sampling || !parked || !expanded) return@LaunchedEffect
        val window = findActivity(context)?.window
        if (window == null || !view.isHardwareAccelerated) {
            timing = "Window frame metrics unavailable"
            sampling = false
            return@LaunchedEffect
        }
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val accumulator = FrameTimingAccumulator()
            val manager = context.getSystemService(BatteryManager::class.java)
            val power = context.getSystemService(android.os.PowerManager::class.java)
            fun chargeCounter(): Int? = runCatching {
                manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)?.takeIf { it > 0 }
            }.getOrNull()
            fun unplugged(): Boolean = runCatching {
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    ?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) == 0
            }.getOrDefault(false)
            fun thermal(): Int? = if (Build.VERSION.SDK_INT >= 29)
                runCatching { power?.currentThermalStatus }.getOrNull() else null
            val startCharge = chargeCounter()
            var stayedUnplugged = unplugged()
            var peakThermal = thermal()
            val started = android.os.SystemClock.elapsedRealtime()
            var reports = 0L
            val listener = Window.OnFrameMetricsAvailableListener { _, metrics, dropped ->
                reports++
                val deadline = if (Build.VERSION.SDK_INT >= 31) metrics.getMetric(FrameMetrics.DEADLINE) else -1L
                accumulator.record(metrics.getMetric(FrameMetrics.TOTAL_DURATION), deadline, dropped)
            }
            val registered = runCatching { window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper())) }.isSuccess
            if (!registered) {
                timing = "Frame metrics unavailable"
                sampling = false
                return@repeatOnLifecycle
            }
            try {
                repeat(sampleSeconds) {
                    delay(1000L)
                    stayedUnplugged = stayedUnplugged && unplugged()
                    thermal()?.let { peakThermal = maxOf(peakThermal ?: it, it) }
                }
                val elapsed = (android.os.SystemClock.elapsedRealtime() - started).coerceAtLeast(1L) / 1000.0
                val result = accumulator.summary()
                val drain = com.example.core.performance.DeviceMeasurement.netDischargeMah(
                    startCharge, chargeCounter(), stayedUnplugged)
                val frames = if (result.samples == 0) "No rendered frames sampled" else String.format(Locale.US,
                    "Frame samples: %d · mean %.1f ms · p95 %.1f ms · missed reported deadlines %d · dropped reports %d",
                    result.samples, result.meanMs, result.p95Ms, result.overBudget, result.droppedReports)
                timing = frames + String.format(Locale.US,
                    "\nForeground sample %.1f s · window callbacks %.1f/s · peak thermal %s",
                    elapsed, reports/elapsed, peakThermal?.toString() ?: "unavailable") +
                    (drain?.let { String.format(Locale.US,"\nWhole-device net discharge %.2f mAh (not app-only)",it) }
                        ?: "\nNet discharge unavailable or device plugged in")
                sampling = false
            } finally {
                runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "Hide rendering lab" else "Rendering lab & diagnostics", color = accent)
        }
        if (expanded) {
            Text("Parked testing only. Window frame metrics and prior map motion-callback cadence are separate. Neither measures GPU utilization or guarantees displayed FPS.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = {
                report = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}\n" +
                    "Display: ${perf.activeWidth} × ${perf.activeHeight} @ ${perf.activeHz} Hz · map cap ${perf.decision.mapFps} FPS\n" +
                    "Thermal policy: ${perf.thermalStatus} · battery saver: ${perf.batterySaver}\n" +
                    batteryReport(context) + "\n" + "Native window backdrop API: " +
                    (if (Build.VERSION.SDK_INT >= 37 && NativeBackdropGlass.available()) "available (device validation required)" else "not available · layered fallback") +
                    "\n" + com.example.data.maps.MapCacheConfiguration.status + "\n" + timing + "\n" + MapRenderDiagnostics.describe()
            }) { Text("Collect diagnostics", color = accent) }
            if (report.isNotBlank()) {
                Text(report, color = GlassWhite, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    clipboard?.setPrimaryClip(ClipData.newPlainText("LumaNAV diagnostics", report))
                }) { Text("Copy diagnostics", color = accent) }
            }
            Row(Modifier.fillMaxWidth()) {
                TextButton(enabled = parked && !sampling, onClick = { sampleSeconds = 10; sampling = true }) {
                    Text("10 s sample")
                }
                TextButton(enabled = parked && !sampling, onClick = { sampleSeconds = 60; sampling = true }) {
                    Text("60 s sample")
                }
                if (sampling) TextButton(onClick = { sampling = false; timing = "Sample stopped" }) { Text("Stop") }
            }
            if (sampling) Text("Sampling for $sampleSeconds seconds in foreground…", color = TextSecondary,
                style = MaterialTheme.typography.bodySmall)
            Text(timing, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            Text("Live Blender mesh", color = GlassWhite, style = MaterialTheme.typography.titleSmall)
            Text("Actual model geometry with a depth buffer. Foreground preview only; no extra renderer in driving mode.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            TextButton(enabled = eligible, onClick = { meshPreview = !meshPreview; preview = false; effect = false; glassPreview = false }) {
                Text(if (meshPreview) "Close 3D model" else "Open interactive 3D model", color = accent)
            }
            if (eligible && meshPreview) LiveVehicleMeshPreview(Modifier.fillMaxWidth().height(220.dp))
            Text("Live background refraction", color = GlassWhite, style = MaterialTheme.typography.titleSmall)
            Text("Drag the actual GPU source underneath the fixed lens. No screenshots or blurred foreground controls.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            TextButton(enabled = eligible, onClick = { glassPreview = !glassPreview; glassEnabled = false; meshPreview = false; preview = false; effect = false }) {
                Text(if (glassPreview) "Close glass source" else "Open live glass source", color = accent)
            }
            if (eligible && glassPreview) {
                TextButton(onClick = { glassEnabled = !glassEnabled }) { Text(if (glassEnabled) "Lens off" else "Lens on", color = accent) }
                LiveGlassSourcePreview(glassEnabled, Modifier.fillMaxWidth().height(180.dp)) { glassStatus = it }
                Text(glassStatus, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            Text("Experimental live-map lens", color = GlassWhite, style = MaterialTheme.typography.titleSmall)
            Text("Separate demo map, no journey data. Android 13+, hardware acceleration, stationary live GPS, no guidance, cool device and no battery saver or reduced motion. Effect is unvalidated on physical devices.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            if (!eligible) Text("Preview unavailable under current safety or device policy.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            TextButton(enabled = eligible, onClick = { preview = !preview; effect = false; meshPreview = false; glassPreview = false }) {
                Text(if (preview) "Close demo map" else "Open demo map")
            }
            if (preview && eligible) {
                Row(Modifier.fillMaxWidth()) {
                    TextButton(onClick = { effect = !effect }) { Text(if (effect) "Turn lens off" else "Try live lens", color = accent) }
                }
                Text(status, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                NativeMapLibreView(currentLocation = null, routePoints = emptyList(), headingDegrees = 0,
                    accent = accent, modifier = Modifier.fillMaxWidth().height(200.dp),
                    experimentalPreview = true, experimentalRefraction = effect,
                    onPreviewStatus = { status = it })
            }
        }
    }
}
