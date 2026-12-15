package com.example.car

import com.example.viewmodel.AuvionyxViewModel
import com.example.core.cockpit.CarProjectionSnapshot
import java.lang.ref.WeakReference

/** Main-thread read-only bridge. Host never creates a second navigation runtime. */
internal object PhoneNavigationOwner {
    private var owner: WeakReference<AuvionyxViewModel>? = null
    fun attach(vm: AuvionyxViewModel) { owner = WeakReference(vm) }
    fun detach(vm: AuvionyxViewModel) { if (owner?.get() === vm) owner = null }
    fun snapshot(): CarProjectionSnapshot? = owner?.get()?.projectionSnapshot()
    fun canSearch(): Boolean = owner?.get()?.canSearchFromHost() == true
    suspend fun search(query: String): List<com.example.data.model.DestinationCandidate> {
        val vm = owner?.get() ?: return emptyList()
        val results = vm.searchFromHost(query)
        return if (owner?.get() === vm) results else emptyList()
    }
    fun confirm(candidate: com.example.data.model.DestinationCandidate): Boolean =
        owner?.get()?.confirmFromHost(candidate) == true
    fun stopNative() {
        val vm = owner?.get() ?: return
        val state = vm.mapsPulse.value
        if (state.isNavigating && !state.isExternalGoogleMapsSyncActive) vm.clearDestinationSearch()
    }
}
