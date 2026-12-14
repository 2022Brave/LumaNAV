package com.example.ui.components

internal enum class GlassQuality { FLAT, LAYERED, OPTICAL }

internal fun chooseGlassQuality(
    sdk: Int, hardwareAccelerated: Boolean, batterySaver: Boolean,
    thermalStatus: Int, reduceMotion: Boolean, mapFps: Int,
    requestedDisplayHz: Float = mapFps.toFloat()
): GlassQuality = when {
    batterySaver || thermalStatus >= 3 || mapFps <= 30 -> GlassQuality.FLAT
    sdk >= 33 && hardwareAccelerated && thermalStatus in 0..1 && !reduceMotion && mapFps >= 60 && requestedDisplayHz > 60f -> GlassQuality.OPTICAL
    else -> GlassQuality.LAYERED
}
