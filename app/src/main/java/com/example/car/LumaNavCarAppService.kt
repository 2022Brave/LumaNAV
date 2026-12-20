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
import androidx.car.app.model.ItemList
import androidx.car.app.model.Row
import androidx.car.app.model.SearchTemplate
import com.example.data.model.DestinationCandidate
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Template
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
import com.example.core.cockpit.HostTripPolicy
import com.example.core.cockpit.HostTripUpdate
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
        private var tripPublisher: HostTripPublisher? = null
        override fun onCreateScreen(intent: Intent): Screen {
            if (tripPublisher == null) {
                PhoneNavigationOwner.acquire(carContext.applicationContext as android.app.Application, lease)
                val publisher = HostTripPublisher(carContext)
                tripPublisher = publisher
                lifecycle.addObserver(object : DefaultLifecycleObserver {
                    override fun onDestroy(owner: LifecycleOwner) {
                        publisher.close()
                        PhoneNavigationOwner.release(lease)
                        tripPublisher = null
                        screen = null
                        owner.lifecycle.removeObserver(this)
                    }
                })
                // A car's cluster may still need navigation while its main display
                // shows music or another app. Only the map renderer follows visibility.
                lifecycleScope.launch {
                    lifecycle.repeatOnLifecycle(Lifecycle.State.CREATED) {
                        while (true) {
                            val snapshot = PhoneNavigationOwner.snapshot()
                            publisher.update(snapshot)
                            screen?.updateWhenVisible(snapshot)
                            delay(1000L)
                        }
                    }
                }
            }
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
    private var latest: CarProjectionSnapshot? = null
    private var templateKey: List<Any?>? = null
    private var actionEpoch = 0L
    private var searchOpen = false
    private var searchJob: Job? = null
    private val searchOwnership = HostSearchOwnership()
    private var resultTicket: HostSearchOwnership.Ticket? = null
    private var searchFailed = false
    private var searchResults: List<DestinationCandidate> = emptyList()
    private var searchLoading = false
    init {
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                actionEpoch++
                updateWhenVisible(PhoneNavigationOwner.snapshot())
            }
            override fun onStop(owner: LifecycleOwner) {
                actionEpoch++
                latest = null
                closeSearch()
                templateKey = null
            }
        })
    }

    fun updateWhenVisible(snapshot: CarProjectionSnapshot?) {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        latest = snapshot
        renderer.update(snapshot)
        val native = snapshot?.navigating == true && snapshot.route.size >= 2
        val parked = PhoneNavigationOwner.canSearch()
        if (searchOpen && !parked) closeSearch()
        val key = listOf(snapshot != null, native, snapshot?.instruction, snapshot?.turnDistance,
            snapshot?.position != null, snapshot?.source, snapshot?.remainingKm,
            snapshot?.remainingMinutes, snapshot?.eta, snapshot?.destinationName, parked, searchOpen,
            PhoneNavigationOwner.locationAuthorized())
        if (key != templateKey) {
            templateKey = key
            invalidate()
        }
    }

    private fun clearSearchRequest() {
        searchOwnership.clearRequest()
        searchJob?.cancel()
        searchJob = null
        searchResults = emptyList()
        resultTicket = null
        searchLoading = false
        searchFailed = false
    }

    private fun closeSearch() {
        searchOwnership.invalidate()
        clearSearchRequest()
        searchOpen = false
    }

    private fun acceptsSearch(session: Long): Boolean =
        searchOpen && searchOwnership.acceptsSession(session) &&
            lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED) && PhoneNavigationOwner.canSearch()

    private fun searchTemplate(): Template {
        val session = searchOwnership.currentSession()
        val callback = object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) {
                if (!acceptsSearch(session)) return
                clearSearchRequest()
                invalidate()
            }
            override fun onSearchSubmitted(searchText: String) {
                if (!acceptsSearch(session)) return
                clearSearchRequest()
                if (searchText.isBlank()) { invalidate(); return }
                val ticket = searchOwnership.begin(session) ?: return
                searchLoading = true
                invalidate()
                searchJob = lifecycleScope.launch {
                    try {
                        val results = PhoneNavigationOwner.search(searchText.trim())
                        if (acceptsSearch(session) && searchOwnership.accepts(ticket)) {
                            searchResults = results
                            resultTicket = ticket
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        if (acceptsSearch(session) && searchOwnership.accepts(ticket)) searchFailed = true
                    } finally {
                        if (acceptsSearch(session) && searchOwnership.accepts(ticket)) {
                            searchLoading = false
                            invalidate()
                        }
                    }
                }
            }
        }
        val builder = SearchTemplate.Builder(callback).setHeaderAction(Action.APP_ICON)
            .setSearchHint("Search destination while stopped").setShowKeyboardByDefault(false)
            .setActionStrip(ActionStrip.Builder().addAction(Action.Builder().setTitle("Map")
                .setOnClickListener {
                    if (acceptsSearch(session)) {
                        closeSearch()
                        invalidate()
                    }
                }.build()).build())
        if (searchLoading) builder.setLoading(true)
        else {
            val ticket = resultTicket
            val items = ItemList.Builder().setNoItemsMessage(when {
                searchFailed -> "Search unavailable · try again"
                ticket != null -> "No matching destinations"
                else -> "Enter a destination and submit"
            })
            for (candidate in searchResults) items.addItem(Row.Builder().setTitle(candidate.name)
                .setOnClickListener {
                    if (acceptsSearch(session) && ticket != null && searchOwnership.accepts(ticket) &&
                        PhoneNavigationOwner.confirm(candidate)) {
                        closeSearch()
                        invalidate()
                    }
                }.build())
            builder.setItemList(items.build())
        }
        return builder.build()
    }

    fun configurationChanged() { renderer.configurationChanged(); invalidate() }

    private fun acceptsAction(ticket: Long): Boolean =
        ticket == actionEpoch && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    override fun onGetTemplate(): Template {
        val snapshot = latest
        val actionTicket = actionEpoch
        if (snapshot == null || !PhoneNavigationOwner.locationAuthorized()) return MessageTemplate.Builder(
            "Open LumaNAV on the phone while parked, then start a route. The phone owns navigation.")
            .setTitle("LumaNAV").setHeaderAction(Action.APP_ICON).build()
        if (searchOpen && PhoneNavigationOwner.canSearch()) return searchTemplate()
        val actions = ActionStrip.Builder().addAction(Action.Builder().setTitle("Recenter")
            .setOnClickListener {
                if (acceptsAction(actionTicket)) renderer.recenter()
            }.build())
        if (PhoneNavigationOwner.canSearch()) actions.addAction(Action.Builder().setTitle("Search")
            .setOnClickListener {
                if (acceptsAction(actionTicket) && PhoneNavigationOwner.canSearch()) {
                    closeSearch()
                    searchOwnership.open()
                    searchOpen = true
                    invalidate()
                }
            }.build())
        if (snapshot.navigating && snapshot.route.size >= 2)
            actions.addAction(Action.Builder().setTitle("Stop")
                .setOnClickListener {
                    if (acceptsAction(actionTicket) &&
                        latest?.let { it.navigating && it.route.size >= 2 } == true)
                        PhoneNavigationOwner.stopNative()
                }.build())
        val builder = NavigationTemplate.Builder().setActionStrip(actions.build())
        if (carContext.carAppApiLevel >= 2) builder.setMapActionStrip(ActionStrip.Builder().addAction(Action.PAN).build())
        val tripPlan = HostTripPolicy.resolve(snapshot)
        (tripPlan as? HostTripUpdate.Estimate)?.let {
            builder.setDestinationTravelEstimate(it.toTravelEstimate())
        }
        val instruction = snapshot.instruction
        val meters = NavigationFramingPolicy.distanceMeters(snapshot.turnDistance)
        if (snapshot.navigating && snapshot.position != null && snapshot.route.size >= 2 &&
            instruction != null && meters != null && meters.isFinite() && meters >= 0.0) {
            builder.setNavigationInfo(RoutingInfo.Builder()
                .setCurrentStep(Step.Builder(instruction).build(),
                    Distance.create(meters, Distance.UNIT_METERS)).build())
        } else if (tripPlan == HostTripUpdate.Loading) {
            builder.setNavigationInfo(RoutingInfo.Builder().setLoading(true).build())
        }
        return builder.build()
    }
}
