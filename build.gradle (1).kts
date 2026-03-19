package com.geolock.ai.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.firebase.firestore.DocumentId
import java.util.UUID

// ==================== GEOFENCE ZONE MODEL ====================

/**
 * Represents a geofencing zone created by the user.
 * Stored locally in Room and synced to Firestore.
 */
@Entity(tableName = "geofence_zones")
data class GeofenceZone(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radius: Float = 100f,           // Radius in meters (10–500)
    val isActive: Boolean = true,
    val lockType: LockType = LockType.OVERLAY,
    val triggerOnEnter: Boolean = true,
    val triggerOnExit: Boolean = true,
    val startHour: Int = -1,            // -1 means always active
    val endHour: Int = -1,              // -1 means always active
    val enabledDays: List<Int> = listOf(1,2,3,4,5,6,7), // 1=Mon...7=Sun
    val lockedApps: List<String> = emptyList(), // Package names of locked apps
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

// ==================== LOCK TYPE ====================

enum class LockType {
    OVERLAY,        // Full-screen overlay lock
    APP_LOCK,       // Lock specific apps
    BOTH            // Both overlay and app lock
}

// ==================== USER SETTINGS MODEL ====================

data class UserSettings(
    val userId: String = "",
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val biometricEnabled: Boolean = true,
    val intruderDetectionEnabled: Boolean = true,
    val maxFailedAttempts: Int = 3,
    val focusModeEnabled: Boolean = false,
    val pomodoroDuration: Int = 25,     // Minutes
    val pomodoroBreak: Int = 5,          // Minutes
    val darkModeEnabled: Boolean = false,
    val remoteWipeEnabled: Boolean = false,
    val language: String = "en",
    val updatedAt: Long = System.currentTimeMillis()
)

// ==================== INTRUDER LOG MODEL ====================

@Entity(tableName = "intruder_logs")
data class IntruderLog(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long = System.currentTimeMillis(),
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val imagePath: String = "",         // Local path of captured selfie
    val attemptCount: Int = 0,
    val zoneId: String = ""
)

// ==================== LOCATION PATTERN MODEL ====================

@Entity(tableName = "location_patterns")
data class LocationPattern(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val hourOfDay: Int,
    val dayOfWeek: Int,
    val isAnomalous: Boolean = false    // AI flags unusual locations
)

// ==================== ACTIVE LOCK STATE ====================

data class LockState(
    val isLocked: Boolean = false,
    val triggeredByZoneId: String? = null,
    val triggeredByZoneName: String? = null,
    val lockType: LockType = LockType.OVERLAY,
    val failedAttempts: Int = 0,
    val lockedAt: Long? = null
)

// ==================== FOCUS SESSION ====================

data class FocusSession(
    val id: String = UUID.randomUUID().toString(),
    val startTime: Long = System.currentTimeMillis(),
    val endTime: Long? = null,
    val blockedApps: List<String> = emptyList(),
    val pomodoroCycles: Int = 0,
    val isActive: Boolean = false
)

// ==================== FIRESTORE DTO ====================

/**
 * Firestore-compatible DTO for GeofenceZone.
 * Used for Firebase serialization/deserialization.
 */
data class GeofenceZoneDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val radius: Float = 100f,
    val isActive: Boolean = true,
    val lockType: String = LockType.OVERLAY.name,
    val triggerOnEnter: Boolean = true,
    val triggerOnExit: Boolean = true,
    val startHour: Int = -1,
    val endHour: Int = -1,
    val enabledDays: List<Int> = listOf(1,2,3,4,5,6,7),
    val lockedApps: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toGeofenceZone() = GeofenceZone(
        id = id,
        userId = userId,
        name = name,
        description = description,
        latitude = latitude,
        longitude = longitude,
        radius = radius,
        isActive = isActive,
        lockType = LockType.valueOf(lockType),
        triggerOnEnter = triggerOnEnter,
        triggerOnExit = triggerOnExit,
        startHour = startHour,
        endHour = endHour,
        enabledDays = enabledDays,
        lockedApps = lockedApps,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

fun GeofenceZone.toDto() = GeofenceZoneDto(
    id = id,
    userId = userId,
    name = name,
    description = description,
    latitude = latitude,
    longitude = longitude,
    radius = radius,
    isActive = isActive,
    lockType = lockType.name,
    triggerOnEnter = triggerOnEnter,
    triggerOnExit = triggerOnExit,
    startHour = startHour,
    endHour = endHour,
    enabledDays = enabledDays,
    lockedApps = lockedApps,
    createdAt = createdAt,
    updatedAt = updatedAt
)
