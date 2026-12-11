package com.example.data.maps

/**
 * Conservative interpretation of the leading maneuver in provider guidance.
 * Never infer a turn from a street name, destination, or later instruction.
 */
internal enum class ManeuverDirection {
    LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, SHARP_LEFT, SHARP_RIGHT, STRAIGHT, NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST, UNKNOWN
}

internal object ManeuverDirectionPolicy {
    private val distancePrefix = Regex(
        """^(?:in\s+)?\d+(?:[.,]\d+)?\s*(?:km|m|mi|ft)\s*[,:·-]?\s*""",
        RegexOption.IGNORE_CASE
    )
    private val turn = Regex(
        """^(?:turn|make\s+a)\s+(?:(slight|sharp)\s+)?(left|right)\b""",
        RegexOption.IGNORE_CASE
    )
    private val straight = Regex(
        """^(?:continue|go|head)\s+straight\b""",
        RegexOption.IGNORE_CASE
    )
    private val cardinal = Regex("""^(?:head|go|proceed)\s+(north(?:east|west)?|south(?:east|west)?|east|west)\b""", RegexOption.IGNORE_CASE)
    private val ambiguousTail = Regex(
        """^\s+(?:or|u[\s-]?turn)\b""",
        RegexOption.IGNORE_CASE
    )

    fun resolve(instruction: String, active: Boolean = true): ManeuverDirection {
        if (!active) return ManeuverDirection.UNKNOWN
        val text = instruction.trim().replaceFirst(distancePrefix, "")
        val match = turn.find(text)
        if (match != null) {
            if (ambiguousTail.containsMatchIn(text.substring(match.range.last + 1))) {
                return ManeuverDirection.UNKNOWN
            }
            val left = match.groupValues[2].equals("left", ignoreCase = true)
            return when (match.groupValues[1].lowercase()) {
                "slight" -> if (left) ManeuverDirection.SLIGHT_LEFT else ManeuverDirection.SLIGHT_RIGHT
                "sharp" -> if (left) ManeuverDirection.SHARP_LEFT else ManeuverDirection.SHARP_RIGHT
                else -> if (left) ManeuverDirection.LEFT else ManeuverDirection.RIGHT
            }
        }
        if (straight.containsMatchIn(text)) return ManeuverDirection.STRAIGHT
        val direction = cardinal.find(text)
        if (direction != null && !ambiguousTail.containsMatchIn(text.substring(direction.range.last + 1))) {
            return when (direction.groupValues[1].lowercase()) {
                "north" -> ManeuverDirection.NORTH
                "northeast" -> ManeuverDirection.NORTH_EAST
                "east" -> ManeuverDirection.EAST
                "southeast" -> ManeuverDirection.SOUTH_EAST
                "south" -> ManeuverDirection.SOUTH
                "southwest" -> ManeuverDirection.SOUTH_WEST
                "west" -> ManeuverDirection.WEST
                "northwest" -> ManeuverDirection.NORTH_WEST
                else -> ManeuverDirection.UNKNOWN
            }
        }
        return ManeuverDirection.UNKNOWN
    }
}
