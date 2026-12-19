package com.example.ui.components

import android.content.Context
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.*
import org.maplibre.android.style.layers.SymbolLayer

/** Each fallback registers its own image, not the possibly failed mesh registration. */
internal fun installDirectionalMarker(
    style: Style, sourceId: String, layerId: String, imageId: String,
    compact: Boolean, size: Float, context: Context? = null
): Boolean {
    fun attempt(id: String, useCompact: Boolean): Boolean {
        if (style.getLayer(layerId) != null) style.removeLayer(layerId)
        style.addImage(id, createVehicleMarker(useCompact, context))
        if (style.getImage(id) == null) return false
        style.addLayer(SymbolLayer(layerId, sourceId).withProperties(
            iconImage(id), iconSize(size), iconRotate(Expression.get("bearing")),
            iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_MAP),
            iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT),
            iconAllowOverlap(true), iconIgnorePlacement(true), visibility(Property.NONE)))
        return style.getLayerAs<SymbolLayer>(layerId) != null
    }
    return MarkerLayerPolicy.installWithFallback(
        { attempt(imageId, compact) }, { attempt("$imageId-compact", true) })
}
