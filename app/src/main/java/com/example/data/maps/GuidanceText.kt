package com.example.data.maps

/** Only strip leading distances. Preserve road names, later instructions and trip summaries. */
internal object GuidanceText {
    private val prefix = Regex(
        """^(?:in\s+)?(\d+(?:[.,]\d+)?\s*(?:km|mi|ft|m))\b\s*[,:·–—-]?\s*""",
        RegexOption.IGNORE_CASE
    )
    fun leadingDistance(text: String): String? = prefix.find(text.trim())?.groupValues?.get(1)?.trim()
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
