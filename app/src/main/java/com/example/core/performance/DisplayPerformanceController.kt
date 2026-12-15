package com.example.core.performance

import android.animation.ValueAnimator
import android.os.Build
import android.os.PowerManager
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

data class DisplayPerformanceState(
    val activeWidth: Int = 0,
    val activeHeight: Int = 0,
    val activeHz: Float = 0f,
    val highestSupportedHz: Float = 0f,
    val thermalStatus: Int = -1,
    val batterySaver: Boolean = false,
    val decision: PerformanceDecision = PerformanceDecision()
)

val LocalDisplayPerformance = compositionLocalOf { DisplayPerformanceState() }

private fun android.view.Display.Mode.toSpec() =
    DisplayModeSpec(modeId, physicalWidth, physicalHeight, refreshRate)

private fun Window.applyDisplayRequest(decision: PerformanceDecision) {
    val params = attributes
    val modeId = decision.requestedModeId
    // A mode ID is an explicit resolution + refresh preference. Otherwise request
    // only refresh so Android can retain the user's chosen display resolution.
    val refresh = if (modeId == 0) decision.requestedHz else 0f
    if (params.preferredDisplayModeId != modeId || params.preferredRefreshRate != refresh) {
        params.preferredDisplayModeId = modeId
        params.preferredRefreshRate = refresh
        attributes = params
    }
}

@Suppress("DEPRECATION")
@Composable
fun rememberDisplayPerformance(
    activity: ComponentActivity?,
    profile: PerformanceProfile,
    aod: Boolean
): DisplayPerformanceState {
    var state by remember { mutableStateOf(DisplayPerformanceState()) }
    val thermalGuard = remember(activity) { ThermalRecoveryGuard() }
    LaunchedEffect(activity, profile, aod) {
        val owner = activity ?: return@LaunchedEffect
        val power = owner.getSystemService(PowerManager::class.java)
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                // Cheap foreground-only sampling handles display switches, OEM
                // refresh restrictions, system power saving and thermal changes.
                while (true) {
                    val display = owner.window.decorView.display ?: owner.windowManager.defaultDisplay
                    val current = display.mode.toSpec()
                    val modes = display.supportedModes.map { it.toSpec() }
                    val thermal = if (Build.VERSION.SDK_INT >= 29) power?.currentThermalStatus ?: -1 else -1
                    val saver = power?.isPowerSaveMode == true
                    val reduceMotion = Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled()
                    val effectiveThermal = thermalGuard.update(thermal, android.os.SystemClock.elapsedRealtime())
                    val normal = DisplayPerformancePolicy.decide(profile, current, modes, aod, saver, effectiveThermal, reduceMotion)
                    // Older OEM/head-unit firmware can reject explicit display
                    // mode requests. Keep native resolution and conservative FPS.
                    val decision = if (Build.VERSION.SDK_INT <= 30) normal.copy(
                        requestedModeId = 0, requestedHz = 0f, mapFps = minOf(normal.mapFps, 30),
                        reduceMotion = true, reason = "Legacy display compatibility"
                    ) else normal
                    runCatching { owner.window.applyDisplayRequest(decision) }.onFailure {
                        android.util.Log.w("LumaNAVDisplay", "Display mode request rejected", it)
                    }
                    state = DisplayPerformanceState(
                        activeWidth = current.width, activeHeight = current.height,
                        activeHz = display.refreshRate, highestSupportedHz = modes.maxOfOrNull { it.hz } ?: current.hz,
                        thermalStatus = effectiveThermal, batterySaver = saver, decision = decision
                    )
                    delay(2_000L)
                }
            } finally {
                // Do not leave a fixed-rate request behind in the background.
                runCatching { owner.window.applyDisplayRequest(PerformanceDecision()) }
            }
        }
    }
    return state
}
