package com.example.ui.components

import org.junit.Assert.*
import org.junit.Test

class MapDiagnosticCountersTest {
    @Test fun separateAmbientAndPreviewCounters() {
        val counters = MapDiagnosticCounters()
        counters.record(MapDiagnosticKind.AOD, MapDiagnosticEvent.FAILURE)
        counters.record(MapDiagnosticKind.PREVIEW, MapDiagnosticEvent.STYLE_READY)
        assertEquals(1L, counters.snapshot(MapDiagnosticKind.AOD)[MapDiagnosticEvent.FAILURE.ordinal])
        assertEquals(0L, counters.snapshot(MapDiagnosticKind.NORMAL)[MapDiagnosticEvent.FAILURE.ordinal])
        assertEquals(0L, counters.snapshot(MapDiagnosticKind.AOD)[MapDiagnosticEvent.STYLE_READY.ordinal])
        assertTrue(counters.describe().contains("PREVIEW"))
    }
}
