package com.example.core.cockpit

import com.example.data.model.DriveLayoutStyle

/** Screen constraints, not device model names, choose the space-efficient arrangement.
 * A temporary compact fallback never replaces the saved layout preference. */
internal object DriveLayoutPolicy {
    fun effective(style: DriveLayoutStyle, widthDp: Float, heightDp: Float): DriveLayoutStyle {
        if (!widthDp.isFinite() || !heightDp.isFinite() || widthDp <= 0f || heightDp <= 0f)
            return DriveLayoutStyle.HORIZON
        val largePanels = when (style) {
            DriveLayoutStyle.ARC, DriveLayoutStyle.SPORT, DriveLayoutStyle.GLASS -> true
            else -> false
        }
        return if (largePanels && (widthDp < 280f || heightDp < 220f))
            DriveLayoutStyle.HORIZON else style
    }

    fun sideBySide(wide: Boolean, widthDp: Float, heightDp: Float): Boolean =
        wide && widthDp >= 500f && heightDp >= 220f

    fun speedWidthFraction(style: DriveLayoutStyle): Float = when (style) {
        DriveLayoutStyle.ARC -> .36f
        DriveLayoutStyle.SPORT -> .45f
        else -> .30f
    }
}
