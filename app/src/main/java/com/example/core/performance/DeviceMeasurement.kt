package com.example.core.performance

/** Battery charge-counter difference is whole-device consumption, not app energy. */
internal object DeviceMeasurement {
    fun netDischargeMah(startMicroAh: Int?, endMicroAh: Int?, remainedUnplugged: Boolean): Double? =
        if (remainedUnplugged && startMicroAh != null && endMicroAh != null &&
            startMicroAh > 0 && endMicroAh > 0 && startMicroAh >= endMicroAh)
            (startMicroAh.toLong() - endMicroAh.toLong()) / 1000.0 else null
}
