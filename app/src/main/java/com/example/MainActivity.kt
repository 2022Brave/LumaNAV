package com.example

import com.example.ui.components.lumaContinuityChrome
import com.example.ui.components.rememberLumaContinuityMotion
import com.example.ui.components.rememberMovableSlot
import android.Manifest
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import android.os.Build
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import com.example.ui.components.opticalGlass
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.awaitCancellation
import android.os.SystemClock
import com.example.core.cockpit.DriveImmersionPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.UpdateManager
import com.example.core.performance.rememberDisplayPerformance
import com.example.core.cockpit.rememberCockpitAdaptation
import com.example.core.cockpit.ApplyNightDimming
import com.example.core.cockpit.LocalCockpitAdaptation
import com.example.core.cockpit.CockpitLightMode
import com.example.core.configureAppCheck
import com.example.core.BluetoothDriveReceiver
import com.example.data.model.AuvionyxModule
import com.example.ui.components.GlassNavigationRail
import com.example.ui.components.LiquidGlassLens
import com.example.ui.components.LumaMotion
import com.example.ui.screens.AodScreen
import com.example.ui.screens.BootSplashScreen
import com.example.ui.screens.DriveDashboardScreen
import com.example.ui.screens.HudScreen
import com.example.ui.screens.MapsScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AuvionyxTheme
import com.example.ui.theme.GlassWhite
import com.example.ui.theme.LocalAuvionyxPalette
import com.example.ui.theme.LocalAuvionyxMotion
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AuvionyxViewModel
import com.example.widget.LumaNavWidgetProvider
import com.example.navigation.google.GoogleNavigationDisclosure
import androidx.compose.material3.TextButton
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var appViewModel: AuvionyxViewModel? = null
    private val navigationLease = Any()
    private var phoneForeground = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep all cockpit modules visible while this activity is foregrounded.
        // Android resumes normal display timeout when the activity is backgrounded.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Initialize the native map cache only when a map is actually requested.
        UpdateManager.check(applicationContext)

        // Configure Firebase App Check with launch intent before rendering UI or ViewModels.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val viewModel = com.example.car.PhoneNavigationOwner.acquire(application, navigationLease)
        appViewModel = viewModel
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.mapsPulse.collect { state ->
                    if (state.routeRequested && !state.isExternalGoogleMapsSyncActive && !state.hasArrived) {
                        com.example.car.NavigationForegroundService.requestFromVisiblePhone(this@MainActivity)
                    }
                }
            }
        }
        setContent {
            LaunchedEffect(Unit) {
                handleWidgetIntent(intent, viewModel)
                viewModel.handleExternalMapsIntent(intent)
            }
            AuvionyxRootApp(viewModel = viewModel)
        }
    }

    override fun onStart() {
        super.onStart()
        phoneForeground = true
        com.example.car.PhoneNavigationOwner.setPhoneVisible(navigationLease, true)
    }

    override fun onStop() {
        if (phoneForeground) {
            phoneForeground = false
            com.example.car.PhoneNavigationOwner.setPhoneVisible(navigationLease, false)
        }
        super.onStop()
    }

    override fun onDestroy() {
        com.example.car.PhoneNavigationOwner.release(navigationLease)
        appViewModel = null
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        appViewModel?.let { viewModel ->
            handleWidgetIntent(intent, viewModel)
            viewModel.handleExternalMapsIntent(intent)
        }
    }

    private fun handleWidgetIntent(intent: Intent?, viewModel: AuvionyxViewModel) {
        if (intent == null) return
        if (intent.getBooleanExtra(BluetoothDriveReceiver.EXTRA_OPEN_DRIVE, false)) {
            viewModel.navigateTo(AuvionyxModule.DRIVE)
            intent.removeExtra(BluetoothDriveReceiver.EXTRA_OPEN_DRIVE)
        }
        intent.getStringExtra(LumaNavWidgetProvider.EXTRA_MODULE)?.let { route ->
            AuvionyxModule.entries.firstOrNull { it.route == route }?.let(viewModel::navigateTo)
            intent.removeExtra(LumaNavWidgetProvider.EXTRA_MODULE)
        }
        when (intent.getStringExtra(LumaNavWidgetProvider.EXTRA_MEDIA_ACTION)) {
            LumaNavWidgetProvider.ACTION_PLAY_PAUSE -> viewModel.togglePlayPause()
            LumaNavWidgetProvider.ACTION_PREVIOUS -> viewModel.previousTrack()
            LumaNavWidgetProvider.ACTION_NEXT -> viewModel.nextTrack()
        }
        intent.removeExtra(LumaNavWidgetProvider.EXTRA_MEDIA_ACTION)
        LumaNavWidgetProvider.requestRefresh(this)
    }
}

@Composable
fun AuvionyxRootApp(viewModel: AuvionyxViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val showBootSplash by viewModel.showBootSplash.collectAsStateWithLifecycle()
    val activeModule by viewModel.activeModule.collectAsStateWithLifecycle()
    val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(mediaState.currentTrack.title, mediaState.currentTrack.artist, mediaState.isPlaying) {
        LumaNavWidgetProvider.updateLocalMediaState(context, mediaState.currentTrack.title, mediaState.currentTrack.artist, mediaState.isPlaying)
    }
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val mapsPulse by viewModel.mapsPulse.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val updateState by UpdateManager.state.collectAsStateWithLifecycle()

    val activity = context as? ComponentActivity
    val performance = rememberDisplayPerformance(activity, settings.performanceProfile, activeModule == AuvionyxModule.AOD)
    val cockpit = rememberCockpitAdaptation(settings.automaticDayNight, settings.drivingFocus,
        telemetry.isLiveGpsActive && !telemetry.isLocationFallback, telemetry.gpsAccuracyMeters, telemetry.speedKmh,
        telemetry.reliableSpeed, telemetry.speedFixElapsedMillis)
    ApplyNightDimming(activity, settings.automaticDayNight && settings.nightDimming && cockpit.lightMode == CockpitLightMode.NIGHT &&
        activeModule != AuvionyxModule.HUD && activeModule != AuvionyxModule.AOD && !showBootSplash)
    val isHudMode = activeModule == AuvionyxModule.HUD
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val lifecycleOwner = LocalLifecycleOwner.current
    var dismissedUpdateVersion by remember { mutableStateOf<Int?>(null) }
    var googleNoticeAcknowledged by remember { mutableStateOf(GoogleNavigationDisclosure.acknowledged(context)) }
    val updateDialogVisible = googleNoticeAcknowledged && !cockpit.drivingRestricted && updateState.updateAvailable &&
        dismissedUpdateVersion != updateState.latestCode
    var lastInteractionTimeMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var pointerDown by remember { mutableStateOf(false) }
    var isIdleCockpit by remember { mutableStateOf(false) }
    val idleEligible = DriveImmersionPolicy.eligible(activeModule == AuvionyxModule.DRIVE,
        showBootSplash, pointerDown, updateDialogVisible)
    val cockpitIdleActive = isIdleCockpit && idleEligible

    // One foreground-only timer for every layout and orientation. Start after
    // release, not while a finger is held on the map or a menu is open.
    LaunchedEffect(lifecycleOwner, idleEligible, lastInteractionTimeMs) {
        isIdleCockpit = false
        if (idleEligible) lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                delay(DriveImmersionPolicy.TIMEOUT_MS)
                isIdleCockpit = true
                awaitCancellation()
            } finally {
                isIdleCockpit = false
            }
        }
    }

    // Do not reapply immersive mode on every GPS/media recomposition; Android's
    // transient system-bar swipe must remain available. Reapply on foreground.
    LaunchedEffect(lifecycleOwner, activity, isLandscape, activeModule, showBootSplash, cockpitIdleActive) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            activity?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                when {
                    isHudMode || activeModule == AuvionyxModule.AOD || showBootSplash || cockpitIdleActive ->
                        controller.hide(WindowInsetsCompat.Type.systemBars())
                    isLandscape -> {
                        controller.hide(WindowInsetsCompat.Type.statusBars())
                        controller.show(WindowInsetsCompat.Type.navigationBars())
                    }
                    else -> controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
            awaitCancellation()
        }
    }

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                UpdateManager.refreshDownload(context.applicationContext)
                kotlinx.coroutines.delay(1000L)
            }
        }
    }
    com.example.core.cockpit.AutoHudActivation(
        enabled = settings.hudConfig.layFlatToStartHud && !showBootSplash && activeModule == AuvionyxModule.DRIVE,
        telemetry = telemetry, onActivate = { if (viewModel.activeModule.value == AuvionyxModule.DRIVE) viewModel.navigateTo(AuvionyxModule.HUD) })
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var askedInitialLocation by remember { mutableStateOf(false) }
    var isMapsFullscreen by remember { mutableStateOf(false) }

    LaunchedEffect(activeModule) {
        if (activeModule != AuvionyxModule.MAPS) isMapsFullscreen = false
    }

    val startupLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissionsAndGps()
    }

    // Automatically refresh GPS, Google Maps Sync, and MediaSession when returning from Settings or Maps
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndGps()
                googleNoticeAcknowledged = GoogleNavigationDisclosure.acknowledged(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(showBootSplash, googleNoticeAcknowledged) {
        if (!showBootSplash && googleNoticeAcknowledged && !permissions.locationGranted && !askedInitialLocation) {
            askedInitialLocation = true
            startupLocationLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun openPhoneDialer() {
        val dialIntent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:")
        }
        runCatching { context.startActivity(dialIntent) }.onFailure {
            scope.launch {
                snackbarHostState.showSnackbar("No system phone dialer available on this head unit.")
            }
        }
    }

    com.example.ui.components.ProvideMapFacing(
        travelBearing = telemetry.headingDegrees.takeIf { telemetry.hasLiveTravelBearing &&
            telemetry.hasTrustedMapPosition },
        location = mapsPulse.currentLatLon,
        reduceCameraMotion = settings.reducedMotion,
        retainedCourse = telemetry.lastTravelBearingDegrees.takeIf { mapsPulse.isNavigating },
        enabled = !showBootSplash && activeModule in setOf(AuvionyxModule.DRIVE, AuvionyxModule.MAPS,
            AuvionyxModule.HUD, AuvionyxModule.AOD)
    ) {
    AuvionyxTheme(
        adaptiveAccentColor = mediaState.currentTrack.adaptiveColor,
        useAdaptiveAlbumColors = settings.useAdaptiveAlbumColors,
        presetAccentColor = settings.automotiveThemePreset.color,
        reducedMotion = settings.reducedMotion || performance.decision.reduceMotion || cockpit.drivingRestricted,
        performance = performance,
        highContrast = settings.daylightHighContrast || (settings.automaticDayNight && cockpit.lightMode == CockpitLightMode.DAY),
        cockpit = cockpit
    ) {
        val chromeReduced = LocalAuvionyxMotion.current.reducedMotion
        if (showBootSplash) {
            BootSplashScreen(onBootComplete = { viewModel.finishBootSplash() })
            return@AuvionyxTheme
        }

        if (!googleNoticeAcknowledged) {
            AlertDialog(
                onDismissRequest = {},
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                title = { Text("Google navigation information") },
                text = { Text(GoogleNavigationDisclosure.MESSAGE) },
                confirmButton = {
                    Button(onClick = {
                        GoogleNavigationDisclosure.acknowledge(context)
                        googleNoticeAcknowledged = true
                    }) { Text("Continue") }
                },
                dismissButton = {
                    TextButton(onClick = { GoogleNavigationDisclosure.openTerms(context) }) { Text("View terms") }
                }
            )
        }
        if (updateDialogVisible) {
            com.example.ui.components.UpdateReleaseDialog(
                state = updateState,
                onDismiss = { dismissedUpdateVersion = updateState.latestCode },
                onAction = { UpdateManager.downloadAndInstall(context.applicationContext) }
            )
        }

        if (activeModule == AuvionyxModule.AOD) {
            BackHandler { viewModel.navigateTo(AuvionyxModule.DRIVE) }
            AodScreen(
                aodStyle = settings.aodStyle,
                telemetry = telemetry,
                useMetricUnits = settings.useMetricUnits,
                currentLocation = mapsPulse.currentLatLon,
                routePoints = mapsPulse.routePolylineGeo,
                routeProgressFraction = mapsPulse.routeProgressFraction,
                headingDegrees = telemetry.headingDegrees,
                isNavigating = mapsPulse.isNavigating,
                nowPlayingTitle = mediaState.currentTrack.title.takeIf { mediaState.isExternalSessionActive || mediaState.userStartedLocalPlayback },
                nowPlayingArtist = mediaState.currentTrack.artist,
                hasActiveMedia = mediaState.isExternalSessionActive || mediaState.userStartedLocalPlayback,
                onSelectAodStyle = { viewModel.setAodStyle(it) },
                onExitAod = { viewModel.navigateTo(AuvionyxModule.DRIVE) },
                overspeedThresholdKmh = settings.overspeedThresholdKmh,
                externalGuidance = mapsPulse.isExternalGoogleMapsSyncActive,
                navigationSourceLabel = mapsPulse.navigationSourceLabel
            )
            return@AuvionyxTheme
        }

        BackHandler(enabled = activeModule != AuvionyxModule.DRIVE) {
            viewModel.navigateTo(AuvionyxModule.DRIVE)
        }

        var isMusicChromeVisible by remember { mutableStateOf(true) }

        LaunchedEffect(lastInteractionTimeMs, activeModule) {
            if (activeModule == AuvionyxModule.MUSIC) {
                val interactionAtStart = lastInteractionTimeMs
                isMusicChromeVisible = true
                delay(5_000L)
                if (lastInteractionTimeMs == interactionAtStart && activeModule == AuvionyxModule.MUSIC) {
                    isMusicChromeVisible = false
                }
            } else {
                isMusicChromeVisible = true
            }
        }

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBlack),
            containerColor = ObsidianBlack,
            snackbarHost = { if (!isHudMode) SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack)
                    .padding(innerPadding)
                    .pointerInput(Unit) {
                        try {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val pressed = event.changes.any { it.pressed }
                                    if (pressed || pointerDown) {
                                        lastInteractionTimeMs = SystemClock.elapsedRealtime()
                                        isIdleCockpit = false
                                    }
                                    pointerDown = pressed
                                }
                            }
                        } finally {
                            // A module/window change can cancel a gesture.
                            pointerDown = false
                        }
                    }
            ) {
                // Covers 1280x800 Blaupunkt across all DPI tiers (560dp+ landscape) as well as wide tablets
                val isLandscapeWide = isLandscape && (maxWidth >= 480.dp)
                val compactLandscape = maxHeight < 310.dp || maxWidth < 680.dp

                val continuity = rememberLumaContinuityMotion(isLandscapeWide,
                    !chromeReduced && activeModule != AuvionyxModule.HUD)
                val moduleSlot = rememberMovableSlot<Pair<Boolean, Boolean>> { (wide, idle) ->
                    ModuleContentRouter(
                        activeModule = activeModule, isLandscapeWide = wide, isIdleCockpit = idle,
                        viewModel = viewModel, onMapsFullscreenChanged = { isMapsFullscreen = it },
                        onMusicChromeInteraction = {
                            lastInteractionTimeMs = SystemClock.elapsedRealtime()
                            isMusicChromeVisible = true
                        }
                    )
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    if (isLandscapeWide) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(
                                    horizontal = if (cockpitIdleActive || isHudMode || isMapsFullscreen) 0.dp else if (compactLandscape) 4.dp else 14.dp,
                                    vertical = if (cockpitIdleActive || isHudMode || isMapsFullscreen) 0.dp else 4.dp
                                ),
                            horizontalArrangement = Arrangement.spacedBy(if (cockpitIdleActive || isHudMode || isMapsFullscreen) 0.dp else 12.dp)
                        ) {
                            AnimatedVisibility(
                                visible = !cockpitIdleActive && !isHudMode && !isMapsFullscreen &&
                                    (activeModule != AuvionyxModule.MUSIC || isMusicChromeVisible),
                                enter = if (chromeReduced) EnterTransition.None else fadeIn(tween(LumaMotion.StandardDurationMs, easing = LumaMotion.LaminarEasing)) +
                                    expandHorizontally(tween(LumaMotion.StandardDurationMs, easing = LumaMotion.LaminarEasing)) +
                                    slideInHorizontally(LumaMotion.LaminarIntOffsetSpec) { -it / 3 },
                                exit = if (chromeReduced) ExitTransition.None else fadeOut(tween(LumaMotion.CompactDurationMs, easing = LumaMotion.LaminarEasing)) +
                                    shrinkHorizontally(tween(LumaMotion.StandardDurationMs, easing = LumaMotion.LaminarEasing)) +
                                    slideOutHorizontally(LumaMotion.LaminarIntOffsetSpec) { -it / 3 }
                            ) {
                                GlassNavigationRail(
                                    activeModule = activeModule,
                                    onSelectModule = { viewModel.navigateTo(it) },
                                    modifier = Modifier.width(if (compactLandscape) 56.dp else 64.dp)
                                        .lumaContinuityChrome(continuity, landscape = true),
                                    gpsStatus = when {
                                        telemetry.hasTrustedMapPosition -> "GPS"
                                        telemetry.isLiveGpsActive && !telemetry.isLocationFallback -> "WEAK"
                                        else -> "WAIT"
                                    },
                                    gpsLive = telemetry.hasTrustedMapPosition
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                moduleSlot(true to cockpitIdleActive)
                            }
                        }

                    } else {
                        if (activeModule == AuvionyxModule.DRIVE) {
                            Box(Modifier.fillMaxSize()) {
                                moduleSlot(false to cockpitIdleActive)
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = !isHudMode && !cockpitIdleActive,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                        .lumaContinuityChrome(continuity, landscape = false),
                                    enter = if (chromeReduced) EnterTransition.None else fadeIn(tween(LumaMotion.StandardDurationMs, easing = LumaMotion.LaminarEasing)) +
                                        slideInVertically(tween(LumaMotion.StandardDurationMs, easing = LumaMotion.LaminarEasing)) { it / 2 },
                                    exit = if (chromeReduced) ExitTransition.None else fadeOut(tween(LumaMotion.CompactDurationMs, easing = LumaMotion.LaminarEasing)) +
                                        slideOutVertically(tween(LumaMotion.CompactDurationMs, easing = LumaMotion.LaminarEasing)) { it / 2 }
                                ) {
                                    SmartphoneBottomNavBar(
                                        activeModule = activeModule,
                                        onSelectModule = { viewModel.navigateTo(it) }
                                    )
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier.fillMaxWidth().weight(1f)
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                            ) {
                                moduleSlot(false to false)
                            }
                            Box(Modifier.lumaContinuityChrome(continuity, landscape = false)) {
                                MusicAwareBottomDock(
                                    visible = !isHudMode && (activeModule != AuvionyxModule.MUSIC || isMusicChromeVisible),
                                    activeModule = activeModule,
                                    onSelectModule = { viewModel.navigateTo(it) },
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

@Composable
private fun ModuleContentRouter(
    activeModule: AuvionyxModule,
    isLandscapeWide: Boolean,
    isIdleCockpit: Boolean,
    viewModel: AuvionyxViewModel,
    onMapsFullscreenChanged: (Boolean) -> Unit,
    onMusicChromeInteraction: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val mediaState by viewModel.mediaState.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val mapsPulse by viewModel.mapsPulse.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val reducedMotion = LocalAuvionyxMotion.current.reducedMotion
    val drivingRestricted = LocalCockpitAdaptation.current.drivingRestricted

    AnimatedContent(
        targetState = activeModule,
        transitionSpec = {
            val mapModules = setOf(AuvionyxModule.DRIVE, AuvionyxModule.MAPS, AuvionyxModule.HUD, AuvionyxModule.AOD)
            if (reducedMotion || initialState in mapModules || targetState in mapModules) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                (fadeIn(tween(LumaMotion.StandardDurationMs, easing = LumaMotion.LaminarEasing)) +
                    slideInHorizontally(animationSpec = LumaMotion.LaminarIntOffsetSpec) { it / 16 }) togetherWith
                    (fadeOut(tween(LumaMotion.CompactDurationMs, easing = LumaMotion.LaminarEasing)) +
                        slideOutHorizontally(animationSpec = LumaMotion.LaminarIntOffsetSpec) { -it / 16 })
            }
        },
        label = "moduleRouter"
    ) { module ->
        when (module) {
            AuvionyxModule.DRIVE -> DriveDashboardScreen(
                isLandscapeWide = isLandscapeWide,
                isIdleCockpit = isIdleCockpit,
                settings = settings,
                telemetry = telemetry,
                mediaState = mediaState,
                mapsPulse = mapsPulse,
                onSelectModule = { viewModel.navigateTo(it) },
                onPlayPause = { viewModel.togglePlayPause() },
                onNextTrack = { viewModel.nextTrack() },
                onPrevTrack = { viewModel.previousTrack() },
            )

            AuvionyxModule.MAPS -> MapsScreen(
                isLandscapeWide = isLandscapeWide,
                settings = settings,
                telemetry = telemetry,
                mapsPulse = mapsPulse,
                locationGranted = permissions.locationGranted,
                notificationAccessGranted = permissions.notificationAccessGranted,
                onPermissionUpdated = { viewModel.refreshPermissionsAndGps() },
                onConfirmDestination = { viewModel.confirmDestinationCandidate(it) },
                onSaveDestination = { viewModel.saveDestination(it) },
                onRemoveSavedPlace = { viewModel.removeSavedDestination(it) },
                onDestinationQueryChange = { viewModel.updateMapsDestinationQuery(it) },
                onSearchDestination = { viewModel.searchDestinationFromMaps(it) },
                onSearchPitStop = { viewModel.searchPitStop(it) },
                onClearDestinationSearch = { viewModel.clearDestinationQuery() },
                onStopNavigation = { viewModel.clearDestinationSearch() },
                onSelectMarker = { viewModel.selectMarker(it) },
                onSelectRoute = { viewModel.selectRoute(it) },
                onToggleNavigation = { viewModel.toggleNavigation() },
                onStartGoogleNavigation = { destination ->
                    val launch = com.example.navigation.google.GoogleNavigationActivity.createIntent(
                        context, destination.name, destination.latitude, destination.longitude,
                        settings.routingPreferences.avoidTolls,
                        settings.routingPreferences.avoidHighways,
                        settings.routingPreferences.avoidFerries
                    )
                    if (launch != null) {
                        // Pause the native engine before Google acquires guidance ownership.
                        // Return to Maps leaves the original journey paused for explicit resumption.
                        if (mapsPulse.routeRequested || mapsPulse.isNavigating) viewModel.toggleNavigation()
                        context.startActivity(launch)
                    }
                },
                onToggleTraffic = { viewModel.setTrafficOverlay(!settings.showTrafficOverlay) },
                onToggleSatellite = { viewModel.setSatelliteGrid(!settings.showSatelliteGrid) },
                onMapFullscreenChanged = onMapsFullscreenChanged
            )

            AuvionyxModule.MUSIC -> MusicScreen(
                isLandscapeWide = isLandscapeWide,
                settings = settings,
                mediaState = mediaState,
                onSelectSource = { viewModel.selectMediaSource(it) },
                onSelectTrack = { viewModel.selectTrack(it) },
                onPlayPause = { viewModel.togglePlayPause() },
                onNextTrack = { viewModel.nextTrack() },
                onPrevTrack = { viewModel.previousTrack() },
                onToggleShuffle = { viewModel.toggleShuffle() },
                onToggleRepeat = { viewModel.toggleRepeat() },
                onSeek = { viewModel.seekTo(it) },
                onToggleAdaptiveColors = { viewModel.setAdaptiveAlbumColors(it) },
                onChromeInteraction = onMusicChromeInteraction
            )

            AuvionyxModule.HUD -> HudScreen(
                isLandscapeWide = isLandscapeWide,
                hudConfig = settings.hudConfig,
                settings = settings,
                telemetry = telemetry,
                mediaState = mediaState,
                currentLocation = mapsPulse.currentLatLon,
                routePoints = mapsPulse.routePolylineGeo,
                routeProgressFraction = mapsPulse.routeProgressFraction,
                headingDegrees = telemetry.headingDegrees,
                isNavigating = mapsPulse.isNavigating,
                onSelectModule = { viewModel.navigateTo(it) },
                navigationSourceLabel = mapsPulse.navigationSourceLabel,
                externalGuidance = mapsPulse.isExternalGoogleMapsSyncActive,
                onExitHud = { viewModel.navigateToPreviousModule() },
                onUpdateHudConfig = { viewModel.updateHudConfig(it) },
                onPlayPause = { viewModel.togglePlayPause() },
                onNextTrack = { viewModel.nextTrack() },
                onPrevTrack = { viewModel.previousTrack() }
            )

            AuvionyxModule.SETTINGS -> if (drivingRestricted) {
                Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Driving focus", color = GlassWhite, style = MaterialTheme.typography.titleLarge)
                    Text("Settings are available after a confirmed stop. Navigation and playback remain available.",
                        color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { viewModel.navigateTo(AuvionyxModule.DRIVE) }) { Text("Return to Drive") }
                }
            } else SettingsScreen(
                settings = settings,
                permissions = permissions,
                tripHistory = viewModel.tripHistory.collectAsStateWithLifecycle().value,
                onDeleteTrip = { viewModel.deleteTrip(it) },
                onClearTripHistory = { viewModel.clearTripHistory() },
                onRefreshPermissions = { viewModel.refreshPermissionsAndGps() },
                onSetAdaptiveAlbumColors = { viewModel.setAdaptiveAlbumColors(it) },
                onSetAutomotiveThemePreset = { viewModel.setAutomotiveThemePreset(it) },
                onSetOverspeedThreshold = { viewModel.setOverspeedThreshold(it) },
                onSetDaylightHighContrast = { viewModel.setDaylightHighContrast(it) },
                onSetAutomaticDayNight = { viewModel.setAutomaticDayNight(it) },
                onSetNightDimming = { viewModel.setNightDimming(it) },
                onSetDrivingFocus = { viewModel.setDrivingFocus(it) },
                onSetRouteAvoidance = { option, enabled -> viewModel.setRouteAvoidance(option, enabled) },
                onSetReducedMotion = { viewModel.setReducedMotion(it) },
                onSetPerformanceProfile = { viewModel.setPerformanceProfile(it) },
                allowRenderingLab = activeModule == AuvionyxModule.SETTINGS && !mapsPulse.isNavigating && !mapsPulse.routeRequested &&
                    telemetry.isLiveGpsActive && telemetry.reliableSpeed && telemetry.speedKmh == 0 &&
                    android.os.SystemClock.elapsedRealtime() - telemetry.speedFixElapsedMillis in 0L..5_000L,
                onSetDashboardRatio = { viewModel.setDashboardRatio(it) },
                onSetHudConfig = { viewModel.updateHudConfig(it) },
                onSetMetricUnits = { viewModel.setMetricUnits(it) },
                onSetTrafficOverlay = { viewModel.setTrafficOverlay(it) },
                onSetSatelliteGrid = { viewModel.setSatelliteGrid(it) },
                onSetOptionalLauncher = { viewModel.setOptionalCarLauncher(it) }
            )

            AuvionyxModule.AOD -> Unit
        }
    }
}


@Composable
private fun MusicAwareBottomDock(
    visible: Boolean,
    activeModule: AuvionyxModule,
    onSelectModule: (AuvionyxModule) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val perf = com.example.core.performance.LocalDisplayPerformance.current
    val constrained = perf.batterySaver || perf.thermalStatus >= 2 || perf.decision.mapFps <= 30
    val enterMs = com.example.ui.components.LumaMotionTiming.duration(com.example.ui.components.LumaMotionTiming.STANDARD, reduced, constrained)
    val exitMs = com.example.ui.components.LumaMotionTiming.duration(com.example.ui.components.LumaMotionTiming.EXIT, reduced, constrained)
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = if (reduced) EnterTransition.None else fadeIn(tween(enterMs, easing = LumaMotion.LaminarEasing)) +
            slideInVertically(tween(enterMs, easing = LumaMotion.LaminarEasing)) { it / 4 },
        exit = if (reduced) ExitTransition.None else fadeOut(tween(exitMs, easing = LumaMotion.LaminarEasing)) +
            slideOutVertically(tween(exitMs, easing = LumaMotion.LaminarEasing)) { it / 4 }
    ) {
        SmartphoneBottomNavBar(activeModule = activeModule, onSelectModule = onSelectModule)
    }
}

@Composable
private fun SmartphoneBottomNavBar(
    activeModule: AuvionyxModule,
    onSelectModule: (AuvionyxModule) -> Unit
) {
    val navAccent = LocalAuvionyxPalette.current.accentPrimary
    val navItems = listOf(
        Triple(AuvionyxModule.DRIVE, Icons.Outlined.Home, "Drive"),
        Triple(AuvionyxModule.MAPS, Icons.Outlined.Navigation, "Maps"),
        Triple(AuvionyxModule.MUSIC, Icons.Outlined.MusicNote, "Music"),
        Triple(AuvionyxModule.HUD, Icons.Outlined.Speed, "HUD"),
        Triple(AuvionyxModule.AOD, Icons.Outlined.Nightlight, "AOD"),
        Triple(AuvionyxModule.SETTINGS, Icons.Outlined.Settings, "Settings")
    )
    val reduced = LocalAuvionyxMotion.current.reducedMotion
    val selectedIndex = navItems.indexOfFirst { it.first == activeModule }.coerceAtLeast(0)
    val lens = com.example.ui.components.rememberRubberLens(selectedIndex, navItems.size, reduced)
    Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
        .padding(horizontal = 6.dp, vertical = 5.dp), contentAlignment = Alignment.Center) {
    Surface(
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        color = Color(0xB80B1115),
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(0.7.dp, GlassWhite.copy(alpha = 0.27f))
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .opticalGlass(28.dp, GlassWhite, allowNativeBackdrop = true).padding(horizontal = 4.dp, vertical = 3.dp)) {
            val compact = maxWidth < 340.dp
            val gap = if (compact) 1.dp else 3.dp
            val cell = ((maxWidth - gap * 5) / 6).coerceAtLeast(0.dp)
            com.example.ui.components.RubberLens(
                bounds = lens, pitch = cell + gap, cell = cell, crossSize = 50.dp,
                vertical = false, accent = navAccent)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                navItems.forEach { (module, icon, label) ->
                    val selected = activeModule == module
                    LiquidGlassLens(
                        selected = selected,
                        onClick = { onSelectModule(module) },
                        cornerRadius = 18.dp,
                        testTag = "phone_nav_${module.route}",
                        showSelectionSurface = false,
                        modifier = Modifier.weight(1f).height(50.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            val iconScale = animateFloatAsState(if (selected) 1.08f else 1f,
                                if (reduced) tween(0) else androidx.compose.animation.core.spring(dampingRatio = .84f, stiffness = 480f), label = "dockIcon")
                            Icon(imageVector = icon, contentDescription = label, tint = if (selected) navAccent else GlassWhite.copy(alpha = 0.78f), modifier = Modifier.size(21.dp).graphicsLayer {
                                scaleX = iconScale.value; scaleY = iconScale.value
                            })
                            Spacer(Modifier.height(2.dp))
                            if (!compact || selected) Text(text = label, style = MaterialTheme.typography.labelSmall, color = if (selected) navAccent else TextSecondary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
}

