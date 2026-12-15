package com.example.car

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import com.example.MainActivity

/** Location foreground service is started only by a visible phone route request.
 * No boot receiver, background-start bypass, fake fixes or sticky restart. */
class NavigationForegroundService : Service() {
    private val lease = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observer: Job? = null
    private var acquired = false
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            PhoneNavigationOwner.stopNative()
            stopSelf()
            return START_NOT_STICKY
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (acquired) return START_NOT_STICKY
        val notification = notification()
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            else startForeground(NOTIFICATION_ID, notification)
        } catch (_: RuntimeException) {
            stopSelf()
            return START_NOT_STICKY
        }
        val vm = PhoneNavigationOwner.acquire(application, lease)
        acquired = true
        active = true
        PhoneNavigationOwner.setServiceActive(true)
        observer = scope.launch {
            vm.mapsPulse.collect { state ->
                if (!state.routeRequested || state.hasArrived || state.isExternalGoogleMapsSyncActive) stopSelf()
            }
        }
        return START_NOT_STICKY
    }
    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) manager?.createNotificationChannel(
            NotificationChannel(CHANNEL, "LumaNAV navigation", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 1, Intent(this, NavigationForegroundService::class.java).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("LumaNAV navigation")
            .setContentText("Location guidance active on your phone")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop navigation", stop).build()
    }
    override fun onDestroy() {
        observer?.cancel()
        scope.cancel()
        active = false
        requestPending = false
        if (acquired) {
            PhoneNavigationOwner.setServiceActive(false)
            PhoneNavigationOwner.release(lease)
        }
        super.onDestroy()
    }
    companion object {
        private const val CHANNEL = "lumanav_location_navigation"
        private const val NOTIFICATION_ID = 4141
        private const val STOP = "com.lumanav.navigation.STOP_NATIVE_NAVIGATION"
        private var active = false
        private var requestPending = false
        private var lastAttempt = 0L
        internal fun requestFromVisiblePhone(context: MainActivity) {
            if (active || requestPending || !context.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
            val now = android.os.SystemClock.elapsedRealtime()
            if (lastAttempt != 0L && now - lastAttempt < 30_000L) return
            lastAttempt = now
            requestPending = true
            try {
                ContextCompat.startForegroundService(context, Intent(context, NavigationForegroundService::class.java))
            } catch (_: RuntimeException) { requestPending = false }
        }
    }
}
