package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.LocalAuvionyxPalette
import com.example.ui.theme.TextSecondary

@Composable
internal fun GlassSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    testTags: List<String> = emptyList()
) {
    if (labels.isEmpty()) return
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val accent = LocalAuvionyxPalette.current.accentPrimary
    val index by animateFloatAsState(
        selectedIndex.coerceIn(0, labels.lastIndex).toFloat(),
        if (reduced) tween(0) else LumaMotion.LaminarSpring,
        label = "segmentedGlassPosition"
    )
    BoxWithConstraints(modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
        .background(Color(0xFF13171B)).padding(3.dp)) {
        val width = maxWidth / labels.size
        if (selectedIndex in labels.indices) {
            Box(Modifier.offset(x = width * index.coerceIn(0f, labels.lastIndex.toFloat()))
                .width(width).height(48.dp).clip(RoundedCornerShape(19.dp))
                .background(GlassWhite.copy(alpha = 0.10f)).opticalGlass(19.dp, GlassWhite))
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { i, label ->
                Box(Modifier.weight(1f).height(48.dp)
                    .then(testTags.getOrNull(i)?.let { Modifier.testTag(it) } ?: Modifier)
                    .clip(RoundedCornerShape(19.dp))
                    .selectable(selected = selectedIndex == i, role = Role.RadioButton, onClick = { onSelect(i) }),
                    contentAlignment = Alignment.Center) {
                    Text(label, color = if (selectedIndex == i) accent else TextSecondary,
                        style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
internal fun GlassActionButton(label: String, onClick: () -> Unit, icon: ImageVector,
    accent: Color, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(24.dp), color = Color(0xFF141A1F),
        contentColor = GlassWhite, border = BorderStroke(1.dp, accent.copy(alpha = 0.70f))) {
        Row(Modifier.clip(RoundedCornerShape(24.dp)).opticalGlass(24.dp, GlassWhite)
            .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun GlassChoicePopover(title: String, labels: List<String>, selectedIndex: Int,
    onSelect: (Int) -> Unit, accent: Color, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface(onClick = { expanded = true }, shape = RoundedCornerShape(24.dp),
            color = Color(0xE6101419), border = BorderStroke(0.8.dp, GlassWhite.copy(alpha = 0.20f))) {
            Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                .opticalGlass(24.dp, GlassWhite).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text("$title · ${labels.getOrNull(selectedIndex).orEmpty()} ▾", color = accent,
                    style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            labels.forEachIndexed { index, label ->
                DropdownMenuItem(text = { Text(if (index == selectedIndex) "✓  $label" else label) },
                    onClick = { expanded = false; onSelect(index) })
            }
        }
    }
}
