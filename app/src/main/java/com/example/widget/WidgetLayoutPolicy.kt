package com.example.widget
internal enum class WidgetLayout { TRANSPORT, COMPACT, EXPANDED }
internal object WidgetLayoutPolicy {
    fun choose(widthDp: Int, heightDp: Int): WidgetLayout {
        if (widthDp <= 0 || heightDp <= 0) return WidgetLayout.COMPACT
        if (widthDp < 250) return WidgetLayout.TRANSPORT
        return if (heightDp >= 128) WidgetLayout.EXPANDED else WidgetLayout.COMPACT
    }
}
