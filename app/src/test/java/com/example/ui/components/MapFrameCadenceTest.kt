package com.example.ui.components
import org.junit.Assert.*
import org.junit.Test

class MapFrameCadenceTest {
    @Test fun activeIntervalsAreMeasuredAndIdleGapExcluded() {
        val cadence = MapFrameCadence()
        cadence.open(1_000_000_000L, 1000)
        repeat(11) { assertNull(cadence.record(1_000_000_000L + it * 20_000_000L)) }
        assertNull(cadence.record(4_000_000_000L))
        cadence.open(4_000_000_000L, 1000)
        repeat(11) { assertNull(cadence.record(4_000_000_000L + it * 20_000_000L)) }
        val result = cadence.stop()!!
        assertEquals(20, result.intervals)
        assertEquals(50.0, result.callbacksPerSecond, 0.01)
        assertEquals(20.0, result.p95Ms, 0.01)
        assertNull(cadence.record(5_000_000_000L))
    }
    @Test fun idleOrShortSampleDoesNotReportMisleadingFps() {
        val cadence = MapFrameCadence()
        assertNull(cadence.record(1_000_000_000L))
        cadence.open(2_000_000_000L, 500)
        cadence.record(2_000_000_000L)
        cadence.record(2_020_000_000L)
        assertNull(cadence.stop())
    }
}
