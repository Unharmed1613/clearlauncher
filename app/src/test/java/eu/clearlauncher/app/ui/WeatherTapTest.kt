package eu.clearlauncher.app.ui

import eu.clearlauncher.app.weather.Forecast
import eu.clearlauncher.app.weather.Hour
import eu.clearlauncher.app.weather.Sky
import eu.clearlauncher.app.weather.WeatherEntry
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTapTest {
    @Test
    fun askingForAPlaceOpensTheSettings() = assertTrue(WeatherShown.NeedsPlace.tapOpensSettings())

    @Test
    fun otherwiseATapDoesNothing() {
        val forecast = Forecast(Hour(0, 5.0, Sky.Clear, false, null), emptyList(), emptyList())
        assertFalse(WeatherShown.Data(WeatherEntry(forecast, 0, 0, null, null), "Berlin").tapOpensSettings())
        assertFalse(WeatherShown.NoData.tapOpensSettings())
        assertFalse(WeatherShown.Locating.tapOpensSettings())
    }
}
