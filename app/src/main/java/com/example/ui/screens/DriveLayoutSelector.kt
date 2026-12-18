package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.DriveLayoutStyle
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.TextSecondary

/** Original schematic layout previews, not rendered maps or navigation simulations. */
@Composable
internal fun DriveLayoutSelector(selected: DriveLayoutStyle, onSelect: (DriveLayoutStyle) -> Unit) {
    val styles = DriveLayoutStyle.entries
    BoxWithConstraints(Modifier.fillMaxWidth().selectableGroup()) {
        val columns = if (maxWidth >= 320.dp) 2 else 1
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            styles.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { style ->
                        val active = style == selected
                        Surface(Modifier.weight(1f).testTag("drive_layout_option_${style.name}")
                            .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(style) }),
                            shape = RoundedCornerShape(16.dp), color = Color(0xFF0B1115),
                            border = BorderStroke(if (active) 1.5.dp else .7.dp,
                                if (active) ElectricCyan else Color(0xFF344149))) {
                            Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                DriveLayoutSchematic(style, Modifier.fillMaxWidth().height(66.dp))
                                Text(style.label, color = if (active) ElectricCyan else GlassWhite,
                                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(style.description, color = TextSecondary, style = MaterialTheme.typography.labelSmall,
                                    minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriveLayoutSchematic(style: DriveLayoutStyle, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val corner = CornerRadius(5.dp.toPx())
        fun rect(x: Float, y: Float, width: Float, height: Float, color: Color) {
            drawRoundRect(color, topLeft = Offset(w*x,h*y), size = Size(w*width,h*height),
                cornerRadius = corner)
        }
        fun line(x: Float, y: Float, width: Float, color: Color) {
            drawLine(color, Offset(w*x,h*y), Offset(w*(x+width),h*y),
                strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        }
        fun map(x: Float, y: Float, width: Float, height: Float) {
            rect(x,y,width,height,Color(0xFF18242A))
            for (i in 1..3) {
                val px=x+width*i/4f
                drawLine(Color(0xFF34464D),Offset(w*px,h*(y+.04f*height)),
                    Offset(w*(px-width*.12f),h*(y+.96f*height)),1.dp.toPx())
            }
            val route = Path().apply {
                moveTo(w*(x+width*.14f),h*(y+height*.76f))
                lineTo(w*(x+width*.50f),h*(y+height*.58f))
                lineTo(w*(x+width*.42f),h*(y+height*.35f))
                lineTo(w*(x+width*.85f),h*(y+height*.14f))
            }
            drawPath(route,ElectricCyan,style=Stroke(width=2.dp.toPx(),cap=StrokeCap.Round))
        }
        fun panel(x: Float,y: Float,width: Float,height: Float,arc: Boolean=false) {
            rect(x,y,width,height,Color(0xFF0A1116))
            if (arc) {
                val d=minOf(w*width,h*height)*.66f
                drawArc(ElectricCyan,135f,270f,false,
                    topLeft=Offset(w*(x+width/2)-d/2,h*(y+height/2)-d/2),
                    size=Size(d,d),style=Stroke(2.dp.toPx(),cap=StrokeCap.Round))
            } else {
                line(x+width*.15f,y+height*.36f,width*.47f,GlassWhite)
                line(x+width*.15f,y+height*.68f,width*.68f,ElectricCyan)
            }
        }
        rect(0f,0f,1f,1f,Color.Black)
        when(style) {
            DriveLayoutStyle.PRECISION -> { map(.02f,.03f,.96f,.74f);panel(.05f,.08f,.31f,.46f,true);panel(.55f,.08f,.40f,.25f) }
            DriveLayoutStyle.ARC -> { panel(.02f,.03f,.35f,.74f,true);map(.39f,.03f,.59f,.74f) }
            DriveLayoutStyle.HORIZON -> { map(.02f,.03f,.96f,.74f);panel(.05f,.07f,.90f,.24f) }
            DriveLayoutStyle.SPORT -> { map(.02f,.03f,.52f,.74f);panel(.56f,.03f,.42f,.74f) }
            DriveLayoutStyle.GLASS -> { map(.02f,.03f,.96f,.74f);panel(.06f,.34f,.31f,.38f,true);panel(.47f,.08f,.48f,.25f) }
            DriveLayoutStyle.ZEN -> { map(.02f,.03f,.96f,.74f);panel(.05f,.52f,.90f,.22f) }
        }
        rect(.02f,.80f,.96f,.17f,Color(0xFF18242A))
        line(.11f,.88f,.35f,GlassWhite)
        line(.74f,.88f,.15f,ElectricCyan)
    }
}

/** A single accessible 48dp map-side control offers immediate layout changes
 * without leaving Drive or rebuilding the navigation state. */
@Composable
internal fun DriveLayoutQuickPicker(selected: DriveLayoutStyle, onSelect: (DriveLayoutStyle) -> Unit,
    modifier: Modifier = Modifier, onMenuVisibilityChanged: (Boolean) -> Unit = {}) {
    var expanded by remember { mutableStateOf(false) }
    val latestVisibility by rememberUpdatedState(onMenuVisibilityChanged)
    DisposableEffect(Unit) {
        onDispose { if (expanded) latestVisibility(false) }
    }
    fun showMenu(show: Boolean) {
        expanded = show
        latestVisibility(show)
    }
    Box(modifier) {
        Surface(onClick = { showMenu(true) }, modifier = Modifier.size(48.dp)
            .testTag("drive_layout_quick_picker").semantics { contentDescription = "Choose Drive layout" },
            shape = RoundedCornerShape(16.dp), color = Color(0xEB0B1115),
            border = BorderStroke(.8.dp, Color(0xFF53646B))) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(21.dp)) {
                    val w = size.width
                    val h = size.height
                    val r = CornerRadius(2.dp.toPx())
                    drawRoundRect(ElectricCyan, Offset(0f,0f), Size(w*.32f,h),r)
                    drawRoundRect(GlassWhite, Offset(w*.42f,0f), Size(w*.58f,h*.39f),r)
                    drawRoundRect(GlassWhite.copy(alpha=.64f), Offset(w*.42f,h*.49f), Size(w*.58f,h*.51f),r)
                }
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { showMenu(false) }) {
            DriveLayoutStyle.entries.forEach { style ->
                DropdownMenuItem(
                    text = { Text(style.label, color = if (style == selected) ElectricCyan else GlassWhite) },
                    onClick = { showMenu(false); onSelect(style) },
                    modifier = Modifier.testTag("drive_quick_layout_${style.name}")
                )
            }
        }
    }
}
