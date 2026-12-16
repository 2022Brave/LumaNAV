package com.example.ui.components

/** Restrained premium motion: immediate feedback, controlled transitions, no decorative loops.
 * Adapted from LottieFiles' implementation-agnostic motion design guidance (MIT).
 * Navigation data and control availability must never depend on animation completion.
 */
internal object LumaMotionTiming {
    const val QUICK = 120
    const val STANDARD = 280
    const val REVEAL = 420
    const val EXIT = 160

    fun duration(nominal: Int, reduced: Boolean, constrained: Boolean = false): Int =
        when {
            reduced -> 0
            constrained -> minOf(nominal, QUICK)
            else -> nominal.coerceAtLeast(0)
        }
}
