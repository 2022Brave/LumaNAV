package com.example.core

import com.example.data.maps.GuidanceText

/** Parse only explicit turn fields. A secondary expanded step is never preferred to a
 * primary collapsed maneuver. Summary distances never become turn distances. */
internal object ExternalTurnFields {
    data class Turn(val instruction: String?, val distance: String?)
    // Require a driving instruction, rather than generic application CTAs.
    private val maneuver = Regex("""^(?:turn(?:ing)?\s+(?:(?:slightly|sharply)\s+)?(?:left|right|back|around|onto|towards?)|(?:slight(?:ly)?|sharp(?:ly)?|keep|bear)\s+(?:left|right)|merge(?:\s+(?:left|right|onto|into|with)|$)|exit(?:\s+(?:left|right|onto|at|\d+)|$)|continue(?:\s+(?:straight|on|onto|along|towards?|for)|$)|head\s+(?:north(?:[- ]?east|[- ]?west)?|south(?:[- ]?east|[- ]?west)?|east|west|straight|towards?)|(?:at the )?roundabout|u-turn|make\s+(?:a\s+)?(?:u-turn|left turn|right turn)|arriv(?:e|ing)\s+(?:at|on)|arrived(?:\s+at|$)|take\s+(?:(?:the|a)\s+)?(?:(?:\d+(?:st|nd|rd|th)?|first|second|third|fourth|next)\s+)?(?:exit|ramp|left|right|u-turn)|go straight|stay on|follow\s+(?:signs|the road)|left turn|right turn|use the ramp|enter\s+(?:the\s+)?(?:roundabout|ramp|motorway|highway))\b""", RegexOption.IGNORE_CASE)
    private val secondary = Regex("""^(?:then|after that|next step)\b""", RegexOption.IGNORE_CASE)
    private val generic = Regex("""^head\s+""", RegexOption.IGNORE_CASE)
    private val summary = Regex("""\b(?:remaining|ETA|arrival)\b|\bleft\s*(?:[·,;]|$)""", RegexOption.IGNORE_CASE)
    private val trailing = Regex("""\s*[·,;–—-]\s*(${GuidanceText.distancePattern})\s*$""", RegexOption.IGNORE_CASE)
    private val trailingIn = Regex("""\s+in\s+(${GuidanceText.distancePattern})\s*$""", RegexOption.IGNORE_CASE)
    fun resolve(title: String, text: String, bigText: String, extraLines: List<String>): Turn {
        fun parse(line: String): Turn? {
            val normalized = line.trim()
            if (secondary.containsMatchIn(normalized)) return null
            val prefix = GuidanceText.leadingDistance(normalized)
            val stripped = GuidanceText.withoutLeadingDistance(normalized)
            if (!maneuver.containsMatchIn(stripped)) return null
            val suffix = trailing.find(stripped) ?: trailingIn.find(stripped)
            val instruction = if (suffix != null) stripped.substring(0, suffix.range.first).trim() else stripped
            return Turn(instruction, prefix ?: suffix?.groupValues?.get(1)?.let(GuidanceText::normalizeDistance))
        }
        val collapsed = listOf(title, text).flatMap { it.lineSequence().map(String::trim).filter(String::isNotBlank).toList() }
        val expanded = (listOf(bigText) + extraLines).flatMap { it.lineSequence().map(String::trim).filter(String::isNotBlank).toList() }
        val primary = collapsed.mapNotNull { parse(it) }
        val explicit = primary.firstOrNull { it.distance != null && !generic.containsMatchIn(it.instruction.orEmpty()) }
            ?: primary.firstOrNull { !generic.containsMatchIn(it.instruction.orEmpty()) }
            ?: primary.firstOrNull()
        val expandedPrimary = expanded.firstNotNullOfOrNull { parse(it) }
        // If the provider repeats the same primary maneuver in expanded text,
        // recover its missing distance only from that exact instruction.
        val selected = explicit?.let { primaryTurn ->
            val repeatedDistance = expanded.mapNotNull { parse(it) }
                .filter { it.instruction.equals(primaryTurn.instruction, ignoreCase = true) }
                .mapNotNull { it.distance }.distinct().singleOrNull()
            primaryTurn.copy(distance = primaryTurn.distance ?: repeatedDistance)
        } ?: expandedPrimary
            ?: return Turn(null, null)
        val standalone = collapsed.mapNotNull { line ->
            val dist = GuidanceText.leadingDistance(line)
            dist?.takeIf { GuidanceText.withoutLeadingDistance(line).isBlank() && !summary.containsMatchIn(line) }
        }.distinct().singleOrNull()
        return selected.copy(distance = selected.distance ?: standalone.takeIf { explicit != null })
    }
}

internal data class ExternalNavigationCandidate(val key: String, val navigation: GoogleMapsLiveNavigation)

internal object ExternalNavigationSelection {
    fun select(candidates: List<ExternalNavigationCandidate>, currentKey: String?, postedKey: String?): ExternalNavigationCandidate? {
        val selected = selectTurn(candidates, currentKey, postedKey) ?: return null
        val turn = selected.navigation
        val eta = turn.etaTimeLabel ?: return selected
        if (turn.remainingDistanceKm != null && turn.remainingMinutes != null) return selected
        val summary = candidates.asSequence().filter { it.key != selected.key }.map { it.navigation }
            .filter { it.packageName == turn.packageName && it.turnInstruction == "Waiting for instruction" &&
                it.etaTimeLabel == eta && kotlin.math.abs(it.updatedAtMs - turn.updatedAtMs) <= 15_000L }
            .maxByOrNull { it.updatedAtMs } ?: return selected
        return selected.copy(navigation = turn.copy(
            remainingDistanceKm = turn.remainingDistanceKm ?: summary.remainingDistanceKm,
            remainingMinutes = turn.remainingMinutes ?: summary.remainingMinutes))
    }
    private fun selectTurn(candidates: List<ExternalNavigationCandidate>, currentKey: String?, postedKey: String?): ExternalNavigationCandidate? {
        val current = candidates.firstOrNull { it.key == currentKey }
        val posted = candidates.firstOrNull { it.key == postedKey }
        fun hasTurn(c: ExternalNavigationCandidate) = c.navigation.turnInstruction != "Waiting for instruction"
        // Prefer an actual updated maneuver, not a separate summary notification.
        if (posted != null && (posted.key == currentKey || hasTurn(posted)) &&
            (current == null || posted.navigation.updatedAtMs >= current.navigation.updatedAtMs)) return posted
        if (current != null) return current
        return candidates.filter { hasTurn(it) }.maxByOrNull { it.navigation.updatedAtMs }
            ?: candidates.maxByOrNull { it.navigation.updatedAtMs }
    }
}
