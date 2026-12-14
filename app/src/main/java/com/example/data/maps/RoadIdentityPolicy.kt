package com.example.data.maps
internal object RoadIdentityPolicy {
    private val road = Regex("""\b(?:onto|on|towards?)\s+(.+?)(?:[,;.]|$)""", RegexOption.IGNORE_CASE)
    private val highway = Regex("""\b(NH|SH|AH)\s*[-–]?\s*(\d{1,4}[A-Z]?)\b""", RegexOption.IGNORE_CASE)
    fun shield(instruction: String): String? {
        val text = road.find(GuidanceText.withoutLeadingDistance(instruction))?.groupValues?.get(1) ?: return null
        val match = highway.find(text) ?: return null
        return match.groupValues[1].uppercase(java.util.Locale.ROOT) + " " + match.groupValues[2].uppercase(java.util.Locale.ROOT)
    }
}
