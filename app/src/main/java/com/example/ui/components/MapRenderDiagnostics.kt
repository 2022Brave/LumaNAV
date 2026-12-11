package com.example.ui.components

internal enum class MapDiagnosticKind { NORMAL, AOD, PREVIEW }
internal enum class MapDiagnosticEvent { CREATED, DISPOSED, STYLE_REQUEST, STYLE_READY, FAILURE, TIMEOUT, AUTO_RETRY, ROUTE_ONLY_REQUEST, ROUTE_ONLY_READY, RECONNECT_RETRY }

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
    fun describe() = counters.describe()
}
