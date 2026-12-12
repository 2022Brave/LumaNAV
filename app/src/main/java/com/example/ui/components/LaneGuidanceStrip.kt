package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.maps.NavigationLane

/** Compact guidance, not lane detection. Hide the whole strip when provider data is absent. */
@Composable
internal fun LaneGuidanceStrip(lanes: List<NavigationLane>, accent: Color) {
    if (lanes.isEmpty()) return
    val hasActive = lanes.any { it.active }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        lanes.forEachIndexed { index, lane ->
            val preferred = if (hasActive) lane.active else lane.valid
            Text(lane.directions, modifier = Modifier.weight(1f).semantics {
                contentDescription = "Lane ${index + 1}: " + if (preferred) "recommended" else if (lane.valid) "valid" else "not recommended"
            }, color = if (preferred) accent else if (lane.valid) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.35f),
                textAlign = TextAlign.Center, style = MaterialTheme.typography.titleSmall, maxLines = 1)
        }
    }
}
