package com.example.trackmate

import androidx.multidex.MultiDexApplication
import com.example.trackmate.data.local.SessionManager
import com.example.trackmate.location.LocationCaptureHelper
import com.example.trackmate.location.LocationTrackingScheduler

class TrackMateApp : MultiDexApplication() {

    override fun onCreate() {
        super.onCreate()

        runCatching {
            val sessionManager = SessionManager(this)
            if (!sessionManager.getActiveUserId().isNullOrBlank() &&
                sessionManager.isBackgroundTrackingEnabled() &&
                LocationCaptureHelper.hasForegroundLocationPermission(this)
            ) {
                LocationTrackingScheduler.schedulePeriodicTracking(this)
            }
        }
    }
}

