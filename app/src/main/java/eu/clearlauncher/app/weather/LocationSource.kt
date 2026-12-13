package eu.clearlauncher.app.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import eu.clearlauncher.app.model.WeatherPlace
import eu.clearlauncher.app.text.ResourceText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** A search hit: the place and a line that tells same-named places apart. */
data class PlaceHit(val place: WeatherPlace.Fixed, val detail: String)

/**
 * The phone's approximate location (coarse permission only, no GPS) and place names through
 * Android's Geocoder, so no further web service is involved.
 */
class LocationSource(private val context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)

    fun hasPermission(): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** A recent last known location, otherwise a fresh one (up to 10 s); null without permission or fix. */
    @SuppressLint("MissingPermission")
    suspend fun current(): Coord? {
        if (!hasPermission()) return null
        val providers = listOf(LocationManager.FUSED_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        val lastKnown = providers
            .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
            .maxByOrNull { it.elapsedRealtimeNanos }
        val location = lastKnown?.takeIf { it.ageMillis() < MAX_AGE_MS }
            ?: providers.firstNotNullOfOrNull { fresh(it) }
            // Indoors or offline a fresh fix may fail: an older one is still the right town.
            ?: lastKnown
        return location?.let { Coord(it.latitude, it.longitude) }
    }

    @SuppressLint("MissingPermission")
    private suspend fun fresh(provider: String): Location? = withTimeoutOrNull(5_000) {
        suspendCancellableCoroutine { cont ->
            val signal = android.os.CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            runCatching {
                manager.getCurrentLocation(provider, signal, context.mainExecutor) { if (cont.isActive) cont.resume(it) }
            }.onFailure { if (cont.isActive) cont.resume(null) }
        }
    }

    /** Town or district of [coord], for the widget's heading. */
    suspend fun nameOf(coord: Coord): String? =
        geocode { geocoder, done ->
            if (Build.VERSION.SDK_INT >= 33) {
                geocoder.getFromLocation(coord.lat, coord.lon, 1, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) = done(addresses)
                    override fun onError(errorMessage: String?) = done(emptyList())
                })
            } else {
                @Suppress("DEPRECATION")
                done(geocoder.getFromLocation(coord.lat, coord.lon, 1).orEmpty())
            }
        }?.firstOrNull()?.let { it.locality ?: it.subAdminArea ?: it.adminArea }

    suspend fun search(query: String): List<PlaceHit> {
        if (query.isBlank()) return emptyList()
        val addresses = geocode { geocoder, done ->
            if (Build.VERSION.SDK_INT >= 33) {
                geocoder.getFromLocationName(query, 5, object : Geocoder.GeocodeListener {
                    override fun onGeocode(addresses: MutableList<Address>) = done(addresses)
                    override fun onError(errorMessage: String?) = done(emptyList())
                })
            } else {
                @Suppress("DEPRECATION")
                done(geocoder.getFromLocationName(query, 5).orEmpty())
            }
        }.orEmpty()
        return addresses.filter { it.hasLatitude() && it.hasLongitude() }.map { address ->
            val name = address.locality ?: address.featureName ?: address.subAdminArea ?: query
            val detail = listOfNotNull(address.adminArea, address.countryName).distinct().joinToString(", ")
            PlaceHit(WeatherPlace.Fixed(name, address.latitude, address.longitude), detail)
        }.distinctBy { MetNorway.coordinate(it.place.lat) + "," + MetNorway.coordinate(it.place.lon) }
    }

    private suspend fun geocode(call: (Geocoder, (List<Address>) -> Unit) -> Unit): List<Address>? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, ResourceText(context).locale)
        return withContext(Dispatchers.IO) {
            withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine { cont ->
                    try {
                        call(geocoder) { if (cont.isActive) cont.resume(it) }
                    } catch (e: Exception) {
                        Log.w("LocationSource", "Geocoder failed", e)
                        if (cont.isActive) cont.resume(emptyList())
                    }
                }
            }
        }
    }

    private fun Location.ageMillis(): Long = (SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos) / 1_000_000

    companion object {
        private const val MAX_AGE_MS = 30 * 60_000L
    }
}
