package com.example.ui.components

internal enum class MapDiagnosticKind { NORMAL, AOD, PREVIEW, HUD, HOST }
internal enum class MapDiagnosticEvent { CREATED, DISPOSED, STYLE_REQUEST, STYLE_READY, FAILURE, TIMEOUT, AUTO_RETRY, ROUTE_ONLY_REQUEST, ROUTE_ONLY_READY, RECONNECT_RETRY, MARKER_FAILURE }

/** Process-local aggregate counters. No map coordinates, routes, user data or network logging. */
internal class MapDiagnosticCounters {
    private val counts = Array(MapDiagnosticKind.entries.size) { LongArray(MapDiagnosticEvent.entries.size) }
    @Synchronized fun record(kind: MapDiagnosticKind, event: MapDiagnosticEvent) {
        val row = counts[kind.ordinal]
        if (row[event.ordinal] < Long.MAX_VALUE) row[event.ordinal]++
    }
    @Synchronized fun snapshot(kind: MapDiagnosticKind): List<Long> = counts[kind.ordinal].toList()
    @Synchronized fun describe(): String = MapDiagnosticKind.entries.joinToString("\n") { kind ->
        val row = counts[kind.ordinal]
        "${kind.name}: " + MapDiagnosticEvent.entries.joinToString(" · ") { "${it.name.lowercase()}=${row[it.ordinal]}" }
    }
}
internal object MapRenderDiagnostics {
    private val counters = MapDiagnosticCounters()
    fun record(kind: MapDiagnosticKind, event: MapDiagnosticEvent) = counters.record(kind, event)
    private val cadence = arrayOfNulls<MapCadenceSummary>(MapDiagnosticKind.entries.size)
    @Synchronized fun recordCadence(kind: MapDiagnosticKind, sample: MapCadenceSummary) {
        cadence[kind.ordinal] = sample
    }
    @Synchronized fun describe(): String = counters.describe() + "\n" +
        MapDiagnosticKind.entries.joinToString("\n") { kind ->
            val value = cadence[kind.ordinal]
            if (value == null) "${kind.name} motion cadence: not sampled" else
                java.lang.String.format(java.util.Locale.US,
                    "%s motion callbacks: %.1f/s · p95 interval %.1f ms · %d intervals",
                    kind.name, value.callbacksPerSecond, value.p95Ms, value.intervals)
        }
}
