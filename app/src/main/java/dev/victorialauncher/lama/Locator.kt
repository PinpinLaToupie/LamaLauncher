// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.TimeZone
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/** Finds the town the phone is in, to within a kilometer or so, which is all weather needs. */
object Locator {
    private const val FRESH_MS = 60 * 60_000L
    private const val WAIT_MS = 6_000L

    fun allowed(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    suspend fun find(context: Context): City? {
        if (!allowed(context)) return null
        val at = withContext(Dispatchers.IO) { locate(context) } ?: return null
        // Rounded before it goes anywhere, so what is sent out is a district and not a door.
        val latitude = (at.latitude * 100).roundToInt() / 100f
        val longitude = (at.longitude * 100).roundToInt() / 100f
        val name = withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                Geocoder(context, Locale.getDefault())
                    .getFromLocation(latitude.toDouble(), longitude.toDouble(), 1)
                    ?.firstOrNull()
                    ?.let { it.locality ?: it.subAdminArea ?: it.adminArea }
            }.getOrNull()
        }
        return City(name ?: "Ma position", "", latitude, longitude, TimeZone.getDefault().id)
    }

    @SuppressLint("MissingPermission")
    private suspend fun locate(context: Context): Location? {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }.filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        val last = providers
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.time }
        if (last != null && System.currentTimeMillis() - last.time < FRESH_MS) return last
        // One can be switched on and still have nothing to say, so each gets its turn.
        for (provider in providers) ask(manager, provider)?.let { return it }
        return last
    }

    @SuppressLint("MissingPermission")
    private suspend fun ask(manager: LocationManager, provider: String): Location? = withTimeoutOrNull(WAIT_MS) {
        suspendCancellableCoroutine<Location?> { waiting ->
            val cancel = CancellationSignal()
            waiting.invokeOnCancellation { cancel.cancel() }
            runCatching {
                LocationManagerCompat.getCurrentLocation(manager, provider, cancel, { it.run() }) {
                    if (waiting.isActive) waiting.resume(it)
                }
            }.onFailure { if (waiting.isActive) waiting.resume(null) }
        }
    }
}
