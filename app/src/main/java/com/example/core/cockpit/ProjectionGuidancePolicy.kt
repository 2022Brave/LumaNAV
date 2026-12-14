package com.example.core.cockpit

/** Projection-only presentation; cannot mutate a navigation engine or synthesize a route. */
internal object ProjectionGuidancePolicy {
    data class Presentation(val showManeuver: Boolean, val distance: String?, val status: String)
    fun resolve(navigating: Boolean, external: Boolean, source: String?, instruction: String,
        distance: String?): Presentation {
        if (!navigating) return Presentation(false, null, "NO ACTIVE ROUTE")
        if (external && (source.equals("External sync interrupted", true) ||
            instruction.equals("Waiting for navigation app", true))) {
            return Presentation(false, null, "WAITING FOR NAVIGATION APP")
        }
        if (external && instruction.equals("Waiting for instruction", true)) {
            return Presentation(false, null, "WAITING FOR NEXT TURN")
        }
        if (!external && instruction.equals("Rechecking route position", true)) {
            return Presentation(false, null, "RECHECKING ROUTE POSITION")
        }
        val validDistance = distance?.trim()?.takeIf { it.isNotBlank() && it !in setOf("--", "—") }
        val status = if (external) source?.takeIf { it.isNotBlank() } ?: "EXTERNAL GUIDANCE" else "GUIDANCE"
        return Presentation(instruction.isNotBlank(), validDistance, status)
    }
}
