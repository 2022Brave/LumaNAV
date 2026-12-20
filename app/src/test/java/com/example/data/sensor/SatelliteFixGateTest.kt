package com.example.data.sensor

import org.junit.Assert.*
import org.junit.Test

class SatelliteFixGateTest {
    @Test fun lateFixCannotReviveDisabledReceiver() {
        val gate = SatelliteFixGate()
        assertEquals(SatelliteTransition.NONE, gate.update(true, 500))
        val old = gate.requestEpoch()
        assertTrue(gate.accepts(490, old))
        assertEquals(SatelliteTransition.DISABLED, gate.update(false, 1000))
        assertFalse(gate.accepts(1100, old))
        assertFalse(gate.accepts(1100))
        assertEquals(SatelliteTransition.REENABLED, gate.update(true, 2000))
        assertFalse(gate.accepts(1999))
        assertFalse(gate.accepts(2100, old))
        assertTrue(gate.accepts(2100, gate.requestEpoch()))
        assertTrue(gate.accepts(2100))
    }

    @Test fun failedVendorAvailabilityReadDoesNotToggleOrInvalidate() {
        val gate = SatelliteFixGate()
        gate.update(true, 100)
        val epoch = gate.requestEpoch()
        assertEquals(SatelliteTransition.NONE, gate.update(null, 200))
        assertEquals(SatelliteTransition.NONE, gate.update(true, 300))
        assertTrue(gate.accepts(250, epoch))
        gate.update(false, 400)
        assertEquals(SatelliteTransition.NONE, gate.update(null, 500))
        assertFalse(gate.accepts(500))
    }
}
