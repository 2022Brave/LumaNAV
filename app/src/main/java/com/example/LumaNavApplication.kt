package com.example

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.example.viewmodel.AuvionyxViewModel

/**
 * Owns one navigation runtime for the whole app process.
 * Both the phone UI and Android Auto car service share this ViewModel, so car-first launches
 * initialise GPS, routing and bridge collectors without requiring MainActivity to be visible.
 */
class LumaNavApplication : Application(), ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()

    val navigationViewModel: AuvionyxViewModel by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(this)
        )[AuvionyxViewModel::class.java]
    }
}
