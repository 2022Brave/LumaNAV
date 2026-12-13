package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.media.MediaSessionBridge

/**
 * Compact 4x2 launcher widget. Transport actions are routed through MainActivity so they use
 * the same ViewModel/media-session path as the in-app controls.
 */
class LumaNavWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateWidget(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        super.onAppWidgetOptionsChanged(context, manager, id, options)
        updateWidget(context, manager, id)
    }

    companion object {
        const val EXTRA_MODULE = "com.lumanav.widget.MODULE"
        const val EXTRA_MEDIA_ACTION = "com.lumanav.widget.MEDIA_ACTION"
        const val ACTION_PLAY_PAUSE = "play_pause"
        const val ACTION_PREVIOUS = "previous"
        const val ACTION_NEXT = "next"

        fun requestRefresh(context: Context) {
            val intent = Intent(context, LumaNavWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_IDS,
                    AppWidgetManager.getInstance(context)
                        .getAppWidgetIds(ComponentName(context, LumaNavWidgetProvider::class.java))
                )
            }
            context.sendBroadcast(intent)
        }

        fun updateLocalMediaState(context: Context, title: String, artist: String, isPlaying: Boolean) {
            val prefs = context.getSharedPreferences("lumanav_widget_media", Context.MODE_PRIVATE)
            if (prefs.getString("title", null) == title && prefs.getString("artist", null) == artist &&
                prefs.getBoolean("playing", false) == isPlaying) return
            prefs.edit().putString("title", title).putString("artist", artist)
                .putBoolean("playing", isPlaying).apply()
            requestRefresh(context)
        }

        private fun updateWidget(context: Context, manager: AppWidgetManager, id: Int) {
            val options = manager.getAppWidgetOptions(id)
            val mode = WidgetLayoutPolicy.choose(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT))
            val views = RemoteViews(context.packageName, R.layout.lumanav_widget)
            views.setViewVisibility(R.id.widget_shortcuts, if (mode == WidgetLayout.EXPANDED) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_divider, if (mode == WidgetLayout.EXPANDED) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.widget_track_artist, if (mode == WidgetLayout.COMPACT) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.widget_metadata, if (mode == WidgetLayout.TRANSPORT) View.GONE else View.VISIBLE)
            val snapshot = runCatching {
                MediaSessionBridge(context.applicationContext).let { bridge ->
                    try {
                        bridge.getExternalMediaSnapshot()
                    } finally {
                        bridge.release()
                    }
                }
            }.getOrNull()

            val local = context.getSharedPreferences("lumanav_widget_media", Context.MODE_PRIVATE)
            val title = snapshot?.title?.takeIf { it.isNotBlank() } ?: local.getString("title", null)
            val artist = snapshot?.artist?.takeIf { it.isNotBlank() } ?: local.getString("artist", null)
            val playing = snapshot?.isPlaying ?: local.getBoolean("playing", false)
            views.setTextViewText(R.id.widget_track_title, title?.takeIf { it.isNotBlank() } ?: "Nothing playing")
            views.setTextViewText(R.id.widget_track_artist, artist?.takeIf { it.isNotBlank() } ?: "Tap to open LumaNAV Music")
            views.setTextViewText(R.id.widget_play_pause, if (playing) "Ⅱ" else "▶")

            bindModule(context, views, R.id.widget_drive, "drive", 101)
            bindModule(context, views, R.id.widget_maps, "maps", 102)
            bindModule(context, views, R.id.widget_hud, "hud", 103)
            bindMedia(context, views, R.id.widget_previous, ACTION_PREVIOUS, 104)
            bindMedia(context, views, R.id.widget_play_pause, ACTION_PLAY_PAUSE, 105)
            bindMedia(context, views, R.id.widget_next, ACTION_NEXT, 106)
            bindModule(context, views, R.id.widget_track_title, "music", 107)
            manager.updateAppWidget(id, views)
        }

        private fun bindModule(context: Context, views: RemoteViews, viewId: Int, route: String, requestCode: Int) {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_MODULE, route)
            }
            views.setOnClickPendingIntent(viewId, PendingIntent.getActivity(
                context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ))
        }

        private fun bindMedia(context: Context, views: RemoteViews, viewId: Int, action: String, requestCode: Int) {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_MEDIA_ACTION, action)
            }
            views.setOnClickPendingIntent(viewId, PendingIntent.getActivity(
                context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            ))
        }
    }
}
