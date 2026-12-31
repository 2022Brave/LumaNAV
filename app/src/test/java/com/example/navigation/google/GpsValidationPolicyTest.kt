package com.example.navigation.google

import org.junit.Assert.*
import org.junit.Test

class GpsValidationPolicyTest {
    @Test fun onlyRecentMonotonicFixesAreFresh() {
        assertTrue(GpsValidationPolicy.isFresh(10_000L, 20_000L))
        assertFalse(GpsValidationPolicy.isFresh(9_999L, 20_000L))
        assertFalse(GpsValidationPolicy.isFresh(20_001L, 20_000L))
        assertFalse(GpsValidationPolicy.isFresh(0L, 20_000L))
    }

    @Test fun rejectMockInvalidAndOutOfOrderObservations() {
        assertTrue(GpsValidationPolicy.accept(28.0, 77.0, false, 10_000L, 11_000L, 9_999L))
        assertFalse(GpsValidationPolicy.accept(28.0, 77.0, true, 10_000L, 11_000L, null))
        assertFalse(GpsValidationPolicy.accept(Double.NaN, 77.0, false, 10_000L, 11_000L, null))
        assertFalse(GpsValidationPolicy.accept(28.0, 181.0, false, 10_000L, 11_000L, null))
        assertFalse(GpsValidationPolicy.accept(28.0, 77.0, false, 9_999L, 11_000L, 10_000L))
    }

    @Test fun accuracyMustBeFiniteAndNonnegative() {
        assertEquals(8f, GpsValidationPolicy.accuracy(8f)!!, 0f)
        assertNull(GpsValidationPolicy.accuracy(null))
        assertNull(GpsValidationPolicy.accuracy(Float.NaN))
        assertNull(GpsValidationPolicy.accuracy(Float.POSITIVE_INFINITY))
        assertNull(GpsValidationPolicy.accuracy(-1f))
    }
}
