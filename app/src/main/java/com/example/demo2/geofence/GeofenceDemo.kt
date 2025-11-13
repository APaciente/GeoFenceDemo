package com.example.demo2.geofence

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val FENCE_RADIUS_METERS = 200.0
private const val FENCE_ID = "demo2_fence"

@Composable
fun GeofenceDemo() {
    val context = LocalContext.current

    var statusText by remember { mutableStateOf("No geofence yet") }
    val logEntries = remember { mutableStateListOf<String>() }

    // Local "software geofence"
    var fenceCenter by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var lastInside by remember { mutableStateOf<Boolean?>(null) }

    fun addLog(entry: String) {
        logEntries.add(0, entry)
        if (logEntries.size > 8) logEntries.removeAt(logEntries.lastIndex)
    }

    fun notifyAndLog(context: Context, msg: String) {
        statusText = msg
        addLog(msg)
        Notifier(context).notify(msg)
    }

    val fused = remember { LocationServices.getFusedLocationProviderClient(context) }

    // Permissions
    val locPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                result[Manifest.permission.ACCESS_COARSE_LOCATION] == true

        val msg = if (granted) "Location permission granted" else "Location permission denied"
        statusText = msg
        addLog(msg)
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val msg = if (granted) "Notification permission granted" else "Notification permission denied"
        statusText = msg
        addLog(msg)
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return fine || coarse
    }

    // ENTER / EXIT detection
    fun evaluateTransition(lat: Double, lng: Double) {
        val center = fenceCenter ?: return

        val results = FloatArray(1)
        Location.distanceBetween(
            center.first, center.second,
            lat, lng,
            results
        )

        val distance = results[0].toDouble()
        val inside = distance <= FENCE_RADIUS_METERS

        val previous = lastInside
        lastInside = inside

        if (previous == null) return

        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

        if (previous && !inside) {
            // EXIT
            notifyAndLog(context, "EXIT $FENCE_ID @ $ts")
        }

        if (!previous && inside) {
            // ENTER
            notifyAndLog(context, "ENTER $FENCE_ID @ $ts")
        }
    }

    // UI
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Demo 2: Geofence Auto Check-In/Out", style = MaterialTheme.typography.titleLarge)

        Text(statusText, style = MaterialTheme.typography.bodyMedium)

        // Debug: check current location
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (!hasLocationPermission()) {
                    addLog("Location permission required to check location")
                    return@Button
                }

                fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            val msg =
                                "CurrentLocation: ${loc.latitude.formatCoord()}, ${loc.longitude.formatCoord()}"
                            statusText = msg
                            addLog(msg)

                            evaluateTransition(loc.latitude, loc.longitude)
                        } else {
                            addLog("CurrentLocation: null")
                        }
                    }
            }
        ) { Text("Check Location Now") }

        // Row: permissions
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    locPermLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            ) {
                Text("Grant Location")
            }

            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        addLog("Notifications permission not required")
                    }
                }
            ) {
                Text("Grant Notifications")
            }
        }

        // Row: Add / Remove fence
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    if (!hasLocationPermission()) {
                        addLog("Location permission required before adding fence")
                        return@Button
                    }

                    fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                        .addOnSuccessListener { loc ->
                            if (loc != null) {
                                val lat = loc.latitude
                                val lng = loc.longitude

                                fenceCenter = lat to lng
                                lastInside = true // treat initial as “inside”

                                addLog(
                                    "Fence set @ ${lat.formatCoord()}, ${lng.formatCoord()}"
                                )
                                notifyAndLog(context, "Geofence added ($FENCE_ID)")
                            } else {
                                addLog("Could not get location to add fence")
                            }
                        }
                }
            ) { Text("Add Fence @ Current Location (200m)") }

            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    fenceCenter = null
                    lastInside = null
                    notifyAndLog(context, "Geofence removed ($FENCE_ID)")
                }
            ) { Text("Remove Fence") }
        }

        Text("Log (latest 8):", style = MaterialTheme.typography.titleMedium)

        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(logEntries) { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

private fun Double.formatCoord(): String =
    String.format(Locale.US, "%.5f", this)
