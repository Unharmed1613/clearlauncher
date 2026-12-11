package eu.clearlauncher.app.weather

import kotlinx.serialization.Serializable
import kotlin.math.cos
import kotlin.math.sqrt

/** A place to fetch weather for. Forecasts are cached per [key], rounded like MET asks. */
@Serializable
data class Coord(val lat: Double, val lon: Double) {
    fun key(): String = MetNorway.coordinate(lat) + "," + MetNorway.coordinate(lon)

    /** Within [km] of [other]. The coarse location wobbles; a near one keeps the cached forecast. */
    fun isNear(other: Coord, km: Double = 2.0): Boolean {
        val dLat = Math.toRadians(other.lat - lat)
        val dLon = Math.toRadians(other.lon - lon) * cos(Math.toRadians((lat + other.lat) / 2))
        return 6371.0 * sqrt(dLat * dLat + dLon * dLon) < km
    }
}

/** A cached forecast. [expiresAt] comes from MET's Expires header; [lastModified] is sent back as If-Modified-Since. */
@Serializable
data class WeatherEntry(
    val forecast: Forecast,
    val fetchedAt: Long,
    val expiresAt: Long,
    val lastModified: String?,
    val placeName: String?,
)

object WeatherPolicy {
    const val MIN_AGE_MS = 30 * 60_000L
    const val STALE_MS = 2 * 60 * 60_000L

    const val BACKOFF_MS = 30 * 60_000L
    const val THROTTLED_BACKOFF_MS = 2 * 60 * 60_000L

    /** At most every 30 minutes, never before MET's Expires time, never before [retryAt] after a failure. */
    fun shouldFetch(entry: WeatherEntry?, now: Long, retryAt: Long? = null): Boolean =
        (retryAt == null || now >= retryAt) &&
            (entry == null || (now - entry.fetchedAt >= MIN_AGE_MS && now >= entry.expiresAt))

    /** When to try again after a failed fetch; [code] is null when there was no answer. MET asks to back off on 429. */
    fun retryAt(code: Int?, now: Long): Long =
        now + if (code == 429 || code == 403) THROTTLED_BACKOFF_MS else BACKOFF_MS

    /** When the shown data is older than two hours: its time, for "Stand 14:05". */
    fun staleSince(entry: WeatherEntry, now: Long): Long? =
        entry.fetchedAt.takeIf { now - it > STALE_MS }
}
