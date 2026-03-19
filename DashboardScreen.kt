package com.geolock.ai.utils

import android.location.Location
import com.geolock.ai.data.model.GeofenceZone
import com.geolock.ai.data.model.LocationPattern
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Smart AI behavior engine for GeoLock AI.
 *
 * Analyzes location patterns, time-based conditions,
 * and detects unusual behavior to trigger security locks.
 */
@Singleton
class SmartBehaviorEngine @Inject constructor() {

    // ==================== ANOMALY DETECTION ====================

    /**
     * Detects if the current location is anomalous compared to
     * the user's recent location history.
     *
     * Basic algorithm:
     * 1. For each recent pattern, compute distance from current loc
     * 2. If current location is far from ALL recent locations at this hour → anomalous
     */
    fun isLocationAnomalous(
        currentLat: Double,
        currentLng: Double,
        recentPatterns: List<LocationPattern>,
        thresholdMeters: Float = 500f
    ): Boolean {
        if (recentPatterns.size < MIN_PATTERNS_FOR_ANALYSIS) return false

        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)

        // Get patterns from similar time windows (±2 hours)
        val relevantPatterns = recentPatterns.filter {
            abs(it.hourOfDay - currentHour) <= 2
        }

        if (relevantPatterns.size < MIN_PATTERNS_FOR_ANALYSIS) return false

        // Check if current location is near any historical point at this time
        val isNearAny = relevantPatterns.any { pattern ->
            val distance = distanceBetween(
                currentLat, currentLng,
                pattern.latitude, pattern.longitude
            )
            distance < thresholdMeters
        }

        return !isNearAny
    }

    // ==================== TIME-BASED CONDITIONS ====================

    /**
     * Check if a zone is currently active based on time settings.
     *
     * @param zone The geofence zone to check
     * @return true if the zone should be active at this moment
     */
    fun isZoneActiveNow(zone: GeofenceZone): Boolean {
        // If no time restriction, always active
        if (zone.startHour == -1 && zone.endHour == -1) return zone.isActive

        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
        val currentDayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) // 1=Sun, 7=Sat

        // Map Android DAY_OF_WEEK (1=Sun) to our convention (1=Mon...7=Sun)
        val mappedDay = when (currentDayOfWeek) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }

        // Check if today is an enabled day
        if (!zone.enabledDays.contains(mappedDay)) return false

        // Check time range
        val inTimeRange = if (zone.startHour <= zone.endHour) {
            currentHour in zone.startHour..zone.endHour
        } else {
            // Handles overnight ranges like 22:00–06:00
            currentHour >= zone.startHour || currentHour <= zone.endHour
        }

        return zone.isActive && inTimeRange
    }

    // ==================== ZONE MATCHING ====================

    /**
     * Check if the current location is inside a geofence zone.
     */
    fun isInsideZone(lat: Double, lng: Double, zone: GeofenceZone): Boolean {
        val distance = distanceBetween(lat, lng, zone.latitude, zone.longitude)
        return distance <= zone.radius
    }

    /**
     * Find all zones that contain the current position.
     */
    fun getContainingZones(
        lat: Double,
        lng: Double,
        zones: List<GeofenceZone>
    ): List<GeofenceZone> {
        return zones.filter { zone ->
            isZoneActiveNow(zone) && isInsideZone(lat, lng, zone)
        }
    }

    // ==================== LOCATION PATTERN ANALYSIS ====================

    /**
     * Build a LocationPattern from a current location.
     */
    fun buildPattern(location: Location): LocationPattern {
        val calendar = Calendar.getInstance()
        return LocationPattern(
            latitude = location.latitude,
            longitude = location.longitude,
            timestamp = System.currentTimeMillis(),
            hourOfDay = calendar.get(Calendar.HOUR_OF_DAY),
            dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        )
    }

    /**
     * Compute distance between two lat/lng points using Haversine approximation.
     */
    fun distanceBetween(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Float {
        val results = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, results)
        return results[0]
    }

    companion object {
        private const val MIN_PATTERNS_FOR_ANALYSIS = 10
    }
}
