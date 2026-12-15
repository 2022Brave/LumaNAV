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
        override fun onCreateScreen(intent: Intent): Screen =
            ProjectionScreen(carContext).also { screen = it }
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
    init {
        manager.setNavigationManagerCallback(object : NavigationManagerCallback {
            override fun onStopNavigation() = PhoneNavigationOwner.stopNative()
        })
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) { endHostNavigation() }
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
                    val key = listOf(snapshot != null, native, snapshot?.instruction, snapshot?.turnDistance,
                        snapshot?.position != null, snapshot?.source)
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
    }
    fun configurationChanged() { renderer.configurationChanged(); invalidate() }

    override fun onGetTemplate(): Template {
        val snapshot = latest
        if (snapshot == null) return MessageTemplate.Builder(
            "Open LumaNAV on the phone while parked, then start a route. The phone owns navigation.")
            .setTitle("LumaNAV").setHeaderAction(Action.APP_ICON).build()
        val actions = ActionStrip.Builder().addAction(Action.Builder().setTitle("Recenter")
            .setOnClickListener { renderer.recenter() }.build())
        if (snapshot.navigating && snapshot.route.size >= 2)
            actions.addAction(Action.Builder().setTitle("Stop")
                .setOnClickListener { PhoneNavigationOwner.stopNative() }.build())
        val builder = NavigationTemplate.Builder().setActionStrip(actions.build())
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
