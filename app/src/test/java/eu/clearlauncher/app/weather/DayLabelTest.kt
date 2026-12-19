package eu.clearlauncher.app.weather

import eu.clearlauncher.app.text.FileText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DayLabelTest {
    private val today = LocalDate.parse("2026-12-11") // a Friday

    @Test
    fun weekdayStartsWithACapitalLikeToday() {
        assertEquals("Nedelja", dayLabel(LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 19), FileText.Slovenian))
    }

    @Test
    fun todayIsHeute() {
        assertEquals("Heute", dayLabel(today, today, FileText.German))
    }

    @Test
    fun otherDaysAreWrittenOut() {
        assertEquals("Samstag", dayLabel(today.plusDays(1), today, FileText.German))
        assertEquals("Donnerstag", dayLabel(today.plusDays(6), today, FileText.German))
    }

    @Test
    fun dayDetailSaysTheWeatherInWords() {
        val dry = Day("2026-12-13", 8.0, 3.0, Sky.Cloudy, null, rainMm = 0.4)
        assertEquals("Bewölkt", dayDetail(dry, FileText.German))
    }

    @Test
    fun dayDetailAddsTheRainAmountFromOneMillimetre() {
        val wet = Day("2026-12-12", 6.0, 0.0, Sky.Rain, null, rainMm = 3.4)
        assertEquals("Regen · 3 mm", dayDetail(wet, FileText.German))
    }

    @Test
    fun inEnglish() {
        val en = FileText.English
        assertEquals("Today", dayLabel(today, today, en))
        assertEquals("Saturday", dayLabel(today.plusDays(1), today, en))
        assertEquals("Rain · 3 mm", dayDetail(Day("2026-12-12", 6.0, 0.0, Sky.Rain, null, rainMm = 3.4), en))
    }
}
