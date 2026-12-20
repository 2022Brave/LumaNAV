package com.example.core

/** Read explicitly attributed whole-journey distances, never a bare "m"
 * duration or an isolated next-turn distance. Metric values are preferred
 * as published; miles are converted, not rounded into synthetic guidance. */
internal object ExternalJourneyDistance {
    private val longUnits = Regex("""(?<![\d.,+−-])\b(\d+(?:[.,]\d+)?)\s*(kilometres?|kilometers?|km|miles?|mi)\b""", RegexOption.IGNORE_CASE)
    private val metresAfter = Regex("""(?<![\d.,+−-])\b(\d+(?:[.,]\d+)?)\s*(metres?|meters?|m)\s+(?:remaining|left|to (?:destination|arrival))\b""", RegexOption.IGNORE_CASE)
    private val metresBefore = Regex("""\b(?:remaining distance|distance left)\s*(?:[:·]\s*|-\s+)?(\d+(?:[.,]\d+)?)\s*(metres?|meters?|m)\b""", RegexOption.IGNORE_CASE)
    private val hourBefore = Regex("""\b\d+\s*(?:hours?|hrs?|h)\s*$""", RegexOption.IGNORE_CASE)

    private fun numericValue(raw: String): Float? {
        // With no provider locale, 1,234 or 1.234 can describe a decimal
        // or a thousands group. Do not silently reinterpret either as a trip.
        val separator = raw.indexOfFirst { it == ',' || it == '.' }
        if (separator > 0 && raw.length - separator - 1 == 3 &&
            raw.substring(0, separator).length <= 3 && raw.substring(0, separator).toIntOrNull() != 0) return null
        return raw.replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f }
    }

    fun parse(lines: List<String>): Float? {
        for (line in lines) {
            val distance = longUnits.find(line)
            if (distance != null) {
                val value = numericValue(distance.groupValues[1]) ?: continue
                val km = if (distance.groupValues[2].startsWith("mi", true)) value * 1.609344f else value
                if (km.isFinite() && km >= 0f) return km
            }
            val metres = metresBefore.find(line) ?: metresAfter.find(line) ?: continue
            // "1h 05m left" describes time, not a five-metre journey.
            if (hourBefore.containsMatchIn(line.substring(0, metres.range.first))) continue
            val value = numericValue(metres.groupValues[1])
            if (value != null && value.isFinite() && value >= 0f) return value / 1000f
        }
        return null
    }
}
