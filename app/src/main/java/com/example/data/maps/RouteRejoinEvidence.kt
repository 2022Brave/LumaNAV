package com.example.data.maps

/** Cancel only a queued retry when distinct fresh fixes prove that the retained route
 * is usable again. Never cancel an in-flight provider request or a user route choice. */
internal class RouteRejoinEvidence {
    private var first: Long? = null
    fun observe(confirmed: Boolean, now: Long): Boolean {
        if (!confirmed || now < 0) { reset(); return false }
        val previous = first
        if (previous == null || now < previous || now - previous > 5000L) {
            first = now
            return false
        }
        if (now - previous < 1000L) return false
        reset()
        return true
    }
    fun reset() { first = null }
}
