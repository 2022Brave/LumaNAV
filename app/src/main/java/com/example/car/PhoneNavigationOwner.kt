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
    fun stopNative() {
        val vm = owner?.get() ?: return
        val state = vm.mapsPulse.value
        if (state.isNavigating && !state.isExternalGoogleMapsSyncActive) vm.clearDestinationSearch()
    }
}
