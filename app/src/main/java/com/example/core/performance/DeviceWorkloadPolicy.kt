package com.example.core.performance

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/** Classify the runtime API and RAM, not manufacturer labels or marketing versions.
 * A 4 GiB API-28 head unit gets the same workload budget as comparable hardware. */
internal data class DeviceWorkloadSample(
    val sdk: Int,
    val totalRamMiB: Long?,
    val lowRamDevice: Boolean,
    val lowMemory: Boolean?
) {
    val constrained: Boolean
        get() = lowRamDevice || (sdk <= 30 && totalRamMiB != null && totalRamMiB in 1L..4_500L)
}

internal fun readDeviceWorkload(context: Context): DeviceWorkloadSample {
    val am = runCatching { context.getSystemService(ActivityManager::class.java) }.getOrNull()
    val memory = am?.let { manager ->
        runCatching { ActivityManager.MemoryInfo().also(manager::getMemoryInfo) }.getOrNull()
    }
    return DeviceWorkloadSample(
        Build.VERSION.SDK_INT,
        memory?.totalMem?.takeIf { it > 0 }?.div(1024L * 1024L),
        runCatching { am?.isLowRamDevice == true }.getOrDefault(false),
        memory?.lowMemory
    )
}

/** Escalate immediately; wait for sustained recovery before enabling costly effects.
 * Missing OEM memory information never counts as proof of recovery. */
internal class MemoryPressureGuard(private val recoveryMillis: Long = 30_000L) {
    private var limited = false
    private var clearSince: Long? = null
    fun update(lowMemory: Boolean?, now: Long): Boolean {
        when (lowMemory) {
            true -> { limited = true; clearSince = null }
            null -> clearSince = null
            false -> if (limited) {
                val since = clearSince
                if (since == null || now < since) clearSince = now
                else if (now - since >= recoveryMillis) { limited = false; clearSince = null }
            }
        }
        return limited
    }
}
