package eu.clearlauncher.app.weather

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DayLabelTest {
    private val today = LocalDate.parse("2026-12-11") // a Friday

    @Test
    fun todayIsHeute() {
        assertEquals("Heute", dayLabel(today, today))
    }

    @Test
    fun otherDaysAreWrittenOut() {
        assertEquals("Samstag", dayLabel(today.plusDays(1), today))
        assertEquals("Donnerstag", dayLabel(today.plusDays(6), today))
    }

    @Test
    fun dayDetailSaysTheWeatherInWords() {
        val dry = Day("2026-12-13", 8.0, 3.0, Sky.Cloudy, null, rainMm = 0.4)
        assertEquals("Bewölkt", dayDetail(dry))
    }

    @Test
    fun dayDetailAddsTheRainAmountFromOneMillimetre() {
        val wet = Day("2026-12-12", 6.0, 0.0, Sky.Rain, null, rainMm = 3.4)
        assertEquals("Regen · 3 mm", dayDetail(wet))
    }
}
