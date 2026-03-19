package com.geolock.ai.utils

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.geolock.ai.data.model.GeofenceZone
import com.geolock.ai.services.GeofenceBroadcastReceiver
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingClient
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages geofencing registrations with Google Play Services.
 * Handles add, remove, and update of geofence zones.
 */
@Singleton
class GeofenceManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val geofencingClient: GeofencingClient =
        LocationServices.getGeofencingClient(context)

    /**
     * PendingIntent that receives geofence transition events.
     */
    private val geofencePendingIntent: PendingIntent by lazy {
        val intent = Intent(context, GeofenceBroadcastReceiver::class.java)
        PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }

    /**
     * Register a single geofence zone with Google Play Services.
     */
    suspend fun addGeofence(zone: GeofenceZone): Result<Unit> {
        if (!hasLocationPermission()) return Result.failure(
            SecurityException("Location permission not granted")
        )

        return try {
            val geofence = buildGeofence(zone)
            val request = GeofencingRequest.Builder()
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .addGeofence(geofence)
                .build()

            geofencingClient.addGeofences(request, geofencePendingIntent).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Register multiple geofence zones at once.
     */
    suspend fun addGeofences(zones: List<GeofenceZone>): Result<Unit> {
        if (!hasLocationPermission()) return Result.failure(
            SecurityException("Location permission not granted")
        )
        if (zones.isEmpty()) return Result.success(Unit)

        return try {
            val geofences = zones.map { buildGeofence(it) }
            val request = GeofencingRequest.Builder()
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .addGeofences(geofences)
                .build()

            geofencingClient.addGeofences(request, geofencePendingIntent).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Remove specific geofence zones.
     */
    suspend fun removeGeofences(zoneIds: List<String>): Result<Unit> {
        return try {
            geofencingClient.removeGeofences(zoneIds).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Remove all registered geofences.
     */
    suspend fun removeAllGeofences(): Result<Unit> {
        return try {
            geofencingClient.removeGeofences(geofencePendingIntent).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Build a Geofence object from a GeofenceZone.
     */
    private fun buildGeofence(zone: GeofenceZone): Geofence {
        var transitions = 0
        if (zone.triggerOnEnter) transitions = transitions or Geofence.GEOFENCE_TRANSITION_ENTER
        if (zone.triggerOnExit) transitions = transitions or Geofence.GEOFENCE_TRANSITION_EXIT

        return Geofence.Builder()
            .setRequestId(zone.id)
            .setCircularRegion(zone.latitude, zone.longitude, zone.radius)
            .setExpirationDuration(Geofence.NEVER_EXPIRE)
            .setTransitionTypes(transitions)
            .setLoiteringDelay(30_000) // 30 seconds dwell
            .setNotificationResponsiveness(5_000) // 5 seconds responsiveness
            .build()
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
}
