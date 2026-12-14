package com.example.ui.screens

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.os.Build
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.UpdateManager
import com.example.core.performance.PerformanceProfile
import com.example.core.performance.LocalDisplayPerformance
import com.example.core.cockpit.LocalCockpitAdaptation
import com.example.core.BluetoothDriveSettings
import com.example.data.trip.TripRecord
import com.example.data.model.DashboardSplitRatio
import com.example.data.model.AutomotiveThemePreset
import com.example.data.model.HudConfig
import com.example.data.model.HudLayoutMode
import com.example.data.model.HudCockpitStyle
import com.example.data.preferences.AuvionyxSettingsState
import com.example.ui.components.ExpandableGlassPanel
import com.example.ui.components.GlassCard
import com.example.ui.components.LiquidGlassLens
import com.example.ui.components.LiquidGlassToggle
import com.example.ui.components.GlassSegmentedControl
import com.example.ui.components.GlassRangeSlider
import com.example.ui.components.RenderingLabPanel
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.IceBlue
import com.example.ui.theme.LocalAuvionyxPalette
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.PermissionsSnapshot

@Composable
fun SettingsScreen(
    settings: AuvionyxSettingsState,
    permissions: PermissionsSnapshot,
    tripHistory: List<TripRecord>,
    onDeleteTrip: (String) -> Unit,
    onClearTripHistory: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onSetAdaptiveAlbumColors: (Boolean) -> Unit,
    onSetAutomotiveThemePreset: (AutomotiveThemePreset) -> Unit,
    onSetOverspeedThreshold: (Int) -> Unit,
    onSetDaylightHighContrast: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetDashboardRatio: (DashboardSplitRatio) -> Unit,
    onSetHudConfig: (HudConfig) -> Unit,
    onSetMetricUnits: (Boolean) -> Unit,
    onSetTrafficOverlay: (Boolean) -> Unit,
    onSetSatelliteGrid: (Boolean) -> Unit,
    onSetOptionalLauncher: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onSetPerformanceProfile: (PerformanceProfile) -> Unit = {},
    allowRenderingLab: Boolean = false,
    onSetAutomaticDayNight: (Boolean) -> Unit = {},
    onSetNightDimming: (Boolean) -> Unit = {},
    onSetDrivingFocus: (Boolean) -> Unit = {},
    onSetRouteAvoidance: (com.example.data.maps.RouteAvoidance, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val accent = LocalAuvionyxPalette.current.accentPrimary

    var performanceExpanded by remember { mutableStateOf(false) }
    val performance = LocalDisplayPerformance.current
    val cockpit = LocalCockpitAdaptation.current
    var appearanceExpanded by remember { mutableStateOf(true) }
    var dashboardExpanded by remember { mutableStateOf(false) }
    var mapsMediaExpanded by remember { mutableStateOf(false) }
    var launcherSyncExpanded by remember { mutableStateOf(false) }
    var permissionsExpanded by remember { mutableStateOf(false) }

    val locLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { onRefreshPermissions() }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Settings", style = MaterialTheme.typography.headlineMedium, color = GlassWhite)
                    Text(
                        "Appearance, driving, permissions and updates",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        item { SoftwareUpdatesCard() }

        item {
            ExpandableGlassPanel(
                title = "Display & Performance",
                subtitle = settings.performanceProfile.label,
                expanded = performanceExpanded,
                onToggle = { performanceExpanded = !performanceExpanded }
            ) {
                PerformanceProfile.entries.forEach { profile ->
                    LiquidGlassLens(
                        selected = settings.performanceProfile == profile,
                        onClick = { onSetPerformanceProfile(profile) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                        testTag = "performance_${profile.name.lowercase()}"
                    ) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(profile.label, style = MaterialTheme.typography.titleSmall,
                                color = if (settings.performanceProfile == profile) accent else GlassWhite)
                            Text(profile.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(8.dp))
                Text("Display diagnostics", style = MaterialTheme.typography.labelLarge, color = GlassWhite)
                val active = if (performance.activeWidth > 0) {
                    "${performance.activeWidth} × ${performance.activeHeight} · ${performance.activeHz.toInt()} Hz"
                } else "Awaiting display"
                Text("Active mode: $active", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Maximum reported: ${performance.highestSupportedHz.toInt()} Hz", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Requested: ${performance.decision.requestedHz.toInt()} Hz · Map cap: ${performance.decision.mapFps} FPS",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Policy: ${performance.decision.reason}", style = MaterialTheme.typography.bodySmall, color = accent)
                Text("Display refresh is not measured rendering FPS. Android may override requests.",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                RenderingLabPanel(allowRenderingLab, accent)
            }
        }

        // 1. Appearance & Motion
        item {
            ExpandableGlassPanel(
                title = "Appearance & Motion",
                subtitle = if (settings.useAdaptiveAlbumColors) "Adaptive Album-Art · AMOLED Black" else "${settings.automotiveThemePreset.label} · AMOLED Black",
                expanded = appearanceExpanded,
                onToggle = { appearanceExpanded = !appearanceExpanded }
            ) {
                SettingsToggleRow(
                    title = "Official Default Palette Lock",
                    subtitle = "Keep the selected automotive palette instead of album-art colours",
                    checked = !settings.useAdaptiveAlbumColors,
                    testTag = "settings_official_theme_toggle",
                    onCheckedChange = { locked -> onSetAdaptiveAlbumColors(!locked) }
                )
                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Automatic Day / Night",
                    subtitle = "Ambient light sensor with local-clock fallback · ${cockpit.lightMode.label} · ${cockpit.lightSource}",
                    checked = settings.automaticDayNight,
                    testTag = "settings_auto_day_night",
                    onCheckedChange = onSetAutomaticDayNight
                )
                if (settings.automaticDayNight) SettingsToggleRow(
                    title = "Night Dimming",
                    subtitle = "Limit app brightness in darkness when Android uses manual brightness. Automatic brightness, HUD and AOD remain unchanged.",
                    checked = settings.nightDimming,
                    testTag = "settings_night_dimming",
                    onCheckedChange = onSetNightDimming
                )
                SettingsToggleRow(
                    title = "Driving Focus",
                    subtitle = "Reduce motion and defer updates, settings and detailed map search while moving. GPS-based aid, not a driving safety guarantee.",
                    checked = settings.drivingFocus,
                    testTag = "settings_driving_focus",
                    onCheckedChange = onSetDrivingFocus
                )
                SettingsToggleRow(
                    title = "Daylight High-Contrast",
                    subtitle = "Increase accent contrast for bright conditions",
                    checked = settings.daylightHighContrast,
                    testTag = "settings_daylight_contrast_toggle",
                    onCheckedChange = onSetDaylightHighContrast
                )
                SettingsToggleRow(
                    title = "Adaptive Album-Art Colours",
                    subtitle = "Optional dynamic accent tint derived from active track",
                    checked = settings.useAdaptiveAlbumColors,
                    testTag = "settings_adaptive_album_toggle",
                    onCheckedChange = onSetAdaptiveAlbumColors
                )
                Spacer(Modifier.height(10.dp))
                Text("Automotive Theme", style = MaterialTheme.typography.labelLarge, color = GlassWhite)
                AutomotiveThemePreset.entries.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { preset ->
                            LiquidGlassLens(selected = settings.automotiveThemePreset == preset,
                                onClick = { onSetAutomotiveThemePreset(preset) }, cornerRadius = 12.dp,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(Modifier.size(10.dp), color = preset.color, shape = RoundedCornerShape(50)) {}
                                    Text(preset.label, style = MaterialTheme.typography.labelMedium,
                                        color = if (settings.automotiveThemePreset == preset) GlassWhite else GlassWhite.copy(alpha = 0.80f),
                                        maxLines = 2)
                                }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Reduced Motion",
                    subtitle = "Minimizes spring bounce & ambient animations for 4GB RAM / focus",
                    checked = settings.reducedMotion,
                    testTag = "settings_reduced_motion_toggle",
                    onCheckedChange = onSetReducedMotion
                )
            }
        }

        // 2. Dashboard Designer & HUD Customisation
        item {
            ExpandableGlassPanel(
                title = "Drive & HUD",
                subtitle = "Adaptive screen layout · ${settings.dashboardRatio.label} landscape layout · ${settings.hudConfig.cockpitStyle.label} HUD",
                expanded = dashboardExpanded,
                onToggle = { dashboardExpanded = !dashboardExpanded }
            ) {
                Text("Landscape cockpit proportions", style = MaterialTheme.typography.labelLarge, color = GlassWhite)
                Text(
                    "Map / instrument balance on wide screens. Map focus and Media focus retain essential speed and navigation.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                GlassSegmentedControl(
                    labels = listOf("70:30", "60:40", "50:50", "Map focus", "Media focus"),
                    selectedIndex = DashboardSplitRatio.entries.indexOf(settings.dashboardRatio),
                    onSelect = { onSetDashboardRatio(DashboardSplitRatio.entries[it]) },
                    testTags = DashboardSplitRatio.entries.map { "designer_ratio_${it.name}" }
                )
                Spacer(Modifier.height(12.dp))
                Text("Drive speedometer", style = MaterialTheme.typography.labelLarge, color = GlassWhite)
                Spacer(Modifier.height(8.dp))
                GlassSegmentedControl(
                    labels = listOf("Analog", "Digital"),
                    selectedIndex = if (settings.hudConfig.driveAnalogSpeedometer) 0 else 1,
                    onSelect = { onSetHudConfig(settings.hudConfig.copy(driveAnalogSpeedometer = it == 0)) },
                    testTags = listOf("drive_speed_style_Analog", "drive_speed_style_Digital")
                )
                Spacer(Modifier.height(12.dp))
                Text("HUD Style", style = MaterialTheme.typography.labelLarge, color = GlassWhite)
                Spacer(Modifier.height(8.dp))
                GlassSegmentedControl(
                    labels = HudCockpitStyle.entries.map { it.label },
                    selectedIndex = HudCockpitStyle.entries.indexOf(settings.hudConfig.cockpitStyle),
                    onSelect = { index ->
                        val style = HudCockpitStyle.entries[index]
                        val layout = when (style) {
                            HudCockpitStyle.ARC_GAUGE -> HudLayoutMode.ADVANCED
                            HudCockpitStyle.WIREFRAME_MAP -> HudLayoutMode.NAVIGATION
                        }
                        onSetHudConfig(settings.hudConfig.copy(cockpitStyle = style, layoutMode = layout))
                    }
                )
                Spacer(Modifier.height(12.dp))
                Text("Default HUD instrument size", style = MaterialTheme.typography.labelLarge, color = GlassWhite)
                Text("Parked HUD → Adjust → Instruments sets a separate portrait or landscape profile. Saved profiles override these defaults.", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                val sizes = listOf(0.85f, 1f, 1.20f)
                GlassSegmentedControl(
                    labels = listOf("Compact", "Standard", "Large"),
                    selectedIndex = sizes.indices.minByOrNull { kotlin.math.abs(sizes[it] - settings.hudConfig.fontScale) } ?: 1,
                    onSelect = { onSetHudConfig(settings.hudConfig.copy(fontScale = sizes[it])) }
                )
                Text("Default Wireframe gauge placement", style = MaterialTheme.typography.labelLarge, color = GlassWhite)
                val positions = com.example.data.model.HudPosition.entries
                GlassSegmentedControl(labels = positions.map { it.label },
                    selectedIndex = positions.indexOf(settings.hudConfig.speedPosition),
                    onSelect = { onSetHudConfig(settings.hudConfig.copy(speedPosition = positions[it])) })
                SettingsToggleRow("Windshield mirror", "Remember mirrored HUD on next launch",
                    settings.hudConfig.mirrorFlipForWindshield, onCheckedChange = { onSetHudConfig(settings.hudConfig.copy(mirrorFlipForWindshield = it)) })
                SettingsToggleRow("HUD compass", "Show heading in Arc Gauge",
                    settings.hudConfig.showCompass, onCheckedChange = { onSetHudConfig(settings.hudConfig.copy(showCompass = it)) })
                SettingsToggleRow("HUD media", "Show music in Wireframe Map when space permits",
                    settings.hudConfig.showMediaInfo, onCheckedChange = { onSetHudConfig(settings.hudConfig.copy(showMediaInfo = it)) })
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Speedometer Match", style = MaterialTheme.typography.labelLarge, color = GlassWhite)
                        Text(
                            "Calibrate the displayed speed from 0% to +10%. Default +4%.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Text(
                        "+${settings.hudConfig.speedometerMatchPercent.toInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = accent
                    )
                }
                GlassRangeSlider(
                    accent = accent,
                    value = settings.hudConfig.speedometerMatchPercent.coerceIn(0f, 10f),
                    onValueChange = { onSetHudConfig(settings.hudConfig.copy(speedometerMatchPercent = it)) },
                    valueRange = 0f..10f,
                    steps = 9,
                    modifier = Modifier.fillMaxWidth().testTag("settings_speedometer_calibration")
                )
                Text("Overspeed Alert", style = MaterialTheme.typography.labelLarge, color = GlassWhite)
                Text(
                    if (settings.overspeedThresholdKmh == 0) "Silent visual alert disabled"
                    else "Visual warning above your set GPS threshold of ${settings.overspeedThresholdKmh} km/h (not the road speed limit)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                val thresholds = listOf(0, 80, 100, 120)
                GlassSegmentedControl(
                    labels = thresholds.map { if (it == 0) "OFF" else "$it" },
                    selectedIndex = thresholds.indexOf(settings.overspeedThresholdKmh),
                    onSelect = { onSetOverspeedThreshold(thresholds[it]) }
                )
                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Lay flat to start HUD",
                    subtitle = "While stopped in Drive, tilt upright then place screen-up flat for 1.5 seconds. Requires fresh GPS speed. Disabled by default.",
                    checked = settings.hudConfig.layFlatToStartHud,
                    testTag = "settings_lay_flat_hud_toggle",
                    onCheckedChange = { onSetHudConfig(settings.hudConfig.copy(layFlatToStartHud = it)) }
                )
            }
        }

        // 3. Map Preferences
        item {
            ExpandableGlassPanel(
                title = "Map Preferences",
                subtitle = if (settings.useMetricUnits) "Metric (km/h)" else "Imperial (mph)",
                expanded = mapsMediaExpanded,
                onToggle = { mapsMediaExpanded = !mapsMediaExpanded }
            ) {
                SettingsToggleRow(
                    title = "Metric Units (km/h & km)",
                    subtitle = "Toggle between kilometres and miles",
                    checked = settings.useMetricUnits,
                    testTag = "settings_metric_toggle",
                    onCheckedChange = onSetMetricUnits
                )
                Spacer(Modifier.height(10.dp))
                Text("Route preferences · applied on the next route or reroute", color = GlassWhite,
                    style = MaterialTheme.typography.titleSmall)
                Text("Best effort, not guaranteed exclusions. Uses Valhalla when any preference is enabled.",
                    color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                com.example.data.maps.RouteAvoidance.entries.forEach { option ->
                    SettingsToggleRow(title = option.label, subtitle = "Prefer routes without " + option.roadLabel,
                        checked = settings.routingPreferences.enabled(option),
                        onCheckedChange = { onSetRouteAvoidance(option, it) })
                }
                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Traffic Pulse Overlay Default",
                    subtitle = "Highlight corridor congestion on active navigation maps",
                    checked = settings.showTrafficOverlay,
                    onCheckedChange = onSetTrafficOverlay
                )
                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Satellite Relief Grid",
                    subtitle = "Show subtle terrain grid on map canvas",
                    checked = settings.showSatelliteGrid,
                    onCheckedChange = onSetSatelliteGrid
                )
            }
        }

        // 4. Optional Launcher Selection & Device Synchronisation
        item {
            ExpandableGlassPanel(
                title = "Optional Car Launcher",
                subtitle = "Optional Android Home launcher integration",
                expanded = launcherSyncExpanded,
                onToggle = { launcherSyncExpanded = !launcherSyncExpanded }
            ) {
                Surface(
                    color = IceBlue.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, IceBlue.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Native Requirement Note: Replacing the Android Home Launcher requires declaring CATEGORY_HOME / ROLE_HOME in AndroidManifest & user selection in Android System Settings. ",
                        style = MaterialTheme.typography.labelSmall,
                        color = IceBlue,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                SettingsToggleRow(
                    title = "Optional Car Home Launcher Mode",
                    subtitle = "Remain optional; boot directly into LumaNAV Drive when enabled",
                    checked = settings.optionalCarLauncherEnabled,
                    testTag = "settings_launcher_toggle",
                    onCheckedChange = onSetOptionalLauncher
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GlassWhite.copy(alpha = 0.12f),
                        contentColor = GlassWhite
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Android Default Home Settings")
                }


            }
        }

        item { BluetoothDriveSettingsCard() }
        item {
            TripHistoryCard(
                trips = tripHistory,
                onDeleteTrip = onDeleteTrip,
                onClearHistory = onClearTripHistory
            )
        }

        // 5. Permission Manager (Real Android Runtime Permissions)
        item {
            ExpandableGlassPanel(
                title = "Permission Manager",
                subtitle = "Location and navigation notification access",
                expanded = permissionsExpanded,
                onToggle = { permissionsExpanded = !permissionsExpanded }
            ) {
                PermissionRow(
                    title = "Precise GPS Location (ACCESS_FINE_LOCATION)",
                    granted = permissions.locationGranted,
                    testTag = "perm_request_location",
                    onRequest = { locLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION) }
                )
                Spacer(Modifier.height(10.dp))
                PermissionRow(
                    title = "Navigation Notifications (Maps, Waze & Mappls)",
                    granted = permissions.notificationAccessGranted,
                    testTag = "perm_request_notification_sync",
                    onRequest = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "If this switch is greyed out on ColorOS/Android, it is likely blocked because LumaNAV was sideloaded. Open App Info → tap ⋮ (top-right) → Allow restricted settings. Then return here and enable LumaNAV under Notification access. This is an Android security restriction, not an app bug.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    color = LocalAuvionyxPalette.current.accentPrimary.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, LocalAuvionyxPalette.current.accentPrimary.copy(alpha = 0.6f)),
                    modifier = Modifier.clickable {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            )
                        }
                    }.testTag("open_app_info_restricted_settings")
                ) {
                    Text(
                        text = "Open App Info · Allow restricted settings",
                        color = GlassWhite,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = GlassWhite)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        LiquidGlassToggle(
            checked = checked,
            onCheckedChange = onCheckedChange,
            testTag = testTag
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    testTag: String,
    onRequest: () -> Unit
) {
    val accent = LocalAuvionyxPalette.current.accentPrimary
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Outlined.Security, contentDescription = null, tint = if (granted) accent else TextMuted)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(title, style = MaterialTheme.typography.bodyMedium, color = GlassWhite)
                Text(
                    text = if (granted) "Granted" else "Enable in system settings · may be restricted for sideloaded apps",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (granted) accent else TextMuted
                )
            }
        }
        if (!granted) {
            Surface(
                color = GlassWhite.copy(alpha = 0.07f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent),
                modifier = Modifier
                    .testTag(testTag)
                    .clickable(onClick = onRequest)
            ) {
                Text(
                    text = "Grant",
                    style = MaterialTheme.typography.labelMedium,
                    color = GlassWhite,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun SoftwareUpdatesCard() {
    val context = LocalContext.current
    val update by UpdateManager.state.collectAsState()
    var notesExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (update.latestVersion == null && !update.checking) {
            UpdateManager.check(context.applicationContext)
        }
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Software Updates", color = GlassWhite, style = MaterialTheme.typography.titleLarge)
            Text(update.statusMessage, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            Text("Installed version · ${update.currentVersion}", color = GlassWhite, style = MaterialTheme.typography.bodyMedium)
            update.latestVersion?.let {
                Text("Latest release · $it", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            }
            if (update.releaseNotes.isNotBlank()) {
                Text(if (notesExpanded) "Hide release notes" else "View release notes", color = GlassWhite,
                    style = MaterialTheme.typography.labelLarge, modifier = Modifier.fillMaxWidth().clickable { notesExpanded = !notesExpanded }.padding(vertical = 10.dp))
            }
            if (notesExpanded && update.releaseNotes.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0x66101822),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, LocalAuvionyxPalette.current.accentPrimary.copy(alpha = 0.28f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("What's New in This Update", color = GlassWhite, style = MaterialTheme.typography.titleMedium)
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 190.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            update.releaseNotes.lineSequence().map { it.trim() }
                                .filter { it.isNotBlank() && it.removePrefix("#").trim() != "What's New in This Update" }
                                .forEach { line ->
                                    val cleanLine = line.removePrefix("#").trim()
                                    val isBullet = cleanLine.startsWith("- ") || cleanLine.startsWith("* ") || cleanLine.startsWith("• ")
                                    Text(
                                        text = if (isBullet) "•  " + cleanLine.drop(2).trim() else cleanLine,
                                        color = if (isBullet) GlassWhite else TextSecondary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                        }
                    }
                }
            }
            if (update.downloading) {
                LinearProgressIndicator(
                    progress = { update.downloadProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("${update.downloadProgress}% downloaded", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            }
            Button(
                onClick = {
                    if (update.updateAvailable) UpdateManager.downloadAndInstall(context.applicationContext)
                    else UpdateManager.check(context.applicationContext, force = true)
                },
                enabled = !update.checking && !update.downloading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    when {
                        update.downloading -> "Downloading…"
                        update.updateAvailable -> "Download & Install"
                        update.checking -> "Checking…"
                        else -> "Check for Updates"
                    }
                )
            }
        }
    }
}


@Composable
private fun BluetoothDriveSettingsCard() {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(BluetoothDriveSettings.isEnabled(context)) }
    var selectedAddress by remember { mutableStateOf(BluetoothDriveSettings.selectedAddress(context)) }
    var selectedName by remember { mutableStateOf(BluetoothDriveSettings.selectedName(context)) }
    var showDevices by remember { mutableStateOf(false) }
    var bluetoothExpanded by remember { mutableStateOf(false) }
    var pairedDevices by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var permissionMissing by remember { mutableStateOf(false) }

    fun loadPairedDevices() {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        pairedDevices = runCatching {
            adapter?.bondedDevices.orEmpty().map { device ->
                (device.name ?: "Bluetooth device") to device.address
            }.sortedBy { it.first.lowercase() }
        }.getOrDefault(emptyList())
        showDevices = true
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionMissing = !granted
        if (granted) loadPairedDevices()
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && selectedAddress.isNotBlank()) {
            enabled = true
            BluetoothDriveSettings.save(context, true, selectedAddress, selectedName)
        }
    }

    ExpandableGlassPanel(
        title = "Bluetooth Drive Launch",
        subtitle = selectedName.ifBlank { "No paired car device selected" } + if (enabled) " · ENABLED" else " · DISABLED",
        expanded = bluetoothExpanded,
        onToggle = {
            bluetoothExpanded = !bluetoothExpanded
            if (bluetoothExpanded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            } else if (bluetoothExpanded) {
                loadPairedDevices()
            }
        }
    ) {
        Text(
            "Choose your car's paired Bluetooth device. When it connects, Android posts a notification; tap it to open Drive. Android may block automatic background Activity launches.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (selectedAddress.isBlank()) "Selected device: None" else "Selected device: $selectedName",
            color = GlassWhite,
            style = MaterialTheme.typography.labelLarge
        )
        Button(
            onClick = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                ) {
                    bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                } else {
                    loadPairedDevices()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Choose Paired Bluetooth Device") }
        if (permissionMissing) {
            Text("Bluetooth permission is required to list paired devices.", color = TextMuted, style = MaterialTheme.typography.labelSmall)
        }
        SettingsToggleRow(
            title = "Open Drive when car connects",
            subtitle = "Shows a notification for the selected device",
            checked = enabled,
            onCheckedChange = { checked ->
                if (checked && selectedAddress.isBlank()) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                    ) bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    else loadPairedDevices()
                } else if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    enabled = checked
                    BluetoothDriveSettings.save(context, checked, selectedAddress, selectedName)
                }
            }
        )
        if (showDevices) {
            if (pairedDevices.isEmpty()) {
                Text("No paired devices found. Pair your car stereo in Android Bluetooth settings first.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                }) { Text("Open Bluetooth Settings") }
            } else {
                pairedDevices.forEach { (name, address) ->
                    Surface(
                        onClick = {
                            selectedName = name
                            selectedAddress = address
                            BluetoothDriveSettings.save(context, enabled, address, name)
                            showDevices = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (selectedAddress == address) IceBlue.copy(alpha = 0.16f) else Color(0x66101822),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selectedAddress == address) IceBlue else Color(0x223D5264))
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(name, color = GlassWhite, style = MaterialTheme.typography.bodyMedium)
                            Text(address, color = TextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TripHistoryCard(
    trips: List<TripRecord>,
    onDeleteTrip: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    ExpandableGlassPanel(
        title = "Trip History",
        subtitle = if (trips.isEmpty()) "No completed trips yet" else "${trips.size} saved journeys · stored on this device",
        expanded = expanded,
        onToggle = { expanded = !expanded }
    ) {
        if (trips.isEmpty()) {
            Text("Trips start automatically after GPS speed exceeds 15 km/h. A trip is saved after the vehicle remains stopped.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        } else {
            trips.forEach { trip ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0x66101822),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, IceBlue.copy(alpha = 0.16f))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(trip.dateLabel, color = GlassWhite, style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = { onDeleteTrip(trip.id) }) { Text("DELETE", color = TextMuted) }
                        }
                        Text(
                            "${"%.2f".format(trip.distanceKm)} km  ·  ${formatTripHistoryDuration(trip.durationSeconds)}",
                            color = IceBlue,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Average ${"%.1f".format(trip.averageSpeedKmh)} km/h  ·  Top ${trip.topSpeedKmh} km/h",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Button(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Clear Trip History")
            }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all trips?") },
            text = { Text("This permanently deletes all locally saved trip records.") },
            confirmButton = {
                Button(onClick = { onClearHistory(); confirmClear = false }) { Text("Clear") }
            },
            dismissButton = {
                Button(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

private fun formatTripHistoryDuration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remainder = seconds % 60
    return if (hours > 0) "%d h %02d min".format(hours, minutes) else "%d min %02d sec".format(minutes, remainder)
}
