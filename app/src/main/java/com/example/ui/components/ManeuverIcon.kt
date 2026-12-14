package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.UTurnLeft
import androidx.compose.material.icons.outlined.UTurnRight
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.North
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.East
import androidx.compose.material.icons.outlined.SouthEast
import androidx.compose.material.icons.outlined.South
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.West
import androidx.compose.material.icons.outlined.NorthWest
import androidx.compose.material.icons.outlined.TurnLeft
import androidx.compose.material.icons.outlined.TurnRight
import androidx.compose.material.icons.outlined.TurnSharpLeft
import androidx.compose.material.icons.outlined.TurnSharpRight
import androidx.compose.material.icons.outlined.TurnSlightLeft
import androidx.compose.material.icons.outlined.TurnSlightRight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.unit.dp
import com.example.data.maps.ManeuverDirection
import com.example.data.maps.ManeuverDirectionPolicy

private val roundaboutIcon: ImageVector by lazy {
    ImageVector.Builder(name = "Roundabout", defaultWidth = 24.dp, defaultHeight = 24.dp,
        viewportWidth = 24f, viewportHeight = 24f).apply {
        path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2.4f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(12f, 22f); lineTo(12f, 18f)
            curveTo(3f, 18f, 2f, 6f, 10f, 3f)
            curveTo(17f, 0.5f, 22f, 6f, 20f, 13f)
            curveTo(19f, 16f, 16f, 18f, 12f, 18f)
            moveTo(12f, 3f); lineTo(12f, 0.9f)
            moveTo(20.5f, 10.5f); lineTo(23f, 10.5f)
        }
    }.build()
}

internal fun maneuverIcon(instruction: String, active: Boolean = true): ImageVector =
    if (active && ManeuverDirectionPolicy.isRoundabout(instruction)) roundaboutIcon else
    when (ManeuverDirectionPolicy.resolve(instruction, active)) {
        ManeuverDirection.LEFT -> Icons.Outlined.TurnLeft
        ManeuverDirection.RIGHT -> Icons.Outlined.TurnRight
        ManeuverDirection.SLIGHT_LEFT -> Icons.Outlined.TurnSlightLeft
        ManeuverDirection.SLIGHT_RIGHT -> Icons.Outlined.TurnSlightRight
        ManeuverDirection.SHARP_LEFT -> Icons.Outlined.TurnSharpLeft
        ManeuverDirection.SHARP_RIGHT -> Icons.Outlined.TurnSharpRight
        ManeuverDirection.U_TURN_LEFT -> Icons.Outlined.UTurnLeft
        ManeuverDirection.U_TURN_RIGHT -> Icons.Outlined.UTurnRight
        ManeuverDirection.ARRIVAL -> Icons.Outlined.Flag
        ManeuverDirection.STRAIGHT -> Icons.Outlined.ArrowUpward
        ManeuverDirection.NORTH -> Icons.Outlined.North
        ManeuverDirection.NORTH_EAST -> Icons.Outlined.NorthEast
        ManeuverDirection.EAST -> Icons.Outlined.East
        ManeuverDirection.SOUTH_EAST -> Icons.Outlined.SouthEast
        ManeuverDirection.SOUTH -> Icons.Outlined.South
        ManeuverDirection.SOUTH_WEST -> Icons.Outlined.SouthWest
        ManeuverDirection.WEST -> Icons.Outlined.West
        ManeuverDirection.NORTH_WEST -> Icons.Outlined.NorthWest
        ManeuverDirection.UNKNOWN -> Icons.Outlined.Info
    }
