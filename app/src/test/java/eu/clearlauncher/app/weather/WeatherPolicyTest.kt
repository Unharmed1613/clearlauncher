package eu.clearlauncher.app.weather

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherPolicyTest {
    private val minute = 60_000L
    private val now = 1_000_000_000_000L
    private val forecast = Forecast(Hour(0, 5.0, Sky.Clear, false, null), emptyList(), emptyList())

    private fun entry(ageMinutes: Long, expiresInMinutes: Long) =
        WeatherEntry(forecast, now - ageMinutes * minute, now + expiresInMinutes * minute, null, null)

    private val berlin = Coord(52.52, 13.405)
    private val oslo = Coord(59.9139, 10.7522)

    @Test
    fun fetchesWhenNothingIsCached() {
        assertTrue(WeatherPolicy.shouldFetch(berlin, null, now))
    }

    @Test
    fun waitsThreeHoursOutsideTheNordicsEvenWhenExpired() {
        assertFalse(WeatherPolicy.shouldFetch(berlin, entry(179, -1), now))
        assertTrue(WeatherPolicy.shouldFetch(berlin, entry(180, -1), now))
    }

    @Test
    fun waitsThirtyMinutesInTheNordicsEvenWhenExpired() {
        assertFalse(WeatherPolicy.shouldFetch(oslo, entry(29, -1), now))
        assertTrue(WeatherPolicy.shouldFetch(oslo, entry(30, -1), now))
    }

    @Test
    fun waitsForExpiresEvenWhenOld() {
        assertFalse(WeatherPolicy.shouldFetch(oslo, entry(31, 5), now))
        assertFalse(WeatherPolicy.shouldFetch(berlin, entry(181, 5), now))
    }

    @Test
    fun nordicCitiesGetTheShortInterval() {
        val cities = mapOf(
            "Copenhagen" to Coord(55.6761, 12.5683),
            "Aarhus" to Coord(56.1629, 10.2039),
            "Stockholm" to Coord(59.3293, 18.0686),
            "Bergen" to Coord(60.3913, 5.3221),
            "Helsinki" to Coord(60.1699, 24.9384),
            "Tromsø" to Coord(69.6492, 18.9553),
        )
        for ((name, coord) in cities) assertEquals(name, 30 * minute, WeatherPolicy.minAgeMs(coord))
    }

    @Test
    fun neighboursAndTheRestOfTheWorldGetTheLongInterval() {
        val places = mapOf(
            "Flensburg" to Coord(54.7937, 9.4469),
            "List auf Sylt" to Coord(55.0170, 8.4390),
            "Gdańsk" to Coord(54.3520, 18.6466),
            "Tallinn" to Coord(59.4370, 24.7536),
            "Riga" to Coord(56.9496, 24.1052),
            "Vyborg" to Coord(60.7096, 28.7490),
            "St Petersburg" to Coord(59.9343, 30.3351),
            "Lerwick" to Coord(60.1530, -1.1493),
            "Reykjavik, unclear" to Coord(64.1466, -21.9426),
            "New York" to Coord(40.7128, -74.0060),
            "Southern Ocean, mirrored latitude" to Coord(-59.9139, 10.7522),
        )
        for ((name, coord) in places) assertEquals(name, 180 * minute, WeatherPolicy.minAgeMs(coord))
    }

    @Test
    fun staleOnlyWhenARefreshWasMissed() {
        assertNull(WeatherPolicy.staleSince(entry(239, 0), now))
        assertEquals(now - 241 * minute, WeatherPolicy.staleSince(entry(241, 0), now))
    }

    @Test
    fun coordKeyRoundsToFourDecimals() {
        assertEquals("52.52,13.405", Coord(52.520008, 13.404954).key())
    }

    @Test
    fun nearbyDeviceLocationKeepsTheOldOne() {
        val home = Coord(52.52, 13.405)
        assertTrue(home.isNear(Coord(52.53, 13.41)))   // about 1.2 km
        assertFalse(home.isNear(Coord(52.55, 13.405))) // about 3.3 km
        assertFalse(home.isNear(Coord(48.137, 11.575)))
    }

    @Test
    fun failedFetchWaitsBeforeTheNextTry() {
        assertEquals(now + 30 * minute, WeatherPolicy.retryAt(500, now))
        assertEquals(now + 30 * minute, WeatherPolicy.retryAt(null, now)) // offline
        assertEquals(now + 120 * minute, WeatherPolicy.retryAt(429, now))
        assertEquals(now + 120 * minute, WeatherPolicy.retryAt(403, now))
    }

    @Test
    fun noFetchBeforeRetryTimeEvenWithoutCache() {
        assertFalse(WeatherPolicy.shouldFetch(berlin, null, now, retryAt = now + minute))
        assertTrue(WeatherPolicy.shouldFetch(berlin, null, now, retryAt = now - minute))
    }
}
