package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.core.performance.DisplayPerformanceState
import com.example.core.cockpit.CockpitAdaptationState
import com.example.core.cockpit.LocalCockpitAdaptation
import com.example.core.performance.LocalDisplayPerformance
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

@Immutable
data class AuvionyxBrandPalette(
    val accentPrimary: Color = ElectricCyan,
    val accentSecondary: Color = IceBlue,
    val accentDeep: Color = DeepBlue,
    val background: Color = ObsidianBlack,
    val glassWhite: Color = GlassWhite,
    val isAdaptiveAlbumMode: Boolean = false
)

@Immutable
data class AuvionyxMotionSpec(
    val reducedMotion: Boolean = false
)

val LocalAuvionyxPalette = staticCompositionLocalOf { AuvionyxBrandPalette() }
val LocalAuvionyxMotion = staticCompositionLocalOf { AuvionyxMotionSpec() }

val AuvionyxShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

/** Keep user/artwork hue while ensuring legible accents on graphite/black. */
internal fun readableCockpitAccent(color: Color, highContrast: Boolean = false): Color {
    val opaque = color.copy(alpha = 1f)
    val target = if (highContrast) 0.56f else 0.35f
    if (opaque.luminance() >= target) return opaque
    var low = 0f
    var high = 1f
    repeat(12) {
        val mid = (low + high) / 2f
        if (lerp(opaque, Color.White, mid).luminance() >= target) high = mid else low = mid
    }
    return lerp(opaque, Color.White, high)
}

@Composable
fun AuvionyxTheme(
    adaptiveAccentColor: Color? = null,
    useAdaptiveAlbumColors: Boolean = false,
    presetAccentColor: Color = ElectricCyan,
    reducedMotion: Boolean = false,
    performance: DisplayPerformanceState = DisplayPerformanceState(),
    highContrast: Boolean = false,
    cockpit: CockpitAdaptationState = CockpitAdaptationState(),
    content: @Composable () -> Unit
) {
    // Always default to official Electric Cyan / Ice Blue / Deep Blue on pure #000000 AMOLED black
    val activePrimary = readableCockpitAccent(
        if (useAdaptiveAlbumColors && adaptiveAccentColor != null) adaptiveAccentColor else presetAccentColor,
        highContrast
    )

    val palette = AuvionyxBrandPalette(
        accentPrimary = activePrimary,
        accentSecondary = IceBlue,
        accentDeep = DeepBlue,
        background = ObsidianBlack,
        glassWhite = GlassWhite,
        isAdaptiveAlbumMode = useAdaptiveAlbumColors && adaptiveAccentColor != null
    )

    val colorScheme = darkColorScheme(
        primary = activePrimary,
        onPrimary = ObsidianBlack,
        primaryContainer = DeepBlue,
        onPrimaryContainer = GlassWhite,
        secondary = IceBlue,
        onSecondary = ObsidianBlack,
        secondaryContainer = DeepBlue.copy(alpha = 0.45f),
        onSecondaryContainer = GlassWhite,
        tertiary = DeepBlue,
        onTertiary = GlassWhite,
        background = ObsidianBlack,
        onBackground = GlassWhite,
        surface = ObsidianBlack,
        onSurface = GlassWhite,
        surfaceVariant = Color(0xFF070B12),
        onSurfaceVariant = TextSecondary,
        outline = GlassBorderSubtle,
        outlineVariant = Color(0x1CFFFFFF),
        error = PulseCongestion,
        onError = GlassWhite
    )

    CompositionLocalProvider(
        LocalAuvionyxPalette provides palette,
        LocalAuvionyxMotion provides AuvionyxMotionSpec(reducedMotion = reducedMotion),
        LocalDisplayPerformance provides performance,
        LocalCockpitAdaptation provides cockpit
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AuvionyxTypography,
            shapes = AuvionyxShapes,
            content = content
        )
    }
}
