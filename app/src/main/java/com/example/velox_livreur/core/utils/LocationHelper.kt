package com.example.velox_livreur.core.utils

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)

    /**
     * Flow continu avec un vrai intervalle : le FLP configure le GPS hardware à intervalMs
     * au lieu de 0ms (one-shot). Annulation propre via awaitClose.
     */
    @SuppressLint("MissingPermission")
    fun locationFlow(
        intervalMs: Long = AppConfig.GPS_UPDATE_INTERVAL_SECONDS * 1_000L,
        distanceMeters: Float = AppConfig.GPS_DISTANCE_FILTER_METERS,
    ): Flow<Location> = callbackFlow {
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, intervalMs)
            .setMinUpdateIntervalMillis(intervalMs)
            .setMinUpdateDistanceMeters(distanceMeters)
            .build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { trySend(it) }
            }
        }
        fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        awaitClose { fusedClient.removeLocationUpdates(callback) }
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Location? = runCatching {
        val cts = CancellationTokenSource()
        fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
            ?: fusedClient.lastLocation.await()
    }.getOrNull()

    fun distanceMeters(
        lat1: Double, lng1: Double,
        lat2: Double, lng2: Double,
    ): Float {
        val result = FloatArray(1)
        android.location.Location.distanceBetween(lat1, lng1, lat2, lng2, result)
        return result[0]
    }

    fun isAtDestination(
        currentLat: Double, currentLng: Double,
        destLat: Double, destLng: Double,
    ): Boolean = distanceMeters(currentLat, currentLng, destLat, destLng) <=
        AppConfig.GPS_ARRIVAL_THRESHOLD_METERS
}
