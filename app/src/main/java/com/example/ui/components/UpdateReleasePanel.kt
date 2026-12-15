package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.AppUpdateState
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.SpaceGroteskFontFamily

@Composable
internal fun UpdateReleaseDialog(state: AppUpdateState, onDismiss: () -> Unit, onAction: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            Column(Modifier.heightIn(max = maxHeight * 0.92f).verticalScroll(rememberScrollState())) {
                UpdateReleasePanel(state, onAction, onDismiss)
            }
        }
    }
}

@Composable
internal fun UpdateReleasePanel(state: AppUpdateState, onAction: () -> Unit, onDismiss: (() -> Unit)? = null) {
    var expanded by remember(state.latestVersion) { mutableStateOf(false) }
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val progress by animateFloatAsState(state.downloadProgress.coerceIn(0, 100) / 100f,
        tween(if (reduced) 0 else 280, easing = LumaMotion.LaminarEasing), label = "updateDownloadProgress")
    val accent = ElectricCyan
    val notes = remember(state.releaseNotes) {
        state.releaseNotes.lineSequence().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("#") }
            .map { it.removePrefix("- ").removePrefix("* ").removePrefix("• ") }.distinct().toList()
    }
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp),
        color = Color(0xFF101519), border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.15f))) {
        Column(Modifier.fillMaxWidth().opticalGlass(26.dp, accent).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LumaNavLogo(contentDescription = "LumaNAV logo", modifier = Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text("SOFTWARE UPDATE", color = TextSecondary, style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.2.sp)
                    Text(state.latestVersion?.let { "LumaNAV $it" } ?: "LumaNAV",
                        color = GlassWhite, fontFamily = SpaceGroteskFontFamily, fontSize = 23.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
            Text("Installed ${state.currentVersion}", color = TextSecondary, style = MaterialTheme.typography.labelMedium)
            Text(state.statusMessage, color = if (state.downloadReady) accent else GlassWhite,
                style = MaterialTheme.typography.bodyMedium)
            if (state.downloading || state.downloadReady) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (state.downloadReady) "Download complete" else "Background download",
                        color = TextSecondary, style = MaterialTheme.typography.labelMedium)
                    Text("${state.downloadProgress}%", color = accent, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = .12f))) {
                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(accent))
                }
                if (state.downloading) Text("You can leave LumaNAV or turn off the screen. Return to install when ready.",
                    color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
            if (notes.isNotEmpty()) {
                HorizontalDivider(color = Color.White.copy(alpha = .10f))
                Text("WHAT’S NEW", color = accent, style = MaterialTheme.typography.labelMedium, letterSpacing = 1.sp)
                notes.take(3).forEach { note ->
                    Text("•  $note", color = GlassWhite, style = MaterialTheme.typography.bodySmall)
                }
                AnimatedVisibility(expanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        notes.drop(3).forEach { note -> Text("•  $note", color = GlassWhite, style = MaterialTheme.typography.bodySmall) }
                    }
                }
                if (notes.size > 3) TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Show less" else "View all changes", color = accent)
                }
            }
            Button(onClick = onAction, enabled = !state.downloading && !state.checking,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)) {
                Text(when {
                    state.downloadReady -> "Install update"
                    state.downloading -> "Downloading in background"
                    state.checking -> "Checking…"
                    state.updateAvailable -> "Download update"
                    else -> "Check for updates"
                }, fontWeight = FontWeight.SemiBold)
            }
            if (onDismiss != null) TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.downloading) "Continue in background" else "Later", color = TextSecondary)
            }
        }
    }
}
