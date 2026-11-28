package com.example.car

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CarNavigationStopReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == CarNavigationNotificationController.ACTION_STOP) {
            CarNavigationBridge.requestStopNavigation()
            CarNavigationNotificationController.clear(context)
        }
    }
}
