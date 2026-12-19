package com.example.car

import org.junit.Assert.*
import org.junit.Test

class HostSearchOwnershipTest {
    @Test fun newerQueryRejectsOldCompletionEvenForSameText() {
        val ownership = HostSearchOwnership()
        val session = ownership.open()
        val old = ownership.begin(session)!!
        val latest = ownership.begin(session)!!
        assertFalse(ownership.accepts(old))
        assertTrue(ownership.accepts(latest))
    }
    @Test fun typingOrBlankSubmissionInvalidatesRowsAndLoading() {
        val ownership = HostSearchOwnership()
        val session = ownership.open()
        val old = ownership.begin(session)!!
        ownership.clearRequest()
        assertFalse(ownership.accepts(old))
        assertTrue(ownership.acceptsSession(session))
    }
    @Test fun closeAndReopenRejectsOldTemplateAndResult() {
        val ownership = HostSearchOwnership()
        val oldSession = ownership.open()
        val old = ownership.begin(oldSession)!!
        ownership.invalidate()
        assertFalse(ownership.acceptsSession(oldSession))
        assertFalse(ownership.accepts(old))
        val newSession = ownership.open()
        assertNull(ownership.begin(oldSession))
        assertTrue(ownership.accepts(ownership.begin(newSession)!!))
    }
}
