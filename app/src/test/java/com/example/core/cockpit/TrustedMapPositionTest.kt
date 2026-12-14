package com.example.core.cockpit

import com.example.data.model.VehicleTelemetry
import org.junit.Assert.*
import org.junit.Test

class TrustedMapPositionTest {
    @Test fun accurateLivePositionIsIndependentOfSpeed() {
        assertTrue(VehicleTelemetry(isLiveGpsActive = true, gpsAccuracyMeters = 10f,
            reliableSpeed = false).hasTrustedMapPosition)
    }
    @Test fun staleOrImprecisePositionCannotClaimLiveMarker() {
        assertFalse(VehicleTelemetry(isLiveGpsActive = true, gpsAccuracyMeters = 90f,
            reliableSpeed = true).hasTrustedMapPosition)
        assertFalse(VehicleTelemetry(isLiveGpsActive = true, gpsAccuracyMeters = Float.NaN).hasTrustedMapPosition)
        assertFalse(VehicleTelemetry(isLiveGpsActive = true, gpsAccuracyMeters = 10f, isLocationFallback = true).hasTrustedMapPosition)
    }
}
