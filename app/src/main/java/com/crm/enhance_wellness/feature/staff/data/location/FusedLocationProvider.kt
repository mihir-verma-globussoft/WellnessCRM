package com.crm.enhance_wellness.feature.staff.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.crm.enhance_wellness.feature.staff.domain.model.PunchLocation
import com.crm.enhance_wellness.feature.staff.domain.repository.LocationProvider
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class FusedLocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocationProvider {

    override suspend fun currentLocation(): PunchLocation? {
        if (!hasPermission()) return null
        return withTimeoutOrNull(FIX_TIMEOUT_MS) { requestFreshFix() }
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    // A fresh high-accuracy fix, not the last known one: a cached position from before the
    // staff member walked into the clinic would fail the radius check.
    @SuppressLint("MissingPermission") // Checked in hasPermission() before this is reached.
    private suspend fun requestFreshFix(): PunchLocation? = suspendCancellableCoroutine { cont ->
        val cancellation = CancellationTokenSource()
        cont.invokeOnCancellation { cancellation.cancel() }
        LocationServices.getFusedLocationProviderClient(context)
            .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellation.token)
            .addOnSuccessListener { location ->
                cont.resume(
                    location?.let {
                        PunchLocation(
                            latitude = it.latitude,
                            longitude = it.longitude,
                            accuracyMeters = if (it.hasAccuracy()) it.accuracy.toDouble() else null,
                        )
                    },
                )
            }
            .addOnFailureListener { cont.resume(null) }
    }

    private companion object {
        const val FIX_TIMEOUT_MS = 15_000L
    }
}
