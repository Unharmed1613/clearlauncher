package eu.clearlauncher.app.ui

import eu.clearlauncher.app.weather.Coord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class YrUrlTest {
    @Test
    fun usesDotsWhateverTheLanguage() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals(
                "https://www.yr.no/en/forecast/daily-table/52.520,-13.405",
                yrUrl(Coord(52.52, -13.405)),
            )
        } finally {
            Locale.setDefault(before)
        }
    }
}
