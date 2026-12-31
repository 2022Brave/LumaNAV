package com.example.ui.screens

import com.example.ui.components.rememberMovableSlot
import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.dp
import com.example.data.model.DestinationCandidate
import com.example.data.model.MapPlaceMarker
import com.example.data.model.ServiceAvailabilityState
import com.example.data.model.VehicleTelemetry
import com.example.data.preferences.AuvionyxSettingsState
import com.example.ui.components.DraggableLaminarSheet
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassActionButton
import com.example.ui.components.GlassChoicePopover
import com.example.ui.components.opticalGlass
import androidx.activity.compose.BackHandler
import com.example.ui.components.NativeMapLibreView
import com.example.ui.components.LivingFlow
import com.example.ui.components.ServiceStateBadge
import com.example.ui.components.TrafficPulseBadge
import com.example.ui.components.photonLuminousTouch
import com.example.ui.theme.DeepBlue
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.IceBlue
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.LocalAuvionyxPalette
import com.example.ui.components.formatNavigationDistance
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PulseClear
import com.example.ui.theme.PulseCongestion
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.MapsAndPulseState

/**
 * Halo HUD Minimalist Voice-First Maps Screen:
 * Clean destination search button, subtle dot service readouts, airy route list, and distraction-free map canvas.
 */
@Composable
fun MapsScreen(
    isLandscapeWide: Boolean,
    settings: AuvionyxSettingsState,
    telemetry: VehicleTelemetry,
    mapsPulse: MapsAndPulseState,
    locationGranted: Boolean,
    notificationAccessGranted: Boolean,
    onPermissionUpdated: () -> Unit,
    onConfirmDestination: (DestinationCandidate) -> Unit,
    onSaveDestination: (DestinationCandidate) -> Unit,
    onRemoveSavedPlace: (String) -> Unit,
    onDestinationQueryChange: (String) -> Unit,
    onSearchDestination: (String) -> Unit,
    onSearchPitStop: (String) -> Unit,
    onClearDestinationSearch: () -> Unit,
    onSelectMarker: (MapPlaceMarker) -> Unit,
    onSelectRoute: (String) -> Unit,
    onToggleNavigation: () -> Unit,
    onStartGoogleNavigation: (DestinationCandidate) -> Unit = {},
    onToggleTraffic: () -> Unit,
    onToggleSatellite: () -> Unit,
    onMapFullscreenChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
    onStopNavigation: () -> Unit = onClearDestinationSearch
) {
    val context = LocalContext.current
    val importScope = rememberCoroutineScope()
    var referenceTracks by remember { mutableStateOf<List<List<Pair<Double,Double>>>>(emptyList()) }
    var importStatus by remember { mutableStateOf("") }
    var importJob by remember { mutableStateOf<Job?>(null) }
    val importGpx = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importJob?.cancel()
            importStatus = "Reading GPX reference…"
            importJob = importScope.launch {
                try {
                    val parsed = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use {
                            com.example.data.maps.ExternalGpxGeometry.parse(it)
                        } ?: error("File unavailable")
                    }
                    referenceTracks = parsed
                    importStatus = "Imported reference · ${parsed.sumOf { it.size }} points · not live guidance"
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { importStatus = "Could not read GPX · previous reference retained" }
            }
        }
    }
    val listenerConnected by com.example.core.LiveGoogleMapsSyncBridge.isListenerConnected.collectAsState()
    val drivingRestricted = com.example.core.cockpit.LocalCockpitAdaptation.current.drivingRestricted
    var mapFullscreen by remember { mutableStateOf(false) }
    var showSavedPlaces by remember { mutableStateOf(false) }
    var searchActive by remember { mutableStateOf(false) }
    var imeWasVisible by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(drivingRestricted) {
        if (drivingRestricted) {
            searchActive = false
            showSavedPlaces = false
            keyboardController?.hide()
            focusManager.clearFocus()
        }
    }
    LaunchedEffect(imeBottom) {
        val visible = imeBottom > 0
        // Keep the search results open after IME dismissal; only Back or selection closes it.
        imeWasVisible = visible
    }
    BackHandler(enabled = searchActive && !isLandscapeWide) {
        onClearDestinationSearch()
        searchActive = false
        keyboardController?.hide()
        focusManager.clearFocus()
    }
    LaunchedEffect(mapsPulse.isNavigating) {
        if (mapsPulse.isNavigating && !searchActive && !mapsPulse.isExternalGoogleMapsSyncActive) {
            keyboardController?.hide()
            focusManager.clearFocus()
            mapFullscreen = true
        } else if (!mapsPulse.isNavigating) mapFullscreen = false
    }
    BackHandler(enabled = mapFullscreen && !searchActive) { mapFullscreen = false }
    LaunchedEffect(mapFullscreen) { onMapFullscreenChanged(mapFullscreen) }
    val mapStyles = listOf(
        "DARK" to "https://tiles.openfreemap.org/styles/dark",
        "WIREFRAME" to "https://tiles.openfreemap.org/styles/dark",
        "STREETS" to "https://tiles.openfreemap.org/styles/liberty",
        "FIORD" to "https://tiles.openfreemap.org/styles/fiord",
        "BRIGHT" to "https://tiles.openfreemap.org/styles/bright"
    )
    var mapStyleIndex by remember { mutableStateOf(0) }
    val activeMapStyle = mapStyles[mapStyleIndex]
    val accent = LocalAuvionyxPalette.current.accentPrimary
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    val googleSessionActive by com.example.navigation.google.GoogleNavigationLease.active.collectAsState()
    val recoveredGoogleTrip = remember(context, googleSessionActive) {
        if (googleSessionActive) null else com.example.navigation.google.GoogleTripRecovery(context).read()
    }
    val googleNavigationButton: @Composable (Modifier) -> Unit = { buttonModifier ->
        val destination = mapsPulse.confirmedDestination
        val recovered = recoveredGoogleTrip?.takeIf {
            it.isValid(System.currentTimeMillis()) &&
                (destination == null || (destination.latitude == it.latitude && destination.longitude == it.longitude))
        }
        if (googleSessionActive) {
            GlassActionButton(
                label = "Return to Google navigation",
                onClick = { context.startActivity(com.example.navigation.google.GoogleNavigationActivity.returnToActiveIntent(context)) },
                icon = Icons.Outlined.Navigation, accent = accent,
                modifier = buttonModifier.testTag("maps_google_navigation_active")
            )
        } else if (recovered != null && !mapsPulse.isExternalGoogleMapsSyncActive && !drivingRestricted) {
            GlassActionButton(
                label = "Recalculate saved Google trip",
                onClick = {
                    if (recovered.isValid(System.currentTimeMillis())) {
                        com.example.navigation.google.GoogleNavigationActivity.recoveryIntent(context, recovered)
                            ?.let { context.startActivity(it) }
                    }
                },
                icon = Icons.Outlined.Navigation, accent = accent,
                modifier = buttonModifier.testTag("maps_google_navigation_recovery")
            )
        } else if (destination?.latitude != null && destination.longitude != null &&
            !mapsPulse.isExternalGoogleMapsSyncActive) {
            GlassActionButton(
                label = "Google navigation",
                onClick = { onStartGoogleNavigation(destination) },
                icon = Icons.Outlined.Navigation,
                accent = accent,
                modifier = buttonModifier.testTag("maps_google_navigation")
            )
        }
    }
    val locationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onPermissionUpdated()
    }

    val routeContent: @Composable (Modifier) -> Unit = { contentMod ->
        Column(
            modifier = contentMod.animateContentSize(
                animationSpec = if (reducedMotion) tween(0) else LivingFlow.LaminarSizeSpec
            ),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            googleNavigationButton(Modifier.fillMaxWidth())
            if (!drivingRestricted && !mapsPulse.routeRequested && !mapsPulse.isNavigating) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { importGpx.launch(arrayOf("*/*")) }) { Text("Import GPX reference", color = accent) }
                    if (referenceTracks.isNotEmpty()) TextButton(onClick = {
                        importJob?.cancel(); referenceTracks = emptyList(); importStatus = ""
                    }) { Text("Clear", color = accent) }
                }
            }
            if (importStatus.isNotBlank()) Text(importStatus, color = Color(0xFFE9AE63),
                style = MaterialTheme.typography.labelSmall, maxLines = 2)
            if (!mapsPulse.isExternalGoogleMapsSyncActive && mapsPulse.confirmedDestination != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!mapsPulse.hasArrived || mapsPulse.resumeDestination != null) GlassActionButton(
                        label = when {
                            mapsPulse.hasArrived && mapsPulse.resumeDestination != null -> "Resume journey"
                            mapsPulse.awaitingJourneyResume -> "Resume saved journey"
                            mapsPulse.isNavigating -> "Pause Guidance"
                            mapsPulse.routeRequested -> "Pause route request"
                            else -> "Start Navigation"
                        },
                        onClick = onToggleNavigation,
                        icon = Icons.Outlined.Navigation,
                        accent = accent,
                        modifier = Modifier.weight(1f).testTag("maps_nav_toggle")
                    )
                    TextButton(onClick = onStopNavigation, modifier = Modifier.testTag("maps_end_journey")) {
                        Text(if (mapsPulse.hasArrived && mapsPulse.resumeDestination == null) "Clear journey" else "End journey",
                            color = accent)
                    }
                }
            }
            if (mapsPulse.isNavigating && !mapsPulse.isExternalGoogleMapsSyncActive && telemetry.isLiveGpsActive) {
                com.example.ui.components.LaneGuidanceStrip(telemetry.nextTurnLanes, accent)
            }
            if (mapsPulse.awaitingJourneyResume || mapsPulse.routeOffline ||
                (mapsPulse.routeRequested && !mapsPulse.isNavigating)) {
                Text(mapsPulse.destinationSearchMessage.orEmpty(), color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall, maxLines = 3)
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (drivingRestricted) Text("Driving focus · detailed search available after stopping", color = TextSecondary,
                style = MaterialTheme.typography.bodySmall)
            if (isLandscapeWide && !drivingRestricted) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = mapsPulse.destinationQuery,
                        onValueChange = onDestinationQueryChange,
                        modifier = Modifier.weight(1f).testTag("maps_destination_search"),
                        singleLine = true,
                        placeholder = { Text("Search destination…", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search destination", tint = accent) },
                        trailingIcon = {
                            if (mapsPulse.destinationQuery.isNotBlank()) {
                                IconButton(onClick = onClearDestinationSearch) {
                                    Icon(Icons.Outlined.Clear, contentDescription = "Clear search", tint = TextSecondary)
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearchDestination(mapsPulse.destinationQuery) })
                    )
                    IconButton(
                        onClick = { onSearchDestination(mapsPulse.destinationQuery) },
                        modifier = Modifier.testTag("maps_search_submit")
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = "Search", tint = accent)
                    }
                }
            }
            if (!drivingRestricted) Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(16.dp))
                Surface(
                    onClick = { showSavedPlaces = true },
                    color = DeepBlue.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("maps_saved_places_chip")
                ) {
                    Text("SAVED PLACES · ${mapsPulse.savedPlaces.size}", color = accent, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                }
                Surface(
                    onClick = { onSearchPitStop("fuel station") },
                    color = Color(0xFF0E1522),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GlassWhite.copy(alpha = 0.12f))
                ) {
                    Text("FUEL", color = GlassWhite, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                }
                Surface(
                    onClick = { onSearchPitStop("coffee shop") },
                    color = Color(0xFF0E1522),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GlassWhite.copy(alpha = 0.12f))
                ) {
                    Text("COFFEE", color = GlassWhite, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                }
                Surface(
                    onClick = { onSearchPitStop("restaurant") },
                    color = Color(0xFF0E1522), shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GlassWhite.copy(alpha = 0.12f))
                ) { Text("FOOD", color = GlassWhite, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) }
                Surface(
                    onClick = { onSearchPitStop("charging station") },
                    color = Color(0xFF0E1522), shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GlassWhite.copy(alpha = 0.12f))
                ) { Text("EV CHARGING", color = GlassWhite, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) }
                Surface(
                    onClick = { onSearchPitStop("parking") },
                    color = Color(0xFF0E1522),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GlassWhite.copy(alpha = 0.12f))
                ) {
                    Text("PARKING", color = GlassWhite, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                }
                Surface(
                    onClick = {
                        val recent = mapsPulse.confirmedDestination ?: mapsPulse.destinationCandidates.firstOrNull()
                        if (recent != null) onConfirmDestination(recent) else showSavedPlaces = true
                    },
                    color = Color(0xFF0E1522),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GlassWhite.copy(alpha = 0.12f))
                ) {
                    Text("RECENT", color = GlassWhite, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                }
                Spacer(Modifier.width(16.dp))
            }
            Text(
                text = "Map data © OpenStreetMap contributors · Tiles by OpenFreeMap · Search by Photon",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(top = 10.dp, bottom = 14.dp)
            )
            // Minimal Service Indicators + External Navigation Sync Prompt
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ServiceStateBadge(
                        state = mapsPulse.gpsServiceState,
                        labelPrefix = if (locationGranted) telemetry.gpsQualityLabel else "GPS"
                    )
                    ServiceStateBadge(
                        state = when {
                            !notificationAccessGranted -> ServiceAvailabilityState.PERMISSION_DENIED
                            !listenerConnected -> ServiceAvailabilityState.API_UNAVAILABLE
                            else -> ServiceAvailabilityState.LIVE
                        },
                        labelPrefix = "Nav Sync"
                    )
                }
                if (!locationGranted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("maps_enable_gps")
                            .photonLuminousTouch(
                                pressScale = 0.94f,
                                onClick = {
                                    locationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GpsFixed,
                            contentDescription = "Enable GPS",
                            tint = accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text("Enable GPS", style = MaterialTheme.typography.labelSmall, color = IceBlue)
                    }
                } else if (!notificationAccessGranted || !listenerConnected) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .testTag("maps_enable_sync")
                            .photonLuminousTouch(
                                pressScale = 0.94f,
                                onClick = {
                                    if (notificationAccessGranted) com.example.core.AuvionyxNotificationListener.requestReconnectIfNeeded(context)
                                    else runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                                }
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = "Enable navigation sync",
                            tint = accent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(if (notificationAccessGranted) "Reconnect" else "Sync Nav", style = MaterialTheme.typography.labelSmall, color = IceBlue)
                    }
                }
            }

            // Continuous Container Morphing between Destination Confirmation / Search Status / None
            val bannerState = when {
                mapsPulse.isExternalGoogleMapsSyncActive -> 3
                mapsPulse.confirmedDestination != null -> 1
                mapsPulse.destinationLookupMessage != null && mapsPulse.destinationCandidates.isEmpty() -> 2
                else -> 0
            }
            AnimatedContent(
                targetState = bannerState,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (fadeIn(tween(LivingFlow.StandardDurationMs, easing = LivingFlow.LaminarEasing)) +
                            scaleIn(initialScale = 0.94f, animationSpec = tween(LivingFlow.StandardDurationMs, easing = LivingFlow.LaminarEasing))) togetherWith
                            (fadeOut(tween(220, easing = LivingFlow.LaminarEasing)) +
                                scaleOut(targetScale = 0.95f, animationSpec = tween(220, easing = LivingFlow.LaminarEasing)))
                    }
                },
                label = "mapsDestinationBannerMorph"
            ) { state ->
                when (state) {
                    1 -> {
                        val target = mapsPulse.confirmedDestination
                        if (target != null) {
                            Surface(
                                color = PulseClear.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.8.dp, PulseClear.copy(alpha = 0.40f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = PulseClear, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(target.name, style = MaterialTheme.typography.titleSmall, color = GlassWhite)
                                        Text(
                                            text = if (mapsPulse.hasArrived) mapsPulse.destinationSearchMessage.orEmpty() else target.addressSummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!drivingRestricted && target.latitude != null && target.longitude != null) {
                                        IconButton(onClick = { onSaveDestination(target) }) {
                                            Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Save destination", tint = accent)
                                        }
                                    }
                                    ServiceStateBadge(state = ServiceAvailabilityState.LIVE)
                                }
                            }
                        }
                    }
                    2 -> {
                        val status = mapsPulse.destinationSearchState
                        val lookupMessage = mapsPulse.destinationLookupMessage
                        if (lookupMessage != null) {
                            Surface(
                                color = PulseCongestion.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.8.dp, PulseCongestion.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (status != null) ServiceStateBadge(state = status, labelPrefix = "Place Search")
                                    Text(
                                        text = lookupMessage,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                    3 -> {
                        Surface(
                            color = DeepBlue.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(0.8.dp, accent.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = mapsPulse.navigationSourceLabel ?: "External navigation active",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent
                                )
                                Text(
                                    text = telemetry.nextTurnInstruction,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GlassWhite,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(telemetry.nextTurnDistanceLabel.takeIf { it.isNotBlank() && it != "--" }, mapsPulse.destinationSearchMessage?.takeIf { it.isNotBlank() }).joinToString(" · ").ifBlank { "Guidance managed by source app" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    else -> Spacer(Modifier.height(0.dp))
                }
            }

            // Show lookup feedback even while a confirmed trip or external guidance remains visible.
            if (!drivingRestricted && bannerState != 2 && mapsPulse.destinationCandidates.isEmpty()) {
                mapsPulse.destinationLookupMessage?.let {
                    Text(it, color = TextSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 3)
                }
            }

            // Continuous Morph between Candidate Disambiguation List & Route Alternatives
            if (!drivingRestricted && !searchActive && (!mapsPulse.isExternalGoogleMapsSyncActive || mapsPulse.destinationCandidates.isNotEmpty())) AnimatedContent(
                targetState = mapsPulse.destinationCandidates.isNotEmpty(),
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        fadeIn(tween(LivingFlow.StandardDurationMs, easing = LivingFlow.LaminarEasing)) togetherWith
                            fadeOut(tween(220, easing = LivingFlow.LaminarEasing))
                    }
                },
                label = "mapsCandidateVsRoutesMorph",
                modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
            ) { showingCandidates ->
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showingCandidates) {
                        item {
                            Text(
                                text = "Select Matching Destination",
                                style = MaterialTheme.typography.labelLarge,
                                color = IceBlue
                            )
                        }
                        items(mapsPulse.destinationCandidates, key = { it.id }) { candidate ->
                            Surface(
                                color = Color(0xFF0E1522),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.8.dp, accent.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("maps_candidate_${candidate.id}")
                                    .photonLuminousTouch(
                                        pressScale = 0.97f,
                                        onClick = { onConfirmDestination(candidate) }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Outlined.Place, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(candidate.name, style = MaterialTheme.typography.titleSmall, color = GlassWhite)
                                        Text(
                                            text = candidate.addressSummary,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (candidate.latitude != null && candidate.longitude != null) {
                                        IconButton(onClick = { onSaveDestination(candidate) }) {
                                            Icon(Icons.Outlined.BookmarkBorder, contentDescription = "Save place", tint = accent)
                                        }
                                    }
                                    Text("Select", style = MaterialTheme.typography.labelMedium, color = accent)
                                }
                            }
                        }
                    } else {
                        if (mapsPulse.routes.size > 1) item {
                            Text("Compare routes · choose while stopped near departure", color = TextSecondary,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        items(mapsPulse.routes, key = { it.id }) { route ->
                            Surface(
                                color = if (route.isSelected) DeepBlue.copy(alpha = 0.30f) else Color(0xFF0A0E14),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (route.isSelected) accent else GlassWhite.copy(alpha = 0.10f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("route_${route.id}")
                                    .photonLuminousTouch(
                                        pressScale = 0.97f,
                                        onClick = { onSelectRoute(route.id) }
                                    )
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AltRoute,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = route.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = GlassWhite,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(if (route.isSelected) "ACTIVE" else "USE ROUTE",
                                            color = if (route.isSelected) accent else TextSecondary,
                                            style = MaterialTheme.typography.labelSmall)
                                        // These keyless routing providers do not supply live traffic.
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${route.viaRoad} · ${route.durationMin} min est. · ${formatNavigationDistance(route.distanceKm)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            }

        }
    }

    if (showSavedPlaces && !drivingRestricted) {
        AlertDialog(
            onDismissRequest = { showSavedPlaces = false },
            title = { Text("Saved Places", color = GlassWhite) },
            text = {
                if (mapsPulse.savedPlaces.isEmpty()) {
                    Text("No saved places yet. Search for a destination and tap the bookmark icon to save it.", color = TextSecondary)
                } else {
                    Column(
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        mapsPulse.savedPlaces.forEach { place ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(
                                    modifier = Modifier.weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .photonLuminousTouch(pressScale = 0.97f, onClick = {
                                            onConfirmDestination(place.toDestinationCandidate())
                                            showSavedPlaces = false
                                        })
                                        .padding(10.dp)
                                ) {
                                    Text(place.name, color = GlassWhite, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(place.addressSummary, color = TextSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(onClick = { onRemoveSavedPlace(place.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove saved place", tint = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showSavedPlaces = false }) { Text("Close") }
            },
            containerColor = Color(0xFF101722),
            titleContentColor = GlassWhite,
            textContentColor = TextSecondary
        )
    }

    val mapSlot = rememberMovableSlot<Unit> {
        NativeMapLibreView(
            currentLocation = mapsPulse.currentLatLon,
            routePoints = mapsPulse.routePolylineGeo.takeUnless { mapsPulse.isExternalGoogleMapsSyncActive }.orEmpty(),
            routeProgressFraction = mapsPulse.routeProgressFraction,
            allowRouteSnap = com.example.data.maps.RoutePositionStatus.allowsMarkerSnap(telemetry.nextTurnInstruction),
            headingDegrees = telemetry.headingDegrees,
            travelBearing = telemetry.headingDegrees.takeIf { telemetry.hasLiveTravelBearing },
                        retainedTravelBearing = telemetry.lastTravelBearingDegrees,
            livePosition = telemetry.hasTrustedMapPosition,
            navigating = mapsPulse.isNavigating,
            trustedSpeedKmh = telemetry.speedKmh.takeIf { telemetry.reliableSpeed },
            nextTurnDistance = telemetry.nextTurnDistanceLabel,
            accent = accent, modifier = Modifier.fillMaxSize(),
            styleUri = activeMapStyle.second,
            show3DBuildings = activeMapStyle.first == "STREETS",
            referenceTracks = referenceTracks,
            wireframeMode = activeMapStyle.first == "WIREFRAME"
        )
    }
    if (isLandscapeWide && mapFullscreen) {
        Box(modifier = modifier.fillMaxSize()) {
            mapSlot(Unit)
            if (mapsPulse.isNavigating && !searchActive) {
                GuidanceBanner(settings, telemetry, mapsPulse,
                    resolveCockpitDisplay(settings, telemetry, mapsPulse), true,
                    { mapFullscreen = false },
                    Modifier.align(Alignment.TopCenter).statusBarsPadding()
                        .padding(start = 8.dp, end = 64.dp, top = 8.dp)
                        .width(420.dp))
            } else if (!drivingRestricted) GlassChoicePopover(
                title = "MAP",
                labels = mapStyles.map { it.first },
                selectedIndex = mapStyleIndex,
                onSelect = { mapStyleIndex = it },
                accent = accent,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(14.dp)
            )
            Surface(
                onClick = { mapFullscreen = false },
                modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp),
                color = Color(0xE609111B),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) { Text("EXIT FULLSCREEN", color = accent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.labelSmall) }
            googleNavigationButton(Modifier.align(Alignment.BottomStart).padding(14.dp))
        }
    } else if (isLandscapeWide) {
        Row(
            modifier = modifier.fillMaxSize().imePadding(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth(0.42f)
                    .fillMaxHeight(),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(8.dp)
            ) {
                routeContent(Modifier.fillMaxSize())
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight().zIndex(0f)) {
                mapSlot(Unit)
            if (mapsPulse.isNavigating && !searchActive) {
                GuidanceBanner(settings, telemetry, mapsPulse,
                    resolveCockpitDisplay(settings, telemetry, mapsPulse), true,
                    { mapFullscreen = false },
                    Modifier.align(Alignment.TopCenter).statusBarsPadding()
                        .padding(start = 8.dp, end = 64.dp, top = 8.dp)
                        .width(420.dp))
            } else if (!drivingRestricted) GlassChoicePopover(
                title = "MAP",
                labels = mapStyles.map { it.first },
                selectedIndex = mapStyleIndex,
                onSelect = { mapStyleIndex = it },
                accent = accent,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(14.dp)
            )
                Surface(
                    onClick = { mapFullscreen = true },
                    modifier = Modifier.align(Alignment.BottomEnd).padding(14.dp),
                    color = Color(0xE609111B), shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                ) { Text("FULLSCREEN", color = accent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.labelSmall) }

            }
        }
    } else {
        // Smartphone Portrait: Full-bleed interactive map beneath a velocity-responsive Draggable Laminar Sheet
        Box(modifier = modifier.fillMaxSize()) {
            mapSlot(Unit)
            if (mapFullscreen) {
            googleNavigationButton(Modifier.align(Alignment.BottomCenter).padding(bottom = 70.dp))
            if (mapsPulse.isNavigating && !searchActive) {
                GuidanceBanner(settings, telemetry, mapsPulse,
                    resolveCockpitDisplay(settings, telemetry, mapsPulse), true,
                    { mapFullscreen = false },
                    Modifier.align(Alignment.TopCenter).statusBarsPadding()
                        .padding(start = 8.dp, end = 64.dp, top = 8.dp)
                        .width(420.dp))
            }
            }
            if (!mapFullscreen && !isLandscapeWide && !drivingRestricted) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize().imePadding().zIndex(4f)
            ) {
                val searchBarY by animateDpAsState(
                    targetValue = when {
                        searchActive -> 0.dp
                        else -> 56.dp
                    },
                    animationSpec = tween(
                        durationMillis = if (reducedMotion) 0 else LivingFlow.StandardDurationMs,
                        easing = LivingFlow.LaminarEasing
                    ),
                    label = "mapsFloatingSearchPosition"
                )
                LaunchedEffect(searchActive) {
                    if (searchActive) focusRequester.requestFocus()
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = searchBarY)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .statusBarsPadding()
                        .padding(top = 10.dp)
                        .then(if (searchActive) Modifier.fillMaxHeight() else Modifier)
                        .zIndex(8f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!searchActive) {
                        Surface(
                            onClick = { searchActive = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally).fillMaxWidth().heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(26.dp)).opticalGlass(26.dp, GlassWhite)
                                .testTag("maps_search_expand"),
                            color = Color(0xDB101419),
                            shape = RoundedCornerShape(26.dp),
                            border = BorderStroke(0.8.dp, GlassWhite.copy(alpha = 0.20f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.Search, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                                Text("Search destination", color = GlassWhite, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .opticalGlass(24.dp, GlassWhite),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = mapsPulse.destinationQuery,
                            onValueChange = onDestinationQueryChange,
                            modifier = Modifier.weight(1f)
                                .focusRequester(focusRequester)
                                .onFocusChanged { if (it.isFocused) searchActive = true }
                                .testTag("maps_destination_search"),
                            singleLine = true,
                            placeholder = { Text("Search destination…", color = TextSecondary) },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search destination", tint = accent) },
                            trailingIcon = {
                                if (mapsPulse.destinationQuery.isNotBlank()) {
                                    IconButton(onClick = onClearDestinationSearch) {
                                        Icon(Icons.Outlined.Clear, contentDescription = "Clear search", tint = TextSecondary)
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                onSearchDestination(mapsPulse.destinationQuery)
                                keyboardController?.hide()
                            })
                        )
                        IconButton(
                            onClick = {
                                onSearchDestination(mapsPulse.destinationQuery)
                                keyboardController?.hide()
                            },
                            modifier = Modifier.testTag("maps_search_submit")
                        ) {
                            Icon(Icons.Outlined.Search, contentDescription = "Search", tint = accent)
                        }
                    }
                    }
                    val visibleCandidates = if (mapsPulse.destinationQuery.isBlank()) mapsPulse.savedPlaces.map { it.toDestinationCandidate() } else mapsPulse.destinationCandidates
                    if (searchActive && visibleCandidates.isEmpty()) mapsPulse.destinationLookupMessage?.let { message ->
                        Surface(color = Color(0xF2101419), shape = RoundedCornerShape(14.dp)) {
                            Text(message, color = GlassWhite, style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth().padding(12.dp), maxLines = 4)
                        }
                    }
                    if (searchActive && visibleCandidates.isNotEmpty()) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .zIndex(9f)
                                .clip(RoundedCornerShape(18.dp)).opticalGlass(18.dp, GlassWhite),
                            color = Color(0xF2101419),
                            tonalElevation = 0.dp,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(0.8.dp, GlassWhite.copy(alpha = 0.18f))
                        ) {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(visibleCandidates, key = { it.id }) { candidate ->
                                    Surface(
                                        color = Color(0xFF15191D),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                            .photonLuminousTouch(pressScale = 0.97f, onClick = {
                                                onConfirmDestination(candidate)
                                                keyboardController?.hide()
                                                searchActive = false
                                                focusManager.clearFocus()
                                            })
                                    ) {
                                        Column(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                                            Text(candidate.name, color = GlassWhite, style = MaterialTheme.typography.titleSmall)
                                            Text(candidate.addressSummary, color = TextSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            }

            if (!mapFullscreen && !searchActive && !drivingRestricted) GlassChoicePopover(
                title = "MAP",
                labels = mapStyles.map { it.first },
                selectedIndex = mapStyleIndex,
                onSelect = { mapStyleIndex = it },
                accent = accent,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(14.dp).zIndex(2f)
            )
            Surface(
                onClick = { if (!searchActive) mapFullscreen = !mapFullscreen },
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(end = 14.dp, bottom = if (!mapFullscreen) 190.dp else 14.dp)
                    .zIndex(3f),
                color = Color(0xE609111B), shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) { Text(if (mapFullscreen) "EXIT FULLSCREEN" else "FULLSCREEN", color = accent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), style = MaterialTheme.typography.labelSmall) }


            AnimatedVisibility(
                visible = !mapFullscreen && (!searchActive || drivingRestricted),
                enter = fadeIn(tween(if (reducedMotion) 0 else LivingFlow.StandardDurationMs, easing = LivingFlow.LaminarEasing)),
                exit = fadeOut(tween(if (reducedMotion) 0 else LivingFlow.CompactDurationMs, easing = LivingFlow.LaminarEasing)),
                modifier = Modifier.align(Alignment.BottomCenter).zIndex(1f)
            ) {
                DraggableLaminarSheet(
                    minHeight = 168.dp,
                    maxHeight = 440.dp,
                    initialFraction = 0f,
                    modifier = Modifier.testTag("maps_portrait_laminar_sheet")
                ) {
                    routeContent(Modifier.fillMaxSize())
                }
            }
        }
    }
}

