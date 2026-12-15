package com.example.core
import org.junit.Assert.*
import org.junit.Test
class OtaVersionPolicyTest {
    @Test fun numericCodeWinsEvenWhenNamesMatch() {
        assertFalse(OtaVersionPolicy.isObsolete(101, "2.8.0", 100, "2.8.0"))
        assertTrue(OtaVersionPolicy.isObsolete(100, "2.8.0", 100, "2.8.0"))
        assertTrue(OtaVersionPolicy.isNewer(101, "2.8.0", 100, "2.8.0"))
    }
    @Test fun missingNumericCodeUsesSemanticOrderNotPatchAsCode() {
        assertTrue(OtaVersionPolicy.isNewer(null, "2.10.0", 179730759, "2.9.0"))
        assertFalse(OtaVersionPolicy.isNewer(null, "2.7.1", 179730759, "2.8.0"))
        assertFalse(OtaVersionPolicy.isNewer(null, "dev-123", 179730759, "2.8.0"))
    }
}
