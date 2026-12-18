package com.example.data.maps

/**
 * Conservative interpretation of the leading maneuver in provider guidance.
 * Never infer a turn from a street name, destination, or later instruction.
 */
internal enum class ManeuverDirection {
    LEFT, RIGHT, SLIGHT_LEFT, SLIGHT_RIGHT, SHARP_LEFT, SHARP_RIGHT, U_TURN_LEFT, U_TURN_RIGHT, ARRIVAL, STRAIGHT, NORTH, NORTH_EAST, EAST, SOUTH_EAST, SOUTH, SOUTH_WEST, WEST, NORTH_WEST, UNKNOWN
}

internal object ManeuverDirectionPolicy {
    private val turn = Regex(
        """^(?:turn\s+|make\s+a\s+)?(?:(slight|sharp)\s+)?(left|right)\b""",
        RegexOption.IGNORE_CASE
    )
    private val directionalBranch = Regex(
        """^(?:keep|bear|fork|merge|exit|take\s+(?:the\s+)?(?:exit ramp|flyover ramp|exit|ramp))\s+(?:(?:to|on)\s+(?:the\s+)?)?(?:slight(?:ly)?\s+)?(left|right)\b""",
        RegexOption.IGNORE_CASE
    )
    private val uTurn = Regex(
        """^(?:make\s+a\s+|turn\s+)?(left|right)\s+u[\s-]?turn\b""",
        RegexOption.IGNORE_CASE
    )
    private val arrival = Regex("""^(?:you\s+have\s+arrived|arriv(?:e|ed)\s+at|destination\s+reached)\b""", RegexOption.IGNORE_CASE)
    private val straight = Regex(
        """^(?:continue|go|head)\s+straight\b""",
        RegexOption.IGNORE_CASE
    )
    private val cardinal = Regex("""^(?:head|go|proceed)\s+(north(?:east|west)?|south(?:east|west)?|east|west)\b""", RegexOption.IGNORE_CASE)
    private val ambiguousTail = Regex(
        """^\s+(?:or|u[\s-]?turn)\b""",
        RegexOption.IGNORE_CASE
    )

    private val roundabout = Regex(
        """^(?:(?:at|enter|enter the|exit|leave|approach|approaching|continue (?:through|around))\s+(?:the\s+)?(?:roundabout|traffic circle)\b|(?:the\s+)?(?:roundabout|traffic circle)\b|take\s+(?:the\s+)?(?:\d+(?:st|nd|rd|th)?|first|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth)\s+exit\s+(?:at|from|of)\s+(?:the\s+)?(?:roundabout|traffic circle)\b)""",
        RegexOption.IGNORE_CASE)
    private val exitNumber = Regex("""\b(?:take\s+(?:the\s+)?|exit\s+(?:number\s+)?)(\d{1,2}(?:st|nd|rd|th)?|first|second|third|fourth|fifth|sixth|seventh|eighth|ninth|tenth)(?:\s+exit\b|\b)""", RegexOption.IGNORE_CASE)
    private val ordinalWords = listOf("first","second","third","fourth","fifth","sixth","seventh","eighth","ninth","tenth")
    fun circleInstruction(exit: Int?, target: String): String {
        val action = if (exit != null && exit in 1..20)
            "At the roundabout, take exit $exit" else "Enter the roundabout"
        return action + target
    }

    fun isRoundabout(instruction: String): Boolean = roundabout.containsMatchIn(GuidanceText.withoutLeadingDistance(instruction))
    fun roundaboutExit(instruction: String): Int? {
        if (!isRoundabout(instruction)) return null
        val text = GuidanceText.withoutLeadingDistance(instruction).substringBefore(" · ")
            .substringBefore(" then ").substringBefore(" onto ")
        val match = exitNumber.find(text) ?: return null
        val raw = match.groupValues[1].lowercase()
        return (raw.takeWhile { it.isDigit() }.toIntOrNull() ?: (ordinalWords.indexOf(raw) + 1)).takeIf { it in 1..20 }
    }

    fun resolve(instruction: String, active: Boolean = true): ManeuverDirection {
        if (!active) return ManeuverDirection.UNKNOWN
        val text = GuidanceText.withoutLeadingDistance(instruction)
        if (arrival.containsMatchIn(text)) return ManeuverDirection.ARRIVAL
        uTurn.find(text)?.let {
            if (ambiguousTail.containsMatchIn(text.substring(it.range.last + 1))) return ManeuverDirection.UNKNOWN
            return if (it.groupValues[1].equals("left", true)) ManeuverDirection.U_TURN_LEFT else ManeuverDirection.U_TURN_RIGHT
        }
        directionalBranch.find(text)?.let {
            if (ambiguousTail.containsMatchIn(text.substring(it.range.last + 1))) return ManeuverDirection.UNKNOWN
            return if (it.groupValues[1].equals("left", true)) ManeuverDirection.SLIGHT_LEFT else ManeuverDirection.SLIGHT_RIGHT
        }
        val match = turn.find(text)
        if (match != null) {
            // A bare Left/Right may be a street name; require a maneuver qualifier.
            if (match.value.equals("left", true) || match.value.equals("right", true)) return ManeuverDirection.UNKNOWN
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
