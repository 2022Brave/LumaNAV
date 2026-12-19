package com.example.data.maps

/** Only strip leading distances. Preserve road names, later instructions and trip summaries. */
internal object GuidanceText {
    internal const val distancePattern = """\d+(?:[.,]\d+)?[\s\u00a0\u202f]*(?:kilometres?|kilometers?|metres?|meters?|miles?|feet|foot|km|mi|ft|m)\b"""
    private val prefix = Regex(
        """^(?:in[\s\u00a0\u202f]+)?($distancePattern)[\s\u00a0\u202f]*[,:·–—-]?[\s\u00a0\u202f]*""",
        RegexOption.IGNORE_CASE
    )
    private val distance = Regex("""^(\d+(?:[.,]\d+)?)[\s\u00a0\u202f]*([a-z]+)$""", RegexOption.IGNORE_CASE)
    internal fun normalizeDistance(label: String): String? {
        val parts = distance.matchEntire(label.trim())?.groupValues ?: return null
        val unit = when (parts[2].lowercase(java.util.Locale.ROOT)) {
            "km", "kilometre", "kilometres", "kilometer", "kilometers" -> "km"
            "m", "metre", "metres", "meter", "meters" -> "m"
            "mi", "mile", "miles" -> "mi"
            "ft", "feet", "foot" -> "ft"
            else -> return null
        }
        return parts[1] + " " + unit
    }
    fun leadingDistance(text: String): String? = prefix.find(text.trim())?.groupValues?.get(1)?.let(::normalizeDistance)
    fun withoutLeadingDistance(text: String): String {
        var result = text.trim()
        // Remove duplicated display prefixes only, not arbitrary numbers in a road name.
        repeat(3) {
            val match = prefix.find(result) ?: return result
            result = result.substring(match.range.last + 1).trim()
        }
        return result
    }
    fun combined(distance: String, instruction: String): String {
        val clean = withoutLeadingDistance(instruction)
        val label = distance.trim().takeUnless { it.isEmpty() || it == "--" || it == "—" } ?: leadingDistance(instruction)
        return listOfNotNull(label, clean.takeIf { it.isNotBlank() }).joinToString(" · ")
    }
}
