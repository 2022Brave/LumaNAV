package com.example.navigation.google

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.BuildConfig
import com.example.car.PhoneNavigationOwner
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.GoogleMap
import com.google.android.libraries.navigation.NavigationApi
import com.google.android.libraries.navigation.NavigationView
import com.google.android.libraries.navigation.Navigator
import com.google.android.libraries.navigation.RoutingOptions
import com.google.android.libraries.navigation.Waypoint

/** First Google-powered route experience; native journeys remain paused on return. */
class GoogleNavigationActivity : ComponentActivity() {
    private val session = GoogleNavigationSession()
    private val lease = Any()
    private var ownsLease = false
    private var navigator: Navigator? = null
    private var navigationView: NavigationView? = null
    private lateinit var mapContainer: FrameLayout
    private lateinit var status: TextView
    private lateinit var action: Button
    private lateinit var stop: Button
    private var started = false
    private var resumed = false
    private var notificationPrompted = false
    private var initialRequestMade = false
    private var permissionRequestInFlight = false
    private var resumePreparation = false
    private var savedMapState: Bundle? = null
    private var latitude = Double.NaN
    private var longitude = Double.NaN
    private var arrivalListener: Navigator.ArrivalListener? = null
    private var routeListener: Navigator.RouteChangedListener? = null
    private val validation by lazy { GoogleValidationMonitor(this) }
    private val validationHandler = Handler(Looper.getMainLooper())
    private val recovery by lazy { GoogleTripRecovery(this) }
    private val routeHandler = Handler(Looper.getMainLooper())
    private var routeTimeout: Runnable? = null

    private fun cancelRouteTimeout() {
        routeTimeout?.let { routeHandler.removeCallbacks(it) }
        routeTimeout = null
    }

    private fun clearSdkRoute(ready: Navigator) {
        runCatching { ready.stopGuidance() }
        runCatching { ready.clearDestinations() }
    }

    private fun failPreparation(ticket: Long, message: String) {
        if (!isCurrent(ticket) || !session.fail(ticket)) return
        cancelRouteTimeout()
        navigator?.let { clearSdkRoute(it) }
        showFailure(message)
    }
    private var validationDialog: AlertDialog? = null
    private var validationText: TextView? = null
    private var mapLoaded = false
    private var mapReady = false
    private var disclosureDialog: AlertDialog? = null
    private val validationTick = object : Runnable {
        override fun run() {
            if (!resumed || validationDialog?.isShowing != true) return
            updateValidationText()
            validationHandler.postDelayed(this, 1000L)
        }
    }

    private val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permissionRequestInFlight = false
        if (hasFineLocation()) {
            resumePreparation = true
            if (resumed) { resumePreparation = false; prepareRoute() }
        } else showFailure("Precise location is required. Enable it in Android app permissions, then retry.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        latitude = intent.getDoubleExtra(LATITUDE, Double.NaN)
        longitude = intent.getDoubleExtra(LONGITUDE, Double.NaN)
        savedMapState = savedInstanceState?.getBundle(MAP_STATE)
        buildUi()
        ownsLease = GoogleNavigationSession.validDestination(latitude, longitude) &&
            GoogleNavigationLease.acquire(lease)
        if (ownsLease) PhoneNavigationOwner.pauseForGoogleNavigation()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = requestExit()
        })
        if (!GoogleNavigationSession.validDestination(latitude, longitude)) {
            showFailure("This destination has no valid coordinates. Return to Maps and choose another place.")
            action.isEnabled = false
        } else if (!ownsLease) {
            showFailure("Another Google navigation session is already open.")
            action.isEnabled = false
        } else if (savedInstanceState != null) {
            // Process/Activity recreation is not consent to recalculate or start guidance.
            initialRequestMade = true
            status.text = "Trip interrupted. Recalculate when ready."
            action.text = "Calculate"
            action.isEnabled = true
        }
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        header.addView(TextView(this).apply {
            text = intent.getStringExtra(TITLE).orEmpty().ifBlank { "Google navigation" }
            setTextColor(Color.rgb(0, 217, 245))
            textSize = 18f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        status = TextView(this).apply {
            text = "Preparing Google navigation…"
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(0, dp(4), 0, dp(4))
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        header.addView(status)
        root.addView(header)
        mapContainer = FrameLayout(this)
        root.addView(mapContainer, LinearLayout.LayoutParams(-1, 0, 1f))
        val buttons = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        action = Button(this).apply {
            text = "Retry"
            isEnabled = false
            setOnClickListener {
                if (session.phase == GoogleNavigationSession.Phase.READY) startGuidance()
                else prepareRoute()
            }
        }
        stop = Button(this).apply {
            text = "Stop"
            isEnabled = false
            setOnClickListener {
                stopGuidance()
                status.text = "Google navigation stopped."
            }
        }
        buttons.addView(action, LinearLayout.LayoutParams(0, dp(52), 1f))
        buttons.addView(stop, LinearLayout.LayoutParams(0, dp(52), 1f))
        buttons.addView(Button(this).apply {
            text = "Maps"
            contentDescription = "End Google navigation and return to Maps"
            setOnClickListener { requestExit() }
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        buttons.addView(Button(this).apply {
            text = "Checks"
            contentDescription = "Check Google map and GPS status"
            setOnClickListener { showValidation() }
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        root.addView(buttons)
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
    }

    private fun hasFineLocation() = ContextCompat.checkSelfPermission(
        this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun prepareRoute() {
        if (!resumed || !ownsLease || permissionRequestInFlight || !GoogleNavigationSession.validDestination(latitude, longitude)) return
        if (!GoogleNavigationDisclosure.acknowledged(this)) {
            if (disclosureDialog?.isShowing != true) {
                disclosureDialog = GoogleNavigationDisclosure.showIfNeeded(this) {
                    disclosureDialog = null
                    resumePreparation = true
                    if (resumed) { resumePreparation = false; prepareRoute() }
                }
            }
            return
        }
        if (BuildConfig.MAPS_API_KEY.isBlank() || BuildConfig.MAPS_API_KEY == "DEFAULT_API_KEY") {
            showFailure("Google navigation is not configured in this build. Install a build with the Navigation key.")
            return
        }
        val availability = GoogleApiAvailability.getInstance()
        val result = availability.isGooglePlayServicesAvailable(this)
        if (result != ConnectionResult.SUCCESS) {
            showFailure("Google Play services is missing or needs an update on this device.")
            if (availability.isUserResolvableError(result)) availability.getErrorDialog(this, result, 701)?.show()
            return
        }
        if (!hasFineLocation()) {
            permissionRequestInFlight = true
            permissionRequest.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            return
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !notificationPrompted) {
            // Notification denial does not block foreground navigation.
            permissionRequestInFlight = true
            notificationPrompted = true
            permissionRequest.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
            return
        }
        val ticket = session.begin() ?: return
        status.text = "Connecting to Google navigation…"
        action.isEnabled = false
        stop.isEnabled = true
        try {
            if (navigationView == null) {
                val view = NavigationView(this)
                navigationView = view
                mapContainer.addView(view, FrameLayout.LayoutParams(-1, -1))
                view.onCreate(savedMapState)
                savedMapState = null
                if (started) view.onStart()
                if (resumed) view.onResume()
                // Diagnostics are best-effort and must never abort route preparation.
                runCatching {
                    view.getMapAsync { map ->
                        if (navigationView === view && !isDestroyed && !isFinishing) {
                            mapReady = true
                            runCatching {
                                map.setOnMapLoadedCallback {
                                    if (navigationView === view && !isDestroyed && !isFinishing) {
                                        mapLoaded = true
                                        updateValidationText()
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val existing = navigator
            if (existing != null) calculateRoute(existing, ticket)
            else NavigationApi.getNavigator(this, object : NavigationApi.NavigatorListener {
                override fun onNavigatorReady(ready: Navigator) {
                    runOnUiThread {
                        if (!isCurrent(ticket)) {
                            // A new screen may already own the singleton; never clear its route.
                            if (GoogleNavigationLease.isUnowned() ||
                                (GoogleNavigationLease.owns(lease) &&
                                    session.phase in setOf(GoogleNavigationSession.Phase.STOPPED, GoogleNavigationSession.Phase.FAILED) &&
                                    navigator == null)) runCatching { ready.cleanup() }
                            return@runOnUiThread
                        }
                        if (navigator === ready) return@runOnUiThread
                        navigator = ready
                        try {
                            registerListeners(ready)
                            calculateRoute(ready, ticket)
                        } catch (_: RuntimeException) {
                            // Registration may have only partially succeeded; reset before retry.
                            removeListeners(ready)
                            failPreparation(ticket, "Google could not request this route. Retry or choose another destination.")
                            runCatching { ready.cleanup() }
                            navigator = null
                        }
                    }
                }
                override fun onError(errorCode: Int) {
                    runOnUiThread {
                        if (isCurrent(ticket)) {
                            failPreparation(ticket, when (errorCode) {
                                NavigationApi.ErrorCode.NOT_AUTHORIZED ->
                                    "Google rejected this build. Check Navigation SDK enablement, billing, package and signing SHA-1 restrictions."
                                NavigationApi.ErrorCode.TERMS_NOT_ACCEPTED ->
                                    "Accept Google's navigation terms to continue."
                                NavigationApi.ErrorCode.NETWORK_ERROR ->
                                    "Google navigation could not connect. Check your internet connection and retry."
                                NavigationApi.ErrorCode.LOCATION_PERMISSION_MISSING ->
                                    "Precise location permission is required."
                                else -> "Google navigation could not start (error $errorCode). Retry when ready."
                            })
                        }
                    }
                }
            })
        } catch (_: RuntimeException) {
            failPreparation(ticket, "Google navigation could not initialise on this device. Retry or return to Maps.")
        }
    }

    private fun calculateRoute(ready: Navigator, ticket: Long) {
        if (!isCurrent(ticket)) return
        status.text = "Calculating Google route…"
        val waypoint = Waypoint.builder().setLatLng(latitude, longitude)
            .setTitle(intent.getStringExtra(TITLE).orEmpty().ifBlank { "Destination" }).build()
        val options = RoutingOptions().travelMode(RoutingOptions.TravelMode.DRIVING)
            .avoidTolls(intent.getBooleanExtra(AVOID_TOLLS, false))
            .avoidHighways(intent.getBooleanExtra(AVOID_HIGHWAYS, false))
            .avoidFerries(intent.getBooleanExtra(AVOID_FERRIES, false))
            .locationTimeoutMs(30_000L)
        cancelRouteTimeout()
        val timeout = Runnable {
            failPreparation(ticket, "Route calculation timed out. Check location and internet, then retry.")
        }
        routeTimeout = timeout
        routeHandler.postDelayed(timeout, 60_000L)
        ready.setDestination(waypoint, options).setOnResultListener { result ->
            runOnUiThread {
                if (!isCurrent(ticket)) return@runOnUiThread
                if (result == Navigator.RouteStatus.OK && session.routeReady(ticket)) {
                    cancelRouteTimeout()
                    status.text = "Google route ready. Tap Start guidance."
                    action.text = "Start"
                    action.isEnabled = true
                    runCatching { navigationView?.showRouteOverview() }
                } else {
                    failPreparation(ticket, when (result) {
                        Navigator.RouteStatus.LOCATION_DISABLED -> "Turn on device location and retry."
                        Navigator.RouteStatus.LOCATION_UNKNOWN -> "Waiting for a precise location. Move to an open area and retry."
                        Navigator.RouteStatus.NETWORK_ERROR -> "Route request failed. Check your internet connection and retry."
                        Navigator.RouteStatus.QUOTA_CHECK_FAILED -> "Google navigation quota check failed. Check your Cloud project quota and billing."
                        Navigator.RouteStatus.NO_ROUTE_FOUND -> "Google could not find a driving route to this destination."
                        else -> "Google route unavailable ($result). Retry or choose another destination."
                    })
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun startGuidance() {
        val ready = navigator ?: return
        if (!resumed) return
        if (!hasFineLocation()) {
            stopGuidance(clearRecovery = false)
            showFailure("Precise location permission is required to start guidance.")
            return
        }
        if (!session.start()) return
        try {
            ready.setAudioGuidance(Navigator.AudioGuidance.VOICE_ALERTS_AND_GUIDANCE)
            ready.startGuidance()
            val saved = recovery.write(GoogleTripInput(
                intent.getStringExtra(TITLE).orEmpty().take(512), latitude, longitude,
                intent.getBooleanExtra(AVOID_TOLLS, false), intent.getBooleanExtra(AVOID_HIGHWAYS, false),
                intent.getBooleanExtra(AVOID_FERRIES, false), System.currentTimeMillis()))
            navigationView?.getMapAsync { map ->
                if (session.phase == GoogleNavigationSession.Phase.GUIDING && GoogleNavigationLease.owns(lease)) {
                    runCatching { map.followMyLocation(GoogleMap.CameraPerspective.TILTED) }
                }
            }
            action.isEnabled = false
            status.text = if (saved) "Google guidance active · voice on" else "Google guidance active · trip recovery unavailable"
        } catch (_: RuntimeException) {
            stopGuidance(clearRecovery = false)
            showFailure("Google guidance could not start. Check device location and retry.")
        }
    }

    private fun registerListeners(ready: Navigator) {
        arrivalListener = Navigator.ArrivalListener { event ->
            runOnUiThread {
                if (GoogleNavigationLease.owns(lease) && event.isFinalDestination && session.arrive()) {
                    recovery.clear()
                    clearSdkRoute(ready)
                    status.text = "Google reports arrival at the destination's road access point."
                    action.text = "Retry"
                    action.isEnabled = true
                    stop.isEnabled = false
                }
            }
        }
        arrivalListener?.let { ready.addArrivalListener(it) }
        routeListener = Navigator.RouteChangedListener {
            runOnUiThread {
                if (GoogleNavigationLease.owns(lease) && session.phase == GoogleNavigationSession.Phase.GUIDING) {
                    status.text = "Google route updated · guidance active"
                }
            }
        }
        routeListener?.let { ready.addRouteChangedListener(it) }
    }

    private fun removeListeners(ready: Navigator) {
        arrivalListener?.let { runCatching { ready.removeArrivalListener(it) } }
        routeListener?.let { runCatching { ready.removeRouteChangedListener(it) } }
        arrivalListener = null
        routeListener = null
    }

    private fun isCurrent(ticket: Long) = !isFinishing && !isDestroyed &&
        GoogleNavigationLease.owns(lease) && session.acceptsPreparation(ticket)

    private fun showFailure(message: String) {
        status.text = message
        action.text = "Retry"
        action.isEnabled = ownsLease
        stop.isEnabled = false
    }

    private fun stopGuidance(clearRecovery: Boolean = true) {
        cancelRouteTimeout()
        session.stop()
        if (GoogleNavigationLease.owns(lease)) {
            if (clearRecovery) recovery.clear()
            navigator?.let { clearSdkRoute(it) }
        }
        action.text = "Calculate"
        action.isEnabled = ownsLease
        stop.isEnabled = false
    }

    private fun requestExit() {
        if (session.phase == GoogleNavigationSession.Phase.GUIDING || session.phase == GoogleNavigationSession.Phase.PREPARING) {
            AlertDialog.Builder(this).setTitle("End Google navigation?")
                .setMessage("Return to Maps with Google guidance stopped. Your original journey stays paused.")
                .setPositiveButton("End and return") { _, _ -> stopGuidance(); finish() }
                .setNegativeButton("Continue", null).show()
        } else {
            if (GoogleNavigationLease.owns(lease)) stopGuidance()
            finish()
        }
    }

    private fun updateValidationText() {
        val route = when (session.phase) {
            GoogleNavigationSession.Phase.READY -> "Route ready"
            GoogleNavigationSession.Phase.GUIDING -> "Guidance active"
            GoogleNavigationSession.Phase.ARRIVED -> "Arrival reported"
            GoogleNavigationSession.Phase.PREPARING -> "Preparing route"
            GoogleNavigationSession.Phase.FAILED -> "Route failed"
            else -> session.phase.name.lowercase()
        }
        val mapState = when {
            mapLoaded -> "Loaded callback received during this screen"
            mapReady -> "Map object ready; complete rendering not yet confirmed"
            else -> "Not yet confirmed"
        }
        val gms = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this)
        val configured = BuildConfig.MAPS_API_KEY.isNotBlank() && BuildConfig.MAPS_API_KEY != "DEFAULT_API_KEY"
        validationText?.text = "Build key: ${if (configured) "Configured (authorization not implied)" else "Missing or placeholder"}\n" +
            "Google Play services: ${if (gms == ConnectionResult.SUCCESS) "Available" else "Unavailable (code $gms)"}\n\n" +
            "Google map rendering: $mapState\n\n" +
            "Android GPS: ${validation.describe()}\n\n" +
            "Destination: ${if (GoogleNavigationSession.validDestination(latitude, longitude)) "Valid coordinates" else "Invalid"}\n" +
            "Search source: existing LumaNAV search or saved place (Google Places is not connected).\n\n" +
            "Google route: $route\n" +
            "Screen status: ${status.text}\n\n" +
            "These checks do not confirm Google SDK GPS accuracy or commercial eligibility."
    }

    private fun showValidation() {
        if (session.phase == GoogleNavigationSession.Phase.GUIDING) {
            android.widget.Toast.makeText(this, "Open checks after ending guidance, while parked.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        if (validationDialog?.isShowing == true) return
        val body = TextView(this).apply {
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        validationText = body
        val dialog = AlertDialog.Builder(this).setTitle("Navigation checks")
            .setView(ScrollView(this).apply { addView(body) })
            .setNeutralButton("Legal notices") { _, _ -> showLegalNotices() }
            .setPositiveButton("Close", null).create()
        validationDialog = dialog
        dialog.setOnDismissListener {
            validationHandler.removeCallbacks(validationTick)
            validation.stop()
            validationText = null
            validationDialog = null
        }
        dialog.show()
        if (resumed) {
            validation.start()
            validationHandler.removeCallbacks(validationTick)
            validationTick.run()
        }
    }

    private fun showLegalNotices() {
        val names = assets.list("google-navigation").orEmpty()
        val text = names.joinToString("\n\n") { name ->
            assets.open("google-navigation/$name").bufferedReader().use { it.readText() }
        }
        val body = TextView(this).apply {
            this.text = text
            setPadding(dp(16), dp(8), dp(16), dp(8))
            setTextIsSelectable(true)
        }
        AlertDialog.Builder(this).setTitle("Google navigation legal notices")
            .setView(ScrollView(this).apply { addView(body) }).setPositiveButton("Close", null).show()
    }

    override fun onStart() { super.onStart(); started = true; navigationView?.onStart() }
    override fun onResume() {
        super.onResume()
        resumed = true
        navigationView?.onResume()
        if (validationDialog?.isShowing == true) {
            validation.start()
            validationHandler.removeCallbacks(validationTick)
            validationTick.run()
        }
        if (!hasFineLocation() && session.phase in setOf(
                GoogleNavigationSession.Phase.PREPARING, GoogleNavigationSession.Phase.READY,
                GoogleNavigationSession.Phase.GUIDING)) {
            stopGuidance(clearRecovery = false)
            resumePreparation = false
            showFailure("Precise location permission was removed. Enable it before resuming.")
        } else if (resumePreparation) {
            resumePreparation = false
            prepareRoute()
        } else if (!initialRequestMade && session.phase == GoogleNavigationSession.Phase.IDLE && ownsLease) {
            initialRequestMade = true
            prepareRoute()
        }

    }
    override fun onPause() {
        resumed = false
        validationHandler.removeCallbacks(validationTick)
        validation.stop()
        navigationView?.onPause()
        super.onPause()
    }
    override fun onStop() { started = false; navigationView?.onStop(); super.onStop() }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        navigationView?.onConfigurationChanged(newConfig)
    }
    override fun onSaveInstanceState(outState: Bundle) {
        val mapState = Bundle()
        navigationView?.onSaveInstanceState(mapState)
        outState.putBundle(MAP_STATE, mapState)
        super.onSaveInstanceState(outState)
    }
    override fun onTrimMemory(level: Int) { super.onTrimMemory(level); navigationView?.onTrimMemory(level) }
    override fun onDestroy() {
        disclosureDialog?.dismiss()
        validationDialog?.dismiss()
        validationHandler.removeCallbacks(validationTick)
        validation.stop()
        cancelRouteTimeout()
        session.close()
        try {
            if (GoogleNavigationLease.owns(lease)) {
                if (isFinishing) recovery.clear()
                navigator?.let { ready ->
                    removeListeners(ready)
                    clearSdkRoute(ready)
                    runCatching { ready.cleanup() }
                }
            }
            runCatching { navigationView?.onDestroy() }
        } finally {
            navigationView = null
            navigator = null
            GoogleNavigationLease.release(lease)
            super.onDestroy()
        }
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val LATITUDE = "google_destination_latitude"
        private const val LONGITUDE = "google_destination_longitude"
        private const val TITLE = "google_destination_title"
        private const val AVOID_TOLLS = "google_avoid_tolls"
        private const val AVOID_HIGHWAYS = "google_avoid_highways"
        private const val AVOID_FERRIES = "google_avoid_ferries"
        private const val MAP_STATE = "google_map_state"

        internal fun returnToActiveIntent(context: Context): Intent =
            Intent(context, GoogleNavigationActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        internal fun recoveryIntent(context: Context, input: GoogleTripInput): Intent? =
            createIntent(context, input.title, input.latitude, input.longitude,
                input.avoidTolls, input.avoidHighways, input.avoidFerries)

        fun createIntent(context: Context, title: String, latitude: Double?, longitude: Double?,
                         avoidTolls: Boolean, avoidHighways: Boolean, avoidFerries: Boolean): Intent? {
            if (!GoogleNavigationSession.validDestination(latitude, longitude)) return null
            if (!GoogleNavigationLease.isUnowned()) return returnToActiveIntent(context)
            return Intent(context, GoogleNavigationActivity::class.java)
                .putExtra(TITLE, title).putExtra(LATITUDE, latitude!!).putExtra(LONGITUDE, longitude!!)
                .putExtra(AVOID_TOLLS, avoidTolls).putExtra(AVOID_HIGHWAYS, avoidHighways).putExtra(AVOID_FERRIES, avoidFerries)
        }
    }
}
