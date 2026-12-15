package com.example.car

import android.content.Intent
import android.content.res.Configuration
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SessionInfo
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Distance
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.TravelEstimate
import androidx.car.app.navigation.model.Trip
import com.example.data.model.DestinationCandidate
import java.util.TimeZone
import kotlinx.coroutines.Job
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.car.app.validation.HostValidator
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.core.cockpit.CarProjectionSnapshot
import com.example.core.cockpit.NavigationFramingPolicy
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Isolated host prototype. No simulation, no permissive host validator, no independent GPS. */
class LumaNavCarAppService : CarAppService() {
    override fun createHostValidator(): HostValidator =
        HostValidator.Builder(this).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()
    override fun onCreateSession(sessionInfo: SessionInfo): Session = object : Session() {
        private var screen: ProjectionScreen? = null
        private val lease = Any()
        override fun onCreateScreen(intent: Intent): Screen {
            PhoneNavigationOwner.acquire(carContext.applicationContext as android.app.Application, lease)
            lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    PhoneNavigationOwner.release(lease)
                    owner.lifecycle.removeObserver(this)
                }
            })
            return ProjectionScreen(carContext).also { screen = it }
        }
        override fun onCarConfigurationChanged(newConfiguration: Configuration) {
            super.onCarConfigurationChanged(newConfiguration)
            screen?.configurationChanged()
        }
    }
}

private class ProjectionScreen(context: CarContext) : Screen(context) {
    private val renderer = HostMapRenderer(carContext, lifecycle)
    private val manager = carContext.getCarService(NavigationManager::class.java)
    private var latest: CarProjectionSnapshot? = null
    private var hostStarted = false
    private var templateKey: List<Any?>? = null
    private var tripKey: List<Any?>? = null
    private var searchOpen = false
    private var searchJob: Job? = null
    private var searchResults: List<DestinationCandidate> = emptyList()
    private var searchLoading = false
    init {
        manager.setNavigationManagerCallback(object : NavigationManagerCallback {
            override fun onStopNavigation() = PhoneNavigationOwner.stopNative()
        })
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                endHostNavigation()
                searchJob?.cancel()
                searchOpen = false
                searchLoading = false
                searchResults = emptyList()
                templateKey = null
                tripKey = null
            }
            override fun onDestroy(owner: LifecycleOwner) { endHostNavigation() }
        })
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val snapshot = PhoneNavigationOwner.snapshot()
                    if (snapshot != latest) {
                        latest = snapshot
                        renderer.update(snapshot)
                    }
                    // Never claim native navigation ownership for an external app's notification.
                    val native = snapshot?.navigating == true && snapshot.route.size >= 2
                    if (native && !hostStarted) {
                        runCatching { manager.navigationStarted() }.onSuccess { hostStarted = true }
                    } else if (!native) endHostNavigation()
                    if (native && hostStarted && snapshot != null) syncTrip(snapshot)
                    val parked = PhoneNavigationOwner.canSearch()
                    if (searchOpen && !parked) {
                        searchJob?.cancel()
                        searchOpen = false
                        searchLoading = false
                        searchResults = emptyList()
                    }
                    val key = listOf(snapshot != null, native, snapshot?.instruction, snapshot?.turnDistance,
                        snapshot?.position != null, snapshot?.source, snapshot?.remainingKm,
                        snapshot?.remainingMinutes, snapshot?.destinationName, parked, searchOpen,
                        PhoneNavigationOwner.locationAuthorized())
                    if (key != templateKey) {
                        templateKey = key
                        invalidate()
                    }
                    delay(1000L)
                }
            }
        }
    }
    private fun endHostNavigation() {
        if (hostStarted) {
            runCatching { manager.navigationEnded() }
            hostStarted = false
        }
        tripKey = null
    }

    private fun estimate(state: CarProjectionSnapshot): TravelEstimate? {
        val km = state.remainingKm ?: return null
        val minutes = state.remainingMinutes ?: return null
        if (state.route.size < 2 || state.position == null || !km.isFinite() || km <= 0f ||
            minutes !in 1..10080) return null
        return TravelEstimate.Builder(Distance.create(km.toDouble(), Distance.UNIT_KILOMETERS_P1),
            DateTimeWithZone.create(System.currentTimeMillis() + minutes * 60_000L, TimeZone.getDefault()))
            .setRemainingTimeSeconds(minutes * 60L).build()
    }

    private fun syncTrip(state: CarProjectionSnapshot) {
        val name = state.destinationName?.takeIf { it.isNotBlank() } ?: return
        val estimate = estimate(state) ?: return
        val key = listOf(name, state.remainingKm?.let { (it * 10).toInt() }, state.remainingMinutes)
        if (tripKey == key) return
        runCatching { manager.updateTrip(Trip.Builder()
            .addDestination(Destination.Builder().setName(name).build(), estimate).build()) }
            .onSuccess { tripKey = key }
    }

    private fun searchTemplate(): Template {
        val callback = object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) {
                searchJob?.cancel()
                searchResults = emptyList()
                searchLoading = false
                invalidate()
            }
            override fun onSearchSubmitted(searchText: String) {
                if (!PhoneNavigationOwner.canSearch() || searchText.isBlank()) return
                searchJob?.cancel()
                searchResults = emptyList()
                searchLoading = true
                invalidate()
                searchJob = lifecycleScope.launch {
                    try {
                        searchResults = PhoneNavigationOwner.search(searchText)
                    } finally {
                        searchLoading = false
                        invalidate()
                    }
                }
            }
        }
        val builder = SearchTemplate.Builder(callback).setHeaderAction(Action.APP_ICON)
            .setSearchHint("Search destination while stopped").setShowKeyboardByDefault(false)
            .setActionStrip(ActionStrip.Builder().addAction(Action.Builder().setTitle("Map")
                .setOnClickListener {
                    searchJob?.cancel()
                    searchOpen = false
                    searchLoading = false
                    searchResults = emptyList()
                    invalidate()
                }.build()).build())
        if (searchLoading) builder.setLoading(true)
        else {
            val items = ItemList.Builder().setNoItemsMessage("Enter a destination and submit")
            for (candidate in searchResults) items.addItem(Row.Builder().setTitle(candidate.name)
                .setOnClickListener {
                    if (PhoneNavigationOwner.confirm(candidate)) {
                        searchOpen = false
                        searchResults = emptyList()
                        invalidate()
                    }
                }.build())
            builder.setItemList(items.build())
        }
        return builder.build()
    }

    fun configurationChanged() { renderer.configurationChanged(); invalidate() }

    override fun onGetTemplate(): Template {
        val snapshot = latest
        if (snapshot == null || !PhoneNavigationOwner.locationAuthorized()) return MessageTemplate.Builder(
            "Open LumaNAV on the phone while parked, then start a route. The phone owns navigation.")
            .setTitle("LumaNAV").setHeaderAction(Action.APP_ICON).build()
        if (searchOpen && PhoneNavigationOwner.canSearch()) return searchTemplate()
        val actions = ActionStrip.Builder().addAction(Action.Builder().setTitle("Recenter")
            .setOnClickListener { renderer.recenter() }.build())
        if (PhoneNavigationOwner.canSearch()) actions.addAction(Action.Builder().setTitle("Search")
            .setOnClickListener {
                searchOpen = true
                searchResults = emptyList()
                invalidate()
            }.build())
        if (snapshot.navigating && snapshot.route.size >= 2)
            actions.addAction(Action.Builder().setTitle("Stop")
                .setOnClickListener { PhoneNavigationOwner.stopNative() }.build())
        val builder = NavigationTemplate.Builder().setActionStrip(actions.build())
        if (carContext.carAppApiLevel >= 2) builder.setMapActionStrip(ActionStrip.Builder().addAction(Action.PAN).build())
        estimate(snapshot)?.let { builder.setDestinationTravelEstimate(it) }
        val instruction = snapshot.instruction
        val meters = NavigationFramingPolicy.distanceMeters(snapshot.turnDistance)
        if (snapshot.navigating && snapshot.position != null && snapshot.route.size >= 2 &&
            instruction != null && meters != null && meters.isFinite() && meters >= 0.0) {
            builder.setNavigationInfo(RoutingInfo.Builder()
                .setCurrentStep(Step.Builder(instruction).build(),
                    Distance.create(meters, Distance.UNIT_METERS)).build())
        }
        return builder.build()
    }
}
