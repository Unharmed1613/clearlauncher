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
    // MET's Locationforecast documentation, "Update intervals". Expires alone is only about 30 minutes.
    private const val NORDIC_MIN_AGE_MS = 30 * 60_000L
    private const val MIN_AGE_MS = 3 * 60 * 60_000L

    /** Longer than [MIN_AGE_MS], so the hint only shows when a refresh was missed. */
    private const val STALE_MS = 4 * 60 * 60_000L

    const val BACKOFF_MS = 30 * 60_000L
    const val THROTTLED_BACKOFF_MS = 2 * 60 * 60_000L

    /** How long MET wants us to wait before asking for [coord] again: 30 minutes in the Nordics, else 3 hours. */
    fun minAgeMs(coord: Coord): Long = if (isNordic(coord)) NORDIC_MIN_AGE_MS else MIN_AGE_MS

    /**
     * MET does not say where its Nordic region ends. Two boxes that stay clear of the neighbours: Denmark,
     * southern Norway and Sweden, then everything north of 60° up to western Finland. Edges and Iceland
     * count as the rest of the world, because waiting longer is always allowed.
     */
    private fun isNordic(coord: Coord): Boolean =
        (coord.lat in 55.1..60.0 && coord.lon in 4.5..19.5) || (coord.lat in 60.0..71.5 && coord.lon in 4.5..27.5)

    /** Never before [minAgeMs] is over, never before MET's Expires time, never before [retryAt] after a failure. */
    fun shouldFetch(coord: Coord, entry: WeatherEntry?, now: Long, retryAt: Long? = null): Boolean =
        (retryAt == null || now >= retryAt) &&
            (entry == null || (now - entry.fetchedAt >= minAgeMs(coord) && now >= entry.expiresAt))

    /** When to try again after a failed fetch; [code] is null when there was no answer. MET asks to back off on 429. */
    fun retryAt(code: Int?, now: Long): Long =
        now + if (code == 429 || code == 403) THROTTLED_BACKOFF_MS else BACKOFF_MS

    /** When the shown data is older than four hours: its time, for "Stand 14:05". */
    fun staleSince(entry: WeatherEntry, now: Long): Long? =
        entry.fetchedAt.takeIf { now - it > STALE_MS }
}
