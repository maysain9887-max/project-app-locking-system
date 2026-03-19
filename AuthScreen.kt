package com.geolock.ai.di

import android.content.Context
import androidx.room.Room
import com.geolock.ai.data.local.GeoLockDatabase
import com.geolock.ai.data.local.GeofenceZoneDao
import com.geolock.ai.data.local.IntruderLogDao
import com.geolock.ai.data.local.LocationPatternDao
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// ==================== DATABASE MODULE ====================

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): GeoLockDatabase =
        Room.databaseBuilder(
            context,
            GeoLockDatabase::class.java,
            GeoLockDatabase.DATABASE_NAME
        )
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideGeofenceZoneDao(db: GeoLockDatabase): GeofenceZoneDao =
        db.geofenceZoneDao()

    @Provides
    fun provideIntruderLogDao(db: GeoLockDatabase): IntruderLogDao =
        db.intruderLogDao()

    @Provides
    fun provideLocationPatternDao(db: GeoLockDatabase): LocationPatternDao =
        db.locationPatternDao()
}

// ==================== FIREBASE MODULE ====================

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore =
        FirebaseFirestore.getInstance().also { db ->
            // Enable offline persistence
            val settings = com.google.firebase.firestore.FirebaseFirestoreSettings.Builder()
                .setPersistenceEnabled(true)
                .build()
            db.firestoreSettings = settings
        }

    @Provides
    @Singleton
    fun provideFirebaseStorage(): FirebaseStorage = FirebaseStorage.getInstance()
}
