package com.geolock.ai

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * GeoLock AI Application class.
 *
 * Annotated with @HiltAndroidApp to trigger Hilt's code generation
 * and set up the dependency injection component hierarchy.
 */
@HiltAndroidApp
class GeoLockApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // Additional app-level initialization can go here
        // e.g., logging setup, crash reporting, etc.
    }
}
