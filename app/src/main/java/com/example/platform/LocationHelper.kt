package com.example.platform

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val fusedClient by lazy { LocationServices.getFusedLocationProviderClient(context) }

    @SuppressLint("MissingPermission")
    suspend fun getLastKnownLatLng(): Pair<Double, Double>? {
        return runCatching {
            val loc = fusedClient.lastLocation.await()
            if (loc != null) loc.latitude to loc.longitude else null
        }.getOrNull()
    }
}
