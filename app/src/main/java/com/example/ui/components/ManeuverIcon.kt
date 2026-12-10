package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.TurnLeft
import androidx.compose.material.icons.outlined.TurnRight
import androidx.compose.material.icons.outlined.TurnSharpLeft
import androidx.compose.material.icons.outlined.TurnSharpRight
import androidx.compose.material.icons.outlined.TurnSlightLeft
import androidx.compose.material.icons.outlined.TurnSlightRight
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.maps.ManeuverDirection
import com.example.data.maps.ManeuverDirectionPolicy

internal fun maneuverIcon(instruction: String, active: Boolean = true): ImageVector =
    when (ManeuverDirectionPolicy.resolve(instruction, active)) {
        ManeuverDirection.LEFT -> Icons.Outlined.TurnLeft
        ManeuverDirection.RIGHT -> Icons.Outlined.TurnRight
        ManeuverDirection.SLIGHT_LEFT -> Icons.Outlined.TurnSlightLeft
        ManeuverDirection.SLIGHT_RIGHT -> Icons.Outlined.TurnSlightRight
        ManeuverDirection.SHARP_LEFT -> Icons.Outlined.TurnSharpLeft
        ManeuverDirection.SHARP_RIGHT -> Icons.Outlined.TurnSharpRight
        ManeuverDirection.STRAIGHT -> Icons.Outlined.ArrowUpward
        ManeuverDirection.UNKNOWN -> Icons.Outlined.Info
    }
