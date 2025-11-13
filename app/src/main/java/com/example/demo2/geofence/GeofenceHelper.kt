package com.example.demo2.geofence

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices

object GeofenceHelper {

    private const val GEOFENCE_ID = "demo2_fence"

    @RequiresPermission(
        anyOf = [
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ]
    )
    fun addGeofence(
        context: Context,
        lat: Double,
        lng: Double,
        radiusMeters: Float,
        onResult: (Boolean, String) -> Unit
    ) {
        // Double-check permissions at runtime
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fine && !coarse) {
            onResult(false, "Add failed: location permission missing")
            return
        }

        val client: GeofencingClient = LocationServices.getGeofencingClient(context)

        val geofence = Geofence.Builder()
            .setRequestId(GEOFENCE_ID)
            .setCircularRegion(lat, lng, radiusMeters)
            .setTransitionTypes(
                Geofence.GEOFENCE_TRANSITION_ENTER or
                        Geofence.GEOFENCE_TRANSITION_EXIT
            )
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .build()

        val request = GeofencingRequest.Builder()
            .addGeofence(geofence)
            // Fire ENTER immediately if already inside
            .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
            .build()

        val pi = geofencePendingIntent(context)

        client.addGeofences(request, pi)
            .addOnSuccessListener {
                onResult(true, "Geofence added ($GEOFENCE_ID)")
            }
            .addOnFailureListener { e ->
                val msg = if (e is ApiException) {
                    when (e.statusCode) {
                        1000 -> "Add failed: GEOFENCE_NOT_AVAILABLE (code=1000)"
                        1001 -> "Add failed: GEOFENCE_TOO_MANY_GEOFENCES (code=1001)"
                        1002 -> "Add failed: GEOFENCE_TOO_MANY_PENDING_INTENTS (code=1002)"
                        1004 -> "Add failed: GEOFENCE_INSUFFICIENT_LOCATION_PERMISSION (code=1004)"
                        else -> "Add failed: code=${e.statusCode}"
                    }
                } else {
                    "Add failed: ${e.message}"
                }
                onResult(false, msg)
            }
    }

    fun removeGeofences(
        context: Context,
        onResult: (Boolean, String) -> Unit
    ) {
        val client: GeofencingClient = LocationServices.getGeofencingClient(context)
        val pi = geofencePendingIntent(context)

        client.removeGeofences(pi)
            .addOnSuccessListener {
                onResult(true, "Geofence removed ($GEOFENCE_ID)")
            }
            .addOnFailureListener { e ->
                val msg = if (e is ApiException)
                    "Remove failed: code=${e.statusCode}"
                else
                    "Remove failed: ${e.message}"
                onResult(false, msg)
            }
    }

    private fun geofencePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, GeofenceReceiver::class.java).apply {
            // We *set* an action, but GeofenceReceiver no longer depends on it
            action = GeofenceReceiver.ACTION_GEOFENCE_EVENT
        }

        val flags =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            else
                PendingIntent.FLAG_UPDATE_CURRENT

        return PendingIntent.getBroadcast(context, 0, intent, flags)
    }
}
