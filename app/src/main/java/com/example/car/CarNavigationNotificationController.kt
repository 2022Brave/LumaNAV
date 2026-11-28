package com.example.car

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.car.app.notification.CarAppExtender
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import java.util.Locale

/** Quiet Android Auto-compatible turn-by-turn notification updates. */
object CarNavigationNotificationController {
    private const val CHANNEL_ID = "lumanav_car_navigation"
    private const val NOTIFICATION_ID = 4401
    const val ACTION_STOP = "com.lumanav.navigation.action.STOP_CAR_NAVIGATION"

    fun update(context: Context, state: CarNavigationSnapshot) {
        val app = context.applicationContext
        if (!state.isNavigating) {
            clear(app)
            return
        }
        createChannel(app)
        val manager = NotificationManagerCompat.from(app)
        if (!manager.areNotificationsEnabled()) return

        val openIntent = PendingIntent.getActivity(
            app, 4402,
            Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getBroadcast(
            app, 4403,
            Intent(ACTION_STOP).setPackage(app.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = state.destinationName.ifBlank { "LumaNAV navigation" }
        val instruction = state.nextTurnInstruction.takeIf {
            it.isNotBlank() && it != "No active navigation"
        } ?: "Navigation in progress"
        val detail = buildString {
            if (state.nextTurnDistance.isNotBlank() && state.nextTurnDistance != "--") {
                append(state.nextTurnDistance)
                append(" · ")
            }
            append(instruction)
            if (state.remainingDistanceKm > 0f) {
                append("  |  ")
                append(String.format(Locale.getDefault(), "%.1f km left", state.remainingDistanceKm))
            }
        }

        val notification = NotificationCompat.Builder(app, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_media_pause, "Stop", stopIntent)
            .extend(
                CarAppExtender.Builder()
                    .setContentTitle(title)
                    .setContentText(detail)
                    .setContentIntent(openIntent)
                    .setImportance(NotificationManagerCompat.IMPORTANCE_LOW)
                    .build()
            )
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    fun clear(context: Context) {
        NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_ID)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "LumaNAV turn-by-turn navigation", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Quiet, continuously updated navigation information for Android Auto."
                setShowBadge(false)
            }
        )
    }
}
