package com.example.demo2.geofence

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GeofenceReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return

        // Don't filter by action anymore – just try to parse it
        val event = GeofencingEvent.fromIntent(intent) ?: return
        if (event.hasError()) {
            Log.w("Demo2Geofence", "GeofencingEvent error: ${event.errorCode}")
            return
        }

        val transition = when (event.geofenceTransition) {
            Geofence.GEOFENCE_TRANSITION_ENTER -> "ENTER"
            Geofence.GEOFENCE_TRANSITION_EXIT -> "EXIT"
            else -> "OTHER"
        }

        val fenceId = event.triggeringGeofences?.firstOrNull()?.requestId ?: "?"
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val msg = "$transition $fenceId @ $ts"

        Log.d("Demo2Geofence", msg)

        // Show a notification
        Notifier(context).notify(msg)

        // Send message back to the UI
        val uiIntent = Intent(ACTION_UI_EVENT).apply {
            putExtra(EXTRA_MSG, msg)
        }
        context.sendBroadcast(uiIntent)
    }

    companion object {
        // Only used when we *create* the PendingIntent – we no longer rely on it in onReceive
        const val ACTION_GEOFENCE_EVENT = "com.example.demo2.ACTION_GEOFENCE_EVENT"

        const val ACTION_UI_EVENT = "com.example.demo2.ACTION_UI_EVENT"
        const val EXTRA_MSG = "extra_msg"
    }
}
