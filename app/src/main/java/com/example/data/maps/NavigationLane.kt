package com.example.data.maps

import org.json.JSONArray

/** Provider lane order is preserved; only explicit valid/active directions are highlighted. */
data class NavigationLane(val directions: String, val valid: Boolean, val active: Boolean)

internal fun parseValhallaLanes(lanes: JSONArray?): List<NavigationLane> {
    if (lanes == null || lanes.length() !in 1..8) return emptyList()
    val arrows = listOf(2 to "↑", 4 to "↰", 8 to "←", 16 to "↖", 32 to "↗",
        64 to "→", 128 to "↱", 256 to "↶", 512 to "↖", 1024 to "↗")
    val knownMask = arrows.fold(0) { mask, item -> mask or item.first }
    val parsed = mutableListOf<NavigationLane>()
    for (i in 0 until lanes.length()) {
        val item = lanes.optJSONObject(i) ?: return emptyList()
        val possible = item.optInt("directions", 0)
        val valid = item.optInt("valid", 0)
        val active = item.optInt("active", 0)
        if (possible <= 0 || (possible and knownMask.inv()) != 0 ||
            (valid and possible.inv()) != 0 || (active and possible.inv()) != 0) return emptyList()
        val recommended = if (active != 0) active else if (valid != 0) valid else possible
        val glyphs = arrows.filter { (recommended and it.first) != 0 }.joinToString("") { it.second }
        if (glyphs.isEmpty()) return emptyList()
        parsed.add(NavigationLane(glyphs, valid != 0 || active != 0, active != 0))
    }
    return parsed.takeIf { it.any { lane -> lane.valid } }.orEmpty()
}
