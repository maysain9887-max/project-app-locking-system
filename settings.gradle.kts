package com.geolock.ai.data.local

import androidx.room.*
import com.geolock.ai.data.model.GeofenceZone
import com.geolock.ai.data.model.IntruderLog
import com.geolock.ai.data.model.LocationPattern
import kotlinx.coroutines.flow.Flow

// ==================== TYPE CONVERTERS ====================

class Converters {
    @TypeConverter
    fun fromList(list: List<String>): String = list.joinToString(",")

    @TypeConverter
    fun toList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split(",")

    @TypeConverter
    fun fromIntList(list: List<Int>): String = list.joinToString(",")

    @TypeConverter
    fun toIntList(value: String): List<Int> =
        if (value.isEmpty()) emptyList() else value.split(",").map { it.toInt() }
}

// ==================== GEOFENCE DAO ====================

@Dao
interface GeofenceZoneDao {

    @Query("SELECT * FROM geofence_zones WHERE userId = :userId ORDER BY createdAt DESC")
    fun getAllZones(userId: String): Flow<List<GeofenceZone>>

    @Query("SELECT * FROM geofence_zones WHERE id = :id")
    suspend fun getZoneById(id: String): GeofenceZone?

    @Query("SELECT * FROM geofence_zones WHERE userId = :userId AND isActive = 1")
    suspend fun getActiveZones(userId: String): List<GeofenceZone>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZone(zone: GeofenceZone)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZones(zones: List<GeofenceZone>)

    @Update
    suspend fun updateZone(zone: GeofenceZone)

    @Delete
    suspend fun deleteZone(zone: GeofenceZone)

    @Query("DELETE FROM geofence_zones WHERE id = :id")
    suspend fun deleteZoneById(id: String)

    @Query("UPDATE geofence_zones SET isActive = :isActive WHERE id = :id")
    suspend fun toggleZoneActive(id: String, isActive: Boolean)
}

// ==================== INTRUDER LOG DAO ====================

@Dao
interface IntruderLogDao {

    @Query("SELECT * FROM intruder_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<IntruderLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: IntruderLog)

    @Query("DELETE FROM intruder_logs WHERE id = :id")
    suspend fun deleteLog(id: String)

    @Query("DELETE FROM intruder_logs")
    suspend fun clearAllLogs()

    @Query("SELECT COUNT(*) FROM intruder_logs")
    suspend fun getLogCount(): Int
}

// ==================== LOCATION PATTERN DAO ====================

@Dao
interface LocationPatternDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPattern(pattern: LocationPattern)

    @Query("SELECT * FROM location_patterns ORDER BY timestamp DESC LIMIT 500")
    suspend fun getRecentPatterns(): List<LocationPattern>

    @Query("SELECT * FROM location_patterns WHERE isAnomalous = 1 ORDER BY timestamp DESC")
    fun getAnomalousPatterns(): Flow<List<LocationPattern>>

    @Query("DELETE FROM location_patterns WHERE timestamp < :cutoff")
    suspend fun deleteOldPatterns(cutoff: Long)
}

// ==================== ROOM DATABASE ====================

@Database(
    entities = [
        GeofenceZone::class,
        IntruderLog::class,
        LocationPattern::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class GeoLockDatabase : RoomDatabase() {

    abstract fun geofenceZoneDao(): GeofenceZoneDao
    abstract fun intruderLogDao(): IntruderLogDao
    abstract fun locationPatternDao(): LocationPatternDao

    companion object {
        const val DATABASE_NAME = "geolock_database"
    }
}
