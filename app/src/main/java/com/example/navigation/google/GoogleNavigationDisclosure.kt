package com.example.navigation.google

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Supplemental first-use information. The SDK's own terms acceptance remains separate and unmodified. */
internal object GoogleNavigationDisclosure {
    private const val PREFS = "google_navigation_disclosure"
    private const val SEEN = "notice_v1"
    const val MESSAGE = "Google Navigation SDK terms apply to Google guidance. Review Google's terms before use. " +
        "Always exercise independent judgment: actual roads and conditions may differ from the directions. " +
        "You are responsible for costs incurred by following directions, including toll and restricted-lane fees. " +
        "Google's own navigation terms prompt remains separate."

    fun acknowledged(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(SEEN, false)

    fun acknowledge(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(SEEN, true).apply()
    }

    fun openTerms(context: Context) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/help/terms_maps/")))
        }.onFailure { Toast.makeText(context, "Google Maps terms: www.google.com/help/terms_maps/", Toast.LENGTH_LONG).show() }
    }

    fun showIfNeeded(activity: Activity, onAcknowledged: () -> Unit = {}): AlertDialog? {
        if (acknowledged(activity) || activity.isFinishing || activity.isDestroyed) return null
        val dialog = AlertDialog.Builder(activity)
            .setTitle("Google navigation information")
            .setMessage(MESSAGE)
            .setCancelable(false)
            .setNeutralButton("View terms", null)
            .setPositiveButton("Continue") { _, _ ->
                acknowledge(activity)
                onAcknowledged()
            }.show()
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { openTerms(activity) }
        return dialog
    }
}
