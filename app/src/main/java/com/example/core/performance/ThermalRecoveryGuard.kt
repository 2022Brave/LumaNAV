package com.example.core.performance

/** Heat escalation is immediate; cooling must remain stable before raising GPU load. */
internal class ThermalRecoveryGuard(private val recoveryMillis: Long = 30_000L) {
    private var effective = -1
    private var candidate = -1
    private var candidateSince = 0L
    fun update(status: Int, now: Long): Int {
        if (status < 0) {
            candidate = -1
            return effective
        }
        if (status >= effective) {
            effective = status
            candidate = -1
        } else if (status != candidate) {
            candidate = status
            candidateSince = now
        } else if (now - candidateSince >= recoveryMillis) {
            effective = status
            candidate = -1
        }
        return effective
    }
}
