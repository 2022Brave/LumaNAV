package com.example.obd

import org.junit.Assert.*
import org.junit.Test

class ObdReadOnlyProtocolTest {
    @Test fun onlyFixedAdapterSetupAndMode01CommandsAllowed() {
        listOf("ATE0","ATL0","ATS0","ATH0","ATSP0","0100","0120","0140","010C","010D","0105","0104","010F","0111","012F","0142")
            .forEach { assertTrue(it, ObdReadOnlyProtocol.allowed(it)) }
        listOf("04","0902","1003","2E0100","ATSH7E0","ATZ","010C\r04","0101","","atsp0")
            .forEach { assertFalse(it, ObdReadOnlyProtocol.allowed(it)) }
    }

    @Test fun decodeHeaderlessSpacedCompactAndEchoedReplies() {
        assertEquals(1726.0, ObdReadOnlyProtocol.measurement("010C\rSEARCHING...\r41 0C 1A F8\r>", ObdMetric.RPM)!!, 0.001)
        assertEquals(80.0, ObdReadOnlyProtocol.measurement("410D50>", ObdMetric.SPEED)!!, 0.001)
        assertEquals(90.0, ObdReadOnlyProtocol.measurement("41 05 82\r>", ObdMetric.COOLANT)!!, 0.001)
        assertEquals(100.0, ObdReadOnlyProtocol.measurement("4111FF>", ObdMetric.THROTTLE)!!, 0.001)
        assertEquals(13.8, ObdReadOnlyProtocol.measurement("414235E8>", ObdMetric.ECU_VOLTAGE)!!, 0.001)
    }

    @Test fun malformedPartialAndAmbiguousRepliesNeverProduceNumbers() {
        listOf("NO DATA>", "STOPPED>", "410CFF>", "7E804410C1AF8>", "410D50>", "410C1AFZ>",
            "410C0000\r410C1AF8>", "7F0111>", "410C1AF800>")
            .forEach { assertNull(it, ObdReadOnlyProtocol.measurement(it, ObdMetric.RPM)) }
        assertEquals(0.0, ObdReadOnlyProtocol.measurement("410C0000>", ObdMetric.RPM)!!, 0.001)
        assertEquals(1726.0, ObdReadOnlyProtocol.measurement("410C1AF8\r410C1AF8>", ObdMetric.RPM)!!, 0.001)
    }

    @Test fun supportedPidsUseMostSignificantBitFirstAndUnionMultipleEcus() {
        assertEquals(setOf(1, 32), ObdReadOnlyProtocol.supported("410080000001>", 0))
        assertEquals(setOf(1, 2, 32), ObdReadOnlyProtocol.supported("410080000001\r410040000000>", 0))
        assertEquals(setOf(33, 64), ObdReadOnlyProtocol.supported("412080000001>", 0x20))
        assertNull(ObdReadOnlyProtocol.supported("4100800000>", 0))
        assertNull(ObdReadOnlyProtocol.supported("NO DATA>", 0))
    }
}
