package com.example.core.performance
import org.junit.Assert.*
import org.junit.Test
class DeviceMeasurementTest {
    @Test fun reportsOnlyValidUnpluggedCounterDifference() {
        assertEquals(2.5, DeviceMeasurement.netDischargeMah(2000000,1997500,true)!!,.0001)
        assertNull(DeviceMeasurement.netDischargeMah(2000000,1997500,false))
        assertNull(DeviceMeasurement.netDischargeMah(100,200,true))
        assertNull(DeviceMeasurement.netDischargeMah(null,100,true))
    }
}
