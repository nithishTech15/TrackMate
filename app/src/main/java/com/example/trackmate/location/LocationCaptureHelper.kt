package com.example.trackmate.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.trackmate.data.model.LocationPoint
import com.example.trackmate.data.repository.LocationRepository
import com.example.trackmate.util.DateTimeUtils
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

sealed class CaptureOutcome {
    data class Saved(val point: LocationPoint) : CaptureOutcome()
    data object PermissionMissing : CaptureOutcome()
    data object LocationUnavailable : CaptureOutcome()
}

object LocationCaptureHelper {

    fun hasForegroundLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return hasForegroundLocationPermission(context)
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun captureAndSave(
        context: Context,
        userId: String,
        source: String,
        highAccuracy: Boolean = false,
        repository: LocationRepository = LocationRepository()
    ): CaptureOutcome {
        if (!hasForegroundLocationPermission(context)) {
            return CaptureOutcome.PermissionMissing
        }

        val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)
        val priority = if (highAccuracy) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        val cts = CancellationTokenSource()
        val currentLocation = awaitLocationTask(client.getCurrentLocation(priority, cts.token), cts)
        val resolvedLocation = currentLocation ?: awaitTaskNullable(client.lastLocation)
            ?: return CaptureOutcome.LocationUnavailable

        val address = resolveAddress(
            context.applicationContext,
            resolvedLocation.latitude,
            resolvedLocation.longitude
        )

        val saved = repository.saveLocation(
            userId = userId,
            latitude = resolvedLocation.latitude,
            longitude = resolvedLocation.longitude,
            accuracy = resolvedLocation.accuracy,
            address = address,
            source = source,
            timestamp = System.currentTimeMillis()
        )
        return CaptureOutcome.Saved(saved)
    }

    private suspend fun awaitLocationTask(
        task: Task<Location>,
        cts: CancellationTokenSource
    ): Location? = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cts.cancel() }
        task.addOnSuccessListener { location ->
            if (cont.isActive) cont.resume(location)
        }.addOnFailureListener {
            if (cont.isActive) cont.resume(null)
        }.addOnCanceledListener {
            if (cont.isActive) cont.resume(null)
        }
    }

    private suspend fun <T> awaitTaskNullable(task: Task<T>): T? =
        suspendCancellableCoroutine { cont ->
            task.addOnSuccessListener { value ->
                if (cont.isActive) cont.resume(value)
            }.addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }.addOnCanceledListener {
                if (cont.isActive) cont.resume(null)
            }
        }

    private suspend fun resolveAddress(
        context: Context,
        lat: Double,
        lng: Double
    ): String = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) {
            return@withContext DateTimeUtils.formatCoordinates(lat, lng)
        }

        val geocoder = Geocoder(context, Locale.getDefault())
        val addressObj: Address? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lng, 1) { addresses ->
                        if (cont.isActive) cont.resume(addresses.firstOrNull())
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
            }
        }.getOrNull()

        formatAddress(addressObj) ?: DateTimeUtils.formatCoordinates(lat, lng)
    }

    private fun formatAddress(address: Address?): String? {
        if (address == null) return null
        val parts = listOfNotNull(
            address.featureName?.takeIf { !it.matches(Regex("^\\d+$")) },
            address.thoroughfare,
            address.subLocality ?: address.locality,
            address.adminArea
        ).distinct()
        return if (parts.isNotEmpty()) {
            parts.take(3).joinToString(", ")
        } else {
            address.getAddressLine(0)
        }
    }
}

