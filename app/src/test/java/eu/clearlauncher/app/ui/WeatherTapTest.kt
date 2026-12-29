package eu.clearlauncher.app.ui

import eu.clearlauncher.app.weather.Coord
import org.junit.Assert.assertEquals
import org.junit.Test

class WeatherTapTest {
    @Test
    fun unknownPlaceOpensTheWidgetsSettings() = assertEquals(WeatherTap.Settings, weatherTap(null))

    @Test
    fun knownPlaceOpensItsForecast() =
        assertEquals(WeatherTap.Forecast(Coord(52.52, 13.405)), weatherTap(Coord(52.52, 13.405)))
}
