package com.example.launcher

/** Window width, not device marketing name or reported Android version, controls layout. */
internal object HomeLayoutPolicy {
    fun columns(widthDp: Int): Int = if (widthDp >= 600) 3 else 2

    fun cardHeight(widthDp: Int, heightDp: Int): Int {
        val columns = columns(widthDp)
        val rows = (6 + columns - 1) / columns
        return ((heightDp - 12 * (rows - 1)) / rows).coerceIn(104, 190)
    }
}
