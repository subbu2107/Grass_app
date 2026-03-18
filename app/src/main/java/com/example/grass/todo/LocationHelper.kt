package com.example.grass.todo

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class LocationHelper(private val context: Context) {
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)
    private val geocoder = Geocoder(context)

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Location? = suspendCancellableCoroutine { continuation ->
        val cts = CancellationTokenSource()
        
        fusedLocationClient.getCurrentLocation(
            Priority.PRIORITY_HIGH_ACCURACY,
            cts.token
        ).addOnSuccessListener { location ->
            if (continuation.isActive) {
                continuation.resume(location)
            }
        }.addOnFailureListener {
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }.addOnCanceledListener {
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }

        continuation.invokeOnCancellation {
            cts.cancel()
        }
    }

    suspend fun getAddressFromLocation(latitude: Double, longitude: Double): String? = suspendCancellableCoroutine { continuation ->
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                // For Android 13+ use the new async API
                geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                    if (continuation.isActive) {
                        val address = addresses.firstOrNull()
                        continuation.resume(formatAddress(address))
                    }
                }
            } else {
                // For older versions use the synchronous API (deprecated but still works)
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                if (continuation.isActive) {
                    val address = addresses?.firstOrNull()
                    continuation.resume(formatAddress(address))
                }
            }
        } catch (e: Exception) {
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }
    }

    private fun formatAddress(address: Address?): String? {
        if (address == null) return null
        
        val parts = mutableListOf<String>()
        
        // Add street address
        address.getAddressLine(0)?.let { parts.add(it) }
        
        // If no address line, build from components
        if (parts.isEmpty()) {
            address.featureName?.let { parts.add(it) }
            address.thoroughfare?.let { parts.add(it) }
            address.subLocality?.let { parts.add(it) }
            address.locality?.let { parts.add(it) }
            address.adminArea?.let { parts.add(it) }
            address.postalCode?.let { parts.add(it) }
            address.countryName?.let { parts.add(it) }
        }
        
        return if (parts.isNotEmpty()) parts.joinToString(", ") else null
    }
}
