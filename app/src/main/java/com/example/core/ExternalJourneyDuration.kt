package com.example.core

/** Parse explicit duration tokens in one summary line, not a distance in metres. */
internal object ExternalJourneyDuration {
    private val hours = Regex("""(?<![\d.,+−-])\b(\d+)\s*(?:hours?|hrs?|h)(?=\s|\d|[·,;]|$)""", RegexOption.IGNORE_CASE)
    private val minutes = Regex("""(?<![\d.,+−-])\b(\d+)\s*(?:minutes?|mins?)(?=\s|[·,;]|$)""", RegexOption.IGNORE_CASE)
    private val shortAfterHour = Regex("""^\s*(\d+)\s*m(?=\s|[·,;]|$)""", RegexOption.IGNORE_CASE)
    fun parse(lines: List<String>): Int? {
        for (line in lines) {
            val h = hours.find(line)
            if (h != null) {
                val hour = h.groupValues[1].toIntOrNull()?.takeIf { it in 0..168 } ?: continue
                val tail = line.substring(h.range.last + 1)
                val min = minutes.find(tail) ?: shortAfterHour.find(tail)
                val m = if (min == null) 0 else min.groupValues[1].toIntOrNull()?.takeIf { it in 0..59 } ?: continue
                return hour * 60 + m
            }
            val min = minutes.find(line) ?: continue
            val value = min.groupValues[1].toIntOrNull()?.takeIf { it in 0..10080 } ?: continue
            return value
        }
        return null
    }
}
