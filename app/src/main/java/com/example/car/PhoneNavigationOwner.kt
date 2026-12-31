package com.example.car

import android.app.Application
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import com.example.viewmodel.AuvionyxViewModel
import com.example.core.cockpit.CarProjectionSnapshot

/** Process-local single navigation owner. Main thread only. Leases bound to actual clients. */
internal object PhoneNavigationOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
    private val leases = mutableSetOf<Any>()
    private val visiblePhones = mutableSetOf<Any>()
    private var serviceActive = false
    private var owner: AuvionyxViewModel? = null
    fun acquire(app: Application, lease: Any): AuvionyxViewModel {
        leases.add(lease)
        owner?.let { return it }
        val provider = ViewModelProvider(this, ViewModelProvider.AndroidViewModelFactory.getInstance(app))
        return provider.get(AuvionyxViewModel::class.java).also { owner = it }
    }
    fun release(lease: Any) {
        visiblePhones.remove(lease)
        leases.remove(lease)
        if (leases.isEmpty()) {
            owner = null
            viewModelStore.clear()
        } else owner?.suspendLocationWhenNotAuthorized()
    }
    fun locationAuthorized() = visiblePhones.isNotEmpty() || serviceActive
    fun setPhoneVisible(lease: Any, visible: Boolean) {
        val wasAuthorized = locationAuthorized()
        if (visible) visiblePhones.add(lease) else visiblePhones.remove(lease)
        if (!wasAuthorized && locationAuthorized()) owner?.refreshPermissionsAndGps()
        if (!locationAuthorized()) owner?.suspendLocationWhenNotAuthorized()
    }
    fun setServiceActive(active: Boolean) {
        val wasAuthorized = locationAuthorized()
        serviceActive = active
        if (!wasAuthorized && locationAuthorized()) owner?.refreshPermissionsAndGps()
        if (!locationAuthorized()) owner?.suspendLocationWhenNotAuthorized()
    }
    fun snapshot(): CarProjectionSnapshot? = owner?.projectionSnapshot()
    fun canSearch(): Boolean = locationAuthorized() && owner?.canSearchFromHost() == true
    suspend fun search(query: String): List<com.example.data.model.DestinationCandidate> {
        val vm = owner ?: return emptyList()
        val results = vm.searchFromHost(query)
        return if (owner === vm && locationAuthorized()) results else emptyList()
    }
    fun confirm(candidate: com.example.data.model.DestinationCandidate): Boolean =
        locationAuthorized() && owner?.confirmFromHost(candidate) == true
    /** Called only after the SDK Activity has successfully acquired its guidance lease. */
    fun pauseForGoogleNavigation() { owner?.pauseNativeGuidance() }
    fun stopNative() {
        val vm = owner ?: return
        val state = vm.mapsPulse.value
        if (state.routeRequested && !state.isExternalGoogleMapsSyncActive) vm.clearDestinationSearch()
    }
}
