package com.example.core.cockpit

import com.example.data.model.VehicleTelemetry

internal data class CarProjectionSnapshot(
    val navigating: Boolean,
    val source: String?,
    val position: Pair<Double, Double>?,
    val bearing: Int?,
    val speedKmh: Int?,
    val instruction: String?,
    val turnDistance: String?,
    val eta: String?,
    val remainingKm: Float?,
    val route: List<Pair<Double, Double>>,
    val remainingMinutes: Int? = null,
    val destinationName: String? = null,
    val routeProgressFraction: Double = 0.0,
    val retainedBearing: Int? = null
)

/** Read-only host contract. Never synthesize geometry or publish an untrusted position. */
internal object CarProjectionPolicy {
    private fun valid(p: Pair<Double, Double>) =
        p.first.isFinite() && p.second.isFinite() && p.first in -90.0..90.0 && p.second in -180.0..180.0

    fun snapshot(navigating: Boolean, external: Boolean, source: String?,
        location: Pair<Double, Double>?, fixElapsed: Long?, now: Long,
        telemetry: VehicleTelemetry, route: List<Pair<Double, Double>>,
        routeProgressFraction: Double = 0.0): CarProjectionSnapshot {
        val live = telemetry.hasTrustedMapPosition && fixElapsed != null &&
            now - fixElapsed in 0L..10_000L
        val position = location?.takeIf { live && valid(it) }
        val guidance = ProjectionGuidancePolicy.resolve(navigating, external, source,
            telemetry.nextTurnInstruction, telemetry.nextTurnDistanceLabel)
        val show = guidance.showManeuver && (external || position != null)
        val journey = navigating && (external || position != null) &&
            !source.equals("External sync interrupted", true) &&
            !telemetry.nextTurnInstruction.equals("Rechecking route position", true) &&
            (external || guidance.showManeuver)
        val speed = telemetry.speedKmh.takeIf { telemetry.reliableSpeed && telemetry.isLiveGpsActive &&
            !telemetry.isLocationFallback && telemetry.speedFixElapsedMillis >= 0 &&
            now - telemetry.speedFixElapsedMillis in 0L..10_000L && it in 0..300 }
        val nativeRoute = if (navigating && !external && route.size >= 2 && route.all(::valid)) route.toList() else emptyList()
        return CarProjectionSnapshot(navigating, source, position,
            telemetry.headingDegrees.takeIf { position != null && telemetry.hasLiveTravelBearing && it in 0..359 },
            speed, telemetry.nextTurnInstruction.takeIf { show }, guidance.distance.takeIf { show },
            telemetry.etaTimeLabel.takeIf { journey && it.isNotBlank() && it != "--:--" },
            telemetry.remainingDistanceKm.takeIf { journey && it.isFinite() && it > 0f },
            nativeRoute,
            telemetry.remainingMinutes.takeIf { journey && it > 0 },
            routeProgressFraction = if (nativeRoute.isEmpty()) 0.0 else routeProgressFraction,
            retainedBearing = telemetry.lastTravelBearingDegrees?.takeIf { position != null && it in 0..359 })
    }
}
