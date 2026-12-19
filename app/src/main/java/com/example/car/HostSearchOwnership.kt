package com.example.car

/** Main-thread ownership for Android Auto search screens, requests and result rows.
 * Neither a cancelled coroutine nor a callback from a closed template may change the current search. */
internal class HostSearchOwnership {
    private var session = 0L
    private var request = 0L
    internal data class Ticket(val session: Long, val request: Long)

    fun open(): Long {
        invalidate()
        return session
    }
    fun invalidate() { session++; request++ }
    fun currentSession(): Long = session
    fun acceptsSession(expected: Long): Boolean = expected == session
    fun clearRequest() { request++ }
    fun begin(expected: Long): Ticket? =
        if (acceptsSession(expected)) Ticket(session, ++request) else null
    fun accepts(ticket: Ticket): Boolean = ticket.session == session && ticket.request == request
}
