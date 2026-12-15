package com.example.trackmate.location

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.trackmate.data.local.SessionManager

class LocationTrackingWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val sessionManager = SessionManager(applicationContext)
        if (!sessionManager.isBackgroundTrackingEnabled()) {
            return Result.success()
        }

        val activeUserId = sessionManager.getActiveUserId()
        if (activeUserId.isNullOrBlank()) {
            return Result.success()
        }

        return when (
            LocationCaptureHelper.captureAndSave(
                context = applicationContext,
                userId = activeUserId,
                source = SOURCE_BACKGROUND_15M,
                highAccuracy = false
            )
        ) {
            is CaptureOutcome.Saved -> Result.success()
            CaptureOutcome.PermissionMissing -> Result.success()
            CaptureOutcome.LocationUnavailable -> Result.retry()
        }
    }

    companion object {
        const val SOURCE_BACKGROUND_15M = "Background (15m)"
        const val SOURCE_MANUAL = "Manual Check-in"
    }
}

