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

    @Test
    fun fetchesWhenNothingIsCached() {
        assertTrue(WeatherPolicy.shouldFetch(null, now))
    }

    @Test
    fun waitsThirtyMinutesEvenWhenExpired() {
        assertFalse(WeatherPolicy.shouldFetch(entry(10, -1), now))
    }

    @Test
    fun waitsForExpiresEvenWhenOld() {
        assertFalse(WeatherPolicy.shouldFetch(entry(31, 5), now))
    }

    @Test
    fun fetchesWhenOldAndExpired() {
        assertTrue(WeatherPolicy.shouldFetch(entry(31, -1), now))
    }

    @Test
    fun staleOnlyAfterTwoHours() {
        assertNull(WeatherPolicy.staleSince(entry(90, 0), now))
        assertEquals(now - 121 * minute, WeatherPolicy.staleSince(entry(121, 0), now))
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
}
