package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity

object BluetoothDriveSettings {
    private const val PREFS = "lumanav_bluetooth_drive"
    private const val KEY_ENABLED = "auto_launch_enabled"
    private const val KEY_ADDRESS = "selected_device_address"
    private const val KEY_NAME = "selected_device_name"

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun selectedAddress(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_ADDRESS, "").orEmpty()

    fun selectedName(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_NAME, "").orEmpty()

    fun save(context: Context, enabled: Boolean, address: String, name: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putString(KEY_ADDRESS, address)
            .putString(KEY_NAME, name)
            .apply()
    }
}

/**
 * Android deliberately restricts background Activity launches. On a matching paired-device
 * connection this receiver posts a notification; tapping it opens LumaNAV directly in Drive.
 */
class BluetoothDriveReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != BluetoothDevice.ACTION_ACL_CONNECTED && action != BluetoothDevice.ACTION_ACL_DISCONNECTED) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return
        val address = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)?.address
            } else {
                @Suppress("DEPRECATION")
                (intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE))?.address
            }
        }.getOrNull() ?: return
        val prefs = context.getSharedPreferences("lumanav_bluetooth_events", Context.MODE_PRIVATE)
        if (action == BluetoothDevice.ACTION_ACL_DISCONNECTED) {
            if (prefs.getString("address", null) == address ||
                BluetoothDriveSettings.selectedAddress(context).equals(address, ignoreCase = true)) {
                prefs.edit().clear().apply()
                runCatching { NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID) }
            }
            return
        }
        if (!BluetoothDriveSettings.isEnabled(context) ||
            !BluetoothDriveSettings.selectedAddress(context).equals(address, ignoreCase = true)) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val now = SystemClock.elapsedRealtime()
        if (!BluetoothConnectionPolicy.shouldNotify(address, prefs.getString("address", null),
                now, prefs.getLong("elapsed", -1L))) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Bluetooth Drive launch", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Tap when your selected car Bluetooth device connects to open LumaNAV Drive."
                }
            )
        }
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_DRIVE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 7701, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("Car connected")
            .setContentText("Tap to open LumaNAV Drive")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification) }
            .onSuccess { prefs.edit().putString("address", address).putLong("elapsed", now).apply() }
    }

    companion object {
        const val EXTRA_OPEN_DRIVE = "com.lumanav.bluetooth.OPEN_DRIVE"
        private const val CHANNEL_ID = "lumanav_bluetooth_drive"
        private const val NOTIFICATION_ID = 7701
    }
}
