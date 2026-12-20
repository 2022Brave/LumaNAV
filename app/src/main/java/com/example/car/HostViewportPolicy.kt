package com.example.car

/** Surface coordinates are supplied by the host; an empty area means unknown,
 * not an instruction to collapse the map. The visible rectangle wins, with
 * the stable rectangle as a fallback. No device-model assumptions. */
internal class HostViewportPolicy {
    data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int)
    data class Padding(val left: Int, val top: Int, val right: Int, val bottom: Int)

    private var visible: Bounds? = null
    private var stable: Bounds? = null

    fun visible(bounds: Bounds) { visible = bounds }
    fun stable(bounds: Bounds) { stable = bounds }
    fun clear() { visible = null; stable = null }

    fun padding(width: Int, height: Int): Padding? {
        if (width < 2 || height < 2) return null
        fun clipped(bounds: Bounds?): Padding? {
            bounds ?: return null
            val left = bounds.left.coerceIn(0, width)
            val right = bounds.right.coerceIn(0, width)
            val top = bounds.top.coerceIn(0, height)
            val bottom = bounds.bottom.coerceIn(0, height)
            if (right - left < 2 || bottom - top < 2) return null
            return Padding(left, top, width - right, height - bottom)
        }
        return clipped(visible) ?: clipped(stable)
    }
}
