package com.example.ui.components

/** Size critical speed numerals from the actual instrument diameter and digit count.
 * Keep a margin for the ring and unit; never wrap the number to another line.
 * Font-scale compensation applies only to the instrument, not general UI text.
 */
internal fun fitSpeedNumerals(diameterDp: Float, glyphs: Int, fontScale: Float, analog: Boolean): Float {
    if (!diameterDp.isFinite() || diameterDp <= 0f) return 1f
    val scale = fontScale.takeIf { it.isFinite() && it > 0f } ?: 1f
    val widthBudget = diameterDp * if (analog) .66f else .92f
    val heightBudget = diameterDp * if (analog) .34f else .48f
    val fitted = minOf(heightBudget, widthBudget / (glyphs.coerceAtLeast(1) * .70f), 96f)
    return (fitted / scale).coerceAtLeast(1f)
}
